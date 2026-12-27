package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.StreamItem

object ScheduleReminder {
    fun scheduleAll(context: Context, streams: List<StreamItem>) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()
        streams.forEach { stream ->
            val at = stream.scheduledAtMs
            if (at > now) {
                val intent = Intent(context, ScheduleReminderReceiver::class.java).putExtra("title", stream.title)
                val pending = PendingIntent.getBroadcast(context, stream.id.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                try {
                    if (Build.VERSION.SDK_INT >= 31 && alarm.canScheduleExactAlarms()) alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
                    else alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
                } catch (e: Exception) { try { alarm.set(AlarmManager.RTC_WAKEUP, at, pending) } catch (_: Exception) {} }
            }
        }
    }
}

class ScheduleReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel("match_schedule", "Match Schedule", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val title = intent.getStringExtra("title") ?: "Match"
        val notification = NotificationCompat.Builder(context, "match_schedule")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Match starting now")
            .setContentText(title)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        try { manager.notify(title.hashCode(), notification) } catch (_: Exception) {}
    }
}
