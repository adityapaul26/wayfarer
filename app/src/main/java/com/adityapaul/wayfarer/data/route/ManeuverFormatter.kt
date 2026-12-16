package com.adityapaul.wayfarer.data.route

import com.adityapaul.wayfarer.data.settings.SpeedUnit
import java.util.Locale
import kotlin.math.roundToInt

data class FormattedManeuverText(
    val fullInstruction: String,
    val shortInstruction: String,
    val roadLabel: String
)

object ManeuverFormatter {

    fun formatManeuver(
        type: ManeuverType,
        modifier: ManeuverModifier,
        streetName: String?,
        ref: String?,
        exit: Int?,
        bearingAfter: Double?,
        destinationName: String
    ): FormattedManeuverText {
        val cleanName = streetName?.trim().orEmpty()
        val cleanRef = ref?.trim().orEmpty()
        val roadLabel = when {
            cleanName.isNotEmpty() && cleanRef.isNotEmpty() && !cleanName.contains(cleanRef) ->
                "$cleanName ($cleanRef)"
            cleanName.isNotEmpty() -> cleanName
            cleanRef.isNotEmpty() -> cleanRef
            else -> ""
        }
        val ontoRoad = if (roadLabel.isNotEmpty()) " onto $roadLabel" else ""

        return when (type) {
            ManeuverType.DEPART -> {
                val cardinal = bearingToCardinal(bearingAfter)
                val short = if (cardinal != null) "Head $cardinal" else "Start route"
                val full = if (roadLabel.isNotEmpty()) "$short on $roadLabel" else short
                FormattedManeuverText(full, short, roadLabel.ifEmpty { "Starting road" })
            }

            ManeuverType.TURN -> {
                val action = modifierToTurnVerb(modifier)
                FormattedManeuverText("$action$ontoRoad", action, roadLabel)
            }

            ManeuverType.NEW_NAME, ManeuverType.CONTINUE -> {
                val action = when (modifier) {
                    ManeuverModifier.UTURN -> "Make a U-turn"
                    ManeuverModifier.SHARP_LEFT -> "Turn sharp left"
                    ManeuverModifier.LEFT -> "Turn left"
                    ManeuverModifier.SLIGHT_LEFT -> "Keep left"
                    ManeuverModifier.SHARP_RIGHT -> "Turn sharp right"
                    ManeuverModifier.RIGHT -> "Turn right"
                    ManeuverModifier.SLIGHT_RIGHT -> "Keep right"
                    else -> "Continue straight"
                }
                FormattedManeuverText("$action$ontoRoad", action, roadLabel)
            }

            ManeuverType.MERGE -> {
                val action = when (modifier) {
                    ManeuverModifier.LEFT, ManeuverModifier.SLIGHT_LEFT -> "Merge left"
                    ManeuverModifier.RIGHT, ManeuverModifier.SLIGHT_RIGHT -> "Merge right"
                    else -> "Merge"
                }
                FormattedManeuverText("$action$ontoRoad", action, roadLabel)
            }

            ManeuverType.ON_RAMP -> {
                val action = when (modifier) {
                    ManeuverModifier.LEFT, ManeuverModifier.SLIGHT_LEFT -> "Take the ramp on the left"
                    ManeuverModifier.RIGHT, ManeuverModifier.SLIGHT_RIGHT -> "Take the ramp on the right"
                    else -> "Take the ramp"
                }
                FormattedManeuverText("$action$ontoRoad", "Take ramp", roadLabel)
            }

            ManeuverType.OFF_RAMP -> {
                val action = when (modifier) {
                    ManeuverModifier.LEFT, ManeuverModifier.SLIGHT_LEFT -> "Take the exit on the left"
                    ManeuverModifier.RIGHT, ManeuverModifier.SLIGHT_RIGHT -> "Take the exit on the right"
                    else -> "Take the exit"
                }
                FormattedManeuverText("$action$ontoRoad", "Take exit", roadLabel)
            }

            ManeuverType.FORK -> {
                val action = when (modifier) {
                    ManeuverModifier.LEFT, ManeuverModifier.SLIGHT_LEFT, ManeuverModifier.SHARP_LEFT -> "Keep left at the fork"
                    ManeuverModifier.RIGHT, ManeuverModifier.SLIGHT_RIGHT, ManeuverModifier.SHARP_RIGHT -> "Keep right at the fork"
                    else -> "Keep straight at the fork"
                }
                FormattedManeuverText("$action$ontoRoad", action, roadLabel)
            }

            ManeuverType.END_OF_ROAD -> {
                val action = modifierToTurnVerb(modifier)
                val full = "$action at the end of the road$ontoRoad"
                FormattedManeuverText(full, action, roadLabel)
            }

            ManeuverType.ROUNDABOUT, ManeuverType.ROTARY -> {
                if (exit != null && exit > 0) {
                    val ord = ordinal(exit)
                    val short = "Take $ord exit"
                    val full = "At the roundabout, take the $ord exit$ontoRoad"
                    FormattedManeuverText(full, short, roadLabel)
                } else {
                    val short = "Enter roundabout"
                    FormattedManeuverText("$short$ontoRoad", short, roadLabel)
                }
            }

            ManeuverType.EXIT_ROUNDABOUT -> {
                val short = "Exit roundabout"
                FormattedManeuverText("Exit the roundabout$ontoRoad", short, roadLabel)
            }

            ManeuverType.ARRIVE -> {
                val dest = destinationName.ifBlank { roadLabel.ifBlank { "your destination" } }
                FormattedManeuverText(
                    fullInstruction = "Arrive at $dest",
                    shortInstruction = "Arrive",
                    roadLabel = dest
                )
            }

            ManeuverType.UNKNOWN -> {
                val action = if (modifier != ManeuverModifier.NONE) modifierToTurnVerb(modifier) else "Continue"
                FormattedManeuverText("$action$ontoRoad", action, roadLabel)
            }
        }
    }

