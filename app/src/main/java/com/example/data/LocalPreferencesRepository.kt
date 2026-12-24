package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.maidaanDataStore by preferencesDataStore(name = "maidaan_live_prefs")

class LocalPreferencesRepository(private val context: Context) {

    /** First time this install was opened; older messages are never shown. */
    fun firstOpenMillis(): Long {
        val sp = context.getSharedPreferences("maidaan_first_open", Context.MODE_PRIVATE)
        val existing = sp.getLong("first_open_millis", 0L)
        if (existing > 0L) return existing
        val now = System.currentTimeMillis()
        sp.edit().putLong("first_open_millis", now).apply()
        return now
    }

    val dismissedUpdateKey: Flow<String> = context.maidaanDataStore.data.map { it[Keys.DISMISSED_UPDATE_KEY] ?: "" }
    suspend fun saveDismissedUpdateKey(key: String) { context.maidaanDataStore.edit { it[Keys.DISMISSED_UPDATE_KEY] = key } }
    private object Keys {
        val FAVORITE_IDS = stringSetPreferencesKey("favorite_stream_ids")
        val REMINDER_IDS = stringSetPreferencesKey("reminder_stream_ids")
        val READ_NOTIFICATION_IDS = stringSetPreferencesKey("read_notification_ids")
        val DISMISSED_UPDATE_KEY = stringPreferencesKey("dismissed_update_key")
        val SEEN_POPUP_IDS = stringSetPreferencesKey("seen_popup_notification_ids")
        val SEEN_SYSTEM_NOTIF_IDS = stringSetPreferencesKey("seen_system_notification_ids")
        val SEEN_LIVE_ALERT_KEYS = stringSetPreferencesKey("seen_live_stream_alert_keys")
        val LAST_ALERT_TIME_MS = longPreferencesKey("last_alert_time_ms")
        val PERMISSION_SCREEN_SHOWN = booleanPreferencesKey("permission_screen_shown")
        val GUEST_DISPLAY_NAME = stringPreferencesKey("guest_display_name")

        // Cached settings/update so forceUpdate stays respected when offline
        val UPDATE_IS_ACTIVE = booleanPreferencesKey("update_is_active")
        val UPDATE_LATEST_CODE = intPreferencesKey("update_latest_version_code")
        val UPDATE_LATEST_NAME = stringPreferencesKey("update_latest_version_name")
        val UPDATE_APK_URL = stringPreferencesKey("update_apk_url")
        val UPDATE_FORCE = booleanPreferencesKey("update_force")
        val UPDATE_MESSAGE = stringPreferencesKey("update_message")
    }

    val favoriteIds: Flow<Set<String>> = context.maidaanDataStore.data.map { prefs ->
        prefs[Keys.FAVORITE_IDS] ?: emptySet()
    }

    val reminderIds: Flow<Set<String>> = context.maidaanDataStore.data.map { prefs ->
        prefs[Keys.REMINDER_IDS] ?: emptySet()
    }

    val readNotificationIds: Flow<Set<String>> = context.maidaanDataStore.data.map { prefs ->
        prefs[Keys.READ_NOTIFICATION_IDS] ?: emptySet()
    }

    val seenPopupIds: Flow<Set<String>> = context.maidaanDataStore.data.map { prefs ->
        prefs[Keys.SEEN_POPUP_IDS] ?: emptySet()
    }

    val seenLiveAlertKeys: Flow<Set<String>> = context.maidaanDataStore.data.map { prefs ->
        prefs[Keys.SEEN_LIVE_ALERT_KEYS] ?: emptySet()
    }

    val permissionScreenShown: Flow<Boolean> = context.maidaanDataStore.data.map { prefs ->
        prefs[Keys.PERMISSION_SCREEN_SHOWN] ?: false
    }

    val guestDisplayName: Flow<String> = context.maidaanDataStore.data.map { prefs ->
        prefs[Keys.GUEST_DISPLAY_NAME].orEmpty()
    }

    val cachedUpdateInfo: Flow<AppUpdateInfo> = context.maidaanDataStore.data.map { prefs ->
        AppUpdateInfo(
            isActive = prefs[Keys.UPDATE_IS_ACTIVE] ?: false,
            latestVersionCode = prefs[Keys.UPDATE_LATEST_CODE] ?: 0,
            latestVersionName = prefs[Keys.UPDATE_LATEST_NAME].orEmpty(),
            apkUrl = prefs[Keys.UPDATE_APK_URL].orEmpty(),
            forceUpdate = prefs[Keys.UPDATE_FORCE] ?: false,
            updateMessage = prefs[Keys.UPDATE_MESSAGE].orEmpty(),
        )
    }

