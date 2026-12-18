package com.ghonem.iptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghonem.iptv.R
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.LiveChannel
import com.ghonem.iptv.data.PlayRequest
import com.ghonem.iptv.data.Programme
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.theme.Space
import com.ghonem.iptv.ui.theme.Type
import java.util.Calendar

private fun clock(ms: Long): String {
    val cal = Calendar.getInstance()
    cal.timeInMillis = ms
    val h = cal.get(Calendar.HOUR_OF_DAY)
    val m = cal.get(Calendar.MINUTE)
    return "%02d:%02d".format(h, m)
}

/**
 * The TV guide. It only ever lists live channels, and it says plainly when the provider
 * supplies no schedule instead of showing an empty grid.
 */
@Composable
fun GuideScreen(
    state: AppState,
    channels: List<LiveChannel>,
    categoryName: String,
    onBack: () -> Unit,
    onPlay: (PlayRequest) -> Unit
) {
    var dayOffset by remember { mutableStateOf(0) }
    val dayStart = remember(dayOffset) {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_YEAR, dayOffset)
        cal.timeInMillis
    }
    val dayEnd = dayStart + 24L * 60L * 60L * 1000L
    val known = remember(state.epg, channels) {
        channels.filter { ch -> state.scheduleFor(ch).isNotEmpty() }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(categoryName + " · " + stringResource(R.string.guide_title), onBack = onBack)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.l, vertical = Space.xs),
            horizontalArrangement = Arrangement.spacedBy(Space.s)
        ) {
            DayPill(stringResource(R.string.guide_today), dayOffset == 0) { dayOffset = 0 }
            DayPill(stringResource(R.string.guide_tomorrow), dayOffset == 1) { dayOffset = 1 }
        }
        when {
            state.epgBusy -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.guide_loading), color = Palette.TextDim, fontSize = Type.body.sp)
            }
            known.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.guide_unavailable),
                    color = Palette.TextDim,
                    fontSize = Type.body.sp,
                    modifier = Modifier.padding(Space.xl)
                )
            }
            else -> LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = Space.l, end = Space.l, top = Space.s, bottom = Space.xl
                ),
                verticalArrangement = Arrangement.spacedBy(Space.m)
            ) {
                items(known, key = { "guide" + it.id }) { channel ->
                    val dayProgrammes = state.scheduleFor(channel)
                        .filter { it.stopMs > dayStart && it.startMs < dayEnd }
                    val now = dayProgrammes.firstOrNull { it.startMs <= dayStart + 1 && it.stopMs > dayStart }
                    GuideRow(
                        channel = channel,
                        programmes = dayProgrammes,
                        onPlay = {
                            onPlay(
                                PlayRequest(
                                    url = state.streamUrl("live", channel.id.toString(), ""),
                                    title = channel.name,
                                    subtitle = categoryName,
                                    kind = "live",
                                    key = "live:" + channel.id,
                                    icon = channel.icon,
                                    id = channel.id.toString(),
                                    ext = ""
                                )
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DayPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Palette.Text else Palette.TextDim,
        fontSize = Type.label.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier
            .clip(RoundedCornerShape(Radius.pill))
            .background(if (selected) Palette.Violet.copy(alpha = 0.22f) else Palette.Surface)
            .tvClickable(onClick = onClick)
            .padding(horizontal = Space.l, vertical = Space.xs)
    )
}

@Composable
private fun GuideRow(channel: LiveChannel, programmes: List<Programme>, onPlay: () -> Unit) {
    val nowMs = System.currentTimeMillis()
    val current = programmes.firstOrNull { nowMs >= it.startMs && nowMs < it.stopMs }
    val next = programmes.firstOrNull { it.startMs > nowMs }
    val upcoming = if (current == null) programmes.take(3) else listOfNotNull(current) + listOfNotNull(next).take(1)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.m))
            .background(Palette.Surface)
            .tvClickable(onClick = onPlay)
            .padding(Space.m)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                channel.name,
                color = Palette.Text,
                fontSize = Type.body.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (current != null) {
                Text(
                    clock(current.startMs) + " - " + clock(current.stopMs),
                    color = Palette.TextDim,
                    fontSize = Type.caption.sp
                )
            }
        }
        if (current != null) {
            Spacer(Modifier.height(Space.xs))
            val span = (current.stopMs - current.startMs).coerceAtLeast(1L)
            val done = ((nowMs - current.startMs).toFloat() / span).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(Radius.pill))
                    .background(Palette.SurfaceHigh)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(done)
                        .height(4.dp)
                        .clip(RoundedCornerShape(Radius.pill))
                        .background(Palette.Violet)
                )
            }
        }
        upcoming.forEachIndexed { index, programme ->
            Spacer(Modifier.height(Space.xs))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    clock(programme.startMs),
                    color = if (index == 0 && current != null) Palette.Violet else Palette.TextFaint,
                    fontSize = Type.caption.sp
                )
                Spacer(Modifier.width(Space.s))
                Text(
                    programme.title,
                    color = if (index == 0 && current != null) Palette.Text else Palette.TextDim,
                    fontSize = Type.caption.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Asks for the four-digit parental PIN. Returns true from onSubmit when it was accepted. */
@Composable
fun PinPrompt(onDismiss: () -> Unit, onSubmit: (String) -> Boolean) {
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pin_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        if (it.length <= 4 && it.all { c -> c.isDigit() }) {
                            pin = it
                            wrong = false
                        }
                    },
                    label = { Text(stringResource(R.string.pin_four_digits)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
                if (wrong) {
                    Spacer(Modifier.height(Space.xs))
                    Text(stringResource(R.string.pin_wrong), color = androidx.compose.ui.graphics.Color(0xFFE5484D), fontSize = Type.caption.sp)
                }
            }
        },
        confirmButton = {
            Text(
                stringResource(R.string.open),
                color = Palette.Violet,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .tvClickable { if (!onSubmit(pin)) wrong = true }
                    .padding(Space.m)
            )
        },
        dismissButton = {
            Text(
                stringResource(R.string.cancel),
                color = Palette.TextDim,
                modifier = Modifier.tvClickable(onClick = onDismiss).padding(Space.m)
            )
        }
    )
}

/**
 * The weak-connection offer. It is a row in the screen's own layout, not a dialog and not a
 * window of its own, so it cannot cover the player or block a control, and nothing in it can
 * leave the app stuck.
 */
@Composable
fun WeakBanner(onEnable: () -> Unit, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.l, vertical = Space.xs)
            .clip(RoundedCornerShape(Radius.m))
            .background(Palette.SurfaceHigh)
            .padding(horizontal = Space.m, vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.weak_banner_title),
            color = Palette.Text,
            fontSize = Type.label.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        Text(
            stringResource(R.string.weak_banner_action),
            color = Palette.Violet,
            fontSize = Type.label.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(Radius.s))
                .tvClickable(onClick = onEnable)
                .padding(horizontal = Space.m, vertical = Space.xs)
        )
        Text(
            "\u2715",
            color = Palette.TextDim,
            fontSize = Type.label.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(Radius.s))
                .tvClickable(onClick = onDismiss)
                .padding(horizontal = Space.s, vertical = Space.xs)
        )
    }
}
