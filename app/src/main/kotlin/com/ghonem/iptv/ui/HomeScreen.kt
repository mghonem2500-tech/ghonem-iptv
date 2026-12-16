package com.ghonem.iptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Category
import com.ghonem.iptv.data.PlayRequest
import com.ghonem.iptv.data.Servers
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.theme.Space
import com.ghonem.iptv.ui.theme.Type

private class NavItem(val title: String, val icon: ImageVector)

private val navItems = listOf(
    NavItem("مباشر", Icons.Filled.PlayArrow),
    NavItem("أفلام", Icons.Filled.Star),
    NavItem("مسلسلات", Icons.Filled.List),
    NavItem("المفضلة", Icons.Filled.Favorite),
    NavItem("بحث", Icons.Filled.Search)
)

@Composable
fun HomeScreen(state: AppState, onPlay: (PlayRequest) -> Unit) {
    var tab by remember { mutableStateOf(0) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.Bg)
    ) {
        TopBar(state, onSearch = { tab = 4 })
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> LiveTab(state, onPlay)
                1 -> VodTab(state, onPlay)
                2 -> SeriesTab(state, onPlay)
                3 -> FavouritesTab(state, onPlay)
                else -> SearchTab(state, onPlay)
            }
        }
        BottomBar(selected = tab, onSelect = { tab = it })
    }
}

@Composable
private fun TopBar(state: AppState, onSearch: () -> Unit) {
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
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (active) Palette.GoldGlow else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        item.icon,
                        contentDescription = item.title,
                        tint = if (active) Palette.Gold else Palette.TextFaint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    item.title,
                    color = if (active) Palette.Gold else Palette.TextFaint,
                    fontSize = 10.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                )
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
        busy -> LoadingBox()
        error != null -> ErrorBox(error, onRetry)
        else -> EmptyBox(empty)
    }
}
