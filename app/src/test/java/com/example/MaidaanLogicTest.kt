package com.example

import com.example.ui.components.decodeDataImageBytes
import com.example.ui.screens.sanitizeAndValidateHlsUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MaidaanLogicTest {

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
}