    suspend fun saveCachedUpdateInfo(info: AppUpdateInfo) {
        context.maidaanDataStore.edit { prefs ->
            prefs[Keys.UPDATE_IS_ACTIVE] = info.isActive
            prefs[Keys.UPDATE_LATEST_CODE] = info.latestVersionCode
            prefs[Keys.UPDATE_LATEST_NAME] = info.latestVersionName
            prefs[Keys.UPDATE_APK_URL] = info.apkUrl
            prefs[Keys.UPDATE_FORCE] = info.forceUpdate
            prefs[Keys.UPDATE_MESSAGE] = info.updateMessage
        }
    }

    suspend fun getSeenLiveAlertKeys(): Set<String> {
        return context.maidaanDataStore.data.first()[Keys.SEEN_LIVE_ALERT_KEYS] ?: emptySet()
    }

    suspend fun recordLiveAlertKeys(keys: Collection<String>) {
        if (keys.isEmpty()) return
        context.maidaanDataStore.edit { prefs ->
            val current = prefs[Keys.SEEN_LIVE_ALERT_KEYS] ?: emptySet()
            val updated = (current + keys.filter { it.isNotBlank() }).toList().takeLast(300).toSet()
            prefs[Keys.SEEN_LIVE_ALERT_KEYS] = updated
        }
    }

    suspend fun getSeenSystemNotificationIds(): Set<String> {
        return context.maidaanDataStore.data.first()[Keys.SEEN_SYSTEM_NOTIF_IDS] ?: emptySet()
    }

    suspend fun getLastAlertTimeMs(): Long {
        return context.maidaanDataStore.data.first()[Keys.LAST_ALERT_TIME_MS] ?: 0L
    }

    suspend fun recordSystemNotificationDelivered(notificationId: String, createdAtMillis: Long) {
        if (notificationId.isBlank()) return
        context.maidaanDataStore.edit { prefs ->
            val currentIds = prefs[Keys.SEEN_SYSTEM_NOTIF_IDS] ?: emptySet()
            val updatedIds = (currentIds + notificationId).toList().takeLast(200).toSet()
            prefs[Keys.SEEN_SYSTEM_NOTIF_IDS] = updatedIds
            val currentTime = prefs[Keys.LAST_ALERT_TIME_MS] ?: 0L
            if (createdAtMillis > currentTime) {
                prefs[Keys.LAST_ALERT_TIME_MS] = createdAtMillis
            }
        }
    }

    suspend fun seedSystemNotificationBaseline(notificationIds: Collection<String>, maxCreatedAtMillis: Long) {
        context.maidaanDataStore.edit { prefs ->
            val currentIds = prefs[Keys.SEEN_SYSTEM_NOTIF_IDS] ?: emptySet()
            val updatedIds = (currentIds + notificationIds.filter { it.isNotBlank() }).toList().takeLast(200).toSet()
            prefs[Keys.SEEN_SYSTEM_NOTIF_IDS] = updatedIds
            val currentTime = prefs[Keys.LAST_ALERT_TIME_MS] ?: 0L
            val targetTime = maxOf(currentTime, maxCreatedAtMillis)
            if (targetTime > 0L) {
                prefs[Keys.LAST_ALERT_TIME_MS] = targetTime
            }
        }
    }

    suspend fun toggleFavorite(streamId: String) {
        context.maidaanDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_IDS] ?: emptySet()
            prefs[Keys.FAVORITE_IDS] = if (streamId in current) current - streamId else current + streamId
        }
    }

    suspend fun toggleReminder(streamId: String) {
        context.maidaanDataStore.edit { prefs ->
            val current = prefs[Keys.REMINDER_IDS] ?: emptySet()
            prefs[Keys.REMINDER_IDS] = if (streamId in current) current - streamId else current + streamId
        }
    }

    suspend fun markNotificationsRead(notificationIds: Collection<String>) {
        if (notificationIds.isEmpty()) return
        context.maidaanDataStore.edit { prefs ->
            val current = prefs[Keys.READ_NOTIFICATION_IDS] ?: emptySet()
            prefs[Keys.READ_NOTIFICATION_IDS] = current + notificationIds
        }
    }

    suspend fun markPopupSeen(notificationId: String) {
        if (notificationId.isBlank()) return
        context.maidaanDataStore.edit { prefs ->
            val current = prefs[Keys.SEEN_POPUP_IDS] ?: emptySet()
            prefs[Keys.SEEN_POPUP_IDS] = current + notificationId
        }
    }

    suspend fun setPermissionScreenShown(shown: Boolean) {
        context.maidaanDataStore.edit { prefs ->
            prefs[Keys.PERMISSION_SCREEN_SHOWN] = shown
        }
    }

    suspend fun saveGuestDisplayName(name: String) {
        val clean = name.trim().take(24)
        context.maidaanDataStore.edit { prefs ->
            prefs[Keys.GUEST_DISPLAY_NAME] = clean
        }
    }
}
