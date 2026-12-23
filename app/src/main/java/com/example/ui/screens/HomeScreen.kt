package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ConnectionState
import com.example.ui.MaidaanUiState
import com.example.ui.components.HeroBannerCard
import com.example.ui.components.HindiEmptyStateCard
import com.example.ui.components.MatchCard
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LiveCrimsonDark
import com.example.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    uiState: MaidaanUiState,
    onWatchStream: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleReminder: (String) -> Unit,
    onSeeAllLive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val liveMatches = uiState.liveStreams
    val upcomingMatches = uiState.upcomingStreams

    val showBanner = uiState.settings.isBannerActive && uiState.settings.bannerUrl.isNotBlank()
    val bannerLinkUrl = uiState.settings.bannerLinkUrl.trim()
    val bannerStreamId = uiState.settings.bannerStreamId
        .takeIf { id -> id.isNotBlank() && uiState.streams.any { it.id == id } }

    val onBannerClick: (() -> Unit)? = when {
        bannerLinkUrl.startsWith("http://", ignoreCase = true) ||
            bannerLinkUrl.startsWith("https://", ignoreCase = true) -> {
            {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(bannerLinkUrl)))
                }
            }
        }
        bannerStreamId != null -> {
            { onWatchStream(bannerStreamId) }
        }
        else -> null
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("home_lazy_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (showBanner) {
                item(key = "hero_banner") {
                    HeroBannerCard(
                        settings = uiState.settings,
                        onBannerClick = onBannerClick,
                    )
                }
            }

            when {
                uiState.streamsState == ConnectionState.LOADING && uiState.streams.isEmpty() -> {
                    item(key = "loading_state") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(color = EmeraldPrimary)
                            Text(
                                text = "Live matches load ho rahe hain...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                    }
                }

                uiState.streamsState == ConnectionState.ERROR && uiState.streams.isEmpty() -> {
                    item(key = "error_state") {
                        HindiEmptyStateCard(
                            icon = Icons.Filled.CloudOff,
                            title = "Server se connect nahi ho paya",
                            subtitle = "Kripya apna internet connection check karein, data apne aap update hoga.",
                        )
                    }
                }

                uiState.streams.isEmpty() -> {
                    item(key = "empty_state") {
                        HindiEmptyStateCard(
                            icon = Icons.Filled.LiveTv,
                            title = "Abhi koi live match nahi hai",
                            subtitle = "Naye live aur aane wale matches yahin real-time dikhenge.",
                        )
                    }
                }

                else -> {
                    if (liveMatches.isNotEmpty()) {
                        item(key = "live_header") {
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
                                        text = "Abhi Live • Live Now",
                                        style = MaterialTheme.typography.headlineSmall,
                                    )
                                    Surface(
                                        color = LiveCrimsonDark,
                                        shape = MaterialTheme.shapes.small,
                                    ) {
                                        Text(
                                            text = "${liveMatches.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = LiveCrimson,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                if (liveMatches.size > 2) {
                                    Surface(
                                        onClick = onSeeAllLive,
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = MaterialTheme.shapes.small,
                                    ) {
                                        Text(
                                            text = "Sab Dekhein",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = EmeraldPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        }

                        items(items = liveMatches, key = { "live_${it.id}" }) { stream ->
                            MatchCard(
                                stream = stream,
                                isFavorite = stream.id in uiState.favoriteIds,
                                isReminderSet = stream.id in uiState.reminderIds,
                                onWatchClick = { onWatchStream(stream.id) },
                                onToggleFavorite = { onToggleFavorite(stream.id) },
                                onToggleReminder = { onToggleReminder(stream.id) },
                            )
                        }
                    } else {
                        item(key = "no_live_only_upcoming") {
                            HindiEmptyStateCard(
                                icon = Icons.Filled.LiveTv,
                                title = "Abhi koi match live nahi chal raha",
                                subtitle = "Neeche aane wale matches dekhein ya bell icon se reminder lagayein.",
                            )
                        }
                    }

                    if (upcomingMatches.isNotEmpty()) {
                        item(key = "upcoming_header") {
                            Text(
                                text = "Aane Wale Matches • Upcoming",
                                style = MaterialTheme.typography.headlineSmall,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }

                        items(items = upcomingMatches, key = { "upcoming_${it.id}" }) { stream ->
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
