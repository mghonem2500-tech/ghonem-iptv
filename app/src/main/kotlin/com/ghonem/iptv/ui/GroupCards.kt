package com.ghonem.iptv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghonem.iptv.R
import com.ghonem.iptv.data.LiveChannel
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.theme.Space
import com.ghonem.iptv.ui.theme.Type

/**
 * The channels inside a group, as wide cards, over the brand art.
 *
 * On a phone the name is the only thing that matters: no mark under it, no badge beside it, one
 * line across the whole card. On a wide screen there is room for the badge, so it comes back.
 */
@Composable
fun ChannelCardGrid(
    channels: List<LiveChannel>,
    lockedOf: (LiveChannel) -> Boolean,
    favOf: (LiveChannel) -> Boolean,
    onFav: (LiveChannel) -> Unit,
    onOpen: (LiveChannel) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > 900.dp
        val columns = when {
            maxWidth >= 1600.dp -> 4
            maxWidth >= 840.dp -> 3
            else -> 2
        }
        val cardHeight = if (wide) 96.dp else 64.dp
        val firstFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { firstFocus.requestFocus() } }
        Image(
            painter = painterResource(R.drawable.tv_banner),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.45f,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xE60A0A14), Color(0xF50A0A14))))
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Space.l,
                end = Space.l,
                top = Space.s,
                bottom = Space.xl
            ),
            horizontalArrangement = Arrangement.spacedBy(if (wide) Space.m else Space.s),
            verticalArrangement = Arrangement.spacedBy(if (wide) Space.m else Space.s)
        ) {
            itemsIndexed(channels, key = { _, c -> c.id }) { index, channel ->
                ChannelCard(
                    firstFocus = if (index == 0) firstFocus else null,
                    wide = wide,
                    height = cardHeight,
                    name = channel.name,
                    locked = lockedOf(channel),
                    onClick = { onOpen(channel) }
                )
            }
        }
    }
}

@Composable
private fun ChannelCard(
    firstFocus: FocusRequester?,
    wide: Boolean,
    height: androidx.compose.ui.unit.Dp,
    name: String,
    locked: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(Radius.l)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .then(if (firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xF2161E38), Color(0xF20B1024))))
            .border(1.dp, Color(0x33FFFFFF), shape)
            .tvClickable(onClick = onClick)
            .padding(horizontal = if (wide) Space.m else Space.s, vertical = Space.xs)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // On a phone the badge would take the width the name needs, so it is only on TV.
            if (wide) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Palette.Violet.copy(alpha = 0.18f))
                        .border(1.dp, Palette.Violet.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (locked) "🔒" else "▶", color = Palette.Violet, fontSize = 11.sp)
                }
                Spacer(Modifier.width(Space.m))
            }
            Text(
                text = name,
                color = Palette.Text,
                fontSize = if (wide) 17.sp else 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(Space.xs))
            Text("‹", color = Palette.TextDim, fontSize = if (wide) 20.sp else 16.sp)
        }
    }
}
