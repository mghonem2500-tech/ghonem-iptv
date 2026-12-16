package com.ghonem.iptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Category
import com.ghonem.iptv.data.PlayRequest
import com.ghonem.iptv.data.Servers
import coil.compose.AsyncImage
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.theme.Space
import com.ghonem.iptv.ui.theme.Type

private fun progressOf(state: AppState, key: String): Float {
    val entry = state.progressList.firstOrNull { it.key == key } ?: return 0f
    if (entry.durMs <= 0L) return 0f
    return (entry.posMs.toFloat() / entry.durMs).coerceIn(0f, 1f)
}

private class NavItem(val title: String, val icon: ImageVector)

private val navItems = listOf(
    NavItem("الرئيسية", Icons.Filled.Home),
    NavItem("مباشر", Icons.Filled.PlayArrow),
    NavItem("أفلام", Icons.Filled.Star),
    NavItem("مسلسلات", Icons.Filled.List),
    NavItem("المفضلة", Icons.Filled.Favorite)
)

@Composable
fun HomeScreen(state: AppState, onPlay: (PlayRequest) -> Unit, onCheckUpdate: () -> Unit = {}) {
    var tab by remember { mutableStateOf(0) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        var searching by remember { mutableStateOf(false) }
        TopBar(state, onSearch = { searching = true }, onCheckUpdate = onCheckUpdate)
        Box(Modifier.weight(1f)) {
            if (searching) {
                SearchTab(state, onPlay = { searching = false; onPlay(it) })
            } else {
                when (tab) {
                    0 -> HomeFeed(state, onPlay, onOpenTab = { tab = it })
                    1 -> LiveTab(state, onPlay)
                    2 -> VodTab(state, onPlay)
                    3 -> SeriesTab(state, onPlay)
                    else -> FavouritesTab(state, onPlay)
                }
            }
        }
        BottomBar(selected = if (searching) -1 else tab, onSelect = { searching = false; tab = it })
    }
}

@Composable
private fun TopBar(state: AppState, onSearch: () -> Unit, onCheckUpdate: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Space.l, end = Space.l, top = Space.m, bottom = Space.s)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(Radius.s))
                    .background(Palette.Gold),
                contentAlignment = Alignment.Center
            ) {
                Text("Gh", color = Color(0xFF1A1400), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(Space.m))
            Text("Ghonem IPTV", color = Palette.Text, fontSize = Type.section.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Palette.Surface)
                    .clickable(onClick = onSearch),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Search, contentDescription = "بحث", tint = Palette.TextDim, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(Space.s))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Palette.Surface)
                    .clickable(onClick = onCheckUpdate),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "تحديث", tint = Palette.TextDim, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(Space.s))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Palette.Surface)
                    .clickable { state.logout() },
                contentAlignment = Alignment.Center
            ) {
                Text("خروج", color = Palette.TextDim, fontSize = 10.sp)
            }
        }
        Spacer(Modifier.height(Space.m))
        Row {
            Servers.list.forEachIndexed { index, server ->
                Pill(
                    text = server.label,
                    selected = index == state.serverIndex,
                    enabled = !state.busy,
                    onClick = { state.switchServer(index) }
                )
                Spacer(Modifier.width(Space.s))
            }
        }
        val statusText = state.status
        if (!statusText.isNullOrBlank()) {
            Spacer(Modifier.height(Space.s))
            Text(statusText, color = Palette.TextDim, fontSize = Type.caption.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        val errorText = state.error
        if (!errorText.isNullOrBlank()) {
            Spacer(Modifier.height(Space.s))
            Text(errorText, color = Palette.Danger, fontSize = Type.caption.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Palette.BgSoft)
            .padding(vertical = Space.s, horizontal = Space.s),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        navItems.forEachIndexed { index, item ->
            val active = index == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(Radius.m))
                    .clickable { onSelect(index) }
                    .padding(vertical = Space.s),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    item.icon,
                    contentDescription = item.title,
                    tint = if (active) Palette.Gold else Palette.TextFaint,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.height(Space.xs))
                Text(
                    item.title,
                    color = if (active) Palette.Gold else Palette.TextDim,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                )
                Spacer(Modifier.height(Space.xs))
                Box(
                    modifier = Modifier
                        .height(3.dp)
                        .width(18.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (active) Palette.Gold else Color.Transparent)
                )
            }
        }
    }
}

/**
 * The home feed: a hero banner, continue watching, then dense poster rails for
 * films and series. This is the screen that has to feel expensive.
 */
