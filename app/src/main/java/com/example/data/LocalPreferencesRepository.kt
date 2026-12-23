package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.maidaanDataStore by preferencesDataStore(name = "maidaan_live_prefs")

class LocalPreferencesRepository(private val context: Context) {

    private object Keys {
        val FAVORITE_IDS = stringSetPreferencesKey("favorite_stream_ids")
        val REMINDER_IDS = stringSetPreferencesKey("reminder_stream_ids")
        val READ_NOTIFICATION_IDS = stringSetPreferencesKey("read_notification_ids")
        val SEEN_POPUP_IDS = stringSetPreferencesKey("seen_popup_notification_ids")
        val PERMISSION_SCREEN_SHOWN = booleanPreferencesKey("permission_screen_shown")
        val GUEST_DISPLAY_NAME = stringPreferencesKey("guest_display_name")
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

    val permissionScreenShown: Flow<Boolean> = context.maidaanDataStore.data.map { prefs ->
        prefs[Keys.PERMISSION_SCREEN_SHOWN] ?: false
    }

    val guestDisplayName: Flow<String> = context.maidaanDataStore.data.map { prefs ->
        prefs[Keys.GUEST_DISPLAY_NAME].orEmpty()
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
