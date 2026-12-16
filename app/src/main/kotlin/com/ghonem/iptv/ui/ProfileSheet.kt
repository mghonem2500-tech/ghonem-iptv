package com.ghonem.iptv.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.ghonem.iptv.BuildConfig
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.SavedAccount
import com.ghonem.iptv.data.Servers
import com.ghonem.iptv.dns.FastDnsVpnService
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

    LaunchedEffect(Unit) {
        state.measureConnection()
        state.consumeFastDnsFailure()
    }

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
                    Text("الحساب", color = Palette.Text, fontSize = Type.section.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "قفل",
                        color = Palette.Gold,
                        fontSize = Type.label.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(Radius.s))
                            .clickable(onClick = onClose)
                            .padding(horizontal = Space.m, vertical = Space.xs)
                    )
                }
                Spacer(Modifier.height(Space.m))

                InfoRow("اسم المستخدم", state.user ?: "—")
                InfoRow("الحالة", state.accountStatus() ?: state.status ?: "—")
                InfoRow("ينتهي", state.expiryText() ?: "مش معروف")
                InfoRow("السيرفر", Servers.byIndex(state.serverIndex).label)
                InfoRow("النسخة", BuildConfig.VERSION_NAME)

                Spacer(Modifier.height(Space.l))
                ConnectionBlock(state)
                Spacer(Modifier.height(Space.l))
                FastDnsRow(state)
                Spacer(Modifier.height(Space.l))

                Text("الحسابات المحفوظة", color = Palette.TextDim, fontSize = Type.label.sp)
                Spacer(Modifier.height(Space.s))
                if (state.accounts.isEmpty()) {
                    Text("مفيش حسابات محفوظة", color = Palette.TextFaint, fontSize = Type.caption.sp)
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
                    "إضافة حساب",
                    color = Palette.Gold,
                    fontSize = Type.label.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Radius.s))
                        .clickable(onClick = onAddAccount)
                        .padding(vertical = Space.m)
                )

                Spacer(Modifier.height(Space.s))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Radius.m))
                        .background(Palette.SurfaceHigh)
                        .clickable { confirmLogout = true }
                        .padding(vertical = Space.m),
                    contentAlignment = Alignment.Center
                ) {
                    Text("خروج من الحساب", color = Palette.Danger, fontSize = Type.label.sp)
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
            title = { Text("خروج من الحساب؟") },
            text = { Text("هترجع لشاشة الدخول، والحساب هيفضل محفوظ عشان ترجعله بسرعة.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    onClose()
                    state.logout()
                }) { Text("خروج", color = Palette.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text("إلغاء", color = Palette.Gold) }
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
            title = { Text("تحذف الحساب؟") },
            text = { Text(deleting.user + " هيتشال من الحسابات المحفوظة.") },
            confirmButton = {
                TextButton(onClick = {
                    state.deleteAccount(deleting.user)
                    pendingDelete = null
                    if (state.accounts.isEmpty()) onClose()
                }) { Text("احذف", color = Palette.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("إلغاء", color = Palette.Gold) }
            }
        )
    }
}

/**
 * DNS سريع: a DNS-only tunnel. Off by default, asks the system for consent the first
 * time, and says plainly what it cannot do.
 */
@Composable
private fun FastDnsRow(state: AppState) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            FastDnsVpnService.start(context)
            state.setFastDns(true)
        } else {
            state.setFastDns(false, "من غير إذن النظام مفيش حاجة اشتغلت، والزرار سايب مقفول.")
        }
    }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("DNS سريع", color = Palette.Text, fontSize = Type.label.sp, modifier = Modifier.weight(1f))
            Switch(
                checked = state.fastDns,
                enabled = !state.fastDnsBusy,
                onCheckedChange = { wanted ->
                    if (state.fastDnsBusy) {
                        // A start is already in flight; ignore the extra tap.
                    } else if (!wanted) {
                        FastDnsVpnService.stop(context)
                        state.setFastDns(false)
                    } else {
                        state.beginFastDnsStart()
                        val consent = try {
                            FastDnsVpnService.consentIntent(context)
                        } catch (e: Exception) {
                            null
                        }
                        if (consent == null) {
                            FastDnsVpnService.start(context)
                            state.setFastDns(true)
                        } else {
                            launcher.launch(consent)
                        }
                    }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF1A1400),
                    checkedTrackColor = Palette.Gold,
                    uncheckedThumbColor = Palette.TextDim,
                    uncheckedTrackColor = Palette.SurfaceHigh
                )
            )
        }
        Text(
            "بيساعد لما المشغل بيحجب الاسم نفسه. لو الحجب على عنوان السيرفر أو على فحص الترافيك، مش هيفرق.",
            color = Palette.TextFaint,
            fontSize = Type.caption.sp
        )
        val note = state.fastDnsNote
        if (note != null) {
            Spacer(Modifier.height(Space.xs))
            Text(note, color = Palette.Danger, fontSize = Type.caption.sp)
        }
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
    val ms = state.latencyMs
    val colour = when {
        state.latencyBusy -> Palette.TextDim
        ms == null -> Palette.Danger
        ms < 150 -> Palette.Success
        ms < 400 -> Palette.Gold
        else -> Palette.Danger
    }
    val text = when {
        state.latencyBusy -> "بجس الاتصال..."
        ms == null -> "مفيش رد من السيرفر"
        else -> ms.toString() + " مللي ثانية"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.s))
            .background(Palette.SurfaceHigh)
            .padding(horizontal = Space.m, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(colour)
        )
        Spacer(Modifier.width(Space.s))
        Column {
            Text(text, color = Palette.Text, fontSize = Type.label.sp)
            Text(
                "الاتصال: " + (state.connectionType.ifBlank { "—" }),
                color = Palette.TextDim,
                fontSize = Type.caption.sp
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            "قياس تاني",
            color = Palette.Gold,
            fontSize = Type.caption.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(Radius.s))
                .clickable(enabled = !state.latencyBusy) { state.measureConnection() }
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
            .clickable(enabled = !busy && !active, onClick = onPick)
            .padding(horizontal = Space.m, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                account.user,
                color = if (active) Palette.Gold else Palette.Text,
                fontSize = Type.label.sp
            )
            Text(
                Servers.byIndex(account.serverIndex).label + if (active) " · شغال دلوقتي" else "",
                color = Palette.TextDim,
                fontSize = Type.caption.sp
            )
        }
        Text(
            "احذف",
            color = Palette.TextFaint,
            fontSize = Type.caption.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(Radius.s))
                .clickable { onDelete() }
                .padding(horizontal = Space.s, vertical = Space.xs)
        )
    }
}
