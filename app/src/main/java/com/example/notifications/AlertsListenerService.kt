package com.example.notifications

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.example.data.FirebaseProvider
import com.example.data.FirestoreParsers
import com.example.data.OneSignalPushBridge
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class AlertsListenerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var listenerRegistration: ListenerRegistration? = null
    private var isFirstSnapshot = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NotificationAlertHelper.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!OneSignalPushBridge.hasSystemNotificationPermission(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val startedForeground = runCatching {
            val notification = NotificationAlertHelper.buildServiceStatusNotification(this)
            val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                NotificationAlertHelper.FOREGROUND_SERVICE_NOTIFICATION_ID,
                notification,
                serviceType,
            )
            true
        }.getOrDefault(false)

        if (!startedForeground) {
            stopSelf()
            return START_NOT_STICKY
        }

        ensureFirestoreListener()
        return START_STICKY
    }

    private fun ensureFirestoreListener() {
        if (listenerRegistration != null) return
        runCatching {
            val firestore = FirebaseProvider.getFirestore(applicationContext)
            listenerRegistration = firestore.collection("notifications")
                .addSnapshotListener(MetadataChanges.EXCLUDE) { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    if (!OneSignalPushBridge.hasSystemNotificationPermission(applicationContext)) {
                        stopSelf()
                        return@addSnapshotListener
                    }

                    val wasFirst = isFirstSnapshot
                    isFirstSnapshot = false

                    val parsed = snapshot.documents
                        .mapNotNull { doc -> runCatching { FirestoreParsers.parseNotification(doc) }.getOrNull() }
                        .sortedByDescending { it.createdAtMillis }

                    serviceScope.launch {
                        runCatching {
                            NotificationAlertHelper.processBackgroundNotifications(
                                context = applicationContext,
                                items = parsed,
                                isInitialListenerSnapshot = wasFirst,
                            )
                        }
                    }
                }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // Ensure WorkManager periodic backup stays scheduled when task is swiped away
        if (OneSignalPushBridge.hasSystemNotificationPermission(applicationContext)) {
            AlertsBackgroundManager.schedulePeriodicPoll(applicationContext)
        }
    }

    override fun onDestroy() {
        listenerRegistration?.remove()
        listenerRegistration = null
        serviceScope.cancel()
        super.onDestroy()
    }
}
