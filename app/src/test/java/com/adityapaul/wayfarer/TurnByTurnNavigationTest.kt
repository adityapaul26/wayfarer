package com.adityapaul.wayfarer

import com.adityapaul.wayfarer.data.route.ManeuverFormatter
import com.adityapaul.wayfarer.data.route.ManeuverModifier
import com.adityapaul.wayfarer.data.route.ManeuverType
import com.adityapaul.wayfarer.data.route.OsrmGeometry
import com.adityapaul.wayfarer.data.route.OsrmLeg
import com.adityapaul.wayfarer.data.route.OsrmManeuver
import com.adityapaul.wayfarer.data.route.OsrmRouteRepository
import com.adityapaul.wayfarer.data.route.OsrmStep
import com.adityapaul.wayfarer.data.route.RouteStep
import com.adityapaul.wayfarer.data.route.TransportMode
import com.adityapaul.wayfarer.data.route.TurnVoiceCueTracker
import com.adityapaul.wayfarer.data.settings.SpeedUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.maplibre.android.geometry.LatLng

class TurnByTurnNavigationTest {

    @Test
    fun maneuverFormatter_formatsDepartTurnRoundaboutAndArriveCorrectly() {
        val depart = ManeuverFormatter.formatManeuver(
            type = ManeuverType.DEPART,
            modifier = ManeuverModifier.NONE,
            streetName = "Park Street",
            ref = null,
            exit = null,
            bearingAfter = 88.0,
            destinationName = "Victoria Memorial"
        )
        assertEquals("Head east on Park Street", depart.fullInstruction)
        assertEquals("Head east", depart.shortInstruction)

        val turn = ManeuverFormatter.formatManeuver(
            type = ManeuverType.TURN,
            modifier = ManeuverModifier.SHARP_LEFT,
            streetName = "Camac Street",
            ref = null,
            exit = null,
            bearingAfter = null,
            destinationName = "Victoria Memorial"
        )
        assertEquals("Turn sharp left onto Camac Street", turn.fullInstruction)
        assertEquals("Turn sharp left", turn.shortInstruction)

        val roundabout = ManeuverFormatter.formatManeuver(
            type = ManeuverType.ROUNDABOUT,
            modifier = ManeuverModifier.RIGHT,
            streetName = "AJC Bose Road",
            ref = "NH12",
            exit = 2,
            bearingAfter = null,
            destinationName = "Victoria Memorial"
        )
        assertEquals("At the roundabout, take the 2nd exit onto AJC Bose Road (NH12)", roundabout.fullInstruction)
        assertEquals("Take 2nd exit", roundabout.shortInstruction)

        val arrive = ManeuverFormatter.formatManeuver(
            type = ManeuverType.ARRIVE,
            modifier = ManeuverModifier.NONE,
            streetName = "",
            ref = null,
            exit = null,
            bearingAfter = null,
            destinationName = "Victoria Memorial"
        )
        assertEquals("Arrive at Victoria Memorial", arrive.fullInstruction)
    }

    @Test
    fun maneuverFormatter_formatsDistancesInMetricAndImperial() {
        assertEquals("1.5 km", ManeuverFormatter.formatDistanceToManeuver(1520.0, SpeedUnit.KMH))
        assertEquals("250 m", ManeuverFormatter.formatDistanceToManeuver(252.0, SpeedUnit.KMH))
        assertEquals("45 m", ManeuverFormatter.formatDistanceToManeuver(44.0, SpeedUnit.KMH))

        assertEquals("1.0 mi", ManeuverFormatter.formatDistanceToManeuver(1609.344, SpeedUnit.MPH))
        assertEquals("500 ft", ManeuverFormatter.formatDistanceToManeuver(152.0, SpeedUnit.MPH))
    }

