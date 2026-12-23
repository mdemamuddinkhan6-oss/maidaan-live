package com.example

import android.app.Application
import com.example.data.OneSignalPushBridge
import com.example.notifications.AlertsBackgroundManager
import com.example.notifications.NotificationAlertHelper

class MaidaanApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationAlertHelper.ensureChannels(this)
        OneSignalPushBridge.initialize(this)
        AlertsBackgroundManager.schedulePeriodicPoll(this)
    }
}
