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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.ui.ConnectionBlock
import com.ghonem.iptv.ui.theme.GhonemTheme
import com.ghonem.iptv.ui.theme.Palette
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private fun st(latency: Long?, type: String, busy: Boolean = false): AppState {
    val s = AppState(ApplicationProvider.getApplicationContext())
    s.loggedIn = true
    s.user = "mohamed"
    s.pass = "demo"
    s.latencyMs = latency
    s.connectionType = type
    s.latencyBusy = busy
    return s
}

private fun shot(name: String, width: Int, height: Int, block: @androidx.compose.runtime.Composable () -> Unit) {
    val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
    activity.setContent {
        GhonemTheme {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                androidx.compose.material3.Surface(modifier = Modifier.fillMaxSize(), color = Palette.Bg) { block() }
            }
        }
    }
    var waited = 0
    while (waited < 900) {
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

/** The connection row in every state, with the automatic check switched off so each is exact. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class V58ConnectionShotsTest {

    @androidx.compose.runtime.Composable
    private fun all() {
        Column(Modifier.fillMaxWidth().background(Palette.Bg).padding(16.dp)) {
            listOf(
                st(90L, "Wi-Fi"),
                st(300L, "Wi-Fi"),
                st(620L, "4G"),
                st(null, "Wi-Fi"),
                st(null, ""),
                st(null, "Wi-Fi", busy = true)
            ).forEach { state ->
                ConnectionBlock(state, autoCheck = false)
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    @Test
    fun allStates() {
        shot("v58-connection-states", 1080, 1420) { all() }
    }
}
