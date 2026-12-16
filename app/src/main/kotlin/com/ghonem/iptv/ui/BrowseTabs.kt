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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Category
import com.ghonem.iptv.data.Episode
import com.ghonem.iptv.data.FavEntry
import com.ghonem.iptv.data.PlayRequest
import com.ghonem.iptv.data.ProgressEntry
import com.ghonem.iptv.data.SeriesItem
import com.ghonem.iptv.data.VodItem
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.theme.Space
import com.ghonem.iptv.ui.theme.Type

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

private fun progressFraction(state: AppState, key: String): Float {
    val entry = state.progressList.firstOrNull { it.key == key } ?: return 0f
    if (entry.durMs <= 0L) return 0f
    return (entry.posMs.toFloat() / entry.durMs).coerceIn(0f, 1f)
}

/** Grid of poster cards, three across, used by the film and series lists. */
@Composable
private fun PosterGrid(itemsCount: Int, content: @Composable (Int) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Space.l, end = Space.l, top = Space.s, bottom = Space.xl),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
        verticalArrangement = Arrangement.spacedBy(Space.m)
    ) {
        items(itemsCount) { index -> content(index) }
    }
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
            LazyColumn(contentPadding = PaddingValues(bottom = Space.xl)) {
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
    var detail by remember { mutableStateOf<VodItem?>(null) }

    val movie = detail
    if (movie != null) {
        BackHandler { detail = null }
        MovieDetailScreen(
            state = state,
            movie = movie,
            category = selected?.name ?: "",
            onBack = { detail = null },
            onPlay = onPlay
        )
        return
    }

    val category = selected
    if (category == null) {
        Column(Modifier.fillMaxSize()) {
            val recent = state.progressList.filter { it.kind != "live" }.take(12)
            if (recent.isNotEmpty()) {
                SectionTitle("متابعة المشاهدة")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Space.l),
                    horizontalArrangement = Arrangement.spacedBy(Space.m)
                ) {
                    items(recent, key = { it.key }) { entry ->
                        Box(Modifier.width(118.dp)) {
                            PosterCard(
                                title = entry.title,
                                icon = entry.icon,
                                subtitle = progressLabel(entry),
                                onClick = { onPlay(playFromProgress(state, entry)) }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(Space.m))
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
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Space.l, end = Space.l, top = Space.s, bottom = Space.xl),
                horizontalArrangement = Arrangement.spacedBy(Space.m),
                verticalArrangement = Arrangement.spacedBy(Space.m)
            ) {
                items(movies, key = { it.id }) { item ->
                    val key = "movie:" + item.id
                    PosterCard(
                        title = item.name,
                        icon = item.icon,
                        subtitle = item.rating,
                        fav = state.isFavourite(key),
                        onFav = {
                            state.toggleFavourite(
                                FavEntry(key, "movie", item.name, category.name, item.icon, item.id.toString(), item.ext)
                            )
                        },
                        onClick = { detail = item }
                    )
                }
            }
        }
    }
}

