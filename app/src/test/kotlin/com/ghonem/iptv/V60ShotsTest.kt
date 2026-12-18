package com.ghonem.iptv

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Category
import com.ghonem.iptv.data.LiveChannel
import com.ghonem.iptv.data.SeriesItem
import com.ghonem.iptv.data.VodItem
import com.ghonem.iptv.ui.HomeScreen
import com.ghonem.iptv.ui.ServerSwitchRow
import com.ghonem.iptv.ui.theme.GhonemTheme
import com.ghonem.iptv.ui.theme.Palette
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private fun st(server: Int): AppState {
    val s = AppState(ApplicationProvider.getApplicationContext())
    s.loggedIn = true
    s.user = "mohamed"
    s.pass = "demo"
    s.serverIndex = server
    s.liveCats = listOf(Category("1", "قنوات عربية"), Category("2", "رياضة"))
    s.live = (101..112).map { LiveChannel(it, "قناة " + it, null, "1", null) }
    s.vodCats = listOf(Category("10", "أفلام عربية"))
    s.vod = (201..212).map { VodItem(it, "فيلم " + it, null, "7." + (it % 9), "mp4", "10", null, 1_700_000_000L + it) }
    s.seriesCats = listOf(Category("20", "مسلسلات تركية"))
    s.series = (301..306).map { SeriesItem(it, "مسلسل " + it, null, "8." + (it % 9), "20", 1_700_000_000L + it) }
    return s
}

private fun grab(name: String, width: Int, height: Int, block: @androidx.compose.runtime.Composable () -> Unit) {
    val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
    activity.setContent {
        GhonemTheme {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Surface(modifier = Modifier.fillMaxSize(), color = Palette.Bg) { block() }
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

/** 1.0.60: the server switch in the profile sheet, both positions, and the top row at 360dp. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class V60ServerSwitchShotsTest {

    @Test
    fun serverOne() {
        grab("v60-switch-s1", 1080, 220) {
            Column(Modifier.fillMaxWidth().background(Palette.Bg).padding(16.dp)) { ServerSwitchRow(st(0)) }
        }
    }

    @Test
    fun serverTwo() {
        grab("v60-switch-s2", 1080, 300) {
            Column(Modifier.fillMaxWidth().background(Palette.Bg).padding(16.dp)) { ServerSwitchRow(st(1)) }
        }
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class V60TopRowShotsTest {

    @Test
    fun home() {
        grab("v60-top-row-360", 1080, 2340) { HomeScreen(st(0), onPlay = {}) }
    }
}
