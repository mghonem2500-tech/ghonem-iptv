package com.ghonem.iptv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.ghonem.iptv.BuildConfig
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.PlayRequest
import com.ghonem.iptv.update.UpdateInfo
import com.ghonem.iptv.update.Updater

@Composable
fun Root(state: AppState) {
    var request by remember { mutableStateOf<PlayRequest?>(null) }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        state.restore()
    }

    LaunchedEffect(Unit) {
        val info = Updater.check(BuildConfig.VERSION_CODE)
        if (info != null) update = info
    }

    Box(Modifier.fillMaxSize()) {
        if (state.loggedIn) {
            HomeScreen(state, onPlay = { request = it })
        } else {
            LoginScreen(state)
        }
        val playing = request
        if (playing != null) {
            PlayerScreen(state, playing, onClose = { request = null })
        }
    }

    val available = update
    if (available != null) {
        AlertDialog(
            onDismissRequest = { update = null },
            confirmButton = {
                TextButton(onClick = {
                    Updater.openDownload(context, available.apkUrl)
                    update = null
                }) { Text("تحميل") }
            },
            dismissButton = {
                TextButton(onClick = { update = null }) { Text("بعدين") }
            },
            title = { Text("فيه نسخة جديدة " + available.versionName) },
            text = { Text(available.notes ?: "نزّل النسخة الجديدة من الرابط.") }
        )
    }
}