/** Film detail: backdrop, title, rating, favourite and one play button. */
@Composable
fun MovieDetailScreen(
    state: AppState,
    movie: VodItem,
    category: String,
    onBack: () -> Unit,
    onPlay: (PlayRequest) -> Unit
) {
    val key = "movie:" + movie.id
    val fav = state.isFavourite(key)
    val resume = state.progressList.firstOrNull { it.key == key }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(movie.name, onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(bottom = Space.xxl)) {
            item(key = "hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .padding(horizontal = Space.l)
                        .clip(RoundedCornerShape(Radius.l))
                        .background(Palette.SurfaceHigh)
                ) {
                    if (!movie.icon.isNullOrBlank()) {
                        AsyncImage(
                            model = movie.icon,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(listOf(Color.Transparent, Color(0xF20A0C10)))
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(Space.l)
                    ) {
                        Text(
                            movie.name,
                            color = Palette.Text,
                            fontSize = Type.title.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(Space.xs))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!movie.rating.isNullOrBlank()) {
                                Text("★ " + movie.rating, color = Palette.Gold, fontSize = Type.label.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(Space.m))
                            }
                            if (category.isNotBlank()) {
                                Text(category, color = Palette.TextDim, fontSize = Type.caption.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
            item(key = "actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Space.l, vertical = Space.l),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(Radius.m))
                            .background(Palette.Gold)
                            .clickable {
                                onPlay(
                                    PlayRequest(
                                        url = state.streamUrl("movie", movie.id.toString(), movie.ext),
                                        title = movie.name,
                                        subtitle = category,
                                        kind = "movie",
                                        key = key,
                                        icon = movie.icon,
                                        id = movie.id.toString(),
                                        ext = movie.ext
                                    )
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (resume != null) "كمّل من " + progressLabel(resume) else "شغّل الفيلم",
                            color = Color(0xFF1A1400),
                            fontSize = Type.body.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(Space.m))
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(Radius.m))
                            .background(Palette.Surface)
                            .clickable {
                                state.toggleFavourite(
                                    FavEntry(key, "movie", movie.name, category, movie.icon, movie.id.toString(), movie.ext)
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (fav) "★" else "☆", color = if (fav) Palette.Gold else Palette.TextDim, fontSize = 22.sp)
                    }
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
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Space.l, end = Space.l, top = Space.s, bottom = Space.xxl),
                horizontalArrangement = Arrangement.spacedBy(Space.m),
                verticalArrangement = Arrangement.spacedBy(Space.m)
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

/**
 * Series detail. Two steps, exactly as he described: first the seasons as cards,
 * tap one to enter its episodes, and system back from the episodes returns to the
 * season cards, then back again to the series list.
 */
@Composable
fun SeriesDetailScreen(
    state: AppState,
    series: SeriesItem,
    onBack: () -> Unit,
    onPlay: (PlayRequest) -> Unit,
    startSeason: Int? = null,
    episodesOverride: List<Episode>? = null
) {
    var episodes by remember(series.id) { mutableStateOf<List<Episode>?>(null) }
    var error by remember(series.id) { mutableStateOf<String?>(null) }
    var reload by remember(series.id) { mutableStateOf(0) }
    var openSeason by remember(series.id) { mutableStateOf<Int?>(startSeason) }

    // Back from the episodes goes to the season cards first, not out of the series.
    BackHandler(enabled = openSeason != null) { openSeason = null }

    LaunchedEffect(series.id, reload, episodesOverride) {
        if (episodesOverride != null) {
            episodes = episodesOverride
            error = null
            return@LaunchedEffect
        }
        episodes = null
        error = null
        state.episodesFor(series.id) { list, message ->
            if (list != null) episodes = list else error = message
        }
    }

    val failure = error
    val list = episodes
    val seasons = remember(list) { list?.groupBy { it.season }?.toSortedMap() ?: sortedMapOf<Int, List<Episode>>() }
    val current = openSeason

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(series.name, onBack = onBack)
        when {
            failure != null -> ErrorBox(failure, onRetry = { reload = reload + 1 })
            list == null -> LoadingBox("بنجيب الحلقات...")
            list.isEmpty() -> EmptyBox("مفيش حلقات متاحة للمسلسل ده")
            current == null -> {
                LazyColumn(contentPadding = PaddingValues(bottom = Space.xxl)) {
                    item(key = "cover") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .padding(horizontal = Space.l)
                                .clip(RoundedCornerShape(Radius.l))
                                .background(Palette.SurfaceHigh)
                        ) {
                            if (!series.cover.isNullOrBlank()) {
                                AsyncImage(
                                    model = series.cover,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF20A0C10))))
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(Space.l),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    series.name,
                                    color = Palette.Text,
                                    fontSize = Type.title.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f, fill = false),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!series.rating.isNullOrBlank()) {
                                    Spacer(Modifier.width(Space.m))
                                    Text("★ " + series.rating, color = Palette.Gold, fontSize = Type.label.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    item(key = "seasons-title") {
                        Spacer(Modifier.height(Space.m))
                        SectionTitle("المواسم")
                    }
                    item(key = "seasons") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = Space.l),
                            horizontalArrangement = Arrangement.spacedBy(Space.m)
                        ) {
                            items(seasons.keys.toList()) { season ->
                                SeasonCard(
                                    label = "الموسم " + season,
                                    count = seasons[season]?.size ?: 0,
                                    selected = false,
                                    onClick = { openSeason = season }
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                val seasonEpisodes = seasons[current] ?: emptyList()
                LazyColumn(contentPadding = PaddingValues(bottom = Space.xxl)) {
                    item(key = "season-switch") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = Space.l),
                            horizontalArrangement = Arrangement.spacedBy(Space.m)
                        ) {
                            items(seasons.keys.toList()) { season ->
                                SeasonCard(
                                    label = "الموسم " + season,
                                    count = seasons[season]?.size ?: 0,
                                    selected = season == current,
                                    onClick = { openSeason = season }
                                )
                            }
                        }
                    }
                    item(key = "episodes-title") {
                        Spacer(Modifier.height(Space.s))
                        SectionTitle(
                            "حلقات الموسم " + current,
                            trailing = {
                                Text(
                                    "كل المواسم",
                                    color = Palette.Gold,
                                    fontSize = Type.caption.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(Radius.s))
                                        .clickable { openSeason = null }
                                        .padding(Space.s)
                                )
                            }
                        )
                    }
                    items(seasonEpisodes, key = { current.toString() + ":" + it.id }) { episode ->
                        val key = "episode:" + episode.id
                        EpisodeCard(
                            number = episode.number,
                            title = episode.title,
                            subtitle = "م" + episode.season + " · ح" + episode.number,
                            progress = progressFraction(state, key),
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
            LazyColumn(contentPadding = PaddingValues(bottom = Space.xxl)) {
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
            shape = RoundedCornerShape(Radius.m),
            modifier = Modifier
                .fillMaxWidth()
                .padding(Space.l)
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
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Space.xxl)) {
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
                items(movies, key = { "movie-" + it.id }) { item ->
                    ChannelRow(
                        name = item.name,
                        icon = item.icon,
                        trailing = item.rating,
                        onClick = {
                            onPlay(
                                PlayRequest(
                                    url = state.streamUrl("movie", item.id.toString(), item.ext),
                                    title = item.name,
                                    subtitle = "فيلم",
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
