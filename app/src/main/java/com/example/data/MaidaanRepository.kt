package com.example.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

data class StreamsSnapshot(
    val streams: List<StreamItem> = emptyList(),
    val connectionState: ConnectionState = ConnectionState.LOADING,
    val errorMessage: String? = null,
)

data class NotificationsSnapshot(
    val notifications: List<NotificationItem> = emptyList(),
    val connectionState: ConnectionState = ConnectionState.LOADING,
    val errorMessage: String? = null,
)

class MaidaanRepository(private val firestore: FirebaseFirestore) {

    private val usesTopLevelChat = ConcurrentHashMap<String, Boolean>()

    fun observeStreams(): Flow<StreamsSnapshot> = callbackFlow {
        trySend(StreamsSnapshot(connectionState = ConnectionState.LOADING))
        val registration = firestore.collection("streams")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(
                        StreamsSnapshot(
                            streams = emptyList(),
                            connectionState = ConnectionState.ERROR,
                            errorMessage = error.localizedMessage ?: "Server se connect nahi ho paya",
                        )
                    )
                    return@addSnapshotListener
                }
                val parsed = snapshot?.documents
                    ?.mapNotNull { doc -> runCatching { FirestoreParsers.parseStream(doc) }.getOrNull() }
                    ?.sortedWith(
                        compareByDescending<StreamItem> { it.isLive }
                            .thenByDescending { it.orderWeight }
                            .thenBy { it.title }
                    )
                    .orEmpty()
                trySend(
                    StreamsSnapshot(
                        streams = parsed,
                        connectionState = ConnectionState.CONNECTED,
                    )
                )
            }
        awaitClose { registration.remove() }
    }

    fun observeSettings(): Flow<AppSettings> = callbackFlow {
        var settingsDocs = emptyList<DocumentSnapshot>()
        var legacyBannerDocs = emptyList<DocumentSnapshot>()
        var appConfigDocs = emptyList<DocumentSnapshot>()

        fun emitMerged() {
            val parsed = runCatching {
                FirestoreParsers.parseSettings(settingsDocs, legacyBannerDocs, appConfigDocs)
            }.getOrDefault(AppSettings())
            trySend(parsed)
        }

        val settingsReg = firestore.collection("settings")
            .addSnapshotListener { snapshot, _ ->
                settingsDocs = snapshot?.documents.orEmpty()
                emitMerged()
            }

        val bannersReg = firestore.collection("banners")
            .addSnapshotListener { snapshot, _ ->
                legacyBannerDocs = snapshot?.documents.orEmpty()
                emitMerged()
            }

        val appConfigReg = firestore.collection("appConfig")
            .addSnapshotListener { snapshot, _ ->
                appConfigDocs = snapshot?.documents.orEmpty()
                emitMerged()
            }

        awaitClose {
            settingsReg.remove()
            bannersReg.remove()
            appConfigReg.remove()
        }
    }

    fun observeNotifications(): Flow<NotificationsSnapshot> = callbackFlow {
        trySend(NotificationsSnapshot(connectionState = ConnectionState.LOADING))
        val registration = firestore.collection("notifications")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(
                        NotificationsSnapshot(
                            notifications = emptyList(),
                            connectionState = ConnectionState.ERROR,
                            errorMessage = error.localizedMessage,
                        )
                    )
                    return@addSnapshotListener
                }
                val parsed = snapshot?.documents
                    ?.mapNotNull { doc -> runCatching { FirestoreParsers.parseNotification(doc) }.getOrNull() }
                    ?.sortedByDescending { it.createdAtMillis }
                    .orEmpty()
                trySend(
                    NotificationsSnapshot(
                        notifications = parsed,
                        connectionState = ConnectionState.CONNECTED,
                    )
                )
            }
        awaitClose { registration.remove() }
    }

    fun observeChat(streamId: String): Flow<List<ChatMessage>> = callbackFlow {
        var subCollectionMsgs = emptyList<ChatMessage>()
        var rootCollectionMsgs = emptyList<ChatMessage>()

        fun emitMerged() {
            val merged = (subCollectionMsgs + rootCollectionMsgs)
                .associateBy { it.id }
                .values
                .sortedBy { it.createdAtMillis }
            trySend(merged)
        }

        val subReg = firestore.collection("streams")
            .document(streamId)
            .collection("chat")
            .addSnapshotListener { snapshot, _ ->
                subCollectionMsgs = snapshot?.documents
                    ?.mapNotNull { doc -> runCatching { FirestoreParsers.parseChatMessage(doc) }.getOrNull() }
                    .orEmpty()
                if (subCollectionMsgs.isNotEmpty()) {
                    usesTopLevelChat[streamId] = false
                }
                emitMerged()
            }

        val rootReg = firestore.collection("chat")
            .whereEqualTo("streamId", streamId)
            .addSnapshotListener { snapshot, _ ->
                rootCollectionMsgs = snapshot?.documents
                    ?.mapNotNull { doc -> runCatching { FirestoreParsers.parseChatMessage(doc) }.getOrNull() }
                    .orEmpty()
                if (rootCollectionMsgs.isNotEmpty() && subCollectionMsgs.isEmpty()) {
                    usesTopLevelChat[streamId] = true
                }
                emitMerged()
            }

        awaitClose {
            subReg.remove()
            rootReg.remove()
        }
    }

    suspend fun sendChatMessage(
        streamId: String,
        userName: String,
        messageText: String,
    ): Result<Unit> = runCatching {
        val cleanName = userName.trim().ifBlank { "Guest" }
        val cleanMsg = messageText.trim()
        require(cleanMsg.isNotEmpty()) { "Message khali nahi ho sakta" }

        val payload = hashMapOf(
            "text" to cleanMsg,
            "streamId" to streamId,
            "userName" to cleanName,
            "createdAt" to FieldValue.serverTimestamp(),
        )

        val useRoot = usesTopLevelChat[streamId] == true
        if (useRoot) {
            firestore.collection("chat").add(payload).await()
        } else {
            firestore.collection("streams")
                .document(streamId)
                .collection("chat")
                .add(payload)
                .await()
        }
    }
}
