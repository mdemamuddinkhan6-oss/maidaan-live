package com.example.ui.screens
import androidx.compose.material3.TextButton

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ConnectionState
import com.example.ui.MaidaanUiState
import com.example.ui.components.AnnouncementBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HeroBannerCard
import com.example.ui.components.MatchCard
import com.example.ui.components.MatchSearchBar
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LiveCrimsonDark
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: MaidaanUiState,
    onWatchStream: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleReminder: (String) -> Unit,
    onSeeAllLive: () -> Unit,
    onSearchQueryChange: (String) -> Unit = {},
    onRefresh: () -> Unit = {},
    onOpenWebsite: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val hasSearch = uiState.searchQuery.isNotBlank()
    val liveMatches = uiState.liveStreams.filter { it.matchesSearch(uiState.searchQuery) }
    val upcomingMatches = uiState.upcomingStreams.filter { it.matchesSearch(uiState.searchQuery) }

    val showBanner = uiState.settings.isBannerActive && uiState.settings.bannerUrl.isNotBlank()
    val bannerLinkUrl = uiState.settings.bannerLinkUrl.trim()
    val bannerStreamId = uiState.settings.bannerStreamId
        .takeIf { id -> id.isNotBlank() && uiState.streams.any { it.id == id } }

    val onBannerClick: (() -> Unit)? = when { !bannerStreamId.isNullOrBlank() -> ({ onWatchStream(bannerStreamId) }); !bannerLinkUrl.isNullOrBlank() -> ({ onOpenWebsite(bannerLinkUrl, "Maidaan Live") }); else -> null }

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
                    .testTag("home_lazy_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "home_controls") {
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
                                    text = "Matches",
                                    style = MaterialTheme.typography.headlineSmall,
                                )
                                if (uiState.refreshFeedbackMessage != null) {
                                    Surface(
                                        color = ElevatedSurface,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f)),
                                        modifier = Modifier.testTag("home_refresh_feedback"),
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
                                    .testTag("home_refresh_button"),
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
                            testTagPrefix = "home_search",
                        )
                    }
                }

                item { val socials = listOf("YouTube" to uiState.settings.youtubeUrl, "Instagram" to uiState.settings.instagramUrl, "Telegram" to uiState.settings.telegramUrl, "WhatsApp" to uiState.settings.whatsappUrl).filter { it.second.isNotBlank() }; if (socials.isNotEmpty()) { Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { socials.forEach { (label, link) -> TextButton(onClick = { try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(if (link.startsWith("http")) link else "https://" + link))) } catch (e: Exception) {} }) { Text(label) } } } } }
        if (uiState.settings.announcement.isNotBlank()) {
                    item(key = "announcement_banner") {
                        AnnouncementBanner(text = uiState.settings.announcement)
                    }
                }

                if (showBanner && !hasSearch) {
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
                                    text = "Loading live matches...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }

                    uiState.streamsState == ConnectionState.ERROR && uiState.streams.isEmpty() -> {
                        item(key = "error_state") {
                            EmptyStateCard(
                                icon = Icons.Filled.CloudOff,
                                title = "Unable to connect to the server",
                                subtitle = "Please check your internet connection. Matches will update automatically once connected.",
                            )
                        }
                    }

                    uiState.streams.isEmpty() -> {
                        item(key = "empty_state") {
                            EmptyStateCard(
                                icon = Icons.Filled.LiveTv,
                                title = "No live matches right now",
                                subtitle = "New live and upcoming matches will appear here in real time.",
                            )
                        }
                    }

                    hasSearch && liveMatches.isEmpty() && upcomingMatches.isEmpty() -> {
                        item(key = "search_empty_state") {
                            EmptyStateCard(
                                icon = Icons.Filled.SearchOff,
                                title = "No matches found",
                                subtitle = "Try searching with a different team, league, or match name.",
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
                                            text = "Live Now",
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
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                        ) {
                                            Text(
                                                text = "See All",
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
                        } else if (!hasSearch) {
                            item(key = "no_live_only_upcoming") {
                                EmptyStateCard(
                                    icon = Icons.Filled.LiveTv,
                                    title = "No live matches right now",
                                    subtitle = "Browse upcoming matches below or tap the bell icon to set a reminder.",
                                )
                            }
                        }

                        if (upcomingMatches.isNotEmpty()) {
                            item(key = "upcoming_header") {
                                Text(
                                    text = "Upcoming Matches",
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
}
