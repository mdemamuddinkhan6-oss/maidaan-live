package com.example.ui.screens
import androidx.media3.exoplayer.DefaultLoadControl

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.ChatMessage
import com.example.data.StreamHeaders
import com.example.data.StreamItem
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.SmartThumbnailImage
import com.example.ui.components.UpcomingBadge
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PitchSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale

const val DEFAULT_BROWSER_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"

private data class VideoQualityOption(
    val id: String,
    val label: String,
    val height: Int,
    val groupIndex: Int,
    val trackIndex: Int,
)

fun shouldForceHlsMimeType(url: String): Boolean {
    val lower = url.trim().lowercase(Locale.ROOT)
    if (lower.isEmpty()) return false
    return lower.contains(".m3u8") || lower.contains("m3u8")
}

fun sanitizeAndValidateHlsUrl(rawUrl: String): String? {
    val trimmed = rawUrl
        .replace("\r", "")
        .replace("\n", "")
        .replace("\t", "")
        .trim()
    if (trimmed.isEmpty()) return null
    val encoded = trimmed.replace(" ", "%20")
    val lower = encoded.lowercase(Locale.ROOT)
    val hasValidScheme = lower.startsWith("http://") || lower.startsWith("https://")
    if (!hasValidScheme) return null
    if (!shouldForceHlsMimeType(encoded)) return null
    return encoded
}

fun buildHlsRequestHeaders(headers: StreamHeaders): Map<String, String> {
    val map = linkedMapOf<String, String>()
    if (headers.referer.isNotBlank()) {
        map["Referer"] = headers.referer.trim()
    }
    if (headers.origin.isNotBlank()) {
        map["Origin"] = headers.origin.trim()
    }
    return map
}

fun effectiveUserAgent(headers: StreamHeaders): String {
    return headers.userAgent.trim().ifBlank { DEFAULT_BROWSER_USER_AGENT }
}

@OptIn(UnstableApi::class)
fun isTransientPlaybackError(error: PlaybackException?): Boolean {
    if (error == null) return false
    val cause = error.cause
    if (cause is HttpDataSource.InvalidResponseCodeException) {
        return cause.responseCode == 408 || cause.responseCode == 429 || cause.responseCode in 500..599
    }
    if (cause is SocketTimeoutException || cause?.cause is SocketTimeoutException ||
        cause is UnknownHostException || cause?.cause is UnknownHostException
    ) {
        return true
    }
    return when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> true
        else -> false
    }
}

fun classifyHttpStatusError(statusCode: Int): String {
    return when (statusCode) {
        401 -> "Unauthorized stream access (HTTP 401). Try Server 2 or check link."
        403 -> "Stream link expired or blocked (HTTP 403). Try Server 2 or tap Retry."
        404 -> "Stream not found (HTTP 404). Try Server 2 or check link."
        410 -> "Stream link has expired (HTTP 410). Try Server 2."
        in 500..599 -> "Streaming server error (HTTP $statusCode). Please retry or switch servers."
        else -> "Unable to load stream (HTTP $statusCode). Please retry or switch servers."
    }
}

@OptIn(UnstableApi::class)
fun classifyPlaybackError(error: PlaybackException?, hasValidUrl: Boolean): String {
    if (!hasValidUrl) {
        return "Invalid or empty stream URL. Please check the HLS (.m3u8) link."
    }
    if (error == null) {
        return "Unable to play this video. Please check the link or try Server 2."
    }

    val cause = error.cause
    if (cause is HttpDataSource.InvalidResponseCodeException) {
        return classifyHttpStatusError(cause.responseCode)
    }
    if (cause is SocketTimeoutException || cause?.cause is SocketTimeoutException) {
        return "Connection timed out. Please check your internet and tap Retry."
    }
    if (cause is UnknownHostException || cause?.cause is UnknownHostException) {
        return "No internet connection or unreachable server. Check your network and retry."
    }

    return when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> {
            val code = (error.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode ?: 0
            if (code > 0) classifyHttpStatusError(code)
            else "Stream server blocked or rejected the request. Try Server 2."
        }
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
            "Connection timed out. Please check your internet and tap Retry."
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ->
            "Network error. Please check your internet connection and tap Retry."
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
            "Not a valid HLS playlist (.m3u8). Try Server 2 or check the stream URL."
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
            "Unsupported stream format or codec on this device. Try Server 2."
        PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED ->
            "HTTP stream blocked by network policy. Please try an HTTPS link."
        else -> "Playback failed (${error.errorCodeName}). Tap Retry or switch to Server 2."
    }
}

