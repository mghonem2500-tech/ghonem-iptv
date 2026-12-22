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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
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

/** How many titles a home rail asks for: the page has to come up fast. */
private const val HOME_RAIL = 6

/**
 * The rule he set: each home rail shows the six titles that were added most recently, and no
 * more. `added` is the panel's own timestamp; when a panel does not send one, the newest id
 * wins, which is the same order in practice.
 */
private fun <T> newestFirst(items: List<T>, added: (T) -> Long, id: (T) -> Int): List<T> =
    items.sortedWith(
        compareByDescending<T> { added(it) }.thenByDescending { id(it) }
    )

/** How much height the feed actually has on this screen, chrome taken off. */
private val LocalFeedHeight = androidx.compose.runtime.compositionLocalOf { 0.dp }

private fun progressOf(state: AppState, key: String): Float {
    val entry = state.progressList.firstOrNull { it.key == key } ?: return 0f
    if (entry.durMs <= 0L) return 0f
    return (entry.posMs.toFloat() / entry.durMs).coerceIn(0f, 1f)
}

internal class NavItem(
    @androidx.annotation.StringRes val titleRes: Int,
    val icon: ImageVector,
    val accent: Color,
    val art: Int = 0
)

/**
 * Each tab keeps its own colour. Four of the five carry his own artwork; home keeps the vector
 * mark because the strip he drew has four tiles, not five.
 */
internal val navItems = listOf(
    NavItem(R.string.nav_home, Icons.Filled.Home, Color(0xFF8B5CF6)),
    NavItem(R.string.nav_live, Icons.Filled.PlayArrow, Color(0xFFFF6B8A), R.drawable.nav_channels),
    NavItem(R.string.nav_movies, Icons.Filled.Star, Color(0xFFF2C14E), R.drawable.nav_films),
    NavItem(R.string.nav_series, Icons.Filled.List, Color(0xFF4FD1C5), R.drawable.nav_series),
    NavItem(R.string.nav_favourites, Icons.Filled.Favorite, Color(0xFFFF8A65), R.drawable.nav_favourites)
)

