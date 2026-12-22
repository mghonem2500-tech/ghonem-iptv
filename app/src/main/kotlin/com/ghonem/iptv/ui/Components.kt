package com.ghonem.iptv.ui

import com.ghonem.iptv.R
import androidx.compose.foundation.border
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.theme.Space
import com.ghonem.iptv.ui.theme.Type

/**
 * The server pill. Glass: a translucent pane, a bright hairline along the top, a soft violet
 * bloom behind it. The chosen one is filled with the violet gradient instead.
 */
@Composable
fun Pill(
    text: String,
    selected: Boolean,
    enabled: Boolean = true,
    compact: Boolean = false,
    dense: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(Radius.pill)
    val foreground = if (selected) Color(0xFF12081F) else Palette.Text
    Box(
        modifier = Modifier
            .clip(shape)
            .then(
                if (selected) {
                    Modifier.background(
                        Brush.verticalGradient(listOf(Palette.VioletSoft, Palette.VioletDeep))
                    )
                } else {
                    Modifier
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xCC1B1530), Color(0xE0100C1E))
                            )
                        )
                        .border(
                            1.dp,
                            Brush.verticalGradient(
                                listOf(Color(0x44FFFFFF), Color(0x11FFFFFF))
                            ),
                            shape
                        )
                }
            )
            .alpha(if (enabled) 1f else 0.45f)
            .tvClickable(enabled = enabled, onClick = onClick)
            // Compact pills are for the top bar, where the row has to hold the logo, the pills,
            // the avatar and three round buttons without clipping anything.
            .padding(
                horizontal = if (dense) 4.dp else if (compact) 6.dp else Space.l,
                vertical = if (dense) 2.dp else if (compact) 3.dp else Space.s
            )
    ) {
        Text(
            text,
            color = foreground,
            fontSize = if (dense) 10.sp else if (compact) Type.caption.sp else Type.label.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

/** Round back button with a real 48dp touch target. */
@Composable
fun ScreenHeader(
    title: String,
    onBack: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    // A screen that is already padded by the system insets (home does that once for the whole
    // column) must not pad for the status bar a second time: that was the dead band.
    topInset: Boolean = true,
    compact: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (topInset) Modifier.windowInsetsPadding(WindowInsets.statusBars) else Modifier)
            .padding(
                start = Space.l,
                end = Space.l,
                top = if (compact) 0.dp else Space.s,
                bottom = if (compact) Space.xs else Space.m
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Palette.SurfaceHigh)
                    .tvClickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = Palette.Text, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(Space.m))
        }
        Text(
            title,
            color = Palette.Text,
            fontSize = Type.section.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}

@Composable
fun SectionTitle(text: String, trailing: @Composable (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.l, vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Palette.Violet)
        )
        Spacer(Modifier.width(Space.s))
        Text(text, color = Palette.Text, fontSize = Type.section.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** Two tones derived from the category name, so every tile is its own colour. */
private fun tileColours(name: String): List<Color> {
    val hue = (kotlin.math.abs(name.hashCode()) % 360).toFloat()
    return listOf(
        Color.hsl(hue, 0.32f, 0.24f),
        Color.hsl((hue + 26f) % 360f, 0.45f, 0.13f)
    )
}

/**
 * Category tile: a gradient panel with a big monogram watermark, the name, and a
 * gold chevron. Used when the panel gives us no artwork for the category.
 */
@Composable
fun CategoryCard(name: String, onClick: () -> Unit) {
    val colours = remember(name) { tileColours(name) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .shadow(8.dp, RoundedCornerShape(Radius.m))
            .clip(RoundedCornerShape(Radius.m))
            .background(Brush.linearGradient(colours))
            .tvClickable(onClick = onClick)
    ) {
        Text(
            name.take(1),
            color = Color.White.copy(alpha = 0.10f),
            fontSize = 76.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = Space.s)
        )
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = Space.l),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                name,
                color = Palette.Text,
                fontSize = Type.body.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(Space.xs))
            Box(
                modifier = Modifier
                    .height(2.dp)
                    .width(22.dp)
                    .background(Palette.Violet)
            )
        }
        Text(
            "‹",
            color = Palette.Violet,
            fontSize = 22.sp,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = Space.m)
        )
    }
}

