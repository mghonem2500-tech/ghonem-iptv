package com.ghonem.iptv.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghonem.iptv.BuildConfig
import com.ghonem.iptv.R
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Servers
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.theme.Space
import com.ghonem.iptv.ui.theme.Type

/**
 * Settings: a grid of square tiles, one screen per section, and inside each section the rows
 * sit in cards with a header. Every row changes something real.
 */
@Composable
fun SettingsScreen(state: AppState, onBack: () -> Unit, initialSection: String = "") {
    var section by remember { mutableStateOf(initialSection) }
    BackHandler(enabled = section.isNotBlank()) { section = "" }
    if (section.isBlank()) {
        SettingsGrid(state = state, onOpen = { section = it }, onBack = onBack)
    } else {
        SettingsSectionScreen(state, section, onBack = { section = "" })
    }
}

private data class Tile(
    val key: String,
    val label: Int,
    val glyph: androidx.compose.ui.graphics.vector.ImageVector? = null,
    val text: String = ""
)

private val tiles = listOf(
    Tile("player", R.string.sec_player, glyph = Icons.Filled.PlayArrow),
    Tile("av", R.string.sec_av, glyph = Icons.Filled.Edit),
    Tile("account", R.string.sec_account, glyph = Icons.Filled.Person),
    Tile("language", R.string.sec_language, text = "ع / EN"),
    Tile("general", R.string.sec_general, glyph = Icons.Filled.Settings),
    Tile("parental", R.string.sec_parental, glyph = Icons.Filled.Lock)
)

