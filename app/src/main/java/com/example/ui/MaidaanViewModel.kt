package com.example.ui

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MainActivity
import com.example.data.AppSettings
import com.example.data.ChatMessage
import com.example.data.ConnectionState
import com.example.data.FirebaseProvider
import com.example.data.LocalPreferencesRepository
import com.example.data.MaidaanRepository
import com.example.data.NotificationItem
import com.example.data.NotificationsSnapshot
import com.example.data.OneSignalPushBridge
import com.example.data.StreamItem
import com.example.data.StreamsSnapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab {
    HOME,
    LIVE,
    FAVORITES,
    NOTIFICATIONS,
}

data class MaidaanUiState(
    val streams: List<StreamItem> = emptyList(),
    val streamsState: ConnectionState = ConnectionState.LOADING,
    val streamsError: String? = null,
    val settings: AppSettings = AppSettings(),
    val notifications: List<NotificationItem> = emptyList(),
    val notificationsState: ConnectionState = ConnectionState.LOADING,
    val favoriteIds: Set<String> = emptySet(),
    val reminderIds: Set<String> = emptySet(),
    val readNotificationIds: Set<String> = emptySet(),
    val seenPopupIds: Set<String> = emptySet(),
    val permissionScreenShown: Boolean = false,
    val guestDisplayName: String = "",
    val activeTab: MainTab = MainTab.HOME,
    val activeStreamId: String? = null,
    val activePopupNotification: NotificationItem? = null,
    val isPushEnabled: Boolean = false,
) {
    val liveStreams: List<StreamItem>
        get() = streams.filter { it.isLive }

    val upcomingStreams: List<StreamItem>
        get() = streams.filter { !it.isLive && it.isUpcoming }

    val favoriteStreams: List<StreamItem>
        get() = streams.filter { it.id in favoriteIds }

    val reminderStreams: List<StreamItem>
        get() = streams.filter { it.id in reminderIds }

    val unreadNotificationCount: Int
        get() = notifications.count { it.id !in readNotificationIds }

    val activeStream: StreamItem?
        get() = activeStreamId?.let { id -> streams.firstOrNull { it.id == id } }
}