    @Test
    fun osrmRouteRepository_parseRouteSteps_mapsPointIndicesAndCumulativeDistances() {
        val repo = OsrmRouteRepository()
        val routePoints = listOf(
            LatLng(22.5700, 88.3600),
            LatLng(22.5715, 88.3600),
            LatLng(22.5730, 88.3600),
            LatLng(22.5730, 88.3620)
        )

        val legs = listOf(
            OsrmLeg(
                distanceMeters = 550.0,
                durationSeconds = 60.0,
                steps = listOf(
                    OsrmStep(
                        distanceMeters = 330.0,
                        durationSeconds = 36.0,
                        name = "Strand Road",
                        geometry = OsrmGeometry(
                            coordinates = listOf(
                                listOf(88.3600, 22.5700),
                                listOf(88.3600, 22.5715),
                                listOf(88.3600, 22.5730)
                            ),
                            type = "LineString"
                        ),
                        maneuver = OsrmManeuver(
                            location = listOf(88.3600, 22.5700),
                            bearingAfter = 0.0,
                            type = "depart"
                        )
                    ),
                    OsrmStep(
                        distanceMeters = 220.0,
                        durationSeconds = 24.0,
                        name = "MG Road",
                        geometry = OsrmGeometry(
                            coordinates = listOf(
                                listOf(88.3600, 22.5730),
                                listOf(88.3620, 22.5730)
                            ),
                            type = "LineString"
                        ),
                        maneuver = OsrmManeuver(
                            location = listOf(88.3600, 22.5730),
                            type = "turn",
                            modifier = "right"
                        )
                    ),
                    OsrmStep(
                        distanceMeters = 0.0,
                        durationSeconds = 0.0,
                        name = "",
                        geometry = OsrmGeometry(
                            coordinates = listOf(listOf(88.3620, 22.5730)),
                            type = "LineString"
                        ),
                        maneuver = OsrmManeuver(
                            location = listOf(88.3620, 22.5730),
                            type = "arrive"
                        )
                    )
                )
            )
        )

        val parsed = repo.parseRouteSteps(
            legs = legs,
            routePoints = routePoints,
            destinationName = "Howrah Station",
            transportMode = TransportMode.DRIVING,
            rawTotalDuration = 60.0,
            adjustedTotalDuration = 60.0
        )

        assertEquals(3, parsed.size)
        assertEquals(0, parsed[0].routePointStartIndex)
        assertEquals(2, parsed[1].routePointStartIndex)
        assertEquals(3, parsed[2].routePointStartIndex)
        assertEquals(0.0, parsed[0].cumulativeDistanceStartMeters, 0.01)
        assertEquals(330.0, parsed[0].cumulativeDistanceEndMeters, 0.01)
        assertEquals(330.0, parsed[1].cumulativeDistanceStartMeters, 0.01)
        assertEquals(550.0, parsed[1].cumulativeDistanceEndMeters, 0.01)
        assertEquals("Turn right onto MG Road", parsed[1].instruction)
        assertEquals("Arrive at Howrah Station", parsed[2].instruction)
    }

    @Test
    fun turnVoiceCueTracker_emitsStagesOncePerStepWithoutDuplicates() {
        val tracker = TurnVoiceCueTracker()
        val turnStep = RouteStep(
            index = 1,
            instruction = "Turn left onto Park Street",
            shortInstruction = "Turn left",
            streetName = "Park Street",
            distanceMeters = 400.0,
            durationSeconds = 30.0,
            maneuverLocation = LatLng(22.55, 88.35),
            maneuverType = ManeuverType.TURN,
            maneuverModifier = ManeuverModifier.LEFT
        )

        // Preview stage (~700m away in driving mode)
        val previewCue = tracker.evaluateCue(turnStep, 700.0, TransportMode.DRIVING, SpeedUnit.KMH, hasArrived = false)
        assertNotNull(previewCue)
        assertTrue(previewCue!!.contains("700 meters"))

        // Duplicate preview distance should be suppressed
        assertNull(tracker.evaluateCue(turnStep, 660.0, TransportMode.DRIVING, SpeedUnit.KMH, hasArrived = false))

        // Approaching stage (~200m)
        val approachCue = tracker.evaluateCue(turnStep, 200.0, TransportMode.DRIVING, SpeedUnit.KMH, hasArrived = false)
        assertNotNull(approachCue)
        assertTrue(approachCue!!.contains("200 meters"))

        // Immediate stage (~30m)
        val immediateCue = tracker.evaluateCue(turnStep, 30.0, TransportMode.DRIVING, SpeedUnit.KMH, hasArrived = false)
        assertEquals("Turn left onto Park Street.", immediateCue)

        // Duplicate immediate distance suppressed
        assertNull(tracker.evaluateCue(turnStep, 15.0, TransportMode.DRIVING, SpeedUnit.KMH, hasArrived = false))
    }

    @Test
    fun etaClockTime_formats12Hour24HourAndMultiDayCorrectly() {
        val baseTime = java.time.LocalDateTime.of(2026, 12, 16, 20, 15, 0)

        // 27 minutes -> 8:42 PM (12h) and 20:42 (24h)
        assertEquals(
            "8:42 PM",
            com.adityapaul.wayfarer.data.route.NavigationUtils.formatEtaClockTime(
                durationSeconds = 27 * 60.0,
                now = baseTime,
                is24Hour = false
            )
        )
        assertEquals(
            "20:42",
            com.adityapaul.wayfarer.data.route.NavigationUtils.formatEtaClockTime(
                durationSeconds = 27 * 60.0,
                now = baseTime,
                is24Hour = true
            )
        )

        // 5 hours -> crosses midnight -> 1:15 AM (+1d)
        val route = com.adityapaul.wayfarer.data.route.RouteResult(
            originName = "A",
            destinationName = "B",
            points = emptyList(),
            distanceMeters = 10000.0,
            durationSeconds = 5 * 3600.0
        )
        assertEquals("1:15 AM (+1d)", route.formattedEtaTime(now = baseTime, is24Hour = false))

        val liveNav = com.adityapaul.wayfarer.ui.map.LiveNavigationState(
            isNavigating = true,
            remainingDurationSeconds = 900.0 // 15 mins
        )
        assertEquals("8:30 PM", liveNav.formattedEtaTime(now = baseTime, is24Hour = false))
    }
}
