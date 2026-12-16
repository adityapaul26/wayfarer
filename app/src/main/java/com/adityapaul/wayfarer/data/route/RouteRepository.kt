package com.adityapaul.wayfarer.data.route

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.geometry.LatLng
import java.util.Locale

interface RouteRepository {
    suspend fun calculateRoute(
        originName: String,
        originLat: Double,
        originLng: Double,
        destinationName: String,
        destLat: Double,
        destLng: Double,
        transportMode: TransportMode = TransportMode.DRIVING
    ): Result<RouteResult>
}

class OsrmRouteRepository(
    private val apiService: OsrmApiService = OsrmApiService.create()
) : RouteRepository {

    override suspend fun calculateRoute(
        originName: String,
        originLat: Double,
        originLng: Double,
        destinationName: String,
        destLat: Double,
        destLng: Double,
        transportMode: TransportMode
    ): Result<RouteResult> = withContext(Dispatchers.IO) {
        try {
            // OSRM expects coordinates in "longitude,latitude;longitude,latitude" format!
            val coordinatesParam = String.format(
                Locale.US,
                "%.6f,%.6f;%.6f,%.6f",
                originLng,
                originLat,
                destLng,
                destLat
            )

            val response = apiService.getRoute(
                profile = transportMode.osrmProfile,
                coordinates = coordinatesParam
            )

            if (!response.isSuccessful) {
                return@withContext Result.failure(
                    Exception("Route service error (HTTP ${response.code()})")
                )
            }

            val body = response.body()
            if (body == null || body.code != "Ok" || body.routes.isNullOrEmpty()) {
                val errorMsg = body?.message ?: "Unable to find a valid route between locations"
                return@withContext Result.failure(Exception(errorMsg))
            }

            val firstRoute = body.routes.first()
            val coordArray = firstRoute.geometry?.coordinates

            if (coordArray.isNullOrEmpty()) {
                return@withContext Result.failure(Exception("No route geometry returned"))
            }

            val points = coordArray.mapNotNull { coordPair ->
                if (coordPair.size >= 2) {
                    val lng = coordPair[0]
                    val lat = coordPair[1]
                    LatLng(lat, lng)
                } else null
            }

            if (points.isEmpty()) {
                return@withContext Result.failure(Exception("Parsed route contains no valid coordinates"))
            }

            val rawDistance = firstRoute.distanceMeters ?: 0.0
            val rawDuration = firstRoute.durationSeconds ?: 0.0

            // Calculate realistic mode-specific duration based on transport profile speeds
            val calculatedDuration = when (transportMode) {
                TransportMode.DRIVING -> {
                    if (rawDuration > 0) rawDuration else (rawDistance / (35.0 * 1000.0 / 3600.0))
                }
                TransportMode.CYCLING -> {
                    // Average cycling speed: 15 km/h (4.167 m/s)
                    val cyclingSpeedMps = 15.0 * 1000.0 / 3600.0
                    rawDistance / cyclingSpeedMps
                }
                TransportMode.WALKING -> {
                    // Average walking speed: 5 km/h (1.389 m/s)
                    val walkingSpeedMps = 5.0 * 1000.0 / 3600.0
                    rawDistance / walkingSpeedMps
                }
            }

            val parsedSteps = parseRouteSteps(
                legs = firstRoute.legs.orEmpty(),
                routePoints = points,
                destinationName = destinationName,
                transportMode = transportMode,
                rawTotalDuration = rawDuration,
                adjustedTotalDuration = calculatedDuration
            )

            val result = RouteResult(
                originName = originName,
                destinationName = destinationName,
                points = points,
                distanceMeters = rawDistance,
                durationSeconds = calculatedDuration,
                transportMode = transportMode,
                steps = parsedSteps
            )

            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    internal fun parseRouteSteps(
        legs: List<OsrmLeg>,
        routePoints: List<LatLng>,
        destinationName: String,
        transportMode: TransportMode,
        rawTotalDuration: Double,
        adjustedTotalDuration: Double
    ): List<RouteStep> {
        val rawSteps = legs.flatMap { it.steps.orEmpty() }
        if (rawSteps.isEmpty()) return emptyList()

        val durationScale = if (rawTotalDuration > 0.0) {
            adjustedTotalDuration / rawTotalDuration
        } else {
            1.0
        }

        val result = mutableListOf<RouteStep>()
        var cumulativeDist = 0.0
        var searchStartIdx = 0

        rawSteps.forEachIndexed { index, osrmStep ->
            val stepDistance = (osrmStep.distanceMeters ?: 0.0).coerceAtLeast(0.0)
            val rawStepDuration = (osrmStep.durationSeconds ?: 0.0).coerceAtLeast(0.0)
            val stepDuration = when (transportMode) {
                TransportMode.DRIVING -> rawStepDuration * durationScale
                TransportMode.CYCLING -> stepDistance / (15.0 * 1000.0 / 3600.0)
                TransportMode.WALKING -> stepDistance / (5.0 * 1000.0 / 3600.0)
            }

            val stepPoints = osrmStep.geometry?.coordinates.orEmpty().mapNotNull { pair ->
                if (pair.size >= 2) LatLng(pair[1], pair[0]) else null
            }

            val maneuverCoord = osrmStep.maneuver?.location
            val maneuverLocation = if (maneuverCoord != null && maneuverCoord.size >= 2) {
                LatLng(maneuverCoord[1], maneuverCoord[0])
            } else {
                stepPoints.firstOrNull() ?: routePoints.getOrElse(searchStartIdx) { LatLng(0.0, 0.0) }
            }

            val matchedIndex = findMonotonicPointIndex(maneuverLocation, routePoints, searchStartIdx)
            if (matchedIndex >= searchStartIdx) {
                searchStartIdx = matchedIndex
            }

            val maneuverType = ManeuverType.fromOsrm(osrmStep.maneuver?.type)
            val maneuverModifier = ManeuverModifier.fromOsrm(osrmStep.maneuver?.modifier)
            val formatted = ManeuverFormatter.formatManeuver(
                type = maneuverType,
                modifier = maneuverModifier,
                streetName = osrmStep.name,
                ref = osrmStep.ref,
                exit = osrmStep.maneuver?.exit,
                bearingAfter = osrmStep.maneuver?.bearingAfter,
                destinationName = destinationName
            )

            val startDist = cumulativeDist
            val endDist = cumulativeDist + stepDistance
            cumulativeDist = endDist

            result.add(
                RouteStep(
                    index = index,
                    instruction = formatted.fullInstruction,
                    shortInstruction = formatted.shortInstruction,
                    streetName = formatted.roadLabel,
                    distanceMeters = stepDistance,
                    durationSeconds = stepDuration,
                    maneuverLocation = maneuverLocation,
                    maneuverType = maneuverType,
                    maneuverModifier = maneuverModifier,
                    roundaboutExit = osrmStep.maneuver?.exit,
                    points = stepPoints,
                    routePointStartIndex = matchedIndex,
                    cumulativeDistanceStartMeters = startDist,
                    cumulativeDistanceEndMeters = endDist
                )
            )
        }

        return result
    }

    private fun findMonotonicPointIndex(
        target: LatLng,
        routePoints: List<LatLng>,
        startIndex: Int
    ): Int {
        if (routePoints.isEmpty()) return 0
        val safeStart = startIndex.coerceIn(0, routePoints.lastIndex)

        var bestIndex = safeStart
        var bestDistSq = Double.MAX_VALUE
        for (i in safeStart until routePoints.size) {
            val pt = routePoints[i]
            val dLat = pt.latitude - target.latitude
            val dLng = pt.longitude - target.longitude
            val distSq = dLat * dLat + dLng * dLng
            if (distSq < bestDistSq) {
                bestDistSq = distSq
                bestIndex = i
                // Exact junction coordinate match (~2m) — stop scanning forward to avoid matching a later loop
                if (distSq < 4e-10) break
            }
        }
        return bestIndex
    }
}