private data class LocalStateBundle(
    val favoriteIds: Set<String>,
    val reminderIds: Set<String>,
    val readNotificationIds: Set<String>,
    val seenPopupIds: Set<String>,
    val permissionScreenShown: Boolean,
    val guestDisplayName: String,
    val activeTab: MainTab,
    val activeStreamId: String?,
    val isPushEnabled: Boolean,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MaidaanViewModel(application: Application) : AndroidViewModel(application) {

    private val firestore = FirebaseProvider.getFirestore(application)
    private val repository = MaidaanRepository(firestore)
    private val prefs = LocalPreferencesRepository(application)

    private val activeTab = MutableStateFlow(MainTab.HOME)
    private val activeStreamId = MutableStateFlow<String?>(null)
    private val activePopup = MutableStateFlow<NotificationItem?>(null)
    private val chatSending = MutableStateFlow(false)
    private val chatError = MutableStateFlow<String?>(null)

    private var isInitialNotificationsLoaded = false
    private var previousNotificationIds = setOf<String>()
    private var pendingInitialNotification: NotificationItem? = null

    init {
        viewModelScope.launch {
            OneSignalPushBridge.openAlertsCounter.collect { count ->
                if (count > 0) {
                    closePlayer()
                    selectTab(MainTab.NOTIFICATIONS)
                }
            }
        }
    }

    private val localBundleFlow = combine(
        prefs.favoriteIds,
        prefs.reminderIds,
        prefs.readNotificationIds,
        prefs.seenPopupIds,
        prefs.permissionScreenShown,
        prefs.guestDisplayName,
        activeTab,
        activeStreamId,
        OneSignalPushBridge.isPushEnabled,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        LocalStateBundle(
            favoriteIds = values[0] as Set<String>,
            reminderIds = values[1] as Set<String>,
            readNotificationIds = values[2] as Set<String>,
            seenPopupIds = values[3] as Set<String>,
            permissionScreenShown = values[4] as Boolean,
            guestDisplayName = values[5] as String,
            activeTab = values[6] as MainTab,
            activeStreamId = values[7] as String?,
            isPushEnabled = values[8] as Boolean,
        )
    }

    val uiState: StateFlow<MaidaanUiState> = combine(
        repository.observeStreams(),
        repository.observeSettings(),
        repository.observeNotifications(),
        localBundleFlow,
        activePopup,
    ) { streamsSnap: StreamsSnapshot,
        settings: AppSettings,
        notifSnap: NotificationsSnapshot,
        local: LocalStateBundle,
        popup: NotificationItem? ->

        processNotificationsUpdate(notifSnap.notifications, local.seenPopupIds)

        MaidaanUiState(
            streams = streamsSnap.streams,
            streamsState = streamsSnap.connectionState,
            streamsError = streamsSnap.errorMessage,
            settings = settings,
            notifications = notifSnap.notifications,
            notificationsState = notifSnap.connectionState,
            favoriteIds = local.favoriteIds,
            reminderIds = local.reminderIds,
            readNotificationIds = local.readNotificationIds,
            seenPopupIds = local.seenPopupIds,
            permissionScreenShown = local.permissionScreenShown,
            guestDisplayName = local.guestDisplayName,
            activeTab = local.activeTab,
            activeStreamId = local.activeStreamId,
            activePopupNotification = popup,
            isPushEnabled = local.isPushEnabled,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MaidaanUiState(),
    )

    val activeChatMessages: StateFlow<List<ChatMessage>> = activeStreamId
        .flatMapLatest { streamId ->
            if (streamId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeChat(streamId)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList(),
        )

    val isSendingChat: StateFlow<Boolean> = chatSending
    val chatErrorMessage: StateFlow<String?> = chatError

    fun setPermissionScreenShown(shown: Boolean) {
        viewModelScope.launch {
            prefs.setPermissionScreenShown(shown)
        }
    }

    fun requestOneSignalPermissionAndOptIn() {
        OneSignalPushBridge.requestPermissionAndOptIn(getApplication())
    }

    fun optInOneSignalIfPermitted() {
        OneSignalPushBridge.optInIfPermitted(getApplication())
    }

    fun refreshPushStatus() {
        OneSignalPushBridge.refreshPushStatus(getApplication())
    }

    fun checkAndShowInitialNotificationPopup() {
        val pending = pendingInitialNotification ?: return
        pendingInitialNotification = null
        if (pending.id !in uiState.value.seenPopupIds) {
            triggerPopupAndSystemNotification(pending)
        }
    }

    private fun processNotificationsUpdate(notifications: List<NotificationItem>, seenPopupIds: Set<String>) {
        if (notifications.isEmpty()) {
            previousNotificationIds = emptySet()
            isInitialNotificationsLoaded = true
            return
        }

        val currentIds = notifications.map { it.id }.toSet()

        if (!isInitialNotificationsLoaded) {
            isInitialNotificationsLoaded = true
            previousNotificationIds = currentIds

            val twentyFourHoursAgo = System.currentTimeMillis() - 86_400_000L
            val recentUnseen = notifications
                .filter { it.createdAtMillis >= twentyFourHoursAgo && it.id !in seenPopupIds }
                .maxByOrNull { it.createdAtMillis } ?: notifications.firstOrNull { it.id !in seenPopupIds }

            if (recentUnseen != null) {
                pendingInitialNotification = recentUnseen
            }
            return
        }

        val brandNew = notifications.filter { it.id !in previousNotificationIds && it.id !in seenPopupIds }
        previousNotificationIds = currentIds

        val latestNew = brandNew.firstOrNull()
        if (latestNew != null) {
            triggerPopupAndSystemNotification(latestNew)
        }
    }

    private fun triggerPopupAndSystemNotification(item: NotificationItem) {
        viewModelScope.launch {
            prefs.markPopupSeen(item.id)
            activePopup.value = item
            if (!OneSignalPushBridge.wasRecentlyDeliveredByOneSignal(item.title, item.message)) {
                postSystemNotification(getApplication(), item)
            }
            playNotificationSoundAndVibrate(getApplication())
        }
    }

    fun testReplayLatestNotification() {
        val latest = uiState.value.notifications.firstOrNull() ?: NotificationItem(
            id = "test_alert_replay",
            title = "Test Notification - Maidaan Live",
            message = "Heads-Up Test - Android popup & sound replay verified successfully!",
            createdAtMillis = System.currentTimeMillis(),
            formattedTime = "Abhi",
            streamId = "",
            category = "general",
            isActive = true,
            headsUp = true,
            priority = 1,
        )
        viewModelScope.launch {
            prefs.markPopupSeen(latest.id)
            activePopup.value = latest
            postSystemNotification(getApplication(), latest)
            playNotificationSoundAndVibrate(getApplication())
        }
    }

    private fun postSystemNotification(context: Context, item: NotificationItem) {
        try {
            val channelId = OneSignalPushBridge.ALERT_CHANNEL_ID
            val notificationManager = NotificationManagerCompat.from(context)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    channelId,
                    "Maidaan Live Match Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Live sports match updates and breaking notifications"
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 300, 150, 300)
                }
                notificationManager.createNotificationChannel(channel)
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                item.id.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(item.title)
                .setContentText(item.message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(item.message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .build()

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ActivityCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                notificationManager.notify(item.id.hashCode(), notification)
            }
        } catch (_: Exception) {}
    }

    fun dismissPopup() {
        activePopup.value = null
    }

    private fun playNotificationSoundAndVibrate(context: Context) {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val ringtone = RingtoneManager.getRingtone(context, uri)
            ringtone?.play()
        } catch (_: Exception) {}

        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300), -1))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(longArrayOf(0, 300, 150, 300), -1)
                }
            }
        } catch (_: Exception) {}
    }

    fun selectTab(tab: MainTab) {
        activeTab.value = tab
    }

    fun openStream(streamId: String) {
        activeStreamId.value = streamId
    }

    fun closePlayer() {
        activeStreamId.value = null
        chatError.value = null
    }

    fun toggleFavorite(streamId: String) {
        viewModelScope.launch {
            prefs.toggleFavorite(streamId)
        }
    }

    fun toggleReminder(streamId: String) {
        viewModelScope.launch {
            prefs.toggleReminder(streamId)
        }
    }

    fun markAllNotificationsRead() {
        val ids = uiState.value.notifications.map { it.id }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            prefs.markNotificationsRead(ids)
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            prefs.markNotificationsRead(listOf(notificationId))
        }
    }

    fun saveGuestDisplayName(name: String) {
        viewModelScope.launch {
            prefs.saveGuestDisplayName(name)
        }
    }

    fun sendChatMessage(streamId: String, displayName: String, message: String) {
        val cleanMsg = message.trim()
        val cleanName = displayName.trim()
        if (cleanMsg.isEmpty() || cleanName.isEmpty() || chatSending.value) return

        viewModelScope.launch {
            chatSending.value = true
            chatError.value = null
            prefs.saveGuestDisplayName(cleanName)
            val result = repository.sendChatMessage(streamId, cleanName, cleanMsg)
            result.onFailure { err ->
                chatError.value = "Message nahi bhej paya: ${err.localizedMessage ?: "Kripya dobara koshish karein"}"
            }
            chatSending.value = false
        }
    }

    fun clearChatError() {
        chatError.value = null
    }
}
