package com.example.notifications

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.OneSignalPushBridge
import java.util.concurrent.TimeUnit

object AlertsBackgroundManager {
    private const val PERIODIC_POLL_WORK_NAME = "maidaan_alerts_periodic_poll"

    fun startIfPermitted(
        context: Context,
        startForegroundService: Boolean = true,
    ) {
        val appContext = context.applicationContext
        if (!OneSignalPushBridge.hasSystemNotificationPermission(appContext)) {
            return
        }

        NotificationAlertHelper.ensureChannels(appContext)
        schedulePeriodicPoll(appContext)

        if (startForegroundService) {
            runCatching {
                val serviceIntent = Intent(appContext, AlertsListenerService::class.java)
                ContextCompat.startForegroundService(appContext, serviceIntent)
            }
        }
    }

    fun schedulePeriodicPoll(context: Context) {
        val appContext = context.applicationContext
        if (!OneSignalPushBridge.hasSystemNotificationPermission(appContext)) {
            return
        }
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<AlertsPollWorker>(
                repeatInterval = 15L,
                repeatIntervalTimeUnit = TimeUnit.MINUTES,
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
                PERIODIC_POLL_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }

    fun onBootOrPackageReplaced(context: Context) {
        val appContext = context.applicationContext
        if (!OneSignalPushBridge.hasSystemNotificationPermission(appContext)) {
            return
        }
        startIfPermitted(appContext, startForegroundService = true)
    }
}
