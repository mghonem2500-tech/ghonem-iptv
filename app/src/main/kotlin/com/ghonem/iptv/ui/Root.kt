package com.ghonem.iptv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ghonem.iptv.BuildConfig
import com.ghonem.iptv.R
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.PlayRequest
import com.ghonem.iptv.data.SectionState
import com.ghonem.iptv.update.UpdateInfo
import com.ghonem.iptv.update.Updater
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

@Composable
fun Root(state: AppState) {
    val activity = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
    var request by remember { mutableStateOf<PlayRequest?>(null) }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var progress by remember { mutableStateOf(-1) }
    var failure by remember { mutableStateOf<String?>(null) }
    // The renewal card belongs on the home screen, never over the loading screen: it waits
    // until the home screen has been drawn once and has settled.
    var homeSettled by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        state.restore()
    }

    // The launch gate. The loading screen stays up until the three sections have each
    // settled, or until the wait runs out, so a slow or dead section cannot hold the app
    // on a spinner for ever: it is marked and the app goes on with what arrived.
    LaunchedEffect(state.booting) {
        if (!state.booting) return@LaunchedEffect
        val deadline = System.currentTimeMillis() + 15_000L
        while (state.booting) {
            val states = listOf(state.liveSection, state.vodSection, state.seriesSection)
            val started = states.any { it != SectionState.IDLE }
            val settled = states.none { it == SectionState.LOADING }
            // One section with content is enough to fill the home screen: the other two
            // keep loading behind it instead of holding him on this screen.
            val enough = (state.vodSection == SectionState.DONE && state.vod.isNotEmpty()) ||
                (state.liveSection == SectionState.DONE && state.live.isNotEmpty()) ||
                (state.seriesSection == SectionState.DONE && state.series.isNotEmpty())
            if (started && (settled || enough)) break
            if (!state.loggedIn && !state.busy) break
            if (System.currentTimeMillis() > deadline) break
            delay(120)
        }
        state.booting = false
    }

    // The home screen has to be up and settled before the renewal card may appear: one frame
    // is drawn first, then a short pause, so it never lands on the loading screen and never
    // pops in over a screen that is still moving.
    LaunchedEffect(state.booting, state.loggedIn) {
        if (state.booting || !state.loggedIn) {
            homeSettled = false
            return@LaunchedEffect
        }
        withFrameNanos { }
        delay(600)
        homeSettled = true
    }

    // Quiet update check. It is a coroutine, so it never holds up the login screen
    // or anything else while it runs, and a failure or no network simply shows nothing.
    /**
     * Playback entry point. With an external player chosen in settings, the stream opens
     * there instead; if that app has gone away, the built-in player takes over.
     */
    fun play(requested: PlayRequest) {
        val packageName = state.externalPlayer()
        if (state.useExternalPlayer() && packageName.isNotBlank()) {
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                setPackage(packageName)
                setDataAndType(android.net.Uri.parse(requested.url), "video/*")
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
                return
            } catch (e: Throwable) {
                // the chosen app is gone: fall through to our own player
            }
        }
        request = requested
    }

    fun runUpdateCheck(announceIfCurrent: Boolean = false) {
        scope.launch {
            val info = Updater.check(BuildConfig.VERSION_CODE)
            if (info != null) {
                update = info
                progress = -1
                failure = null
            } else if (announceIfCurrent) {
                android.widget.Toast.makeText(context, context.getString(R.string.app_uptodate), android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    // On launch, whatever the session state is: the login screen included.
    LaunchedEffect(Unit) {
        runUpdateCheck()
    }

    // And again the moment a session ends, so a logout lands back on the login
    // screen with the update prompt already checked.
    LaunchedEffect(Unit) {
        var wasLoggedIn = state.loggedIn
        snapshotFlow { state.loggedIn }.collect { now ->
            if (wasLoggedIn && !now) runUpdateCheck()
            wasLoggedIn = now
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (state.booting) {
            LoadingScreen(state)
        } else if (state.loggedIn) {
            HomeScreen(
                state,
                onPlay = { play(it) },
                onCheckUpdate = { runUpdateCheck(announceIfCurrent = true) },
                updateVersion = update?.versionName,
                // Leaving is the one thing that needs asking first.
                onExit = { activity?.finish() }
            )
        } else {
            LoginScreen(
                state,
                update = update,
                onDownloadUpdate = {
                    // Straight to the download: a browser can reach it even when the old
                    // server is dead and the app cannot sign in.
                    update?.let { info ->
                        runCatching {
                            context.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(info.apkUrl)
                                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                }
            )
        }
        val playing = request
        if (playing != null) {
            key(playing.url) {
                PlayerScreen(
                    state,
                    playing,
                    onClose = { request = null },
                    onSwitch = { request = it }
                )
            }
        }
    }

    // Renewal reminder. It needs a licence answer, so no session or a failed check simply
    // means no dialog: it can never hold the app up. Once closed it stays closed until the
    // next launch, and the countdown decides whether it comes back at all.
    val daysLeft = if (state.loggedIn) state.daysLeft() else null
    if (shouldShowRenewalCard(homeSettled, request != null, daysLeft, AppState.renewalDismissed)) {
        ExpiryDialog(
            daysLeft = daysLeft ?: 0,
            expiryDate = state.expiryDateText(),
            onDismiss = { AppState.renewalDismissed = true }
        )
    }

    val available = update
    if (available != null) {
        AlertDialog(
            onDismissRequest = { if (progress < 0) update = null },
            title = { Text(context.getString(R.string.new_version_prefix, available.versionName)) },
            text = {
                Column {
                    Text(available.notes ?: context.getString(R.string.update_available_body))
                    if (progress in 0..100) {
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(context.getString(R.string.downloading_pct, progress))
                    }
                    val message = failure
                    if (message != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(message, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = progress < 0,
                    onClick = {
                        if (!Updater.canInstall(context)) {
                            failure = context.getString(R.string.install_permission)
                            Updater.openInstallPermission(context)
                        } else {
                            scope.launch {
                                progress = 0
                                failure = null
                                val file = Updater.download(context, available) { progress = it }
                                progress = -1
                                if (file == null) {
                                    failure = context.getString(R.string.download_failed)
                                } else {
                                    Updater.install(context, file)
                                }
                            }
                        }
                    }
                ) {
                    Text(if (progress >= 0) context.getString(R.string.downloading) else context.getString(R.string.download_install))
                }
            },
            dismissButton = {
                TextButton(onClick = { update = null }) { Text(context.getString(R.string.later)) }
            }
        )
    }
}

/**
 * The renewal card shows once per launch, and only on a home screen that is already up and
 * settled. While the loading screen is still up it stays away, so it can never cover the boot,
 * and while something is playing it is held back until playback stops, so it never lands on
 * top of the player.
 */
internal fun shouldShowRenewalCard(
    homeSettled: Boolean,
    playing: Boolean,
    daysLeft: Int?,
    dismissed: Boolean
): Boolean = homeSettled && !playing && daysLeft != null && daysLeft <= 7 && !dismissed
