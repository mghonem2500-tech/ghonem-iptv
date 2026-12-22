package com.ghonem.iptv.ui

import android.view.KeyEvent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghonem.iptv.R
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Servers
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.theme.Space
import com.ghonem.iptv.ui.theme.Type

/**
 * The login screen is where he lands when the session is gone, so an available update has to
 * be visible right here: the version check runs at launch, before any session or licence
 * answer exists, and the button opens the download.
 */
@Composable
fun LoginScreen(
    state: AppState,
    update: com.ghonem.iptv.update.UpdateInfo? = null,
    onDownloadUpdate: () -> Unit = {}
) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val remote = LocalTv.current || LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val field = Modifier.fillMaxWidth().onPreviewKeyEvent { event ->
        val key = event.nativeKeyEvent
        if (key.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
        when (key.keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN -> focus.moveFocus(FocusDirection.Next)
            KeyEvent.KEYCODE_DPAD_UP -> focus.moveFocus(FocusDirection.Previous)
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                keyboard?.show()
                true
            }
            else -> false
        }
    }
    val usernameFocus = remember { FocusRequester() }
    val onTv = LocalTv.current
    androidx.compose.runtime.LaunchedEffect(onTv) {
        if (onTv) {
            androidx.compose.runtime.withFrameNanos { }
            runCatching { usernameFocus.requestFocus() }
        }
    }
    var username by remember { mutableStateOf(state.store.user().orEmpty()) }
    var password by remember { mutableStateOf(state.store.pass().orEmpty()) }
    var choosing by remember { mutableStateOf(false) }
    // He wants to read what he types: the password is visible until he hides it.
    var passVisible by remember { mutableStateOf(true) }
    // Secondary on purpose: someone without a subscription needs a way to ask for one.
    var numberShown by remember { mutableStateOf(false) }
    var usersOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    val loginContext = androidx.compose.ui.platform.LocalContext.current

    val branding: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(112.dp)
                .shadow(18.dp, RoundedCornerShape(Radius.xl))
                .clip(RoundedCornerShape(Radius.xl))
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo),
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (update != null) {
            val cardShape = RoundedCornerShape(Radius.m)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Palette.Violet.copy(alpha = 0.30f), Palette.Surface)
                        )
                    )
                    .border(1.dp, Palette.Violet.copy(alpha = 0.55f), cardShape)
                    .padding(Space.m),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.login_update_title),
                        color = Palette.Text,
                        fontSize = Type.label.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    // The version sits on its own line: joining it to the sentence with a
                    // separator mangles the order in RTL.
                    Text(
                        update.versionName,
                        color = Palette.Violet,
                        fontSize = Type.caption.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        stringResource(R.string.login_update_body),
                        color = Palette.TextDim,
                        fontSize = Type.caption.sp,
                        // Let each language lay itself out: an English sentence in an RTL
                        // row otherwise throws its full stop to the wrong end.
                        style = androidx.compose.ui.text.TextStyle(
                            textDirection = androidx.compose.ui.text.style.TextDirection.Content
                        )
                    )
                }
                Spacer(Modifier.width(Space.s))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(Radius.pill))
                        .background(Palette.Violet)
                        .tvClickable(onClick = onDownloadUpdate)
                        .padding(horizontal = Space.m, vertical = Space.s)
                ) {
                    Text(
                        stringResource(R.string.login_update_button),
                        color = Color(0xFF12081F),
                        fontSize = Type.caption.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(Space.xl))
        }
        Spacer(Modifier.height(Space.xl))
        Text("GhonemTv", color = Palette.Text, fontSize = Type.display.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(Space.xs))
        Text(
            stringResource(R.string.login_hint),
            color = Palette.TextDim,
            fontSize = Type.label.sp,
            textAlign = TextAlign.Center
        )
    }
    val form: @Composable () -> Unit = {
        if (state.accounts.isNotEmpty()) {
            // A switch between the logins already used on this phone, so an expired account and a
            // working one are one tap apart instead of a retype.
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .clip(RoundedCornerShape(Radius.pill))
                    .background(Palette.Surface)
                    .border(1.dp, Palette.Violet.copy(alpha = 0.45f), RoundedCornerShape(Radius.pill))
                    .tvClickable { usersOpen = true }
                    .padding(horizontal = Space.l),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("\u25C9", color = Palette.Violet, fontSize = 14.sp)
                Spacer(Modifier.width(Space.s))
                Text(
                    stringResource(R.string.users_switch),
                    color = Palette.Text,
                    fontSize = Type.label.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(Space.s))
                Text(state.accounts.size.toString(), color = Palette.TextDim, fontSize = Type.caption.sp)
            }
            Spacer(Modifier.height(Space.l))
        }
        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            label = { Text(stringResource(R.string.username)) },
            singleLine = true,
            shape = RoundedCornerShape(Radius.m),
            keyboardOptions = KeyboardOptions(showKeyboardOnFocus = !remote),
            modifier = field.focusRequester(usernameFocus)
        )
        Spacer(Modifier.height(Space.m))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text(stringResource(R.string.password)) },
            singleLine = true,
            shape = RoundedCornerShape(Radius.m),
            visualTransformation = if (passVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, showKeyboardOnFocus = !remote),
            trailingIcon = {
                Box(
                    modifier = Modifier
                        .padding(end = Space.xs)
                        .clip(RoundedCornerShape(Radius.s))
                        .tvClickable { passVisible = !passVisible }
                        .padding(horizontal = Space.s, vertical = Space.xs),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(if (passVisible) R.string.pass_hide else R.string.pass_show),
                        color = Palette.Violet,
                        fontSize = Type.caption.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            modifier = field
        )
        Spacer(Modifier.height(Space.xl))
        if (state.busy) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(Radius.m))
                    .background(Palette.Surface),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Palette.Violet,
                    strokeWidth = 2.dp
                )
            }
        } else {
            GoldButton(
                text = stringResource(R.string.login_button),
                enabled = username.isNotBlank() && password.isNotBlank(),
                onClick = { state.login(username.trim(), password, "") }
            )
        }
        // Secondary on purpose: it must never compete with the login button above it.
        Spacer(Modifier.height(Space.m))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(Radius.s))
                .tvClickable {
                    val prefill = loginContext.getString(R.string.login_whatsapp_text)
                    val opened = openWhatsApp(loginContext, com.ghonem.iptv.data.Messages.RENEW_PHONE, prefill)
                    if (!opened) numberShown = true
                }
                .padding(horizontal = Space.m, vertical = Space.s)
        ) {
            Text(
                stringResource(R.string.login_whatsapp),
                color = Palette.TextDim,
                fontSize = Type.caption.sp,
                textAlign = TextAlign.Center
            )
        }
        val message = state.error
        if (message != null) {
            Spacer(Modifier.height(Space.l))
            Text(
                message,
                color = Palette.Danger,
                fontSize = Type.caption.sp,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(Space.xl))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(Radius.s))
                .tvClickable(enabled = !state.busy) { choosing = true }
                .padding(horizontal = Space.m, vertical = Space.s),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.server_prefix, Servers.byIndex(state.serverIndex).label),
                color = Palette.TextDim,
                fontSize = Type.label.sp
            )
            Spacer(Modifier.size(Space.s))
            Text(stringResource(R.string.change), color = Palette.Violet, fontSize = Type.label.sp)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        // A landscape phone has the width for two columns and not the height for one long one:
        // the branding goes beside the form, so the fields and the button are never pushed past
        // the bottom edge. Portrait and a TV keep the single centred column they always had.
        if (!onTv && maxWidth > maxHeight) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Space.xl, vertical = Space.l),
                    horizontalArrangement = Arrangement.spacedBy(Space.xxl),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) { branding() }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) { form() }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .padding(Space.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                branding()
                Spacer(Modifier.height(Space.xxl))
                form()
            }
        }
    }

    if (numberShown) {
            AlertDialog(
                onDismissRequest = { numberShown = false },
                confirmButton = {
                    TextButton(onClick = {
                        val clipboard = loginContext.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                            as? android.content.ClipboardManager
                        clipboard?.setPrimaryClip(
                            android.content.ClipData.newPlainText("whatsapp", "+" + com.ghonem.iptv.data.Messages.RENEW_PHONE)
                        )
                        android.widget.Toast.makeText(
                            loginContext,
                            loginContext.getString(R.string.login_whatsapp_copied),
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                        numberShown = false
                    }) { Text(stringResource(R.string.login_whatsapp_copy), color = Palette.Violet) }
                },
                dismissButton = {
                    TextButton(onClick = { numberShown = false }) {
                        Text(stringResource(R.string.cancel), color = Palette.TextDim)
                    }
                },
                title = { Text(stringResource(R.string.whatsapp_missing), color = Palette.Text) },
                text = {
                    Text(
                        stringResource(R.string.login_whatsapp_number, "+" + com.ghonem.iptv.data.Messages.RENEW_PHONE),
                        color = Palette.TextDim
                    )
                },
                containerColor = Palette.Surface
            )
        }

    if (usersOpen) {
        AlertDialog(
            onDismissRequest = { usersOpen = false; confirmDelete = null },
            containerColor = Palette.Surface,
            shape = RoundedCornerShape(Radius.l),
            title = {
                Text(
                    stringResource(R.string.users_title),
                    color = Palette.Text,
                    fontSize = Type.section.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            confirmButton = {
                TextButton(onClick = { usersOpen = false; confirmDelete = null }) {
                    Text(stringResource(R.string.lock), color = Palette.Violet)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    // Adding a new one is just typing it: close the list and clear the fields.
                    usersOpen = false
                    confirmDelete = null
                    username = ""
                    password = ""
                }) {
                    Text(stringResource(R.string.users_add), color = Palette.Violet)
                }
            },
            text = {
                Column {
                    if (state.accounts.isEmpty()) {
                        Text(stringResource(R.string.users_empty), color = Palette.TextDim, fontSize = Type.label.sp)
                    }
                    state.accounts.forEach { account ->
                        val current = account.user == state.user
                        val armed = confirmDelete == account.user
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(Radius.s))
                                .tvClickable {
                                    if (!armed) {
                                        usersOpen = false
                                        confirmDelete = null
                                        state.switchToAccount(account)
                                    }
                                }
                                .padding(vertical = Space.s, horizontal = Space.s),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        account.user,
                                        color = if (current) Palette.Violet else Palette.Text,
                                        fontSize = Type.body.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (current) {
                                        Spacer(Modifier.width(Space.s))
                                        Text(
                                            stringResource(R.string.users_current),
                                            color = Palette.Violet,
                                            fontSize = Type.caption.sp
                                        )
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    // The server by its label only: no address, host or port.
                                    Text(
                                        Servers.byIndex(account.serverIndex).label,
                                        color = Palette.TextDim,
                                        fontSize = Type.caption.sp
                                    )
                                    Spacer(Modifier.width(Space.s))
                                    val accountState = state.accountState(account)
                                    Text(
                                        stringResource(
                                            when (accountState) {
                                                com.ghonem.iptv.data.AccountState.WORKING -> R.string.state_working
                                                com.ghonem.iptv.data.AccountState.EXPIRED -> R.string.state_expired
                                                else -> R.string.state_unknown
                                            }
                                        ),
                                        color = when (accountState) {
                                            com.ghonem.iptv.data.AccountState.WORKING -> Palette.Success
                                            com.ghonem.iptv.data.AccountState.EXPIRED -> Palette.Danger
                                            else -> Palette.TextFaint
                                        },
                                        fontSize = Type.caption.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                stringResource(if (armed) R.string.users_delete_confirm else R.string.users_delete),
                                color = if (armed) Palette.Danger else Palette.TextDim,
                                fontSize = Type.caption.sp,
                                fontWeight = if (armed) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(Radius.s))
                                    .tvClickable {
                                        if (armed) {
                                            confirmDelete = null
                                            state.deleteAccount(account.user)
                                        } else {
                                            confirmDelete = account.user
                                        }
                                    }
                                    .padding(horizontal = Space.s, vertical = Space.xs)
                            )
                        }
                    }
                }
            }
        )
    }
    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            containerColor = Palette.Surface,
            titleContentColor = Palette.Text,
            textContentColor = Palette.Text,
            shape = RoundedCornerShape(Radius.l),
            confirmButton = {
                TextButton(onClick = { choosing = false }) {
                    Text(stringResource(R.string.lock), color = Palette.Violet)
                }
            },
            title = { Text(stringResource(R.string.choose_server), fontSize = Type.section.sp) },
            text = {
                Column {
                    Servers.list.forEachIndexed { index, server ->
                        val current = index == state.serverIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(Radius.s))
                                .tvClickable {
                                    state.chooseServer(index)
                                    choosing = false
                                }
                                .padding(vertical = Space.m, horizontal = Space.s),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                server.label,
                                color = if (current) Palette.Violet else Palette.Text,
                                fontSize = Type.body.sp
                            )
                            Spacer(Modifier.weight(1f))
                            if (current) Text("✓", color = Palette.Violet, fontSize = Type.body.sp)
                        }
                    }
                }
            }
        )
    }
}
