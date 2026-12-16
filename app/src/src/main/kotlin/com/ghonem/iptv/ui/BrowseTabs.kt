package com.ghonem.iptv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Category
import com.ghonem.iptv.data.LiveChannel
import com.ghonem.iptv.data.Episode
import com.ghonem.iptv.data.FavEntry
import com.ghonem.iptv.data.PlayRequest
import com.ghonem.iptv.data.ProgressEntry
import com.ghonem.iptv.data.SeriesItem
import com.ghonem.iptv.data.TitleDetails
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

/** A play request for one live channel, used by the channel list inside the player. */
fun liveRequest(state: AppState, channel: LiveChannel, categoryName: String = ""): PlayRequest =
    PlayRequest(
        url = state.streamUrl("live", channel.id.toString(), ""),
        title = channel.name,
        subtitle = categoryName,
        kind = "live",
        key = "live:" + channel.id,
        icon = channel.icon,
        id = channel.id.toString(),
        ext = ""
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
            onPlay = onPlay,
            onOpenCategory = { id, name ->
                detail = null
                selected = Category(id, name)
            }
        )
        return
    }

    val category = selected
    if (category == null) {
        Column(Modifier.fillMaxSize()) {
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
            MoviePosterGrid(state = state, movies = movies, category = category, onOpen = { detail = it })
        }
    }
}

/** Three-across poster grid for films, with skeletons while the catalogue loads. */
/** Ordering offered on the film and series grids. */
enum class GridSort(val label: String) {
    Default("الافتراضي"),
    Name("أبجدي"),
    Rating("الأعلى تقييمًا")
}

private fun <T> ordered(items: List<T>, sort: GridSort, name: (T) -> String, rating: (T) -> String?): List<T> =
    when (sort) {
        GridSort.Default -> items
        GridSort.Name -> items.sortedBy { name(it) }
        GridSort.Rating -> items.sortedByDescending { rating(it)?.toDoubleOrNull() ?: -1.0 }
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SortBar(sort: GridSort, onSort: (GridSort) -> Unit) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Space.l, end = Space.l, top = Space.s),
        horizontalArrangement = Arrangement.spacedBy(Space.s)
    ) {
        GridSort.entries.forEach { option ->
            Pill(text = option.label, selected = option == sort, onClick = { onSort(option) })
        }
    }
}

@Composable
fun MoviePosterGrid(
    state: AppState,
    movies: List<VodItem>,
    category: Category,
    onOpen: (VodItem) -> Unit
) {
    if (movies.isEmpty() && state.catalogueBusy) {
        SkeletonGrid()
        return
    }
    var sort by remember { mutableStateOf(GridSort.Default) }
    Column(Modifier.fillMaxSize()) {
    SortBar(sort = sort, onSort = { sort = it })
    val shown = remember(movies, sort) { ordered(movies, sort, { it.name }, { it.rating }) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val gap = Grid.gap(maxWidth)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(Grid.minPoster(maxWidth)),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Space.l, end = Space.l, top = Space.s, bottom = Grid.scrollBottom(false)),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        items(shown, key = { it.id }) { item ->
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
                onClick = { onOpen(item) },
                progress = progressFraction(state, key)
            )
        }
    }
    }
    }
}

