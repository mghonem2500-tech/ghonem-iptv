package com.ghonem.iptv.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Category
import com.ghonem.iptv.data.Episode
import com.ghonem.iptv.data.FavEntry
import com.ghonem.iptv.data.PlayRequest
import com.ghonem.iptv.data.ProgressEntry
import com.ghonem.iptv.data.SeriesItem
import com.ghonem.iptv.data.VodItem
import com.ghonem.iptv.ui.theme.TextDim

private fun playFromProgress(state: AppState, entry: ProgressEntry): PlayRequest =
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

private fun playFromFav(state: AppState, entry: FavEntry): PlayRequest =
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

private fun progressLabel(entry: ProgressEntry): String {
    if (entry.durMs <= 0L) return "لسه بادئ"
    val percent = ((entry.posMs * 100) / entry.durMs).toInt().coerceIn(0, 100)
    return "وصلت " + percent + "%"
}

@Composable
fun LiveTab(state: AppState, onPlay: (PlayRequest) -> Unit) {
    var selected by remember { mutableStateOf<Category?>(null) }
    val category = selected
    if (category == null) {
        CategoryGrid(
            categories = state.liveCats,
            busy = state.catalogueBusy,
            error = state.catalogueError,
            empty = "مفيش تصنيفات على السيرفر ده",
            onRetry = { state.loadCatalogue() },
            onOpen = { selected = it }
        )
        return
    }
    BackHandler { selected = null }
    val channels = remember(category.id, state.live) { state.live.filter { it.categoryId == category.id } }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(category.name, onBack = { selected = null })
        if (channels.isEmpty()) {
            EmptyBox("مفيش قنوات في التصنيف ده")
        } else {
            LazyColumn {
                items(channels, key = { it.id }) { channel ->
                    val key = "live:" + channel.id
                    ChannelRow(
                        name = channel.name,
                        icon = channel.icon,
                        fav = state.isFavourite(key),
                        onFav = {
                            state.toggleFavourite(
                                FavEntry(key, "live", channel.name, category.name, channel.icon, channel.id.toString(), "")
                            )
                        },
                        onClick = {
                            onPlay(
                                PlayRequest(
                                    url = state.streamUrl("live", channel.id.toString(), ""),
                                    title = channel.name,
                                    subtitle = category.name,
                                    kind = "live",
                                    key = key,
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
fun VodTab(state: AppState, onPlay: (PlayRequest) -> Unit) {
    var selected by remember { mutableStateOf<Category?>(null) }
    val category = selected
    if (category == null) {
        Column(Modifier.fillMaxSize()) {
            val recent = state.progressList.filter { it.kind != "live" }.take(12)
            if (recent.isNotEmpty()) {
                SectionTitle("متابعة المشاهدة")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(recent, key = { it.key }) { entry ->
                        Box(Modifier.width(120.dp)) {
                            PosterCard(
                                title = entry.title,
                                icon = entry.icon,
                                subtitle = progressLabel(entry),
                                onClick = { onPlay(playFromProgress(state, entry)) }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Box(Modifier.weight(1f)) {
                CategoryGrid(
                    categories = state.vodCats,
                    busy = state.catalogueBusy,
                    error = state.catalogueError,
                    empty = "مفيش تصنيفات أفلام على السيرفر ده",
                    onRetry = { state.loadCatalogue() },
                    onOpen = { selected = it }
                )
            }
        }
        return
    }
    BackHandler { selected = null }
    val movies = remember(category.id, state.vod) { state.vod.filter { it.categoryId == category.id } }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(category.name, onBack = { selected = null })
        if (movies.isEmpty()) {
            EmptyBox("مفيش أفلام في التصنيف ده")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(movies, key = { it.id }) { movie ->
                    val key = "movie:" + movie.id
                    PosterCard(
                        title = movie.name,
                        icon = movie.icon,
                        subtitle = movie.rating,
                        fav = state.isFavourite(key),
                        onFav = {
                            state.toggleFavourite(
                                FavEntry(key, "movie", movie.name, category.name, movie.icon, movie.id.toString(), movie.ext)
                            )
                        },
                        onClick = {
                            onPlay(
                                PlayRequest(
                                    url = state.streamUrl("movie", movie.id.toString(), movie.ext),
                                    title = movie.name,
                                    subtitle = category.name,
                                    kind = "movie",
                                    key = key,
                                    icon = movie.icon,
                                    id = movie.id.toString(),
                                    ext = movie.ext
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
fun SeriesTab(state: AppState, onPlay: (PlayRequest) -> Unit) {
    var selectedCategory by remember { mutableStateOf<Category?>(null) }
    var selectedSeries by remember { mutableStateOf<SeriesItem?>(null) }

    val series = selectedSeries
    if (series != null) {
        BackHandler { selectedSeries = null }
        SeriesDetailScreen(state, series, onBack = { selectedSeries = null }, onPlay = onPlay)
        return
    }

    val category = selectedCategory
    if (category == null) {
        CategoryGrid(
            categories = state.seriesCats,
            busy = state.catalogueBusy,
            error = state.catalogueError,
            empty = "مفيش تصنيفات مسلسلات على السيرفر ده",
            onRetry = { state.loadCatalogue() },
            onOpen = { selectedCategory = it }
        )
        return
    }
    BackHandler { selectedCategory = null }
    val shows = remember(category.id, state.series) { state.series.filter { it.categoryId == category.id } }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(category.name, onBack = { selectedCategory = null })
        if (shows.isEmpty()) {
            EmptyBox("مفيش مسلسلات في التصنيف ده")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(shows, key = { it.id }) { item ->
                    PosterCard(
                        title = item.name,
                        icon = item.cover,
                        subtitle = item.rating,
                        onClick = { selectedSeries = item }
                    )
                }
            }
        }
    }
}

@Composable
fun SeriesDetailScreen(
    state: AppState,
    series: SeriesItem,
    onBack: () -> Unit,
    onPlay: (PlayRequest) -> Unit
) {
    var episodes by remember(series.id) { mutableStateOf<List<Episode>?>(null) }
    var error by remember(series.id) { mutableStateOf<String?>(null) }
    var reload by remember(series.id) { mutableStateOf(0) }

    LaunchedEffect(series.id, reload) {
        episodes = null
        error = null
        state.episodesFor(series.id) { list, message ->
            if (list != null) episodes = list else error = message
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(series.name, onBack = onBack)
        val failure = error
        val list = episodes
        when {
            failure != null -> ErrorBox(failure, onRetry = { reload = reload + 1 })
            list == null -> LoadingBox("بنجيب الحلقات...")
            list.isEmpty() -> EmptyBox("مفيش حلقات متاحة للمسلسل ده")
            else -> LazyColumn {
                val seasons = list.groupBy { it.season }
                seasons.forEach { (season, seasonEpisodes) ->
                    item(key = "season-" + season) {
                        SectionTitle("الموسم " + season)
                    }
                    items(seasonEpisodes, key = { season.toString() + ":" + it.id }) { episode ->
                        val key = "episode:" + episode.id
                        ChannelRow(
                            name = episode.number.toString() + ". " + episode.title,
                            icon = episode.icon ?: series.cover,
                            onClick = {
                                onPlay(
                                    PlayRequest(
                                        url = state.streamUrl("episode", episode.id, episode.ext),
                                        title = series.name,
                                        subtitle = "م" + episode.season + " ح" + episode.number,
                                        kind = "episode",
                                        key = key,
                                        icon = episode.icon ?: series.cover,
                                        id = episode.id,
                                        ext = episode.ext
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

@Composable
fun FavouritesTab(state: AppState, onPlay: (PlayRequest) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        SectionTitle("المفضلة")
        if (state.favList.isEmpty()) {
            EmptyBox("لسه مفيش حاجة في المفضلة. اضغط ☆ جنب أي قناة أو فيلم.")
        } else {
            LazyColumn {
                items(state.favList, key = { it.key }) { entry ->
                    ChannelRow(
                        name = entry.title,
                        icon = entry.icon,
                        trailing = entry.subtitle,
                        onClick = { onPlay(playFromFav(state, entry)) }
                    )
                }
            }
        }
    }
}

@Composable
fun SearchTab(state: AppState, onPlay: (PlayRequest) -> Unit) {
    var query by remember { mutableStateOf("") }
    var openSeries by remember { mutableStateOf<SeriesItem?>(null) }

    val series = openSeries
    if (series != null) {
        BackHandler { openSeries = null }
        SeriesDetailScreen(state, series, onBack = { openSeries = null }, onPlay = onPlay)
        return
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("ابحث عن قناة أو فيلم أو مسلسل") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        )
        val term = query.trim()
        if (term.length < 2) {
            EmptyBox("اكتب حرفين على الأقل")
            return@Column
        }
        val channels = remember(term, state.live) { state.live.filter { it.name.contains(term, true) }.take(60) }
        val movies = remember(term, state.vod) { state.vod.filter { it.name.contains(term, true) }.take(60) }
        val shows = remember(term, state.series) { state.series.filter { it.name.contains(term, true) }.take(60) }
        if (channels.isEmpty() && movies.isEmpty() && shows.isEmpty()) {
            EmptyBox("مفيش نتايج للبحث ده")
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (channels.isNotEmpty()) {
                item(key = "head-live") { SectionTitle("قنوات") }
                items(channels, key = { "live-" + it.id }) { channel ->
                    ChannelRow(
                        name = channel.name,
                        icon = channel.icon,
                        onClick = {
                            onPlay(
                                PlayRequest(
                                    url = state.streamUrl("live", channel.id.toString(), ""),
                                    title = channel.name,
                                    subtitle = "مباشر",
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
            if (movies.isNotEmpty()) {
                item(key = "head-movies") { SectionTitle("أفلام") }
                items(movies, key = { "movie-" + it.id }) { movie ->
                    ChannelRow(
                        name = movie.name,
                        icon = movie.icon,
                        trailing = movie.rating,
                        onClick = {
                            onPlay(
                                PlayRequest(
                                    url = state.streamUrl("movie", movie.id.toString(), movie.ext),
                                    title = movie.name,
                                    subtitle = "فيلم",
                                    kind = "movie",
                                    key = "movie:" + movie.id,
                                    icon = movie.icon,
                                    id = movie.id.toString(),
                                    ext = movie.ext
                                )
                            )
                        }
                    )
                }
            }
            if (shows.isNotEmpty()) {
                item(key = "head-series") { SectionTitle("مسلسلات") }
                items(shows, key = { "series-" + it.id }) { show ->
                    ChannelRow(
                        name = show.name,
                        icon = show.cover,
                        trailing = show.rating,
                        onClick = { openSeries = show }
                    )
                }
            }
        }
    }
}
