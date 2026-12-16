package com.ghonem.iptv

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Category
import com.ghonem.iptv.data.LiveChannel
import com.ghonem.iptv.data.SeriesItem
import com.ghonem.iptv.data.TitleDetails
import com.ghonem.iptv.data.VodItem
import com.ghonem.iptv.ui.HomeScreen
import com.ghonem.iptv.ui.ProfileSheetBody
import com.ghonem.iptv.ui.LoginScreen
import com.ghonem.iptv.ui.CategoryGrid
import com.ghonem.iptv.ui.MovieDetailScreen
import com.ghonem.iptv.ui.MoviePosterGrid
import com.ghonem.iptv.ui.SearchTab
import com.ghonem.iptv.ui.SeriesDetailScreen
import com.ghonem.iptv.ui.theme.GhonemTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders a screen straight into a bitmap instead of going through Compose's window
 * capture, which never sees a redraw under Robolectric on this machine.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenRenderTest {

    private fun render(name: String, width: Int = 1080, height: Int = 2280, block: @Composable () -> Unit) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            GhonemTheme {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    androidx.compose.ui.platform.LocalInspectionMode provides true
                ) {
                    Surface(modifier = Modifier.fillMaxSize()) { block() }
                }
            }
        }
        // Give async work (image loading, catalogue fetch) a chance to land before drawing.
        var waited = 0
        while (waited < 2500) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(50)
            waited += 50
        }
        val view: View = activity.window.decorView
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, width, height)
        shadowOf(Looper.getMainLooper()).idle()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = File("build/screenshots")
        dir.mkdirs()
        File(dir, "$name.png").outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        println("rendered $name -> " + File(dir, "$name.png").absolutePath)
    }

    private fun seededState(): AppState {
        val state = AppState(ApplicationProvider.getApplicationContext())
        state.loggedIn = true
        state.user = "demo"
        state.pass = "demo"
        state.serverIndex = 0
        state.liveCats = listOf(
            Category("1", "قنوات عربية"), Category("2", "رياضة"), Category("3", "أفلام أجنبية"),
            Category("4", "قنوات إخبارية"), Category("5", "أطفال"), Category("6", "وثائقي")
        )
        state.live = listOf(
            LiveChannel(101, "beIN SPORTS 1", null, "2", null),
            LiveChannel(102, "MBC 1", null, "1", null),
            LiveChannel(103, "Al Jazeera", null, "4", null)
        )
        state.vodCats = listOf(Category("10", "أفلام عربية"), Category("11", "أفلام أجنبية"))
        state.vod = listOf(VodItem(201, "فيلم تجريبي", null, "7.5", "mp4", "10"))
        state.seriesCats = listOf(Category("20", "مسلسلات تركية"))
        state.series = listOf(SeriesItem(301, "مسلسل تجريبي", null, "8.1", "20"))
        return state
    }

    private val seriesMeta = TitleDetails(
        plot = "محقق يفتح ملفات قديمة في مدينة لا تنسى، وكل قضية تعيده إلى ماضيه هو.",
        cast = "ممثل أول، ممثل ثان، ممثل ثالث",
        released = "2021-03-01",
        rating = "8.1",
        backdrop = "file:///downloads/posters/3.jpg",
        poster = "file:///downloads/posters/4.jpg"
    )

    private val previewEpisodes = listOf(
        com.ghonem.iptv.data.Episode("9001", "بداية الحكاية", 1, 1, "mp4", null),
        com.ghonem.iptv.data.Episode("9002", "الطريق الطويل", 1, 2, "mp4", null),
        com.ghonem.iptv.data.Episode("9003", "وجع قديم", 1, 3, "mp4", null),
        com.ghonem.iptv.data.Episode("9004", "عودة", 2, 1, "mp4", null),
        com.ghonem.iptv.data.Episode("9005", "الحساب", 2, 2, "mp4", null),
        com.ghonem.iptv.data.Episode("9006", "ظل الماضي", 3, 1, "mp4", null),
        com.ghonem.iptv.data.Episode("9007", "ظل الماضي ٢", 3, 2, "mp4", null),
        com.ghonem.iptv.data.Episode("9008", "ليلة طويلة", 4, 1, "mp4", null),
        com.ghonem.iptv.data.Episode("9009", "نهاية الطريق", 5, 1, "mp4", null),
        com.ghonem.iptv.data.Episode("9010", "نهاية الطريق ٢", 5, 2, "mp4", null),
        com.ghonem.iptv.data.Episode("9011", "نهاية الطريق ٣", 5, 3, "mp4", null)
    )

    @Test
    fun loginScreen() {
        val state = AppState(ApplicationProvider.getApplicationContext())
        state.store.saveLogin("mohamed", "demo", 0)
        render("01-login") { LoginScreen(state) }
    }

    private fun posterUri(index: Int): String = "file:///downloads/posters/" + index + ".jpg"

    private fun richState(): AppState {
        val state = seededState()
        val names = listOf(
            "Inception", "Interstellar", "The Dark Knight", "Dune Part Two",
            "Oppenheimer", "Parasite", "Joker", "Tenet"
        )
        state.vod = names.mapIndexed { index, name ->
            VodItem(500 + index, name, posterUri(index + 1), "8." + (index % 9), "mp4", "10")
        }
        state.series = names.mapIndexed { index, name ->
            SeriesItem(700 + index, name, posterUri((index % 10) + 1), "7." + (index % 9), "20")
        }
        // Some watch history so cards show their progress bars.
        state.saveProgress(
            com.ghonem.iptv.data.ProgressEntry(
                key = "movie:500", kind = "movie", title = names[0], subtitle = "",
                icon = posterUri(1), id = "500", ext = "mp4", posMs = 2_400_000, durMs = 8_880_000,
                at = System.currentTimeMillis()
            )
        )
        state.saveProgress(
            com.ghonem.iptv.data.ProgressEntry(
                key = "movie:501", kind = "movie", title = names[1], subtitle = "",
                icon = posterUri(2), id = "501", ext = "mp4", posMs = 4_100_000, durMs = 10_200_000,
                at = System.currentTimeMillis()
            )
        )
        state.addRecentSearch("batman")
        state.addRecentSearch("dune")
        return state
    }

    @Test
    fun homeWithArtwork() {
        val state = richState()
        render("02-home") { HomeScreen(state, onPlay = {}) }
    }

    @Test
    fun homeSwitching() {
        val state = richState()
        state.switchingTo = 1
        render("14-home-switching") { HomeScreen(state, onPlay = {}) }
    }

    @Test
    fun profileSheet() {
        val state = richState()
        state.accounts = listOf(
            com.ghonem.iptv.data.Account("ghonem", "x", 0),
            com.ghonem.iptv.data.Account("family", "y", 1)
        )
        state.activeAccount = 0
        state.netKind = "واي فاي"
        state.netMs = 120
        state.netFailed = false
        render("15-profile") {
            androidx.compose.foundation.layout.Box(
                androidx.compose.ui.Modifier
                    .fillMaxSize()
                    .background(com.ghonem.iptv.ui.theme.Palette.Bg)
            ) {
                ProfileSheetBody(state, onDismiss = {})
            }
        }
    }

    @Test
    fun categoriesPortrait() {
        val state = richState()
        render("08-categories") {
            CategoryGrid(state.liveCats, busy = false, error = null, empty = "", onRetry = {}, onOpen = {})
        }
    }

    @Test
    fun homeLandscape() {
        val state = richState()
        render("11-home-land", 2280, 1080) { HomeScreen(state, onPlay = {}) }
    }

    @Test
    fun filmsLandscape() {
        val state = richState()
        render("12-films-land", 2280, 1080) {
            MoviePosterGrid(state, state.vod, Category("10", "أفلام أجنبية"), onOpen = {})
        }
    }

    @Test
    fun categoriesLandscape() {
        val state = richState()
        render("13-categories-land", 2280, 1080) {
            CategoryGrid(state.liveCats, busy = false, error = null, empty = "", onRetry = {}, onOpen = {})
        }
    }

    @Test
    fun searchScreen() {
        val state = richState()
        render("07-search") { SearchTab(state, onPlay = {}) }
    }

    @Test
    fun movieGrid() {
        val state = richState()
        render("03-movies-grid") {
            MoviePosterGrid(state, state.vod, Category("10", "أفلام أجنبية"), onOpen = {})
        }
    }

    private val filmDetails = TitleDetails(
        plot = "لص محترف يتخصص في سرقة الأسرار من العقل الباطن أثناء النوم، ويتلقى مهمة أخيرة: زرع فكرة داخل عقل رجل أعمال، لا سرقتها.",
        cast = "ليوناردو دي كابريو، جوزيف جوردون ليفيت، إلين بيدج، توم هاردي، كين واتانابي",
        released = "2010-07-16",
        duration = "02:28:00",
        rating = "8.8",
        backdrop = "file:///downloads/posters/1.jpg",
        poster = "file:///downloads/posters/2.jpg"
    )

    @Test
    fun movieDetail() {
        val state = richState()
        render("04-movie-detail") {
            MovieDetailScreen(
                state = state,
                movie = state.vod.first(),
                category = "أفلام أجنبية",
                onBack = {},
                onPlay = {},
                detailsOverride = filmDetails
            )
        }
    }

    @Test
    fun seriesSeasons() {
        val state = richState()
        render("05-series-seasons") {
            SeriesDetailScreen(
                state,
                SeriesItem(301, "مسلسل تجريبي", null, "8.1", "20"),
                onBack = {},
                onPlay = {},
                episodesOverride = previewEpisodes,
                detailsOverride = seriesMeta
            )
        }
    }

    @Test
    fun seriesEpisodes() {
        val state = richState()
        render("06-series-episodes") {
            SeriesDetailScreen(
                state,
                SeriesItem(301, "مسلسل تجريبي", null, "8.1", "20"),
                onBack = {},
                onPlay = {},
                startSeason = 1,
                episodesOverride = previewEpisodes
            )
        }
    }

    @Test
    fun homeScreen() {
        val state = seededState()
        render("02-home") { HomeScreen(state, onPlay = {}) }
    }
}
