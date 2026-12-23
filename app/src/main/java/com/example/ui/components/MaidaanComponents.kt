package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import java.security.MessageDigest
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsCricket
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.R
import com.example.data.AppSettings
import com.example.data.FirestoreParsers
import com.example.data.NotificationItem
import com.example.data.StreamItem
import com.example.ui.theme.AmberDark
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LiveCrimsonDark
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PitchSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private const val DEFAULT_IMAGE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"

val LocalImageRefreshToken = compositionLocalOf { 0 }

fun sha256Key(source: String): String {
    return runCatching {
        val digest = MessageDigest.getInstance("SHA-256").digest(source.toByteArray(Charsets.UTF_8))
        digest.joinToString("") { "%02x".format(it) }
    }.getOrElse { "${source.length}_${source.hashCode()}" }
}

private object Base64ImageCache {
    private val maxKb = (Runtime.getRuntime().maxMemory() / 1024L / 10L).toInt().coerceIn(2_048, 12_288)
    private val cache = object : LruCache<String, Bitmap>(maxKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, bitmap: Bitmap) {
        cache.put(key, bitmap)
    }
}

fun isBase64ImageSource(source: String): Boolean {
    val trimmed = source.trim()
    if (trimmed.isEmpty()) return false
    if (trimmed.startsWith("data:image", ignoreCase = true)) return true
    return FirestoreParsers.isRawBase64Image(trimmed)
}

fun decodeDataImageBytes(source: String): ByteArray? {
    val trimmed = source.trim()
    if (trimmed.isEmpty()) return null

    val rawPayload = if (trimmed.startsWith("data:image", ignoreCase = true)) {
        val commaIdx = trimmed.indexOf(',')
        if (commaIdx < 0 || commaIdx + 1 >= trimmed.length) return null
        trimmed.substring(commaIdx + 1)
    } else if (FirestoreParsers.isRawBase64Image(trimmed)) {
        trimmed
    } else {
        return null
    }

    val base64Payload = rawPayload
        .replace("\r", "")
        .replace("\n", "")
        .replace("\t", "")
        .replace(" ", "")
        .trim()
    if (base64Payload.isEmpty()) return null

    val hasValidChars = base64Payload.all { ch ->
        ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' ||
            ch == '+' || ch == '/' || ch == '=' || ch == '-' || ch == '_'
    }
    if (!hasValidChars) return null

    val decoded = if ('-' in base64Payload || '_' in base64Payload) {
        runCatching {
            Base64.decode(base64Payload, Base64.URL_SAFE).takeIf { it.isNotEmpty() }
        }.getOrNull()
    } else {
        runCatching {
            Base64.decode(base64Payload, Base64.DEFAULT).takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    return decoded
}

fun calculateInSampleSize(
    rawWidth: Int,
    rawHeight: Int,
    reqWidth: Int,
    reqHeight: Int,
): Int {
    if (rawWidth <= 0 || rawHeight <= 0) return 1
    var inSampleSize = 1
    if (rawHeight > reqHeight || rawWidth > reqWidth) {
        val halfHeight = rawHeight / 2
        val halfWidth = rawWidth / 2
        while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
            inSampleSize *= 2
        }
    }
    return inSampleSize.coerceAtLeast(1)
}

fun decodeDownsampledDataImage(
    source: String,
    reqWidth: Int = 1080,
    reqHeight: Int = 608,
): Bitmap? {
    val normalized = FirestoreParsers.normalizeImageSource(source)
    if (normalized.isEmpty()) return null

    val cacheKey = "${sha256Key(normalized)}_${reqWidth}x${reqHeight}"
    val cached = Base64ImageCache.get(cacheKey)
    if (cached != null && !cached.isRecycled) return cached

    val bytes = decodeDataImageBytes(normalized) ?: return null
    return try {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        var sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, reqWidth, reqHeight)
        var bitmap: Bitmap? = null
        var attempt = 0
        while (attempt < 3 && bitmap == null) {
            try {
                val rgb565Opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, rgb565Opts)
                    ?: BitmapFactory.decodeByteArray(
                        bytes,
                        0,
                        bytes.size,
                        BitmapFactory.Options().apply {
                            inSampleSize = sampleSize
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                        },
                    )
            } catch (_: OutOfMemoryError) {
                sampleSize *= 2
            }
            attempt++
        }
        if (bitmap != null) {
            Base64ImageCache.put(cacheKey, bitmap)
        }
        bitmap
    } catch (_: Throwable) {
        null
    }
}

