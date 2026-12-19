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
import com.ghonem.iptv.ui.theme.Gold
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.theme.Space
import com.ghonem.iptv.ui.theme.Type

/**
 * The channels inside a group, as wide cards two to a row, over the brand art.
 * This is the list inside one group only; the groups themselves keep their own look.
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
        // Two cards on a phone, more on a TV: a fixed two would stretch each card across half a
        // 4K screen, which reads as a banner rather than a card.
        val columns = maxOf(2, (maxWidth / 430.dp).toInt())
        val cardHeight = if (maxWidth > 900.dp) 122.dp else 104.dp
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
            contentPadding = PaddingValues(start = Space.l, end = Space.l, top = Space.s, bottom = Space.xl),
            horizontalArrangement = Arrangement.spacedBy(Space.m),
            verticalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            itemsIndexed(channels, key = { _, c -> c.id }) { index, channel ->
                ChannelCard(
                    firstFocus = if (index == 0) firstFocus else null,
                    height = cardHeight,
                    name = channel.name,
                    number = channel.id.toString(),
                    locked = lockedOf(channel),
                    fav = favOf(channel),
                    onFav = { onFav(channel) },
                    onClick = { onOpen(channel) }
                )
            }
        }
    }
}

/** One channel: play badge, name, a small mark, the number, a chevron, and the favourite star. */
@Composable
private fun ChannelCard(
    firstFocus: FocusRequester?,
    height: androidx.compose.ui.unit.Dp,
    name: String,
    number: String,
    locked: Boolean,
    fav: Boolean,
    onFav: () -> Unit,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(Radius.l)
    val sporty = name.contains("beIN", true) || name.contains("SS", true) ||
        name.contains("رياض", true) || name.contains("sport", true)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .then(if (firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xF2161E38), Color(0xF20B1024))))
            .border(1.dp, Color(0x33FFFFFF), shape)
            .tvClickable(onClick = onClick)
            .padding(horizontal = Space.m, vertical = Space.m)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Right edge in Arabic: the play badge, or a lock when the channel is locked.
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Palette.Violet.copy(alpha = 0.18f))
                    .border(1.dp, Palette.Violet.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(if (locked) "🔒" else "▶", color = Palette.Violet, fontSize = 13.sp)
            }
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    color = Palette.Text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (sporty) {
                    Spacer(Modifier.height(2.dp))
                    Text("⚽", color = Gold, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.width(Space.s))
            Text(
                text = number,
                color = Palette.TextFaint,
                fontSize = Type.caption.sp
            )
            Spacer(Modifier.width(Space.s))
            Text("‹", color = Palette.TextDim, fontSize = 22.sp)
        }
    }
}
