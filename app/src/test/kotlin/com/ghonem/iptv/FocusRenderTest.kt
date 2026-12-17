package com.ghonem.iptv

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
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
import com.ghonem.iptv.ui.ExpiryCard
import com.ghonem.iptv.ui.HomeScreen
import com.ghonem.iptv.ui.LocalTv
import com.ghonem.iptv.ui.theme.GhonemTheme
import com.ghonem.iptv.ui.theme.Palette
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Draws the D-pad focus state: the gold ring, the glow and the lift on real components.
 * Robolectric has no remote, so the keys are dispatched into the view by hand.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class FocusRenderTest {

    private fun settle(millis: Int = 1200) {
        var waited = 0
        while (waited < millis) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(50)
            waited += 50
        }
    }

    private fun capture(activity: ComponentActivity, name: String, width: Int = 1080, height: Int = 2280) {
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

    private fun press(activity: ComponentActivity, keyCode: Int) {
        activity.window.decorView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        activity.window.decorView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        settle(400)
    }

    private fun seeded(): AppState {
        val state = AppState(ApplicationProvider.getApplicationContext())
        state.loggedIn = true
        state.user = "demo"
        state.pass = "demo"
        state.liveCats = listOf(Category("1", "قنوات عربية"), Category("2", "رياضة"))
        state.live = listOf(
            LiveChannel(101, "beIN SPORTS 1", null, "2", null),
            LiveChannel(102, "MBC 1", null, "1", null)
        )
        state.vodCats = listOf(Category("10", "أفلام عربية"))
        state.vod = (201..212).map { VodItem(it, "فيلم " + it, null, "7." + (it % 9), "mp4", "10") }
        state.seriesCats = listOf(Category("20", "مسلسلات تركية"))
        state.series = (301..306).map { SeriesItem(it, "مسلسل " + it, null, "8." + (it % 9), "20") }
        return state
    }

    @Test
    fun homeFocusWalk() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val state = seeded()
        activity.setContent {
            GhonemTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalTv provides true) {
                    Surface(modifier = Modifier.fillMaxSize()) { HomeScreen(state, onPlay = {}) }
                }
            }
        }
        activity.onWindowFocusChanged(true)
        settle(1500)
        capture(activity, "focus-0-start")
        press(activity, KeyEvent.KEYCODE_DPAD_UP)
        capture(activity, "focus-1-up")
        press(activity, KeyEvent.KEYCODE_DPAD_UP)
        capture(activity, "focus-2-up")
        press(activity, KeyEvent.KEYCODE_DPAD_DOWN)
        press(activity, KeyEvent.KEYCODE_DPAD_DOWN)
        capture(activity, "focus-3-down")
        press(activity, KeyEvent.KEYCODE_DPAD_LEFT)
        capture(activity, "focus-4-left")
    }

    @Test
    fun dialogFocus() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            GhonemTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalTv provides true) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier.fillMaxSize().background(Palette.Bg),
                            contentAlignment = Alignment.Center
                        ) {
                            ExpiryCard(daysLeft = 3, expiryDate = "18 سبتمبر 2026", onDismiss = {})
                        }
                    }
                }
            }
        }
        activity.onWindowFocusChanged(true)
        settle(1500)
        capture(activity, "focus-dialog")
    }
}
