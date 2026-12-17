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
import com.ghonem.iptv.ui.ProfileSheet
import com.ghonem.iptv.ui.theme.GhonemTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private fun baseState(): AppState {
    val state = AppState(ApplicationProvider.getApplicationContext())
    state.loggedIn = true
    state.user = "mohamed"
    state.pass = "demo"
    state.liveCats = listOf(Category("1", "قنوات عربية"), Category("2", "رياضة"))
    state.live = (101..112).map { LiveChannel(it, "قناة " + it, null, "1", null) }
    state.vodCats = listOf(Category("10", "أفلام عربية"))
    state.vod = (201..212).map { VodItem(it, "فيلم " + it, null, "7." + (it % 9), "mp4", "10", null, 1_700_000_000L + it) }
    state.seriesCats = listOf(Category("20", "مسلسلات تركية"))
    state.series = (301..306).map { SeriesItem(it, "مسلسل " + it, null, "8." + (it % 9), "20", 1_700_000_000L + it) }
    return state
}

private fun grab(name: String, width: Int, height: Int, block: @androidx.compose.runtime.Composable () -> Unit) {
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

/** 1.0.54: a rail that has not arrived yet shows its shape, and the connection icon. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class V54ShotsTest {

    @Test
    fun skeletonRail() {
        val state = baseState()
        state.vod = emptyList()
        state.series = emptyList()
        state.vodSection = com.ghonem.iptv.data.SectionState.LOADING
        state.seriesSection = com.ghonem.iptv.data.SectionState.LOADING
        grab("v54-skeleton-phone", 1080, 2340) { HomeScreen(state, onPlay = {}) }
    }

    /** The state he photographed: content loaded. There must be no switch card on top of it. */
    @Test
    fun loadedHomeHasNoSwitchCard() {
        val state = baseState()
        state.switching = false
        state.switchError = null
        grab("v54-home-loaded", 1080, 2340) { HomeScreen(state, onPlay = {}) }
    }

    /** The card only exists while a user-initiated switch is in flight, and it has a close. */
    @Test
    fun switchCardWhileSwitching() {
        val state = baseState()
        state.switching = true
        grab("v54-switch-card", 1080, 2340) { HomeScreen(state, onPlay = {}) }
    }

    @Test
    fun connectionStrong() {
        val state = baseState()
        state.latencyMs = 90L
        state.connectionType = "Wi-Fi"
        grab("v54-connection-strong", 1080, 2340) {
            ProfileSheet(state, onClose = {}, onAddAccount = {})
        }
    }

    @Test
    fun connectionWeak() {
        val state = baseState()
        state.latencyMs = 620L
        state.connectionType = "4G"
        grab("v54-connection-weak", 1080, 2340) {
            ProfileSheet(state, onClose = {}, onAddAccount = {})
        }
    }
}