private fun formatDurationMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    stream: StreamItem,
    isFavorite: Boolean,
    isReminderSet: Boolean,
    guestDisplayName: String,
    chatMessages: List<ChatMessage>,
    isSendingChat: Boolean,
    chatError: String?,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleReminder: () -> Unit,
    onSendChat: (displayName: String, message: String) -> Unit,
    onSaveDisplayName: (String) -> Unit,
    onClearChatError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }
    val configuration = LocalConfiguration.current

    val validServer1 = remember(stream) {
        sanitizeAndValidateHlsUrl(stream.server1Url).orEmpty()
    }
    val validServer2 = remember(stream) {
        sanitizeAndValidateHlsUrl(stream.server2Url).orEmpty()
    }

    var activeServer by rememberSaveable(stream.id) {
        mutableIntStateOf(if (validServer1.isNotBlank()) 1 else if (validServer2.isNotBlank()) 2 else 1)
    }

    val currentStreamUrl = remember(stream, activeServer, validServer1, validServer2) {
        when (activeServer) {
            2 -> validServer2.ifBlank { validServer1 }
            else -> validServer1.ifBlank { validServer2 }
        }
    }

    val currentHeaders = remember(stream, activeServer, validServer1, validServer2) {
        when (activeServer) {
            2 -> if (validServer2.isNotBlank()) stream.server2Headers else stream.server1Headers
            else -> if (validServer1.isNotBlank()) stream.server1Headers else stream.server2Headers
        }
    }

    val hasValidUrl = sanitizeAndValidateHlsUrl(currentStreamUrl) != null

    var isFullscreenRequested by rememberSaveable { mutableStateOf(false) }
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isFullscreen = isFullscreenRequested || isLandscape

    var controlsVisible by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var isMuted by rememberSaveable { mutableStateOf(false) }
    var isVodSeekable by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isUserSeeking by remember { mutableStateOf(false) }
    var seekSliderPositionMs by remember { mutableLongStateOf(0L) }

    var hasPlaybackError by remember { mutableStateOf(false) }
    var lastPlaybackError by remember { mutableStateOf<PlaybackException?>(null) }
    var errorMessageText by remember { mutableStateOf("Unable to play video. Check link or try Server 2.") }
    var isRetrying by remember { mutableStateOf(false) }
    var retryAttemptOnServer by remember { mutableIntStateOf(0) }
    var hasAutoSwitchedToServer2 by remember { mutableStateOf(false) }
    var hasReturnedToServer1 by remember { mutableStateOf(false) }
    var pendingErrorToken by remember { mutableIntStateOf(0) }
    var qualityOptions by remember { mutableStateOf<List<VideoQualityOption>>(emptyList()) }
    var selectedQualityId by rememberSaveable(stream.id, activeServer) { mutableStateOf("auto") }
    var showQualityMenu by remember { mutableStateOf(false) }
    var retryNonce by remember { mutableIntStateOf(0) }
    var hasRenderedFirstFrame by remember(stream.id, activeServer, retryNonce) { mutableStateOf(false) }

    var chatInput by rememberSaveable(stream.id) { mutableStateOf("") }
    var showNameDialog by remember { mutableStateOf(false) }
    var pendingMessageAfterName by remember { mutableStateOf<String?>(null) }
    var nameDraft by remember(guestDisplayName) { mutableStateOf(guestDisplayName) }

    // Handle fullscreen orientation and system bars safely
    DisposableEffect(isFullscreenRequested, activity) {
        if (activity != null) {
            val window = activity.window
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isFullscreenRequested) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose { }
    }

    DisposableEffect(activity) {
        onDispose {
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(act.window, view)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler {
        if (isFullscreenRequested) {
            isFullscreenRequested = false
        } else {
            onBack()
        }
    }

    val defaultDataSourceFactory = remember {
        DefaultHttpDataSource.Factory()
            .setUserAgent(DEFAULT_BROWSER_USER_AGENT)
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(20_000)
            .setAllowCrossProtocolRedirects(true)
    }

    val exoPlayer = remember(context, defaultDataSourceFactory) {
        ExoPlayer.Builder(context).setTrackSelector(androidx.media3.exoplayer.trackselection.DefaultTrackSelector(context).apply { parameters = buildUponParameters().setMaxVideoSize(7680, 4320).setMaxVideoBitrate(Int.MAX_VALUE).build() }).setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(45000, 180000, 2000, 4000).build())
            .setMediaSourceFactory(DefaultMediaSourceFactory(defaultDataSourceFactory))
            .build()
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    hasPlaybackError = false
                    lastPlaybackError = null
                    isRetrying = false
                    retryAttemptOnServer = 0
                    hasAutoSwitchedToServer2 = false
                    hasReturnedToServer1 = false
                    val dur = exoPlayer.duration
                    isVodSeekable = exoPlayer.isCurrentMediaItemSeekable &&
                        !exoPlayer.isCurrentMediaItemLive &&
                        dur > 0L && dur != C.TIME_UNSET
                    durationMs = if (dur > 0L && dur != C.TIME_UNSET) dur else 0L
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                lastPlaybackError = error
                pendingErrorToken++
            }

            override fun onTracksChanged(tracks: Tracks) {
                qualityOptions = extractVideoQualityOptions(tracks)
            }

            override fun onRenderedFirstFrame() {
                hasRenderedFirstFrame = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Periodically update VOD playback position for seek slider
    LaunchedEffect(exoPlayer, isPlaying, isVodSeekable, isUserSeeking) {
        while (isVodSeekable && !isUserSeeking) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration
            if (dur > 0L && dur != C.TIME_UNSET) {
                durationMs = dur
            }
            delay(500L)
        }
    }

    // Auto-retry once on transient network error -> auto-switch Server 2 -> fallback Server 1 -> error
    LaunchedEffect(pendingErrorToken) {
        if (pendingErrorToken == 0) return@LaunchedEffect
        if (!hasValidUrl) {
            isRetrying = false
            isBuffering = false
            errorMessageText = classifyPlaybackError(lastPlaybackError, hasValidUrl = false)
            hasPlaybackError = true
            return@LaunchedEffect
        }

        if (isTransientPlaybackError(lastPlaybackError) && retryAttemptOnServer < 3) {
            isRetrying = true
            isBuffering = true
            hasPlaybackError = false
            delay(1_200L)
            retryAttemptOnServer += 1
            retryNonce += 1
        } else if (activeServer == 1 && validServer2.isNotBlank() && !hasAutoSwitchedToServer2) {
            isRetrying = true
            isBuffering = true
            hasPlaybackError = false
            delay(800L)
            hasAutoSwitchedToServer2 = true
            retryAttemptOnServer = 0
            activeServer = 2
            retryNonce += 1
        } else if (activeServer == 2 && validServer1.isNotBlank() && !hasReturnedToServer1) {
            isRetrying = true
            isBuffering = true
            hasPlaybackError = false
            delay(800L)
            hasReturnedToServer1 = true
            retryAttemptOnServer = 1
            activeServer = 1
            retryNonce += 1
        } else {
            isRetrying = false
            isBuffering = false
            errorMessageText = classifyPlaybackError(lastPlaybackError, hasValidUrl = true)
            hasPlaybackError = true
        }
    }

    // Build per-server DataSource with custom headers applied to manifest, segments, and keys
    LaunchedEffect(currentStreamUrl, currentHeaders, retryNonce, hasValidUrl) {
        if (!hasValidUrl) {
            isBuffering = false
            isRetrying = false
            errorMessageText = classifyPlaybackError(null, hasValidUrl = false)
            hasPlaybackError = true
            exoPlayer.stop()
            return@LaunchedEffect
        }
        hasPlaybackError = false
        isBuffering = true
        isVodSeekable = false
        positionMs = 0L
        durationMs = 0L

        val perServerFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(effectiveUserAgent(currentHeaders))
            .setDefaultRequestProperties(buildHlsRequestHeaders(currentHeaders))
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(20_000)
            .setAllowCrossProtocolRedirects(true)

        val mediaItem = MediaItem.Builder()
            .setUri(currentStreamUrl)
            .apply {
                if (shouldForceHlsMimeType(currentStreamUrl)) {
                    setMimeType(MimeTypes.APPLICATION_M3U8)
                }
            }
            .build()
        val hlsMediaSource = HlsMediaSource.Factory(perServerFactory)
            .setAllowChunklessPreparation(true)
            .createMediaSource(mediaItem)
        exoPlayer.setMediaSource(hlsMediaSource)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(controlsVisible, isPlaying, hasPlaybackError, showQualityMenu, isUserSeeking) {
        if (controlsVisible && isPlaying && !hasPlaybackError && !showQualityMenu && !isUserSeeking) {
            delay(4_000L)
            controlsVisible = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .let { if (!isFullscreen) it.statusBarsPadding().navigationBarsPadding() else it }
            .imePadding(),
    ) {
        // Video Player Container
        Box(
            modifier = if (isFullscreen) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            }
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    controlsVisible = !controlsVisible
                }
                .testTag("player_video_surface"),
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        player = exoPlayer
                    }
                },
                update = { playerView ->
                    playerView.player = exoPlayer
                    playerView.keepScreenOn = isPlaying
                },
                modifier = Modifier.fillMaxSize(),
            )

            if (!hasRenderedFirstFrame && !hasPlaybackError) {
                SmartThumbnailImage(
                    imageSource = stream.thumbnailUrl,
                    contentDescription = "${stream.title} poster",
                    contentScale = ContentScale.Crop,
                    targetWidthPx = 1080,
                    targetHeightPx = 608,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("player_video_poster"),
                )
            }

            if ((isBuffering || isRetrying) && !hasPlaybackError) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(color = EmeraldPrimary)
                        Text(
                            text = if (isRetrying) {
                                "Reconnecting to Server $activeServer..."
                            } else {
                                "Loading stream..."
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                        )
                    }
                }
            }

            if (hasPlaybackError) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianBg.copy(alpha = 0.92f))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = "Playback error",
                            tint = LiveCrimson,
                            modifier = Modifier.size(34.dp),
                        )
                        Text(
                            text = errorMessageText,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = {
                                    retryAttemptOnServer = 0
                                    hasAutoSwitchedToServer2 = false
                                    hasReturnedToServer1 = false
                                    hasPlaybackError = false
                                    retryNonce++
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldPrimary,
                                    contentColor = ObsidianBg,
                                ),
                                modifier = Modifier.testTag("player_retry_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Retry")
                            }

                            if (validServer2.isNotBlank()) {
                                val targetServer = if (activeServer == 1) 2 else if (validServer1.isNotBlank()) 1 else 2
                                OutlinedButton(
                                    onClick = {
                                        activeServer = targetServer
                                        retryAttemptOnServer = 0
                                        hasAutoSwitchedToServer2 = false
                                        hasReturnedToServer1 = false
                                        hasPlaybackError = false
                                        retryNonce++
                                    },
                                    border = BorderStroke(1.dp, AmberGold),
                                    modifier = Modifier.testTag("player_error_switch_server"),
                                ) {
                                    Text(
                                        text = "Server $targetServer",
                                        color = AmberGold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.72f),
                                    Color.Black.copy(alpha = 0.18f),
                                    Color.Black.copy(alpha = 0.85f),
                                )
                            )
                        ),
                ) {
                    // Top Controls Row
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            IconButton(
                                onClick = {
                                    if (isFullscreenRequested) {
                                        isFullscreenRequested = false
                                    } else {
                                        onBack()
                                    }
                                },
                                modifier = Modifier.testTag("player_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White,
                                )
                            }
                            Text(
                                text = stream.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (stream.isLive) {
                                Spacer(Modifier.width(8.dp))
                                LivePulseBadge()
                            }
                        }

                        if (validServer1.isNotBlank() && validServer2.isNotBlank()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(end = 6.dp),
                            ) {
                                ServerPill(
                                    label = "Server 1",
                                    selected = activeServer == 1,
                                    onClick = {
                                        activeServer = 1
                                        retryAttemptOnServer = 0
                                        hasAutoSwitchedToServer2 = false
                                        hasReturnedToServer1 = false
                                        retryNonce++
                                    },
                                    modifier = Modifier.testTag("overlay_server_1"),
                                )
                                ServerPill(
                                    label = "Server 2",
                                    selected = activeServer == 2,
                                    onClick = {
                                        activeServer = 2
                                        retryAttemptOnServer = 0
                                        hasAutoSwitchedToServer2 = false
                                        hasReturnedToServer1 = false
                                        retryNonce++
                                    },
                                    modifier = Modifier.testTag("overlay_server_2"),
                                )
                            }
                        }
                    }

                    // Center Play / Pause
                    if (!isBuffering && !isRetrying && !hasPlaybackError) {
                        Surface(
                            onClick = {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            },
                            color = ObsidianBg.copy(alpha = 0.72f),
                            shape = CircleShape,
                            border = BorderStroke(1.5.dp, EmeraldPrimary.copy(alpha = 0.85f)),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(58.dp)
                                .testTag("player_play_pause_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }
                    }

                    // Bottom Controls Column (optional VOD seek bar + controls row)
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        if (isVodSeekable && durationMs > 0L) {
                            val displayPos = if (isUserSeeking) seekSliderPositionMs else positionMs
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = formatDurationMs(displayPos),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                                Slider(
                                    value = displayPos.toFloat().coerceIn(0f, durationMs.toFloat()),
                                    onValueChange = { newValue ->
                                        isUserSeeking = true
                                        seekSliderPositionMs = newValue.toLong()
                                    },
                                    onValueChangeFinished = {
                                        exoPlayer.seekTo(seekSliderPositionMs)
                                        positionMs = seekSliderPositionMs
                                        isUserSeeking = false
                                    },
                                    valueRange = 0f..durationMs.toFloat(),
                                    colors = SliderDefaults.colors(
                                        thumbColor = EmeraldGlow,
                                        activeTrackColor = EmeraldPrimary,
                                        inactiveTrackColor = Color.White.copy(alpha = 0.35f),
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("player_vod_seekbar"),
                                )
                                Text(
                                    text = formatDurationMs(durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { isMuted = !isMuted },
                                    modifier = Modifier.testTag("player_mute_button"),
                                ) {
                                    Icon(
                                        imageVector = if (isMuted) {
                                            Icons.AutoMirrored.Filled.VolumeOff
                                        } else {
                                            Icons.AutoMirrored.Filled.VolumeUp
                                        },
                                        contentDescription = if (isMuted) "Unmute" else "Mute",
                                        tint = Color.White,
                                    )
                                }

                                if (stream.isLive && !isVodSeekable) {
                                    Surface(
                                        color = EmeraldDark.copy(alpha = 0.85f),
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        Text(
                                            text = "LIVE STREAM",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldGlow,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (qualityOptions.isNotEmpty()) {
                                    Box {
                                        val activeLabel = qualityOptions
                                            .firstOrNull { it.id == selectedQualityId }?.label ?: "Auto"
                                        Surface(
                                            onClick = { showQualityMenu = true },
                                            color = ObsidianBg.copy(alpha = 0.75f),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, BorderHairline),
                                            modifier = Modifier.testTag("player_quality_button"),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Tune,
                                                    contentDescription = "Select video quality",
                                                    tint = EmeraldGlow,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Text(
                                                    text = activeLabel,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = Color.White,
                                                )
                                            }
                                        }

                                        DropdownMenu(
                                            expanded = showQualityMenu,
                                            onDismissRequest = { showQualityMenu = false },
                                            containerColor = CardSurface,
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Auto (Best)", color = TextPrimary) },
                                                trailingIcon = if (selectedQualityId == "auto") {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Filled.Check,
                                                            contentDescription = null,
                                                            tint = EmeraldPrimary,
                                                        )
                                                    }
                                                } else null,
                                                onClick = {
                                                    selectedQualityId = "auto"
                                                    exoPlayer.trackSelectionParameters =
                                                        exoPlayer.trackSelectionParameters
                                                            .buildUpon()
                                                            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                                            .build()
                                                    showQualityMenu = false
                                                },
                                            )

                                            qualityOptions.forEach { opt ->
                                                DropdownMenuItem(
                                                    text = { Text(opt.label, color = TextPrimary) },
                                                    trailingIcon = if (selectedQualityId == opt.id) {
                                                        {
                                                            Icon(
                                                                imageVector = Icons.Filled.Check,
                                                                contentDescription = null,
                                                                tint = EmeraldPrimary,
                                                            )
                                                        }
                                                    } else null,
                                                    onClick = {
                                                        val group = exoPlayer.currentTracks.groups
                                                            .getOrNull(opt.groupIndex)
                                                        if (group != null) {
                                                            selectedQualityId = opt.id
                                                            exoPlayer.trackSelectionParameters =
                                                                exoPlayer.trackSelectionParameters
                                                                    .buildUpon()
                                                                    .setOverrideForType(
                                                                        TrackSelectionOverride(
                                                                            group.mediaTrackGroup,
                                                                            opt.trackIndex,
                                                                        )
                                                                    )
                                                                    .build()
                                                        }
                                                        showQualityMenu = false
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = { isFullscreenRequested = !isFullscreenRequested },
                                    modifier = Modifier.testTag("player_fullscreen_button"),
                                ) {
                                    Icon(
                                        imageVector = if (isFullscreen) {
                                            Icons.Filled.FullscreenExit
                                        } else {
                                            Icons.Filled.Fullscreen
                                        },
                                        contentDescription = if (isFullscreen) "Exit fullscreen" else "Enter fullscreen",
                                        tint = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Below-Player Details & Live Chat (only in portrait)
        if (!isFullscreen) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Surface(
                    color = PitchSurface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SmartThumbnailImage(
                                imageSource = stream.thumbnailUrl,
                                contentDescription = stream.title,
                                contentScale = ContentScale.Crop,
                                targetWidthPx = 240,
                                targetHeightPx = 135,
                                modifier = Modifier
                                    .size(width = 76.dp, height = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .testTag("player_header_thumbnail"),
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (stream.isLive) LivePulseBadge() else UpcomingBadge()
                                    if (stream.category.isNotBlank()) {
                                        Text(
                                            text = stream.category,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = EmeraldGlow,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Text(
                                    text = stream.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onToggleFavorite,
                                    modifier = Modifier.testTag("player_favorite_button"),
                                ) {
                                    Icon(
                                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                                        tint = if (isFavorite) LiveCrimson else TextSecondary,
                                    )
                                }
                                IconButton(
                                    onClick = onToggleReminder,
                                    modifier = Modifier.testTag("player_reminder_button"),
                                ) {
                                    Icon(
                                        imageVector = if (isReminderSet) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsNone,
                                        contentDescription = if (isReminderSet) "Remove reminder" else "Set match reminder",
                                        tint = if (isReminderSet) AmberGold else TextSecondary,
                                    )
                                }
                            }
                        }

                        if (stream.hasScore) {
                            Surface(
                                color = CardSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "LIVE SCORE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldPrimary,
                                    )
                                    Text(
                                        text = stream.scoreText,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary,
                                    )
                                }
                            }
                        }

                        if (validServer1.isNotBlank() && validServer2.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Server:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextSecondary,
                                )
                                ServerPill(
                                    label = "Server 1",
                                    selected = activeServer == 1,
                                    onClick = {
                                        activeServer = 1
                                        retryAttemptOnServer = 0
                                        hasAutoSwitchedToServer2 = false
                                        hasReturnedToServer1 = false
                                        retryNonce++
                                    },
                                    modifier = Modifier.testTag("body_server_1"),
                                )
                                ServerPill(
                                    label = "Server 2",
                                    selected = activeServer == 2,
                                    onClick = {
                                        activeServer = 2
                                        retryAttemptOnServer = 0
                                        hasAutoSwitchedToServer2 = false
                                        hasReturnedToServer1 = false
                                        retryNonce++
                                    },
                                    modifier = Modifier.testTag("body_server_2"),
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = BorderHairline)

                LiveChatSection(
                    messages = chatMessages,
                    guestDisplayName = guestDisplayName,
                    chatInput = chatInput,
                    isSending = isSendingChat,
                    chatError = chatError,
                    onChatInputChange = {
                        chatInput = it
                        if (chatError != null) onClearChatError()
                    },
                    onEditNameClick = {
                        nameDraft = guestDisplayName
                        pendingMessageAfterName = null
                        showNameDialog = true
                    },
                    onSendClick = {
                        val trimmed = chatInput.trim()
                        if (trimmed.isEmpty()) return@LiveChatSection
                        if (guestDisplayName.isBlank()) {
                            pendingMessageAfterName = trimmed
                            nameDraft = ""
                            showNameDialog = true
                        } else {
                            onSendChat(guestDisplayName, trimmed)
                            chatInput = ""
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            }
        }
    }

    if (showNameDialog) {
        AlertDialog(
            onDismissRequest = {
                showNameDialog = false
                pendingMessageAfterName = null
            },
            containerColor = CardSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = {
                Text(
                    text = "Set Display Name",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "No login required — enter the name that will appear in live chat.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { if (it.length <= 24) nameDraft = it },
                        singleLine = true,
                        placeholder = { Text("Example: Alex, CricketFan") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EmeraldPrimary,
                            unfocusedBorderColor = BorderHairline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guest_name_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanName = nameDraft.trim()
                        if (cleanName.isNotEmpty()) {
                            onSaveDisplayName(cleanName)
                            pendingMessageAfterName?.let { msg ->
                                onSendChat(cleanName, msg)
                                chatInput = ""
                            }
                            pendingMessageAfterName = null
                            showNameDialog = false
                        }
                    },
                    enabled = nameDraft.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = ObsidianBg,
                    ),
                    modifier = Modifier.testTag("guest_name_save_button"),
                ) {
                    Text("Save & Continue")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showNameDialog = false
                        pendingMessageAfterName = null
                    }
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun ServerPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        color = if (selected) EmeraldPrimary else ElevatedSurface,
        shape = RoundedCornerShape(10.dp),
        border = if (selected) null else BorderStroke(1.dp, BorderHairline),
        modifier = modifier,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) ObsidianBg else TextPrimary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun LiveChatSection(
    messages: List<ChatMessage>,
    guestDisplayName: String,
    chatInput: String,
    isSending: Boolean,
    chatError: String?,
    onChatInputChange: (String) -> Unit,
    onEditNameClick: () -> Unit,
    onSendClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier.background(ObsidianBg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Forum,
                    contentDescription = null,
                    tint = EmeraldPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Live Match Chat (${messages.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
            }

            Surface(
                onClick = onEditNameClick,
                color = CardSurface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.testTag("chat_name_chip"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Change name",
                        tint = EmeraldGlow,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = guestDisplayName.ifBlank { "Set Name" },
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                    )
                }
            }
        }

        if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No chat messages yet — send the first message!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("live_chat_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items = messages, key = { it.id }) { msg ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = CardSurface),
                        border = BorderStroke(1.dp, BorderHairline.copy(alpha = 0.6f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = msg.senderName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EmeraldGlow,
                                )
                                Text(
                                    text = msg.formattedTime,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                )
                            }
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                            )
                        }
                    }
                }
            }
        }

        if (!chatError.isNullOrBlank()) {
            Text(
                text = chatError,
                style = MaterialTheme.typography.labelMedium,
                color = LiveCrimson,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            )
        }

        Surface(
            color = PitchSurface,
            border = BorderStroke(1.dp, BorderHairline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = chatInput,
                    onValueChange = onChatInputChange,
                    placeholder = {
                        Text(
                            text = if (guestDisplayName.isBlank()) {
                                "Write a message..."
                            } else {
                                "Message as $guestDisplayName..."
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldPrimary,
                        unfocusedBorderColor = BorderHairline,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input"),
                )

                Surface(
                    onClick = onSendClick,
                    enabled = chatInput.trim().isNotEmpty() && !isSending,
                    color = if (chatInput.trim().isNotEmpty() && !isSending) EmeraldPrimary else ElevatedSurface,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_send_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isSending) {
                            CircularProgressIndicator(
                                color = EmeraldPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send message",
                                tint = if (chatInput.trim().isNotEmpty()) ObsidianBg else TextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun extractVideoQualityOptions(tracks: Tracks): List<VideoQualityOption> {
    val options = mutableListOf<VideoQualityOption>()
    val seenHeights = mutableSetOf<Int>()
    tracks.groups.forEachIndexed { groupIndex, group ->
        if (group.type == C.TRACK_TYPE_VIDEO) {
            for (trackIndex in 0 until group.length) {
                if (!group.isTrackSupported(trackIndex)) continue
                val format = group.getTrackFormat(trackIndex)
                val height = format.height
                if (height > 0 && seenHeights.add(height)) {
                    options.add(
                        VideoQualityOption(
                            id = "${height}p",
                            label = "${height}p",
                            height = height,
                            groupIndex = groupIndex,
                            trackIndex = trackIndex,
                        )
                    )
                }
            }
        }
    }
    return options.sortedByDescending { it.height }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
