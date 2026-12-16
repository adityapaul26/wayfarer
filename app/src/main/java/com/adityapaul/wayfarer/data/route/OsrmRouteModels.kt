package com.adityapaul.wayfarer.data.route

import com.google.gson.annotations.SerializedName
import org.maplibre.android.geometry.LatLng
import java.util.Locale

data class OsrmRouteResponse(
    @SerializedName("code") val code: String?,
    @SerializedName("routes") val routes: List<OsrmRoute>?,
    @SerializedName("message") val message: String?
)

data class OsrmRoute(
    @SerializedName("geometry") val geometry: OsrmGeometry?,
    @SerializedName("distance") val distanceMeters: Double?,
    @SerializedName("duration") val durationSeconds: Double?,
    @SerializedName("legs") val legs: List<OsrmLeg>? = null
)

data class OsrmLeg(
    @SerializedName("distance") val distanceMeters: Double?,
    @SerializedName("duration") val durationSeconds: Double?,
    @SerializedName("summary") val summary: String? = null,
    @SerializedName("steps") val steps: List<OsrmStep>? = null
)

data class OsrmStep(
    @SerializedName("distance") val distanceMeters: Double?,
    @SerializedName("duration") val durationSeconds: Double?,
    @SerializedName("name") val name: String? = null,
    @SerializedName("ref") val ref: String? = null,
    @SerializedName("mode") val mode: String? = null,
    @SerializedName("geometry") val geometry: OsrmGeometry? = null,
    @SerializedName("maneuver") val maneuver: OsrmManeuver? = null
)

data class OsrmManeuver(
    @SerializedName("location") val location: List<Double>? = null,
    @SerializedName("bearing_before") val bearingBefore: Double? = null,
    @SerializedName("bearing_after") val bearingAfter: Double? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("modifier") val modifier: String? = null,
    @SerializedName("exit") val exit: Int? = null
)

data class OsrmGeometry(
    @SerializedName("coordinates") val coordinates: List<List<Double>>?,
    @SerializedName("type") val type: String?
)

enum class ManeuverType {
    DEPART,
    TURN,
    NEW_NAME,
    MERGE,
    ON_RAMP,
    OFF_RAMP,
    FORK,
    END_OF_ROAD,
    CONTINUE,
    ROUNDABOUT,
    ROTARY,
    EXIT_ROUNDABOUT,
    ARRIVE,
    UNKNOWN;

    companion object {
        fun fromOsrm(raw: String?): ManeuverType {
            return when (raw?.lowercase(Locale.US)?.trim()) {
                "depart" -> DEPART
                "turn" -> TURN
                "new name" -> NEW_NAME
                "merge" -> MERGE
                "on ramp" -> ON_RAMP
                "off ramp" -> OFF_RAMP
                "fork" -> FORK
                "end of road" -> END_OF_ROAD
                "continue", "use lane", "notification" -> CONTINUE
                "roundabout", "roundabout turn" -> ROUNDABOUT
                "rotary" -> ROTARY
                "exit roundabout", "exit rotary" -> EXIT_ROUNDABOUT
                "arrive" -> ARRIVE
                else -> UNKNOWN
            }
        }
    }
}

enum class ManeuverModifier {
    UTURN,
    SHARP_RIGHT,
    RIGHT,
    SLIGHT_RIGHT,
    STRAIGHT,
    SLIGHT_LEFT,
    LEFT,
    SHARP_LEFT,
    NONE;

    companion object {
        fun fromOsrm(raw: String?): ManeuverModifier {
            return when (raw?.lowercase(Locale.US)?.trim()) {
                "uturn" -> UTURN
                "sharp right" -> SHARP_RIGHT
                "right" -> RIGHT
                "slight right" -> SLIGHT_RIGHT
                "straight" -> STRAIGHT
                "slight left" -> SLIGHT_LEFT
                "left" -> LEFT
                "sharp left" -> SHARP_LEFT
                else -> NONE
            }
        }
    }
}

data class RouteStep(
    val index: Int,
    val instruction: String,
    val shortInstruction: String,
    val streetName: String,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val maneuverLocation: LatLng,
    val maneuverType: ManeuverType,
    val maneuverModifier: ManeuverModifier,
    val roundaboutExit: Int? = null,
    val points: List<LatLng> = emptyList(),
    val routePointStartIndex: Int = 0,
    val cumulativeDistanceStartMeters: Double = 0.0,
    val cumulativeDistanceEndMeters: Double = 0.0
)

enum class TransportMode(
    val id: String,
    val displayName: String,
    val osrmProfile: String
) {
    DRIVING("driving", "Drive", "driving"),
    WALKING("walking", "Walk", "walking"),
    CYCLING("cycling", "Cycle", "bike")
}

data class RouteResult(
    val originName: String,
    val destinationName: String,
    val points: List<LatLng>,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val transportMode: TransportMode = TransportMode.DRIVING,
    val steps: List<RouteStep> = emptyList()
) {
    fun formattedDistance(): String {
        return if (distanceMeters >= 1000) {
            String.format(Locale.US, "%.1f km", distanceMeters / 1000.0)
        } else {
            "${distanceMeters.toInt()} m"
        }
    }

    fun formattedDuration(): String {
        val totalMinutes = (durationSeconds / 60.0).toInt()
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 -> "${minutes} mins"
            else -> "Less than 1 min"
        }
    }

    fun formattedEtaTime(
        now: java.time.LocalDateTime = java.time.LocalDateTime.now(),
        is24Hour: Boolean = false
    ): String {
        return NavigationUtils.formatEtaClockTime(
            durationSeconds = durationSeconds,
            now = now,
            is24Hour = is24Hour
        )
    }
}
