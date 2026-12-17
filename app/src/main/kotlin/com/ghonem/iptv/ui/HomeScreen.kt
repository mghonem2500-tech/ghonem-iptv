package com.ghonem.iptv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghonem.iptv.R
import com.ghonem.iptv.data.AppState
import kotlinx.coroutines.delay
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

private class NavItem(@androidx.annotation.StringRes val titleRes: Int, val icon: ImageVector)

private val navItems = listOf(
    NavItem(R.string.nav_home, Icons.Filled.Home),
    NavItem(R.string.nav_live, Icons.Filled.PlayArrow),
    NavItem(R.string.nav_movies, Icons.Filled.Star),
    NavItem(R.string.nav_series, Icons.Filled.List),
    NavItem(R.string.nav_favourites, Icons.Filled.Favorite)
)

@Composable
fun HomeScreen(
    state: AppState,
    onPlay: (PlayRequest) -> Unit,
    onCheckUpdate: () -> Unit = {},
    updateVersion: String? = null
) {
    var tab by remember { mutableStateOf(0) }
    var screen by remember { mutableStateOf("") }
    // On a TV the first D-pad press has to do something: focus starts on the active tab.
    val startFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(250)
        runCatching { startFocus.requestFocus() }
    }
    var profileOpen by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val compact = maxWidth > maxHeight
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = if (LocalTv.current) 24.dp else 0.dp)
    ) {
        var searching by remember { mutableStateOf(false) }
        TopBar(
            state,
            compact = compact,
            unread = state.hasUnreadNotices(),
            onSearch = { searching = true },
            onOpenNotifications = { screen = "notifications" },
            onOpenSettings = { screen = "settings" },
            onOpenProfile = { profileOpen = true }
        )
        Box(Modifier.weight(1f)) {
            if (searching) {
                SearchTab(state, scope = tab, onPlay = { searching = false; onPlay(it) })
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
        BottomBar(
            selected = if (searching) -1 else tab,
            compact = compact,
            startFocus = startFocus,
            onSelect = { searching = false; tab = it }
        )
    }
    if (screen == "notifications") {
        NotificationsScreen(
            state = state,
            updateVersion = updateVersion,
            onDownloadUpdate = onCheckUpdate,
            onBack = { screen = "" }
        )
    }
    if (screen == "settings") {
        SettingsScreen(state = state, onBack = { screen = "" })
    }
    if (profileOpen) {
        ProfileSheet(
            state = state,
            onClose = { profileOpen = false },
            onAddAccount = { profileOpen = false; state.logout() }
        )
    }
    }
}

@Composable
private fun RoundButton(
    icon: ImageVector,
    description: String,
    dot: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Palette.SurfaceHigh)
            .border(1.dp, Palette.VioletFaint, CircleShape)
            .tvClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = Palette.TextDim, modifier = Modifier.size(19.dp))
        if (dot) {
            Box(
                Modifier
                    .size(9.dp)
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFF4D5E))
            )
        }
    }
}

