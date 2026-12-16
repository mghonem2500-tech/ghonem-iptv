package com.ghonem.iptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.theme.Space
import com.ghonem.iptv.ui.theme.Type

@Composable
fun Pill(text: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val background = if (selected) Palette.Gold else Palette.SurfaceHigh
    val foreground = if (selected) Color(0xFF1A1400) else Palette.Text
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(Radius.pill))
            .background(if (enabled) background else background.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = Space.l, vertical = Space.s)
    ) {
        Text(
            text,
            color = foreground,
            fontSize = Type.label.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

/** Round back button with a real 48dp touch target. */
@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)? = null, trailing: @Composable (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Space.m, end = Space.l, top = Space.s, bottom = Space.s),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Palette.SurfaceHigh)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "رجوع", tint = Palette.Text, modifier = Modifier.size(20.dp))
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
                .background(Palette.Gold)
        )
        Spacer(Modifier.width(Space.s))
        Text(text, color = Palette.Text, fontSize = Type.section.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun CategoryCard(name: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(Radius.m))
            .clip(RoundedCornerShape(Radius.m))
            .background(Palette.Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = Space.l, vertical = Space.l),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Palette.GoldGlow),
            contentAlignment = Alignment.Center
        ) {
            Text(name.take(1), color = Palette.Gold, fontSize = Type.label.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(Space.m))
        Text(
            name,
            color = Palette.Text,
            fontSize = Type.body.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text("‹", color = Palette.TextFaint, fontSize = 20.sp)
    }
}

@Composable
fun ChannelRow(
    name: String,
    icon: String?,
    onClick: () -> Unit,
    trailing: String? = null,
    fav: Boolean = false,
    onFav: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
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
                Text(name.take(1), color = Palette.Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(Space.m))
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
                color = if (fav) Palette.Gold else Palette.TextFaint,
                fontSize = 18.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onFav)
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
    onFav: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(Radius.m))
            .clip(RoundedCornerShape(Radius.m))
            .background(Palette.Surface)
            .clickable(onClick = onClick)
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
                    Text(title.take(1), color = Palette.Gold, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xE60A0C10))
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
                    Text(subtitle, color = Palette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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
                        .clickable(onClick = onFav),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (fav) "★" else "☆", color = if (fav) Palette.Gold else Palette.TextDim, fontSize = 14.sp)
                }
            }
        }
    }
}

/** One season as a pressable card; the selected one is gold. */
@Composable
fun SeasonCard(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(104.dp)
            .clip(RoundedCornerShape(Radius.m))
            .background(if (selected) Palette.Gold else Palette.Surface)
            .clickable(onClick = onClick)
            .padding(vertical = Space.m, horizontal = Space.s),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            label,
            color = if (selected) Color(0xFF1A1400) else Palette.Text,
            fontSize = Type.body.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            count.toString() + " حلقة",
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
            .clickable(onClick = onClick)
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
            Text(number.toString(), color = Palette.Gold, fontSize = Type.body.sp, fontWeight = FontWeight.Bold)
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
                            .background(Palette.Gold)
                    )
                }
            }
        }
        Spacer(Modifier.width(Space.s))
        Text("▶", color = Palette.Gold, fontSize = 14.sp)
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
fun LoadingBox(text: String = "بنجهز البيانات...") {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = Palette.Gold, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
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
            Pill(text = "إعادة المحاولة", selected = true, onClick = onRetry)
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
