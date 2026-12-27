package com.example.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StreamHeaders(
    val referer: String = "",
    val origin: String = "",
    val userAgent: String = "",
)

data class StreamItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val thumbnailUrl: String,
    val server1Url: String,
    val server2Url: String,
    val websiteUrl: String = "",
    val playType: String = "",
    val websiteEnabled: Boolean = true,
    val m3u8Enabled: Boolean = true,
    val server1Headers: StreamHeaders = StreamHeaders(),
    val server2Headers: StreamHeaders = StreamHeaders(),
    val isLive: Boolean,
    val isUpcoming: Boolean,
    val statusLabel: String,
    val scoreText: String,
    val team1Name: String,
    val team2Name: String,
    val team1Score: String,
    val team2Score: String,
    val startTimeText: String,
    val orderWeight: Long = 0L,
    val liveEventTimestampMs: Long = 0L,
    val scheduledAtMs: Long = 0L,
) {
    val hasServer1: Boolean get() = server1Url.isNotBlank()
    val hasServer2: Boolean get() = server2Url.isNotBlank()
    val hasBothServers: Boolean get() = hasServer1 && hasServer2
    val hasScore: Boolean get() = scoreText.isNotBlank() || team1Score.isNotBlank() || team2Score.isNotBlank()

    /**
     * Deduplication key combining stream ID + live timestamp so a match going live again later notifies again.
     */
    val liveAlertKey: String
        get() = "live_${id}_${liveEventTimestampMs}"

    fun matchesSearch(query: String): Boolean {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return true
        return title.lowercase(Locale.ROOT).contains(q) ||
            subtitle.lowercase(Locale.ROOT).contains(q) ||
            category.lowercase(Locale.ROOT).contains(q) ||
            team1Name.lowercase(Locale.ROOT).contains(q) ||
            team2Name.lowercase(Locale.ROOT).contains(q) ||
            scoreText.lowercase(Locale.ROOT).contains(q)
    }
}

data class AppSettings(
    val bannerUrl: String = "",
    val bannerTitle: String = "",
    val announcement: String = "",
    val bannerLinkUrl: String = "",
    val bannerStreamId: String = "",
    val isBannerActive: Boolean = false,
    val youtubeUrl: String = "",
    val instagramUrl: String = "",
    val telegramUrl: String = "",
    val whatsappUrl: String = "",
)

data class AppUpdateInfo(
    val isActive: Boolean = false,
    val latestVersionCode: Int = 0,
    val latestVersionName: String = "",
    val apkUrl: String = "",
    val forceUpdate: Boolean = false,
    val updateMessage: String = "",
) {
    fun isUpdateRequired(currentVersionCode: Int): Boolean {
        return isActive && latestVersionCode > currentVersionCode && apkUrl.trim().isNotEmpty()
    }
}

data class NotificationItem(
    val id: String,
    val title: String,
    val message: String,
    val createdAtMillis: Long,
    val formattedTime: String,
    val streamId: String,
    val category: String,
    val isActive: Boolean,
    val headsUp: Boolean,
    val priority: Int,
)

data class ChatMessage(
    val id: String,
    val senderName: String,
    val text: String,
    val createdAtMillis: Long,
    val formattedTime: String,
)

enum class ConnectionState {
    LOADING,
    CONNECTED,
    ERROR,
}

object FirestoreParsers {

    fun parseStream(doc: DocumentSnapshot): StreamItem? {
        val data = doc.data ?: return null
        return parseStreamData(doc.id, data)
    }