/** The category the panel reports for this title, tappable when a destination is given. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryChips(
    ids: List<String>,
    names: List<String>,
    lookup: List<Category>,
    onOpen: ((String, String) -> Unit)?
) {
    val resolved = remember(ids, names, lookup) {
        ids.mapIndexedNotNull { index, id ->
            val name = names.getOrNull(index)?.takeIf { it.isNotBlank() }
                ?: lookup.firstOrNull { it.id == id }?.name
            if (name.isNullOrBlank()) null else id to name
        }
    }
    if (resolved.isEmpty()) return
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Space.l, end = Space.l, top = Space.xs),
        horizontalArrangement = Arrangement.spacedBy(Space.s)
    ) {
        resolved.forEach { pair ->
            Pill(
                text = pair.second,
                selected = false,
                onClick = { onOpen?.invoke(pair.first, pair.second) }
            )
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
    onPlay: (PlayRequest) -> Unit,
    detailsOverride: TitleDetails? = null,
    onOpenCategory: ((String, String) -> Unit)? = null
) {
    var details by remember(movie.id) { mutableStateOf<TitleDetails?>(detailsOverride) }
    LaunchedEffect(movie.id) {
        if (detailsOverride != null) {
            details = detailsOverride
            return@LaunchedEffect
        }
        state.vodDetails(movie.id) { loaded, _ -> if (loaded != null) details = loaded }
    }
    val key = "movie:" + movie.id
    val fav = state.isFavourite(key)
    val resume = state.progressList.firstOrNull { it.key == key }
    val backdrop = details?.backdrop ?: details?.poster ?: movie.icon
    val poster = details?.poster ?: movie.icon
    val rating = details?.rating ?: movie.rating
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val landscape = configuration.screenWidthDp > configuration.screenHeightDp
    val heroHeight = if (landscape) 190.dp else 260.dp
    val similar = remember(movie.id, state.vod) {
        state.vod.filter { it.categoryId == movie.categoryId && it.id != movie.id }.take(14)
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(movie.name, onBack = onBack)
        CategoryChips(
            ids = details?.categoryIds.orEmpty(),
            names = details?.categoryNames.orEmpty(),
            lookup = state.vodCats,
            onOpen = onOpenCategory
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = Space.xxl)
        ) {
        item(key = "hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
            ) {
                if (backdrop.isNullOrBlank()) {
                    HeroFallback(movie.name, rating, category, 260)
                } else {
                    AsyncImage(
                        model = backdrop,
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
                                listOf(Color(0x33000000), Color(0x99000000), Color(0xF20A0C10))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(Space.l),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .width(92.dp)
                            .height(138.dp)
                            .shadow(10.dp, RoundedCornerShape(Radius.m))
                            .clip(RoundedCornerShape(Radius.m))
                            .background(Palette.SurfaceHigh)
                    ) {
                        if (!poster.isNullOrBlank()) {
                            AsyncImage(
                                model = poster,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Spacer(Modifier.width(Space.m))
                    Column(Modifier.weight(1f)) {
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
                            if (!rating.isNullOrBlank()) {
                                Text("★ " + rating, color = Palette.Gold, fontSize = Type.label.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(Space.s))
                            }
                            val year = details?.released?.take(4)
                            if (!year.isNullOrBlank()) {
                                Text(year, color = Palette.TextDim, fontSize = Type.caption.sp)
                                Spacer(Modifier.width(Space.s))
                            }
                            if (!details?.duration.isNullOrBlank()) {
                                Text(details?.duration ?: "", color = Palette.TextDim, fontSize = Type.caption.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        item(key = "actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Space.l, vertical = Space.m),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) {
                    GoldButton(
                        text = if (resume != null) "كمّل من " + progressLabel(resume) else "شغّل الفيلم",
                        onClick = {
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
                        }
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
        val plot = details?.plot
        if (!plot.isNullOrBlank()) {
            item(key = "plot") {
                Column(Modifier.padding(horizontal = Space.l)) {
                    SectionTitle("القصة")
                    Text(
                        plot,
                        color = Palette.TextDim,
                        fontSize = Type.body.sp,
                        modifier = Modifier.padding(horizontal = Space.l, vertical = Space.xs)
                    )
                }
            }
        }
        val cast = details?.cast
        if (!cast.isNullOrBlank()) {
            item(key = "cast") {
                Column(Modifier.padding(horizontal = Space.l, vertical = Space.s)) {
                    SectionTitle("طاقم العمل")
                    Text(
                        cast,
                        color = Palette.TextDim,
                        fontSize = Type.caption.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = Space.l, vertical = Space.xs)
                    )
                }
            }
        }
        if (similar.isNotEmpty()) {
            item(key = "similar-title") { SectionTitle("أفلام مشابهة") }
            item(key = "similar") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Space.l),
                    horizontalArrangement = Arrangement.spacedBy(Space.m)
                ) {
                    items(similar, key = { "sim" + it.id }) { other ->
                        Box(Modifier.width(118.dp)) {
                            PosterCard(
                                title = other.name,
                                icon = other.icon,
                                subtitle = other.rating,
                                onClick = {}
                            )
                        }
                    }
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
        SeriesDetailScreen(
            state,
            series,
            onBack = { selectedSeries = null },
            onPlay = onPlay,
            onOpenCategory = { id, name ->
                selectedSeries = null
                selectedCategory = Category(id, name)
            }
        )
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
        if (shows.isEmpty() && state.catalogueBusy) {
            SkeletonGrid()
        } else if (shows.isEmpty()) {
            EmptyBox("مفيش مسلسلات في التصنيف ده")
        } else {
            var sort by remember { mutableStateOf(GridSort.Default) }
            SortBar(sort = sort, onSort = { sort = it })
            val shown = remember(shows, sort) { ordered(shows, sort, { it.name }, { it.rating }) }
            BoxWithConstraints(Modifier.fillMaxSize()) {
            val gap = Grid.gap(maxWidth)
            LazyVerticalGrid(
                columns = GridCells.Adaptive(Grid.minPoster(maxWidth)),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Space.l, end = Space.l, top = Space.s, bottom = Grid.scrollBottom(false)),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                items(shown, key = { it.id }) { item ->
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
}

/**
 * Series detail. Two steps, exactly as he described: first the seasons as cards,
 * tap one to enter its episodes, and system back from the episodes returns to the
 * season cards, then back again to the series list.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeriesDetailScreen(
    state: AppState,
    series: SeriesItem,
    onBack: () -> Unit,
    onPlay: (PlayRequest) -> Unit,
    startSeason: Int? = null,
    episodesOverride: List<Episode>? = null,
    detailsOverride: TitleDetails? = null,
    onOpenCategory: ((String, String) -> Unit)? = null
) {
    var episodes by remember(series.id) { mutableStateOf<List<Episode>?>(null) }
    var error by remember(series.id) { mutableStateOf<String?>(null) }
    var reload by remember(series.id) { mutableStateOf(0) }
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val landscape = configuration.screenWidthDp > configuration.screenHeightDp
    var openSeason by remember(series.id) { mutableStateOf<Int?>(startSeason) }
    var details by remember(series.id) { mutableStateOf<TitleDetails?>(detailsOverride) }
    LaunchedEffect(series.id) {
        if (detailsOverride != null) {
            details = detailsOverride
            return@LaunchedEffect
        }
        state.seriesDetails(series.id) { loaded, _ -> if (loaded != null) details = loaded }
    }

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
        CategoryChips(
            ids = details?.categoryIds.orEmpty(),
            names = details?.categoryNames.orEmpty(),
            lookup = state.seriesCats,
            onOpen = onOpenCategory
        )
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
                                .height(if (landscape) 180.dp else 230.dp)
                        ) {
                            val backdrop = details?.backdrop ?: details?.poster ?: series.cover
                            if (backdrop.isNullOrBlank()) {
                                HeroFallback(series.name, details?.rating ?: series.rating, null, if (landscape) 180 else 230)
                            } else {
                                AsyncImage(
                                    model = backdrop,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color(0x33000000), Color(0x99000000), Color(0xF20A0C10))
                                            )
                                        )
                                )
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(Space.l)
                                ) {
                                    Text(
                                        series.name,
                                        color = Palette.Text,
                                        fontSize = Type.title.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(Space.xs))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val rating = details?.rating ?: series.rating
                                        if (!rating.isNullOrBlank()) {
                                            Text("★ " + rating, color = Palette.Gold, fontSize = Type.label.sp, fontWeight = FontWeight.Bold)
                                            Spacer(Modifier.width(Space.m))
                                        }
                                        Text(
                                            seasons.size.toString() + " مواسم · " + list.size + " حلقة",
                                            color = Palette.TextDim,
                                            fontSize = Type.caption.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                    val plot = details?.plot
                    if (!plot.isNullOrBlank()) {
                        item(key = "plot") {
                            Column(Modifier.padding(horizontal = Space.l)) {
                                SectionTitle("القصة")
                                Text(
                                    plot,
                                    color = Palette.TextDim,
                                    fontSize = Type.body.sp,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = Space.l, vertical = Space.xs)
                                )
                            }
                        }
                    }
                    val cast = details?.cast
                    if (!cast.isNullOrBlank()) {
                        item(key = "cast") {
                            Column(Modifier.padding(horizontal = Space.l, vertical = Space.s)) {
                                SectionTitle("طاقم العمل")
                                Text(
                                    cast,
                                    color = Palette.TextDim,
                                    fontSize = Type.caption.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = Space.l, vertical = Space.xs)
                                )
                            }
                        }
                    }
                    item(key = "seasons-title") {
                        Spacer(Modifier.height(Space.m))
                        SectionTitle("المواسم")
                    }
                    item(key = "seasons") {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Space.l),
                            horizontalArrangement = Arrangement.spacedBy(Space.m),
                            verticalArrangement = Arrangement.spacedBy(Space.m)
                        ) {
                            seasons.keys.forEach { season ->
                                SeasonCard(
                                    label = "الموسم " + season,
                                    count = seasons[season]?.size ?: 0,
                                    selected = false,
                                    onClick = { openSeason = season },
                                    width = 132
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                val seasonEpisodes = seasons[current].orEmpty()
                // Rebuild the whole list when the season changes, so the episodes under
                // the season cards are always the ones for the season that is selected.
                key(current) {
                    LazyColumn(contentPadding = PaddingValues(bottom = Space.xxl)) {
                        item(key = "season-switch") {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Space.l),
                                horizontalArrangement = Arrangement.spacedBy(Space.m),
                                verticalArrangement = Arrangement.spacedBy(Space.m)
                            ) {
                                seasons.keys.forEach { season ->
                                    SeasonCard(
                                        label = "الموسم " + season,
                                        count = seasons[season]?.size ?: 0,
                                        selected = season == current,
                                        onClick = { openSeason = season },
                                        width = 132
                                    )
                                }
                            }
                        }
                        item(key = "episodes-title") {
                            Spacer(Modifier.height(Space.s))
                            SectionTitle(
                                "حلقات الموسم " + current + " (" + seasonEpisodes.size + ")",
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
                        items(seasonEpisodes, key = { it.id }) { episode ->
                            val episodeKey = "episode:" + episode.id
                            EpisodeCard(
                                number = episode.number,
                                title = episode.title,
                                subtitle = "م" + episode.season + " · ح" + episode.number,
                                progress = progressFraction(state, episodeKey),
                                onClick = {
                                    onPlay(
                                        PlayRequest(
                                            url = state.streamUrl("episode", episode.id, episode.ext),
                                            title = series.name,
                                            subtitle = "م" + episode.season + " ح" + episode.number,
                                            kind = "episode",
                                            key = episodeKey,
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

/** What the search field is allowed to look through, decided by where it was opened. */
enum class SearchScope(val label: String) {
    All("الكل"),
    Live("قنوات"),
    Films("أفلام"),
    Series("مسلسلات")
}

