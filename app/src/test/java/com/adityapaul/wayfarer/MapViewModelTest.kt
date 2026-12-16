package com.adityapaul.wayfarer

import com.adityapaul.wayfarer.data.route.RouteRepository
import com.adityapaul.wayfarer.data.route.RouteResult
import com.adityapaul.wayfarer.data.search.GeocodingRepository
import com.adityapaul.wayfarer.data.search.SearchResult
import com.adityapaul.wayfarer.ui.map.MapStyleType
import com.adityapaul.wayfarer.ui.map.MapViewModel
import com.adityapaul.wayfarer.ui.map.RouteSelectionStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.maplibre.android.geometry.LatLng

@OptIn(ExperimentalCoroutinesApi::class)
class MapViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeGeocodingRepository: FakeGeocodingRepository
    private lateinit var fakeRouteRepository: FakeRouteRepository
    private lateinit var viewModel: MapViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeGeocodingRepository = FakeGeocodingRepository()
        fakeRouteRepository = FakeRouteRepository()
        viewModel = MapViewModel(
            geocodingRepository = fakeGeocodingRepository,
            routeRepository = fakeRouteRepository
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialCoordinates_pointToKolkata() {
        val state = viewModel.uiState.value
        assertEquals(22.5726, state.latitude, 0.0001)
        assertEquals(88.3639, state.longitude, 0.0001)
        assertEquals(12.0, state.zoom, 0.0001)
        assertEquals(MapStyleType.LIGHT, state.styleType)
        assertNull(state.userLocation)
        assertNull(state.selectedPinLocation)
        assertEquals(RouteSelectionStep.NONE, state.routeState.step)
        assertNull(state.routeState.activeRoute)
    }

    @Test
    fun startRoutePlanning_transitionsToSelectOrigin() {
        viewModel.startRoutePlanning()
        val routeState = viewModel.uiState.value.routeState
        assertEquals(RouteSelectionStep.SELECT_ORIGIN, routeState.step)
        assertNull(routeState.origin)
        assertNull(routeState.destination)
        assertTrue(viewModel.uiState.value.searchState.isExpanded)
    }

    @Test
    fun selectOrigin_transitionsToSelectDest_keepsSearchExpandedForDestination() {
        val origin = SearchResult(1L, "Howrah Bridge", "Howrah, WB", "Bridge", 22.5851, 88.3468)
        viewModel.startRoutePlanning()
        viewModel.selectOrigin(origin)

        val state = viewModel.uiState.value
        assertEquals(RouteSelectionStep.SELECT_DEST, state.routeState.step)
        assertEquals("Howrah Bridge", state.routeState.origin?.name)
        assertTrue(state.searchState.isExpanded)
    }

    @Test
    fun selectOriginAndDestination_calculatesOsrmRoute() = runTest {
        val origin = SearchResult(
            id = 1L,
            name = "Howrah Bridge",
            address = "Howrah, WB",
            category = "Bridge",
            latitude = 22.5851,
            longitude = 88.3468
        )
        val destination = SearchResult(
            id = 2L,
            name = "Victoria Memorial",
            address = "Queen's Way, Kolkata",
            category = "Museum",
            latitude = 22.5448,
            longitude = 88.3425
        )

        val routePoints = listOf(
            LatLng(22.5851, 88.3468),
            LatLng(22.5600, 88.3500),
            LatLng(22.5448, 88.3425)
        )
        fakeRouteRepository.routeResult = Result.success(
            RouteResult(
                originName = "Howrah Bridge",
                destinationName = "Victoria Memorial",
                points = routePoints,
                distanceMeters = 5400.0,
                durationSeconds = 720.0
            )
        )

        viewModel.startRoutePlanning()
        viewModel.selectOrigin(origin)

        val stateAfterOrigin = viewModel.uiState.value
        assertEquals(RouteSelectionStep.SELECT_DEST, stateAfterOrigin.routeState.step)
        assertEquals("Howrah Bridge", stateAfterOrigin.routeState.origin?.name)

        viewModel.selectDestination(destination)
        testDispatcher.scheduler.advanceUntilIdle()

        val finalState = viewModel.uiState.value
        assertEquals(RouteSelectionStep.NONE, finalState.routeState.step)
        assertFalse(finalState.routeState.isCalculatingRoute)

        val activeRoute = finalState.routeState.activeRoute
        assertNotNull(activeRoute)
        assertEquals("Howrah Bridge", activeRoute?.originName)
        assertEquals("Victoria Memorial", activeRoute?.destinationName)
        assertEquals(3, activeRoute?.points?.size)
        assertEquals("5.4 km", activeRoute?.formattedDistance())
        assertEquals("12 mins", activeRoute?.formattedDuration())
    }

    @Test
    fun swapOriginAndDestination_swapsOriginAndDest() = runTest {
        val origin = SearchResult(1L, "Howrah Bridge", "Howrah", "Bridge", 22.5851, 88.3468)
        val destination = SearchResult(2L, "Victoria Memorial", "Kolkata", "Museum", 22.5448, 88.3425)

        fakeRouteRepository.routeResult = Result.success(
            RouteResult("Victoria Memorial", "Howrah Bridge", listOf(LatLng(22.5448, 88.3425), LatLng(22.5851, 88.3468)), 5400.0, 720.0)
        )

        viewModel.startRoutePlanning()
        viewModel.selectOrigin(origin)
        viewModel.selectDestination(destination)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.swapOriginAndDestination()
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Victoria Memorial", state.routeState.origin?.name)
        assertEquals("Howrah Bridge", state.routeState.destination?.name)
    }

    @Test
    fun clearOrigin_clearsOriginAndResetsStep() {
        val origin = SearchResult(1L, "Origin", "O", null, 22.5, 88.3)
        viewModel.startRoutePlanning()
        viewModel.selectOrigin(origin)

        viewModel.clearOrigin()

        val routeState = viewModel.uiState.value.routeState
        assertNull(routeState.origin)
        assertEquals(RouteSelectionStep.SELECT_ORIGIN, routeState.step)
    }

    @Test
    fun clearDestination_clearsDestinationAndResetsStep() {
        val origin = SearchResult(1L, "Origin", "O", null, 22.5, 88.3)
        val dest = SearchResult(2L, "Dest", "D", null, 22.6, 88.4)
        viewModel.startRoutePlanning()
        viewModel.selectOrigin(origin)
        viewModel.selectDestination(dest)

        viewModel.clearDestination()

        val routeState = viewModel.uiState.value.routeState
        assertNull(routeState.destination)
        assertEquals(RouteSelectionStep.SELECT_DEST, routeState.step)
    }

    @Test
    fun calculateRoute_failure_setsRouteError() = runTest {
        val origin = SearchResult(
            id = 1L,
            name = "Origin",
            address = "Origin Address",
            category = null,
            latitude = 22.5851,
            longitude = 88.3468
        )
        val destination = SearchResult(
            id = 2L,
            name = "Dest",
            address = "Dest Address",
            category = null,
            latitude = 22.5448,
            longitude = 88.3425
        )

        fakeRouteRepository.routeResult = Result.failure(Exception("OSRM Route Service Timeout"))

        viewModel.startRoutePlanning()
        viewModel.selectOrigin(origin)
        viewModel.selectDestination(destination)
        testDispatcher.scheduler.advanceUntilIdle()

        val routeState = viewModel.uiState.value.routeState
        assertFalse(routeState.isCalculatingRoute)
        assertNull(routeState.activeRoute)
        assertEquals("OSRM Route Service Timeout", routeState.routeError)
    }

    @Test
    fun clearRoute_resetsRouteState() = runTest {
        val origin = SearchResult(1L, "O", "O", null, 22.5, 88.3)
        val destination = SearchResult(2L, "D", "D", null, 22.6, 88.4)
        fakeRouteRepository.routeResult = Result.success(
            RouteResult("O", "D", listOf(LatLng(22.5, 88.3), LatLng(22.6, 88.4)), 1000.0, 600.0)
        )

        viewModel.startRoutePlanning()
        viewModel.selectOrigin(origin)
        viewModel.selectDestination(destination)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.clearRoute()

        val routeState = viewModel.uiState.value.routeState
        assertNull(routeState.activeRoute)
        assertEquals(RouteSelectionStep.NONE, routeState.step)
    }

    @Test
    fun submitSearch_emptyQuery_showsErrorMessage() {
        viewModel.onSearchQueryChange("   ")
        viewModel.submitSearch()

        val searchState = viewModel.uiState.value.searchState
        assertEquals("Please enter a location or place to search.", searchState.errorMessage)
        assertTrue(searchState.hasSearched)
    }

    @Test
    fun submitSearch_validQuery_updatesResults() = runTest {
        val samplePlaces = listOf(
            SearchResult(
                id = 101L,
                name = "Howrah Bridge",
                address = "Howrah, West Bengal, India",
                category = "Bridge",
                latitude = 22.5851,
                longitude = 88.3468
            )
        )
        fakeGeocodingRepository.searchResults = Result.success(samplePlaces)

        viewModel.onSearchQueryChange("Howrah Bridge")
        viewModel.submitSearch()
        testDispatcher.scheduler.advanceUntilIdle()

        val searchState = viewModel.uiState.value.searchState
        assertFalse(searchState.isSearching)
        assertEquals(1, searchState.results.size)
        assertEquals("Howrah Bridge", searchState.results.first().name)
        assertNull(searchState.errorMessage)
    }

    @Test
    fun zoomIn_increasesZoomLevel() {
        viewModel.zoomIn()
        assertEquals(13.0, viewModel.uiState.value.zoom, 0.0001)
    }

    @Test
    fun zoomOut_decreasesZoomLevel() {
        viewModel.zoomOut()
        assertEquals(11.0, viewModel.uiState.value.zoom, 0.0001)
    }

    @Test
    fun recenterToKolkata_resetsCameraPosition() {
        viewModel.onCameraMoved(10.0, 10.0, 5.0)
        viewModel.recenterToKolkata()

        val state = viewModel.uiState.value
        assertEquals(22.5726, state.latitude, 0.0001)
        assertEquals(88.3639, state.longitude, 0.0001)
        assertEquals(12.0, state.zoom, 0.0001)
    }

    @Test
    fun toggleStyle_cyclesMapStyles() {
        assertEquals(MapStyleType.LIGHT, viewModel.uiState.value.styleType)
        viewModel.toggleStyle()
        assertEquals(MapStyleType.DARK, viewModel.uiState.value.styleType)
        viewModel.toggleStyle()
        assertEquals(MapStyleType.LIBRE, viewModel.uiState.value.styleType)
        viewModel.toggleStyle()
        assertEquals(MapStyleType.LIGHT, viewModel.uiState.value.styleType)
    }

    @Test
    fun toggleSettings_opensAndClosesSettingsPage() {
        assertFalse(viewModel.uiState.value.isSettingsOpen)
        viewModel.toggleSettings()
        assertTrue(viewModel.uiState.value.isSettingsOpen)
        viewModel.toggleSettings()
        assertFalse(viewModel.uiState.value.isSettingsOpen)
    }

    @Test
    fun openAndCloseSettings_managesSettingsNavigationState() {
        assertFalse(viewModel.uiState.value.isSettingsOpen)
        viewModel.openSettings()
        assertTrue(viewModel.uiState.value.isSettingsOpen)
        viewModel.closeSettings()
        assertFalse(viewModel.uiState.value.isSettingsOpen)
    }

    @Test
    fun setThemeMode_updatesThemeAndMapStyle() {
        viewModel.setThemeMode(com.adityapaul.wayfarer.ui.theme.AppThemeMode.DARK)
        assertEquals(com.adityapaul.wayfarer.ui.theme.AppThemeMode.DARK, viewModel.uiState.value.themeMode)
        assertEquals(MapStyleType.DARK, viewModel.uiState.value.styleType)
    }

    @Test
    fun setColorPalette_updatesAccentPalette() {
        viewModel.setColorPalette(com.adityapaul.wayfarer.ui.theme.AppColorPalette.CYAN_OCEAN)
        assertEquals(com.adityapaul.wayfarer.ui.theme.AppColorPalette.CYAN_OCEAN, viewModel.uiState.value.colorPalette)
    }

    @Test
    fun toggleDynamicColor_updatesDynamicColorState() {
        assertFalse(viewModel.uiState.value.useDynamicColor)
        viewModel.toggleDynamicColor(true)
        assertTrue(viewModel.uiState.value.useDynamicColor)
    }

    @Test
    fun setLocationUpdateInterval_updatesIntervalStateAndClamps() {
        assertEquals(3, viewModel.uiState.value.locationUpdateIntervalSeconds)
        viewModel.setLocationUpdateInterval(5)
        assertEquals(5, viewModel.uiState.value.locationUpdateIntervalSeconds)

        // Clamping check
        viewModel.setLocationUpdateInterval(0)
        assertEquals(1, viewModel.uiState.value.locationUpdateIntervalSeconds)

        viewModel.setLocationUpdateInterval(10)
        assertEquals(8, viewModel.uiState.value.locationUpdateIntervalSeconds)
    }

    @Test
    fun setTransportMode_recalculatesRouteWithNewProfile() = runTest {
        val origin = SearchResult(1L, "Howrah Bridge", "H", null, 22.5851, 88.3468)
        val destination = SearchResult(2L, "Victoria Memorial", "V", null, 22.5448, 88.3425)

        fakeRouteRepository.routeResult = Result.success(
            RouteResult("Howrah Bridge", "Victoria Memorial", listOf(LatLng(22.5851, 88.3468), LatLng(22.5448, 88.3425)), 5400.0, 720.0, com.adityapaul.wayfarer.data.route.TransportMode.DRIVING)
        )

        viewModel.startRoutePlanning()
        viewModel.selectOrigin(origin)
        viewModel.selectDestination(destination)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(com.adityapaul.wayfarer.data.route.TransportMode.DRIVING, viewModel.uiState.value.routeState.transportMode)
        assertEquals(com.adityapaul.wayfarer.data.route.TransportMode.DRIVING, fakeRouteRepository.lastRequestedTransportMode)

        // Switch to WALKING
        viewModel.setTransportMode(com.adityapaul.wayfarer.data.route.TransportMode.WALKING)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(com.adityapaul.wayfarer.data.route.TransportMode.WALKING, viewModel.uiState.value.routeState.transportMode)
        assertEquals(com.adityapaul.wayfarer.data.route.TransportMode.WALKING, fakeRouteRepository.lastRequestedTransportMode)
    }

    @Test
    fun userPreferences_areSavedAndLoadedPersistently() {
        val fakePrefsRepo = FakeUserPreferencesRepository()
        val testViewModel = MapViewModel(
            geocodingRepository = fakeGeocodingRepository,
            routeRepository = fakeRouteRepository,
            userPreferencesRepository = fakePrefsRepo
        )

        testViewModel.setThemeMode(com.adityapaul.wayfarer.ui.theme.AppThemeMode.DARK)
        testViewModel.setColorPalette(com.adityapaul.wayfarer.ui.theme.AppColorPalette.EMERALD_MINT)
        testViewModel.toggleDynamicColor(true)
        testViewModel.setLocationUpdateInterval(6)

        assertEquals(com.adityapaul.wayfarer.ui.theme.AppThemeMode.DARK, fakePrefsRepo.preferences.themeMode)
        assertEquals(com.adityapaul.wayfarer.ui.theme.AppColorPalette.EMERALD_MINT, fakePrefsRepo.preferences.colorPalette)
        assertTrue(fakePrefsRepo.preferences.useDynamicColor)
        assertEquals(6, fakePrefsRepo.preferences.locationUpdateIntervalSeconds)
    }

    @Test
    fun setSpeedUnit_updatesStateAndSavesToPreferences() {
        val fakePrefsRepo = FakeUserPreferencesRepository()
        val testViewModel = MapViewModel(
            geocodingRepository = fakeGeocodingRepository,
            routeRepository = fakeRouteRepository,
            userPreferencesRepository = fakePrefsRepo
        )

        testViewModel.setSpeedUnit(com.adityapaul.wayfarer.data.settings.SpeedUnit.MPH)

        assertEquals(com.adityapaul.wayfarer.data.settings.SpeedUnit.MPH, testViewModel.uiState.value.speedUnit)
        assertEquals(com.adityapaul.wayfarer.data.settings.SpeedUnit.MPH, fakePrefsRepo.preferences.speedUnit)
    }

    @Test
    fun setShowSpeedometerInFreeDrive_updatesStateAndPreferences() {
        val fakePrefsRepo = FakeUserPreferencesRepository()
        val testViewModel = MapViewModel(
            geocodingRepository = fakeGeocodingRepository,
            routeRepository = fakeRouteRepository,
            userPreferencesRepository = fakePrefsRepo
        )

        testViewModel.setShowSpeedometerInFreeDrive(false)

        assertFalse(testViewModel.uiState.value.showSpeedometerInFreeDrive)
        assertFalse(fakePrefsRepo.preferences.showSpeedometerInFreeDrive)
    }

    @Test
    fun setVoiceGuidanceEnabled_updatesStatePersistsAndStopsSpeakerWhenMuted() {
        val fakePrefsRepo = FakeUserPreferencesRepository()
        val fakeSpeaker = FakeVoiceSpeaker()
        val testViewModel = MapViewModel(
            geocodingRepository = fakeGeocodingRepository,
            routeRepository = fakeRouteRepository,
            userPreferencesRepository = fakePrefsRepo,
            voiceSpeaker = fakeSpeaker
        )

        assertTrue(testViewModel.uiState.value.isVoiceGuidanceEnabled)
        testViewModel.setVoiceGuidanceEnabled(false)

        assertFalse(testViewModel.uiState.value.isVoiceGuidanceEnabled)
        assertFalse(fakePrefsRepo.preferences.isVoiceGuidanceEnabled)
        assertTrue(fakeSpeaker.stopCalledCount > 0)

        testViewModel.toggleVoiceGuidance()
        assertTrue(testViewModel.uiState.value.isVoiceGuidanceEnabled)
        assertTrue(fakePrefsRepo.preferences.isVoiceGuidanceEnabled)
    }

    @Test
    fun startLiveNavigation_setsInitialManeuverAndSpeaksWhenVoiceEnabled() = runTest {
        val fakeSpeaker = FakeVoiceSpeaker()
        val testViewModel = MapViewModel(
            geocodingRepository = fakeGeocodingRepository,
            routeRepository = fakeRouteRepository,
            voiceSpeaker = fakeSpeaker
        )

        val p0 = LatLng(22.5700, 88.3600)
        val p1 = LatLng(22.5730, 88.3600) // ~333m north
        val p2 = LatLng(22.5730, 88.3630) // ~308m east
        val steps = listOf(
            com.adityapaul.wayfarer.data.route.RouteStep(
                index = 0,
                instruction = "Head north on Strand Road",
                shortInstruction = "Head north",
                streetName = "Strand Road",
                distanceMeters = 333.0,
                durationSeconds = 40.0,
                maneuverLocation = p0,
                maneuverType = com.adityapaul.wayfarer.data.route.ManeuverType.DEPART,
                maneuverModifier = com.adityapaul.wayfarer.data.route.ManeuverModifier.NONE,
                routePointStartIndex = 0,
                cumulativeDistanceStartMeters = 0.0,
                cumulativeDistanceEndMeters = 333.0
            ),
            com.adityapaul.wayfarer.data.route.RouteStep(
                index = 1,
                instruction = "Turn right onto MG Road",
                shortInstruction = "Turn right",
                streetName = "MG Road",
                distanceMeters = 308.0,
                durationSeconds = 35.0,
                maneuverLocation = p1,
                maneuverType = com.adityapaul.wayfarer.data.route.ManeuverType.TURN,
                maneuverModifier = com.adityapaul.wayfarer.data.route.ManeuverModifier.RIGHT,
                routePointStartIndex = 1,
                cumulativeDistanceStartMeters = 333.0,
                cumulativeDistanceEndMeters = 641.0
            ),
            com.adityapaul.wayfarer.data.route.RouteStep(
                index = 2,
                instruction = "Arrive at Destination",
                shortInstruction = "Arrive",
                streetName = "Destination",
                distanceMeters = 0.0,
                durationSeconds = 0.0,
                maneuverLocation = p2,
                maneuverType = com.adityapaul.wayfarer.data.route.ManeuverType.ARRIVE,
                maneuverModifier = com.adityapaul.wayfarer.data.route.ManeuverModifier.NONE,
                routePointStartIndex = 2,
                cumulativeDistanceStartMeters = 641.0,
                cumulativeDistanceEndMeters = 641.0
            )
        )

        fakeRouteRepository.routeResult = Result.success(
            RouteResult(
                originName = "Start",
                destinationName = "Destination",
                points = listOf(p0, p1, p2),
                distanceMeters = 641.0,
                durationSeconds = 75.0,
                steps = steps
            )
        )

        testViewModel.startRoutePlanning()
        testViewModel.selectOrigin(SearchResult(1L, "Start", "S", null, p0.latitude, p0.longitude))
        testViewModel.selectDestination(SearchResult(2L, "Destination", "D", null, p2.latitude, p2.longitude))
        testDispatcher.scheduler.advanceUntilIdle()

        testViewModel.startLiveNavigation()

        val navState = testViewModel.uiState.value.routeState.navigationState
        assertTrue(navState.isNavigating)
        assertEquals("Turn right onto MG Road", navState.currentManeuver?.instruction)
        assertEquals("Arrive at Destination", navState.nextManeuver?.instruction)
        assertTrue(fakeSpeaker.spokenTexts.isNotEmpty())
        assertTrue(fakeSpeaker.spokenTexts.last().contains("Starting navigation to Destination"))
    }

    @Test
    fun processCoordinateNavigation_advancesStepsAndAnnouncesArrival() = runTest {
        val fakeSpeaker = FakeVoiceSpeaker()
        val testViewModel = MapViewModel(
            geocodingRepository = fakeGeocodingRepository,
            routeRepository = fakeRouteRepository,
            voiceSpeaker = fakeSpeaker
        )

        val p0 = LatLng(22.5700, 88.3600)
        val p1 = LatLng(22.5730, 88.3600) // ~333m north
        val p2 = LatLng(22.5730, 88.3630) // ~308m east
        val steps = listOf(
            com.adityapaul.wayfarer.data.route.RouteStep(
                index = 0,
                instruction = "Head north on Strand Road",
                shortInstruction = "Head north",
                streetName = "Strand Road",
                distanceMeters = 333.0,
                durationSeconds = 40.0,
                maneuverLocation = p0,
                maneuverType = com.adityapaul.wayfarer.data.route.ManeuverType.DEPART,
                maneuverModifier = com.adityapaul.wayfarer.data.route.ManeuverModifier.NONE,
                routePointStartIndex = 0,
                cumulativeDistanceStartMeters = 0.0,
                cumulativeDistanceEndMeters = 333.0
            ),
            com.adityapaul.wayfarer.data.route.RouteStep(
                index = 1,
                instruction = "Turn right onto MG Road",
                shortInstruction = "Turn right",
                streetName = "MG Road",
                distanceMeters = 308.0,
                durationSeconds = 35.0,
                maneuverLocation = p1,
                maneuverType = com.adityapaul.wayfarer.data.route.ManeuverType.TURN,
                maneuverModifier = com.adityapaul.wayfarer.data.route.ManeuverModifier.RIGHT,
                routePointStartIndex = 1,
                cumulativeDistanceStartMeters = 333.0,
                cumulativeDistanceEndMeters = 641.0
            ),
            com.adityapaul.wayfarer.data.route.RouteStep(
                index = 2,
                instruction = "Arrive at Destination",
                shortInstruction = "Arrive",
                streetName = "Destination",
                distanceMeters = 0.0,
                durationSeconds = 0.0,
                maneuverLocation = p2,
                maneuverType = com.adityapaul.wayfarer.data.route.ManeuverType.ARRIVE,
                maneuverModifier = com.adityapaul.wayfarer.data.route.ManeuverModifier.NONE,
                routePointStartIndex = 2,
                cumulativeDistanceStartMeters = 641.0,
                cumulativeDistanceEndMeters = 641.0
            )
        )

        fakeRouteRepository.routeResult = Result.success(
            RouteResult(
                originName = "Start",
                destinationName = "Destination",
                points = listOf(p0, p1, p2),
                distanceMeters = 641.0,
                durationSeconds = 75.0,
                steps = steps
            )
        )

        testViewModel.startRoutePlanning()
        testViewModel.selectOrigin(SearchResult(1L, "Start", "S", null, p0.latitude, p0.longitude))
        testViewModel.selectDestination(SearchResult(2L, "Destination", "D", null, p2.latitude, p2.longitude))
        testDispatcher.scheduler.advanceUntilIdle()

        testViewModel.startLiveNavigation()
        fakeSpeaker.spokenTexts.clear()

        // 1. Approach first turn (~22m before p1)
        testViewModel.processCoordinateNavigation(22.5728, 88.3600)
        var navState = testViewModel.uiState.value.routeState.navigationState
        assertEquals(0, navState.currentStepIndex)
        assertEquals("Turn right onto MG Road", navState.currentManeuver?.instruction)
        assertTrue(fakeSpeaker.spokenTexts.any { it.contains("Turn right onto MG Road") })

        // 2. Turn onto MG Road (segment 1)
        fakeSpeaker.spokenTexts.clear()
        testViewModel.processCoordinateNavigation(22.5730, 88.3610)
        navState = testViewModel.uiState.value.routeState.navigationState
        assertEquals(1, navState.currentStepIndex)
        assertEquals("Arrive at Destination", navState.currentManeuver?.instruction)
        assertNull(navState.nextManeuver)
        assertFalse(navState.hasArrived)

        // 3. Arrive within 25m of destination p2
        fakeSpeaker.spokenTexts.clear()
        testViewModel.processCoordinateNavigation(22.5730, 88.36295)
        navState = testViewModel.uiState.value.routeState.navigationState
        assertTrue(navState.hasArrived)
        assertTrue(fakeSpeaker.spokenTexts.any { it.contains("You have arrived at Destination") })

        // 4. Subsequent update at arrival should NOT repeat arrival announcement
        fakeSpeaker.spokenTexts.clear()
        testViewModel.processCoordinateNavigation(22.5730, 88.3630)
        assertTrue(fakeSpeaker.spokenTexts.isEmpty())
    }
}

