package com.adityapaul.wayfarer.ui.map.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import android.text.format.DateFormat
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adityapaul.wayfarer.data.route.TransportMode
import com.adityapaul.wayfarer.data.settings.SpeedUnit
import com.adityapaul.wayfarer.ui.map.RouteState
import com.adityapaul.wayfarer.ui.theme.TelemetryLarge
import com.adityapaul.wayfarer.ui.theme.TelemetryMedium
import com.adityapaul.wayfarer.ui.theme.TelemetrySmall
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import kotlin.math.sin
import kotlin.time.Duration.Companion.seconds

@Composable
fun RoutePreviewSheet(
    routeState: RouteState,
    onExpandSheet: () -> Unit,
    onToggleCollapseSheet: () -> Unit,
    onTransportModeSelected: (TransportMode) -> Unit,
    onClearRoute: () -> Unit,
    onStartNavigation: () -> Unit,
    onStopNavigation: () -> Unit,
    modifier: Modifier = Modifier,
    speedUnit: SpeedUnit = SpeedUnit.KMH
) {
    val isCollapsed = routeState.isCollapsed
    var showPreviewSteps by remember(routeState.activeRoute) { mutableStateOf(false) }
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    var currentTime by remember { mutableStateOf(LocalDateTime.now()) }

    LaunchedEffect(routeState.activeRoute, routeState.navigationState.isNavigating) {
        while (routeState.activeRoute != null) {
            currentTime = LocalDateTime.now()
            delay(15.seconds)
        }
    }

    val etaLabel = routeState.activeRoute?.let { route ->
        when {
            routeState.navigationState.hasArrived -> "Arrived"
            routeState.navigationState.isNavigating ->
                "ETA ${routeState.navigationState.formattedEtaTime(now = currentTime, is24Hour = is24Hour)}"
            else ->
                "ETA ${route.formattedEtaTime(now = currentTime, is24Hour = is24Hour)}"
        }
    } ?: ""

    Surface(
        shape = if (isCollapsed) CircleShape else RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
    ) {
        if (isCollapsed && routeState.activeRoute != null) {
            // Compact Navigation Pill View (Collapsed Mode)
            val route = routeState.activeRoute
            val displayDuration = if (routeState.navigationState.isNavigating) {
                routeState.navigationState.formattedRemainingDuration()
            } else {
                route.formattedDuration()
            }
            val displayDistance = if (routeState.navigationState.isNavigating) {
                routeState.navigationState.formattedRemainingDistance()
            } else {
                route.formattedDistance()
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .clickable { onExpandSheet() }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (routeState.navigationState.isNavigating) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Navigation,
                            contentDescription = "Navigation",
                            tint = if (routeState.navigationState.isNavigating) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$displayDuration • $displayDistance",
                        style = TelemetryMedium.copy(fontSize = 17.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$etaLabel • ${route.destinationName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onExpandSheet,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "Expand Route Details",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // Full Expanded Sheet View
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Drag handle pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .clickable { onToggleCollapseSheet() }
                        .padding(vertical = 2.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                    ) {}
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Collapse Route Sheet",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (routeState.isCalculatingRoute) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = "Calculating OSRM route...",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else routeState.activeRoute?.let { route ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Transport Mode Selector in Route Sheet
                        TransportModeSelectorRow(
                            selectedMode = routeState.transportMode,
                            onSelectMode = onTransportModeSelected
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Stacked Expressive Route Cards
                        Box(modifier = Modifier.fillMaxWidth()) {
                            // Secondary Alternative Card peeking out behind
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp, start = 10.dp, end = 10.dp)
                                    .height(110.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = if (route.steps.isNotEmpty()) "${route.steps.size} Turn-by-Turn Steps" else "Alternative Route Available",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // Primary Selected Route Card (High contrast Acid Lime / Primary)
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        val modeIcon = when (routeState.transportMode) {
                                            TransportMode.DRIVING -> Icons.Default.DirectionsCar
                                            TransportMode.WALKING -> Icons.AutoMirrored.Filled.DirectionsWalk
                                            TransportMode.CYCLING -> Icons.AutoMirrored.Filled.DirectionsBike
                                        }

                                        // Badge Icon
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.onSecondary,
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = modeIcon,
                                                    contentDescription = routeState.transportMode.displayName,
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(10.dp))

                                        // Pill Badges for Distance and Route Tag
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.15f)
                                        ) {
                                            Text(
                                                text = "${route.formattedDistance()} • Fastest Route",
                                                style = TelemetrySmall,
                                                color = MaterialTheme.colorScheme.onSecondary,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.weight(1f))

                                        IconButton(
                                            onClick = onClearRoute,
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Clear Route",
                                                tint = MaterialTheme.colorScheme.onSecondary
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    // Oversized 44.sp Extra-Bold Display Duration + Real ETA Clock Pill
                                    val displayDuration = if (routeState.navigationState.isNavigating) {
                                        routeState.navigationState.formattedRemainingDuration()
                                    } else {
                                        route.formattedDuration()
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = displayDuration,
                                            style = TelemetryLarge.copy(color = MaterialTheme.colorScheme.onSecondary)
                                        )

                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.14f)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Schedule,
                                                    contentDescription = "Arrival Time",
                                                    tint = MaterialTheme.colorScheme.onSecondary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text(
                                                    text = etaLabel,
                                                    style = TelemetrySmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSecondary
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = "${route.originName} → ${route.destinationName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Expandable Steps Preview Pill (before starting navigation)
                        if (!routeState.navigationState.isNavigating && route.steps.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { showPreviewSteps = !showPreviewSteps }
                                            .padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                                            contentDescription = "Turn-by-Turn Steps",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Turn-by-Turn Directions (${route.steps.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = if (showPreviewSteps) {
                                                Icons.Default.KeyboardArrowUp
                                            } else {
                                                Icons.Default.KeyboardArrowDown
                                            },
                                            contentDescription = if (showPreviewSteps) "Collapse Steps" else "Expand Steps",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    AnimatedVisibility(visible = showPreviewSteps) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                            )
                                            LazyColumn(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(max = 180.dp)
                                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                items(route.steps, key = { it.index }) { step ->
                                                    UpcomingStepRow(
                                                        step = step,
                                                        speedUnit = speedUnit,
                                                        isImmediateNext = step.index == 0
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Trip Progress Card inside Bottom Sheet (When Live Navigating)
                        if (routeState.navigationState.isNavigating) {
                            Spacer(modifier = Modifier.height(16.dp))

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (routeState.navigationState.hasArrived) "ARRIVED" else "TRIP PROGRESS",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )

                                        Text(
                                            text = if (routeState.navigationState.hasArrived) {
                                                "Arrived (${routeState.navigationState.formattedRemainingDistance()})"
                                            } else {
                                                "${routeState.navigationState.formattedRemainingDistance()} • $etaLabel"
                                            },
                                            style = TelemetrySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    val totalDist = route.distanceMeters.coerceAtLeast(1.0)
                                    val remainingDist = routeState.navigationState.remainingDistanceMeters.coerceIn(0.0, totalDist)
                                    val progressRatio = if (routeState.navigationState.hasArrived) {
                                        1f
                                    } else {
                                        ((totalDist - remainingDist) / totalDist).toFloat().coerceIn(0f, 1f)
                                    }

                                    ExpressiveWavyProgressBar(
                                        progress = progressRatio,
                                        waveColor = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.outlineVariant,
                                        thumbColor = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Full-width 60.dp Tall Pill CTA Button
                        val isNavigating = routeState.navigationState.isNavigating
                        val hasArrived = routeState.navigationState.hasArrived
                        Button(
                            onClick = {
                                if (isNavigating) {
                                    onStopNavigation()
                                } else {
                                    onStartNavigation()
                                }
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = when {
                                    hasArrived -> MaterialTheme.colorScheme.secondary
                                    isNavigating -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.primary
                                },
                                contentColor = when {
                                    hasArrived -> MaterialTheme.colorScheme.onSecondary
                                    isNavigating -> MaterialTheme.colorScheme.onError
                                    else -> MaterialTheme.colorScheme.onPrimary
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    hasArrived -> Icons.Default.Flag
                                    isNavigating -> Icons.Default.Close
                                    else -> Icons.Default.Navigation
                                },
                                contentDescription = if (isNavigating) "Stop Navigation" else "Start Navigation",
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = when {
                                    hasArrived -> "Finish Navigation"
                                    isNavigating -> "Stop Live Navigation"
                                    else -> "Start Live Navigation"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExpressiveWavyProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    waveColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.outlineVariant,
    thumbColor: Color = MaterialTheme.colorScheme.secondary
) {
    val phaseState = rememberInfiniteTransition(label = "WavePhase")
    val wavePhase by phaseState.animateFloat(
        initialValue = 0f,
        targetValue = 2f * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "WaveAnimation"
    )

    Canvas(modifier = modifier.fillMaxWidth().height(26.dp)) {
        val width = size.width
        val height = size.height
        val centerY = height / 2f
        val progressX = (width * progress.coerceIn(0f, 1f))

        val waveAmplitude = 3.5.dp.toPx()
        val waveFrequency = 18.dp.toPx()

        // Inactive track (remaining path)
        drawLine(
            color = trackColor,
            start = Offset(progressX, centerY),
            end = Offset(width, centerY),
            strokeWidth = 4.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Active sine wave path (traveled path)
        if (progressX > 0) {
            val wavePath = Path().apply {
                moveTo(0f, centerY)
                var x = 0f
                while (x <= progressX) {
                    val y = centerY + sin((x / waveFrequency) * 2f * Math.PI.toFloat() + wavePhase) * waveAmplitude
                    lineTo(x, y)
                    x += 2f
                }
            }

            drawPath(
                path = wavePath,
                color = waveColor,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Active location thumb at progress position
        val thumbY = centerY + sin((progressX / waveFrequency) * 2f * Math.PI.toFloat() + wavePhase) * waveAmplitude
        drawCircle(
            color = thumbColor,
            radius = 8.dp.toPx(),
            center = Offset(progressX, thumbY)
        )
        drawCircle(
            color = Color(0xFF120D18),
            radius = 3.5.dp.toPx(),
            center = Offset(progressX, thumbY)
        )
    }
}
