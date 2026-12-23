package com.example.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.ConnectionState
import com.example.ui.MaidaanUiState
import com.example.ui.components.HindiEmptyStateCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun NotificationsScreen(
    uiState: MaidaanUiState,
    onMarkAllRead: () -> Unit,
    onNotificationClick: (notificationId: String, streamId: String) -> Unit,
    onTestPopupClick: () -> Unit,
    onReRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isPermissionGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("notifications_lazy_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "notif_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Suchnayein • Alerts",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Surface(
                                color = if (uiState.isPushEnabled) {
                                    EmeraldPrimary.copy(alpha = 0.16f)
                                } else {
                                    LiveCrimson.copy(alpha = 0.16f)
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (uiState.isPushEnabled) EmeraldPrimary.copy(alpha = 0.6f)
                                    else LiveCrimson.copy(alpha = 0.6f),
                                ),
                                modifier = Modifier.testTag("push_status_text"),
                            ) {
                                Text(
                                    text = if (uiState.isPushEnabled) "Push: ON" else "Push: OFF",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (uiState.isPushEnabled) EmeraldPrimary else LiveCrimson,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                        val unread = uiState.unreadNotificationCount
                        Text(
                            text = if (unread > 0) "$unread nayi update" else "Sabhi updates padh li gayi hain",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }

                    if (uiState.unreadNotificationCount > 0) {
                        Surface(
                            onClick = onMarkAllRead,
                            color = ElevatedSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier.testTag("mark_all_read_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DoneAll,
                                    contentDescription = null,
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Mark Read",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EmeraldPrimary,
                                )
                            }
                        }
                    }
                }
            }

            if (!isPermissionGranted || !uiState.isPushEnabled) {
                item(key = "permission_banner") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notification_permission_banner"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = ElevatedSurface),
                        border = BorderStroke(1.dp, AmberGold),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "🔔 Notification Allow Karein",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                            Text(
                                text = "Live match popup alerts aur sound ke liye notification permission zaroori hai.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = onReRequestPermission,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldPrimary,
                                        contentColor = ObsidianBg,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("alerts_re_request_button"),
                                ) {
                                    Text("Allow Karein")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        }
                                        runCatching { context.startActivity(intent) }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("alerts_settings_button"),
                                ) {
                                    Text("Settings Kholein", color = AmberGold)
                                }
                            }
                        }
                    }
                }
            }

            // Test Popup Debug Action Button
            item(key = "test_popup_debug_action") {
                Surface(
                    onClick = onTestPopupClick,
                    color = CardSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_popup_debug_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = EmeraldPrimary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Test Popup & Sound (Debug)",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                            Text(
                                text = "Latest notification popup aur sound test karein",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }

            when {
                uiState.notificationsState == ConnectionState.LOADING && uiState.notifications.isEmpty() -> {
                    item(key = "notif_loading") {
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

                uiState.notifications.isEmpty() -> {
                    item(key = "notif_empty") {
                        HindiEmptyStateCard(
                            icon = Icons.Filled.NotificationsOff,
                            title = "Abhi koi notification nahi hai",
                            subtitle = "Match shuru hone par ya koi zaroori update aane par yahin alert dikhega.",
                        )
                    }
                }

                else -> {
                    items(items = uiState.notifications, key = { it.id }) { item ->
                        val isUnread = item.id !in uiState.readNotificationIds
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNotificationClick(item.id, item.streamId) }
                                .testTag("notification_card_${item.id}"),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isUnread) ElevatedSurface else CardSurface
                            ),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isUnread) AmberGold.copy(alpha = 0.45f) else BorderHairline,
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(CardSurface),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Campaign,
                                        contentDescription = null,
                                        tint = if (isUnread) AmberGold else EmeraldPrimary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (isUnread) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(start = 8.dp)
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(LiveCrimson),
                                            )
                                        }
                                    }

                                    Text(
                                        text = item.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                    )

                                    Text(
                                        text = item.formattedTime,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