    fun parseStreamData(docId: String, data: Map<String, Any?>): StreamItem? {
        val title = firstNonBlankString(
            data,
            "title", "name", "matchTitle", "matchName", "heading", "eventName"
        ).ifBlank { "Live Sports Match" }

        val category = firstNonBlankString(
            data,
            "category", "sport", "league", "tournament", "competition", "series"
        )
        val subtitle = firstNonBlankString(
            data,
            "subtitle", "description", "venue", "round", "league", "tournament"
        ).ifBlank { category }

        // If thumbnailUrl is explicitly present in Firestore (even if cleared to ""), do NOT fall
        // back to stale legacy aliases (thumbnail/imageUrl/posterUrl). Only check aliases when
        // thumbnailUrl is absent from the document.
        val rawThumb = if (data.containsKey("thumbnailUrl")) {
            firstNonBlankString(data, "thumbnailUrl")
        } else {
            firstNonBlankString(
                data,
                "thumbnail", "imageUrl", "image", "poster", "posterUrl", "cover", "coverUrl", "banner", "bannerUrl"
            )
        }
        val thumbnailUrl = normalizeImageSource(rawThumb)

        val rawUrl1 = cleanUrlString(
            firstNonBlankString(
                data,
                "m3u8Url", "streamUrl", "url", "m3u8", "server1Url", "server1", "hlsUrl", "link", "stream", "videoUrl", "playUrl"
            )
        )
        val rawUrl2 = cleanUrlString(
            firstNonBlankString(
                data,
                "backupM3u8Url", "server2Url", "server2", "backupUrl", "altUrl", "mirrorUrl", "streamUrl2", "backupStream", "hlsUrl2"
            )
        )

        val headers1 = parseHeaders(data, prefix = "", fallbackHeaders = null)
        val headers2 = parseHeaders(data, prefix = "server2", fallbackHeaders = headers1)

        val server1Url = if (rawUrl1.isNotBlank()) rawUrl1 else rawUrl2
        val server2Url = if (rawUrl1.isNotBlank() && rawUrl2.isNotBlank() && rawUrl2 != rawUrl1) rawUrl2 else ""
        val websiteUrl = firstNonBlankString(data, "websiteUrl", "websiteLink", "webUrl", "website").trim().let { if (it.isBlank() || it.startsWith("http")) it else "https://" + it }
        val rawPlayType = firstNonBlankString(data, "playType", "play_type", "sourceType").trim().lowercase()
        val websiteEnabled = (data["websiteEnabled"] as? Boolean) ?: true
        val m3u8Enabled = (data["m3u8Enabled"] as? Boolean) ?: true
        val hasM3u8 = server1Url.isNotBlank() || server2Url.isNotBlank()
        val playType = when { websiteUrl.isNotBlank() && websiteEnabled && rawPlayType == "website" -> "website"; hasM3u8 && m3u8Enabled && rawPlayType == "m3u8" -> "m3u8"; websiteUrl.isNotBlank() && websiteEnabled && (!m3u8Enabled || !hasM3u8) -> "website"; hasM3u8 && m3u8Enabled && (!websiteEnabled || websiteUrl.isBlank()) -> "m3u8"; websiteUrl.isNotBlank() && websiteEnabled -> "website"; hasM3u8 -> "m3u8"; websiteUrl.isNotBlank() -> "website"; else -> "m3u8" }
        val effectiveHeaders1 = if (rawUrl1.isNotBlank()) headers1 else headers2
        val effectiveHeaders2 = if (server2Url.isNotBlank()) headers2 else StreamHeaders()

        val rawStatus = firstNonBlankString(data, "status", "state", "matchStatus").lowercase(Locale.ROOT)
        val explicitEnded = rawStatus in setOf("ended", "completed", "finished", "offline", "closed", "archived", "inactive") ||
            readBoolean(data, "isEnded", "ended", "archived") == true ||
            readBoolean(data, "visible", "enabled", "active") == false

        if (explicitEnded) return null

        val liveFlag = readBoolean(data, "isLive", "live", "is_live")
        val upcomingFlag = readBoolean(data, "isUpcoming", "upcoming", "scheduled")

        val isLive: Boolean
        val isUpcoming: Boolean
        when {
            rawStatus in setOf("live", "streaming", "active", "ongoing", "running", "now") -> {
                isLive = true
                isUpcoming = false
            }
            rawStatus in setOf("upcoming", "scheduled", "soon", "fixture", "pending") -> {
                isLive = false
                isUpcoming = true
            }
            liveFlag == true -> {
                isLive = true
                isUpcoming = false
            }
            upcomingFlag == true || liveFlag == false -> {
                isLive = false
                isUpcoming = true
            }
            server1Url.isNotBlank() || websiteUrl.isNotBlank() -> {
                isLive = true
                isUpcoming = false
            }
            else -> {
                isLive = false
                isUpcoming = true
            }
        }

        val statusLabel = when {
            isLive -> "LIVE"
            isUpcoming -> "UPCOMING"
            else -> rawStatus.uppercase(Locale.ROOT).ifBlank { "MATCH" }
        }

        val team1Name = firstNonBlankString(data, "team1", "teamA", "team1Name", "homeTeam", "home")
        val team2Name = firstNonBlankString(data, "team2", "teamB", "team2Name", "awayTeam", "away")
        val team1Score = firstNonBlankScore(data, "team1Score", "score1", "homeScore", "teamAScore")
        val team2Score = firstNonBlankScore(data, "team2Score", "score2", "awayScore", "teamBScore")
        val directScore = firstNonBlankString(
            data,
            "score", "liveScore", "scoreText", "currentScore", "statusText", "matchSummary"
        )

        val computedScoreText = when {
            directScore.isNotBlank() -> directScore
            team1Score.isNotBlank() || team2Score.isNotBlank() -> {
                val left = listOf(team1Name, team1Score).filter { it.isNotBlank() }.joinToString(" ")
                val right = listOf(team2Name, team2Score).filter { it.isNotBlank() }.joinToString(" ")
                listOf(left, right).filter { it.isNotBlank() }.joinToString("  vs  ")
            }
            else -> ""
        }

        val startTimeText = parseFlexibleTimeText(
            data["startTime"] ?: data["matchTime"] ?: data["time"] ?: data["date"] ?: data["scheduledAt"]
        )

        val liveTimestampMs = readTimestampMillis(
            data["wentLiveAt"] ?: data["liveAt"] ?: data["startedAt"] ?: data["liveTimestamp"]
                ?: data["updatedAt"] ?: data["createdAt"]
        ) ?: 0L

        val orderWeight = readLong(data, "order", "priority", "sortOrder")
            ?: liveTimestampMs

        return StreamItem(
            id = docId,
            title = title,
            subtitle = subtitle,
            category = category,
            thumbnailUrl = thumbnailUrl,
            server1Url = server1Url,
            server2Url = server2Url,
            websiteUrl = websiteUrl,
            playType = playType,
            websiteEnabled = websiteEnabled,
            m3u8Enabled = m3u8Enabled,
            server1Headers = effectiveHeaders1,
            server2Headers = effectiveHeaders2,
            isLive = isLive,
            isUpcoming = isUpcoming,
            statusLabel = statusLabel,
            scoreText = computedScoreText,
            team1Name = team1Name,
            team2Name = team2Name,
            team1Score = team1Score,
            team2Score = team2Score,
            startTimeText = startTimeText,
            orderWeight = orderWeight,
            liveEventTimestampMs = liveTimestampMs,
        )
    }

