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
import com.ghonem.iptv.ui.SettingsScreen
import com.ghonem.iptv.ui.theme.GhonemTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private fun settingsState(): AppState {
    val state = AppState(ApplicationProvider.getApplicationContext())
    state.loggedIn = true
    state.user = "mohamed"
    state.pass = "demo"
    return state
}

private fun capture(name: String, width: Int, height: Int, block: @androidx.compose.runtime.Composable () -> Unit) {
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

/** 1.0.57: the connection row at the top of settings, in its three states. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class V57SettingsConnectionShotsTest {

    @Test
    fun strong() {
        val state = settingsState()
        state.latencyMs = 90L
        state.connectionType = "Wi-Fi"
        capture("v57-settings-strong", 1080, 2340) { SettingsScreen(state, onBack = {}) }
    }

    @Test
    fun weak() {
        val state = settingsState()
        state.latencyMs = 620L
        state.connectionType = "4G"
        capture("v57-settings-weak", 1080, 2340) { SettingsScreen(state, onBack = {}) }
    }

    @Test
    fun notMeasuredYet() {
        val state = settingsState()
        state.latencyMs = null
        state.connectionType = "Wi-Fi"
        capture("v57-settings-neutral", 1080, 2340) { SettingsScreen(state, onBack = {}) }
    }
}
