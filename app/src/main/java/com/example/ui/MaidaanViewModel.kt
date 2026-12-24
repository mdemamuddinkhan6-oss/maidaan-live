package com.example.ui

import android.app.Application
import android.content.Context
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppSettings
import com.example.data.AppUpdateInfo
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
import com.example.notifications.AlertsBackgroundManager
import com.example.notifications.NotificationAlertHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    val updateInfo: AppUpdateInfo = AppUpdateInfo(),
    val updateDismissedForSession: Boolean = false,
    val dismissedUpdateKey: String = "",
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
    val searchQuery: String = "",
    val isRefreshing: Boolean = false,
    val refreshFeedbackMessage: String? = null,
    val imageRefreshNonce: Int = 0,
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
    val seenLiveAlertKeys: Set<String>,
    val permissionScreenShown: Boolean,
    val guestDisplayName: String,
    val cachedUpdateInfo: AppUpdateInfo,
)

private data class UiInteractionBundle(
    val activeTab: MainTab,
    val activeStreamId: String?,
    val activePopup: NotificationItem?,
    val isPushEnabled: Boolean,
    val searchQuery: String,
    val isRefreshing: Boolean,
    val refreshFeedbackMessage: String?,
    val updateDismissedForSession: Boolean,
    val dismissedUpdateKey: String,
    val imageRefreshNonce: Int,
)

