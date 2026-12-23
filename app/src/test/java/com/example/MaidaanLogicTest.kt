package com.example

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppUpdateInfo
import com.example.data.ConnectionState
import com.example.data.FirestoreParsers
import com.example.data.NotificationItem
import com.example.data.StreamHeaders
import com.example.data.StreamItem
import com.example.notifications.AlertsBackgroundManager
import com.example.notifications.NotificationAlertHelper
import com.example.ui.MaidaanUiState
import com.example.ui.components.calculateInSampleSize
import com.example.ui.components.decodeDataImageBytes
import com.example.ui.components.decodeDownsampledDataImage
import com.example.ui.components.isBase64ImageSource
import com.example.ui.components.sha256Key
import com.example.ui.screens.DEFAULT_BROWSER_USER_AGENT
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.UpdateScreen
import com.example.ui.screens.buildHlsRequestHeaders
import com.example.ui.screens.classifyHttpStatusError
import com.example.ui.screens.classifyPlaybackError
import com.example.ui.screens.effectiveUserAgent
import com.example.ui.screens.isTransientPlaybackError
import com.example.ui.screens.sanitizeAndValidateHlsUrl
import com.example.ui.screens.shouldForceHlsMimeType
import com.example.ui.theme.MaidaanLiveTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MaidaanLogicTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `home screen renders cleanly in English without crash`() {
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
        composeRule.onNodeWithTag("home_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("home_refresh_button").assertIsDisplayed()
        composeRule.onNodeWithText("No live matches right now").assertIsDisplayed()
    }

    @Test
    fun `update screen hides Later button when forceUpdate is true`() {
        composeRule.setContent {
            MaidaanLiveTheme {
                UpdateScreen(
                    updateInfo = AppUpdateInfo(
                        isActive = true,
                        latestVersionCode = 5,
                        latestVersionName = "1.3.0",
                        apkUrl = "https://example.com/maidaan-1.3.0.apk",
                        forceUpdate = true,
                        updateMessage = "Critical playback fix.",
                    ),
                    currentVersionName = "1.2.0",
                    onDismissLater = {},
                )
            }
        }
        composeRule.onNodeWithTag("app_update_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("update_now_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Update Required").assertIsDisplayed()
        composeRule.onNodeWithTag("update_later_button").assertDoesNotExist()
    }

    @Test
    fun `application identity matches new package name and version 2_0_0`() {
        assertEquals("com.maidaanlive.app", BuildConfig.APPLICATION_ID)
        assertEquals(10, BuildConfig.VERSION_CODE)
        assertEquals("2.0.0", BuildConfig.VERSION_NAME)
    }

    @Test
    fun `sanitizeAndValidateHlsUrl accepts mux https stream`() {
        val url = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
        assertEquals(url, sanitizeAndValidateHlsUrl(url))
        assertTrue(shouldForceHlsMimeType(url))
    }

    @Test
    fun `sanitizeAndValidateHlsUrl trims encodes spaces and forces HLS mime on token links`() {
        val raw = "  \nhttps://test-streams.mux.dev/x36xhzz/my stream.m3u8?token=test 123 \r\n "
        val sanitized = sanitizeAndValidateHlsUrl(raw)
        assertEquals(
            "https://test-streams.mux.dev/x36xhzz/my%20stream.m3u8?token=test%20123",
            sanitized,
        )
        assertTrue(shouldForceHlsMimeType(sanitized!!))
        assertFalse(shouldForceHlsMimeType("https://example.com/video.mp4"))
    }

    @Test
    fun `sanitizeAndValidateHlsUrl accepts http cleartext and query m3u8`() {
        val httpUrl = "http://live.maidaan.example/channel1.m3u8"
        val queryM3u8 = "https://cdn.maidaan.example/play?format=m3u8&token=abc"
        assertEquals(httpUrl, sanitizeAndValidateHlsUrl(httpUrl))
        assertEquals(queryM3u8, sanitizeAndValidateHlsUrl(queryM3u8))
        assertTrue(shouldForceHlsMimeType(queryM3u8))
    }

    @Test
    fun `sanitizeAndValidateHlsUrl rejects invalid or empty urls`() {
        assertNull(sanitizeAndValidateHlsUrl(""))
        assertNull(sanitizeAndValidateHlsUrl("   \n"))
        assertNull(sanitizeAndValidateHlsUrl("ftp://example.com/stream.m3u8"))
        assertNull(sanitizeAndValidateHlsUrl("https://example.com/video.mp4"))
    }

    @Test
    fun `hls request headers include referer origin and effective user agent`() {
        val custom = StreamHeaders(
            referer = "https://player.example.com/",
            origin = "https://player.example.com",
            userAgent = "CustomAgent/1.0",
        )
        val headerMap = buildHlsRequestHeaders(custom)
        assertEquals("https://player.example.com/", headerMap["Referer"])
        assertEquals("https://player.example.com", headerMap["Origin"])
        assertEquals("CustomAgent/1.0", effectiveUserAgent(custom))

        val empty = StreamHeaders()
        assertTrue(buildHlsRequestHeaders(empty).isEmpty())
        assertEquals(DEFAULT_BROWSER_USER_AGENT, effectiveUserAgent(empty))
    }

    @Test
    fun `http and playback error classifier distinguishes transient vs permanent errors`() {
        assertTrue(classifyHttpStatusError(403).contains("403"))
        assertTrue(classifyHttpStatusError(404).contains("404"))
        assertTrue(classifyHttpStatusError(410).contains("410"))
        assertTrue(classifyHttpStatusError(502).contains("502"))
        assertTrue(classifyPlaybackError(null, hasValidUrl = false).contains("Invalid or empty"))

        val forbiddenCause = HttpDataSource.InvalidResponseCodeException(
            403,
            "Forbidden",
            null,
            emptyMap(),
            DataSpec(android.net.Uri.parse("https://example.com/live.m3u8")),
            ByteArray(0),
        )
        val forbiddenEx = PlaybackException(
            "HTTP 403",
            forbiddenCause,
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        )
        assertFalse(isTransientPlaybackError(forbiddenEx))
        assertTrue(classifyPlaybackError(forbiddenEx, hasValidUrl = true).contains("403"))

        val timeoutEx = PlaybackException(
            "Timeout",
            null,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        )
        assertTrue(isTransientPlaybackError(timeoutEx))
        assertTrue(classifyPlaybackError(timeoutEx, hasValidUrl = true).contains("timed out"))

        val malformedEx = PlaybackException(
            "Bad manifest",
            null,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
        )
        assertFalse(isTransientPlaybackError(malformedEx))
        assertTrue(classifyPlaybackError(malformedEx, hasValidUrl = true).contains("Not a valid HLS playlist"))
    }

    @Test
    fun `real base64 jpeg data URI and raw base64 decode cleanly with whitespace stripped`() {
        // Real valid 2x2 JPEG bytes encoded to base64
        val jpegBitmapSource = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        val jpegBytes = ByteArrayOutputStream().use { baos ->
            jpegBitmapSource.compress(Bitmap.CompressFormat.JPEG, 90, baos)
            baos.toByteArray()
        }
        val rawJpegBase64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        assertTrue("Expected JPEG base64 prefix /9j/", rawJpegBase64.startsWith("/9j/"))

        val dataUriWithSpaces = "  data:image/jpeg;base64,${rawJpegBase64.chunked(12).joinToString("\n ")}  "
        assertTrue(isBase64ImageSource(dataUriWithSpaces))
        val decodedUriBytes = decodeDataImageBytes(dataUriWithSpaces)
        assertNotNull(decodedUriBytes)
        assertEquals(jpegBytes.size, decodedUriBytes?.size)

        val decodedUriBitmap = decodeDownsampledDataImage(dataUriWithSpaces, reqWidth = 320, reqHeight = 180)
        assertNotNull(decodedUriBitmap)

        // Raw base64 without data:image prefix
        val rawWithNewlines = rawJpegBase64.chunked(10).joinToString("\r\n ")
        assertTrue(isBase64ImageSource(rawWithNewlines))
        assertNotNull(decodeDataImageBytes(rawWithNewlines))
        assertNotNull(decodeDownsampledDataImage(rawWithNewlines, reqWidth = 320, reqHeight = 180))

        // Different content produces different SHA-256 cache keys
        assertNotEquals(sha256Key(dataUriWithSpaces), sha256Key("${dataUriWithSpaces}A"))

        assertFalse(isBase64ImageSource("https://example.com/banner.jpg"))
        assertNull(decodeDataImageBytes("https://example.com/banner.jpg"))
        assertNull(decodeDataImageBytes("data:image/jpeg;base64,"))
        assertNull(decodeDataImageBytes("data:image/jpeg;base64,!!!not-base64!!!"))
    }

    @Test
    fun `parseStreamData gives thumbnailUrl strict priority and does not resurrect stale aliases`() {
        val updatedStream = FirestoreParsers.parseStreamData(
            docId = "m_updated",
            data = mapOf(
                "title" to "IND vs PAK",
                "thumbnailUrl" to "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAA==",
                "thumbnail" to "https://stale.example.com/old_thumb.jpg",
                "imageUrl" to "https://stale.example.com/old_image.jpg",
                "posterUrl" to "https://stale.example.com/old_poster.jpg",
                "streamUrl" to "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
                "isLive" to true,
            ),
        )
        assertNotNull(updatedStream)
        assertTrue(updatedStream!!.thumbnailUrl.startsWith("data:image/jpeg;base64,/9j/"))

        // When admin clears thumbnailUrl to "", stale aliases must NOT be resurrected
        val clearedThumbStream = FirestoreParsers.parseStreamData(
            docId = "m_cleared",
            data = mapOf(
                "title" to "IND vs AUS",
                "thumbnailUrl" to "",
                "thumbnail" to "https://stale.example.com/old_thumb.jpg",
                "posterUrl" to "https://stale.example.com/old_poster.jpg",
                "streamUrl" to "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
                "isLive" to true,
            ),
        )
        assertNotNull(clearedThumbStream)
        assertEquals("", clearedThumbStream!!.thumbnailUrl)

        // When thumbnailUrl key is absent, fallback alias works
        val legacyStream = FirestoreParsers.parseStreamData(
            docId = "m_legacy",
            data = mapOf(
                "title" to "Legacy Match",
                "posterUrl" to "https://cdn.example.com/legacy_poster.jpg",
                "streamUrl" to "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
                "isLive" to true,
            ),
        )
        assertNotNull(legacyStream)
        assertEquals("https://cdn.example.com/legacy_poster.jpg", legacyStream!!.thumbnailUrl)
    }

    @Test
    fun `calculateInSampleSize downsamples large images safely`() {
        assertEquals(1, calculateInSampleSize(rawWidth = 800, rawHeight = 450, reqWidth = 1080, reqHeight = 608))
        assertEquals(4, calculateInSampleSize(rawWidth = 4320, rawHeight = 2432, reqWidth = 1080, reqHeight = 608))
        assertEquals(1, calculateInSampleSize(rawWidth = 0, rawHeight = 0, reqWidth = 1080, reqHeight = 608))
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
                formattedTime = "Just now",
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
                formattedTime = "2 min ago",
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
                formattedTime = "Just now",
                streamId = "",
                category = "general",
                isActive = false,
                headsUp = true,
                priority = 1,
            ),
            NotificationItem(
                id = "brand_new",
                title = "IND vs AUS LIVE",
                message = "Match has started!",
                createdAtMillis = now - 1_000L,
                formattedTime = "Just now",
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
    fun `selectNewLiveStreamAlerts dedupes by streamId and timestamp and re-alerts on new live event`() {
        val streamOldEvent = sampleStream(id = "s1", isLive = true, liveEventTimestampMs = 1_000L)
        val streamNewEvent = sampleStream(id = "s1", isLive = true, liveEventTimestampMs = 2_000L)
        val streamNotLive = sampleStream(id = "s2", isLive = false, liveEventTimestampMs = 3_000L)

        val firstSeen = setOf(streamOldEvent.liveAlertKey)
        assertTrue(
            NotificationAlertHelper.selectNewLiveStreamAlerts(
                streams = listOf(streamOldEvent, streamNotLive),
                seenLiveKeys = firstSeen,
            ).isEmpty()
        )

        val reGoneLive = NotificationAlertHelper.selectNewLiveStreamAlerts(
            streams = listOf(streamNewEvent, streamNotLive),
            seenLiveKeys = firstSeen,
        )
        assertEquals(listOf("s1"), reGoneLive.map { it.id })

        val alertItem = NotificationAlertHelper.buildLiveStreamNotificationItem(streamNewEvent)
        assertEquals(streamNewEvent.title, alertItem.title)
        assertTrue(alertItem.message.contains("Live now - tap to watch"))
        assertEquals("s1", alertItem.streamId)
    }

    @Test
    fun `appUpdateInfo checks version code active flag and apk url`() {
        val valid = AppUpdateInfo(
            isActive = true,
            latestVersionCode = 5,
            latestVersionName = "1.3.0",
            apkUrl = "https://example.com/app.apk",
        )
        assertTrue(valid.isUpdateRequired(currentVersionCode = 4))
        assertFalse(valid.isUpdateRequired(currentVersionCode = 5))
        assertFalse(valid.copy(isActive = false).isUpdateRequired(currentVersionCode = 4))
        assertFalse(valid.copy(apkUrl = "   ").isUpdateRequired(currentVersionCode = 4))
    }

    @Test
    fun `matchesSearch matches title team and category case-insensitively`() {
        val stream = sampleStream(
            id = "m1",
            title = "Mumbai vs Chennai",
            category = "Cricket",
            team1Name = "MI",
            team2Name = "CSK",
        )
        assertTrue(stream.matchesSearch(""))
        assertTrue(stream.matchesSearch("mumbai"))
        assertTrue(stream.matchesSearch("csk"))
        assertTrue(stream.matchesSearch("CRICKET"))
        assertFalse(stream.matchesSearch("football"))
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

    private fun sampleStream(
        id: String,
        title: String = "IND vs AUS",
        category: String = "Cricket",
        team1Name: String = "IND",
        team2Name: String = "AUS",
        isLive: Boolean = true,
        liveEventTimestampMs: Long = 100L,
    ) = StreamItem(
        id = id,
        title = title,
        subtitle = category,
        category = category,
        thumbnailUrl = "",
        server1Url = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
        server2Url = "",
        isLive = isLive,
        isUpcoming = !isLive,
        statusLabel = if (isLive) "LIVE" else "UPCOMING",
        scoreText = "",
        team1Name = team1Name,
        team2Name = team2Name,
        team1Score = "",
        team2Score = "",
        startTimeText = "",
        orderWeight = liveEventTimestampMs,
        liveEventTimestampMs = liveEventTimestampMs,
    )
}