@Composable
fun HomeScreen(
    state: AppState,
    onPlay: (PlayRequest) -> Unit,
    initialTab: Int = 0,
    onCheckUpdate: () -> Unit = {},
    updateVersion: String? = null,
    onExit: () -> Unit = {}
) {
    var tab by remember { mutableStateOf(initialTab) }
    var screen by remember { mutableStateOf("") }
    // On a TV the first D-pad press has to do something: focus starts on the active tab.
    val startFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var profileOpen by remember { mutableStateOf(false) }
    // Back inside a section moves focus to the sections bar first, so changing section never
    // means scrolling to the bottom of a long list. Back on the bar does what it always did.
    var barFocused by remember { mutableStateOf(false) }
    var barPulse by remember { mutableStateOf(0) }
    var sectionsOpen by remember { mutableStateOf(false) }
    var exitAsk by remember { mutableStateOf(false) }
    var centerDownAt by remember { mutableStateOf(0L) }
    androidx.activity.compose.BackHandler(enabled = tab != 0) {
        if (barFocused) tab = 0 else barPulse += 1
    }
    // Leaving the app asks first. This is the only place it can happen, so it never gets in
    // the way of moving around inside the app.
    androidx.activity.compose.BackHandler(enabled = tab == 0 && !sectionsOpen && !exitAsk) {
        exitAsk = true
    }
    // Tapping a series card on the home rail opens the series itself, the same detail screen
    // the series tab uses. It used to do nothing at all.
    var openSeries by remember { mutableStateOf<com.ghonem.iptv.data.SeriesItem?>(null) }

    // Anything that is not home is a page of its own, not a panel laid over the home screen:
    // an overlay collided with the rails underneath at TV size.
    val seriesToOpen = openSeries
    if (seriesToOpen != null) {
        androidx.activity.compose.BackHandler { openSeries = null }
        SeriesDetailScreen(
            state = state,
            series = seriesToOpen,
            onBack = { openSeries = null },
            onPlay = onPlay
        )
        return
    }
    if (screen == "notifications") {
        androidx.activity.compose.BackHandler { screen = "" }
        NotificationsScreen(
            state = state,
            updateVersion = updateVersion,
            onDownloadUpdate = onCheckUpdate,
            onBack = { screen = "" }
        )
        return
    }
    if (screen == "settings") {
        androidx.activity.compose.BackHandler { screen = "" }
        SettingsScreen(state = state, onBack = { screen = "" })
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val compact = maxWidth > maxHeight
    val narrowTop = maxWidth < 390.dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            // A long press on OK anywhere on the screen brings the sections to the middle.
            .onPreviewKeyEvent { event ->
                val key = event.nativeKeyEvent
                val center = key.keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER ||
                    key.keyCode == android.view.KeyEvent.KEYCODE_ENTER ||
                    key.keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER
                if (!center) {
                    false
                } else if (key.action == android.view.KeyEvent.ACTION_DOWN) {
                    if (key.repeatCount == 0) centerDownAt = System.currentTimeMillis()
                    false
                } else {
                    val held = System.currentTimeMillis() - centerDownAt
                    if (held >= 600L) {
                        sectionsOpen = true
                        true
                    } else {
                        false
                    }
                }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = if (LocalTv.current) 24.dp else 0.dp)
    ) {
        var searching by remember { mutableStateOf(false) }
        // A detail screen draws its own back arrow and title, so the app bar above it is only
        // taking height away from the poster and the buttons under it.
        if (!state.detailOpen) {
            TopBar(
                state,
                compact = compact,
                narrow = narrowTop,
                unread = state.hasUnreadNotices(),
                onSearch = { searching = true },
                onOpenNotifications = { screen = "notifications" },
                onOpenSettings = { screen = "settings" },
                onOpenProfile = { profileOpen = true }
            )
        }
        // Nothing to show and something went wrong: say so here, with a way to try again.
        // It used to be possible to sit on a spinner with no explanation at all.
        val stuckEmpty = state.catalogueError != null &&
            state.vod.isEmpty() && state.series.isEmpty() && state.live.isEmpty()
        if (stuckEmpty) {
            HomeErrorBanner(message = state.catalogueError.orEmpty(), onRetry = { state.retryHome() })
        }
        Box(Modifier.weight(1f)) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
            androidx.compose.runtime.CompositionLocalProvider(
                LocalFeedHeight provides maxHeight,
                LocalTabHeaderState provides remember { androidx.compose.runtime.mutableStateOf(false) }
            ) {
            if (searching) {
                SearchTab(state, scope = tab, onPlay = { searching = false; onPlay(it) })
            } else {
                when (tab) {
                    0 -> HomeFeed(
                        state,
                        onPlay,
                        onOpenTab = { tab = it },
                        onOpenSeries = { openSeries = it }
                    )
                    1 -> TabPage(stringResource(R.string.nav_live), onBack = { tab = 0 }) {
                        LiveTab(state, onPlay)
                    }
                    2 -> TabPage(stringResource(R.string.nav_movies), onBack = { tab = 0 }) {
                        VodTab(state, onPlay)
                    }
                    3 -> TabPage(stringResource(R.string.nav_series), onBack = { tab = 0 }) {
                        SeriesTab(state, onPlay)
                    }
                    else -> TabPage(stringResource(R.string.nav_favourites), onBack = { tab = 0 }) {
                        FavouritesTab(state, onPlay)
                    }
                }
            }
            }
            }
        }
        BottomBar(
            selected = if (searching) -1 else tab,
            compact = compact,
            // Labels are for a screen with room for them: a TV. A phone held sideways is wide
            // but short, and a labelled bar there would eat half the screen.
            showLabels = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 700 &&
                androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp >= 520,
            startFocus = startFocus,
            focusPulse = barPulse,
            onBarFocus = { barFocused = it },
            onSelect = { searching = false; tab = it }
        )
        if (sectionsOpen) {
            SectionsWindow(
                selected = if (searching) -1 else tab,
                onSelect = { chosen ->
                    sectionsOpen = false
                    searching = false
                    tab = chosen
                    barPulse += 1
                },
                onDismiss = {
                    sectionsOpen = false
                    // Focus goes back to the bar, so it is visible the moment the window closes
                    // instead of being lost at the top of the page.
                    barPulse += 1
                }
            )
        }
        if (exitAsk) {
            ExitConfirmDialog(
                onConfirm = { exitAsk = false; onExit() },
                onDismiss = { exitAsk = false }
            )
        }
    }
    // Switching servers: the old catalogue is gone and the new one is not in yet, so the screen
    // says what is happening and stays that way until the new server answers or refuses.
    if (state.switching || state.switchError != null) {
        ServerSwitchOverlay(
            error = state.switchError,
            onDismiss = { state.cancelSwitch() }
        )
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


/**
 * The one place a server switch is allowed to be quiet: it is not. A centred card says the switch
 * is running, and if it fails the reason lands in the same spot instead of leaving a dead screen.
 */
@Composable
private fun ServerSwitchOverlay(error: String?, onDismiss: () -> Unit) {
    // The card can never strand him: it clears itself after 25 seconds whatever the flag says,
    // it has a visible close, and tapping the dimmed area outside it dismisses it too.
    LaunchedEffect(error) {
        if (error == null) {
            kotlinx.coroutines.delay(25_000L)
            onDismiss()
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB3060410))
            .tvClickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .clip(RoundedCornerShape(Radius.l))
                .background(Palette.SurfaceHigh)
                .border(1.dp, Palette.Violet.copy(alpha = 0.45f), RoundedCornerShape(Radius.l))
                .padding(horizontal = Space.xl, vertical = Space.xl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    "✕",
                    color = Palette.TextDim,
                    fontSize = Type.section.sp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .tvClickable { onDismiss() }
                        .padding(horizontal = Space.s, vertical = Space.xs)
                )
            }
            if (error == null) {
                CircularProgressIndicator(
                    modifier = Modifier.size(44.dp),
                    color = Palette.Violet,
                    strokeWidth = 3.dp
                )
                Spacer(Modifier.height(Space.l))
                Text(
                    stringResource(R.string.server_switching),
                    color = Palette.Text,
                    fontSize = Type.section.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            } else {
                Text(
                    stringResource(R.string.server_switch_failed),
                    color = Palette.Text,
                    fontSize = Type.section.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(Space.s))
                Text(
                    error,
                    color = Palette.TextDim,
                    fontSize = Type.body.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(Space.l))
                Pill(
                    text = stringResource(R.string.ok),
                    selected = true,
                    enabled = true,
                    onClick = onDismiss
                )
            }
        }
    }
}