@Composable
private fun SettingsGrid(state: AppState, onOpen: (String) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Palette.Bg)) {
        ScreenHeader(stringResource(R.string.settings), onBack = onBack)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            contentPadding = PaddingValues(start = Space.l, end = Space.l, bottom = Space.xl),
            horizontalArrangement = Arrangement.spacedBy(Space.m),
            verticalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            // The connection state sits at the top of settings, where he looks for it: it draws
            // immediately (neutral until the first measurement lands) and keeps itself current.
            item(key = "connection", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                ConnectionBlock(state)
            }
            items(tiles, key = { it.key }) { tile ->
                val shape = RoundedCornerShape(Radius.l)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(142.dp)
                        .shadow(14.dp, shape, clip = false, ambientColor = Palette.Violet, spotColor = Palette.Violet)
                        .clip(shape)
                        .background(Brush.verticalGradient(listOf(Color(0xFF201838), Color(0xFF120C22))))
                        .border(
                            BorderStroke(
                                1.dp,
                                Brush.linearGradient(
                                    listOf(Palette.Violet.copy(alpha = 0.75f), Palette.VioletFaint)
                                )
                            ),
                            shape
                        )
                        .tvClickable { onOpen(tile.key) }
                        .padding(Space.m),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (tile.glyph != null) {
                        Icon(tile.glyph, contentDescription = null, tint = Palette.Violet, modifier = Modifier.size(38.dp))
                    } else {
                        Text(tile.text, color = Palette.Violet, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(Space.m))
                    Text(
                        stringResource(tile.label),
                        color = Palette.Text,
                        fontSize = Type.label.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionScreen(state: AppState, section: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var version by remember { mutableStateOf(0) }
    val title = when (section) {
        "player" -> stringResource(R.string.sec_player)
        "av" -> stringResource(R.string.sec_av)
        "account" -> stringResource(R.string.sec_account)
        "language" -> stringResource(R.string.sec_language)
        "general" -> stringResource(R.string.sec_general)
        else -> stringResource(R.string.sec_parental)
    }
    Column(Modifier.fillMaxSize().background(Palette.Bg)) {
        ScreenHeader(title, onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(start = Space.l, end = Space.l, bottom = Space.xxl)
        ) {
            when (section) {
                "player" -> {
                    item {
                        SettingsCard(stringResource(R.string.group_playback), version) {
                            ValueRow(stringResource(R.string.set_aspect), aspectLabel(state)) {
                                state.setAspect((state.aspect() + 1) % 3); version++
                            }
                            Divider()
                            ValueRow(stringResource(R.string.set_buffer), bufferLabel(state)) {
                                state.setBufferLevel((state.bufferLevel() + 1) % 3); version++
                            }
                            Divider()
                            ValueRow(
                                stringResource(R.string.set_format),
                                if (state.streamFormat() == "m3u8") "M3U8" else "TS"
                            ) {
                                state.setStreamFormat(if (state.streamFormat() == "m3u8") "ts" else "m3u8"); version++
                            }
                            Divider()
                            ValueRow(
                                stringResource(R.string.set_decoder),
                                stringResource(
                                    if (state.softwareDecoder()) R.string.decoder_software else R.string.decoder_hardware
                                )
                            ) {
                                state.setSoftwareDecoder(!state.softwareDecoder()); version++
                            }
                            Divider()
                            ExternalPlayerRow(state, version) { version++ }
                        }
                    }
                    item {
                        SettingsCard(stringResource(R.string.group_behaviour), version) {
                            SwitchRow(stringResource(R.string.set_weak_mode), state.weakMode) {
                                if (state.weakMode) state.disableWeakMode() else state.enableWeakMode()
                            }
                            SwitchRow(stringResource(R.string.set_guide), state.epgOn) {
                                state.setEpgEnabled(!state.epgOn)
                            }
                            // A TV is always landscape, so the switch is only for a phone.
                            if (!LocalTv.current) {
                                SwitchRow(stringResource(R.string.set_portrait), state.portrait) {
                                    state.setPortraitMode(!state.portrait)
                                }
                            }
                            SwitchRow(stringResource(R.string.set_autoplay), state.autoplayNext()) {
                                state.setAutoplayNext(!state.autoplayNext()); version++
                            }
                            Divider()
                            SwitchRow(stringResource(R.string.set_resume), state.resumeEnabled()) {
                                state.setResumeEnabled(!state.resumeEnabled()); version++
                            }
                        }
                    }
                }
                "av" -> item {
                    SettingsCard(stringResource(R.string.sec_av), version) {
                        SwitchRow(stringResource(R.string.set_subtitles), state.subtitleOn()) {
                            state.setSubtitleOn(!state.subtitleOn()); version++
                        }
                        Divider()
                        ValueRow(stringResource(R.string.set_sub_lang), languageLabel(state.subtitleLanguage())) {
                            state.setSubtitleLanguage(nextLanguage(state.subtitleLanguage())); version++
                        }
                        Divider()
                        ValueRow(stringResource(R.string.set_sub_size), subtitleSizeLabel(state)) {
                            state.setSubtitleSize((state.subtitleSize() + 1) % 3); version++
                        }
                        Divider()
                        ValueRow(
                            stringResource(R.string.set_sub_color),
                            stringResource(if (state.subtitleColor() == 1) R.string.color_yellow else R.string.color_white)
                        ) {
                            state.setSubtitleColor(if (state.subtitleColor() == 1) 0 else 1); version++
                        }
                        Divider()
                        ValueRow(stringResource(R.string.set_audio_lang), languageLabel(state.audioLanguage())) {
                            state.setAudioLanguage(nextLanguage(state.audioLanguage())); version++
                        }
                    }
                }
                "account" -> item {
                    SettingsCard(stringResource(R.string.group_account), version) {
                        InfoRow(stringResource(R.string.username), state.user ?: "-")
                        Divider()
                        InfoRow(stringResource(R.string.profile_status), state.accountStatus() ?: "-")
                        Divider()
                        InfoRow(stringResource(R.string.set_expiry), state.expiryDateText() ?: "-")
                        Divider()
                        ValueRow(stringResource(R.string.profile_server), Servers.byIndex(state.serverIndex).label) {
                            state.switchServer((state.serverIndex + 1) % Servers.list.size)
                        }
                        Divider()
                        ValueRow(stringResource(R.string.set_renew), stringResource(R.string.renew_whatsapp)) {
                            openRenewalWhatsApp(context)
                        }
                        Divider()
                        ValueRow(stringResource(R.string.profile_logout), stringResource(R.string.profile_logout_action)) {
                            state.logout()
                        }
                    }
                }
                "language" -> item {
                    SettingsCard(stringResource(R.string.group_language), version) {
                        ChoiceRow(stringResource(R.string.lang_arabic), state.language() == "ar") {
                            state.setLanguage("ar"); (context as? Activity)?.recreate()
                        }
                        Divider()
                        ChoiceRow(stringResource(R.string.lang_english), state.language() == "en") {
                            state.setLanguage("en"); (context as? Activity)?.recreate()
                        }
                    }
                }
                "general" -> item {
                    SettingsCard(stringResource(R.string.group_app), version) {
                        ValueRow(stringResource(R.string.set_clear_cache), stringResource(R.string.clear)) {
                            state.clearCache()
                            Toast.makeText(context, context.getString(R.string.cache_cleared), Toast.LENGTH_SHORT).show()
                        }
                        Divider()
                        InfoRow(stringResource(R.string.set_about), "GhonemTv " + BuildConfig.VERSION_NAME)
                    }
                }
                else -> item {
                    SettingsCard(stringResource(R.string.group_parental), version) {
                        ParentalRows(state, version) { version++ }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, version: Int, content: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.height(Space.m))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = Space.s)) {
        Box(
            Modifier
                .width(3.dp)
                .height(16.dp)
                .background(Palette.Violet, RoundedCornerShape(Radius.s))
        )
        Spacer(Modifier.width(Space.s))
        Text(title, color = Palette.Text, fontSize = Type.body.sp, fontWeight = FontWeight.Bold)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.l))
            .background(Palette.Surface)
            .border(1.dp, Palette.VioletFaint, RoundedCornerShape(Radius.l))
    ) {
        content()
    }
    Spacer(Modifier.height(Space.m))
}

@Composable
private fun Divider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.l)
            .height(1.dp)
            .background(Palette.Stroke.copy(alpha = 0.6f))
    )
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .tvClickable(onClick = onChange)
            .padding(horizontal = Space.l, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = Palette.Text,
            fontSize = Type.label.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        Text(
            stringResource(if (checked) R.string.switch_on else R.string.switch_off),
            color = if (checked) Palette.Violet else Palette.TextFaint,
            fontSize = Type.caption.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.width(Space.s))
        Switch(
            checked = checked,
            onCheckedChange = { onChange() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Palette.Violet,
                checkedBorderColor = Palette.Violet,
                uncheckedThumbColor = Palette.TextDim,
                uncheckedTrackColor = Palette.SurfaceHigh,
                uncheckedBorderColor = Palette.Stroke
            )
        )
    }
}

@Composable
private fun ValueRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .tvClickable(onClick = onClick)
            .padding(horizontal = Space.l, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = Palette.Text,
            fontSize = Type.label.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        Text(value, color = Palette.Violet, fontSize = Type.caption.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(Space.xs))
        Text("‹", color = Palette.TextFaint, fontSize = Type.body.sp)
    }
}