/** Placeholder grid shown while a catalogue is loading, so the screen is never blank. */
@Composable
fun SkeletonGrid(count: Int = 6) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Space.l, end = Space.l, top = Space.s, bottom = Space.xl),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
        verticalArrangement = Arrangement.spacedBy(Space.m)
    ) {
        items(count) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .clip(RoundedCornerShape(Radius.m))
                    .background(Palette.Surface)
            )
        }
    }
}

/**
 * Hero panel used when a film or series has no artwork: a gold-tinted gradient,
 * the title and a large monogram, so the screen still looks designed.
 */
@Composable
fun HeroFallback(
    title: String,
    rating: String?,
    category: String? = null,
    height: Int = 200,
    // A detail screen draws its own title and rating over this, so the fallback there must not
    // draw them a second time underneath: that produced two overlapping titles on one hero.
    showText: Boolean = true
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height.dp)
            .clip(RoundedCornerShape(Radius.l))
            .background(
                Brush.linearGradient(
                    listOf(Palette.VioletDeep.copy(alpha = 0.55f), Palette.Surface, Palette.Bg)
                )
            )
    ) {
        Text(
            title.take(1),
            color = Color.White.copy(alpha = 0.08f),
            fontSize = 150.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = Space.m)
        )
        if (showText) Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(Space.l)
        ) {
            Text(
                title,
                color = Palette.Text,
                fontSize = Type.title.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(Space.xs))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!rating.isNullOrBlank()) {
                    Text("★ " + rating, color = Palette.Violet, fontSize = Type.label.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(Space.m))
                }
                if (!category.isNullOrBlank()) {
                    Text(category, color = Palette.TextDim, fontSize = Type.caption.sp, maxLines = 1)
                }
            }
        }
    }
}

/** The one primary action in the app: a gold gradient button. */
@Composable
fun GoldButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(Radius.m))
            .background(
                if (enabled) {
                    Brush.horizontalGradient(listOf(Palette.Violet, Palette.VioletDeep))
                } else {
                    Brush.horizontalGradient(listOf(Palette.SurfaceHigh, Palette.Surface))
                }
            )
            .tvClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (enabled) Color(0xFF12081F) else Palette.TextFaint,
            fontSize = Type.body.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ChannelRow(
    name: String,
    icon: String?,
    onClick: () -> Unit,
    trailing: String? = null,
    fav: Boolean = false,
    onFav: (() -> Unit)? = null,
    locked: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvClickable(onClick = onClick)
            .padding(horizontal = Space.l, vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(Radius.s))
                .background(Palette.SurfaceHigh),
            contentAlignment = Alignment.Center
        ) {
            if (!icon.isNullOrBlank()) {
                AsyncImage(
                    model = icon,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(Radius.s))
                )
            } else {
                Text(name.take(1), color = Palette.Violet, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(Space.m))
        if (locked) {
            Text("\uD83D\uDD12", fontSize = 14.sp, modifier = Modifier.padding(end = Space.s))
        }
        Column(Modifier.weight(1f)) {
            Text(
                name,
                color = Palette.Text,
                fontSize = Type.body.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!trailing.isNullOrBlank()) {
                Text(trailing, color = Palette.TextDim, fontSize = Type.caption.sp, maxLines = 1)
            }
        }
        if (onFav != null) {
            Text(
                if (fav) "★" else "☆",
                color = if (fav) Palette.Violet else Palette.TextFaint,
                fontSize = 18.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .tvClickable(onClick = onFav)
                    .padding(Space.s)
            )
        }
    }
}

/**
 * Poster card: 2:3 artwork, rounded corners, a soft bottom gradient so the title
 * stays readable over any poster, and a gold star for favourites.
 */