private class FakeVoiceSpeaker : com.adityapaul.wayfarer.data.route.VoiceSpeaker {
    val spokenTexts = mutableListOf<String>()
    var stopCalledCount = 0
    var shutdownCalledCount = 0

    override fun speak(text: String, flush: Boolean) {
        spokenTexts.add(text)
    }

    override fun stop() {
        stopCalledCount++
    }

    override fun shutdown() {
        shutdownCalledCount++
    }
}

private class FakeUserPreferencesRepository : com.adityapaul.wayfarer.data.settings.UserPreferencesRepository {
    var preferences = com.adityapaul.wayfarer.data.settings.UserPreferences()

    override fun getUserPreferences(): com.adityapaul.wayfarer.data.settings.UserPreferences = preferences

    override fun saveThemeMode(themeMode: com.adityapaul.wayfarer.ui.theme.AppThemeMode) {
        preferences = preferences.copy(themeMode = themeMode)
    }

    override fun saveColorPalette(colorPalette: com.adityapaul.wayfarer.ui.theme.AppColorPalette) {
        preferences = preferences.copy(colorPalette = colorPalette)
    }

    override fun saveUseDynamicColor(useDynamicColor: Boolean) {
        preferences = preferences.copy(useDynamicColor = useDynamicColor)
    }

