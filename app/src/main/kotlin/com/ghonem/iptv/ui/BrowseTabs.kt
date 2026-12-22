package com.ghonem.iptv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ghonem.iptv.R
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Category
import com.ghonem.iptv.data.Episode
import com.ghonem.iptv.data.FavEntry
import com.ghonem.iptv.data.LiveChannel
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

/**
 * The one favourite control that says what it does: an outlined star and "أضف إلى المفضلة" when
 * the title is not in the list, a filled star and "في المفضلة" when it is. A bare star beside a
 * play button did not say anything on a phone.
 */
@Composable
private fun FavouriteButton(fav: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(Radius.m)
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(if (fav) Palette.Violet.copy(alpha = 0.16f) else Palette.Surface)
            .border(1.dp, if (fav) Palette.Violet.copy(alpha = 0.65f) else Palette.SurfaceHigh, shape)
            .tvClickable(onClick = onClick)
            .padding(horizontal = Space.l),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            if (fav) "★" else "☆",
            color = if (fav) Palette.Violet else Palette.TextDim,
            fontSize = 18.sp
        )
        Spacer(Modifier.width(Space.s))
        Text(
            stringResource(if (fav) R.string.fav_in else R.string.fav_add),
            color = if (fav) Palette.Violet else Palette.Text,
            fontSize = Type.label.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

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

/** "S2 E5" for an episode, from resources. */
private fun episodeLabel(context: android.content.Context, episode: Episode): String =
    context.getString(R.string.episode_short, episode.season, episode.number)

private fun progressLabel(context: android.content.Context, entry: ProgressEntry): String {
    if (entry.durMs <= 0L) return context.getString(R.string.just_started)
    val percent = ((entry.posMs * 100) / entry.durMs).toInt().coerceIn(0, 100)
    return context.getString(R.string.reached_percent, percent)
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
fun LiveTab(state: AppState, onPlay: (PlayRequest) -> Unit, initialCategory: Category? = null) {
    // The live list is fetched when this section is opened, not at launch.
    androidx.compose.runtime.LaunchedEffect(Unit) { state.ensureLive() }
    var selected by remember { mutableStateOf<Category?>(initialCategory) }
    val category = selected
    val tabHeader = LocalTabHeaderState.current
    androidx.compose.runtime.SideEffect { tabHeader.value = category != null }
    if (category == null) {
        CategoryGrid(
            categories = state.liveCats,
            busy = state.catalogueBusy,
            error = state.catalogueError,
            empty = stringResource(R.string.empty_categories),
            onRetry = { state.loadCatalogue() },
            isLocked = { state.isCategoryLocked(it.id) },
            unlockWith = { entered ->
                if (state.checkParentalPin(entered)) {
                    state.parentalUnlocked = true
                    true
                } else {
                    false
                }
            },
            onOpen = { selected = it }
        )
        return
    }
    BackHandler { selected = null }
    val channels = remember(category.id, state.live) { state.live.filter { it.categoryId == category.id } }
    var guideOpen by remember { mutableStateOf(false) }
    var askPinFor by remember { mutableStateOf<LiveChannel?>(null) }
    if (guideOpen) {
        GuideScreen(state, channels, category.name, onBack = { guideOpen = false }, onPlay = onPlay)
        return
    }
    val pending = askPinFor
    if (pending != null) {
        PinPrompt(
            onDismiss = { askPinFor = null },
            onSubmit = { pin ->
                if (state.checkParentalPin(pin)) {
                    state.parentalUnlocked = true
                    askPinFor = null
                    true
                } else {
                    false
                }
            }
        )
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.nav_live) + " · " + category.name, onBack = { selected = null }, compact = true)
        if (state.weakDetected && !state.weakBannerDismissed && !state.weakMode) {
            WeakBanner(
                onEnable = { state.enableWeakMode() },
                onDismiss = { state.dismissWeakBanner() }
            )
        }
        if (state.epgOn) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Space.l, vertical = Space.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.guide_open),
                    color = Palette.Violet,
                    fontSize = Type.label.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(Radius.s))
                        .tvClickable { state.ensureEpg(true); guideOpen = true }
                        .padding(horizontal = Space.m, vertical = Space.xs)
                )
                Spacer(Modifier.weight(1f))
                val sample = channels.firstOrNull()
                val now = sample?.let { state.nowNext(it).first }
                if (now != null) {
                    Text(
                        now.title,
                        color = Palette.TextDim,
                        fontSize = Type.caption.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (channels.isEmpty()) {
            EmptyBox(stringResource(R.string.empty_channels_category))
        } else {
            ChannelCardGrid(
                channels = channels,
                lockedOf = { state.isChannelLocked(it.id.toString()) },
                favOf = { state.isFavourite("live:" + it.id) },
                onFav = { channel ->
                    val key = "live:" + channel.id
                    state.toggleFavourite(
                        FavEntry(key, "live", channel.name, category.name, channel.icon, channel.id.toString(), "")
                    )
                },
                onOpen = { channel ->
                    val key = "live:" + channel.id
                    if (state.isChannelLocked(channel.id.toString())) {
                        askPinFor = channel
                    } else {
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
                }
            )
        }
    }
}

@Composable
fun VodTab(state: AppState, onPlay: (PlayRequest) -> Unit) {
    androidx.compose.runtime.LaunchedEffect(Unit) { state.ensureVod() }
    var selected by remember { mutableStateOf<Category?>(null) }
    var detail by remember { mutableStateOf<VodItem?>(null) }
    val tabHeaderVod = LocalTabHeaderState.current
    androidx.compose.runtime.SideEffect { tabHeaderVod.value = selected != null }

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
            Box(Modifier.weight(1f)) {
                CategoryGrid(
                    categories = state.vodCats,
                    busy = state.catalogueBusy,
                    error = state.catalogueError,
                    empty = stringResource(R.string.empty_movie_categories),
                    onRetry = { state.loadCatalogue() },
            isLocked = { state.isCategoryLocked(it.id) },
            unlockWith = { entered ->
                if (state.checkParentalPin(entered)) {
                    state.parentalUnlocked = true
                    true
                } else {
                    false
                }
            },
                    onOpen = { selected = it }
                )
            }
        }
        return
    }
    BackHandler { selected = null }
    val movies = remember(category.id, state.vod) { state.vod.filter { it.categoryId == category.id } }
    var sort by remember { mutableStateOf(0) }
    val ordered = remember(sort, movies) { orderBy(movies, sort, { it.name }, { it.rating }) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.nav_movies) + " · " + category.name, onBack = { selected = null }, compact = true)
        if (movies.isEmpty()) {
            EmptyBox(stringResource(R.string.empty_movies_category))
        } else {
            SortBar(selected = sort, onSelect = { sort = it })
            MoviePosterGrid(state = state, movies = ordered, category = category, onOpen = { detail = it })
        }
    }
}

