package com.ghonem.iptv.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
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
import androidx.compose.ui.unit.Dp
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
    var profileOpen by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val compact = maxWidth > maxHeight
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        var searching by remember { mutableStateOf(false) }
        TopBar(
            state,
            compact = compact,
            onSearch = { searching = true },
            onCheckUpdate = onCheckUpdate,
            onOpenProfile = { profileOpen = true }
        )
        Box(Modifier.weight(1f)) {
            if (searching) {
                SearchTab(
                    state,
                    onPlay = { searching = false; onPlay(it) },
                    scope = when (tab) {
                        1 -> SearchScope.Live
                        2 -> SearchScope.Films
                        3 -> SearchScope.Series
                        else -> SearchScope.All
                    }
                )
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
        BottomBar(selected = if (searching) -1 else tab, compact = compact, onSelect = { searching = false; tab = it })
        if (profileOpen) {
            ProfileDialog(state, onDismiss = { profileOpen = false })
        }
    }
    }
}

@Composable
private fun ProfileDialog(
    state: AppState,
    onDismiss: () -> Unit
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("الحساب") },
        text = { ProfileSheetBody(state, onDismiss) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("قفل") }
        }
    )
}


@Composable
internal fun ProfileSheetBody(
    state: AppState,
    onDismiss: () -> Unit
) {
    var confirmLogout by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Int?>(null) }
    var adding by remember { mutableStateOf(false) }
    var newUser by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var newServer by remember { mutableStateOf(0) }
    var addError by remember { mutableStateOf<String?>(null) }

    // Live while the sheet is open: one timed request every five seconds.
    LaunchedEffect(Unit) {
        while (true) {
            state.probeNetwork()
            delay(5000)
        }
    }

    Column(
        modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())
    ) {

                if (!adding) {
                    ProfileRow("المستخدم", state.user ?: "-")
                    ProfileRow("الحالة", state.accountStatus() ?: "غير معروف")
                    val expiry = state.accountExpiry()
                    if (expiry != null) ProfileRow("الاشتراك", expiry, highlight = expiry == "منتهي")
                    ProfileRow("السيرفر", state.currentServerLabel())
                    val ms = state.netMs
                    val netColor = when {
                        ms == null -> Palette.TextFaint
                        state.netFailed -> Palette.Danger
                        ms < 150 -> Palette.Success
                        ms < 400 -> Color(0xFFFFC24B)
                        else -> Palette.Danger
                    }
                    val netWord = when {
                        ms == null -> "بيتحقق من الشبكة…"
                        state.netFailed -> "النت ضعيف أو مقطوع"
                        ms < 150 -> "قوي"
                        ms < 400 -> "متوسط"
                        else -> "بطيء"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("الاتصال", color = Palette.TextDim, fontSize = Type.caption.sp)
                        Spacer(Modifier.weight(1f))
                        WifiGlyph(tint = netColor)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            netWord + if (ms != null && !state.netFailed) " · " + ms + " ms" else "",
                            color = netColor,
                            fontSize = Type.caption.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    ProfileRow("نوع الاتصال", state.netKind ?: "بيتحقق…")
                    ProfileRow("إصدار التطبيق", com.ghonem.iptv.BuildConfig.VERSION_NAME)

                    Spacer(Modifier.height(Space.m))
                    Text("الحسابات", color = Palette.Text, fontSize = Type.label.sp, fontWeight = FontWeight.Bold)
                    state.accounts.forEachIndexed { index, account ->
                        val active = index == state.activeAccount
                        val switching = state.switchingAccount == index
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(Radius.m))
                                .background(if (active) Palette.GoldGlow else Palette.Surface)
                                .clickable(enabled = !state.busy && !active) { state.switchAccount(index) }
                                .padding(horizontal = Space.m, vertical = Space.s),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (switching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    color = Palette.Gold,
                                    strokeWidth = 1.5.dp
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (active) Palette.Gold else Palette.Stroke)
                                )
                            }
                            Spacer(Modifier.width(Space.s))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    account.user,
                                    color = if (active) Palette.Gold else Palette.Text,
                                    fontSize = Type.label.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    Servers.byIndex(account.serverIndex).label + (if (switching) " · جاري التحويل" else ""),
                                    color = Palette.TextFaint,
                                    fontSize = 10.sp
                                )
                            }
                            if (deleting == index) {
                                Text(
                                    "متأكد؟",
                                    color = Palette.Danger,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clickable {
                                            deleting = null
                                            state.deleteAccount(index)
                                        }
                                        .padding(Space.s)
                                )
                            } else {
                                Text(
                                    "حذف",
                                    color = Palette.TextFaint,
                                    fontSize = 11.sp,
                                    modifier = Modifier
                                        .clickable { deleting = index }
                                        .padding(Space.s)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(Space.s))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(Radius.m))
                            .background(Palette.SurfaceHigh)
                            .clickable { adding = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("إضافة حساب", color = Palette.Text, fontSize = Type.label.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(Modifier.height(Space.l))
                    if (!confirmLogout) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(Radius.m))
                                .border(1.dp, Palette.Danger.copy(alpha = 0.6f), RoundedCornerShape(Radius.m))
                                .clickable { confirmLogout = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("تسجيل الخروج", color = Palette.Danger, fontSize = Type.body.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text(
                            "متأكد؟ هتحتاج تدخل اسم المستخدم وكلمة المرور تاني.",
                            color = Palette.TextDim,
                            fontSize = Type.caption.sp
                        )
                        Spacer(Modifier.height(Space.s))
                        Row {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(Radius.m))
                                    .background(Palette.Danger)
                                    .clickable {
                                        confirmLogout = false
                                        onDismiss()
                                        state.logout()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("أيوه، اخرج", color = Color.White, fontSize = Type.label.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(Space.s))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(Radius.m))
                                    .background(Palette.SurfaceHigh)
                                    .clickable { confirmLogout = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("إلغاء", color = Palette.Text, fontSize = Type.label.sp)
                            }
                        }
                    }
                } else {
                    androidx.compose.material3.OutlinedTextField(
                        value = newUser,
                        onValueChange = { newUser = it },
                        label = { Text("اسم المستخدم") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(Space.s))
                    androidx.compose.material3.OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it },
                        label = { Text("كلمة المرور") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(Space.m))
                    Text("السيرفر", color = Palette.TextDim, fontSize = Type.caption.sp)
                    Spacer(Modifier.height(Space.xs))
                    Row {
                        Servers.list.forEachIndexed { index, server ->
                            Pill(
                                text = server.label,
                                selected = index == newServer,
                                enabled = !state.busy,
                                onClick = { newServer = index }
                            )
                            Spacer(Modifier.width(Space.s))
                        }
                    }
                    val message = addError
                    if (message != null) {
                        Spacer(Modifier.height(Space.s))
                        Text(message, color = Palette.Danger, fontSize = Type.caption.sp)
                    }
                    Spacer(Modifier.height(Space.m))
                    Row {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(Radius.m))
                                .background(if (state.busy) Palette.Surface else Palette.Gold)
                                .clickable(enabled = !state.busy) {
                                    addError = null
                                    state.addAccount(newUser, newPass, newServer) { ok, error ->
                                        if (ok) {
                                            adding = false
                                            newUser = ""
                                            newPass = ""
                                        } else {
                                            addError = error
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (state.busy) "بيتحقق..." else "إضافة",
                                color = if (state.busy) Palette.TextFaint else Color(0xFF1A1400),
                                fontSize = Type.label.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(Space.s))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(Radius.m))
                                .background(Palette.SurfaceHigh)
                                .clickable { adding = false; addError = null },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("إلغاء", color = Palette.Text, fontSize = Type.label.sp)
                        }
                    }
                }
}
}

