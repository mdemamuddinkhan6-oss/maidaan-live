package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import com.example.data.OneSignalPushBridge

class MaidaanApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        createHighImportanceNotificationChannel()
        OneSignalPushBridge.initialize(this)
    }

    private fun createHighImportanceNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val channel = NotificationChannel(
                OneSignalPushBridge.ALERT_CHANNEL_ID,
                "Maidaan Live Match Alerts",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Live sports match updates and breaking notifications"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 300, 150, 300)
                setSound(soundUri, audioAttributes)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }
}
