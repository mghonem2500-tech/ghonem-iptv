package com.ghonem.iptv.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.PlayRequest
import com.ghonem.iptv.data.ProgressEntry
import com.ghonem.iptv.ui.theme.Gold
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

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

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(state: AppState, request: PlayRequest, onClose: () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val player = remember { ExoPlayer.Builder(context).build() }
    var resizeMode by remember { mutableStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var trackDialog by remember { mutableStateOf(0) }
    var errorText by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val previous = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            activity?.requestedOrientation = previous ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                errorText = "مش قادر يشغّل الرابط ده"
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

    LaunchedEffect(request.url) {
        if (request.url.isBlank()) {
            errorText = "الرابط فاضي"
            return@LaunchedEffect
        }
        player.setMediaItem(MediaItem.fromUri(request.url))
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
                    useController = true
                    controllerShowTimeoutMs = 4500
                    setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                }
            },
            update = { view ->
                view.player = player
                view.resizeMode = resizeMode
            },
            modifier = Modifier.fillMaxSize()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onClose) {
                Text("رجوع", color = Color.White, fontSize = 14.sp)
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
            Text(
                resizeLabel(resizeMode),
                color = Gold,
                fontSize = 12.sp,
                modifier = Modifier
                    .clickable { resizeMode = nextResizeMode(resizeMode) }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                "الصوت",
                color = Color.White,
                fontSize = 12.sp,
                modifier = Modifier
                    .clickable { trackDialog = 1 }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                "الترجمة",
                color = Color.White,
                fontSize = 12.sp,
                modifier = Modifier
                    .clickable { trackDialog = 2 }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }

        val failure = errorText
        if (failure != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(20.dp)
                    .background(Color.Black.copy(alpha = 0.75f))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Column {
                    Text(failure, color = Color(0xFFFF7B72), fontSize = 13.sp)
                    Text("جرّب رابط تاني من فوق", color = Color.White, fontSize = 11.sp)
                }
            }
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
