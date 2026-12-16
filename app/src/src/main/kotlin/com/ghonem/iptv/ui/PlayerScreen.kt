package com.ghonem.iptv.ui

import android.app.Activity
import android.media.AudioManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.ui.PlayerView
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.PlayRequest
import com.ghonem.iptv.data.ProgressEntry
import com.ghonem.iptv.data.UserAgents
import com.ghonem.iptv.data.XtreamApi
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Space
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.theme.Gold
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.roundToInt

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun nextResizeMode(mode: Int): Int = when (mode) {
    AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
}

private fun resizeLabel(mode: Int): String = when (mode) {
    AspectRatioFrameLayout.RESIZE_MODE_FILL -> "ملء الشاشة"
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "تكبير"
    else -> "ملائم"
}

/** The same identity the panel accepted at login, used for every media request. */
private val STREAM_USER_AGENT = UserAgents.PLAYER_VALUE

private fun mimeFor(url: String): String? = when {
    url.endsWith(".m3u8", true) -> MimeTypes.APPLICATION_M3U8
    url.endsWith(".ts", true) -> MimeTypes.VIDEO_MP2T
    url.endsWith(".mkv", true) -> MimeTypes.VIDEO_MATROSKA
    url.endsWith(".mp4", true) -> MimeTypes.VIDEO_MP4
    else -> null
}

/** Names the URL that failed and what came back, with the password masked. */
private fun describeFailure(url: String, error: PlaybackException): String {
    var cause: Throwable? = error.cause
    var http: HttpDataSource.InvalidResponseCodeException? = null
    while (cause != null) {
        if (cause is HttpDataSource.InvalidResponseCodeException) {
            http = cause
            break
        }
        cause = cause.cause
    }
    val detail = when {
        http != null -> "HTTP " + http.responseCode
        error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED && error.cause != null ->
            "خطأ شبكة · " + (error.cause?.javaClass?.simpleName ?: "")
        else -> error.errorCodeName
    }
    return "مش قادر يشغّل الرابط ده\n" + detail + "\nجرّب رابط تاني أو سيرفر تاني"
}

private fun timeText(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    return if (hours > 0) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
    }
}

