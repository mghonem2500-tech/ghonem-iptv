package com.ghonem.iptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.ghonem.iptv.BuildConfig
import com.ghonem.iptv.R
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.SavedAccount
import com.ghonem.iptv.data.Servers
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.theme.Space
import com.ghonem.iptv.ui.theme.Type

/**
 * The account screen: who is signed in, what the panel says about the subscription,
 * how the connection to the active server looks right now, and the other saved accounts.
 * Nothing here ever prints a host, a port or a path.
 */
@Composable
fun ProfileSheet(state: AppState, onClose: () -> Unit, onAddAccount: () -> Unit) {
    var confirmLogout by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<SavedAccount?>(null) }

    LaunchedEffect(Unit) { state.measureConnection() }

    Dialog(onDismissRequest = onClose) {
        Surface(
            shape = RoundedCornerShape(Radius.l),
            color = Palette.Surface,
            contentColor = Palette.Text
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(Space.l)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.profile_account), color = Palette.Text, fontSize = Type.section.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text(
                        stringResource(R.string.lock),
                        color = Palette.Violet,
                        fontSize = Type.label.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(Radius.s))
                            .tvClickable(onClick = onClose)
                            .padding(horizontal = Space.m, vertical = Space.xs)
                    )
                }
                Spacer(Modifier.height(Space.m))

                InfoRow(stringResource(R.string.username), state.user ?: "—")
                InfoRow(stringResource(R.string.profile_status), state.accountStatus() ?: state.status ?: "—")
                InfoRow(stringResource(R.string.profile_expires), state.expiryText() ?: stringResource(R.string.profile_unknown))
                InfoRow(stringResource(R.string.profile_server), Servers.byIndex(state.serverIndex).label)
                InfoRow(stringResource(R.string.profile_version), BuildConfig.VERSION_NAME)

                Spacer(Modifier.height(Space.l))
                ConnectionBlock(state)
                Spacer(Modifier.height(Space.l))

                Text(stringResource(R.string.profile_saved_accounts), color = Palette.TextDim, fontSize = Type.label.sp)
                Spacer(Modifier.height(Space.s))
                if (state.accounts.isEmpty()) {
                    Text(stringResource(R.string.profile_no_accounts), color = Palette.TextFaint, fontSize = Type.caption.sp)
                } else {
                    state.accounts.forEach { account ->
                        AccountRow(
                            account = account,
                            active = account.user == state.user,
                            busy = state.busy,
                            onPick = {
                                state.switchToAccount(account)
                                onClose()
                            },
                            onDelete = { pendingDelete = account }
                        )
                        Spacer(Modifier.height(Space.s))
                    }
                }
                Text(
                    stringResource(R.string.profile_add_account),
                    color = Palette.Violet,
                    fontSize = Type.label.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Radius.s))
                        .tvClickable(onClick = onAddAccount)
                        .padding(vertical = Space.m)
                )

                Spacer(Modifier.height(Space.s))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Radius.m))
                        .background(Palette.SurfaceHigh)
                        .tvClickable { confirmLogout = true }
                        .padding(vertical = Space.m),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.profile_logout), color = Palette.Danger, fontSize = Type.label.sp)
                }
            }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            containerColor = Palette.Surface,
            titleContentColor = Palette.Text,
            textContentColor = Palette.Text,
            title = { Text(stringResource(R.string.profile_logout_title)) },
            text = { Text(stringResource(R.string.profile_logout_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    onClose()
                    state.logout()
                }) { Text(stringResource(R.string.profile_logout_action), color = Palette.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text(stringResource(R.string.cancel), color = Palette.Violet) }
            }
        )
    }

    val deleting = pendingDelete
    if (deleting != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = Palette.Surface,
            titleContentColor = Palette.Text,
            textContentColor = Palette.Text,
            title = { Text(stringResource(R.string.profile_delete_title)) },
            text = { Text(deleting.user + stringResource(R.string.profile_account_removed)) },
            confirmButton = {
                TextButton(onClick = {
                    state.deleteAccount(deleting.user)
                    pendingDelete = null
                    if (state.accounts.isEmpty()) onClose()
                }) { Text(stringResource(R.string.delete), color = Palette.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.cancel), color = Palette.Violet) }
            }
        )
    }
}

