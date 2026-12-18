package com.ghonem.iptv

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghonem.iptv.ui.LocalTv
import com.ghonem.iptv.ui.theme.GhonemTheme
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.tvFocusVisual
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Three cards: plain, one with a red wash drawn after its content, one with the focus ring forced on. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class RingProbeTest {

    private fun settle(millis: Int = 1500) {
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

    @Test
    fun probe() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            GhonemTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalTv provides true) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize().padding(24.dp)) {
                            // 1. plain card with an opaque child
                            Box(
                                modifier = Modifier.fillMaxWidth().height(132.dp)
                                    .clip(RoundedCornerShape(Radius.l))
                                    .background(Palette.SurfaceHigh)
                            ) {
                                Box(Modifier.fillMaxSize().background(Color(0xFF2A4A8A)))
                            }
                            // 2. same card, red drawn after its content
                            Box(
                                modifier = Modifier.padding(top = 24.dp).fillMaxWidth().height(132.dp)
                                    .clip(RoundedCornerShape(Radius.l))
                                    .background(Palette.SurfaceHigh)
                                    .drawWithContent {
                                        drawContent()
                                        drawRect(Color.Red)
                                    }
                            ) {
                                Box(Modifier.fillMaxSize().background(Color(0xFF2A4A8A)))
                            }
                            // 3. same card with the focus ring forced on
                            Box(
                                modifier = Modifier.padding(top = 24.dp).fillMaxWidth().height(132.dp)
                                    .clip(RoundedCornerShape(Radius.l))
                                    .background(Palette.SurfaceHigh)
                                    .tvFocusVisual(true, RoundedCornerShape(Radius.l))
                            ) {
                                Box(Modifier.fillMaxSize().background(Color(0xFF2A4A8A)))
                            }
                            // 4. same card with a hand-drawn ring, no helpers
                            Box(
                                modifier = Modifier.padding(top = 24.dp).fillMaxWidth().height(132.dp)
                                    .clip(RoundedCornerShape(Radius.l))
                                    .background(Palette.SurfaceHigh)
                                    .drawWithContent {
                                        drawContent()
                                        drawRoundRect(
                                            color = Palette.Violet,
                                            topLeft = androidx.compose.ui.geometry.Offset(6f, 6f),
                                            size = androidx.compose.ui.geometry.Size(size.width - 12f, size.height - 12f),
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(40f, 40f),
                                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 8f)
                                        )
                                    }
                            ) {
                                Box(Modifier.fillMaxSize().background(Color(0xFF2A4A8A)))
                            }
                        }
                    }
                }
            }
        }
        activity.onWindowFocusChanged(true)
        settle()
        capture(activity, "ring-probe")
    }
}
