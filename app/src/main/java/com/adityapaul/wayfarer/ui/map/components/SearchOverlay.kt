package com.adityapaul.wayfarer.ui.map.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.adityapaul.wayfarer.data.route.TransportMode
import com.adityapaul.wayfarer.data.search.SearchResult
import com.adityapaul.wayfarer.ui.components.CircularIconButton
import com.adityapaul.wayfarer.ui.map.RouteSelectionStep
import com.adityapaul.wayfarer.ui.map.RouteState
import com.adityapaul.wayfarer.ui.map.SearchState

@Composable
fun SearchOverlay(
    searchState: SearchState,
    routeState: RouteState,
    hasUserLocation: Boolean,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onStartRoutePlanning: () -> Unit,
    onCancelRoutePlanning: () -> Unit,
    onSwapOriginAndDestination: () -> Unit,
    onClearOrigin: () -> Unit,
    onClearDestination: () -> Unit,
    onSelectOriginFromCurrentLocation: () -> Unit,
    onTransportModeSelected: (TransportMode) -> Unit,
    onSearchResultSelected: (SearchResult) -> Unit,
    onClearRecentSearches: () -> Unit,
    onRemoveRecentSearch: (Long) -> Unit,
    onExpandSearchPanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val keyboardController = LocalSoftwareKeyboardController.current

    Column(modifier = modifier.fillMaxWidth()) {
        if (routeState.step == RouteSelectionStep.NONE) {
            // Material 3 Expressive Floating SearchBar Pill Capsule (58.dp height, CircleShape, surfaceContainerHighest, 1.5.dp border)
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                ) {
                    IconButton(
                        onClick = {
                            keyboardController?.hide()
                            onSubmitSearch()
                        },
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    OutlinedTextField(
                        value = searchState.query,
                        onValueChange = onQueryChange,
                        placeholder = {
                            Text(
                                text = "Search places, roads, landmarks...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                onSubmitSearch()
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    onExpandSearchPanel()
                                }
                            }
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (searchState.query.isNotEmpty()) {
                            IconButton(
                                onClick = onClearSearch,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear Search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        CircularIconButton(
                            icon = Icons.Default.Directions,
                            contentDescription = "Directions",
                            onClick = onStartRoutePlanning,
                            size = 42.dp,
                            iconSize = 20.dp,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            borderColor = null
                        )
                    }
                }
            }
        } else {
            RoutePlanningPanel(
                query = searchState.query,
                routeState = routeState,
                hasUserLocation = hasUserLocation,
                onQueryChange = onQueryChange,
                onSubmitSearch = onSubmitSearch,
                onClearSearch = onClearSearch,
                onCancelRoutePlanning = onCancelRoutePlanning,
                onSwapOriginAndDestination = onSwapOriginAndDestination,
                onClearOrigin = onClearOrigin,
                onClearDestination = onClearDestination,
                onSelectOriginFromCurrentLocation = onSelectOriginFromCurrentLocation,
                onTransportModeSelected = onTransportModeSelected,
                onExpandSearchPanel = onExpandSearchPanel
            )
        }

        val shouldShowDropdown = searchState.isSearching ||
            searchState.errorMessage != null ||
            searchState.results.isNotEmpty() ||
            (searchState.isExpanded && searchState.recentSearches.isNotEmpty())

        AnimatedVisibility(
            visible = shouldShowDropdown,
            enter = fadeIn() + slideInVertically(),
            exit = fadeOut() + slideOutVertically()
        ) {
            SearchResultsPanel(
                searchState = searchState,
                onSearchResultSelected = onSearchResultSelected,
                onClearRecentSearches = onClearRecentSearches,
                onRemoveRecentSearch = onRemoveRecentSearch
            )
        }
    }
}