/**
 * Wifi, drawn rather than imported: three arcs and a dot, lit from the centre out, so the shape
 * says strong, medium or weak and the colour says the same thing again.
 */
@Composable
private fun WifiGlyph(colour: androidx.compose.ui.graphics.Color, bars: Int, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val w = size.width
        val cx = w / 2f
        val bottom = size.height * 0.86f
        val radii = listOf(w * 0.46f, w * 0.31f, w * 0.16f)
        radii.forEachIndexed { index, r ->
            val lit = (radii.size - index) <= bars
            drawArc(
                color = if (lit) colour else colour.copy(alpha = 0.22f),
                startAngle = 215f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(cx - r, bottom - r),
                size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = w * 0.10f,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            )
        }
        drawCircle(colour, radius = w * 0.075f, center = androidx.compose.ui.geometry.Offset(cx, bottom))
    }
}

@Composable
private fun InfoRow(label: String, value: String) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Palette.TextDim, fontSize = Type.caption.sp, modifier = Modifier.width(96.dp))
        Text(value, color = Palette.Text, fontSize = Type.label.sp)
    }
}

@Composable
private fun ConnectionBlock(state: AppState) {
    // No tap needed: the check runs by itself while this sheet is open, so the icon and the
    // label always show the current state. It stops the moment the sheet closes.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        state.measureConnection()
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            state.measureConnection()
        }
    }
    val ms = state.latencyMs
    val colour = when {
        state.latencyBusy -> Palette.TextDim
        ms == null -> Palette.Danger
        ms < 150 -> Palette.Success
        ms < 400 -> Palette.Violet
        else -> Palette.Danger
    }
    val text = when {
        state.latencyBusy -> stringResource(R.string.profile_pinging)
        ms == null -> stringResource(R.string.profile_no_reply)
        else -> ms.toString() + stringResource(R.string.profile_ms)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.s))
            .background(Palette.SurfaceHigh)
            .padding(horizontal = Space.m, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // A wifi icon drawn in code, coloured and filled by what the measurement actually said:
        // three lit arcs for strong, two for medium, one for weak, none for no reply.
        val bars = when {
            state.latencyBusy -> 0
            ms == null -> 0
            ms < 150 -> 3
            ms < 400 -> 2
            else -> 1
        }
        WifiGlyph(colour = colour, bars = bars, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(Space.s))
        Column {
            Text(text, color = Palette.Text, fontSize = Type.label.sp)
            Text(
                stringResource(R.string.connection_label, state.connectionType.ifBlank { "—" }),
                color = Palette.TextDim,
                fontSize = Type.caption.sp
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            stringResource(R.string.profile_measure_again),
            color = Palette.Violet,
            fontSize = Type.caption.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(Radius.s))
                .tvClickable(enabled = !state.latencyBusy) { state.measureConnection() }
                .padding(horizontal = Space.s, vertical = Space.xs)
        )
    }
}

@Composable
private fun AccountRow(
    account: SavedAccount,
    active: Boolean,
    busy: Boolean,
    onPick: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.s))
            .background(if (active) Palette.SurfaceHigh else Color.Transparent)
            .tvClickable(enabled = !busy && !active, onClick = onPick)
            .padding(horizontal = Space.m, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                account.user,
                color = if (active) Palette.Violet else Palette.Text,
                fontSize = Type.label.sp
            )
            Text(
                Servers.byIndex(account.serverIndex).label + if (active) stringResource(R.string.profile_online) else "",
                color = Palette.TextDim,
                fontSize = Type.caption.sp
            )
        }
        Text(
            stringResource(R.string.delete),
            color = Palette.TextFaint,
            fontSize = Type.caption.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(Radius.s))
                .tvClickable { onDelete() }
                .padding(horizontal = Space.s, vertical = Space.xs)
        )
    }
}
