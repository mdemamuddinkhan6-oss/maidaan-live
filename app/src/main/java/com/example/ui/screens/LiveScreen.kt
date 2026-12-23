package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.example.ui.components.HindiEmptyStateCard
import com.example.ui.components.MatchCard
import com.example.ui.theme.CardSurface
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private enum class LiveFilter(val label: String) {
    LIVE_ONLY("Abhi Live"),
    ALL("Sabhi Matches"),
    UPCOMING("Aane Wale"),
}

@Composable
fun LiveScreen(
    uiState: MaidaanUiState,
    onWatchStream: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleReminder: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedFilter by rememberSaveable { mutableStateOf(LiveFilter.LIVE_ONLY) }

    val filteredStreams = when (selectedFilter) {
        LiveFilter.LIVE_ONLY -> uiState.liveStreams
        LiveFilter.ALL -> uiState.streams
        LiveFilter.UPCOMING -> uiState.upcomingStreams
    }

    Box(
        modifier = modifier.fillMaxSize(),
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
                    Text(
                        text = "Live Match Center",
                        style = MaterialTheme.typography.headlineSmall,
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
                        HindiEmptyStateCard(
                            icon = Icons.Filled.CloudOff,
                            title = "Network connect nahi ho raha",
                            subtitle = "Internet check karein, server wapas aate hi matches dikhenge.",
                        )
                    }
                }

                filteredStreams.isEmpty() -> {
                    item(key = "live_empty") {
                        val (title, subtitle) = when (selectedFilter) {
                            LiveFilter.LIVE_ONLY -> "Abhi koi live stream nahi hai" to
                                "Aane wale matches dekhne ke liye 'Sabhi Matches' ya 'Aane Wale' chunein."
                            LiveFilter.UPCOMING -> "Koi upcoming match scheduled nahi hai" to
                                "Naye fixtures add hote hi yahan dikhayi denge."
                            LiveFilter.ALL -> "Abhi koi match uplabdh nahi hai" to
                                "Jald hi naye matches shuru honge, bane rahein."
                        }
                        HindiEmptyStateCard(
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
