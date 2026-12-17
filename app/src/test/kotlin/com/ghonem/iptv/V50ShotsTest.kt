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
import com.ghonem.iptv.ui.theme.GhonemTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private fun seed(): AppState {
    val state = AppState(ApplicationProvider.getApplicationContext())
    state.loggedIn = true
    state.user = "mohamed"
    state.pass = "demo"
    state.liveCats = listOf(Category("1", "قنوات عربية"), Category("2", "رياضة"))
    state.live = (101..112).map { LiveChannel(it, "قناة " + it, null, "1", null) }
    state.vodCats = listOf(Category("10", "أفلام عربية"))
    state.vod = (201..212).map { VodItem(it, "فيلم " + it, null, "7." + (it % 9), "mp4", "10") }
    state.seriesCats = listOf(Category("20", "مسلسلات تركية"))
    state.series = (301..306).map { SeriesItem(it, "مسلسل " + it, null, "8." + (it % 9), "20") }
    return state
}

private fun shot(name: String, width: Int, height: Int, block: @androidx.compose.runtime.Composable () -> Unit) {
    val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
    activity.setContent {
        GhonemTheme {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Surface(modifier = Modifier.fillMaxSize()) { block() }
            }
        }
    }
    var waited = 0
    while (waited < 1400) {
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
    println("rendered $name")
}

/** 1.0.50 at TV size: his bar artwork, his four tiles, and a tab page with its back button. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1920dp-h1080dp-mdpi")
class V50TvShotsTest {

    @Test
    fun home() {
        val state = seed()
        shot("v50-home-tv", 1920, 1080) { HomeScreen(state, onPlay = {}) }
    }

    @Test
    fun liveTabWithBack() {
        val state = seed()
        shot("v50-live-tv", 1920, 1080) { HomeScreen(state, onPlay = {}, initialTab = 1) }
    }
}

/** The same home screen on a phone held sideways: the tiles have to shrink, not push the page. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w891dp-h411dp-xxhdpi")
class V50LandscapeShotTest {

    @Test
    fun homeLandscape() {
        val state = seed()
        shot("v50-home-landscape", 1782, 822) { HomeScreen(state, onPlay = {}) }
    }
}
