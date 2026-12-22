package com.ghonem.iptv.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import android.os.Build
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
import com.ghonem.iptv.R
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.PlayRequest
import com.ghonem.iptv.data.ProgressEntry
import com.ghonem.iptv.data.UserAgents
import com.ghonem.iptv.data.XtreamApi
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Type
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

/** The saved preference (0 fit, 1 fill, 2 zoom) as the player's resize mode. */
private fun aspectToResizeMode(value: Int): Int = when (value) {
    1 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    2 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
}

private fun resizeModeToAspect(mode: Int): Int = when (mode) {
    AspectRatioFrameLayout.RESIZE_MODE_FILL -> 1
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> 2
    else -> 0
}

private fun nextResizeMode(mode: Int): Int = when (mode) {
    AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
}

private fun resizeLabel(context: android.content.Context, mode: Int): String = when (mode) {
    AspectRatioFrameLayout.RESIZE_MODE_FILL -> context.getString(R.string.aspect_fill)
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> context.getString(R.string.aspect_zoom)
    else -> context.getString(R.string.aspect_fit)
}

/** The same identity the panel accepted at login, used for every media request. */
private const val NEXT_EPISODE_SECONDS = 8
private val STREAM_USER_AGENT = UserAgents.PLAYER_VALUE

private fun mimeFor(url: String): String? = when {
    url.endsWith(".m3u8", true) -> MimeTypes.APPLICATION_M3U8
    url.endsWith(".ts", true) -> MimeTypes.VIDEO_MP2T
    url.endsWith(".mkv", true) -> MimeTypes.VIDEO_MATROSKA
    url.endsWith(".mp4", true) -> MimeTypes.VIDEO_MP4
    else -> null
}