@Composable
fun SmartThumbnailImage(
    imageSource: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    targetWidthPx: Int = 1080,
    targetHeightPx: Int = 608,
) {
    val context = LocalContext.current
    val refreshToken = LocalImageRefreshToken.current
    val trimmed = remember(imageSource) {
        FirestoreParsers.normalizeImageSource(imageSource)
    }
    val isBase64 = remember(trimmed) { isBase64ImageSource(trimmed) }
    val contentHash = remember(trimmed) {
        if (trimmed.isNotBlank()) sha256Key(trimmed) else ""
    }

    if (isBase64) {
        val decodedBitmap: ImageBitmap? = remember(contentHash, targetWidthPx, targetHeightPx) {
            decodeDownsampledDataImage(trimmed, targetWidthPx, targetHeightPx)?.asImageBitmap()
        }
        if (decodedBitmap != null) {
            Image(
                bitmap = decodedBitmap,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier,
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.img_stadium_hero_1797965230742),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier,
            )
        }
    } else if (trimmed.isNotBlank()) {
        val cacheKey = "${contentHash}_$refreshToken"
        val request = remember(context, trimmed, cacheKey) {
            ImageRequest.Builder(context)
                .data(trimmed)
                .memoryCacheKey(cacheKey)
                .diskCacheKey(cacheKey)
                .addHeader("User-Agent", DEFAULT_IMAGE_USER_AGENT)
                .diskCachePolicy(CachePolicy.ENABLED)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .crossfade(true)
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            placeholder = painterResource(id = R.drawable.img_stadium_hero_1797965230742),
            fallback = painterResource(id = R.drawable.img_stadium_hero_1797965230742),
            error = painterResource(id = R.drawable.img_stadium_hero_1797965230742),
            contentScale = contentScale,
            modifier = modifier,
        )
    } else {
        Image(
            painter = painterResource(id = R.drawable.img_stadium_hero_1797965230742),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
    }
}

@Composable
fun MaidaanTopBar(
    unreadCount: Int,
    onBellClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(EmeraldPrimary, Color(0xFF059669))
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Maidaan Live logo",
                    tint = ObsidianBg,
                    modifier = Modifier.size(26.dp),
                )
            }
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Maidaan Live",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    Surface(
                        color = LiveCrimsonDark,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, LiveCrimson.copy(alpha = 0.6f)),
                    ) {
                        Text(
                            text = "HD",
                            style = MaterialTheme.typography.labelSmall,
                            color = LiveCrimson,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = "Live Sports & Real-Time Scores",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                )
            }
        }

        IconButton(
            onClick = onBellClick,
            modifier = Modifier.testTag("top_bar_bell_button"),
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                Icon(
                    imageVector = if (unreadCount > 0) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                    contentDescription = "Open alerts",
                    tint = if (unreadCount > 0) AmberGold else TextPrimary,
                    modifier = Modifier.size(26.dp),
                )
                if (unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(LiveCrimson)
                            .border(1.5.dp, ObsidianBg, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
fun MatchSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "match_search",
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = "Search matches",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = "Search",
                tint = EmeraldGlow,
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.testTag("${testTagPrefix}_clear_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear search",
                        tint = TextSecondary,
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = EmeraldPrimary,
            unfocusedBorderColor = BorderHairline,
            focusedContainerColor = CardSurface,
            unfocusedContainerColor = CardSurface,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_input"),
    )
}

@Composable
fun AnnouncementBanner(
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_announcement_banner"),
        color = ElevatedSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Campaign,
                contentDescription = "Announcement",
                tint = AmberGold,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun LivePulseBadge(
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "live_pulse")
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "dot_alpha",
    )

    Surface(
        modifier = modifier,
        color = LiveCrimson,
        shape = RoundedCornerShape(8.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(dotAlpha)
                    .clip(CircleShape)
                    .background(Color.White),
            )
            Text(
                text = "LIVE",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
            )
        }
    }
}

@Composable
fun UpcomingBadge(
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = AmberDark.copy(alpha = 0.92f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Schedule,
                contentDescription = null,
                tint = AmberGold,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = "UPCOMING",
                style = MaterialTheme.typography.labelSmall,
                color = AmberGold,
            )
        }
    }
}