    private fun parseHeaders(
        data: Map<String, Any?>,
        prefix: String,
        fallbackHeaders: StreamHeaders?,
    ): StreamHeaders {
        val rawHeadersMap = if (prefix.isEmpty()) {
            data["headers"] as? Map<*, *>
        } else {
            data["${prefix}Headers"] as? Map<*, *>
        }

        val referer = if (prefix.isEmpty()) {
            firstNonBlankString(data, "referer", "Referer", "referrer", "server1Referer")
                .ifBlank { readMapHeader(rawHeadersMap, "referer", "referrer") }
        } else {
            firstNonBlankString(data, "${prefix}Referer", "${prefix}Referrer", "backupReferer")
                .ifBlank { readMapHeader(rawHeadersMap, "referer", "referrer") }
                .ifBlank { fallbackHeaders?.referer.orEmpty() }
        }

        val origin = if (prefix.isEmpty()) {
            firstNonBlankString(data, "origin", "Origin", "server1Origin")
                .ifBlank { readMapHeader(rawHeadersMap, "origin") }
        } else {
            firstNonBlankString(data, "${prefix}Origin", "backupOrigin")
                .ifBlank { readMapHeader(rawHeadersMap, "origin") }
                .ifBlank { fallbackHeaders?.origin.orEmpty() }
        }

        val userAgent = if (prefix.isEmpty()) {
            firstNonBlankString(data, "userAgent", "user_agent", "User-Agent", "server1UserAgent")
                .ifBlank { readMapHeader(rawHeadersMap, "user-agent", "useragent") }
        } else {
            firstNonBlankString(data, "${prefix}UserAgent", "${prefix}User_agent", "backupUserAgent")
                .ifBlank { readMapHeader(rawHeadersMap, "user-agent", "useragent") }
                .ifBlank { fallbackHeaders?.userAgent.orEmpty() }
        }

        return StreamHeaders(
            referer = referer.replace("\r", "").replace("\n", "").trim(),
            origin = origin.replace("\r", "").replace("\n", "").trim(),
            userAgent = userAgent.replace("\r", "").replace("\n", "").trim(),
        )
    }

