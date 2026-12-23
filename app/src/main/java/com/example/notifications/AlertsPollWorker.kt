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

            val notifSnapshot = runCatching {
                firestore.collection("notifications").get(Source.SERVER).await()
            }.getOrElse {
                firestore.collection("notifications").get().await()
            }
            val parsedNotifs = notifSnapshot.documents
                .mapNotNull { doc -> runCatching { FirestoreParsers.parseNotification(doc) }.getOrNull() }
                .sortedByDescending { it.createdAtMillis }

            NotificationAlertHelper.processBackgroundNotifications(
                context = applicationContext,
                items = parsedNotifs,
                isInitialListenerSnapshot = false,
            )

            val streamsSnapshot = runCatching {
                firestore.collection("streams").get(Source.SERVER).await()
            }.getOrElse {
                firestore.collection("streams").get().await()
            }
            val parsedStreams = streamsSnapshot.documents
                .mapNotNull { doc -> runCatching { FirestoreParsers.parseStream(doc) }.getOrNull() }

            NotificationAlertHelper.processBackgroundLiveStreams(
                context = applicationContext,
                streams = parsedStreams,
                isInitialListenerSnapshot = false,
            )

            Result.success()
        }.getOrElse {
            if (runAttemptCount < 2) Result.retry() else Result.success()
        }
    }
}
