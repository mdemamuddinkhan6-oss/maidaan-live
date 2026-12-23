package com.example.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StreamItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val thumbnailUrl: String,
    val server1Url: String,
    val server2Url: String,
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
) {
    val hasServer1: Boolean get() = server1Url.isNotBlank()
    val hasServer2: Boolean get() = server2Url.isNotBlank()
    val hasBothServers: Boolean get() = hasServer1 && hasServer2
    val hasScore: Boolean get() = scoreText.isNotBlank() || team1Score.isNotBlank() || team2Score.isNotBlank()
}

data class AppSettings(
    val bannerUrl: String = "",
    val bannerTitle: String = "",
    val announcement: String = "",
    val bannerLinkUrl: String = "",
    val bannerStreamId: String = "",
    val isBannerActive: Boolean = false,
)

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

        val thumbnailUrl = firstNonBlankString(
            data,
            "thumbnailUrl", "thumbnail", "image", "imageUrl", "poster", "cover", "banner"
        )

        val rawUrl1 = firstNonBlankString(
            data,
            "m3u8Url", "streamUrl", "url", "m3u8", "server1Url", "server1", "hlsUrl", "link", "stream", "videoUrl"
        )
        val rawUrl2 = firstNonBlankString(
            data,
            "backupM3u8Url", "server2Url", "server2", "backupUrl", "altUrl", "mirrorUrl", "streamUrl2", "backupStream"
        )

        val server1Url = if (rawUrl1.isNotBlank()) rawUrl1 else rawUrl2
        val server2Url = if (rawUrl1.isNotBlank() && rawUrl2.isNotBlank() && rawUrl2 != rawUrl1) rawUrl2 else ""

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
            server1Url.isNotBlank() -> {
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

        val orderWeight = readLong(data, "order", "priority", "sortOrder")
            ?: readTimestampMillis(data["createdAt"] ?: data["updatedAt"])
            ?: 0L

        return StreamItem(
            id = doc.id,
            title = title,
            subtitle = subtitle,
            category = category,
            thumbnailUrl = thumbnailUrl,
            server1Url = server1Url,
            server2Url = server2Url,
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
        )
    }

    fun parseSettings(
        settingsDocs: List<DocumentSnapshot>,
        legacyBannerDocs: List<DocumentSnapshot> = emptyList(),
        appConfigDocs: List<DocumentSnapshot> = emptyList(),
    ): AppSettings {
        // 1. Primary: settings/banner document {imageUrl, title, linkUrl, isActive}
        val bannerDoc = settingsDocs.firstOrNull { it.id.equals("banner", ignoreCase = true) }
        if (bannerDoc != null && bannerDoc.exists()) {
            val data = bannerDoc.data.orEmpty()
            val imageUrl = firstNonBlankString(
                data,
                "imageUrl", "bannerUrl", "banner", "heroBanner", "bannerImage", "image", "poster"
            )
            val isActiveFlag = readBoolean(data, "isActive", "active", "enabled")
            val isActive = (isActiveFlag ?: imageUrl.isNotBlank()) && imageUrl.isNotBlank()
            val title = firstNonBlankString(data, "title", "bannerTitle", "headline", "heroTitle")
            val linkUrl = firstNonBlankString(data, "linkUrl", "url", "bannerLink", "link")
            val streamId = firstNonBlankString(data, "bannerStreamId", "streamId", "featuredStreamId")
            val announcement = firstNonBlankString(data, "announcement", "subtitle", "description", "message")
            return AppSettings(
                bannerUrl = if (isActive) imageUrl else "",
                bannerTitle = title,
                announcement = announcement,
                bannerLinkUrl = linkUrl,
                bannerStreamId = streamId,
                isBannerActive = isActive,
            )
        }

        // 2. Legacy banners collection (any active banner with non-empty imageUrl)
        val activeLegacyBanner = legacyBannerDocs.firstOrNull { doc ->
            val data = doc.data ?: return@firstOrNull false
            val active = readBoolean(data, "isActive", "active", "enabled") != false
            val img = firstNonBlankString(data, "imageUrl", "bannerUrl", "banner", "image", "poster")
            active && img.isNotBlank()
        }
        if (activeLegacyBanner != null) {
            val data = activeLegacyBanner.data.orEmpty()
            val imageUrl = firstNonBlankString(data, "imageUrl", "bannerUrl", "banner", "image", "poster")
            val title = firstNonBlankString(data, "title", "bannerTitle", "headline")
            val linkUrl = firstNonBlankString(data, "linkUrl", "url", "bannerLink", "link")
            val streamId = firstNonBlankString(data, "bannerStreamId", "streamId", "featuredStreamId")
            val announcement = firstNonBlankString(data, "announcement", "subtitle", "description")
            return AppSettings(
                bannerUrl = imageUrl,
                bannerTitle = title,
                announcement = announcement,
                bannerLinkUrl = linkUrl,
                bannerStreamId = streamId,
                isBannerActive = imageUrl.isNotBlank(),
            )
        }

        // 3. Fallback: remaining settings docs or appConfig docs
        val combinedDocs = settingsDocs + appConfigDocs
        if (combinedDocs.isEmpty()) return AppSettings()
        val merged = linkedMapOf<String, Any?>()
        val sortedDocs = combinedDocs.sortedByDescending { doc ->
            when (doc.id.lowercase(Locale.ROOT)) {
                "general", "app", "appconfig", "config", "settings", "home" -> 10
                else -> 1
            }
        }
        for (doc in sortedDocs.asReversed()) {
            doc.data?.forEach { (k, v) ->
                if (v != null && v.toString().isNotBlank()) {
                    merged[k] = v
                }
            }
        }
        val bannerUrl = firstNonBlankString(
            merged,
            "bannerUrl", "imageUrl", "banner", "heroBanner", "bannerImage", "image", "poster"
        )
        val activeFlag = readBoolean(merged, "isBannerActive", "bannerActive", "isActive", "active")
        val isActive = (activeFlag ?: true) && bannerUrl.isNotBlank()
        val bannerTitle = firstNonBlankString(
            merged,
            "bannerTitle", "title", "headline", "heroTitle", "appName"
        )
        val announcement = firstNonBlankString(
            merged,
            "announcement", "notice", "marquee", "ticker", "message", "subtitle"
        )
        val linkUrl = firstNonBlankString(merged, "linkUrl", "bannerLink", "url")
        val bannerStreamId = firstNonBlankString(
            merged,
            "bannerStreamId", "streamId", "featuredStreamId"
        )
        return AppSettings(
            bannerUrl = if (isActive) bannerUrl else "",
            bannerTitle = bannerTitle,
            announcement = announcement,
            bannerLinkUrl = linkUrl,
            bannerStreamId = bannerStreamId,
            isBannerActive = isActive,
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
        if (millis <= 0L) return "Abhi"
        return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(millis))
    }

    private fun formatRelativeOrDate(millis: Long, rawFallback: Any?): String {
        if (millis <= 0L) {
            return (rawFallback as? String)?.trim().orEmpty().ifBlank { "Nayi Update" }
        }
        val diff = System.currentTimeMillis() - millis
        return when {
            diff < 60_000L -> "Abhi"
            diff < 3_600_000L -> "${diff / 60_000L} min pehle"
            diff < 86_400_000L -> "${diff / 3_600_000L} hr pehle"
            else -> SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(millis))
        }
    }
}