@Composable
fun PosterCard(
    title: String,
    icon: String?,
    subtitle: String?,
    onClick: () -> Unit,
    fav: Boolean = false,
    onFav: (() -> Unit)? = null,
    progress: Float = 0f
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(Radius.m))
            .clip(RoundedCornerShape(Radius.m))
            .background(Palette.Surface)
            .tvClickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .background(Palette.SurfaceHigh)
        ) {
            if (!icon.isNullOrBlank()) {
                AsyncImage(
                    model = icon,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(title.take(1), color = Palette.Violet, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xE607060C))
                        )
                    )
            )
            Text(
                title,
                color = Palette.Text,
                fontSize = Type.label.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(Space.s)
            )
            if (!subtitle.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(Space.s)
                        .clip(RoundedCornerShape(Radius.pill))
                        .background(Color(0xCC0A0C10))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(subtitle, color = Palette.Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (progress > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(Palette.SurfaceHigh)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .height(4.dp)
                            .background(Palette.Violet)
                    )
                }
            }
            if (onFav != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(Space.s)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC0A0C10))
                        .tvClickable(onClick = onFav),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (fav) "★" else "☆", color = if (fav) Palette.Violet else Palette.TextDim, fontSize = 14.sp)
                }
            }
        }
    }
}

/** One season as a pressable card; the selected one is gold. */
@Composable
fun SeasonCard(label: String, count: Int, selected: Boolean, onClick: () -> Unit, width: Int = 104) {
    Column(
        modifier = Modifier
            .width(width.dp)
            .height(84.dp)
            .clip(RoundedCornerShape(Radius.m))
            .background(if (selected) Palette.Violet else Palette.Surface)
            .tvClickable(onClick = onClick)
            .padding(vertical = Space.m, horizontal = Space.s),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            label,
            color = if (selected) Color(0xFF12081F) else Palette.Text,
            fontSize = Type.body.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            stringResource(R.string.episodes_count_n, count),
            color = if (selected) Color(0x991A1400) else Palette.TextDim,
            fontSize = Type.caption.sp
        )
    }
}

/** One episode row with its number, title and watch progress. */
@Composable
fun EpisodeCard(
    number: Int,
    title: String,
    subtitle: String?,
    progress: Float,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.l, vertical = Space.xs)
            .clip(RoundedCornerShape(Radius.m))
            .background(Palette.Surface)
            .tvClickable(onClick = onClick)
            .padding(Space.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(Radius.s))
                .background(Palette.SurfaceHigh),
            contentAlignment = Alignment.Center
        ) {
            Text(number.toString(), color = Palette.Violet, fontSize = Type.body.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = Palette.Text,
                fontSize = Type.body.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = Palette.TextDim, fontSize = Type.caption.sp, maxLines = 1)
            }
            if (progress > 0f) {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Palette.SurfaceHigh)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .height(3.dp)
                            .background(Palette.Violet)
                    )
                }
            }
        }
        Spacer(Modifier.width(Space.s))
        Text("▶", color = Palette.Violet, fontSize = 14.sp)
    }
}

/** Placeholder block used while a list is loading, so the screen is never blank. */
@Composable
fun SkeletonCard() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(Radius.m))
            .background(Palette.Surface)
    )
}

@Composable
fun LoadingBox(text: String = stringResource(R.string.preparing)) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = Palette.Violet, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(Space.m))
            Text(text, color = Palette.TextDim, fontSize = Type.label.sp)
        }
    }
}

@Composable
fun EmptyBox(text: String) {
    Box(
        Modifier
            .fillMaxSize()
            .padding(Space.xl),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Palette.TextDim, fontSize = Type.body.sp)
    }
}

@Composable
fun ErrorBox(text: String, onRetry: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .padding(Space.xl),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.m)) {
            Text(text, color = Palette.Danger, fontSize = Type.body.sp)
            Pill(text = stringResource(R.string.retry), selected = true, onClick = onRetry)
        }
    }
}

@Composable
fun DividerLine() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Palette.Stroke)
    )
}

/**
 * A tab whose content draws its own header hides the tab's row, so a group screen has one back
 * affordance and the section name beside the group name instead of two stacked back rows.
 */
val LocalTabHeaderState = androidx.compose.runtime.compositionLocalOf {
    androidx.compose.runtime.mutableStateOf(false)
}

