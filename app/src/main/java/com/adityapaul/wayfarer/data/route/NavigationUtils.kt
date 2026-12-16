package com.adityapaul.wayfarer.data.route

import android.location.Location
import org.maplibre.android.geometry.LatLng
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

data class SnapResult(
    val snappedPoint: LatLng,
    val segmentIndex: Int,
    val distanceToPolylineMeters: Float
)

data class StepProgressResult(
    val currentStepIndex: Int,
    val upcomingStep: RouteStep,
    val followingStep: RouteStep?,
    val distanceToUpcomingManeuverMeters: Double
)

object NavigationUtils {

    private const val EARTH_RADIUS_METERS = 6_371_000.0
    const val ARRIVAL_THRESHOLD_METERS = 25.0

    fun distanceMeters(p1: LatLng, p2: LatLng): Float {
        val dLat = Math.toRadians(p2.latitude - p1.latitude)
        val dLon = Math.toRadians(p2.longitude - p1.longitude)
        val lat1 = Math.toRadians(p1.latitude)
        val lat2 = Math.toRadians(p2.latitude)

        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return (EARTH_RADIUS_METERS * c).toFloat()
    }

    fun snapToPolyline(userPos: LatLng, polyline: List<LatLng>): SnapResult? {
        if (polyline.isEmpty()) return null
        if (polyline.size == 1) {
            val dist = distanceMeters(userPos, polyline.first())
            return SnapResult(polyline.first(), 0, dist)
        }

        var minDistance = Float.MAX_VALUE
        var bestSnapPoint = polyline.first()
        var bestSegmentIndex = 0

        for (i in 0 until polyline.size - 1) {
            val a = polyline[i]
            val b = polyline[i + 1]
            val snap = getClosestPointOnSegment(userPos, a, b)
            val dist = distanceMeters(userPos, snap)

            if (dist < minDistance) {
                minDistance = dist
                bestSnapPoint = snap
                bestSegmentIndex = i
            }
        }

        return SnapResult(bestSnapPoint, bestSegmentIndex, minDistance)
    }

    private fun getClosestPointOnSegment(p: LatLng, a: LatLng, b: LatLng): LatLng {
        val latP = Math.toRadians(p.latitude)
        val lonP = Math.toRadians(p.longitude)
        val latA = Math.toRadians(a.latitude)
        val lonA = Math.toRadians(a.longitude)
        val latB = Math.toRadians(b.latitude)
        val lonB = Math.toRadians(b.longitude)

        val dLonAB = lonB - lonA
        val dLatAB = latB - latA

        val lengthSq = dLatAB * dLatAB + dLonAB * dLonAB
        if (lengthSq == 0.0) return a

        val t = ((latP - latA) * dLatAB + (lonP - lonA) * dLonAB) / lengthSq
        val clampedT = t.coerceIn(0.0, 1.0)

        val snapLat = Math.toDegrees(latA + clampedT * dLatAB)
        val snapLon = Math.toDegrees(lonA + clampedT * dLonAB)

        return LatLng(snapLat, snapLon)
    }

    fun splitPolyline(
        snapResult: SnapResult,
        polyline: List<LatLng>
    ): Pair<List<LatLng>, List<LatLng>> {
        if (polyline.isEmpty()) return Pair(emptyList(), emptyList())

        val index = snapResult.segmentIndex
        val snapPoint = snapResult.snappedPoint

        val traveled = polyline.take(index + 1).toMutableList()
        traveled.add(snapPoint)

        val remaining = mutableListOf(snapPoint)
        if (index + 1 < polyline.size) {
            remaining.addAll(polyline.drop(index + 1))
        }

        return Pair(traveled, remaining)
    }

    fun calculatePathDistance(points: List<LatLng>): Double {
        if (points.size < 2) return 0.0
        var total = 0.0
        for (i in 0 until points.size - 1) {
            total += distanceMeters(points[i], points[i + 1])
        }
        return total
    }