@Composable
private fun InfoRow(title: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.l, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Palette.Text, fontSize = Type.label.sp, fontWeight = FontWeight.SemiBold)
            Text(value, color = Palette.TextDim, fontSize = Type.caption.sp)
        }
    }
}

@Composable
private fun ChoiceRow(title: String, selected: Boolean, onPick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .tvClickable(onClick = onPick)
            .padding(horizontal = Space.l, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = Palette.Text,
            fontSize = Type.label.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        if (selected) Text("✓", color = Palette.Violet, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

private fun aspectLabel(state: AppState): String = when (state.aspect()) {
    1 -> "16:9"
    2 -> "Zoom"
    else -> "Fit"
}

private fun bufferLabel(state: AppState): String = when (state.bufferLevel()) {
    0 -> "S"
    2 -> "L"
    else -> "M"
}

private fun subtitleSizeLabel(state: AppState): String = when (state.subtitleSize()) {
    0 -> "S"
    2 -> "L"
    else -> "M"
}

private fun languageLabel(tag: String): String = when (tag) {
    "ar" -> "العربية"
    "en" -> "English"
    else -> "Auto"
}

private fun nextLanguage(current: String): String = when (current) {
    "" -> "ar"
    "ar" -> "en"
    else -> ""
}

@Composable
private fun ExternalPlayerRow(state: AppState, version: Int, onChanged: () -> Unit) {
    val context = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    val players = remember { installedPlayers(context) }
    ValueRow(
        stringResource(R.string.set_external),
        if (state.useExternalPlayer()) {
            players.firstOrNull { it.second == state.externalPlayer() }?.first
                ?: stringResource(R.string.switch_on)
        } else {
            stringResource(R.string.switch_off)
        }
    ) {
        if (players.isEmpty()) {
            Toast.makeText(context, context.getString(R.string.no_external_players), Toast.LENGTH_SHORT).show()
        } else {
            picking = true
        }
    }
    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text(stringResource(R.string.set_external)) },
            text = {
                Column {
                    players.forEach { player ->
                        Text(
                            player.first,
                            color = Palette.Text,
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvClickable {
                                    state.setExternalPlayer(player.second)
                                    state.setUseExternalPlayer(true)
                                    picking = false
                                    onChanged()
                                }
                                .padding(Space.m)
                        )
                    }
                    Text(
                        stringResource(R.string.use_builtin),
                        color = Palette.Violet,
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvClickable {
                                state.setUseExternalPlayer(false)
                                picking = false
                                onChanged()
                            }
                            .padding(Space.m)
                    )
                }
            },
            confirmButton = {}
        )
    }
}

