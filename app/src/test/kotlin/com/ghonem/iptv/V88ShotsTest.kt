package com.ghonem.iptv

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Episode
import com.ghonem.iptv.data.SeriesItem
import com.ghonem.iptv.data.VodItem
import com.ghonem.iptv.ui.HomeScreen
import com.ghonem.iptv.ui.LocalTv
import com.ghonem.iptv.ui.MovieDetailScreen
import com.ghonem.iptv.ui.SeriesDetailScreen
import com.ghonem.iptv.ui.theme.GhonemTheme
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 1.0.85: the top of the film and series screens, with the app bar out of the way. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w870dp-h410dp-420dpi")
class V88ShotsTest {

    private fun arabic(): android.content.Context {
        val base = ApplicationProvider.getApplicationContext<android.content.Context>()
        val locale = java.util.Locale("ar", "EG")
        val config = android.content.res.Configuration(base.resources.configuration)
        config.setLocales(android.os.LocaleList(locale))
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    /** One measure/layout/draw pass: Compose only runs its LaunchedEffects on a frame. */
    private fun pump(activity: ComponentActivity, width: Int, height: Int) {
        val view: View = activity.window.decorView
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, width, height)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun settle(millis: Int) {
        var waited = 0
        while (waited < millis) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(50)
            waited += 50
        }
    }

    private fun capture(activity: ComponentActivity, name: String, width: Int, height: Int) {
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
        println("rendered $name ${width}x$height")
    }

    private fun render(width: Int, height: Int, content: @Composable () -> Unit): ComponentActivity {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ctx = arabic()
        activity.setContent {
            GhonemTheme {
                CompositionLocalProvider(
                    LocalContext provides ctx,
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalTv provides false
                ) {
                    Surface(modifier = Modifier.fillMaxSize()) { content() }
                }
            }
        }
        activity.onWindowFocusChanged(true)
        var waited = 0
        while (waited < 1400) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(50)
            waited += 50
        }
        return activity
    }

    private fun state(): AppState {
        val s = AppState(ApplicationProvider.getApplicationContext())
        s.loggedIn = true
        s.user = "mohamed"
        s.pass = "demo"
        return s
    }

    private val movie = VodItem(201, "Angel Has Fallen", null, "6.5", "mp4", "10")

    @Test
    fun movieDetailLandscapePhone() {
        val st = state()
        val activity = render(2280, 1080) {
            MovieDetailScreen(st, movie, category = "سهرة الخميس", onBack = {}, onPlay = {})
        }
        pump(activity, 2280, 1080)
        settle(700)
        capture(activity, "v88-movie-detail-land", 2280, 1080)
        // The app bar above is driven by this flag.
        assertTrue("detail screen must claim the screen", st.detailOpen)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h720dp-tvdpi")
    fun movieDetailTv() {
        val st = state()
        val activity = render(1920, 1080) {
            androidx.compose.runtime.CompositionLocalProvider(
                com.ghonem.iptv.ui.LocalTv provides true
            ) {
                MovieDetailScreen(st, movie, category = "سهرة الخميس", onBack = {}, onPlay = {})
            }
        }
        pump(activity, 1920, 1080)
        settle(700)
        capture(activity, "v88-movie-detail-tv", 1920, 1080)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
    fun movieDetailPortraitPhone() {
        val st = state()
        val activity = render(1080, 2280) {
            MovieDetailScreen(st, movie, category = "سهرة الخميس", onBack = {}, onPlay = {})
        }
        pump(activity, 1080, 2280)
        settle(700)
        capture(activity, "v88-movie-detail-portrait", 1080, 2280)
    }

    @Test
    fun seriesFavouriteLandscapePhone() {
        val st = state()
        val series = SeriesItem(301, "المسلسل التجريبي", null, "8.1", "20")
        st.toggleFavourite(
            com.ghonem.iptv.data.FavEntry("series:301", "series", series.name, "", null, "301", "")
        )
        val activity = render(2280, 1080) {
            SeriesDetailScreen(st, series, onBack = {}, onPlay = {}, episodesOverride = emptyList())
        }
        pump(activity, 2280, 1080)
        settle(700)
        capture(activity, "v88-series-fav-land", 2280, 1080)
    }

    @Test
    fun seriesDetailLandscapePhone() {
        val st = state()
        val series = SeriesItem(301, "المسلسل التجريبي", null, "8.1", "20")
        val episodes = listOf(
            Episode("1", "الحلقة الأولى", 1, 1, "mp4", null),
            Episode("2", "الحلقة الثانية", 1, 2, "mp4", null)
        )
        val activity = render(2280, 1080) {
            SeriesDetailScreen(
                st,
                series,
                onBack = {},
                onPlay = {},
                episodesOverride = episodes
            )
        }
        pump(activity, 2280, 1080)
        settle(700)
        capture(activity, "v88-series-detail-land", 2280, 1080)
    }

    @Test
    fun homeBarHiddenWhenDetailIsOpen() {
        val st = state()
        val withBar = render(2280, 1080) {
            Column(Modifier.fillMaxSize()) { HomeScreen(st, onPlay = {}) }
        }
        pump(withBar, 2280, 1080)
        settle(700)
        capture(withBar, "v88-home-with-bar", 2280, 1080)
        st.detailOpen = true
        pump(withBar, 2280, 1080)
        settle(700)
        capture(withBar, "v88-home-no-bar", 2280, 1080)
    }
}