@Composable
fun SearchTab(state: AppState, onPlay: (PlayRequest) -> Unit, scope: SearchScope = SearchScope.All) {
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
            placeholder = {
                Text(
                    when (scope) {
                        SearchScope.All -> "ابحث عن قناة أو فيلم أو مسلسل"
                        SearchScope.Live -> "ابحث عن قناة"
                        SearchScope.Films -> "ابحث عن فيلم"
                        SearchScope.Series -> "ابحث عن مسلسل"
                    }
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(Radius.m),
            modifier = Modifier
                .fillMaxWidth()
                .padding(Space.l)
        )
        Text(
            "بتبحث في: " + scope.label,
            color = Palette.TextFaint,
            fontSize = Type.caption.sp,
            modifier = Modifier.padding(start = Space.l, bottom = Space.s)
        )
        val term = query.trim()
        if (term.length < 2) {
            val recent = remember(scope) {
                state.recentSearches()
                    .filter { entry ->
                        val tag = entry.substringBefore("|", "")
                        if (entry.contains("|")) tag == scope.name
                        else scope == SearchScope.All
                    }
                    .map { it.substringAfter("|") }
            }
            if (recent.isEmpty()) {
                EmptyBox("اكتب حرفين على الأقل")
            } else {
                Column(Modifier.padding(horizontal = Space.l)) {
                    SectionTitle(
                        "بحث سابق",
                        trailing = {
                            Text(
                                "مسح",
                                color = Palette.TextDim,
                                fontSize = Type.caption.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(Radius.s))
                                    .clickable {
                                        state.clearRecentSearches()
                                        query = ""
                                    }
                                    .padding(Space.s)
                            )
                        }
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Space.s),
                        verticalArrangement = Arrangement.spacedBy(Space.s)
                    ) {
                        recent.forEach { saved ->
                            Pill(text = saved, selected = false, onClick = { query = saved })
                        }
                    }
                }
            }
            return@Column
        }
        val channels = remember(term, state.live, scope) {
            if (scope == SearchScope.All || scope == SearchScope.Live) {
                state.live.filter { it.name.contains(term, true) }.take(60)
            } else {
                emptyList()
            }
        }
        val movies = remember(term, state.vod, scope) {
            if (scope == SearchScope.All || scope == SearchScope.Films) {
                state.vod.filter { it.name.contains(term, true) }.take(60)
            } else {
                emptyList()
            }
        }
        val shows = remember(term, state.series, scope) {
            if (scope == SearchScope.All || scope == SearchScope.Series) {
                state.series.filter { it.name.contains(term, true) }.take(60)
            } else {
                emptyList()
            }
        }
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
                            state.addRecentSearch(scope.name + "|" + term)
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
                        onClick = {
                            state.addRecentSearch(scope.name + "|" + term)
                            openSeries = show
                        }
                    )
                }
            }
        }
    }
}