    fun computeStepProgress(
        snapResult: SnapResult,
        routePoints: List<LatLng>,
        steps: List<RouteStep>,
        traveledDistanceMeters: Double,
        remainingDistanceMeters: Double
    ): StepProgressResult? {
        if (steps.isEmpty()) return null

        val hasPointIndices = steps.any { it.routePointStartIndex > 0 }
        val currentStepIndex = if (hasPointIndices) {
            steps.indexOfLast { it.routePointStartIndex <= snapResult.segmentIndex }
                .coerceAtLeast(0)
        } else {
            steps.indexOfLast { traveledDistanceMeters >= it.cumulativeDistanceStartMeters - 1.0 }
                .coerceAtLeast(0)
        }

        val upcomingIndex = (currentStepIndex + 1).coerceAtMost(steps.lastIndex)
        val upcomingStep = steps[upcomingIndex]
        val followingStep = steps.getOrNull(upcomingIndex + 1)

        val distanceToUpcoming = if (upcomingIndex == currentStepIndex) {
            remainingDistanceMeters.coerceAtLeast(0.0)
        } else if (hasPointIndices && routePoints.isNotEmpty()) {
            calculateDistanceBetweenSnapAndPointIndex(
                snapResult = snapResult,
                routePoints = routePoints,
                targetPointIndex = upcomingStep.routePointStartIndex
            )
        } else {
            (steps[currentStepIndex].cumulativeDistanceEndMeters - traveledDistanceMeters)
                .coerceAtLeast(0.0)
        }

        return StepProgressResult(
            currentStepIndex = currentStepIndex,
            upcomingStep = upcomingStep,
            followingStep = followingStep,
            distanceToUpcomingManeuverMeters = distanceToUpcoming
        )
    }

    private fun calculateDistanceBetweenSnapAndPointIndex(
        snapResult: SnapResult,
        routePoints: List<LatLng>,
        targetPointIndex: Int
    ): Double {
        if (routePoints.isEmpty()) return 0.0
        val clampedTarget = targetPointIndex.coerceIn(0, routePoints.lastIndex)
        val nextVertexIdx = snapResult.segmentIndex + 1
        if (clampedTarget < nextVertexIdx) {
            return distanceMeters(snapResult.snappedPoint, routePoints[clampedTarget]).toDouble()
        }

        var dist = distanceMeters(snapResult.snappedPoint, routePoints[nextVertexIdx]).toDouble()
        for (i in nextVertexIdx until clampedTarget) {
            dist += distanceMeters(routePoints[i], routePoints[i + 1]).toDouble()
        }
        return dist.coerceAtLeast(0.0)
    }

    fun calculateSpeedMps(prevLoc: Location?, currLoc: Location): Float {
        if (currLoc.hasSpeed() && currLoc.speed > 0f) {
            return currLoc.speed
        }
        if (prevLoc == null) return 0f

        val timeDeltaSeconds = (currLoc.elapsedRealtimeNanos - prevLoc.elapsedRealtimeNanos) / 1_000_000_000.0
        if (timeDeltaSeconds <= 0.1) return 0f

        val dist = distanceMeters(
            LatLng(prevLoc.latitude, prevLoc.longitude),
            LatLng(currLoc.latitude, currLoc.longitude)
        )
        return (dist / timeDeltaSeconds).toFloat()
    }

    fun formatEtaClockTime(
        durationSeconds: Double,
        now: LocalDateTime = LocalDateTime.now(),
        is24Hour: Boolean = false
    ): String {
        val safeSeconds = durationSeconds.coerceAtLeast(0.0).roundToLong()
        val arrival = now.plusSeconds(safeSeconds)
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        val timeText = arrival.format(DateTimeFormatter.ofPattern(pattern, Locale.US))
        val dayOffset = ChronoUnit.DAYS.between(now.toLocalDate(), arrival.toLocalDate())
        return if (dayOffset > 0) {
            "$timeText (+${dayOffset}d)"
        } else {
            timeText
        }
    }

    fun formatDistance(distanceMeters: Double): String {
        return if (distanceMeters >= 1000) {
            String.format(Locale.US, "%.1f km", distanceMeters / 1000.0)
        } else {
            "${distanceMeters.toInt()} m"
        }
    }

    fun formatDuration(
        durationSeconds: Double,
        underOneMinuteText: String = "Less than 1 min"
    ): String {
        val totalMinutes = (durationSeconds / 60.0).toInt()
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 -> "${minutes} mins"
            else -> underOneMinuteText
        }
    }
}