/** The three orders he can pick for a grid: as the panel sent it, by name, by rating. */
@Composable
private fun sortLabels(): List<String> = listOf(
    stringResource(R.string.sort_default),
    stringResource(R.string.sort_alpha),
    stringResource(R.string.sort_rating)
)

@Composable
private fun SortBar(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.l, vertical = Space.xs),
        horizontalArrangement = Arrangement.spacedBy(Space.s)
    ) {
        sortLabels().forEachIndexed { index, label ->
            Pill(text = label, selected = index == selected, onClick = { onSelect(index) })
        }
    }
}

private fun ratingValue(raw: String?): Double = raw?.replace(",", ".")?.toDoubleOrNull() ?: 0.0

private fun <T> orderBy(items: List<T>, index: Int, name: (T) -> String, rating: (T) -> String?): List<T> =
    when (index) {
        1 -> items.sortedBy { name(it) }
        2 -> items.sortedByDescending { ratingValue(rating(it)) }
        else -> items
    }

/** Three-across poster grid for films, with skeletons while the catalogue loads. */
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
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val gap = Grid.gap(maxWidth)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(Grid.minPoster(maxWidth, maxHeight)),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Space.l,
            end = Space.l,
            top = if (maxWidth > maxHeight) 0.dp else Space.s,
            bottom = if (maxWidth > maxHeight) Space.l else Grid.scrollBottom(false)
        ),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(gap)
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
                onClick = { onOpen(item) },
                progress = progressFraction(state, key)
            )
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
    onPlay: (PlayRequest) -> Unit,
    detailsOverride: TitleDetails? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var details by remember(movie.id) { mutableStateOf<TitleDetails?>(detailsOverride) }
    LaunchedEffect(movie.id) {
        if (detailsOverride != null) {
            details = detailsOverride
            return@LaunchedEffect
        }
        state.vodDetails(movie.id) { loaded, _ -> if (loaded != null) details = loaded }
    }
    val key = "movie:" + movie.id
    // The app bar above steps aside while this screen is on top.
    androidx.compose.runtime.DisposableEffect(Unit) {
        state.detailOpen = true
        onDispose { state.detailOpen = false }
    }
    val fav = state.isFavourite(key)
    val resume = state.progressList.firstOrNull { it.key == key }
    val backdrop = details?.backdrop ?: details?.poster ?: movie.icon
    val poster = details?.poster ?: movie.icon
    val rating = details?.rating ?: movie.rating
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val landscape = configuration.screenWidthDp > configuration.screenHeightDp
    // The artwork is a banner, not a poster wall: a small poster beside the title, so the play
    // row and the details start high on the screen. The height follows the shorter side of the
    // screen, so it stays small on a phone in both orientations and grows on a TV, where the
    // screen is far bigger and the viewer sits much further away.
    val shortSide = minOf(configuration.screenWidthDp, configuration.screenHeightDp)
    val heroHeight = (shortSide * 0.20f).dp.coerceIn(76.dp, 200.dp)
    val posterHeight = heroHeight * 0.82f
    val posterWidth = posterHeight * 0.68f
    val similar = remember(movie.id, state.vod) {
        state.vod.filter { it.categoryId == movie.categoryId && it.id != movie.id }.take(14)
    }

    Column(Modifier.fillMaxSize()) {
        // One slim row carries what the top used to spend three blocks and a gap on: the back
        // arrow, the title and the category chip. Home already clears the status bar for the
        // whole column, so this header must not clear it again, and the backdrop starts
        // directly under it.
        ScreenHeader(
            movie.name,
            onBack = onBack,
            topInset = false,
            compact = landscape,
            trailing = if (category.isNotBlank()) {
                { Pill(text = category, selected = false, compact = landscape, onClick = onBack) }
            } else {
                null
            }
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
                    HeroFallback(movie.name, rating, category, heroHeight.value.toInt(), showText = false)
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
                    // fillMaxWidth is what keeps the poster inside the screen: without it the row
                    // measured its weighted title column against an unbounded width, pushed the
                    // poster past the right edge and let the title run under it.
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(Space.l),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .width(posterWidth)
                            .height(posterHeight)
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
                                Text("★ " + rating, color = Palette.Violet, fontSize = Type.label.sp, fontWeight = FontWeight.Bold)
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
                        text = if (resume != null) {
                            context.getString(R.string.resume_from, progressLabel(context, resume))
                        } else {
                            stringResource(R.string.play_movie)
                        },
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
                        .tvClickable {
                            state.toggleFavourite(
                                FavEntry(key, "movie", movie.name, category, movie.icon, movie.id.toString(), movie.ext)
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (fav) "★" else "☆", color = if (fav) Palette.Violet else Palette.TextDim, fontSize = 22.sp)
                }
            }
        }
        val plot = details?.plot
        if (!plot.isNullOrBlank()) {
            item(key = "plot") {
                Column(Modifier.padding(horizontal = Space.l)) {
                    SectionTitle(stringResource(R.string.story))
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
                    SectionTitle(stringResource(R.string.cast))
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
            item(key = "similar-title") { SectionTitle(stringResource(R.string.similar_movies)) }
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
    androidx.compose.runtime.LaunchedEffect(Unit) { state.ensureSeries() }
    var selectedCategory by remember { mutableStateOf<Category?>(null) }
    val tabHeaderSeries = LocalTabHeaderState.current
    androidx.compose.runtime.SideEffect { tabHeaderSeries.value = selectedCategory != null }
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
            empty = stringResource(R.string.empty_series_categories),
            onRetry = { state.loadCatalogue() },
            isLocked = { state.isCategoryLocked(it.id) },
            unlockWith = { entered ->
                if (state.checkParentalPin(entered)) {
                    state.parentalUnlocked = true
                    true
                } else {
                    false
                }
            },
            onOpen = { selectedCategory = it }
        )
        return
    }
    BackHandler { selectedCategory = null }
    val shows = remember(category.id, state.series) { state.series.filter { it.categoryId == category.id } }
    var sort by remember { mutableStateOf(0) }
    val ordered = remember(sort, shows) { orderBy(shows, sort, { it.name }, { it.rating }) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.nav_series) + " · " + category.name, onBack = { selectedCategory = null }, compact = true)
        if (shows.isEmpty() && state.catalogueBusy) {
            SkeletonGrid()
        } else if (shows.isEmpty()) {
            EmptyBox(stringResource(R.string.empty_series_category))
        } else {
            SortBar(selected = sort, onSelect = { sort = it })
            BoxWithConstraints(Modifier.fillMaxSize()) {
            val gap = Grid.gap(maxWidth)
            LazyVerticalGrid(
                columns = GridCells.Adaptive(Grid.minPoster(maxWidth, maxHeight)),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
            start = Space.l,
            end = Space.l,
            top = if (maxWidth > maxHeight) 0.dp else Space.s,
            bottom = if (maxWidth > maxHeight) Space.l else Grid.scrollBottom(false)
        ),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                items(ordered, key = { it.id }) { item ->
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
    detailsOverride: TitleDetails? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var episodes by remember(series.id) { mutableStateOf<List<Episode>?>(null) }
    var error by remember(series.id) { mutableStateOf<String?>(null) }
    var reload by remember(series.id) { mutableStateOf(0) }
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val landscape = configuration.screenWidthDp > configuration.screenHeightDp
    // Smaller than the film's banner: a series has seasons and episodes under it.
    val seriesBanner = (minOf(configuration.screenWidthDp, configuration.screenHeightDp) * 0.17f)
        .dp.coerceIn(64.dp, 180.dp)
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

    androidx.compose.runtime.DisposableEffect(Unit) {
        state.detailOpen = true
        onDispose { state.detailOpen = false }
    }
    val categoryName = state.seriesCats.firstOrNull { it.id == series.categoryId }?.name
    val seriesKey = "series:" + series.id
    val seriesFav = state.isFavourite(seriesKey)
    Column(Modifier.fillMaxSize()) {
        // Same slim top as the film screen: back arrow, title and category in one row.
        ScreenHeader(
            series.name,
            onBack = onBack,
            topInset = false,
            compact = landscape,
            trailing = if (!categoryName.isNullOrBlank()) {
                { Pill(text = categoryName ?: "", selected = false, compact = landscape, onClick = onBack) }
            } else {
                null
            }
        )
        // Under the header, so it is there whether a season is open or not.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.l, vertical = Space.xs)
        ) {
            FavouriteButton(fav = seriesFav, onClick = {
                state.toggleFavourite(
                    FavEntry(seriesKey, "series", series.name, categoryName.orEmpty(), series.cover, series.id.toString(), "")
                )
            })
        }
        when {
            failure != null -> ErrorBox(failure, onRetry = { reload = reload + 1 })
            list == null -> LoadingBox(stringResource(R.string.loading_episodes))
            list.isEmpty() -> EmptyBox(stringResource(R.string.empty_episodes))
            current == null -> {
                LazyColumn(contentPadding = PaddingValues(bottom = Space.xxl)) {
                    item(key = "cover") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                // A banner, not a wall, and sized off the screen like the film's:
                                // the seasons and the episodes below it have to be usable
                                // without scrolling.
                                .height(seriesBanner)
                        ) {
                            val backdrop = details?.backdrop ?: details?.poster ?: series.cover
                            if (backdrop.isNullOrBlank()) {
                                HeroFallback(
                                    series.name,
                                    details?.rating ?: series.rating,
                                    null,
                                    seriesBanner.value.toInt(),
                                    showText = false
                                )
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
                                            Text("★ " + rating, color = Palette.Violet, fontSize = Type.label.sp, fontWeight = FontWeight.Bold)
                                            Spacer(Modifier.width(Space.m))
                                        }
                                        Text(
                                            context.getString(R.string.seasons_and_episodes, seasons.size.toString(), list.size.toString()),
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
                                SectionTitle(stringResource(R.string.story))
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
                                SectionTitle(stringResource(R.string.cast))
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
                        SectionTitle(stringResource(R.string.seasons))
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
                                    label = context.getString(R.string.season_n, season),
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
                                        label = context.getString(R.string.season_n, season),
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
                                context.getString(R.string.season_episodes, current, seasonEpisodes.size),
                                trailing = {
                                    Text(
                                        stringResource(R.string.all_seasons),
                                        color = Palette.Violet,
                                        fontSize = Type.caption.sp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(Radius.s))
                                            .tvClickable { openSeason = null }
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
                                subtitle = context.getString(R.string.episode_short, episode.season, episode.number),
                                progress = progressFraction(state, episodeKey),
                                onClick = {
                                    onPlay(
                                        PlayRequest(
                                            url = state.streamUrl("episode", episode.id, episode.ext),
                                            title = series.name,
                                            subtitle = episodeLabel(context, episode),
                                            kind = "episode",
                                            key = episodeKey,
                                            icon = episode.icon ?: series.cover,
                                            id = episode.id,
                                            ext = episode.ext,
                                            seriesId = series.id,
                                            season = episode.season,
                                            number = episode.number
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
    // A series has no single stream: tapping one in the list opens the series, exactly as
    // tapping it in the series tab does.
    var openSeries by remember { mutableStateOf<SeriesItem?>(null) }
    val seriesToOpen = openSeries
    if (seriesToOpen != null) {
        BackHandler { openSeries = null }
        SeriesDetailScreen(state, seriesToOpen, onBack = { openSeries = null }, onPlay = onPlay)
        return
    }
    Column(Modifier.fillMaxSize()) {
        // The page header already says المفضلة.
        if (state.favList.isEmpty()) {
            EmptyBox(stringResource(R.string.favourites_empty))
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = Space.xxl)) {
                items(state.favList, key = { it.key }) { entry ->
                    ChannelRow(
                        name = entry.title,
                        icon = entry.icon,
                        trailing = entry.subtitle,
                        onClick = {
                            if (entry.kind == "series") {
                                val id = entry.id.toIntOrNull()
                                if (id != null) {
                                    openSeries = SeriesItem(id, entry.title, entry.icon, null, null)
                                }
                            } else {
                                onPlay(playFromFav(state, entry))
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun SearchTab(state: AppState, onPlay: (PlayRequest) -> Unit, scope: Int = 0) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scopeLabel = when (scope) {
        1 -> stringResource(R.string.tile_channels)
        2 -> stringResource(R.string.nav_movies)
        3 -> stringResource(R.string.nav_series)
        4 -> stringResource(R.string.nav_favourites)
        else -> stringResource(R.string.all_things)
    }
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
            placeholder = { Text(stringResource(R.string.search_hint)) },
            singleLine = true,
            shape = RoundedCornerShape(Radius.m),
            modifier = Modifier
                .fillMaxWidth()
                .padding(Space.l)
        )
        Text(
            context.getString(R.string.searching_in_scope, scopeLabel),
            color = Palette.TextDim,
            fontSize = Type.caption.sp,
            modifier = Modifier.padding(horizontal = Space.l)
        )
        val term = query.trim()
        LaunchedEffect(term) {
            if (term.length >= 2) state.addRecentSearch(term, scope)
        }
        if (term.length < 2) {
            val recent = remember(scope, term) { state.recentSearches(scope) }
            if (recent.isEmpty()) {
                EmptyBox(stringResource(R.string.search_min_chars))
            } else {
                Column(Modifier.padding(horizontal = Space.l)) {
                    SectionTitle(
                        stringResource(R.string.recent_searches),
                        trailing = {
                            Text(
                                stringResource(R.string.clear),
                                color = Palette.TextDim,
                                fontSize = Type.caption.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(Radius.s))
                                    .tvClickable {
                                        state.clearRecentSearches(scope)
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
            if (scope == 0 || scope == 1) state.live.filter { it.name.contains(term, true) }.take(60) else emptyList()
        }
        val movies = remember(term, state.vod, scope) {
            if (scope == 0 || scope == 2) state.vod.filter { it.name.contains(term, true) }.take(60) else emptyList()
        }
        val shows = remember(term, state.series, scope) {
            if (scope == 0 || scope == 3) state.series.filter { it.name.contains(term, true) }.take(60) else emptyList()
        }
        if (channels.isEmpty() && movies.isEmpty() && shows.isEmpty()) {
            EmptyBox(stringResource(R.string.empty_search))
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Space.xxl)) {
            if (channels.isNotEmpty()) {
                item(key = "head-live") { SectionTitle(stringResource(R.string.tile_channels)) }
                items(channels, key = { "live-" + it.id }) { channel ->
                    ChannelRow(
                        name = channel.name,
                        icon = channel.icon,
                        onClick = {
                            onPlay(
                                PlayRequest(
                                    url = state.streamUrl("live", channel.id.toString(), ""),
                                    title = channel.name,
                                    subtitle = context.getString(R.string.nav_live),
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
                item(key = "head-movies") { SectionTitle(stringResource(R.string.nav_movies)) }
                items(movies, key = { "movie-" + it.id }) { item ->
                    ChannelRow(
                        name = item.name,
                        icon = item.icon,
                        trailing = item.rating,
                        onClick = {
                            state.addRecentSearch(term)
                            onPlay(
                                PlayRequest(
                                    url = state.streamUrl("movie", item.id.toString(), item.ext),
                                    title = item.name,
                                    subtitle = context.getString(R.string.kind_movie),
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
                item(key = "head-series") { SectionTitle(stringResource(R.string.nav_series)) }
                items(shows, key = { "series-" + it.id }) { show ->
                    ChannelRow(
                        name = show.name,
                        icon = show.cover,
                        trailing = show.rating,
                        onClick = {
                            state.addRecentSearch(term)
                            openSeries = show
                        }
                    )
                }
            }
        }
    }
}