private data class RemoteStateBundle(
    val streamsSnap: StreamsSnapshot,
    val settings: AppSettings,
    val serverUpdateInfo: AppUpdateInfo?,
    val notifSnap: NotificationsSnapshot,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MaidaanViewModel(application: Application) : AndroidViewModel(application) {

    private val firestore = FirebaseProvider.getFirestore(application)
    private val repository = MaidaanRepository(firestore)
    private val prefs = LocalPreferencesRepository(application)
    private val firstOpenMillis: Long = prefs.firstOpenMillis()

    private val activeTab = MutableStateFlow(MainTab.HOME)
    private val activeStreamId = MutableStateFlow<String?>(null)
    private val activePopup = MutableStateFlow<NotificationItem?>(null)
    private val searchQuery = MutableStateFlow("")
    private val isRefreshing = MutableStateFlow(false)
    private val refreshFeedbackMessage = MutableStateFlow<String?>(null)
    private val updateDismissedForSession = MutableStateFlow(false)
    private val imageRefreshNonce = MutableStateFlow(0)
    private val chatSending = MutableStateFlow(false)
    private val chatError = MutableStateFlow<String?>(null)

    private var refreshFeedbackJob: Job? = null
    private var isInitialNotificationsLoaded = false
    private var previousNotificationIds = setOf<String>()
    private var pendingInitialNotification: NotificationItem? = null

    private var isInitialStreamsLoaded = false
    private var previousLiveAlertKeys = setOf<String>()
    private var lastSavedUpdateInfo: AppUpdateInfo? = null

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
        prefs.seenLiveAlertKeys,
        prefs.permissionScreenShown,
        prefs.guestDisplayName,
        prefs.cachedUpdateInfo,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        LocalStateBundle(
            favoriteIds = values[0] as Set<String>,
            reminderIds = values[1] as Set<String>,
            readNotificationIds = values[2] as Set<String>,
            seenPopupIds = values[3] as Set<String>,
            seenLiveAlertKeys = values[4] as Set<String>,
            permissionScreenShown = values[5] as Boolean,
            guestDisplayName = values[6] as String,
            cachedUpdateInfo = values[7] as AppUpdateInfo,
        )
    }

    private val uiInteractionFlow = combine(
        activeTab,
        activeStreamId,
        activePopup,
        OneSignalPushBridge.isPushEnabled,
        searchQuery,
        isRefreshing,
        refreshFeedbackMessage,
        updateDismissedForSession,
        imageRefreshNonce,
    ) { values ->
        UiInteractionBundle(
            activeTab = values[0] as MainTab,
            activeStreamId = values[1] as String?,
            activePopup = values[2] as NotificationItem?,
            isPushEnabled = values[3] as Boolean,
            searchQuery = values[4] as String,
            isRefreshing = values[5] as Boolean,
            refreshFeedbackMessage = values[6] as String?,
            updateDismissedForSession = values[7] as Boolean,
            imageRefreshNonce = values[8] as Int,
        )
    }

    private val remoteBundleFlow = combine(
        repository.observeStreams(),
        repository.observeSettings(),
        repository.observeUpdateInfo(),
        repository.observeNotifications(),
    ) { streamsSnap, settings, serverUpdateInfo, notifSnap ->
        RemoteStateBundle(
            streamsSnap = streamsSnap,
            settings = settings,
            serverUpdateInfo = serverUpdateInfo,
            notifSnap = notifSnap,
        )
    }

    val uiState: StateFlow<MaidaanUiState> = combine(
        remoteBundleFlow,
        localBundleFlow,
        uiInteractionFlow,
    ) { remote: RemoteStateBundle,
        local: LocalStateBundle,
        ui: UiInteractionBundle ->

        // Persist latest update metadata so forceUpdate remains respected offline
        val serverUpdate = remote.serverUpdateInfo
        if (serverUpdate != null && serverUpdate != lastSavedUpdateInfo) {
            lastSavedUpdateInfo = serverUpdate
            viewModelScope.launch {
                prefs.saveCachedUpdateInfo(serverUpdate)
            }
        }

        // Detect newly-live streams for instant heads-up + sound + system notification
        processStreamsForLiveAlerts(
            streamsSnap = remote.streamsSnap,
            seenLiveAlertKeys = local.seenLiveAlertKeys,
        )

        // Detect new notification documents
        processNotificationsUpdate(
            notifications = remote.notifSnap.notifications.filter { it.createdAtMillis >= firstOpenMillis },
            seenPopupIds = local.seenPopupIds,
        )

        val effectiveUpdateInfo = serverUpdate ?: local.cachedUpdateInfo

        MaidaanUiState(
            streams = remote.streamsSnap.streams,
            streamsState = remote.streamsSnap.connectionState,
            streamsError = remote.streamsSnap.errorMessage,
            settings = remote.settings,
            updateInfo = effectiveUpdateInfo,
            updateDismissedForSession = ui.updateDismissedForSession,
            notifications = remote.notifSnap.notifications.filter { it.createdAtMillis >= firstOpenMillis },
            notificationsState = remote.notifSnap.connectionState,
            favoriteIds = local.favoriteIds,
            reminderIds = local.reminderIds,
            readNotificationIds = local.readNotificationIds,
            seenPopupIds = local.seenPopupIds,
            permissionScreenShown = local.permissionScreenShown,
            guestDisplayName = local.guestDisplayName,
            activeTab = ui.activeTab,
            activeStreamId = ui.activeStreamId,
            activePopupNotification = ui.activePopup,
            isPushEnabled = ui.isPushEnabled,
            searchQuery = ui.searchQuery,
            isRefreshing = ui.isRefreshing,
            refreshFeedbackMessage = ui.refreshFeedbackMessage,
            imageRefreshNonce = ui.imageRefreshNonce,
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

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun dismissOptionalUpdate() {
        val info = uiState.value.updateInfo
        viewModelScope.launch { prefs.saveDismissedUpdateKey(info.latestVersionCode.toString() + "|" + info.apkUrl) }
        updateDismissedForSession.value = true
    }

    fun refreshAll() {
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true
            imageRefreshNonce.value += 1
            val result = repository.refreshAllFromServer()
            result.onSuccess { bundle ->
                bundle.updateInfo?.let { info ->
                    lastSavedUpdateInfo = info
                    prefs.saveCachedUpdateInfo(info)
                }
                showRefreshFeedback("Updated")
            }.onFailure {
                showRefreshFeedback("Offline — showing cached data")
            }
            isRefreshing.value = false
        }
    }

    private fun showRefreshFeedback(message: String) {
        refreshFeedbackJob?.cancel()
        refreshFeedbackMessage.value = message
        refreshFeedbackJob = viewModelScope.launch {
            delay(2_500L)
            refreshFeedbackMessage.value = null
        }
    }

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

    fun startBackgroundAlertsIfPermitted() {
        AlertsBackgroundManager.startIfPermitted(getApplication(), startForegroundService = true)
    }

    fun openFromSystemNotification(notificationId: String?, streamId: String?) {
        if (!notificationId.isNullOrBlank()) {
            markNotificationRead(notificationId)
        }
        if (!streamId.isNullOrBlank()) {
            openStream(streamId)
        } else {
            closePlayer()
            selectTab(MainTab.NOTIFICATIONS)
        }
    }

    fun openAlertsFromSystemNotification(notificationId: String?) {
        openFromSystemNotification(notificationId = notificationId, streamId = null)
    }

    fun checkAndShowInitialNotificationPopup() {
        val pending = pendingInitialNotification ?: return
        pendingInitialNotification = null
        if (pending.id !in uiState.value.seenPopupIds && pending.createdAtMillis >= firstOpenMillis && pending.createdAtMillis >= System.currentTimeMillis() - 600_000L) {
            triggerPopupAndSystemNotification(pending)
        }
    }

    private fun processStreamsForLiveAlerts(
        streamsSnap: StreamsSnapshot,
        seenLiveAlertKeys: Set<String>,
    ) {
        if (streamsSnap.connectionState != ConnectionState.CONNECTED) return

        val liveStreams = streamsSnap.streams.filter { it.isLive }
        val currentLiveKeys = liveStreams.map { it.liveAlertKey }.toSet()

        if (!isInitialStreamsLoaded) {
            isInitialStreamsLoaded = true
            previousLiveAlertKeys = currentLiveKeys
            if (currentLiveKeys.isNotEmpty()) {
                viewModelScope.launch {
                    prefs.recordLiveAlertKeys(currentLiveKeys)
                }
            }
            return
        }

        val combinedSeen = previousLiveAlertKeys + seenLiveAlertKeys
        val newlyLive = NotificationAlertHelper.selectNewLiveStreamAlerts(liveStreams, combinedSeen)
        previousLiveAlertKeys = currentLiveKeys

        val latestLive = newlyLive.firstOrNull() ?: return
        viewModelScope.launch {
            prefs.recordLiveAlertKeys(newlyLive.map { it.liveAlertKey })
        }
        val liveNotification = NotificationAlertHelper.buildLiveStreamNotificationItem(latestLive)
        triggerPopupAndSystemNotification(liveNotification)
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

            val twentyFourHoursAgo = maxOf(firstOpenMillis, System.currentTimeMillis() - 600_000L)
            val recentUnseen = notifications
                .filter { it.createdAtMillis >= twentyFourHoursAgo && it.id !in seenPopupIds }
                .maxByOrNull { it.createdAtMillis }

            if (recentUnseen != null) {
                pendingInitialNotification = recentUnseen
            }

            val baselineItems = notifications.filter { it.id != recentUnseen?.id }
            val maxTime = baselineItems.maxOfOrNull { it.createdAtMillis } ?: 0L
            viewModelScope.launch {
                prefs.seedSystemNotificationBaseline(baselineItems.map { it.id }, maxTime)
            }
            return
        }

        val brandNew = notifications.filter { it.id !in previousNotificationIds && it.id !in seenPopupIds && it.createdAtMillis >= firstOpenMillis && it.createdAtMillis >= System.currentTimeMillis() - 600_000L }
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
            NotificationAlertHelper.postIfNew(getApplication(), item, forceRepost = false)
            playNotificationSoundAndVibrate(getApplication())
        }
    }

    fun testReplayLatestNotification() {
        val latest = uiState.value.notifications.firstOrNull() ?: NotificationItem(
            id = "test_alert_replay",
            title = "Test Notification - Maidaan Live",
            message = "Heads-up popup, sound, and vibration replay verified.",
            createdAtMillis = System.currentTimeMillis(),
            formattedTime = "Just now",
            streamId = "",
            category = "general",
            isActive = true,
            headsUp = true,
            priority = 1,
        )
        viewModelScope.launch {
            prefs.markPopupSeen(latest.id)
            activePopup.value = latest
            NotificationAlertHelper.postIfNew(getApplication(), latest, forceRepost = true)
            playNotificationSoundAndVibrate(getApplication())
        }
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
                chatError.value = "Failed to send message: ${err.localizedMessage ?: "Please try again."}"
            }
            chatSending.value = false
        }
    }

    fun clearChatError() {
        chatError.value = null
    }
}
