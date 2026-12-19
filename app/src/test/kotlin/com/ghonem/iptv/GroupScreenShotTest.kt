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
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghonem.iptv.data.LiveChannel
import com.ghonem.iptv.ui.ChannelCardGrid
import com.ghonem.iptv.ui.LocalTv
import com.ghonem.iptv.ui.ScreenHeader
import com.ghonem.iptv.ui.theme.GhonemTheme
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Space
import androidx.compose.foundation.layout.padding
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The whole group screen: the one collapsed header, then the cards. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp-tvdpi")
class GroupScreenShotTest {

    private fun settle(millis: Int = 1600) {
        var waited = 0
        while (waited < millis) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(50)
            waited += 50
        }
    }

    private fun capture(activity: ComponentActivity, name: String, width: Int = 1920, height: Int = 1080) {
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
    fun groupScreen() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val channels = listOf(
            LiveChannel(101, "beIN SPORTS 1 HD", null, "2", null),
            LiveChannel(102, "beIN SPORTS 2 HD", null, "2", null),
            LiveChannel(103, "MBC 1", null, "1", null),
            LiveChannel(104, "MBC 2", null, "1", null),
            LiveChannel(105, "SS Sport 1", null, "2", null),
            LiveChannel(106, "Dubai Sports", null, "2", null),
            LiveChannel(107, "beIN SPORTS 3 HD", null, "2", null),
            LiveChannel(108, "MBC 3", null, "1", null)
        )
        activity.setContent {
            GhonemTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalTv provides true) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize().background(Palette.Bg)) {
                            ScreenHeader("مباشر · رياضة", onBack = {}, topInset = false, compact = true)
                            Box(Modifier.padding(horizontal = Space.l)) { }
                            ChannelCardGrid(
                                channels = channels,
                                lockedOf = { false },
                                favOf = { false },
                                onFav = {},
                                onOpen = {}
                            )
                        }
                    }
                }
            }
        }
        activity.onWindowFocusChanged(true)
        settle()
        capture(activity, "group-screen-tv", 1920, 1080)
        capture(activity, "group-screen-phone", 1080, 2280)
    }
}