@Composable
private fun TopBar(
    state: AppState,
    compact: Boolean,
    unread: Boolean,
    onSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfile: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Space.l, end = Space.l, top = if (compact) Space.xs else Space.m, bottom = Space.xs)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.logo),
                contentDescription = null,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(Radius.s))
            )
            Spacer(Modifier.width(Space.s))
            Column(Modifier.weight(1f)) {
                Text(
                    "GhonemTv",
                    color = Palette.Text,
                    fontSize = Type.section.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Palette.Violet)
                    .tvClickable(onClick = onOpenProfile),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    (state.user ?: stringResource(R.string.unknown_mark)).take(1).uppercase(),
                    color = Color(0xFF12081F),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(Space.xs))
            RoundButton(Icons.Filled.Search, stringResource(R.string.search), onClick = onSearch)
            Spacer(Modifier.width(Space.xs))
            RoundButton(Icons.Filled.Notifications, stringResource(R.string.notifications), dot = unread, onClick = onOpenNotifications)
            Spacer(Modifier.width(Space.xs))
            RoundButton(Icons.Filled.Settings, stringResource(R.string.settings), onClick = onOpenSettings)
        }
        Text(
            stringResource(R.string.app_tagline),
            color = Palette.TextFaint,
            fontSize = Type.caption.sp,
            maxLines = 1,
            modifier = Modifier.padding(top = 2.dp)
        )
        if (!compact) Spacer(Modifier.height(Space.m))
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
        val errorText = state.error
        if (!errorText.isNullOrBlank()) {
            Spacer(Modifier.height(Space.s))
            Text(errorText, color = Palette.Danger, fontSize = Type.caption.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun BottomBar(
    selected: Int,
    compact: Boolean,
    startFocus: androidx.compose.ui.focus.FocusRequester,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.l, vertical = Space.xs)
            .clip(RoundedCornerShape(Radius.l))
            .background(Palette.Surface)
            .padding(vertical = if (compact) Space.xs else Space.s, horizontal = Space.s),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        navItems.forEachIndexed { index, item ->
            val active = index == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(Radius.m))
                    .background(if (active) Palette.VioletFaint else Color.Transparent)
                    .then(
                        if (index == (if (selected >= 0) selected else 0)) {
                            Modifier.focusRequester(startFocus)
                        } else {
                            Modifier
                        }
                    )
                    .tvClickable { onSelect(index) }
                    .padding(vertical = if (compact) Space.xs else Space.s),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    item.icon,
                    contentDescription = stringResource(item.titleRes),
                    tint = if (active) Palette.Violet else Palette.TextFaint,
                    modifier = Modifier.size(22.dp)
                )
                if (!compact) {
                    Spacer(Modifier.height(Space.xs))
                    Text(
                        stringResource(item.titleRes),
                        color = if (active) Palette.Violet else Palette.TextDim,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    )
                    Spacer(Modifier.height(Space.xs))
                    Box(
                        modifier = Modifier
                            .height(3.dp)
                            .width(18.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (active) Palette.Violet else Color.Transparent)
                    )
                }
            }
        }
    }
}

/** One item the hero can show. Films and series share it so the rotation is uniform. */
private data class HeroPick(
    val isSeries: Boolean,
    val id: Int,
    val ext: String,
    val name: String,
    val art: String?,
    val rating: String?
)

private const val HERO_ROTATE_MS = 7000L

/**
 * The home feed: a hero banner, continue watching, then dense poster rails for
 * films and series. This is the screen that has to feel expensive.
 */
