package com.example

import android.app.Notification
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.data.ConnectionState
import com.example.data.NotificationItem
import com.example.notifications.AlertsBackgroundManager
import com.example.notifications.NotificationAlertHelper
import com.example.ui.MaidaanUiState
import com.example.ui.components.decodeDataImageBytes
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.sanitizeAndValidateHlsUrl
import com.example.ui.theme.MaidaanLiveTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MaidaanLogicTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `home screen renders cleanly without crash`() {
        composeRule.setContent {
            MaidaanLiveTheme {
                HomeScreen(
                    uiState = MaidaanUiState(streamsState = ConnectionState.CONNECTED),
                    onWatchStream = {},
                    onToggleFavorite = {},
                    onToggleReminder = {},
                    onSeeAllLive = {},
                )
            }
        }
        composeRule.onNodeWithTag("home_lazy_list").assertIsDisplayed()
        composeRule.onNodeWithText("Abhi koi live match nahi hai").assertIsDisplayed()
    }

    @Test
    fun `sanitizeAndValidateHlsUrl accepts mux https stream`() {
        val url = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
        assertEquals(url, sanitizeAndValidateHlsUrl(url))
    }

    @Test
    fun `sanitizeAndValidateHlsUrl trims spaces newlines and accepts token query`() {
        val raw = "  \nhttps://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8?token=test123 \r\n "
        assertEquals(
            "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8?token=test123",
            sanitizeAndValidateHlsUrl(raw),
        )
    }

    @Test
    fun `sanitizeAndValidateHlsUrl accepts http cleartext and query m3u8`() {
        val httpUrl = "http://live.maidaan.example/channel1.m3u8"
        val queryM3u8 = "https://cdn.maidaan.example/play?format=m3u8&token=abc"
        assertEquals(httpUrl, sanitizeAndValidateHlsUrl(httpUrl))
        assertEquals(queryM3u8, sanitizeAndValidateHlsUrl(queryM3u8))
    }

    @Test
    fun `sanitizeAndValidateHlsUrl rejects invalid or empty urls`() {
        assertNull(sanitizeAndValidateHlsUrl(""))
        assertNull(sanitizeAndValidateHlsUrl("   \n"))
        assertNull(sanitizeAndValidateHlsUrl("ftp://example.com/stream.m3u8"))
        assertNull(sanitizeAndValidateHlsUrl("https://example.com/video.mp4"))
    }

    @Test
    fun `decodeDataImageBytes handles valid and malformed base64 safely`() {
        // 1x1 PNG base64
        val validDataUri = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
        val decoded = decodeDataImageBytes(validDataUri)
        assertNotNull(decoded)
        assertTrue((decoded?.size ?: 0) > 0)

        assertNull(decodeDataImageBytes("https://example.com/banner.jpg"))
        assertNull(decodeDataImageBytes("data:image/png;base64,"))
        assertNull(decodeDataImageBytes("data:image/png;base64,!!!not-base64!!!"))
    }

    @Test
    fun `selectNewAlertsForBackground filters duplicates older timestamps and inactive items`() {
        val now = 1_700_000_000_000L
        val lastAlertTime = now - 60_000L
        val items = listOf(
            NotificationItem(
                id = "already_seen",
                title = "Seen",
                message = "Already seen",
                createdAtMillis = now - 10_000L,
                formattedTime = "Abhi",
                streamId = "",
                category = "general",
                isActive = true,
                headsUp = true,
                priority = 1,
            ),
            NotificationItem(
                id = "older_than_last",
                title = "Old",
                message = "Old item",
                createdAtMillis = now - 120_000L,
                formattedTime = "2 min pehle",
                streamId = "",
                category = "general",
                isActive = true,
                headsUp = true,
                priority = 1,
            ),
            NotificationItem(
                id = "inactive_item",
                title = "Inactive",
                message = "Disabled",
                createdAtMillis = now - 5_000L,
                formattedTime = "Abhi",
                streamId = "",
                category = "general",
                isActive = false,
                headsUp = true,
                priority = 1,
            ),
            NotificationItem(
                id = "brand_new",
                title = "IND vs AUS LIVE",
                message = "Match shuru ho gaya!",
                createdAtMillis = now - 1_000L,
                formattedTime = "Abhi",
                streamId = "match1",
                category = "match",
                isActive = true,
                headsUp = true,
                priority = 1,
            ),
        )

        val selected = NotificationAlertHelper.selectNewAlertsForBackground(
            items = items,
            seenIds = setOf("already_seen"),
            lastAlertTimeMs = lastAlertTime,
            nowMs = now,
        )

        assertEquals(listOf("brand_new"), selected.map { it.id })
    }

    @Test
    fun `buildServiceStatusNotification creates ongoing alerts ON notification`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val notification = NotificationAlertHelper.buildServiceStatusNotification(context)
        assertTrue((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0)
        assertEquals(
            "Maidaan Live alerts ON",
            notification.extras.getString(Notification.EXTRA_TITLE),
        )
    }

    @Test
    fun `startIfPermitted does not crash when POST_NOTIFICATIONS is denied`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AlertsBackgroundManager.startIfPermitted(context, startForegroundService = true)
        AlertsBackgroundManager.onBootOrPackageReplaced(context)
    }
}