@Composable
private fun WifiGlyph(tint: Color, size: Dp = 15.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val pen = androidx.compose.ui.graphics.drawscope.Stroke(
            width = w * 0.14f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        val base = h * 0.94f
        for (i in 1..3) {
            val r = w * (0.20f + i * 0.26f)
            drawArc(
                color = tint,
                startAngle = 218f,
                sweepAngle = 104f,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(w / 2f - r, base - r),
                size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
                style = pen
            )
        }
        drawCircle(
            color = tint,
            radius = w * 0.085f,
            center = androidx.compose.ui.geometry.Offset(w / 2f, base - w * 0.04f)
        )
    }
}

@Composable
private fun ProfileRow(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Palette.TextDim, fontSize = Type.caption.sp)
        Spacer(Modifier.weight(1f))
        Text(
            value,
            color = if (highlight) Palette.Danger else Palette.Text,
            fontSize = Type.label.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TopBar(
    state: AppState,
    compact: Boolean,
    onSearch: () -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenProfile: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Space.l, end = Space.l, top = if (compact) Space.xs else Space.m, bottom = Space.xs)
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
                    .background(Palette.GoldGlow)
                    .border(1.dp, Palette.Gold, CircleShape)
                    .clickable(onClick = onOpenProfile),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Person,
                    contentDescription = "الحساب",
                    tint = Palette.Gold,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (!compact) Spacer(Modifier.height(Space.m))
        Row {
            if (compact) {
                Servers.list.forEachIndexed { index, server ->
                    ServerButton(
                        server = server,
                        selected = index == state.serverIndex,
                        switching = state.switchingTo == index,
                        enabled = !state.busy,
                        compact = true,
                        onClick = { state.switchServer(index) }
                    )
                    Spacer(Modifier.width(Space.s))
                }
                Spacer(Modifier.weight(1f))
            }
            if (!compact) {
                Servers.list.forEachIndexed { index, server ->
                    ServerButton(
                        server = server,
                        selected = index == state.serverIndex,
                        switching = state.switchingTo == index,
                        enabled = !state.busy,
                        compact = false,
                        onClick = { state.switchServer(index) }
                    )
                    Spacer(Modifier.width(Space.s))
                }
            }
        }
        val errorText = state.error
        if (!errorText.isNullOrBlank()) {
            Spacer(Modifier.height(Space.s))
            Text(errorText, color = Palette.Danger, fontSize = Type.caption.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * Server button: the label is the button, the host sits under it, the selected one is
 * gold with a lit dot, and while a switch is running it pulses with جاري التحويل.
 */
@Composable
private fun ServerButton(
    server: com.ghonem.iptv.data.ServerConfig,
    selected: Boolean,
    switching: Boolean,
    enabled: Boolean,
    compact: Boolean,
    onClick: () -> Unit
) {
    // An endless animation keeps a test looper busy forever, so it is skipped when rendering stills.
    val alpha = if (switching && !androidx.compose.ui.platform.LocalInspectionMode.current) {
        val pulse = rememberInfiniteTransition(label = "switch")
        val animated by pulse.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
            label = "alpha"
        )
        animated
    } else {
        0.45f
    }
    val border = if (selected) Palette.Gold else Palette.Stroke
    val background = if (selected) Palette.GoldGlow else Palette.Surface
    Column(
        modifier = Modifier
            .heightIn(min = if (compact) 34.dp else 44.dp)
            .clip(RoundedCornerShape(Radius.m))
            .background(background)
            .border(1.dp, if (switching) Palette.Gold.copy(alpha = alpha) else border, RoundedCornerShape(Radius.m))
            .clickable(enabled = enabled && !selected) { onClick() }
            .padding(horizontal = Space.m, vertical = if (compact) 4.dp else 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (switching) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    color = Palette.Gold,
                    strokeWidth = 1.5.dp
                )
                Spacer(Modifier.width(Space.xs))
            } else if (selected) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Palette.Gold)
                )
                Spacer(Modifier.width(Space.xs))
            }
            Text(
                if (switching) "جاري التحويل" else server.label,
                color = if (selected || switching) Palette.Gold else Palette.Text,
                fontSize = Type.label.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        if (!compact) {
            /* host hidden by design */
        }
    }
}

