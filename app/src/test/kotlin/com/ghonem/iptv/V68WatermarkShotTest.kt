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
import com.ghonem.iptv.data.PlayRequest
import com.ghonem.iptv.ui.PlayerScreen
import com.ghonem.iptv.ui.theme.GhonemTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Locale

/** The player watermark in place, with the controls drawn over it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w411dp-h731dp-xxhdpi")
class V68WatermarkShotTest {

    @Test
    fun playerWatermark() {
        Locale.setDefault(Locale.forLanguageTag("ar-EG"))
        val state = AppState(ApplicationProvider.getApplicationContext())
        state.loggedIn = true
        state.user = "mohamed"
        state.pass = "demo"
        state.demoWatermark = true
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val request = PlayRequest(
            url = "https://example.invalid/stream.mp4",
            title = "قناة الرياضة",
            subtitle = "قنوات عربية",
            kind = "live",
            key = "live:101",
            icon = null,
            id = "101",
            ext = ""
        )
        activity.setContent {
            GhonemTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        PlayerScreen(state, request, onClose = {})
                    }
                }
            }
        }
        var waited = 0
        while (waited < 2200) {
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
        val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = File("build/store68")
        dir.mkdirs()
        File(dir, "v68-watermark.png").outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        println("rendered v68-watermark")
    }
}
