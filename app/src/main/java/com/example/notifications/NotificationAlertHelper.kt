package com.example.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.LocalPreferencesRepository
import com.example.data.NotificationItem
import com.example.data.OneSignalPushBridge
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object NotificationAlertHelper {
    const val ALERT_CHANNEL_ID = OneSignalPushBridge.ALERT_CHANNEL_ID
    const val SERVICE_STATUS_CHANNEL_ID = "maidaan_alerts_service_status"
    const val FOREGROUND_SERVICE_NOTIFICATION_ID = 9001

    const val EXTRA_OPEN_ALERTS = "extra_open_alerts"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_STREAM_ID = "extra_stream_id"

    private const val TWENTY_FOUR_HOURS_MS = 86_400_000L
    private val postMutex = Mutex()

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val alertsChannel = NotificationChannel(
            ALERT_CHANNEL_ID,
            "Maidaan Live Match Alerts",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Live sports match updates and breaking notifications"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 300, 150, 300)
            setSound(soundUri, audioAttributes)
            enableLights(true)
        }
        manager.createNotificationChannel(alertsChannel)

        val serviceChannel = NotificationChannel(
            SERVICE_STATUS_CHANNEL_ID,
            "Maidaan Live Background Status",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Keeps live match alert listener active in background"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        manager.createNotificationChannel(serviceChannel)
    }

    fun buildServiceStatusNotification(context: Context): Notification {
        ensureChannels(context)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_OPEN_ALERTS, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            FOREGROUND_SERVICE_NOTIFICATION_ID,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(context, SERVICE_STATUS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_bell)
            .setContentTitle("Maidaan Live alerts ON")
            .setContentText("Live match updates ke liye alerts chalu hain")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .build()
    }

    /**
     * Pure selection helper for background sync/polling.
     * Ensures no old alerts are spammed on cold baseline and no duplicate IDs are alerted.
     */
    fun selectNewAlertsForBackground(
        items: List<NotificationItem>,
        seenIds: Set<String>,
        lastAlertTimeMs: Long,
        nowMs: Long = System.currentTimeMillis(),
    ): List<NotificationItem> {
        if (items.isEmpty()) return emptyList()
        val cutoff24h = nowMs - TWENTY_FOUR_HOURS_MS
        val effectiveCutoff = if (lastAlertTimeMs > 0L) maxOf(lastAlertTimeMs, cutoff24h) else cutoff24h

        return items
            .asSequence()
            .filter { it.isActive }
            .filter { it.id !in seenIds }
            .filter { it.createdAtMillis > effectiveCutoff }
            .sortedBy { it.createdAtMillis }
            .toList()
    }

    suspend fun postIfNew(
        context: Context,
        item: NotificationItem,
        forceRepost: Boolean = false,
    ): Boolean = postMutex.withLock {
        val appContext = context.applicationContext
        val prefs = LocalPreferencesRepository(appContext)
        val seenIds = prefs.getSeenSystemNotificationIds()
        if (!forceRepost && item.id in seenIds) {
            return@withLock false
        }

        prefs.recordSystemNotificationDelivered(item.id, item.createdAtMillis)

        if (!forceRepost && OneSignalPushBridge.wasRecentlyDeliveredByOneSignal(item.title, item.message)) {
            return@withLock false
        }

        return@withLock postHeadsUpSystemNotification(appContext, item)
    }

    suspend fun processBackgroundNotifications(
        context: Context,
        items: List<NotificationItem>,
        isInitialListenerSnapshot: Boolean,
    ) = postMutex.withLock {
        if (items.isEmpty()) return@withLock
        val appContext = context.applicationContext
        val prefs = LocalPreferencesRepository(appContext)
        val seenIds = prefs.getSeenSystemNotificationIds()
        val lastAlertTimeMs = prefs.getLastAlertTimeMs()
        val maxCreatedAt = items.maxOfOrNull { it.createdAtMillis } ?: 0L

        if (isInitialListenerSnapshot && lastAlertTimeMs == 0L && seenIds.isEmpty()) {
            // Establish baseline without spamming historical notifications on initial service attach
            prefs.seedSystemNotificationBaseline(
                notificationIds = items.map { it.id },
                maxCreatedAtMillis = maxOf(maxCreatedAt, System.currentTimeMillis()),
            )
            return@withLock
        }

        val candidates = selectNewAlertsForBackground(
            items = items,
            seenIds = seenIds,
            lastAlertTimeMs = lastAlertTimeMs,
        )

        if (candidates.isEmpty()) {
            prefs.seedSystemNotificationBaseline(
                notificationIds = items.map { it.id },
                maxCreatedAtMillis = maxCreatedAt,
            )
            return@withLock
        }

        val canNotify = OneSignalPushBridge.hasSystemNotificationPermission(appContext)
        // Post up to 3 most recent unseen alerts to avoid spamming if user was offline long
        val toPost = candidates.takeLast(3)
        toPost.forEach { item ->
            prefs.recordSystemNotificationDelivered(item.id, item.createdAtMillis)
            if (canNotify && !OneSignalPushBridge.wasRecentlyDeliveredByOneSignal(item.title, item.message)) {
                postHeadsUpSystemNotification(appContext, item)
            }
        }

        prefs.seedSystemNotificationBaseline(
            notificationIds = items.map { it.id },
            maxCreatedAtMillis = maxCreatedAt,
        )
    }

    fun postHeadsUpSystemNotification(context: Context, item: NotificationItem): Boolean {
        if (!OneSignalPushBridge.hasSystemNotificationPermission(context)) {
            return false
        }
        return runCatching {
            ensureChannels(context)
            val intent = Intent(context, MainActivity::class.java).apply {
                putExtra(EXTRA_OPEN_ALERTS, true)
                putExtra(EXTRA_NOTIFICATION_ID, item.id)
                putExtra(EXTRA_STREAM_ID, item.streamId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                item.id.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_bell)
                .setContentTitle(item.title)
                .setContentText(item.message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(item.message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .setSound(soundUri)
                .setVibrate(longArrayOf(0, 300, 150, 300))
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .build()

            NotificationManagerCompat.from(context).notify(item.id.hashCode(), notification)
            true
        }.getOrDefault(false)
    }
}