    override fun saveLocationUpdateIntervalSeconds(intervalSeconds: Int) {
        preferences = preferences.copy(locationUpdateIntervalSeconds = intervalSeconds)
    }

    override fun saveMapStyleType(mapStyleType: MapStyleType) {
        preferences = preferences.copy(mapStyleType = mapStyleType)
    }

    override fun saveSpeedUnit(speedUnit: com.adityapaul.wayfarer.data.settings.SpeedUnit) {
        preferences = preferences.copy(speedUnit = speedUnit)
    }

    override fun saveShowSpeedometerInFreeDrive(show: Boolean) {
        preferences = preferences.copy(showSpeedometerInFreeDrive = show)
    }

    override fun saveVoiceGuidanceEnabled(enabled: Boolean) {
        preferences = preferences.copy(isVoiceGuidanceEnabled = enabled)
    }
}

private class FakeGeocodingRepository : GeocodingRepository {
    var searchResults: Result<List<SearchResult>> = Result.success(emptyList())

    override suspend fun searchPlaces(query: String): Result<List<SearchResult>> {
        return searchResults
    }
}

private class FakeRouteRepository : RouteRepository {
    var routeResult: Result<RouteResult> = Result.failure(Exception("Not set"))
    var lastRequestedTransportMode: com.adityapaul.wayfarer.data.route.TransportMode? = null

    override suspend fun calculateRoute(
        originName: String,
        originLat: Double,
        originLng: Double,
        destinationName: String,
        destLat: Double,
        destLng: Double,
        transportMode: com.adityapaul.wayfarer.data.route.TransportMode
    ): Result<RouteResult> {
        lastRequestedTransportMode = transportMode
        return routeResult
    }
}