@Composable
fun HeroBannerCard(
    settings: AppSettings,
    onBannerClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val clickableModifier = if (onBannerClick != null) {
        Modifier.clickable(onClick = onBannerClick)
    } else {
        Modifier
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(clickableModifier)
            .testTag("home_hero_banner"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        border = BorderStroke(1.dp, BorderHairline),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp),
        ) {
            SmartThumbnailImage(
                imageSource = settings.bannerUrl,
                contentDescription = settings.bannerTitle.ifBlank { "Maidaan Live featured banner" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            if (settings.bannerTitle.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    ObsidianBg.copy(alpha = 0.35f),
                                    ObsidianBg.copy(alpha = 0.88f),
                                )
                            )
                        )
                )

                Text(
                    text = settings.bannerTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(16.dp),
                )
            }
        }
    }
}

@Composable
fun MatchCard(
    stream: StreamItem,
    isFavorite: Boolean,
    isReminderSet: Boolean,
    onWatchClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleReminder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val favTint by animateColorAsState(
        targetValue = if (isFavorite) LiveCrimson else TextSecondary,
        label = "fav_tint",
    )
    val bellTint by animateColorAsState(
        targetValue = if (isReminderSet) AmberGold else TextSecondary,
        label = "bell_tint",
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onWatchClick)
            .testTag("match_card_${stream.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        border = BorderStroke(
            width = 1.dp,
            color = if (stream.isLive) EmeraldPrimary.copy(alpha = 0.42f) else BorderHairline,
        ),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            ) {
                SmartThumbnailImage(
                    imageSource = stream.thumbnailUrl,
                    contentDescription = stream.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    ObsidianBg.copy(alpha = 0.35f),
                                    Color.Transparent,
                                    ObsidianBg.copy(alpha = 0.90f),
                                )
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (stream.isLive) {
                        LivePulseBadge()
                    } else {
                        UpcomingBadge()
                    }
                    if (stream.category.isNotBlank()) {
                        Surface(
                            color = ObsidianBg.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = stream.category,
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                if (stream.hasServer1) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp),
                        color = ObsidianBg.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BorderHairline),
                    ) {
                        Text(
                            text = if (stream.hasBothServers) "2 Servers" else "Server 1",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldGlow,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                if (stream.hasServer1) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(ObsidianBg.copy(alpha = 0.72f))
                            .border(1.5.dp, EmeraldPrimary.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Play stream",
                            tint = EmeraldGlow,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = stream.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (stream.subtitle.isNotBlank() && stream.subtitle != stream.category) {
                        Text(
                            text = stream.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (stream.hasScore) {
                Surface(
                    color = PitchSurface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "SCORE",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldPrimary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stream.scoreText,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ElevatedSurface.copy(alpha = 0.55f))
                    .padding(start = 14.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val infoText = when {
                        stream.startTimeText.isNotBlank() -> stream.startTimeText
                        stream.isLive -> "Streaming now"
                        else -> "Starting soon"
                    }
                    Text(
                        text = infoText,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.testTag("favorite_btn_${stream.id}"),
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                            tint = favTint,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    IconButton(
                        onClick = onToggleReminder,
                        modifier = Modifier.testTag("reminder_btn_${stream.id}"),
                    ) {
                        Icon(
                            imageVector = if (isReminderSet) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsNone,
                            contentDescription = if (isReminderSet) "Remove reminder" else "Set match reminder",
                            tint = bellTint,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    Surface(
                        color = if (stream.isLive) EmeraldPrimary else PitchSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = if (stream.isLive) null else BorderStroke(1.dp, BorderHairline),
                        modifier = Modifier
                            .padding(start = 4.dp, end = 4.dp)
                            .clickable(onClick = onWatchClick),
                    ) {
                        Text(
                            text = if (stream.isLive) "Watch" else "Details",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (stream.isLive) ObsidianBg else TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationPopupBanner(
    notification: NotificationItem,
    onDismiss: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("notification_popup_banner"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ElevatedSurface),
        border = BorderStroke(1.5.dp, AmberGold),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(CardSurface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Notifications,
                    contentDescription = null,
                    tint = AmberGold,
                    modifier = Modifier.size(24.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = notification.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = notification.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("popup_dismiss_btn"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Dismiss notification",
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector = Icons.Filled.SportsCricket,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        border = BorderStroke(1.dp, BorderHairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(ElevatedSurface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = EmeraldGlow,
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}