@Composable
private fun HomeFeed(state: AppState, onPlay: (PlayRequest) -> Unit, onOpenTab: (Int) -> Unit) {
    val heroMovie = state.vod.firstOrNull { !it.icon.isNullOrBlank() }
    val heroSeries = state.series.firstOrNull { !it.cover.isNullOrBlank() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Space.xxl)
    ) {
        val heroTitle = heroMovie?.name ?: heroSeries?.name
        if (heroTitle != null) {
            item(key = "hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .padding(horizontal = Space.l)
                        .clip(RoundedCornerShape(Radius.l))
                        .background(Palette.SurfaceHigh)
                ) {
                    val artwork = heroMovie?.icon ?: heroSeries?.cover
                    if (!artwork.isNullOrBlank()) {
                        AsyncImage(
                            model = artwork,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color(0x99000000),
                                    0.45f to Color(0x33000000),
                                    0.78f to Color(0xCC0A0C10),
                                    1f to Color(0xFF0A0C10)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(Space.l)
                    ) {
                        Text(
                            if (heroMovie != null) "فيلم مختار" else "مسلسل مختار",
                            color = Palette.Gold,
                            fontSize = Type.caption.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(Space.xs))
                        Text(
                            heroTitle,
                            color = Palette.Text,
                            fontSize = Type.display.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(Space.xs))
                        val heroRating = heroMovie?.rating ?: heroSeries?.rating
                        if (!heroRating.isNullOrBlank()) {
                            Text("★ " + heroRating, color = Palette.Gold, fontSize = Type.label.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(Space.m))
                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .width(120.dp)
                                .clip(RoundedCornerShape(Radius.pill))
                                .background(Palette.Gold)
                                .clickable {
                                    if (heroMovie != null) {
                                        onPlay(
                                            PlayRequest(
                                                url = state.streamUrl("movie", heroMovie.id.toString(), heroMovie.ext),
                                                title = heroMovie.name,
                                                subtitle = "",
                                                kind = "movie",
                                                key = "movie:" + heroMovie.id,
                                                icon = heroMovie.icon,
                                                id = heroMovie.id.toString(),
                                                ext = heroMovie.ext
                                            )
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("▶ شغّل", color = Color(0xFF1A1400), fontSize = Type.label.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        if (state.vod.isNotEmpty()) {
            item(key = "films-title") {
                Spacer(Modifier.height(Space.xl))
                SectionTitle("أفلام", trailing = {
                    Text(
                        "عرض الكل",
                        color = Palette.Gold,
                        fontSize = Type.caption.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(Radius.s))
                            .clickable { onOpenTab(2) }
                            .padding(Space.s)
                    )
                })
            }
            item(key = "films") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Space.l),
                    horizontalArrangement = Arrangement.spacedBy(Space.m)
                ) {
                    items(state.vod.take(20), key = { "m" + it.id }) { item ->
                        Box(Modifier.width(148.dp)) {
                            PosterCard(
                                title = item.name,
                                icon = item.icon,
                                subtitle = item.rating,
                                progress = progressOf(state, "movie:" + item.id),
                                onClick = {
                                    onPlay(
                                        PlayRequest(
                                            url = state.streamUrl("movie", item.id.toString(), item.ext),
                                            title = item.name,
                                            subtitle = "",
                                            kind = "movie",
                                            key = "movie:" + item.id,
                                            icon = item.icon,
                                            id = item.id.toString(),
                                            ext = item.ext
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
        if (state.series.isNotEmpty()) {
            item(key = "series-title") {
                Spacer(Modifier.height(Space.xl))
                SectionTitle("مسلسلات", trailing = {
                    Text(
                        "عرض الكل",
                        color = Palette.Gold,
                        fontSize = Type.caption.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(Radius.s))
                            .clickable { onOpenTab(3) }
                            .padding(Space.s)
                    )
                })
            }
            item(key = "series") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Space.l),
                    horizontalArrangement = Arrangement.spacedBy(Space.m)
                ) {
                    items(state.series.take(20), key = { "s" + it.id }) { item ->
                        Box(Modifier.width(148.dp)) {
                            PosterCard(
                                title = item.name,
                                icon = item.cover,
                                subtitle = item.rating,
                                onClick = {}
                            )
                        }
                    }
                }
            }
        }
        item(key = "cats-title") {
            Spacer(Modifier.height(Space.xl))
            SectionTitle("تصنيفات", trailing = {
                Text(
                    "عرض الكل",
                    color = Palette.Gold,
                    fontSize = Type.caption.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(Radius.s))
                        .clickable { onOpenTab(1) }
                        .padding(Space.s)
                )
            })
        }
        item(key = "cats") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = Space.l),
                horizontalArrangement = Arrangement.spacedBy(Space.m)
            ) {
                items(state.liveCats.take(12), key = { "c" + it.id }) { category ->
                    Box(Modifier.width(150.dp)) {
                        CategoryCard(category.name, onClick = {})
                    }
                }
            }
        }
        val recent = state.progressList.take(12)
        if (recent.isNotEmpty()) {
            item(key = "continue-title") {
                Spacer(Modifier.height(Space.xl))
                SectionTitle("متابعة المشاهدة")
            }
            item(key = "continue") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Space.l),
                    horizontalArrangement = Arrangement.spacedBy(Space.m)
                ) {
                    items(recent, key = { it.key }) { entry ->
                        Box(Modifier.width(148.dp)) {
                            PosterCard(
                                title = entry.title,
                                icon = entry.icon,
                                subtitle = null,
                                onClick = {
                                    onPlay(
                                        PlayRequest(
                                            url = state.streamUrl(entry.kind, entry.id, entry.ext),
                                            title = entry.title,
                                            subtitle = entry.subtitle,
                                            kind = entry.kind,
                                            key = entry.key,
                                            icon = entry.icon,
                                            id = entry.id,
                                            ext = entry.ext
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryGrid(
    categories: List<Category>,
    busy: Boolean,
    error: String?,
    empty: String,
    onRetry: () -> Unit,
    onOpen: (Category) -> Unit
) {
    when {
        categories.isNotEmpty() -> LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Space.l, end = Space.l, top = Space.s, bottom = Space.xl),
            horizontalArrangement = Arrangement.spacedBy(Space.m),
            verticalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            items(categories, key = { it.id }) { category ->
                CategoryCard(category.name, onClick = { onOpen(category) })
            }
        }
        busy -> SkeletonGrid()
        error != null -> ErrorBox(error, onRetry)
        else -> EmptyBox(empty)
    }
}