@Composable
private fun ParentalRows(state: AppState, version: Int, onChanged: () -> Unit) {
    var editingPin by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }
    var resetPass by remember { mutableStateOf("") }
    var resetWrong by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    SwitchRow(stringResource(R.string.set_parental_on), state.parentalOn) {
        state.setParentalEnabled(!state.parentalOn)
        onChanged()
    }
    ValueRow(
        stringResource(R.string.set_pin),
        if (!state.parentalPinSet()) stringResource(R.string.not_set) else "••••"
    ) { editingPin = true }
    if (state.parentalPinSet()) {
        ValueRow(stringResource(R.string.pin_reset), "") { resetting = true }
    }
    if (resetting) {
        AlertDialog(
            onDismissRequest = { resetting = false; resetPass = ""; resetWrong = false },
            title = { Text(stringResource(R.string.pin_reset)) },
            text = {
                Column {
                    Text(stringResource(R.string.pin_reset_body), color = Palette.TextDim, fontSize = Type.caption.sp)
                    Spacer(Modifier.height(Space.s))
                    OutlinedTextField(
                        value = resetPass,
                        onValueChange = { resetPass = it; resetWrong = false },
                        label = { Text(stringResource(R.string.password)) },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        singleLine = true
                    )
                    if (resetWrong) {
                        Spacer(Modifier.height(Space.xs))
                        Text(stringResource(R.string.pin_reset_wrong), color = Palette.TextDim, fontSize = Type.caption.sp)
                    }
                }
            },
            confirmButton = {
                Text(
                    stringResource(R.string.pin_reset_ok),
                    color = Palette.Violet,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .tvClickable {
                            if (resetPass.isNotBlank() && resetPass == state.pass) {
                                state.clearParentalLock()
                                resetting = false
                                resetPass = ""
                                resetWrong = false
                                onChanged()
                            } else {
                                resetWrong = true
                            }
                        }
                        .padding(Space.m)
                )
            },
            dismissButton = {
                Text(
                    stringResource(R.string.cancel),
                    color = Palette.TextDim,
                    modifier = Modifier.tvClickable { resetting = false; resetPass = ""; resetWrong = false }.padding(Space.m)
                )
            }
        )
    }
    if (editingPin) {
        AlertDialog(
            onDismissRequest = { editingPin = false; pin = "" },
            title = { Text(stringResource(R.string.set_pin)) },
            text = {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) pin = it },
                    label = { Text(stringResource(R.string.pin_four_digits)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
            },
            confirmButton = {
                Text(
                    stringResource(R.string.save),
                    color = Palette.Violet,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .tvClickable {
                            if (pin.length == 4) {
                                state.setParentalPin(pin)
                                state.parentalUnlocked = false
                                editingPin = false
                                pin = ""
                                onChanged()
                            }
                        }
                        .padding(Space.m)
                )
            },
            dismissButton = {
                Text(
                    stringResource(R.string.cancel),
                    color = Palette.TextDim,
                    modifier = Modifier.tvClickable { editingPin = false; pin = "" }.padding(Space.m)
                )
            }
        )
    }
    val categories = state.liveCats + state.vodCats + state.seriesCats
    if (!state.parentalPinSet()) {
        Divider()
        InfoRow(stringResource(R.string.parental_hint), stringResource(R.string.parental_hint_body))
    } else {
        categories.take(60).forEach { category ->
            val locked = state.lockedCategories().contains(category.id)
            Divider()
            SwitchRow(category.name, locked) {
                state.lockCategory(category.id, !locked)
                onChanged()
            }
        }
    }
}

private fun installedPlayers(context: android.content.Context): List<Pair<String, String>> {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse("https://example.com/x.mp4"), "video/*")
    }
    return try {
        context.packageManager.queryIntentActivities(intent, 0)
            .map { it.loadLabel(context.packageManager).toString() to it.activityInfo.packageName }
            .filter { it.second != context.packageName }
            .distinctBy { it.second }
    } catch (e: Throwable) {
        emptyList()
    }
}