    private fun readMapHeader(map: Map<*, *>?, vararg keys: String): String {
        if (map == null) return ""
        val targetKeys = keys.map { it.lowercase(Locale.ROOT) }.toSet()
        for ((k, v) in map) {
            val keyStr = k?.toString()?.trim()?.lowercase(Locale.ROOT) ?: continue
            if (keyStr in targetKeys) {
                val valStr = v?.toString()?.trim().orEmpty()
                if (valStr.isNotBlank() && valStr != "null") return valStr
            }
        }
        return ""
    }

    fun parseSettings(
        settingsDocs: List<DocumentSnapshot>,
        legacyBannerDocs: List<DocumentSnapshot> = emptyList(),
        appConfigDocs: List<DocumentSnapshot> = emptyList(),
    ): AppSettings {
        // Always gather announcement from general/config/announcement docs so banner state never hides it
        val globalMerged = linkedMapOf<String, Any?>()
        val nonSpecialDocs = (settingsDocs + appConfigDocs)
            .filterNot { it.id.equals("update", ignoreCase = true) }
            .sortedByDescending { doc ->
                when (doc.id.lowercase(Locale.ROOT)) {
                    "general", "app", "appconfig", "config", "settings", "home", "announcement" -> 10
                    "banner" -> 5
                    else -> 1
                }
            }
        for (doc in nonSpecialDocs.asReversed()) {
            doc.data?.forEach { (k, v) ->
                if (v != null && v.toString().isNotBlank()) {
                    globalMerged[k] = v
                }
            }
        }
        val globalAnnouncement = firstNonBlankString(
            globalMerged,
            "announcement", "notice", "marquee", "ticker", "announcementText", "message", "subtitle"
        )

        // 1. Primary: settings/banner document {imageUrl, title, linkUrl, isActive}
        val bannerDoc = settingsDocs.firstOrNull { it.id.equals("banner", ignoreCase = true) }
        if (bannerDoc != null && bannerDoc.exists()) {
            val data = bannerDoc.data.orEmpty()
            val imageUrl = normalizeImageSource(
                firstNonBlankString(
                    data,
                    "imageUrl", "bannerUrl", "banner", "heroBanner", "bannerImage", "image", "poster"
                )
            )
            val isActiveFlag = readBoolean(data, "isActive", "active", "enabled")
            val isActive = (isActiveFlag ?: imageUrl.isNotBlank()) && imageUrl.isNotBlank()
            val title = firstNonBlankString(data, "title", "bannerTitle", "headline", "heroTitle")
            val linkUrl = cleanUrlString(firstNonBlankString(data, "linkUrl", "url", "bannerLink", "link"))
            val streamId = firstNonBlankString(data, "bannerStreamId", "streamId", "featuredStreamId")
            val announcement = firstNonBlankString(data, "announcement", "subtitle", "description", "message")
                .ifBlank { globalAnnouncement }
            return AppSettings(
                bannerUrl = if (isActive) imageUrl else "",
                bannerTitle = title,
                announcement = announcement,
                bannerLinkUrl = linkUrl,
                bannerStreamId = streamId,
                isBannerActive = isActive,
                youtubeUrl = firstNonBlankString(globalMerged, "youtubeUrl", "youtube"),
                instagramUrl = firstNonBlankString(globalMerged, "instagramUrl", "instagram"),
                telegramUrl = firstNonBlankString(globalMerged, "telegramUrl", "telegram"),
                whatsappUrl = firstNonBlankString(globalMerged, "whatsappUrl", "whatsapp"),
            )
        }

        // 2. Legacy banners collection (any active banner with non-empty imageUrl)
        val activeLegacyBanner = legacyBannerDocs.firstOrNull { doc ->
            val data = doc.data ?: return@firstOrNull false
            val active = readBoolean(data, "isActive", "active", "enabled") != false
            val img = normalizeImageSource(firstNonBlankString(data, "imageUrl", "bannerUrl", "banner", "image", "poster"))
            active && img.isNotBlank()
        }
        if (activeLegacyBanner != null) {
            val data = activeLegacyBanner.data.orEmpty()
            val imageUrl = normalizeImageSource(firstNonBlankString(data, "imageUrl", "bannerUrl", "banner", "image", "poster"))
            val title = firstNonBlankString(data, "title", "bannerTitle", "headline")
            val linkUrl = cleanUrlString(firstNonBlankString(data, "linkUrl", "url", "bannerLink", "link"))
            val streamId = firstNonBlankString(data, "bannerStreamId", "streamId", "featuredStreamId")
            val announcement = firstNonBlankString(data, "announcement", "subtitle", "description")
                .ifBlank { globalAnnouncement }
            return AppSettings(
                bannerUrl = imageUrl,
                bannerTitle = title,
                announcement = announcement,
                bannerLinkUrl = linkUrl,
                bannerStreamId = streamId,
                isBannerActive = imageUrl.isNotBlank(),
                youtubeUrl = firstNonBlankString(globalMerged, "youtubeUrl", "youtube"),
                instagramUrl = firstNonBlankString(globalMerged, "instagramUrl", "instagram"),
                telegramUrl = firstNonBlankString(globalMerged, "telegramUrl", "telegram"),
                whatsappUrl = firstNonBlankString(globalMerged, "whatsappUrl", "whatsapp"),
            )
        }

        // 3. Fallback: remaining settings docs or appConfig docs
        if (nonSpecialDocs.isEmpty()) return AppSettings()
        val bannerUrl = normalizeImageSource(
            firstNonBlankString(
                globalMerged,
                "bannerUrl", "imageUrl", "banner", "heroBanner", "bannerImage", "image", "poster"
            )
        )
        val activeFlag = readBoolean(globalMerged, "isBannerActive", "bannerActive", "isActive", "active")
        val isActive = (activeFlag ?: true) && bannerUrl.isNotBlank()
        val bannerTitle = firstNonBlankString(
            globalMerged,
            "bannerTitle", "title", "headline", "heroTitle", "appName"
        )
        val linkUrl = cleanUrlString(firstNonBlankString(globalMerged, "linkUrl", "bannerLink", "url"))
        val bannerStreamId = firstNonBlankString(
            globalMerged,
            "bannerStreamId", "streamId", "featuredStreamId"
        )
        return AppSettings(
            bannerUrl = if (isActive) bannerUrl else "",
            bannerTitle = bannerTitle,
            announcement = globalAnnouncement,
            bannerLinkUrl = linkUrl,
            bannerStreamId = bannerStreamId,
            isBannerActive = isActive,
                youtubeUrl = firstNonBlankString(globalMerged, "youtubeUrl", "youtube"),
                instagramUrl = firstNonBlankString(globalMerged, "instagramUrl", "instagram"),
                telegramUrl = firstNonBlankString(globalMerged, "telegramUrl", "telegram"),
                whatsappUrl = firstNonBlankString(globalMerged, "whatsappUrl", "whatsapp"),
        )
    }

