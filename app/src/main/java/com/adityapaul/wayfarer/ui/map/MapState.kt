package com.adityapaul.wayfarer.ui.map

import android.location.Location
import com.adityapaul.wayfarer.data.route.RouteResult
import com.adityapaul.wayfarer.data.route.RouteStep
import com.adityapaul.wayfarer.data.route.TransportMode
import com.adityapaul.wayfarer.data.search.SearchResult
import com.adityapaul.wayfarer.data.settings.SpeedUnit
import com.adityapaul.wayfarer.ui.theme.AppColorPalette
import com.adityapaul.wayfarer.ui.theme.AppThemeMode
import org.maplibre.android.geometry.LatLng
import java.util.Locale

enum class MapStyleType(val displayName: String, val url: String) {
    LIGHT("Light", "https://basemaps.cartocdn.com/gl/positron-gl-style/style.json"),
    DARK("Dark", "https://basemaps.cartocdn.com/gl/dark-matter-gl-style/style.json"),
    LIBRE("Libre", "https://demotiles.maplibre.org/style.json")
}

enum class RouteSelectionStep {
    NONE,           // Normal map mode
    SELECT_ORIGIN,  // Selecting starting location
    SELECT_DEST     // Selecting destination location
}

enum class GeekLogType {
    NET,   // Network / HTTP REST requests (Nominatim, OSRM)
    GPS,   // FusedLocationProviderClient telemetry
    MAP,   // MapLibre GL tile engine & camera
    ROUTE, // OSRM geometry calculation & Map-matching
    SYS    // System & state events
}

data class GeekLogEntry(
    val id: Long = System.nanoTime(),
    val timestamp: String,
    val tag: GeekLogType,
    val title: String,
    val details: String
)

data class LiveNavigationState(
    val isNavigating: Boolean = false,
    val snappedLocation: LatLng? = null,
    val remainingPoints: List<LatLng> = emptyList(),
    val traveledPoints: List<LatLng> = emptyList(),
    val remainingDistanceMeters: Double = 0.0,
    val remainingDurationSeconds: Double = 0.0,
    val isOffRoute: Boolean = false,
    val currentStepIndex: Int = 0,
    val currentManeuver: RouteStep? = null,
    val nextManeuver: RouteStep? = null,
    val distanceToManeuverMeters: Double = 0.0,
    val hasArrived: Boolean = false
) {
    fun formattedRemainingDistance(): String {
        return if (remainingDistanceMeters >= 1000) {
            String.format(Locale.US, "%.1f km", remainingDistanceMeters / 1000.0)
        } else {
            "${remainingDistanceMeters.toInt()} m"
        }
    }

    fun formattedRemainingDuration(): String {
        val totalMinutes = (remainingDurationSeconds / 60.0).toInt()
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 -> "${minutes} mins"
            else -> "< 1 min"
        }
    }

    fun formattedEtaTime(
        now: java.time.LocalDateTime = java.time.LocalDateTime.now(),
        is24Hour: Boolean = false
    ): String {
        return com.adityapaul.wayfarer.data.route.NavigationUtils.formatEtaClockTime(
            durationSeconds = remainingDurationSeconds,
            now = now,
            is24Hour = is24Hour
        )
    }
}

data class RouteState(
    val step: RouteSelectionStep = RouteSelectionStep.NONE,
    val origin: SearchResult? = null,
    val destination: SearchResult? = null,
    val transportMode: TransportMode = TransportMode.DRIVING,
    val isCalculatingRoute: Boolean = false,
    val activeRoute: RouteResult? = null,
    val routeError: String? = null,
    val navigationState: LiveNavigationState = LiveNavigationState(),
    val isCollapsed: Boolean = false
)

data class SearchState(
    val query: String = "",
    val isSearching: Boolean = false,
    val results: List<SearchResult> = emptyList(),
    val recentSearches: List<SearchResult> = emptyList(),
    val errorMessage: String? = null,
    val hasSearched: Boolean = false,
    val isExpanded: Boolean = false
)

data class MapState(
    val latitude: Double = 22.5726,
    val longitude: Double = 88.3639,
    val zoom: Double = 12.0,
    val styleType: MapStyleType = MapStyleType.LIGHT,
    val attributionText: String = "© OpenStreetMap contributors, © CARTO",
    val userLocation: Location? = null,
    val isLocationPermissionGranted: Boolean = false,
    val isGpsEnabled: Boolean = true,
    val userMessage: String? = null,
    val searchState: SearchState = SearchState(),
    val routeState: RouteState = RouteState(),
    val selectedPinLocation: SearchResult? = null,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val colorPalette: AppColorPalette = AppColorPalette.LAVENDER_PURPLE,
    val useDynamicColor: Boolean = false,
    val locationUpdateIntervalSeconds: Int = 3,
    val speedUnit: SpeedUnit = SpeedUnit.KMH,
    val showSpeedometerInFreeDrive: Boolean = true,
    val isVoiceGuidanceEnabled: Boolean = true,
    val currentSpeedMps: Float = 0f,
    val currentSpeedFormatted: String = "0",
    val speedProgress: Float = 0f,
    val isSettingsOpen: Boolean = false,
    val isGeekLogsOpen: Boolean = false,
    val geekLogs: List<GeekLogEntry> = emptyList()
)
