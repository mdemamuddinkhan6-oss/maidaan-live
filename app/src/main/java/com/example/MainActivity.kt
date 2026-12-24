package com.example
import android.app.Activity
import android.view.WindowManager
import android.content.Context
import android.app.NotificationManager

import android.content.Intent
import com.example.ui.screens.WebsitePlayerScreen
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.notifications.NotificationAlertHelper
import com.example.ui.MaidaanViewModel
import com.example.ui.MainTab
import com.example.ui.components.LocalImageRefreshToken
import com.example.ui.components.MaidaanTopBar
import com.example.ui.components.NotificationPopupBanner
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.UpdateScreen
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.MaidaanLiveTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PitchSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val notifIntentTrigger = mutableIntStateOf(0)
    private val notifIntentNotificationId = mutableStateOf<String?>(null)
    private val notifIntentStreamId = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleNotificationIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            MaidaanLiveTheme {
                MaidaanLiveApp(
                    openNotificationTrigger = notifIntentTrigger.intValue,
                    openNotificationId = notifIntentNotificationId.value,
                    openStreamId = notifIntentStreamId.value,
                )
            }
        }
    }

    override fun onResume() { super.onResume(); (getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.cancelAll() }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val openAlerts = intent?.getBooleanExtra(NotificationAlertHelper.EXTRA_OPEN_ALERTS, false) == true
        val streamId = intent?.getStringExtra(NotificationAlertHelper.EXTRA_STREAM_ID)
        val hasStream = !streamId.isNullOrBlank()
        if (openAlerts || hasStream) {
            notifIntentNotificationId.value = intent?.getStringExtra(NotificationAlertHelper.EXTRA_NOTIFICATION_ID)
            notifIntentStreamId.value = streamId
            notifIntentTrigger.intValue += 1
        }
    }
}

