package com.adityapaul.wayfarer.ui.map

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.adityapaul.wayfarer.ui.map.components.ActiveNavigationOverlay
import com.adityapaul.wayfarer.ui.map.components.GeekLogsWindow
import com.adityapaul.wayfarer.ui.map.components.MapControlsOverlay
import com.adityapaul.wayfarer.ui.map.components.RoutePreviewSheet
import com.adityapaul.wayfarer.ui.map.components.SearchOverlay
import com.adityapaul.wayfarer.ui.map.components.SelectedPlaceSheet
import com.adityapaul.wayfarer.utils.LocationShareUtils

@Composable
fun MapScreen(
    modifier: Modifier = Modifier,
    viewModel: MapViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val searchState = uiState.searchState
    val routeState = uiState.routeState
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val isGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onPermissionResult(isGranted, context)
    }

    val isSystemDark = isSystemInDarkTheme()
    val view = LocalView.current
    val isNavigating = routeState.navigationState.isNavigating

    DisposableEffect(view, isNavigating) {
        view.keepScreenOn = isNavigating
        onDispose {
            view.keepScreenOn = false
        }
    }

    LaunchedEffect(isSystemDark) {
        viewModel.initUserPreferences(context, isSystemDark)
        viewModel.initVoiceGuidance(context)
        viewModel.checkAndStartLocation(context)
        viewModel.initRecentSearchRepository(context)
    }

    LaunchedEffect(uiState.userMessage) {
        uiState.userMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissUserMessage()
        }
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Full Screen Vector Map Canvas
            MapViewContainer(
                mapState = uiState,
                onCameraMoved = { lat, lng, zoom ->
                    viewModel.onCameraMoved(lat, lng, zoom)
                },
                modifier = Modifier.fillMaxSize()
            )

            // Search Overlay (Hidden during active turn-by-turn navigation so maneuver banner has focus)
            if (!routeState.navigationState.isNavigating) {
                SearchOverlay(
                    searchState = searchState,
                    routeState = routeState,
                    hasUserLocation = uiState.userLocation != null,
                    onQueryChange = { viewModel.onSearchQueryChange(it) },
                    onSubmitSearch = { viewModel.submitSearch() },
                    onClearSearch = { viewModel.clearSearch() },
                    onStartRoutePlanning = { viewModel.startRoutePlanning() },
                    onCancelRoutePlanning = { viewModel.cancelRoutePlanning() },
                    onSwapOriginAndDestination = { viewModel.swapOriginAndDestination() },
                    onClearOrigin = { viewModel.clearOrigin() },
                    onClearDestination = { viewModel.clearDestination() },
                    onSelectOriginFromCurrentLocation = { viewModel.selectOriginFromCurrentLocation() },
                    onTransportModeSelected = { viewModel.setTransportMode(it) },
                    onSearchResultSelected = { viewModel.onSearchResultSelected(it) },
                    onClearRecentSearches = { viewModel.clearRecentSearches() },
                    onRemoveRecentSearch = { viewModel.removeRecentSearch(it) },
                    onExpandSearchPanel = { viewModel.expandSearchPanel() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .align(Alignment.TopCenter)
                )
            }

            // Active Navigation Overlay (Turn-by-Turn Maneuver Banner + Voice Mute + Off-route)
            ActiveNavigationOverlay(
                activeRoute = routeState.activeRoute,
                navigationState = routeState.navigationState,
                speedUnit = uiState.speedUnit,
                isVoiceGuidanceEnabled = uiState.isVoiceGuidanceEnabled,
                onToggleVoiceGuidance = { viewModel.toggleVoiceGuidance() },
                onRepeatVoiceGuidance = { viewModel.repeatCurrentManeuverVoice() },
                onStopNavigation = { viewModel.stopLiveNavigation() },
                modifier = Modifier.align(Alignment.TopCenter)
            )

            // Floating Map Controls & Speedometer (Anchored at Bottom Right Corner)
            MapControlsOverlay(
                isLocationPermissionGranted = uiState.isLocationPermissionGranted,
                isSettingsOpen = uiState.isSettingsOpen,
                onRecenterLocation = { viewModel.recenterToUserLocation() },
                onRequestPermission = {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                },
                onToggleSettings = { viewModel.toggleSettings() },
                onShareLocation = {
                    val loc = uiState.userLocation
                    if (loc != null) {
                        LocationShareUtils.shareCoordinates(
                            context = context,
                            latitude = loc.latitude,
                            longitude = loc.longitude,
                            locationName = "My Location"
                        )
                    } else {
                        viewModel.setUserMessage("Current GPS location not available")
                    }
                },
                showSpeedometer = uiState.showSpeedometerInFreeDrive || routeState.navigationState.isNavigating,
                currentSpeedFormatted = uiState.currentSpeedFormatted,
                speedProgress = uiState.speedProgress,
                speedUnit = uiState.speedUnit,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = 48.dp)
            )

            // Bottom Sheets: Logs for Geeks, Route Preview Sheet, or Selected Search Place Pin Sheet
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 38.dp)
            ) {
                when {
                    uiState.isGeekLogsOpen -> {
                        GeekLogsWindow(
                            logs = uiState.geekLogs,
                            onClearLogs = { viewModel.clearGeekLogs() },
                            onClose = { viewModel.closeGeekLogs() }
                        )
                    }

                    routeState.isCalculatingRoute || routeState.activeRoute != null -> {
                        RoutePreviewSheet(
                            routeState = routeState,
                            onExpandSheet = { viewModel.expandBottomSheet() },
                            onToggleCollapseSheet = { viewModel.toggleBottomSheetCollapse() },
                            onTransportModeSelected = { viewModel.setTransportMode(it) },
                            onClearRoute = { viewModel.clearRoute() },
                            onStartNavigation = { viewModel.startLiveNavigation() },
                            onStopNavigation = { viewModel.stopLiveNavigation() },
                            speedUnit = uiState.speedUnit
                        )
                    }

                    uiState.selectedPinLocation != null -> {
                        uiState.selectedPinLocation?.let { selected ->
                            SelectedPlaceSheet(
                                selected = selected,
                                onClose = { viewModel.clearSelectedPin() },
                                onGetRoute = {
                                    viewModel.startRoutePlanning()
                                    viewModel.selectDestination(selected)
                                },
                                onShare = {
                                    LocationShareUtils.shareCoordinates(
                                        context = context,
                                        latitude = selected.latitude,
                                        longitude = selected.longitude,
                                        locationName = selected.name
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
