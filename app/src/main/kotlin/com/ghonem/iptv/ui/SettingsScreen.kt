package com.ghonem.iptv.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
 * Settings, as a grid of square tiles: one tile per section, each opening its own screen and
 * Back returning here. Every row in here changes something real; nothing is listed that does
 * not work.
 */
@Composable
fun SettingsScreen(state: AppState, onBack: () -> Unit, initialSection: String = "") {
    var section by remember { mutableStateOf(initialSection) }
    BackHandler(enabled = section.isNotBlank()) { section = "" }
    if (section.isBlank()) {
        SettingsGrid(state, onOpen = { section = it }, onBack = onBack)
    } else {
        SettingsSectionScreen(state, section, onBack = { section = "" })
    }
}

private data class Tile(val key: String, val label: Int, val glyph: String)

private val tiles = listOf(
    Tile("player", R.string.sec_player, "▶"),
    Tile("av", R.string.sec_av, "✎"),
    Tile("account", R.string.sec_account, "◍"),
    Tile("language", R.string.sec_language, "◉"),
    Tile("general", R.string.sec_general, "⚙"),
    Tile("parental", R.string.sec_parental, "▣")
)

@Composable
private fun SettingsGrid(state: AppState, onOpen: (String) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Palette.Bg)) {
        ScreenHeader(stringResource(R.string.settings), onBack = onBack)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(140.dp),
            contentPadding = PaddingValues(Space.l),
            horizontalArrangement = Arrangement.spacedBy(Space.m),
            verticalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            items(tiles, key = { it.key }) { tile ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(RoundedCornerShape(Radius.l))
                        .background(Palette.Surface)
                        .border(1.dp, Palette.VioletFaint, RoundedCornerShape(Radius.l))
                        .tvClickable { onOpen(tile.key) }
                        .padding(Space.m),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(tile.glyph, color = Palette.Violet, fontSize = 26.sp)
                    Spacer(Modifier.height(Space.s))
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
        Column(Modifier.fillMaxSize().padding(horizontal = Space.l)) {
            LazyColumn(contentPadding = PaddingValues(vertical = Space.s)) {
                when (section) {
                    "player" -> {
                        item { CycleRow(stringResource(R.string.set_aspect), aspectLabel(state), version) {
                            state.setAspect((state.aspect() + 1) % 3); version++
                        } }
                        item { CycleRow(stringResource(R.string.set_buffer), bufferLabel(state), version) {
                            state.setBufferLevel((state.bufferLevel() + 1) % 3); version++
                        } }
                        item { CycleRow(stringResource(R.string.set_format), if (state.streamFormat() == "m3u8") "M3U8" else "TS", version) {
                            state.setStreamFormat(if (state.streamFormat() == "m3u8") "ts" else "m3u8"); version++
                        } }
                        item { CycleRow(stringResource(R.string.set_decoder), stringResource(if (state.softwareDecoder()) R.string.decoder_software else R.string.decoder_hardware), version) {
                            state.setSoftwareDecoder(!state.softwareDecoder()); version++
                        } }
                        item { ToggleRow(stringResource(R.string.set_autoplay), state.autoplayNext(), version) {
                            state.setAutoplayNext(!state.autoplayNext()); version++
                        } }
                        item { ToggleRow(stringResource(R.string.set_resume), state.resumeEnabled(), version) {
                            state.setResumeEnabled(!state.resumeEnabled()); version++
                        } }
                        item { ExternalPlayerRow(state, version) { version++ } }
                    }
                    "av" -> {
                        item { ToggleRow(stringResource(R.string.set_subtitles), state.subtitleOn(), version) {
                            state.setSubtitleOn(!state.subtitleOn()); version++
                        } }
                        item { CycleRow(stringResource(R.string.set_sub_lang), languageLabel(state.subtitleLanguage()), version) {
                            state.setSubtitleLanguage(nextLanguage(state.subtitleLanguage())); version++
                        } }
                        item { CycleRow(stringResource(R.string.set_sub_size), subtitleSizeLabel(state), version) {
                            state.setSubtitleSize((state.subtitleSize() + 1) % 3); version++
                        } }
                        item { CycleRow(stringResource(R.string.set_sub_color), stringResource(if (state.subtitleColor() == 1) R.string.color_yellow else R.string.color_white), version) {
                            state.setSubtitleColor(if (state.subtitleColor() == 1) 0 else 1); version++
                        } }
                        item { CycleRow(stringResource(R.string.set_audio_lang), languageLabel(state.audioLanguage()), version) {
                            state.setAudioLanguage(nextLanguage(state.audioLanguage())); version++
                        } }
                    }
                    "account" -> {
                        item { InfoRow(stringResource(R.string.username), state.user ?: "-") }
                        item { InfoRow(stringResource(R.string.profile_status), state.accountStatus() ?: "-") }
                        item { InfoRow(stringResource(R.string.set_expiry), state.expiryDateText() ?: "-") }
                        item { CycleRow(stringResource(R.string.profile_server), Servers.byIndex(state.serverIndex).label, version) {
                            state.switchServer((state.serverIndex + 1) % Servers.list.size)
                        } }
                        item { ActionRow(stringResource(R.string.set_renew), stringResource(R.string.renew_whatsapp)) {
                            openRenewalWhatsApp(context)
                        } }
                        item { ActionRow(stringResource(R.string.profile_logout), stringResource(R.string.profile_logout_action)) {
                            state.logout()
                        } }
                    }
                    "language" -> {
                        item { ChoiceRow(stringResource(R.string.lang_arabic), state.language() == "ar") {
                            state.setLanguage("ar"); (context as? Activity)?.recreate()
                        } }
                        item { ChoiceRow(stringResource(R.string.lang_english), state.language() == "en") {
                            state.setLanguage("en"); (context as? Activity)?.recreate()
                        } }
                    }
                    "general" -> {
                        item { ActionRow(stringResource(R.string.set_clear_cache), stringResource(R.string.clear)) {
                            state.clearCache()
                            Toast.makeText(context, context.getString(R.string.cache_cleared), Toast.LENGTH_SHORT).show()
                        } }
                        item { InfoRow(stringResource(R.string.set_about), "GhonemTv " + BuildConfig.VERSION_NAME) }
                    }
                    else -> {
                        item { ParentalRows(state, version) { version++ } }
                    }
                }
            }
        }
    }
}