    fun parseUpdateInfo(doc: DocumentSnapshot?): AppUpdateInfo {
        if (doc == null || !doc.exists()) return AppUpdateInfo()
        val data = doc.data ?: return AppUpdateInfo()
        val isActive = readBoolean(data, "isActive", "active", "enabled") ?: true
        val latestVersionCode = readLong(data, "latestVersionCode", "versionCode", "minVersionCode")?.toInt() ?: 0
        val latestVersionName = firstNonBlankString(data, "latestVersionName", "versionName", "version")
        val apkUrl = cleanUrlString(firstNonBlankString(data, "apkUrl", "downloadUrl", "url", "link"))
        val forceUpdate = readBoolean(data, "forceUpdate", "force", "isForce", "mandatory") ?: false
        val updateMessage = firstNonBlankString(data, "updateMessage", "message", "changelog", "description", "notes")
        return AppUpdateInfo(
            isActive = isActive,
            latestVersionCode = latestVersionCode,
            latestVersionName = latestVersionName,
            apkUrl = apkUrl,
            forceUpdate = forceUpdate,
            updateMessage = updateMessage,
        )
    }

    fun parseNotification(doc: DocumentSnapshot): NotificationItem? {
        val data = doc.data ?: return null

        val activeFlag = readBoolean(data, "isActive", "active", "enabled")
        if (activeFlag == false) return null

        val rawExpiry = data["expiresAt"] ?: data["expiresAtMs"] ?: data["expiry"]
        val expiryMillis = readTimestampMillis(rawExpiry)
        if (expiryMillis != null && expiryMillis > 0L && expiryMillis < System.currentTimeMillis()) {
            return null
        }

        val message = firstNonBlankString(
            data,
            "message", "body", "text", "description", "content", "subtitle"
        )
        val title = firstNonBlankString(
            data,
            "title", "heading", "subject", "name"
        ).ifBlank { "Maidaan Live Update" }

        if (message.isBlank() && title == "Maidaan Live Update") {
            return null
        }

        val rawTime = data["createdAt"] ?: data["createdAtMs"] ?: data["timestamp"] ?: data["time"] ?: data["date"] ?: data["sentAt"]
        val millis = readTimestampMillis(rawTime) ?: System.currentTimeMillis()

        if (millis > 0L) {
            val ageMillis = System.currentTimeMillis() - millis
            val sevenDaysMillis = 7L * 24L * 60L * 60L * 1000L
            if (ageMillis > sevenDaysMillis) {
                return null
            }
        }

        val formattedTime = formatRelativeOrDate(millis, rawTime)
        val streamId = firstNonBlankString(data, "streamId", "matchId", "targetId", "stream_id")
        val category = firstNonBlankString(data, "category", "type").ifBlank { "general" }
        val headsUp = readBoolean(data, "headsUp", "headsup", "popup") ?: true
        val priority = readLong(data, "priority", "importance")?.toInt() ?: 1

        return NotificationItem(
            id = doc.id,
            title = title,
            message = message.ifBlank { title },
            createdAtMillis = millis,
            formattedTime = formattedTime,
            streamId = streamId,
            category = category,
            isActive = true,
            headsUp = headsUp,
            priority = priority,
        )
    }

