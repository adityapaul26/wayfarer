package com.adityapaul.wayfarer.ui.settings

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adityapaul.wayfarer.data.settings.SpeedUnit
import com.adityapaul.wayfarer.ui.components.CircularIconBadge
import com.adityapaul.wayfarer.ui.components.CircularIconButton
import com.adityapaul.wayfarer.ui.components.ExpressiveCardDivider
import com.adityapaul.wayfarer.ui.components.ExpressiveSectionCard
import com.adityapaul.wayfarer.ui.components.ExpressiveSectionLabel
import com.adityapaul.wayfarer.ui.components.ExpressiveSegmentedRow
import com.adityapaul.wayfarer.ui.components.ExpressiveSwitchRow
import com.adityapaul.wayfarer.ui.map.MapState
import com.adityapaul.wayfarer.ui.map.MapViewModel
import com.adityapaul.wayfarer.ui.map.components.GeekLogsWindow
import com.adityapaul.wayfarer.ui.theme.AppColorPalette
import com.adityapaul.wayfarer.ui.theme.AppThemeMode
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    viewModel: MapViewModel,
    onBackClick: () -> Unit = { viewModel.toggleSettings() }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    BackHandler {
        if (uiState.isGeekLogsOpen) {
            viewModel.closeGeekLogs()
        } else {
            onBackClick()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CircularIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Map",
                        onClick = onBackClick,
                        size = 44.dp,
                        iconSize = 22.dp,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.width(16.dp))

                    Text(
                        text = "Settings",
                        fontSize = 40.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-1.5).sp,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                ThemeAppearanceSection(
                    themeMode = uiState.themeMode,
                    useDynamicColor = uiState.useDynamicColor,
                    onSelectThemeMode = { mode, isDark -> viewModel.setThemeMode(mode, isDark) },
                    onToggleDynamicColor = { viewModel.toggleDynamicColor(it) }
                )

                Spacer(modifier = Modifier.height(16.dp))

                NavigationTelemetrySection(
                    uiState = uiState,
                    onIntervalChange = { viewModel.setLocationUpdateInterval(it) },
                    onSpeedUnitChange = { viewModel.setSpeedUnit(it) },
                    onShowSpeedometerChange = { viewModel.setShowSpeedometerInFreeDrive(it) },
                    onVoiceGuidanceChange = { viewModel.setVoiceGuidanceEnabled(it) }
                )

                Spacer(modifier = Modifier.height(16.dp))

                AccentPaletteSection(
                    selectedPalette = uiState.colorPalette,
                    onSelectPalette = { viewModel.setColorPalette(it) }
                )

                Spacer(modifier = Modifier.height(16.dp))

                DeveloperToolsSection(onOpenGeekLogs = { viewModel.openGeekLogs() })

                SettingsFooter()
            }

            if (uiState.isGeekLogsOpen) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 16.dp)
                ) {
                    GeekLogsWindow(
                        logs = uiState.geekLogs,
                        onClearLogs = { viewModel.clearGeekLogs() },
                        onClose = { viewModel.closeGeekLogs() }
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeAppearanceSection(
    themeMode: AppThemeMode,
    useDynamicColor: Boolean,
    onSelectThemeMode: (AppThemeMode, Boolean) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit
) {
    val isSystemDark = isSystemInDarkTheme()

    ExpressiveSectionLabel("THEME & APPEARANCE")
    ExpressiveSectionCard {
        Text(
            text = "Theme Mode",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(12.dp))

        ExpressiveSegmentedRow(
            items = AppThemeMode.entries,
            selectedItem = themeMode,
            onSelect = { onSelectThemeMode(it, isSystemDark) },
            label = { it.displayName },
            icon = { mode ->
                when (mode) {
                    AppThemeMode.SYSTEM -> Icons.Default.SettingsBrightness
                    AppThemeMode.LIGHT -> Icons.Default.LightMode
                    AppThemeMode.DARK -> Icons.Default.DarkMode
                }
            }
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ExpressiveCardDivider()
            ExpressiveSwitchRow(
                title = "Material You Dynamic Color",
                subtitle = "Matches app colors to device wallpaper",
                checked = useDynamicColor,
                onCheckedChange = onToggleDynamicColor,
                checkedIcon = Icons.Default.Check
            )
        }
    }
}

@Composable
private fun NavigationTelemetrySection(
    uiState: MapState,
    onIntervalChange: (Int) -> Unit,
    onSpeedUnitChange: (SpeedUnit) -> Unit,
    onShowSpeedometerChange: (Boolean) -> Unit,
    onVoiceGuidanceChange: (Boolean) -> Unit
) {
    ExpressiveSectionLabel("GPS LOCATION REFRESH RATE")
    ExpressiveSectionCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            CircularIconBadge(
                icon = Icons.Default.Timer,
                contentDescription = "GPS Refresh Rate"
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Position Update Interval",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = when (uiState.locationUpdateIntervalSeconds) {
                        1 -> "Fastest (1s) — High responsiveness, higher battery use"
                        8 -> "Battery Saver (8s) — Low battery consumption"
                        else -> "Balanced (${uiState.locationUpdateIntervalSeconds}s) — Recommended"
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 8.dp)
            ) {
                Text(
                    text = "${uiState.locationUpdateIntervalSeconds}s",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Slider(
            value = uiState.locationUpdateIntervalSeconds.toFloat(),
            onValueChange = { onIntervalChange(it.roundToInt()) },
            valueRange = 1f..8f,
            steps = 6,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            )
        )

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
        ) {
            listOf("1s (Highest)", "3s (Default)", "8s (Battery Saver)").forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        ExpressiveCardDivider()

        Text(
            text = "Speedometer Units",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(10.dp))

        ExpressiveSegmentedRow(
            items = SpeedUnit.entries,
            selectedItem = uiState.speedUnit,
            onSelect = onSpeedUnitChange,
            label = { it.displayName },
            verticalPadding = 10.dp
        )

        ExpressiveCardDivider()

        ExpressiveSwitchRow(
            title = "Show Speedometer in Free Drive",
            subtitle = "Displays live floating speedometer during normal map browsing",
            checked = uiState.showSpeedometerInFreeDrive,
            onCheckedChange = onShowSpeedometerChange,
            checkedIcon = Icons.Default.Speed
        )

        ExpressiveCardDivider()

        ExpressiveSwitchRow(
            title = "Voice Guidance",
            subtitle = "Spoken turn-by-turn instructions and arrival alerts via Text-to-Speech",
            checked = uiState.isVoiceGuidanceEnabled,
            onCheckedChange = onVoiceGuidanceChange,
            checkedIcon = Icons.AutoMirrored.Filled.VolumeUp
        )
    }
}

@Composable
private fun AccentPaletteSection(
    selectedPalette: AppColorPalette,
    onSelectPalette: (AppColorPalette) -> Unit
) {
    ExpressiveSectionLabel("ACCENT COLOR PALETTE")
    ExpressiveSectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppColorPalette.entries.chunked(3).forEach { rowPalettes ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowPalettes.forEach { palette ->
                        PaletteChoiceCard(
                            palette = palette,
                            isSelected = selectedPalette == palette,
                            onSelect = { onSelectPalette(palette) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeveloperToolsSection(
    onOpenGeekLogs: () -> Unit
) {
    ExpressiveSectionLabel("DEVELOPER TOOLS")
    ExpressiveSectionCard(
        contentPadding = 0.dp,
        onClick = onOpenGeekLogs
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            CircularIconBadge(
                icon = Icons.Default.Code,
                contentDescription = "Logs for Geeks",
                size = 42.dp,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Logs for Geeks",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Inspect live REST requests, GPS metrics, and OSRM parameters",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open Logs",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun SettingsFooter() {
    Spacer(modifier = Modifier.height(32.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    Spacer(modifier = Modifier.height(20.dp))

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Wayfarer Maps v2.3.0",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Vector map & turn-by-turn navigation engine",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "© OpenStreetMap contributors, © CARTO, MapLibre GL",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
    }

    Spacer(modifier = Modifier.height(24.dp))
}

@Composable
fun PaletteChoiceCard(
    palette: AppColorPalette,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onSelect)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                shape = CircleShape
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = palette.previewColor,
                modifier = Modifier.size(20.dp)
            ) {
                if (isSelected) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = palette.displayName,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
