package com.example.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.onesignal.OneSignal
import com.onesignal.notifications.INotificationClickEvent
import com.onesignal.notifications.INotificationClickListener
import com.onesignal.notifications.INotificationLifecycleListener
import com.onesignal.notifications.INotificationWillDisplayEvent
import com.onesignal.notifications.IPermissionObserver
import com.onesignal.user.subscriptions.IPushSubscriptionObserver
import com.onesignal.user.subscriptions.PushSubscriptionChangedState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object OneSignalPushBridge {
    const val ONESIGNAL_APP_ID = "22fcd381-b827-44fb-9736-bc05c9ad5425"
    const val ALERT_CHANNEL_ID = "maidaan_live_alerts"

    private val bridgeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isPushEnabled = MutableStateFlow(false)
    val isPushEnabled: StateFlow<Boolean> = _isPushEnabled.asStateFlow()

    private val _openAlertsCounter = MutableStateFlow(0)
    val openAlertsCounter: StateFlow<Int> = _openAlertsCounter.asStateFlow()

    @Volatile
    private var lastOneSignalTitle: String = ""

    @Volatile
    private var lastOneSignalBody: String = ""

    @Volatile
    private var lastOneSignalTimeMs: Long = 0L

    @Volatile
    private var initialized = false

    fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            initialized = true

            val appContext = context.applicationContext
            OneSignal.initWithContext(appContext, ONESIGNAL_APP_ID)

            OneSignal.Notifications.addClickListener(object : INotificationClickListener {
                override fun onClick(event: INotificationClickEvent) {
                    _openAlertsCounter.value = _openAlertsCounter.value + 1
                }
            })

            OneSignal.Notifications.addForegroundLifecycleListener(object : INotificationLifecycleListener {
                override fun onWillDisplay(event: INotificationWillDisplayEvent) {
                    lastOneSignalTitle = event.notification.title.orEmpty().trim()
                    lastOneSignalBody = event.notification.body.orEmpty().trim()
                    lastOneSignalTimeMs = System.currentTimeMillis()
                }
            })

            OneSignal.Notifications.addPermissionObserver(object : IPermissionObserver {
                override fun onNotificationPermissionChange(permission: Boolean) {
                    if (permission) {
                        runCatching { OneSignal.User.pushSubscription.optIn() }
                    }
                    refreshPushStatus(appContext)
                }
            })

            OneSignal.User.pushSubscription.addObserver(object : IPushSubscriptionObserver {
                override fun onPushSubscriptionChange(state: PushSubscriptionChangedState) {
                    refreshPushStatus(appContext)
                }
            })

            // If permission already granted on launch, ensure OneSignal subscription is opted in
            if (hasSystemNotificationPermission(appContext)) {
                runCatching { OneSignal.User.pushSubscription.optIn() }
            }
            refreshPushStatus(appContext)
        }
    }

    fun requestPermissionAndOptIn(context: Context) {
        val appContext = context.applicationContext
        bridgeScope.launch {
            runCatching {
                val granted = OneSignal.Notifications.requestPermission(true)
                if (granted || hasSystemNotificationPermission(appContext)) {
                    OneSignal.User.pushSubscription.optIn()
                }
            }
            refreshPushStatus(appContext)
        }
    }

    fun optInIfPermitted(context: Context) {
        val appContext = context.applicationContext
        if (hasSystemNotificationPermission(appContext)) {
            runCatching { OneSignal.User.pushSubscription.optIn() }
        }
        refreshPushStatus(appContext)
    }

    fun refreshPushStatus(context: Context) {
        val permGranted = hasSystemNotificationPermission(context) &&
            runCatching { OneSignal.Notifications.permission }.getOrDefault(true)
        val optedIn = runCatching { OneSignal.User.pushSubscription.optedIn }.getOrDefault(false)
        _isPushEnabled.value = permGranted && optedIn
    }

    fun wasRecentlyDeliveredByOneSignal(title: String, message: String): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastOneSignalTimeMs > 15_000L) return false
        val t = title.trim()
        val m = message.trim()
        val sameTitle = lastOneSignalTitle.isNotBlank() && lastOneSignalTitle.equals(t, ignoreCase = true)
        val sameBody = lastOneSignalBody.isNotBlank() && lastOneSignalBody.equals(m, ignoreCase = true)
        return sameTitle || sameBody
    }

    fun hasSystemNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
