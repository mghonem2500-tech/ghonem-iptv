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

private fun seedState(): AppState {
    val state = AppState(ApplicationProvider.getApplicationContext())
    state.loggedIn = true
    state.user = "mohamed"
    state.pass = "demo"
    state.liveCats = listOf(
        Category("1", "قنوات عربية"), Category("2", "رياضة"), Category("3", "أخبار"),
        Category("4", "أطفال"), Category("5", "أفلام"), Category("6", "موسيقى"),
        Category("7", "وثائقي"), Category("8", "ديني")
    )
    state.live = (101..112).map { LiveChannel(it, "قناة " + it, null, "1", null) }
    state.vodCats = listOf(
        Category("10", "أفلام عربية"), Category("11", "أفلام أجنبية"), Category("12", "أكشن"),
        Category("13", "كوميدي"), Category("14", "دراما"), Category("15", "رعب")
    )
    state.vod = (201..224).map { VodItem(it, "فيلم " + it, null, "7." + (it % 9), "mp4", "10") }
    state.seriesCats = listOf(
        Category("20", "مسلسلات تركية"), Category("21", "مسلسلات عربية"), Category("22", "رمضان")
    )
    state.series = (301..312).map { SeriesItem(it, "مسلسل " + it, null, "8." + (it % 9), "20") }
    return state
}

private fun snap(name: String, width: Int, height: Int, block: @androidx.compose.runtime.Composable () -> Unit) {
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

/** 1.0.52: the vertical rhythm in landscape, section by section, plus the sizes that must not change. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w891dp-h411dp-xxhdpi")
class V52LandscapeShotsTest {

    @Test
    fun liveSection() {
        val state = seedState()
        snap("v52-live-landscape", 1782, 822) { HomeScreen(state, onPlay = {}, initialTab = 1) }
    }

    @Test
    fun filmsSection() {
        val state = seedState()
        snap("v52-films-landscape", 1782, 822) { HomeScreen(state, onPlay = {}, initialTab = 2) }
    }

    @Test
    fun favouritesSection() {
        val state = seedState()
        snap("v52-favourites-landscape", 1782, 822) { HomeScreen(state, onPlay = {}, initialTab = 3) }
    }

    @Test
    fun home() {
        val state = seedState()
        snap("v52-home-landscape", 1782, 822) { HomeScreen(state, onPlay = {}) }
    }
}

/** Portrait and TV have to look exactly as they did: same classes, different size only. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class V52PortraitShotsTest {

    @Test
    fun liveSection() {
        val state = seedState()
        snap("v52-live-portrait", 1080, 2340) { HomeScreen(state, onPlay = {}, initialTab = 1) }
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1920dp-h1080dp-mdpi")
class V52TvShotsTest {

    @Test
    fun home() {
        val state = seedState()
        snap("v52-home-tv", 1920, 1080) { HomeScreen(state, onPlay = {}) }
    }
}

/** A server switch has to say it is working, and say why it failed, in the same centred place. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1920dp-h1080dp-mdpi")
class V52SwitchShotsTest {

    @Test
    fun switching() {
        val state = seedState()
        state.switching = true
        snap("v52-switch-tv", 1920, 1080) { HomeScreen(state, onPlay = {}) }
    }

    @Test
    fun failed() {
        val state = seedState()
        state.switchError = "تعذر الاتصال بالسيرفر"
        snap("v52-switch-error-tv", 1920, 1080) { HomeScreen(state, onPlay = {}) }
    }
}

/** 1.0.53: the bar on a phone in portrait, where he said the icons were too big. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class V53PhoneBarShotsTest {

    @Test
    fun home() {
        val state = seedState()
        snap("v53-home-phone", 1080, 2340) { HomeScreen(state, onPlay = {}) }
    }
}