/**
 * A tab is a place, so it says where you are and offers the way back: the title in the same
 * header every other screen uses, and system back goes home too.
 */
@Composable
private fun TabPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Home already clears the system bars for the whole column, so the section header must
        // not clear them again; that second inset was the dead band under the header. A phone
        // held sideways has little height to spare, so the header also gets tighter padding.
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            val hidden by LocalTabHeaderState.current
            if (!hidden) {
                ScreenHeader(title, onBack = onBack, topInset = false, compact = landscape)
            }
            Box(Modifier.weight(1f)) { content() }
        }
    }
}

@Composable
private fun RoundButton(
    icon: ImageVector,
    description: String,
    dot: Boolean = false,
    size: Dp = 40.dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Palette.SurfaceHigh)
            .border(1.dp, Palette.VioletFaint, CircleShape)
            .tvClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = Palette.TextDim,
            modifier = Modifier.size(if (size < 38.dp) 17.dp else 19.dp)
        )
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
    narrow: Boolean,
    unread: Boolean,
    onSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfile: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Space.l, end = Space.l, top = if (compact) 0.dp else Space.m, bottom = if (compact) 0.dp else Space.xs)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.logo),
                contentDescription = null,
                modifier = Modifier
                    .size(if (narrow) 38.dp else 44.dp)
                    .clip(RoundedCornerShape(Radius.s))
            )
            Spacer(Modifier.width(Space.s))
            // On a narrow phone the wordmark gives its room to the pills and the buttons: the
            // logo still says which app this is, and nothing gets squeezed or clipped.
            if (narrow) {
                Spacer(Modifier.weight(1f))
            } else {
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
            }
            // The server pills belong to the controls row now, right beside the avatar, so they
            // read as part of it instead of a separate block under the logo. On a phone too narrow
            // for that (under 390dp) they keep a compact row of their own rather than pushing the
            // last button off the screen.
            Box(
                modifier = Modifier
                    .size(if (narrow) 34.dp else 40.dp)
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
            val buttonSize = if (narrow) 34.dp else 40.dp
            RoundButton(Icons.Filled.Search, stringResource(R.string.search), size = buttonSize, onClick = onSearch)
            Spacer(Modifier.width(Space.xs))
            RoundButton(Icons.Filled.Notifications, stringResource(R.string.notifications), dot = unread, size = buttonSize, onClick = onOpenNotifications)
            Spacer(Modifier.width(Space.xs))
            RoundButton(Icons.Filled.Settings, stringResource(R.string.settings), size = buttonSize, onClick = onOpenSettings)
        }
        // Landscape: every line of chrome pushes content off a short screen, so the tagline
        // is dropped there and the pills sit straight under the title row.
        val errorText = state.error
        if (!errorText.isNullOrBlank()) {
            Spacer(Modifier.height(Space.s))
            Text(errorText, color = Palette.Danger, fontSize = Type.caption.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The two server buttons, in one place so both layouts use the same look and the same action. */
@Composable
private fun ServerPills(state: AppState, dense: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Servers.list.forEachIndexed { index, server ->
            Pill(
                text = server.label,
                selected = index == state.serverIndex,
                enabled = !state.busy,
                compact = true,
                dense = dense,
                onClick = { state.switchServer(index) }
            )
            Spacer(Modifier.width(Space.xs))
        }
    }
}

@Composable
private fun BottomBar(
    selected: Int,
    compact: Boolean,
    showLabels: Boolean,
    startFocus: androidx.compose.ui.focus.FocusRequester,
    focusPulse: Int = 0,
    onBarFocus: (Boolean) -> Unit = {},
    onSelect: (Int) -> Unit
) {
    // Request focus only once the bar is composed, including on return from subpages.
    val remoteMode = LocalTv.current || androidx.compose.ui.platform.LocalInputModeManager.current.inputMode == androidx.compose.ui.input.InputMode.Keyboard
    LaunchedEffect(startFocus) {
        if (remoteMode) runCatching { startFocus.requestFocus() }
    }
    // Back asked for the bar. The card that had focus can leave composition in the same frame
    // and the bar item may not be attached yet, so the request is retried for a few frames
    // instead of being fired once into the void - which is how focus used to land on the top
    // row of buttons instead of the bar.
    var barHasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(focusPulse) {
        if (focusPulse <= 0) return@LaunchedEffect
        repeat(12) {
            withFrameNanos { }
            if (barHasFocus) return@LaunchedEffect
            runCatching { startFocus.requestFocus() }
        }
    }
    val shape = RoundedCornerShape(Radius.l)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.l, vertical = Space.xs)
            .shadow(26.dp, shape, clip = false, ambientColor = Palette.Violet, spotColor = Palette.Violet)
            .clip(shape)
    ) {
        // The pane: translucent, so a little of the poster rail shows through it.
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(listOf(Color(0xD91B1430), Color(0xF00A0814))))
        )
        // A blurred violet bloom inside the glass: that is what makes it read frosted
        // rather than merely tinted.
        Box(
            Modifier
                .matchParentSize()
                .blur(46.dp)
                .background(
                    Brush.radialGradient(
                        listOf(Palette.Violet.copy(alpha = 0.34f), Color.Transparent)
                    )
                )
        )
        // The bright hairline along the top edge, fading out at both ends.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color(0x77FFFFFF), Color.Transparent)
                    )
                )
        )
        Row(
            modifier = Modifier
                // On a TV the five items would otherwise sit a hand's width apart: the row
                // keeps them together in the middle of the bar.
                .align(Alignment.Center)
                .widthIn(max = 1150.dp)
                .fillMaxWidth()
                .padding(vertical = if (compact) Space.xs else Space.s, horizontal = Space.s)
                .onFocusChanged {
                    barHasFocus = it.hasFocus
                    onBarFocus(it.hasFocus)
                },
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            navItems.forEachIndexed { index, item ->
                val active = index == selected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(Radius.m))
                        .background(if (active) item.accent.copy(alpha = 0.16f) else Color.Transparent)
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
                    // The icons are the bar: big enough to read from a sofa, on a lit plate so
                    // the artwork is never a dark square on a dark bar.
                    // Sized by screen, not one size everywhere: the TV keeps the big lit plates
                    // he approved, the phone gets noticeably smaller ones.
                    val plate = when {
                        showLabels -> 84.dp
                        compact -> 44.dp
                        else -> 54.dp
                    }
                    val iconSide = when {
                        showLabels -> 70.dp
                        compact -> 34.dp
                        else -> 42.dp
                    }
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .size(plate)
                                .clip(RoundedCornerShape(Radius.m))
                                .background(
                                    Brush.verticalGradient(
                                        if (active) {
                                            listOf(
                                                item.accent.copy(alpha = 0.42f),
                                                item.accent.copy(alpha = 0.16f)
                                            )
                                        } else {
                                            listOf(Color(0x33A855F7), Color(0x14FFFFFF))
                                        }
                                    )
                                )
                                .border(
                                    if (active) 2.dp else 1.dp,
                                    if (active) item.accent else Color(0x2EFFFFFF),
                                    RoundedCornerShape(Radius.m)
                                )
                        )
                        if (item.art != 0) {
                            Image(
                                painter = painterResource(item.art),
                                contentDescription = stringResource(item.titleRes),
                                // Plus lightens the picture without recolouring it: the
                                // artwork still looks like itself, just lifted off the bar.
                                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                                    Color(0x40FFFFFF),
                                    androidx.compose.ui.graphics.BlendMode.Plus
                                ),
                                modifier = Modifier.size(iconSide)
                            )
                        } else {
                            Icon(
                                item.icon,
                                contentDescription = stringResource(item.titleRes),
                                tint = if (active) item.accent else item.accent.copy(alpha = 0.95f),
                                modifier = Modifier.size(if (showLabels) 38.dp else if (compact) 22.dp else 26.dp)
                            )
                        }
                    }
                    if (showLabels) {
                        Spacer(Modifier.height(Space.xs))
                        Text(
                            stringResource(item.titleRes),
                            color = if (active) item.accent else Palette.TextDim,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                        Spacer(Modifier.height(Space.xs))
                        Box(
                            modifier = Modifier
                                .height(3.dp)
                                .width(18.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (active) item.accent else Color.Transparent)
                        )
                    }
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
private fun HomeFeed(
    state: AppState,
    onPlay: (PlayRequest) -> Unit,
    onOpenTab: (Int) -> Unit,
    onOpenSeries: (com.ghonem.iptv.data.SeriesItem) -> Unit = {}
) {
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
        modifier = Modifier
            .fillMaxSize()
            .testTag("home-feed"),
        contentPadding = PaddingValues(bottom = Grid.scrollBottom(landscape))
    ) {
        item(key = "latest") {
            LatestSlider(state = state, onPlay = onPlay, onOpenSeries = onOpenSeries)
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
        if (state.vod.isNotEmpty() || (state.vodSection == com.ghonem.iptv.data.SectionState.LOADING || state.vodSection == com.ghonem.iptv.data.SectionState.IDLE)) {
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
                if (state.vod.isEmpty()) {
                    SkeletonRail()
                    return@item
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Space.l),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    items(newestFirst(state.vod, { it.added }, { it.id }).take(HOME_RAIL), key = { "m" + it.id }) { item ->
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
        if (state.series.isNotEmpty() || (state.seriesSection == com.ghonem.iptv.data.SectionState.LOADING || state.seriesSection == com.ghonem.iptv.data.SectionState.IDLE)) {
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
                if (state.series.isEmpty()) {
                    SkeletonRail()
                    return@item
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Space.l),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    items(newestFirst(state.series, { it.added }, { it.id }).take(HOME_RAIL), key = { "s" + it.id }) { item ->
                        Box(
                            Modifier
                                .width(cardWidth)
                                .testTag("home-series-card")
                        ) {
                            PosterCard(
                                title = item.name,
                                icon = item.cover,
                                subtitle = item.rating,
                                onClick = { onOpenSeries(item) }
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
                        CategoryCard(category.name, onClick = { onOpenTab(1) })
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
            val landscape = maxWidth > maxHeight
            LazyVerticalGrid(
                columns = GridCells.Adaptive(Grid.minCategory(maxWidth, maxHeight)),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = Space.l,
                    end = Space.l,
                    top = if (landscape) 0.dp else Space.s,
                    bottom = if (landscape) Space.l else Space.xl
                ),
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

/**
 * آخر المضاف: the newest titles across films and series, as one big slider right at the top of
 * the home screen. The cards are wider than a normal rail card, they take the same focus and
 * hover look as everything else, and the row scrolls by remote (left/right), by touch, and by
 * dragging with a mouse.
 */
/**
 * A rail that is still loading shows its shape, not a blank gap: the same card size the rail
 * will use, drawn flat, so nothing jumps when the real posters arrive.
 */
@Composable
private fun SkeletonRail() {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Sized here rather than borrowed from the rail: a placeholder has to look like a row of
        // cards on any screen, including the one where the real rail has not been measured yet.
        val side = when {
            maxWidth < 500.dp -> 112.dp
            maxWidth < 900.dp -> 130.dp
            else -> 150.dp
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.l, vertical = Space.s),
            horizontalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            repeat(HOME_RAIL) {
                Box(
                    Modifier
                        .width(side)
                        .height(side * 1.5f)
                        .clip(RoundedCornerShape(Radius.m))
                        .background(Palette.SurfaceHigh)
                )
            }
        }
    }
}

@Composable
private fun LatestSlider(
    state: AppState,
    onPlay: (PlayRequest) -> Unit,
    onOpenSeries: (com.ghonem.iptv.data.SeriesItem) -> Unit
) {
    // The latest-added rail is the same rule across both kinds: whichever six films or series
    // the panel added last, newest first.
    val newest = remember(state.vod, state.series) {
        val addedOf = (state.vod.map { "movie" + it.id to it.added } +
            state.series.map { "series" + it.id to it.added }).toMap()
        val films = state.vod.map { Triple("movie", it.id, it.name to it.icon) }
        val shows = state.series.map { Triple("series", it.id, it.name to it.cover) }
        (films + shows)
            .sortedWith(
                compareByDescending<Triple<String, Int, Pair<String?, String?>>> {
                    addedOf[it.first + it.second] ?: 0L
                }.thenByDescending { it.second }
            )
            .take(HOME_RAIL)
    }
    if (newest.isEmpty()) return
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().padding(top = Space.s)) {
        SectionTitle(stringResource(R.string.latest_added))
        LazyRow(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        scope.launch { listState.scrollBy(-delta) }
                    }
                ),
            contentPadding = PaddingValues(horizontal = Space.l, vertical = Space.s),
            horizontalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            items(newest, key = { it.first + it.second }) { entry ->
                val film = entry.first == "movie"
                val model = state.vod.firstOrNull { it.id == entry.second && film }
                val show = state.series.firstOrNull { it.id == entry.second && !film }
                val shape = RoundedCornerShape(Radius.l)
                Box(
                    modifier = Modifier
                        .width(236.dp)
                        .height(132.dp)
                        .clip(shape)
                        .background(Palette.SurfaceHigh)
                        .testTag("latest-card")
                        .tvClickable {
                            if (film && model != null) {
                                onPlay(
                                    PlayRequest(
                                        url = state.streamUrl("movie", model.id.toString(), model.ext),
                                        title = model.name,
                                        subtitle = "",
                                        kind = "movie",
                                        key = "movie:" + model.id,
                                        icon = model.icon,
                                        id = model.id.toString(),
                                        ext = model.ext
                                    )
                                )
                            } else if (show != null) {
                                onOpenSeries(show)
                            }
                        }
                ) {
                    val art = entry.third.second
                    if (!art.isNullOrBlank()) {
                        AsyncImage(
                            model = art,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        // No artwork: a plain gradient, never the name twice.
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(Palette.Violet.copy(alpha = 0.38f), Color(0xFF0B0813))
                                    )
                                )
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color(0xE6000000))
                                )
                            )
                    )
                    Column(
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(Space.m)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(Radius.pill))
                                .background(if (film) Color(0xFFF2C14E) else Color(0xFF4FD1C5))
                                .padding(horizontal = Space.s, vertical = 2.dp)
                        ) {
                            Text(
                                stringResource(if (film) R.string.nav_movies else R.string.nav_series),
                                color = Color(0xFF12081F),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(Space.xs))
                        Text(
                            entry.third.first,
                            color = Palette.Text,
                            fontSize = Type.label.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * The four tiles under the header. Three of them are his own artwork, bundled as drawables so
 * they are there offline; المفضلة is drawn in the same language: dark violet panel, a rounded
 * glass plate at the bottom, the word on the plate.
 */
@Composable
private fun CategoryTiles(onOpenTab: (Int) -> Unit) {
    val tiles = listOf(
        Triple(0, R.drawable.cat_channels, 1),
        Triple(0, R.drawable.cat_films, 2),
        Triple(0, R.drawable.cat_series, 3),
        Triple(0, R.drawable.cat_favourites, 4)
    )
    // The artwork is square, so the tile is square too, and its size comes from the screen it
    // is on: never wider than a quarter of the row, never taller than a third of the screen,
    // so in landscape on a phone the rails below still show.
    val feedHeight = LocalFeedHeight.current
    val screenHeight = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp
    val basis = if (feedHeight > 0.dp) feedHeight else screenHeight
    // A third of the space the feed really has: in landscape on a phone that is a small tile,
    // on a TV it is a large one, and the rails below always keep their room.
    val cap = basis / 3
    // It may shrink with the height, but not into nothing.
    val floor = 96.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // One row of four, read as a group: a fixed gap between the tiles and the same maximum
        // width the bar uses, so spare width goes to the margins instead of between the tiles.
        val gap = Space.s
        val available = (maxWidth - Space.l * 2).coerceAtLeast(0.dp)
        val fit = ((available - gap * 3) / 4).coerceAtLeast(0.dp)
        val byWidth = if (fit < cap) fit else cap
        val side = if (byWidth < floor) (if (fit < floor) fit else floor) else byWidth
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 1150.dp)
            .padding(horizontal = Space.l, vertical = Space.s),
        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally)
    ) {
        tiles.forEach { tile ->
            val shape = RoundedCornerShape(Radius.m)
            Box(
                modifier = Modifier
                    .size(side)
                    .clip(shape)
                    .background(Palette.SurfaceHigh)
                    .border(1.dp, Palette.Violet.copy(alpha = 0.45f), shape)
                    .tvClickable { onOpenTab(tile.third) }
            ) {
                Image(
                    painter = painterResource(tile.second),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // A soft scrim along the bottom keeps the artwork from fighting the label plate.
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0x59000000))
                            )
                        )
                )
            }
        }
    }
    }
    }
}