private data class NavDestination(
    val tab: MainTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val Destinations = listOf(
    NavDestination(
        tab = MainTab.HOME,
        label = "Home",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home",
    ),
    NavDestination(
        tab = MainTab.LIVE,
        label = "Live",
        selectedIcon = Icons.Filled.LiveTv,
        unselectedIcon = Icons.Outlined.LiveTv,
        testTag = "nav_live",
    ),
    NavDestination(
        tab = MainTab.FAVORITES,
        label = "Favorites",
        selectedIcon = Icons.Filled.Favorite,
        unselectedIcon = Icons.Outlined.FavoriteBorder,
        testTag = "nav_favorites",
    ),
    NavDestination(
        tab = MainTab.NOTIFICATIONS,
        label = "Alerts",
        selectedIcon = Icons.Filled.Notifications,
        unselectedIcon = Icons.Outlined.Notifications,
        testTag = "nav_notifications",
    ),
)

@Composable
fun MaidaanLiveApp(
    openNotificationTrigger: Int = 0,
    openNotificationId: String? = null,
    openStreamId: String? = null,
    viewModel: MaidaanViewModel = viewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.activeChatMessages.collectAsStateWithLifecycle()
    val isSendingChat by viewModel.isSendingChat.collectAsStateWithLifecycle()
    val chatError by viewModel.chatErrorMessage.collectAsStateWithLifecycle()

    LaunchedEffect(openNotificationTrigger) {
        if (openNotificationTrigger > 0) {
            viewModel.openFromSystemNotification(
                notificationId = openNotificationId,
                streamId = openStreamId,
            )
        }
    }

    LaunchedEffect(uiState.activeTab) { if (uiState.activeTab == MainTab.NOTIFICATIONS) { viewModel.markAllNotificationsRead(); (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.cancelAll() } }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.optInOneSignalIfPermitted()
            viewModel.startBackgroundAlertsIfPermitted()
        } else {
            viewModel.refreshPushStatus()
        }
        viewModel.setPermissionScreenShown(true)
    }

    val isPermissionAlreadyGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.optInOneSignalIfPermitted()
                viewModel.startBackgroundAlertsIfPermitted()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(isPermissionAlreadyGranted) {
        if (isPermissionAlreadyGranted) {
            viewModel.optInOneSignalIfPermitted()
            viewModel.startBackgroundAlertsIfPermitted()
        }
    }

    // Check Update Gate BEFORE permission screen and main content
    val updateRequired = uiState.updateInfo.isUpdateRequired(BuildConfig.VERSION_CODE)
    val shouldShowUpdateScreen = updateRequired && (uiState.updateInfo.forceUpdate || !uiState.updateDismissedForSession && uiState.dismissedUpdateKey != (uiState.updateInfo.latestVersionCode.toString() + "|" + uiState.updateInfo.apkUrl))
    if (shouldShowUpdateScreen) {
        UpdateScreen(
            updateInfo = uiState.updateInfo,
            currentVersionName = BuildConfig.VERSION_NAME,
            onDismissLater = { viewModel.dismissOptionalUpdate() },
        )
        return
    }

    // Show First Launch Permission Screen if Android 13+ and not shown yet and permission not granted
    val showPermissionScreen = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        !uiState.permissionScreenShown &&
        !isPermissionAlreadyGranted

    if (showPermissionScreen) {
        FirstLaunchPermissionScreen(
            onRequestPermission = {
                viewModel.requestOneSignalPermissionAndOptIn()
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            },
            onSkip = {
                viewModel.setPermissionScreenShown(true)
            },
        )
        return
    }

    LaunchedEffect(Unit) {
        delay(1_500L)
        viewModel.checkAndShowInitialNotificationPopup()
    }

    val activeStream = uiState.activeStream
    val bannerWebsite = remember { mutableStateOf<Pair<String, String>?>(null) }
    DisposableEffect(activeStream, bannerWebsite.value) { val window = (context as? Activity)?.window; if (activeStream != null || bannerWebsite.value != null) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) } }
    val activePopup = uiState.activePopupNotification

    LaunchedEffect(activePopup?.id) {
        if (activePopup != null) {
            delay(10_000L)
            if (uiState.activePopupNotification?.id == activePopup.id) {
                viewModel.dismissPopup()
            }
        }
    }

    CompositionLocalProvider(LocalImageRefreshToken provides uiState.imageRefreshNonce) {
        if (bannerWebsite.value != null) { WebsitePlayerScreen(url = bannerWebsite.value!!.first, title = bannerWebsite.value!!.second, onBack = { bannerWebsite.value = null }) } else if (activeStream != null) {
            Box(modifier = Modifier.fillMaxSize()) {
            if (activeStream.playType == "website" && activeStream.websiteUrl.isNotBlank()) {

                WebsitePlayerScreen(stream = activeStream, onBack = { viewModel.closePlayer() })

            } else PlayerScreen(
                stream = activeStream,
                isFavorite = activeStream.id in uiState.favoriteIds,
                isReminderSet = activeStream.id in uiState.reminderIds,
                guestDisplayName = uiState.guestDisplayName,
                chatMessages = chatMessages,
                isSendingChat = isSendingChat,
                chatError = chatError,
                onBack = { viewModel.closePlayer() },
                onToggleFavorite = { viewModel.toggleFavorite(activeStream.id) },
                onToggleReminder = { viewModel.toggleReminder(activeStream.id) },
                onSendChat = { name, msg -> viewModel.sendChatMessage(activeStream.id, name, msg) },
                onSaveDisplayName = { viewModel.saveGuestDisplayName(it) },
                onClearChatError = { viewModel.clearChatError() },
            )

            if (activePopup != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            viewModel.dismissPopup()
                        },
                    contentAlignment = Alignment.TopCenter,
                ) {
                    NotificationPopupBanner(
                        notification = activePopup,
                        onDismiss = { viewModel.dismissPopup() },
                        onClick = {
                            viewModel.dismissPopup()
                            viewModel.markNotificationRead(activePopup.id)
                            if (activePopup.streamId.isNotBlank() && uiState.streams.any { it.id == activePopup.streamId }) {
                                viewModel.openStream(activePopup.streamId)
                            } else {
                                viewModel.closePlayer()
                                viewModel.selectTab(MainTab.NOTIFICATIONS)
                            }
                        },
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }
    } else {

    BackHandler(enabled = uiState.activeTab != MainTab.HOME) {
        viewModel.selectTab(MainTab.HOME)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                MaidaanTopBar(
                    unreadCount = uiState.unreadNotificationCount,
                    onBellClick = { viewModel.selectTab(MainTab.NOTIFICATIONS) },
                    modifier = Modifier.statusBarsPadding(),
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = PitchSurface,
                        tonalElevation = 0.dp,
                    ) {
                        Destinations.forEach { dest ->
                            val selected = uiState.activeTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    NavTabIcon(
                                        dest = dest,
                                        selected = selected,
                                        unreadCount = uiState.unreadNotificationCount,
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EmeraldGlow,
                                    selectedTextColor = EmeraldGlow,
                                    indicatorColor = EmeraldDark,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = PitchSurface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .navigationBarsPadding(),
                    ) {
                        Destinations.forEach { dest ->
                            val selected = uiState.activeTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    NavTabIcon(
                                        dest = dest,
                                        selected = selected,
                                        unreadCount = uiState.unreadNotificationCount,
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = EmeraldGlow,
                                    selectedTextColor = EmeraldGlow,
                                    indicatorColor = EmeraldDark,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (uiState.activeTab) {
                        MainTab.HOME -> HomeScreen(
                            uiState = uiState,
                            onWatchStream = { viewModel.openStream(it) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onToggleReminder = { viewModel.toggleReminder(it) },
                            onSeeAllLive = { viewModel.selectTab(MainTab.LIVE) },
                            onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                            onRefresh = { viewModel.refreshAll() },
                    onOpenWebsite = { url, title -> bannerWebsite.value = url to title },
                        )
                        MainTab.LIVE -> LiveScreen(
                            uiState = uiState,
                            onWatchStream = { viewModel.openStream(it) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onToggleReminder = { viewModel.toggleReminder(it) },
                            onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                            onRefresh = { viewModel.refreshAll() },
                        )
                        MainTab.FAVORITES -> FavoritesScreen(
                            uiState = uiState,
                            onWatchStream = { viewModel.openStream(it) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onToggleReminder = { viewModel.toggleReminder(it) },
                        )
                        MainTab.NOTIFICATIONS -> NotificationsScreen(
                            uiState = uiState,
                            onMarkAllRead = { viewModel.markAllNotificationsRead() },
                            onNotificationClick = { notifId, streamId ->
                                viewModel.markNotificationRead(notifId)
                                if (streamId.isNotBlank() && uiState.streams.any { it.id == streamId }) {
                                    viewModel.openStream(streamId)
                                }
                            },
                            onTestPopupClick = { viewModel.testReplayLatestNotification() },
                            onReRequestPermission = {
                                viewModel.requestOneSignalPermissionAndOptIn()
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                        )
                    }
                }
            }
        }

        if (activePopup != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        viewModel.dismissPopup()
                    },
                contentAlignment = Alignment.TopCenter,
            ) {
                NotificationPopupBanner(
                    notification = activePopup,
                    onDismiss = { viewModel.dismissPopup() },
                    onClick = {
                        viewModel.dismissPopup()
                        viewModel.markNotificationRead(activePopup.id)
                        if (activePopup.streamId.isNotBlank() && uiState.streams.any { it.id == activePopup.streamId }) {
                            viewModel.openStream(activePopup.streamId)
                        } else {
                            viewModel.selectTab(MainTab.NOTIFICATIONS)
                        }
                    },
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
    }
    }
}

@Composable
fun FirstLaunchPermissionScreen(
    onRequestPermission: () -> Unit,
    onSkip: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = ObsidianBg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(ElevatedSurface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = "Notification alert icon",
                    tint = AmberGold,
                    modifier = Modifier.size(42.dp),
                )
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = "Allow Notifications",
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = "Allow notifications to receive instant live match alerts with heads-up popups, sound, and vibration.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(32.dp))

            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPrimary,
                    contentColor = ObsidianBg,
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("first_launch_allow_button"),
            ) {
                Text(
                    text = "Allow",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }

            Spacer(Modifier.height(12.dp))

            TextButton(
                onClick = onSkip,
                modifier = Modifier.testTag("first_launch_skip_button"),
            ) {
                Text(
                    text = "Not Now",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun NavTabIcon(
    dest: NavDestination,
    selected: Boolean,
    unreadCount: Int,
) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    if (dest.tab == MainTab.NOTIFICATIONS && unreadCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = LiveCrimson,
                    contentColor = Color.White,
                ) {
                    Text(if (unreadCount > 9) "9+" else "$unreadCount")
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = dest.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = dest.label)
    }
}
