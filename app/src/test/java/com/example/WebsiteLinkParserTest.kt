package com.example

import com.example.data.FirestoreParsers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WebsiteLinkParserTest {
    @Test
    fun websiteOnlyLinkIsLiveAndKeepsThumbnail() {
        val thumb = "data:image/jpeg;base64,/9j/4AAQSkZJRg=="
        val item = FirestoreParsers.parseStreamData("test1", mapOf("title" to "TEST Website Match", "websiteUrl" to "example.com/live", "thumbnailUrl" to thumb, "status" to "LIVE"))
        assertEquals("https://example.com/live", item!!.websiteUrl)
        assertEquals(thumb, item!!.thumbnailUrl)
        assertTrue(item!!.isLive)
    }
    @Test
    fun websiteLinkDoesNotReplaceM3u8() {
        val item = FirestoreParsers.parseStreamData("test2", mapOf("title" to "Match", "server1Url" to "https://example.com/a.m3u8", "websiteUrl" to "https://example.com/live"))
        assertEquals("https://example.com/a.m3u8", item!!.server1Url)
        assertEquals("https://example.com/live", item!!.websiteUrl)
    }

    @Test fun websitePlayTypeWinsOverM3u8() {
        val item = FirestoreParsers.parseStreamData("a", mapOf("title" to "T", "server1Url" to "https://example.com/a.m3u8", "websiteUrl" to "https://example.com/live", "playType" to "website", "status" to "LIVE"))!!
        assertEquals("website", item.playType)
        assertEquals("https://example.com/live", item.websiteUrl)
    }
    @Test fun oldStreamWithWebsiteAndM3u8DefaultsToWebsite() {
        val item = FirestoreParsers.parseStreamData("b", mapOf("title" to "T", "server1Url" to "https://example.com/a.m3u8", "websiteUrl" to "https://example.com/live", "status" to "LIVE"))!!
        assertEquals("website", item.playType)
    }
    @Test fun m3u8PlayTypeIsRespected() {
        val item = FirestoreParsers.parseStreamData("c", mapOf("title" to "T", "server1Url" to "https://example.com/a.m3u8", "websiteUrl" to "https://example.com/live", "playType" to "m3u8", "status" to "LIVE"))!!
        assertEquals("m3u8", item.playType)
    }

    @Test fun websiteOffFallsBackToM3u8() {
        val item = FirestoreParsers.parseStreamData("d", mapOf("title" to "T", "server1Url" to "https://example.com/a.m3u8", "websiteUrl" to "https://example.com/live", "websiteEnabled" to false, "status" to "LIVE"))!!
        assertEquals("m3u8", item.playType)
    }
    @Test fun m3u8OffFallsBackToWebsite() {
        val item = FirestoreParsers.parseStreamData("e", mapOf("title" to "T", "server1Url" to "https://example.com/a.m3u8", "websiteUrl" to "https://example.com/live", "m3u8Enabled" to false, "status" to "LIVE"))!!
        assertEquals("website", item.playType)
    }
}
