package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ConnectionState
import com.example.ui.MaidaanUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MatchCard
import com.example.ui.components.MatchSearchBar
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextSecondary

private enum class LiveFilter(val label: String) {
    LIVE_ONLY("Live Now"),
    ALL("All Matches"),
    UPCOMING("Upcoming"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveScreen(
    uiState: MaidaanUiState,
    onWatchStream: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleReminder: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit = {},
    onRefresh: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var selectedFilter by rememberSaveable { mutableStateOf(LiveFilter.LIVE_ONLY) }
    val hasSearch = uiState.searchQuery.isNotBlank()

    val baseStreams = when (selectedFilter) {
        LiveFilter.LIVE_ONLY -> uiState.liveStreams
        LiveFilter.ALL -> uiState.streams
        LiveFilter.UPCOMING -> uiState.upcomingStreams
    }
    val filteredStreams = baseStreams.filter { it.matchesSearch(uiState.searchQuery) }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .testTag("live_lazy_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "live_filter_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Live Match Center",
                                    style = MaterialTheme.typography.headlineSmall,
                                )
                                if (uiState.refreshFeedbackMessage != null) {
                                    Surface(
                                        color = ElevatedSurface,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f)),
                                        modifier = Modifier.testTag("live_refresh_feedback"),
                                    ) {
                                        Text(
                                            text = uiState.refreshFeedbackMessage,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }

                            Surface(
                                onClick = onRefresh,
                                color = CardSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, BorderHairline),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("live_refresh_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "Refresh matches",
                                        tint = EmeraldPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Refresh",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldPrimary,
                                    )
                                }
                            }
                        }

                        MatchSearchBar(
                            query = uiState.searchQuery,
                            onQueryChange = onSearchQueryChange,
                            testTagPrefix = "live_search",
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LiveFilter.entries.forEach { filter ->
                                val selected = selectedFilter == filter
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedFilter = filter },
                                    label = {
                                        Text(
                                            text = filter.label,
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = CardSurface,
                                        labelColor = TextSecondary,
                                        selectedContainerColor = EmeraldPrimary,
                                        selectedLabelColor = ObsidianBg,
                                    ),
                                    modifier = Modifier.testTag("live_filter_${filter.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }

                when {
                    uiState.streamsState == ConnectionState.LOADING && uiState.streams.isEmpty() -> {
                        item(key = "live_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = EmeraldPrimary)
                            }
                        }
                    }

                    uiState.streamsState == ConnectionState.ERROR && uiState.streams.isEmpty() -> {
                        item(key = "live_error") {
                            EmptyStateCard(
                                icon = Icons.Filled.CloudOff,
                                title = "Network unavailable",
                                subtitle = "Check your internet connection. Matches will appear automatically once the server responds.",
                            )
                        }
                    }

                    hasSearch && filteredStreams.isEmpty() -> {
                        item(key = "live_search_empty") {
                            EmptyStateCard(
                                icon = Icons.Filled.SearchOff,
                                title = "No matches found",
                                subtitle = "Try another team, league, or match name, or switch filter tabs.",
                            )
                        }
                    }

                    filteredStreams.isEmpty() -> {
                        item(key = "live_empty") {
                            val (title, subtitle) = when (selectedFilter) {
                                LiveFilter.LIVE_ONLY -> "No live streams right now" to
                                    "Select 'All Matches' or 'Upcoming' to view scheduled fixtures."
                                LiveFilter.UPCOMING -> "No upcoming matches scheduled" to
                                    "New fixtures will appear here as soon as they are added."
                                LiveFilter.ALL -> "No matches available right now" to
                                    "Stay tuned — new matches will be listed here soon."
                            }
                            EmptyStateCard(
                                icon = Icons.Filled.LiveTv,
                                title = title,
                                subtitle = subtitle,
                            )
                        }
                    }

                    else -> {
                        items(items = filteredStreams, key = { it.id }) { stream ->
                            MatchCard(
                                stream = stream,
                                isFavorite = stream.id in uiState.favoriteIds,
                                isReminderSet = stream.id in uiState.reminderIds,
                                onWatchClick = { onWatchStream(stream.id) },
                                onToggleFavorite = { onToggleFavorite(stream.id) },
                                onToggleReminder = { onToggleReminder(stream.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}