    fun parseChatMessage(doc: DocumentSnapshot): ChatMessage? {
        val data = doc.data ?: return null
        val text = firstNonBlankString(
            data,
            "text", "message", "msg", "body", "content"
        )
        if (text.isBlank()) return null

        val senderName = firstNonBlankString(
            data,
            "userName", "senderName", "name", "displayName", "username", "author", "sender", "user"
        ).ifBlank { "Guest" }

        val rawTime = data["createdAt"] ?: data["createdAtMs"] ?: data["timestamp"] ?: data["time"] ?: data["sentAt"]
        val millis = readTimestampMillis(rawTime) ?: 0L
        val formattedTime = formatChatTime(millis)

        return ChatMessage(
            id = doc.id,
            senderName = senderName,
            text = text,
            createdAtMillis = millis,
            formattedTime = formattedTime,
        )
    }

    fun normalizeImageSource(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.isEmpty() || cleaned.equals("null", ignoreCase = true)) return ""
        val noNewlines = cleaned.replace("\r", "").replace("\n", "").replace("\t", "").trim()
        if (noNewlines.startsWith("data:image", ignoreCase = true)) {
            val commaIdx = noNewlines.indexOf(',')
            return if (commaIdx >= 0) {
                val header = noNewlines.substring(0, commaIdx + 1)
                val body = noNewlines.substring(commaIdx + 1).replace(" ", "")
                header + body
            } else {
                noNewlines
            }
        }
        if (noNewlines.startsWith("//")) {
            return "https:$noNewlines"
        }
        if (isRawBase64Image(noNewlines)) {
            return noNewlines.replace(" ", "")
        }
        return noNewlines
    }

    fun isRawBase64Image(value: String): Boolean {
        val candidate = value.replace("\r", "").replace("\n", "").replace(" ", "").trim()
        if (candidate.length < 32) return false
        val lower = candidate.lowercase(Locale.ROOT)
        if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("//") || lower.startsWith("data:")) {
            return false
        }
        // Fast magic-prefix check for JPEG (/9j/), PNG (iVBORw0), GIF (R0lGOD), WebP (UklGR)
        if (candidate.startsWith("/9j/") || candidate.startsWith("iVBORw0") ||
            candidate.startsWith("R0lGOD") || candidate.startsWith("UklGR")
        ) {
            return true
        }
        // Generic base64 payload check (valid base64 chars, no URL-like slashes-with-domain)
        return candidate.all { ch ->
            ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '+' || ch == '/' || ch == '=' || ch == '-' || ch == '_'
        } && !candidate.contains("://")
    }

    fun cleanUrlString(raw: String): String {
        val cleaned = raw.replace("\r", "").replace("\n", "").trim()
        if (cleaned.isEmpty() || cleaned.equals("null", ignoreCase = true)) return ""
        return if (cleaned.startsWith("//")) "https:$cleaned" else cleaned
    }

    private fun firstNonBlankString(data: Map<String, Any?>, vararg keys: String): String {
        for (key in keys) {
            val value = data[key] ?: continue
            val str = when (value) {
                is String -> value.trim()
                is Number -> value.toString()
                else -> continue
            }
            if (str.isNotBlank() && str != "null") return str
        }
        return ""
    }

    private fun firstNonBlankScore(data: Map<String, Any?>, vararg keys: String): String {
        for (key in keys) {
            val value = data[key] ?: continue
            val str = when (value) {
                is String -> value.trim()
                is Long -> value.toString()
                is Int -> value.toString()
                is Double -> if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
                else -> continue
            }
            if (str.isNotBlank() && str != "null") return str
        }
        return ""
    }

    private fun readBoolean(data: Map<String, Any?>, vararg keys: String): Boolean? {
        for (key in keys) {
            val value = data[key] ?: continue
            when (value) {
                is Boolean -> return value
                is String -> {
                    val lower = value.trim().lowercase(Locale.ROOT)
                    if (lower in setOf("true", "1", "yes", "live", "active")) return true
                    if (lower in setOf("false", "0", "no", "inactive")) return false
                }
                is Number -> return value.toInt() != 0
            }
        }
        return null
    }

    private fun readLong(data: Map<String, Any?>, vararg keys: String): Long? {
        for (key in keys) {
            val value = data[key] ?: continue
            when (value) {
                is Number -> return value.toLong()
                is String -> value.trim().toLongOrNull()?.let { return it }
            }
        }
        return null
    }

    private fun readTimestampMillis(raw: Any?): Long? {
        return when (raw) {
            is Timestamp -> raw.toDate().time
            is Date -> raw.time
            is Number -> {
                val n = raw.toLong()
                if (n in 1..999_999_999_999L) n * 1000L else n
            }
            is String -> {
                val trimmed = raw.trim()
                trimmed.toLongOrNull()?.let { n ->
                    if (n in 1..999_999_999_999L) n * 1000L else n
                } ?: runCatching {
                    SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).parse(trimmed)?.time
                }.getOrNull()
            }
            is Map<*, *> -> {
                val seconds = (raw["seconds"] as? Number)?.toLong()
                seconds?.let { it * 1000L }
            }
            else -> null
        }
    }

    private fun parseFlexibleTimeText(raw: Any?): String {
        return when (raw) {
            is String -> raw.trim()
            is Timestamp -> formatDateTime(raw.toDate().time)
            is Date -> formatDateTime(raw.time)
            is Number -> {
                val millis = readTimestampMillis(raw) ?: return ""
                formatDateTime(millis)
            }
            else -> ""
        }
    }

    private fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return ""
        return SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(millis))
    }

    private fun formatChatTime(millis: Long): String {
        if (millis <= 0L) return "Just now"
        return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(millis))
    }

    private fun formatRelativeOrDate(millis: Long, rawFallback: Any?): String {
        if (millis <= 0L) {
            return (rawFallback as? String)?.trim().orEmpty().ifBlank { "New update" }
        }
        val diff = System.currentTimeMillis() - millis
        return when {
            diff < 60_000L -> "Just now"
            diff < 3_600_000L -> "${diff / 60_000L} min ago"
            diff < 86_400_000L -> "${diff / 3_600_000L} hr ago"
            else -> SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(millis))
        }
    }
}
