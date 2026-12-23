package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.MaidaanUiState
import com.example.ui.components.HindiEmptyStateCard
import com.example.ui.components.MatchCard

@Composable
fun FavoritesScreen(
    uiState: MaidaanUiState,
    onWatchStream: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleReminder: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val favorites = uiState.favoriteStreams
    val remindersOnly = uiState.reminderStreams.filter { it.id !in uiState.favoriteIds }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("favorites_lazy_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "fav_header") {
                Text(
                    text = "Pasandida & Reminders",
                    style = MaterialTheme.typography.headlineSmall,
                )
            }

            if (favorites.isEmpty() && remindersOnly.isEmpty()) {
                item(key = "fav_empty") {
                    HindiEmptyStateCard(
                        icon = Icons.Filled.FavoriteBorder,
                        title = "Abhi koi match save nahi hai",
                        subtitle = "Match card par Dil (Heart) ya Ghanti (Bell) dabakar apne pasandida matches yahan save karein.",
                    )
                }
            } else {
                if (favorites.isNotEmpty()) {
                    item(key = "fav_section_title") {
                        Text(
                            text = "Pasandida Matches • Favorites (${favorites.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    items(items = favorites, key = { "fav_${it.id}" }) { stream ->
                        MatchCard(
                            stream = stream,
                            isFavorite = true,
                            isReminderSet = stream.id in uiState.reminderIds,
                            onWatchClick = { onWatchStream(stream.id) },
                            onToggleFavorite = { onToggleFavorite(stream.id) },
                            onToggleReminder = { onToggleReminder(stream.id) },
                        )
                    }
                }

                if (remindersOnly.isNotEmpty()) {
                    item(key = "rem_section_title") {
                        Text(
                            text = "Match Reminders (${remindersOnly.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    items(items = remindersOnly, key = { "rem_${it.id}" }) { stream ->
                        MatchCard(
                            stream = stream,
                            isFavorite = false,
                            isReminderSet = true,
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