/** Builds the technical reason for logcat. Nothing here is shown to the user. */
private fun describeFailure(context: android.content.Context, url: String, error: PlaybackException): String {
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
            context.getString(R.string.network_error_prefix) + (error.cause?.javaClass?.simpleName ?: "")
        else -> error.errorCodeName
    }
    // The reason goes to logcat; the screen gets one plain sentence.
    android.util.Log.w("GhonemIPTV", "playback failed: " + com.ghonem.iptv.data.Redact.text(detail) + " | " + error.errorCodeName)
    return com.ghonem.iptv.data.Messages.playFailed(context)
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
            .tvClickable(onClick = onClick)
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
    onSwitch: (PlayRequest) -> Unit = {}
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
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
            // A seek closes the current request and opens a new one with a Range header. The
            // media stack runs on HttpURLConnection, whose keep-alive cache holds the finished
            // socket for seconds while the new one is open, and a panel counts both. Asking the
            // server to close each request means the old socket is gone before the seek counts.
            .setDefaultRequestProperties(mapOf("Connection" to "close"))
        val buffer = state.bufferDurations()
        ExoPlayer.Builder(context)
            .setRenderersFactory(
                androidx.media3.exoplayer.DefaultRenderersFactory(context)
                    .setEnableDecoderFallback(true)
                    .setMediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                        val all = androidx.media3.exoplayer.mediacodec.MediaCodecSelector.DEFAULT
                            .getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
                        if (state.softwareDecoder()) {
                            all.filter { !it.hardwareAccelerated }.ifEmpty { all }
                        } else {
                            all
                        }
                    }
            )
            .setLoadControl(
                androidx.media3.exoplayer.DefaultLoadControl.Builder()
                    .setBufferDurationsMs(buffer[0], buffer[1], buffer[2], buffer[3])
                    .build()
            )
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(context, http)))
            .build()
    }
    // Leaving the app closes the stream, so a panel never keeps counting a session the user has
    // walked away from. The player object survives; coming back re-prepares it.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    runCatching { player.stop() }
                    state.releaseStreamConnections()
                }
                androidx.lifecycle.Lifecycle.Event.ON_START -> {
                    runCatching {
                        if (player.playbackState == androidx.media3.common.Player.STATE_IDLE) player.prepare()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var resizeMode by remember { mutableStateOf(aspectToResizeMode(state.aspect())) }
    var trackDialog by remember { mutableStateOf(0) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var attempt by remember(request.url) { mutableStateOf(0) }
    val channelsFocus = remember { FocusRequester() }
    val videoFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    var playFocused by remember { mutableStateOf(false) }
    var closeFocused by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interaction by remember { mutableStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    // The screen stays on while a stream is actually playing, on the window itself rather than
    // only on the video view: a view-level flag is dropped when the view is re-attached, which
    // is how the screen started timing out mid-playback.
    androidx.compose.runtime.DisposableEffect(isPlaying, activity) {
        val window = activity?.window
        if (window != null) {
            if (isPlaying) {
                window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        onDispose {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    var scrubbing by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf(1f) }
    var speedDialog by remember { mutableStateOf(false) }
    var channelListOpen by remember(request.id) { mutableStateOf(false) }
    var nextEpisode by remember(request.key) { mutableStateOf<com.ghonem.iptv.data.Episode?>(null) }
    var nextCountdown by remember(request.key) { mutableStateOf(-1) }
    var endNote by remember(request.key) { mutableStateOf<String?>(null) }
    val latestNext = rememberUpdatedState(nextEpisode)
    val resumeAt = remember(request.key) { state.resumeFor(request.key) }
    // One measurement a second feeds the weak-connection window. Nothing here changes playback;
    // it only reports what the player is doing.
    androidx.compose.runtime.LaunchedEffect(player) {
        while (true) {
            state.notePlayback(
                playing = player.isPlaying,
                buffering = player.playbackState == androidx.media3.common.Player.STATE_BUFFERING,
                bufferedAheadMs = player.bufferedPosition - player.currentPosition
            )
            kotlinx.coroutines.delay(1000)
        }
    }
    var showResume by remember(request.key) { mutableStateOf(resumeAt > 5000L) }
    val audio = remember(context) { context.getSystemService(android.content.Context.AUDIO_SERVICE) as? AudioManager }
    var gestureLabel by remember { mutableStateOf<String?>(null) }
    var gestureValue by remember { mutableStateOf(0f) }
    var volume by remember { mutableStateOf(audio?.let { it.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / it.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) } ?: 0.5f) }
    var brightness by remember {
        val current = activity?.window?.attributes?.screenBrightness ?: -1f
        mutableStateOf(if (current < 0f) 0.5f else current)
    }
    // "Next episode" is answered from the episode list the series screen already loaded.
    // If the player was opened without that list, ask once and recompute when it lands.
    LaunchedEffect(request.key, state.episodeCacheVersion) {
        nextEpisode = state.nextEpisode(request)
    }
    LaunchedEffect(request.key) {
        val seriesId = request.seriesId
        if (request.kind == "episode" && seriesId != null && state.nextEpisode(request) == null) {
            state.episodesFor(seriesId) { _, _ -> }
        }
    }

    fun playEpisode(episode: com.ghonem.iptv.data.Episode) {
        nextCountdown = -1
        onSwitch(
            PlayRequest(
                url = state.streamUrl("episode", episode.id, episode.ext),
                title = request.title,
                subtitle = context.getString(R.string.episode_short, episode.season, episode.number),
                kind = "episode",
                key = "episode:" + episode.id,
                icon = episode.icon ?: request.icon,
                id = episode.id,
                ext = episode.ext,
                seriesId = request.seriesId,
                season = episode.season,
                number = episode.number
            )
        )
    }

    // One tick per second, then the next episode starts by itself. Cancel stops it.
    LaunchedEffect(nextCountdown) {
        if (nextCountdown > 0) {
            delay(1000)
            nextCountdown -= 1
        } else if (nextCountdown == 0) {
            val episode = nextEpisode
            if (episode != null) playEpisode(episode) else nextCountdown = -1
        }
    }

    LaunchedEffect(showResume) {
        if (showResume) {
            delay(7000)
            showResume = false
        }
    }
    fun touch() { interaction += 1 }

    BackHandler(enabled = true) {
        if (channelListOpen) channelListOpen = false else onClose()
    }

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

    LaunchedEffect(controlsVisible, channelListOpen) {
        // A target can be absent for a frame (dialog open, controls mid-layout); asking for
        // focus then must not take the player down with it.
        runCatching {
            when {
                channelListOpen -> channelsFocus.requestFocus()
                controlsVisible -> playFocus.requestFocus()
                else -> videoFocus.requestFocus()
            }
        }
    }

    // Controls hide themselves a few seconds after the last touch, never mid-scrub.
    LaunchedEffect(controlsVisible, interaction, channelListOpen) {
        if (controlsVisible && !channelListOpen) {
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

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState != Player.STATE_ENDED) return
                val following = latestNext.value
                if (following != null) {
                    if (nextCountdown < 0 && state.autoplayNext()) nextCountdown = NEXT_EPISODE_SECONDS
                } else if (request.kind == "episode") {
                    endNote = context.getString(R.string.last_episode_season)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val tried = candidates.getOrNull(attempt) ?: request.url
                if (attempt < candidates.lastIndex) {
                    attempt += 1
                } else {
                    errorText = if (!com.ghonem.iptv.data.Connectivity.hasNetwork(context)) {
                        com.ghonem.iptv.data.Messages.noNetwork(context)
                    } else {
                        describeFailure(context, tried, error)
                    }
                }
            }
        }
        player.addListener(listener)
        onDispose {
            // Close the stream before releasing: stop, clear the media item, release, and drop
            // the app keep-alive sockets, so nothing of this session outlives the exit.
            runCatching { player.stop() }
            runCatching { player.clearMediaItems() }
            state.releaseStreamConnections()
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

    LaunchedEffect(candidates, attempt) {
        val url = candidates.getOrNull(attempt)
        if (url.isNullOrBlank()) {
            errorText = com.ghonem.iptv.data.Messages.playFailed(context)
            return@LaunchedEffect
        }
        errorText = null
        // One request, not two: the resume position goes to the player with the media item
        // instead of a seek after prepare, because a seek on a progressive stream closes the
        // first HTTP request and opens a second one, which a panel counts as a second
        // connection for a single film.
        val startAt = if (state.resumeEnabled()) state.resumeFor(request.key) else 0L
        val item = MediaItem.Builder().setUri(url).apply {
            mimeFor(url)?.let { setMimeType(it) }
        }.build()
        runCatching { player.stop() }
        runCatching { player.clearMediaItems() }
        player.setMediaItem(item, if (startAt > 5000L) startAt else 0L)
        player.prepare()
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT, !state.subtitleOn())
            .setPreferredTextLanguage(state.subtitleLanguage().ifBlank { null })
            .setPreferredAudioLanguage(state.audioLanguage().ifBlank { null })
            .build()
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
            .onPreviewKeyEvent { event ->
                val key = event.nativeKeyEvent
                when (key.keyCode) {
                    android.view.KeyEvent.KEYCODE_DPAD_UP,
                    android.view.KeyEvent.KEYCODE_DPAD_DOWN,
                    android.view.KeyEvent.KEYCODE_DPAD_LEFT,
                    android.view.KeyEvent.KEYCODE_DPAD_RIGHT,
                    android.view.KeyEvent.KEYCODE_DPAD_CENTER,
                    android.view.KeyEvent.KEYCODE_ENTER,
                    android.view.KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                        val reveal = !controlsVisible
                        if (key.action == android.view.KeyEvent.ACTION_DOWN) {
                            touch()
                            controlsVisible = true
                        }
                        reveal
                    }
                    else -> false
                }
            }
            .focusProperties { onExit = { cancelFocusChange() } }
            .focusGroup()
            .focusRequester(videoFocus)
            .focusable(enabled = !controlsVisible)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    subtitleView?.let { captions ->
                        val ink = if (state.subtitleColor() == 1) android.graphics.Color.YELLOW
                        else android.graphics.Color.WHITE
                        captions.setStyle(
                            androidx.media3.ui.CaptionStyleCompat(
                                ink,
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT,
                                androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                                android.graphics.Color.BLACK,
                                null
                            )
                        )
                        captions.setFixedTextSize(
                            android.util.TypedValue.COMPLEX_UNIT_SP,
                            when (state.subtitleSize()) {
                                0 -> 14f
                                2 -> 24f
                                else -> 18f
                            }
                        )
                    }
                    keepScreenOn = true
                    useController = false
                    descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    isFocusable = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                }
            },
            update = { view ->
                view.player = player
                view.resizeMode = resizeMode
            },
            modifier = Modifier.fillMaxSize()
        )

        // Watermark: bottom-start, small and faint. Drawn before the gesture layer and the
        // controls so every control paints over it, and with no pointer input of its own so a
        // tap on it reaches the player as if it were not there.
        if (isPlaying || state.demoWatermark) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.watermark),
                contentDescription = null,
                alpha = 0.35f,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, bottom = 16.dp)
                    .size(56.dp)
            )
        }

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
                                gestureLabel = context.getString(R.string.skip_back)
                            } else {
                                player.seekTo(player.currentPosition + 10_000L)
                                gestureLabel = context.getString(R.string.skip_forward)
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
                                gestureLabel = context.getString(R.string.volume)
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
                                gestureLabel = context.getString(R.string.brightness)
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
                                .background(Palette.Violet)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text((gestureValue * 100).roundToInt().toString() + "%", color = Palette.Violet, fontSize = 12.sp)
                }
            }
        }

        if (controlsVisible) {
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
                            .onFocusChanged { closeFocused = it.isFocused }
                            .tvFocusVisual(closeFocused, androidx.compose.foundation.shape.CircleShape)
                            .focusProperties { canFocus = true }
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
                    BarAction(resizeLabel(context, resizeMode), Gold) {
                        touch()
                        resizeMode = nextResizeMode(resizeMode)
                        state.setAspect(resizeModeToAspect(resizeMode))
                    }
                    BarAction(if (speed == 1f) context.getString(R.string.speed) else speed.toString().trimEnd('0').trimEnd('.') + "×", Palette.Violet) {
                        touch()
                        speedDialog = true
                    }
                    BarAction(context.getString(R.string.volume)) {
                        touch()
                        trackDialog = 1
                    }
                    BarAction(context.getString(R.string.subtitles)) {
                        touch()
                        trackDialog = 2
                    }
                    nextEpisode?.let { following ->
                        BarAction(context.getString(R.string.next_episode), Palette.Violet) {
                            touch()
                            playEpisode(following)
                        }
                    }
                    if (request.kind == "live") {
                        BarAction(context.getString(R.string.tile_channels), Palette.Violet) {
                            touch()
                            channelListOpen = !channelListOpen
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                        context.packageManager.hasSystemFeature(
                            android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE
                        )
                    ) {
                        BarAction(context.getString(R.string.pip), Palette.Violet) {
                            touch()
                            controlsVisible = false
                            try {
                                activity?.enterPictureInPictureMode(
                                    android.app.PictureInPictureParams.Builder()
                                        .setAspectRatio(android.util.Rational(16, 9))
                                        .build()
                                )
                            } catch (e: Exception) {
                                android.util.Log.w("GhonemIPTV", "pip refused: " + e.message)
                            }
                        }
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
                            context.getString(R.string.resume_from, timeText(resumeAt)),
                            color = Palette.Text,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.width(Space.m))
                        Text(
                            context.getString(R.string.from_start),
                            color = Palette.Violet,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(Radius.s))
                                .tvClickable {
                                    touch()
                                    player.seekTo(0)
                                    showResume = false
                                }
                                .padding(horizontal = Space.s, vertical = Space.xs)
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                // An episode of a series shows the episodes around it, so picking the next one
                // or jumping to another is one tap without leaving the film.
                val episodeStrip = if (request.kind == "episode") {
                    state.cachedEpisodes(request.seriesId)
                } else {
                    emptyList<com.ghonem.iptv.data.Episode>()
                }
                if (episodeStrip.isNotEmpty()) {
                    androidx.compose.foundation.lazy.LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Palette.Bg.copy(alpha = 0.86f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
                    ) {
                        items(episodeStrip.size) { index ->
                            val episode = episodeStrip[index]
                            val current = episode.season == request.season && episode.number == request.number
                            Box(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(Radius.s))
                                    .background(if (current) Palette.Violet else Palette.Surface)
                                    .tvClickable {
                                        touch()
                                        if (!current) playEpisode(episode)
                                    }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    context.getString(R.string.episode_short, episode.season, episode.number),
                                    color = if (current) Color(0xFF12081F) else Palette.Text,
                                    fontSize = 12.sp,
                                    fontWeight = if (current) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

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
                            .focusRequester(playFocus)
                            .onFocusChanged { playFocused = it.isFocused }
                            .tvFocusVisual(playFocused, androidx.compose.foundation.shape.CircleShape)
                            .focusProperties { canFocus = true }
                    ) {
                        Text(if (isPlaying) "⏸" else "▶", color = Palette.Violet, fontSize = 20.sp)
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
                            thumbColor = Palette.Violet,
                            activeTrackColor = Palette.Violet,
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
                            context.getString(R.string.try_again),
                            color = Gold,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .tvClickable {
                                    touch()
                                    errorText = null
                                    attempt = 0
                                }
                                .padding(end = 16.dp, top = 14.dp, bottom = 14.dp)
                        )
                        Text(
                            context.getString(R.string.or_go_back_server),
                            color = Color.White,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        val following = nextEpisode
        if (nextCountdown >= 0 && following != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 20.dp, end = 20.dp, bottom = 96.dp)
                    .clip(RoundedCornerShape(Radius.m))
                    .background(Palette.Surface.copy(alpha = 0.97f))
                    .padding(horizontal = Space.l, vertical = Space.m)
            ) {
                Text(
                    context.getString(
                        R.string.next_episode_label,
                        context.getString(R.string.episode_short, following.season, following.number)
                    ),
                    color = Palette.Text,
                    fontSize = 13.sp
                )
                Text(
                    context.getString(R.string.starts_in_seconds, nextCountdown),
                    color = Palette.TextDim,
                    fontSize = 11.sp
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        context.getString(R.string.play_it_now),
                        color = Gold,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .tvClickable {
                                touch()
                                playEpisode(following)
                            }
                            .padding(end = Space.l, top = Space.s, bottom = Space.xs)
                    )
                    Text(
                        context.getString(R.string.cancel),
                        color = Palette.TextDim,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .tvClickable {
                                touch()
                                nextCountdown = -1
                            }
                            .padding(top = Space.s, bottom = Space.xs)
                    )
                }
            }
        }
        val note = endNote
        if (note != null && nextCountdown < 0) {
            Text(
                note,
                color = Palette.TextDim,
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 96.dp)
                    .clip(RoundedCornerShape(Radius.s))
                    .background(Palette.Surface.copy(alpha = 0.95f))
                    .padding(horizontal = Space.m, vertical = Space.s)
            )
        }

        if (channelListOpen) {
            val current = state.live.firstOrNull { it.id.toString() == request.id }
            val siblings = if (current?.categoryId == null) {
                state.live
            } else {
                state.live.filter { it.categoryId == current.categoryId }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .focusProperties { onExit = { cancelFocusChange() } }
                    .focusGroup()
                    .fillMaxHeight(0.78f)
                    .width(260.dp)
                    .clip(RoundedCornerShape(Radius.m))
                    .background(Palette.Bg.copy(alpha = 0.96f))
                    .padding(vertical = Space.s)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Space.m, vertical = Space.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        context.getString(R.string.tile_channels),
                        color = Palette.Text,
                        fontSize = Type.label.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        context.getString(R.string.lock),
                        color = Palette.Violet,
                        fontSize = Type.caption.sp,
                        modifier = Modifier
                            .focusRequester(channelsFocus)
                            .tvClickable {
                                touch()
                                channelListOpen = false
                            }
                            .padding(Space.s)
                    )
                }
                LazyColumn(Modifier.fillMaxSize()) {
                    items(siblings, key = { it.id }) { channel ->
                        val here = channel.id.toString() == request.id
                        ChannelRow(
                            name = channel.name,
                            icon = channel.icon,
                            trailing = if (here) context.getString(R.string.online_short) else null,
                            onClick = {
                                touch()
                                channelListOpen = false
                                if (!here) {
                                    onSwitch(
                                        PlayRequest(
                                            url = state.streamUrl("live", channel.id.toString(), ""),
                                            title = channel.name,
                                            subtitle = context.getString(R.string.nav_live),
                                            kind = "live",
                                            key = "live:" + channel.id,
                                            icon = channel.icon,
                                            id = channel.id.toString(),
                                            ext = ""
                                        )
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        if (speedDialog) {
            AlertDialog(
                onDismissRequest = { speedDialog = false },
                confirmButton = { TextButton(onClick = { speedDialog = false }) { Text(context.getString(R.string.lock)) } },
                title = { Text(context.getString(R.string.playback_speed)) },
                text = {
                    Column {
                        listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { value ->
                            val label = if (value == 1f) context.getString(R.string.normal) else value.toString().trimEnd('0').trimEnd('.') + "×"
                            Text(
                                label,
                                color = if (value == speed) Palette.Violet else Palette.Text,
                                fontSize = 15.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvClickable {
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
    val context = androidx.compose.ui.platform.LocalContext.current
    var options by remember(trackType) { mutableStateOf<List<Pair<String, TrackSelectionOverride?>>>(emptyList()) }

    LaunchedEffect(trackType) {
        val result = ArrayList<Pair<String, TrackSelectionOverride?>>()
        result.add(context.getString(R.string.auto) to null)
        try {
            for (group in player.currentTracks.groups) {
                if (group.type != trackType) continue
                for (index in 0 until group.length) {
                    val format = group.getTrackFormat(index)
                    val label = format.label ?: format.language
                        ?: context.getString(R.string.option_n, result.size)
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
            TextButton(onClick = onDismiss) { Text(context.getString(R.string.lock)) }
        },
        title = { Text(if (trackType == C.TRACK_TYPE_AUDIO) context.getString(R.string.choose_audio) else context.getString(R.string.choose_subtitle)) },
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
                            .tvClickable {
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