@Composable
private fun HomeFeed(state: AppState, onPlay: (PlayRequest) -> Unit, onOpenTab: (Int) -> Unit) {
    // A rotating hero: several films, then a couple of series, one every few seconds.
    val heroPicks = remember(state.vod, state.series) {
        // Art is a bonus, not a condition: a catalogue with no poster URLs still gets a
        // hero, drawn on the gradient with the title over it.
        val films = state.vod.take(5)
            .map { HeroPick(false, it.id, it.ext, it.name, it.icon, it.rating) }
        val shows = state.series.take(3)
            .map { HeroPick(true, it.id, "", it.name, it.cover, it.rating) }
        films + shows
    }
    var heroIndex by remember(heroPicks.size) { mutableStateOf(0) }
    LaunchedEffect(heroPicks.size, heroIndex) {
        if (heroPicks.size > 1) {
            delay(HERO_ROTATE_MS)
            heroIndex = (heroIndex + 1) % heroPicks.size
        }
    }
    val heroPick = heroPicks.getOrNull(heroIndex)
    val heroMovie = if (heroPick != null && !heroPick.isSeries) {
        state.vod.firstOrNull { it.id == heroPick.id }
    } else {
        null
    }
    val heroSeries = if (heroPick != null && heroPick.isSeries) {
        state.series.firstOrNull { it.id == heroPick.id }
    } else {
        null
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val gap = Grid.gap(maxWidth)
    val landscape = maxWidth > maxHeight
    val sectionGap = if (landscape) Space.xs else Space.xl
    val heroHeight = Grid.heroHeight(maxWidth, maxHeight)
    val cardWidth = Grid.railCardWidth(maxWidth, maxHeight, Grid.minPoster(maxWidth), gap, Space.l)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Grid.scrollBottom(landscape))
    ) {
        item(key = "shortcuts") {
            CategoryTiles(onOpenTab = onOpenTab)
        }
        val heroTitle = heroMovie?.name ?: heroSeries?.name
        // In landscape the chrome is compact and rails come first: a hero would push
        // the first rail below the fold on a phone held sideways.
        if (heroTitle != null && landscape && false) {
            item(key = "hero-compact") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Space.l)
                        .clip(RoundedCornerShape(Radius.m))
                        .background(Palette.Surface)
                        .tvClickable {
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
                        }
                        .padding(Space.s),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(52.dp)
                            .height(78.dp)
                            .clip(RoundedCornerShape(Radius.s))
                            .background(Palette.SurfaceHigh)
                    ) {
                        val art = heroMovie?.icon ?: heroSeries?.cover
                        if (!art.isNullOrBlank()) {
                            AsyncImage(
                                model = art,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Spacer(Modifier.width(Space.m))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.featured_movie), color = Palette.Violet, fontSize = Type.caption.sp, fontWeight = FontWeight.Bold)
                        Text(
                            heroTitle,
                            color = Palette.Text,
                            fontSize = Type.section.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val heroRating = heroMovie?.rating ?: heroSeries?.rating
                        if (!heroRating.isNullOrBlank()) {
                            Text("★ " + heroRating, color = Palette.Violet, fontSize = Type.caption.sp)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .width(92.dp)
                            .clip(RoundedCornerShape(Radius.pill))
                            .background(Palette.Violet),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(stringResource(R.string.watch_now), color = Color(0xFF12081F), fontSize = Type.caption.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (heroTitle != null && !landscape) {
            item(key = "hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroHeight)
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
                    } else {
                        // No poster on the panel: a violet wash instead of an empty box.
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF2A1B4D), Color(0xFF120C22), Color(0xFF07060C))
                                    )
                                )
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
                                    1f to Color(0xFF07060C)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(Space.l)
                    ) {
                        Text(
                            if (heroMovie != null) stringResource(R.string.featured_movie) else stringResource(R.string.featured_series),
                            color = Palette.Violet,
                            fontSize = Type.caption.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(Space.xs))
                        Text(
                            heroTitle,
                            color = Palette.Text,
                            fontSize = if (landscape) Type.title.sp else Type.display.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(Space.xs))
                        val heroRating = heroMovie?.rating ?: heroSeries?.rating
                        if (!heroRating.isNullOrBlank()) {
                            Text("★ " + heroRating, color = Palette.Violet, fontSize = Type.label.sp, fontWeight = FontWeight.Bold)
                        }
                        if (heroPicks.size > 1) {
                            Spacer(Modifier.height(Space.s))
                            Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                                heroPicks.forEachIndexed { index, _ ->
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(RoundedCornerShape(Radius.pill))
                                            .background(
                                                if (index == heroIndex) Palette.Violet
                                                else Color(0x66FFFFFF)
                                            )
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(Radius.pill))
                                .background(Palette.Violet)
                                .padding(horizontal = Space.m, vertical = 4.dp)
                        ) {
                            Text(
                                stringResource(R.string.exclusive_badge),
                                color = Color(0xFF12081F),
                                fontSize = Type.caption.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(Space.m))
                        Box(
                            modifier = Modifier
                                .height(if (landscape) 34.dp else 38.dp)
                                .width(if (landscape) 108.dp else 120.dp)
                                .clip(RoundedCornerShape(Radius.pill))
                                .background(Palette.Violet)
                                .tvClickable {
                                    if (heroMovie == null && heroSeries != null) {
                                        onOpenTab(3)
                                    } else if (heroMovie != null) {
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
                            Text(stringResource(R.string.play_now), color = Color(0xFF12081F), fontSize = Type.label.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        if (state.vod.isNotEmpty()) {
            item(key = "films-title") {
                Spacer(Modifier.height(sectionGap))
                SectionTitle(stringResource(R.string.nav_movies), trailing = {
                    Text(
                        stringResource(R.string.show_all),
                        color = Palette.Violet,
                        fontSize = Type.caption.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(Radius.s))
                            .tvClickable { onOpenTab(2) }
                            .padding(Space.s)
                    )
                })
            }
            item(key = "films") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Space.l),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    items(state.vod.take(20), key = { "m" + it.id }) { item ->
                        Box(Modifier.width(cardWidth)) {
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
                Spacer(Modifier.height(sectionGap))
                SectionTitle(stringResource(R.string.nav_series), trailing = {
                    Text(
                        stringResource(R.string.show_all),
                        color = Palette.Violet,
                        fontSize = Type.caption.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(Radius.s))
                            .tvClickable { onOpenTab(3) }
                            .padding(Space.s)
                    )
                })
            }
            item(key = "series") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Space.l),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    items(state.series.take(20), key = { "s" + it.id }) { item ->
                        Box(Modifier.width(cardWidth)) {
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
            Spacer(Modifier.height(sectionGap))
            SectionTitle(stringResource(R.string.categories), trailing = {
                Text(
                    stringResource(R.string.show_all),
                    color = Palette.Violet,
                    fontSize = Type.caption.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(Radius.s))
                        .tvClickable { onOpenTab(1) }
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
                    Box(Modifier.width(cardWidth * 1.15f)) {
                        CategoryCard(category.name, onClick = {})
                    }
                }
            }
        }
        val recent = state.progressList.take(12)
        if (recent.isNotEmpty()) {
            item(key = "continue-title") {
                Spacer(Modifier.height(sectionGap))
                SectionTitle(stringResource(R.string.continue_watching))
            }
            item(key = "continue") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Space.l),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    items(recent, key = { it.key }) { entry ->
                        Box(Modifier.width(cardWidth)) {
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
}

@Composable
fun CategoryGrid(
    categories: List<Category>,
    busy: Boolean,
    error: String?,
    empty: String,
    onRetry: () -> Unit,
    isLocked: (Category) -> Boolean = { false },
    unlockWith: (String) -> Boolean = { false },
    onOpen: (Category) -> Unit
) {
    var lockedCategory by remember { mutableStateOf<Category?>(null) }
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    when {
        categories.isNotEmpty() -> BoxWithConstraints(Modifier.fillMaxSize()) {
            val gap = Grid.gap(maxWidth)
            LazyVerticalGrid(
                columns = GridCells.Adaptive(Grid.minCategory(maxWidth)),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Space.l, end = Space.l, top = Space.s, bottom = Space.xl),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                items(categories, key = { it.id }) { category ->
                    CategoryCard(category.name, onClick = {
                        if (isLocked(category)) {
                            pin = ""
                            wrong = false
                            lockedCategory = category
                        } else {
                            onOpen(category)
                        }
                    })
                }
            }
        }
        busy -> SkeletonGrid()
        error != null -> ErrorBox(error, onRetry)
        else -> EmptyBox(empty)
    }
    val pending = lockedCategory
    if (pending != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { lockedCategory = null },
            title = { Text(stringResource(R.string.set_pin)) },
            text = {
                Column {
                    Text(pending.name, color = Palette.TextDim, fontSize = 13.sp)
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) { pin = it; wrong = false } },
                        label = { Text(stringResource(R.string.pin_four_digits)) },
                        singleLine = true
                    )
                    if (wrong) Text(stringResource(R.string.pin_wrong), color = Palette.Danger, fontSize = 12.sp)
                }
            },
            confirmButton = {
                Text(
                    stringResource(R.string.open),
                    color = Palette.Violet,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .tvClickable {
                            if (unlockWith(pin)) {
                                lockedCategory = null
                                onOpen(pending)
                            } else {
                                wrong = true
                            }
                        }
                        .padding(12.dp)
                )
            },
            dismissButton = {
                Text(
                    stringResource(R.string.cancel),
                    color = Palette.TextDim,
                    modifier = Modifier.tvClickable { lockedCategory = null }.padding(12.dp)
                )
            }
        )
    }
}

/** The four tiles under the header: المفضلة، قنوات، مسلسلات، أفلام. */
@Composable
private fun CategoryTiles(onOpenTab: (Int) -> Unit) {
    val tiles = listOf(
        Triple(stringResource(R.string.nav_favourites), "★", 4),
        Triple(stringResource(R.string.tile_channels), "▤", 1),
        Triple(stringResource(R.string.nav_series), "❐", 3),
        Triple(stringResource(R.string.nav_movies), "▶", 2)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.l, vertical = Space.s),
        horizontalArrangement = Arrangement.spacedBy(Space.s)
    ) {
        tiles.forEach { tile ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(Radius.m))
                    .background(Palette.Surface)
                    .border(1.dp, Palette.VioletFaint, RoundedCornerShape(Radius.m))
                    .tvClickable { onOpenTab(tile.third) }
                    .padding(vertical = Space.m),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(tile.second, color = Palette.Violet, fontSize = 18.sp)
                Spacer(Modifier.height(Space.xs))
                Text(tile.first, color = Palette.Text, fontSize = Type.caption.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
