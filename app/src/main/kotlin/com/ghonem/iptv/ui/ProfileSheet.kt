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
import androidx.compose.ui.text.style.TextOverflow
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
                ServerSwitchRow(state)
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
internal fun ConnectionBlock(state: AppState, autoCheck: Boolean = true) {
    // No tap needed: the check runs by itself whenever this row is on screen, so the word, the
    // icon and the number always show the current state. It stops when the row leaves.
    if (autoCheck) {
        androidx.compose.runtime.LaunchedEffect(Unit) {
            state.measureConnection()
            while (true) {
                kotlinx.coroutines.delay(60_000L)
                state.measureConnection()
            }
        }
    }
    val ms = state.latencyMs
    val offline = state.connectionType.isBlank()
    // One verdict drives the word, the colour and how many arcs of the icon are lit, so a glance
    // answers "is my connection good" before he reads the number.
    val (word, colour, bars) = when {
        state.latencyBusy -> Triple(stringResource(R.string.conn_checking), Palette.TextDim, 0)
        offline -> Triple(stringResource(R.string.conn_offline), Palette.Danger, 0)
        ms == null -> Triple(stringResource(R.string.conn_not_checked), Palette.TextDim, 0)
        ms < 150 -> Triple(stringResource(R.string.conn_strong), Palette.Success, 3)
        ms < 400 -> Triple(stringResource(R.string.conn_medium), Palette.Amber, 2)
        else -> Triple(stringResource(R.string.conn_weak), Palette.Danger, 1)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.s))
            .background(Palette.SurfaceHigh)
            .padding(horizontal = Space.m, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WifiGlyph(colour = colour, bars = bars, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
            Text(word, color = colour, fontSize = Type.section.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            val detail = when {
                state.latencyBusy -> stringResource(R.string.profile_pinging)
                offline -> stringResource(R.string.conn_offline_detail)
                ms == null -> stringResource(R.string.conn_not_checked_detail)
                else -> ms.toString() + stringResource(R.string.profile_ms)
            }
            Text(
                detail + "  •  " + stringResource(R.string.connection_label, state.connectionType.ifBlank { "—" }),
                color = Palette.TextDim,
                fontSize = Type.caption.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(Space.s))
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

/**
 * One control, one tap: it shows which server is active and tapping it flips to the other one.
 * The switch itself is the same switchServer call the pills used, so the «جاري تبديل السيرفر»
 * card behaves exactly as before.
 */
@Composable
internal fun ServerSwitchRow(state: AppState) {
    val active = state.serverIndex.coerceIn(0, Servers.list.lastIndex)
    val other = if (active == 0) 1 else 0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.s))
            .background(Palette.SurfaceHigh)
            .tvClickable(enabled = !state.busy) { state.switchServer(other) }
            .padding(horizontal = Space.m, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.profile_server),
            color = Palette.TextDim,
            fontSize = Type.caption.sp
        )
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
            Text(
                Servers.byIndex(active).label,
                color = Palette.Violet,
                fontSize = Type.section.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                stringResource(R.string.server_tap_to_switch, Servers.byIndex(other).label),
                color = Palette.TextDim,
                fontSize = Type.caption.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(Space.s))
        SwitchTrack(activeIsSecond = active != 0)
    }
}

/** The visual switch: two stops, the lit one on the side of the active server. */
@Composable
private fun SwitchTrack(activeIsSecond: Boolean) {
    Box(
        modifier = Modifier
            .size(width = 46.dp, height = 26.dp)
            .clip(RoundedCornerShape(Radius.pill))
            .background(Palette.Violet.copy(alpha = 0.28f)),
        contentAlignment = if (activeIsSecond) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            Modifier
                .padding(3.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(Palette.Violet)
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
