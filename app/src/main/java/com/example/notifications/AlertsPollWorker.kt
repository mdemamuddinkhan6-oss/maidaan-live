package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.FirebaseProvider
import com.example.data.FirestoreParsers
import com.example.data.OneSignalPushBridge
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

class AlertsPollWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (!OneSignalPushBridge.hasSystemNotificationPermission(applicationContext)) {
            return Result.success()
        }

        return runCatching {
            val firestore = FirebaseProvider.getFirestore(applicationContext)
            val snapshot = runCatching {
                firestore.collection("notifications").get(Source.SERVER).await()
            }.getOrElse {
                firestore.collection("notifications").get().await()
            }

            val parsed = snapshot.documents
                .mapNotNull { doc -> runCatching { FirestoreParsers.parseNotification(doc) }.getOrNull() }
                .sortedByDescending { it.createdAtMillis }

            NotificationAlertHelper.processBackgroundNotifications(
                context = applicationContext,
                items = parsed,
                isInitialListenerSnapshot = false,
            )
            Result.success()
        }.getOrElse {
            if (runAttemptCount < 2) Result.retry() else Result.success()
        }
    }
}