@Composable
private fun BottomBar(selected: Int, compact: Boolean, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Palette.BgSoft)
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
                    .clickable { onSelect(index) }
                    .padding(vertical = if (compact) Space.xs else Space.s),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    item.icon,
                    contentDescription = item.title,
                    tint = if (active) Palette.Gold else Palette.TextFaint,
                    modifier = Modifier.size(22.dp)
                )
                if (!compact) {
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
}

/**
 * The home feed: a hero banner, continue watching, then dense poster rails for
 * films and series. This is the screen that has to feel expensive.
 */
@Composable
private fun HomeFeed(state: AppState, onPlay: (PlayRequest) -> Unit, onOpenTab: (Int) -> Unit) {
    val heroMovie = state.vod.firstOrNull { !it.icon.isNullOrBlank() }
    val heroSeries = state.series.firstOrNull { !it.cover.isNullOrBlank() }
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
                        Text("فيلم مختار", color = Palette.Gold, fontSize = Type.caption.sp, fontWeight = FontWeight.Bold)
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
                            Text("★ " + heroRating, color = Palette.Gold, fontSize = Type.caption.sp)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .width(92.dp)
                            .clip(RoundedCornerShape(Radius.pill))
                            .background(Palette.Gold),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("▶ شغّل", color = Color(0xFF1A1400), fontSize = Type.caption.sp, fontWeight = FontWeight.Bold)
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
                            fontSize = if (landscape) Type.title.sp else Type.display.sp,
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
                                .height(if (landscape) 34.dp else 38.dp)
                                .width(if (landscape) 108.dp else 120.dp)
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
                Spacer(Modifier.height(sectionGap))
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
                SectionTitle("متابعة المشاهدة")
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
    onOpen: (Category) -> Unit
) {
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
                    CategoryCard(category.name, onClick = { onOpen(category) })
                }
            }
        }
        busy -> SkeletonGrid()
        error != null -> ErrorBox(error, onRetry)
        else -> EmptyBox(empty)
    }
}
