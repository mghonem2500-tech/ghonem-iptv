package com.ghonem.iptv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ghonem.iptv.R
import com.ghonem.iptv.ui.theme.Gold
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.theme.Space

/**
 * The sections window: a long press on OK anywhere on the home screen brings the sections to
 * the middle of the screen, so changing section never means scrolling to the bottom of a list.
 * Same glass, gold hairline and violet glow as the rest of the app.
 */
@Composable
fun SectionsWindow(
    selected: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            SectionsCard(selected = selected, onSelect = onSelect)
        }
    }
}

/** The window's body on its own, so a render test can draw it without a dialog window. */
@Composable
fun SectionsCard(selected: Int, onSelect: (Int) -> Unit) {
        val shape = RoundedCornerShape(Radius.xl)
        val firstFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { firstFocus.requestFocus() } }
        run {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth(0.78f)
                    .shadow(30.dp, shape, clip = false, ambientColor = Palette.Violet, spotColor = Palette.Violet)
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(Color(0xF01B1430), Color(0xFA0A0814))))
                    .border(
                        1.dp,
                        Brush.verticalGradient(listOf(Gold.copy(alpha = 0.65f), Palette.Violet.copy(alpha = 0.4f))),
                        shape
                    )
                    .padding(horizontal = Space.l, vertical = Space.l)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .width(4.dp)
                            .height(22.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Brush.verticalGradient(listOf(Gold, Palette.Violet)))
                    )
                    Spacer(Modifier.width(Space.s))
                    Text(
                        text = stringResource(R.string.sections_title),
                        color = Palette.Text,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(Space.m))
                navItems.forEachIndexed { index, item ->
                    val active = index == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(Radius.m))
                            .background(if (active) item.accent.copy(alpha = 0.16f) else Color.Transparent)
                            .then(if (index == selected) Modifier.focusRequester(firstFocus) else Modifier)
                            .tvClickable { onSelect(index) }
                            .padding(horizontal = Space.m, vertical = Space.s),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(Radius.s))
                                .background(item.accent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (item.art != 0) {
                                Image(
                                    painter = painterResource(item.art),
                                    contentDescription = null,
                                    modifier = Modifier.size(30.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = item.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(Space.m))
                        Text(
                            text = stringResource(item.titleRes),
                            color = if (active) Palette.Text else Palette.TextDim,
                            fontSize = 16.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
}

/**
 * Leaving the app asks first. One question, two answers, and the answer that keeps him in the
 * app is the one that has focus, so a stray OK does not close it.
 */
@Composable
fun ExitConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val shape = RoundedCornerShape(Radius.xl)
        val stayFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { stayFocus.requestFocus() } }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth(0.74f)
                    .shadow(30.dp, shape, clip = false, ambientColor = Palette.Violet, spotColor = Palette.Violet)
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(Color(0xF01B1430), Color(0xFA0A0814))))
                    .border(
                        1.dp,
                        Brush.verticalGradient(listOf(Gold.copy(alpha = 0.65f), Palette.Violet.copy(alpha = 0.4f))),
                        shape
                    )
                    .padding(horizontal = Space.l, vertical = Space.l),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.exit_title),
                    color = Palette.Text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(Space.s))
                Text(
                    text = stringResource(R.string.exit_body),
                    color = Palette.TextDim,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(Space.l))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.m)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(Radius.m))
                            .background(Brush.verticalGradient(listOf(Palette.VioletSoft, Palette.VioletDeep)))
                            .tvClickable { onDismiss() }
                            .padding(vertical = Space.m),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.exit_stay),
                            color = Color(0xFF12081F),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(stayFocus)
                            .clip(RoundedCornerShape(Radius.m))
                            .border(1.dp, Palette.Stroke, RoundedCornerShape(Radius.m))
                            .tvClickable { onConfirm() }
                            .padding(vertical = Space.m),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.exit_confirm),
                            color = Palette.Text,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}