private fun aspectLabel(state: AppState): String = when (state.aspect()) {
    1 -> "16:9 fill"
    2 -> "zoom"
    else -> "fit"
}

private fun bufferLabel(state: AppState): String = when (state.bufferLevel()) {
    0 -> "small"
    2 -> "large"
    else -> "normal"
}

private fun subtitleSizeLabel(state: AppState): String = when (state.subtitleSize()) {
    0 -> "small"
    2 -> "large"
    else -> "normal"
}

private fun languageLabel(tag: String): String = when (tag) {
    "ar" -> "العربية"
    "en" -> "English"
    else -> "auto"
}

private fun nextLanguage(current: String): String = when (current) {
    "" -> "ar"
    "ar" -> "en"
    else -> ""
}

@Composable
private fun RowShell(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = Space.xs)
            .clip(RoundedCornerShape(Radius.m))
            .background(Palette.Surface)
            .padding(horizontal = Space.l, vertical = Space.m)
    ) { content() }
}

@Composable
private fun InfoRow(title: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = Space.xs)
            .clip(RoundedCornerShape(Radius.m))
            .background(Palette.Surface)
            .padding(horizontal = Space.l, vertical = Space.m)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Palette.Text, fontSize = Type.label.sp, fontWeight = FontWeight.SemiBold)
            Text(value, color = Palette.TextDim, fontSize = Type.caption.sp)
        }
    }
}

@Composable
private fun ActionRow(title: String, action: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = Space.xs)
            .clip(RoundedCornerShape(Radius.m))
            .background(Palette.Surface)
            .tvClickable(onClick = onClick)
            .padding(horizontal = Space.l, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = Palette.Text, fontSize = Type.label.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(action, color = Palette.Violet, fontSize = Type.caption.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CycleRow(title: String, value: String, version: Int, onClick: () -> Unit) {
    ActionRow(title, value, onClick)
}

@Composable
private fun ToggleRow(title: String, on: Boolean, version: Int, onChange: () -> Unit) {
    ActionRow(title, stringResource(if (on) R.string.on else R.string.off), onChange)
}

@Composable
private fun ChoiceRow(title: String, selected: Boolean, onPick: () -> Unit) {
    ActionRow(title, if (selected) "✓" else "", onPick)
}

@Composable
private fun ExternalPlayerRow(state: AppState, version: Int, onChanged: () -> Unit) {
    val context = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    val players = remember { installedPlayers(context) }
    ActionRow(
        stringResource(R.string.set_external),
        if (state.useExternalPlayer()) stringResource(R.string.on) else stringResource(R.string.off)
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
                    players.forEach { (label, packageName) ->
                        Text(
                            label,
                            color = Palette.Text,
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvClickable {
                                    state.setExternalPlayer(packageName)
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
    val context = LocalContext.current
    var editingPin by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    ActionRow(
        stringResource(R.string.set_pin),
        if (state.parentalPin().isBlank()) stringResource(R.string.not_set) else "••••"
    ) { editingPin = true }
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
    if (state.parentalPin().isBlank()) {
        InfoRow(stringResource(R.string.parental_hint), stringResource(R.string.parental_hint_body))
    } else {
        categories.take(60).forEach { category ->
            val locked = state.lockedCategories().contains(category.id)
            ActionRow(
                category.name,
                stringResource(if (locked) R.string.locked else R.string.unlocked)
            ) {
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
