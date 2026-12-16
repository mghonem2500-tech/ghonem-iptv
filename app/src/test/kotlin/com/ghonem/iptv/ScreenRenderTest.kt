package com.ghonem.iptv

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import com.ghonem.iptv.data.VodItem
import com.ghonem.iptv.ui.HomeScreen
import com.ghonem.iptv.ui.LoginScreen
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
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(modifier = Modifier.fillMaxSize()) { block() }
                }
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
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

    private val previewEpisodes = listOf(
        com.ghonem.iptv.data.Episode("9001", "بداية الحكاية", 1, 1, "mp4", null),
        com.ghonem.iptv.data.Episode("9002", "الطريق الطويل", 1, 2, "mp4", null),
        com.ghonem.iptv.data.Episode("9003", "وجع قديم", 1, 3, "mp4", null),
        com.ghonem.iptv.data.Episode("9004", "عودة", 2, 1, "mp4", null),
        com.ghonem.iptv.data.Episode("9005", "الحساب", 2, 2, "mp4", null)
    )

    @Test
    fun loginScreen() {
        val state = AppState(ApplicationProvider.getApplicationContext())
        render("01-login") { LoginScreen(state) }
    }

    @Test
    fun seriesSeasons() {
        val state = seededState()
        render("05-series-seasons") {
            SeriesDetailScreen(
                state,
                SeriesItem(301, "مسلسل تجريبي", null, "8.1", "20"),
                onBack = {},
                onPlay = {},
                episodesOverride = previewEpisodes
            )
        }
    }

    @Test
    fun seriesEpisodes() {
        val state = seededState()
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
