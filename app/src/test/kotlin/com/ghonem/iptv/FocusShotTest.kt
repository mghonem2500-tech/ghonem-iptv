package com.ghonem.iptv

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghonem.iptv.ui.Pill
import com.ghonem.iptv.ui.PosterCard
import com.ghonem.iptv.ui.tvFocusVisual
import com.ghonem.iptv.ui.theme.GhonemTheme
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.theme.Space
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * What the D-pad focus look is, drawn by the same Modifier.tvFocusVisual the app uses, with
 * focus forced on so it can be photographed. Robolectric never hands a window focus, so this
 * is the visual, not the focus system moving.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class FocusShotTest {

    private fun render(name: String, width: Int = 1080, height: Int = 2280, block: @androidx.compose.runtime.Composable () -> Unit) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            GhonemTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(modifier = Modifier.fillMaxSize()) { block() }
                }
            }
        }
        var waited = 0
        while (waited < 1200) {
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

    @Test
    fun posterCardFocused() {
        render("shot-poster-focus") {
            Box(Modifier.fillMaxSize().background(Palette.Bg).padding(Space.xl)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                    Box(Modifier.width(180.dp).tvFocusVisual(true, RoundedCornerShape(Radius.m))) {
                        PosterCard(title = "فيلم 201", icon = null, subtitle = "7.3", onClick = {})
                    }
                    Box(Modifier.width(180.dp)) {
                        PosterCard(title = "فيلم 202", icon = null, subtitle = "7.4", onClick = {})
                    }
                }
            }
        }
    }

    @Test
    fun barsFocused() {
        render("shot-bars-focus") {
            Column(Modifier.fillMaxSize().background(Palette.Bg).padding(Space.l)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).tvFocusVisual(true, CircleShape)) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(Palette.Surface),
                            contentAlignment = Alignment.Center
                        ) { Text("⌕", color = Palette.TextDim, fontSize = 18.sp) }
                    }
                    Box(Modifier.width(Space.m)) {}
                    Box(Modifier.size(40.dp)) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(Palette.Surface),
                            contentAlignment = Alignment.Center
                        ) { Text("⟳", color = Palette.TextDim, fontSize = 18.sp) }
                    }
                    Box(Modifier.width(Space.l)) {}
                    Box(Modifier.tvFocusVisual(true, RoundedCornerShape(Radius.pill))) {
                        Pill(text = "سيرفر ١", selected = true, onClick = {})
                    }
                    Box(Modifier.width(Space.s)) {}
                    Pill(text = "سيرفر ٢", selected = false, onClick = {})
                }
                Row(Modifier.padding(top = Space.xxl), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.tvFocusVisual(true, RoundedCornerShape(Radius.m))) {
                        Column(
                            Modifier.clip(RoundedCornerShape(Radius.m)).background(Palette.BgSoft)
                                .padding(horizontal = Space.l, vertical = Space.s),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("⌂", color = Palette.Violet, fontSize = 20.sp)
                            Text("الرئيسية", color = Palette.Violet, fontSize = 12.sp)
                        }
                    }
                    Box(Modifier.width(Space.l)) {}
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("▷", color = Palette.TextFaint, fontSize = 20.sp)
                        Text("مباشر", color = Palette.TextDim, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
