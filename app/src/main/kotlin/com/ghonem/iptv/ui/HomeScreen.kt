package com.ghonem.iptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Category
import com.ghonem.iptv.data.PlayRequest
import com.ghonem.iptv.data.Servers
import com.ghonem.iptv.ui.theme.Gold
import com.ghonem.iptv.ui.theme.SurfaceOne
import com.ghonem.iptv.ui.theme.TextDim
import com.ghonem.iptv.ui.theme.TextMain

private val tabTitles = listOf("مباشر", "أفلام", "مسلسلات", "المفضلة", "بحث")

@Composable
fun HomeScreen(state: AppState, onPlay: (PlayRequest) -> Unit) {
    var tab by remember { mutableStateOf(0) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopBar(state)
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
private fun TopBar(state: AppState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceOne)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Ghonem IPTV", color = Gold, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(
                "خروج",
                color = TextDim,
                fontSize = 12.sp,
                modifier = Modifier
                    .clickable { state.logout() }
                    .padding(6.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row {
            Servers.list.forEachIndexed { index, server ->
                Pill(
                    text = server.label,
                    selected = index == state.serverIndex,
                    enabled = !state.busy,
                    onClick = { state.switchServer(index) }
                )
                Spacer(Modifier.width(8.dp))
            }
            if (state.busy) {
                Text("بجرب السيرفر...", color = TextDim, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
        val statusText = state.status
        if (!statusText.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(statusText, color = TextDim, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        val errorText = state.error
        if (!errorText.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(errorText, color = MaterialTheme.colorScheme.error, fontSize = 11.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceOne)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabTitles.forEachIndexed { index, title ->
            val active = index == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelect(index) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    title,
                    color = if (active) Gold else TextDim,
                    fontSize = 13.sp,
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
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