    fun formatDistanceToManeuver(distanceMeters: Double, speedUnit: SpeedUnit): String {
        val safeMeters = distanceMeters.coerceAtLeast(0.0)
        return when (speedUnit) {
            SpeedUnit.KMH -> {
                when {
                    safeMeters >= 10000.0 -> "${(safeMeters / 1000.0).roundToInt()} km"
                    safeMeters >= 1000.0 -> String.format(Locale.US, "%.1f km", safeMeters / 1000.0)
                    safeMeters >= 100.0 -> "${((safeMeters / 10.0).roundToInt() * 10)} m"
                    safeMeters >= 15.0 -> "${((safeMeters / 5.0).roundToInt() * 5)} m"
                    else -> "${safeMeters.roundToInt()} m"
                }
            }
            SpeedUnit.MPH -> {
                val miles = safeMeters / 1609.344
                val feet = safeMeters * 3.28084
                when {
                    miles >= 10.0 -> "${miles.roundToInt()} mi"
                    miles >= 0.2 -> String.format(Locale.US, "%.1f mi", miles)
                    feet >= 100.0 -> "${((feet / 50.0).roundToInt() * 50)} ft"
                    else -> "${((feet / 10.0).roundToInt() * 10).coerceAtLeast(0)} ft"
                }
            }
        }
    }

    fun formatSpokenAnnouncement(
        step: RouteStep,
        distanceMeters: Double,
        speedUnit: SpeedUnit,
        isImmediate: Boolean
    ): String {
        if (step.maneuverType == ManeuverType.ARRIVE) {
            return if (isImmediate) {
                "You have arrived at ${step.streetName.ifBlank { "your destination" }}."
            } else {
                val distText = formatSpokenDistance(distanceMeters, speedUnit)
                "In $distText, you will arrive at ${step.streetName.ifBlank { "your destination" }}."
            }
        }

        if (isImmediate) {
            return "${step.instruction}."
        }

        val distText = formatSpokenDistance(distanceMeters, speedUnit)
        val loweredInstruction = step.instruction.replaceFirstChar { it.lowercase(Locale.US) }
        return "In $distText, $loweredInstruction."
    }

    private fun formatSpokenDistance(distanceMeters: Double, speedUnit: SpeedUnit): String {
        val safeMeters = distanceMeters.coerceAtLeast(0.0)
        return when (speedUnit) {
            SpeedUnit.KMH -> {
                if (safeMeters >= 1000.0) {
                    val km = safeMeters / 1000.0
                    val rounded = (km * 10.0).roundToInt() / 10.0
                    if (rounded == 1.0) "1 kilometer" else String.format(Locale.US, "%.1f kilometers", rounded)
                } else {
                    val roundedMeters = ((safeMeters / 50.0).roundToInt() * 50).coerceAtLeast(50)
                    "$roundedMeters meters"
                }
            }
            SpeedUnit.MPH -> {
                val miles = safeMeters / 1609.344
                if (miles >= 0.25) {
                    val rounded = (miles * 10.0).roundToInt() / 10.0
                    if (rounded == 1.0) "1 mile" else String.format(Locale.US, "%.1f miles", rounded)
                } else {
                    val feet = (safeMeters * 3.28084)
                    val roundedFeet = ((feet / 100.0).roundToInt() * 100).coerceAtLeast(100)
                    "$roundedFeet feet"
                }
            }
        }
    }

    private fun modifierToTurnVerb(modifier: ManeuverModifier): String {
        return when (modifier) {
            ManeuverModifier.UTURN -> "Make a U-turn"
            ManeuverModifier.SHARP_RIGHT -> "Turn sharp right"
            ManeuverModifier.RIGHT -> "Turn right"
            ManeuverModifier.SLIGHT_RIGHT -> "Bear right"
            ManeuverModifier.STRAIGHT -> "Continue straight"
            ManeuverModifier.SLIGHT_LEFT -> "Bear left"
            ManeuverModifier.LEFT -> "Turn left"
            ManeuverModifier.SHARP_LEFT -> "Turn sharp left"
            ManeuverModifier.NONE -> "Continue"
        }
    }

    private fun bearingToCardinal(bearing: Double?): String? {
        if (bearing == null || bearing.isNaN()) return null
        val normalized = ((bearing % 360.0) + 360.0) % 360.0
        val directions = listOf("north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest")
        val index = ((normalized + 22.5) / 45.0).toInt() % 8
        return directions[index]
    }

    private fun ordinal(number: Int): String {
        val mod100 = number % 100
        val suffix = if (mod100 in 11..13) {
            "th"
        } else {
            when (number % 10) {
                1 -> "st"
                2 -> "nd"
                3 -> "rd"
                else -> "th"
            }
        }
        return "$number$suffix"
    }
}