@Composable
private fun BarAction(label: String, color: Color = Palette.TextDim, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = color, fontSize = 13.sp)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    state: AppState,
    request: PlayRequest,
    onClose: () -> Unit,
    onSwitchChannel: ((PlayRequest) -> Unit)? = null
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var inPip by remember { mutableStateOf(false) }
    var zapOpen by remember(request.id) { mutableStateOf(false) }
    val liveChannels = remember(request.id, state.live) {
        val current = state.live.firstOrNull { it.id.toString() == request.id }
        val categoryId = current?.categoryId
        if (categoryId == null) emptyList() else state.live.filter { it.categoryId == categoryId }
    }
    val candidates = remember(request.url, request.kind, request.id, request.ext) {
        state.streamAlternatives(request.kind, request.id, request.ext, request.url)
    }
    // Media3 sends its own User-Agent unless told otherwise, and this panel only
    // answers the provider's own identity, so every media request carries it too.
    val player = remember(context) {
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(STREAM_USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15000)
            .setReadTimeoutMs(20000)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(context, http)))
            .build()
    }
    var resizeMode by remember { mutableStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var trackDialog by remember { mutableStateOf(0) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var attempt by remember(request.url) { mutableStateOf(0) }
    var reload by remember(request.url) { mutableStateOf(0) }
    var retries by remember(request.url) { mutableStateOf(0) }
    var retrying by remember(request.url) { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interaction by remember { mutableStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    var scrubbing by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf(1f) }
    var speedDialog by remember { mutableStateOf(false) }
    val resumeAt = remember(request.key) { state.resumeFor(request.key) }
    var showResume by remember(request.key) { mutableStateOf(resumeAt > 5000L) }
    val audio = remember(context) { context.getSystemService(android.content.Context.AUDIO_SERVICE) as? AudioManager }
    var gestureLabel by remember { mutableStateOf<String?>(null) }
    var gestureValue by remember { mutableStateOf(0f) }
    var volume by remember { mutableStateOf(audio?.let { it.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / it.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) } ?: 0.5f) }
    var brightness by remember {
        val current = activity?.window?.attributes?.screenBrightness ?: -1f
        mutableStateOf(if (current < 0f) 0.5f else current)
    }
    LaunchedEffect(showResume) {
        if (showResume) {
            delay(7000)
            showResume = false
        }
    }
    fun touch() { interaction += 1 }

    BackHandler(enabled = true) { onClose() }

    DisposableEffect(Unit) {
        val previous = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            activity?.requestedOrientation = previous ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Fullscreen for real: the system bars are hidden and a swipe brings them back.
    // Screen brightness goes back to the system default when he leaves the player.
    DisposableEffect(Unit) {
        onDispose {
            try {
                val window = activity?.window ?: return@onDispose
                val attributes = window.attributes
                attributes.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = attributes
            } catch (e: Exception) {
                // nothing to restore
            }
        }
    }

    // Hold the screen on for as long as the player is on screen, and release it after.
    DisposableEffect(Unit) {
        activity?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    DisposableEffect(Unit) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    // Controls hide themselves a few seconds after the last touch, never mid-scrub.
    LaunchedEffect(controlsVisible, interaction) {
        if (controlsVisible) {
            delay(3500)
            if (!scrubbing) controlsVisible = false
        }
    }

    LaunchedEffect(controlsVisible) {
        while (isActive) {
            if (!scrubbing) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
                durationMs = player.duration.coerceAtLeast(0L)
            }
            delay(500)
        }
    }

    // Picture in picture: the flag is polled so the controls vanish while the window is small.
    LaunchedEffect(activity) {
        while (true) {
            inPip = if (activity != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                activity.isInPictureInPictureMode
            } else {
                false
            }
            delay(400)
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    retrying = false
                    retries = 0
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val tried = candidates.getOrNull(attempt) ?: request.url
                if (attempt < candidates.lastIndex) {
                    attempt += 1
                } else if (retries < 2) {
                    // Same link, tried again: the panel drops the first connection now and then.
                    retries += 1
                    retrying = true
                    attempt = 0
                    reload += 1
                } else {
                    retrying = false
                    errorText = describeFailure(tried, error)
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            val position = player.currentPosition
            val duration = player.duration
            if (position > 5000L && duration > 0L) {
                state.saveProgress(
                    ProgressEntry(
                        key = request.key,
                        kind = request.kind,
                        title = request.title,
                        subtitle = request.subtitle,
                        icon = request.icon,
                        id = request.id,
                        ext = request.ext,
                        posMs = position,
                        durMs = duration,
                        at = System.currentTimeMillis()
                    )
                )
            }
            player.release()
        }
    }

    LaunchedEffect(candidates, attempt, reload) {
        if (reload > 0) delay(1500)
        val url = candidates.getOrNull(attempt)
        if (url.isNullOrBlank()) {
            errorText = "الرابط فاضي"
            return@LaunchedEffect
        }
        errorText = null
        val item = MediaItem.Builder().setUri(url).apply {
            mimeFor(url)?.let { setMimeType(it) }
        }.build()
        player.setMediaItem(item)
        player.prepare()
        val resumeAt = state.resumeFor(request.key)
        if (resumeAt > 5000L) player.seekTo(resumeAt)
        player.playWhenReady = true
    }

    LaunchedEffect(request.key) {
        while (isActive) {
            delay(5000)
            val position = player.currentPosition
            val duration = player.duration
            if (position > 5000L && duration > 0L) {
                state.saveProgress(
                    ProgressEntry(
                        key = request.key,
                        kind = request.kind,
                        title = request.title,
                        subtitle = request.subtitle,
                        icon = request.icon,
                        id = request.id,
                        ext = request.ext,
                        posMs = position,
                        durMs = duration,
                        at = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    keepScreenOn = true
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                }
            },
            update = { view ->
                view.player = player
                view.resizeMode = resizeMode
            },
            modifier = Modifier.fillMaxSize()
        )

        // One tap shows or hides the controls; a double tap seeks ten seconds either way.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            controlsVisible = !controlsVisible
                            touch()
                        },
                        onDoubleTap = { offset ->
                            touch()
                            controlsVisible = true
                            if (offset.x < size.width / 2f) {
                                player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L))
                                gestureLabel = "‒10 ثواني"
                            } else {
                                player.seekTo(player.currentPosition + 10_000L)
                                gestureLabel = "+10 ثواني"
                            }
                            gestureValue = -1f
                        }
                    )
                }
                // Vertical drag on the left half is volume, on the right half is brightness.
                .pointerInput(Unit) {
                    var leftSide = true
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            leftSide = offset.x < size.width / 2f
                            touch()
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val step = -dragAmount / (size.height * 0.6f)
                            if (leftSide) {
                                val max = audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15
                                val next = (volume + step).coerceIn(0f, 1f)
                                volume = next
                                audio?.setStreamVolume(AudioManager.STREAM_MUSIC, (next * max).roundToInt(), 0)
                                gestureLabel = "الصوت"
                                gestureValue = next
                            } else {
                                val next = (brightness + step).coerceIn(0.02f, 1f)
                                brightness = next
                                try {
                                    val window = activity?.window
                                    if (window != null) {
                                        val attributes = window.attributes
                                        attributes.screenBrightness = next
                                        window.attributes = attributes
                                    }
                                } catch (e: Exception) {
                                    // ignore, the indicator still shows the intent
                                }
                                gestureLabel = "الإضاءة"
                                gestureValue = next
                            }
                        },
                        onDragEnd = {
                            gestureLabel = null
                            touch()
                        },
                        onDragCancel = { gestureLabel = null }
                    )
                }
        )

        val label = gestureLabel
        if (label != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(Radius.m))
                    .background(Palette.Bg.copy(alpha = 0.88f))
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(label, color = Palette.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                if (gestureValue >= 0f) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .width(140.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Palette.SurfaceHigh)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(gestureValue.coerceIn(0f, 1f))
                                .height(6.dp)
                                .background(Palette.Gold)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text((gestureValue * 100).roundToInt().toString() + "%", color = Palette.Gold, fontSize = 12.sp)
                }
            }
        }

        if (controlsVisible && !inPip) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = Radius.m, bottomEnd = Radius.m))
                        .background(Palette.Bg.copy(alpha = 0.86f))
                        .windowInsetsPadding(WindowInsets.displayCutout)
                        .pointerInput(Unit) { detectTapGestures { touch() } }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            touch()
                            onClose()
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Text("✕", color = Color.White, fontSize = 22.sp)
                    }
                    Text(
                        request.title,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (request.kind == "live" && onSwitchChannel != null && liveChannels.size > 1) {
                        BarAction("قنوات", Palette.Text) {
                            touch()
                            zapOpen = true
                        }
                    }
                    if (activity != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        BarAction("PiP", Palette.Text) {
                            touch()
                            try {
                                activity.enterPictureInPictureMode(
                                    android.app.PictureInPictureParams.Builder()
                                        .setAspectRatio(android.util.Rational(16, 9))
                                        .build()
                                )
                            } catch (e: Exception) {
                                // Some launchers refuse it; nothing to do.
                            }
                        }
                    }
                    BarAction(resizeLabel(resizeMode), Gold) {
                        touch()
                        resizeMode = nextResizeMode(resizeMode)
                    }
                    BarAction(if (speed == 1f) "السرعة" else speed.toString().trimEnd('0').trimEnd('.') + "×", Palette.Gold) {
                        touch()
                        speedDialog = true
                    }
                    BarAction("الصوت") {
                        touch()
                        trackDialog = 1
                    }
                    BarAction("الترجمة") {
                        touch()
                        trackDialog = 2
                    }
                }

                if (showResume) {
                    Row(
                        modifier = Modifier
                            .padding(start = Space.l, end = Space.l, top = Space.s)
                            .clip(RoundedCornerShape(Radius.m))
                            .background(Palette.Surface.copy(alpha = 0.95f))
                            .pointerInput(Unit) { detectTapGestures { touch() } }
                            .padding(horizontal = Space.m, vertical = Space.s),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "بيكمل من " + timeText(resumeAt),
                            color = Palette.Text,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.width(Space.m))
                        Text(
                            "من الأول",
                            color = Palette.Gold,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(Radius.s))
                                .clickable {
                                    touch()
                                    player.seekTo(0)
                                    showResume = false
                                }
                                .padding(horizontal = Space.s, vertical = Space.xs)
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = Radius.m, topEnd = Radius.m))
                        .background(Palette.Bg.copy(alpha = 0.86f))
                        .windowInsetsPadding(WindowInsets.displayCutout)
                        .pointerInput(Unit) { detectTapGestures { touch() } }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            touch()
                            if (player.isPlaying) player.pause() else player.play()
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Text(if (isPlaying) "⏸" else "▶", color = Palette.Gold, fontSize = 20.sp)
                    }
                    BarAction("‒10", Palette.Text) {
                        touch()
                        player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L))
                    }
                    Text(timeText(positionMs), color = Color.White, fontSize = 12.sp)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Slider(
                        value = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f,
                        onValueChange = { fraction ->
                            scrubbing = true
                            positionMs = (fraction * durationMs).toLong()
                            touch()
                        },
                        onValueChangeFinished = {
                            if (durationMs > 0L) player.seekTo(positionMs)
                            scrubbing = false
                            touch()
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Palette.Gold,
                            activeTrackColor = Palette.Gold,
                            inactiveTrackColor = Palette.SurfaceHigh
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp)
                    )
                    }
                    Text(timeText(durationMs), color = Color.White, fontSize = 12.sp)
                    BarAction("+10", Palette.Text) {
                        touch()
                        player.seekTo(player.currentPosition + 10_000L)
                    }
                }
            }
        }

        if (zapOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xB3000000))
                    .clickable { zapOpen = false }
            ) {
                LazyColumn(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(300.dp)
                        .fillMaxHeight()
                        .background(Palette.Bg)
                        .padding(horizontal = Space.m, vertical = Space.s)
                ) {
                    item(key = "zap-title") {
                        Text(
                            "القنوات",
                            color = Palette.Text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = Space.s)
                        )
                    }
                    items(liveChannels, key = { "zap-" + it.id }) { channel ->
                        val active = channel.id.toString() == request.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(Radius.s))
                                .background(if (active) Palette.GoldGlow else Color.Transparent)
                                .clickable {
                                    zapOpen = false
                                    if (!active) onSwitchChannel?.invoke(liveRequest(state, channel, request.subtitle))
                                }
                                .padding(horizontal = Space.s, vertical = Space.s),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                channel.name,
                                color = if (active) Gold else Palette.Text,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (retrying && errorText == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 96.dp)
                    .clip(RoundedCornerShape(Radius.m))
                    .background(Palette.Surface.copy(alpha = 0.94f))
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        color = Gold,
                        strokeWidth = 1.5.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("بيحاول تاني…", color = Color.White, fontSize = 13.sp)
                }
            }
        }

        val failure = errorText
        if (failure != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 20.dp, end = 20.dp, bottom = 72.dp, top = 20.dp)
                    .clip(RoundedCornerShape(Radius.m))
                    .background(Palette.Surface.copy(alpha = 0.96f))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Column {
                    Text(failure, color = Color(0xFFFF7B72), fontSize = 13.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "جرّب تاني",
                            color = Gold,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable {
                                    touch()
                                    errorText = null
                                    attempt = 0
                                }
                                .padding(end = 16.dp, top = 14.dp, bottom = 14.dp)
                        )
                        Text(
                            "أو ارجع واختار رابط تاني",
                            color = Color.White,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        if (speedDialog) {
            AlertDialog(
                onDismissRequest = { speedDialog = false },
                confirmButton = { TextButton(onClick = { speedDialog = false }) { Text("قفل") } },
                title = { Text("سرعة التشغيل") },
                text = {
                    Column {
                        listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { value ->
                            val label = if (value == 1f) "عادي" else value.toString().trimEnd('0').trimEnd('.') + "×"
                            Text(
                                label,
                                color = if (value == speed) Palette.Gold else Palette.Text,
                                fontSize = 15.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        speed = value
                                        player.setPlaybackSpeed(value)
                                        speedDialog = false
                                    }
                                    .padding(vertical = 12.dp)
                            )
                        }
                    }
                }
            )
        }

        if (trackDialog != 0) {
            val trackType = if (trackDialog == 1) C.TRACK_TYPE_AUDIO else C.TRACK_TYPE_TEXT
            TrackDialog(player = player, trackType = trackType, onDismiss = { trackDialog = 0 })
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun TrackDialog(player: ExoPlayer, trackType: Int, onDismiss: () -> Unit) {
    var options by remember(trackType) { mutableStateOf<List<Pair<String, TrackSelectionOverride?>>>(emptyList()) }

    LaunchedEffect(trackType) {
        val result = ArrayList<Pair<String, TrackSelectionOverride?>>()
        result.add("تلقائي" to null)
        try {
            for (group in player.currentTracks.groups) {
                if (group.type != trackType) continue
                for (index in 0 until group.length) {
                    val format = group.getTrackFormat(index)
                    val label = format.label ?: format.language ?: ("خيار " + (result.size))
                    result.add(label to TrackSelectionOverride(group.mediaTrackGroup, index))
                }
            }
        } catch (e: Exception) {
            // tracks not ready yet
        }
        options = result
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("قفل") }
        },
        title = { Text(if (trackType == C.TRACK_TYPE_AUDIO) "اختيار الصوت" else "اختيار الترجمة") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                options.forEach { pair ->
                    Text(
                        pair.first,
                        color = Color.Unspecified,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val current = player.trackSelectionParameters
                                val builder = current.buildUpon()
                                val override = pair.second
                                if (override == null) {
                                    builder.clearOverridesOfType(trackType)
                                    builder.setTrackTypeDisabled(trackType, trackType == C.TRACK_TYPE_TEXT)
                                } else {
                                    builder.setTrackTypeDisabled(trackType, false)
                                    builder.setOverrideForType(override)
                                }
                                player.trackSelectionParameters = builder.build()
                                onDismiss()
                            }
                            .padding(vertical = 10.dp)
                    )
                }
            }
        }
    )
}
