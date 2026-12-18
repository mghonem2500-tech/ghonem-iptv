package com.ghonem.iptv

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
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
import com.ghonem.iptv.ui.MovieDetailScreen
import com.ghonem.iptv.ui.theme.GhonemTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Locale

private fun storeState(): AppState {
    val s = AppState(ApplicationProvider.getApplicationContext())
    s.loggedIn = true
    s.user = "mohamed"
    s.pass = "demo"
    s.liveCats = listOf(
        Category("1", "قنوات عربية"), Category("2", "رياضة"), Category("3", "أخبار"),
        Category("4", "أطفال"), Category("5", "أفلام"), Category("6", "موسيقى")
    )
    // Real artwork in the shot: a bundled drawable, so the poster frames are not empty in a
    // screenshot that is meant to show the layout with content.
    // Every bundled image the app has, cycled, so a rail does not repeat one placeholder.
    val arts = listOf("cat_films", "cat_series", "cat_channels", "cat_favourites", "nav_films", "nav_series", "nav_channels", "nav_favourites")
        .map { "android.resource://com.ghonem.iptv/drawable/" + it }
    fun art(i: Int) = arts[i % arts.size]
    s.live = (101..112).mapIndexed { i, id -> LiveChannel(id, "قناة " + id, art(i), "1", null) }
    s.vodCats = listOf(
        Category("10", "أفلام عربية"), Category("11", "أفلام أجنبية"), Category("12", "أفلام هندية"),
        Category("13", "أفلام تركية"), Category("14", "أفلام أنيميشن"), Category("15", "أفلام كلاسيكية")
    )
    s.vod = (201..212).mapIndexed { i, id ->
        VodItem(id, "فيلم " + id, art(i + 1), "7." + (id % 9), "mp4", "10", null, 1_700_000_000L + id)
    }
    s.seriesCats = listOf(Category("20", "مسلسلات تركية"))
    s.series = (301..306).mapIndexed { i, id ->
        SeriesItem(id, "مسلسل " + id, art(i + 2), "8." + (id % 9), "20", 1_700_000_000L + id)
    }
    return s
}

private fun shot(name: String, block: @androidx.compose.runtime.Composable () -> Unit) {
    Locale.setDefault(Locale.forLanguageTag("ar-EG"))
    val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
    activity.setContent {
        GhonemTheme {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Surface(modifier = Modifier.fillMaxSize()) { block() }
            }
        }
    }
    var waited = 0
    while (waited < 2600) {
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(50)
        waited += 50
    }
    val view: View = activity.window.decorView
    view.measure(
        View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY)
    )
    view.layout(0, 0, 1080, 1920)
    shadowOf(Looper.getMainLooper()).idle()
    // Draw twice: artwork loads through an async image loader, and the first pass can land
    // before a decoded bitmap is attached.
    val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
    view.draw(Canvas(bitmap))
    shadowOf(Looper.getMainLooper()).idle()
    Thread.sleep(400)
    shadowOf(Looper.getMainLooper()).idle()
    view.invalidate()
    view.draw(Canvas(bitmap))
    val dir = File("build/store64")
    dir.mkdirs()
    File(dir, name + ".png").outputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
    println("rendered " + name)
}

/** Store listing shots: 1080x1920, Arabic locale, real renders of the shipped UI. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w411dp-h731dp-xxhdpi")
class V64StoreShotsTest {

    @Test
    fun login() {
        shot("store-1-login") { LoginScreen(storeState()) }
    }

    @Test
    fun home() {
        shot("store-2-home") { HomeScreen(storeState(), onPlay = {}) }
    }

    @Test
    fun live() {
        shot("store-3-live") { HomeScreen(storeState(), onPlay = {}, initialTab = 1) }
    }

    @Test
    fun movies() {
        shot("store-4-movies") { HomeScreen(storeState(), onPlay = {}, initialTab = 2) }
    }

    @Test
    fun detail() {
        val state = storeState()
        val movie = state.vod.first()
        shot("store-4-detail") {
            MovieDetailScreen(
                state = state,
                movie = movie,
                category = "أفلام عربية",
                onBack = {},
                onPlay = {}
            )
        }
    }
}