/**
 * The artwork inside a category tile, drawn in code so it is always there: no network, no
 * missing image, crisp at any size. Films are a film strip, series a clapperboard, channels a
 * television, favourites a heart.
 */
@Composable
private fun CategoryArt(kind: Int, accent: Color, modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val w = size.width
        val h = size.height
        val ink = accent.copy(alpha = 0.55f)
        val cut = Color(0xFF0B0813)
        when (kind) {
            0 -> {
                val cx = w / 2f
                val cy = h * 0.40f
                val r = kotlin.math.min(w, h) * 0.20f
                val heart = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx, cy + r * 0.85f)
                    cubicTo(cx - r * 1.65f, cy - r * 0.35f, cx - r * 0.75f, cy - r * 1.55f, cx, cy - r * 0.45f)
                    cubicTo(cx + r * 0.75f, cy - r * 1.55f, cx + r * 1.65f, cy - r * 0.35f, cx, cy + r * 0.85f)
                    close()
                }
                drawPath(heart, color = accent.copy(alpha = 0.70f))
                drawCircle(
                    accent.copy(alpha = 0.35f),
                    radius = r * 0.16f,
                    center = androidx.compose.ui.geometry.Offset(w * 0.80f, h * 0.22f)
                )
                drawCircle(
                    accent.copy(alpha = 0.25f),
                    radius = r * 0.11f,
                    center = androidx.compose.ui.geometry.Offset(w * 0.16f, h * 0.30f)
                )
            }
            1 -> {
                val left = w * 0.16f
                val top = h * 0.28f
                val right = w * 0.84f
                val bottom = h * 0.62f
                drawRoundRect(
                    color = ink,
                    topLeft = androidx.compose.ui.geometry.Offset(left, top),
                    size = androidx.compose.ui.geometry.Size(right - left, bottom - top),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(7f)
                )
                drawRoundRect(
                    color = cut.copy(alpha = 0.75f),
                    topLeft = androidx.compose.ui.geometry.Offset(left + 6f, top + 6f),
                    size = androidx.compose.ui.geometry.Size(right - left - 12f, bottom - top - 12f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f)
                )
                drawLine(
                    ink,
                    androidx.compose.ui.geometry.Offset(w * 0.5f, top),
                    androidx.compose.ui.geometry.Offset(w * 0.34f, h * 0.10f),
                    strokeWidth = 3f
                )
                drawLine(
                    ink,
                    androidx.compose.ui.geometry.Offset(w * 0.5f, top),
                    androidx.compose.ui.geometry.Offset(w * 0.66f, h * 0.10f),
                    strokeWidth = 3f
                )
                drawLine(
                    ink,
                    androidx.compose.ui.geometry.Offset(w * 0.5f, bottom),
                    androidx.compose.ui.geometry.Offset(w * 0.5f, h * 0.74f),
                    strokeWidth = 4f
                )
            }
            2 -> {
                val left = w * 0.18f
                val right = w * 0.82f
                drawRoundRect(
                    color = ink,
                    topLeft = androidx.compose.ui.geometry.Offset(left, h * 0.36f),
                    size = androidx.compose.ui.geometry.Size(right - left, h * 0.28f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(5f)
                )
                drawRoundRect(
                    color = accent.copy(alpha = 0.80f),
                    topLeft = androidx.compose.ui.geometry.Offset(left, h * 0.24f),
                    size = androidx.compose.ui.geometry.Size(right - left, h * 0.11f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f)
                )
                var x = left + 6f
                while (x < right - 6f) {
                    drawLine(
                        cut.copy(alpha = 0.55f),
                        androidx.compose.ui.geometry.Offset(x, h * 0.35f),
                        androidx.compose.ui.geometry.Offset(x + 9f, h * 0.24f),
                        strokeWidth = 5f
                    )
                    x += 20f
                }
            }
            else -> {
                val left = w * 0.13f
                val top = h * 0.24f
                val right = w * 0.87f
                val bottom = h * 0.64f
                drawRoundRect(
                    color = ink,
                    topLeft = androidx.compose.ui.geometry.Offset(left, top),
                    size = androidx.compose.ui.geometry.Size(right - left, bottom - top),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f)
                )
                var x = left + 7f
                while (x < right - 12f) {
                    drawRect(
                        cut.copy(alpha = 0.65f),
                        androidx.compose.ui.geometry.Offset(x, top + 5f),
                        androidx.compose.ui.geometry.Size(7f, 7f)
                    )
                    drawRect(
                        cut.copy(alpha = 0.65f),
                        androidx.compose.ui.geometry.Offset(x, bottom - 12f),
                        androidx.compose.ui.geometry.Size(7f, 7f)
                    )
                    x += 16f
                }
                var fx = left + 24f
                while (fx < right - 24f) {
                    drawLine(
                        cut.copy(alpha = 0.30f),
                        androidx.compose.ui.geometry.Offset(fx, top + 17f),
                        androidx.compose.ui.geometry.Offset(fx, bottom - 17f),
                        strokeWidth = 2f
                    )
                    fx += 28f
                }
            }
        }
    }
}

/** The one line that turns a blank screen into something he can act on. */
@Composable
private fun HomeErrorBanner(message: String, onRetry: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.l, vertical = Space.s)
            .clip(RoundedCornerShape(Radius.m))
            .background(Palette.SurfaceHigh)
            .border(1.dp, Palette.Violet.copy(alpha = 0.35f), RoundedCornerShape(Radius.m))
            .padding(horizontal = Space.m, vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = message,
            color = Palette.TextDim,
            fontSize = Type.caption.sp,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(Space.s))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(Radius.s))
                .background(Brush.verticalGradient(listOf(Palette.VioletSoft, Palette.VioletDeep)))
                .tvClickable { onRetry() }
                .padding(horizontal = Space.m, vertical = Space.xs),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.retry),
                color = Color(0xFF12081F),
                fontSize = Type.caption.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
