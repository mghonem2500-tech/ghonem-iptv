package com.ghonem.iptv

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Category
import com.ghonem.iptv.data.LiveChannel
import com.ghonem.iptv.ui.ChannelCardGrid
import com.ghonem.iptv.ui.LocalTv
import com.ghonem.iptv.ui.SettingsScreen
import com.ghonem.iptv.ui.theme.GhonemTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 1.0.83: a landscape phone (870x410dp) gets three columns, and the settings row that adds it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w870dp-h410dp-420dpi")
class V83ShotsTest {

    private val base = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun localised(): android.content.Context {
        val locale = java.util.Locale("ar", "EG")
        val config = Configuration(base.resources.configuration)
        config.setLocales(android.os.LocaleList(locale))
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    private fun settle(millis: Int = 1400) {
        var waited = 0
        while (waited < millis) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(50)
            waited += 50
        }
    }

    private fun capture(activity: ComponentActivity, name: String, width: Int, height: Int) {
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
        println("rendered $name ${width}x$height")
    }

    private fun render(block: @Composable () -> Unit): ComponentActivity {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ctx = localised()
        activity.setContent {
            GhonemTheme {
                CompositionLocalProvider(
                    LocalContext provides ctx,
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalTv provides false
                ) {
                    Surface(modifier = Modifier.fillMaxSize()) { block() }
                }
            }
        }
        activity.onWindowFocusChanged(true)
        settle()
        return activity
    }

    private fun channels(): List<LiveChannel> = listOf(
        LiveChannel(101, "beIN SPORTS 1 HD", null, "2", null),
        LiveChannel(102, "beIN SPORTS 2 HD", null, "2", null),
        LiveChannel(103, "MBC 1", null, "1", null),
        LiveChannel(104, "MBC 2", null, "1", null),
        LiveChannel(105, "SS Sport 1", null, "2", null),
        LiveChannel(106, "Dubai Sports", null, "2", null),
        LiveChannel(107, "الجزيرة مباشر", null, "1", null),
        LiveChannel(108, "beIN SPORTS 3 HD", null, "2", null),
        LiveChannel(109, "Rotana Cinema", null, "1", null)
    )

    @Test
    fun channelsLandscapePhone() {
        val activity = render {
            ChannelCardGrid(
                channels = channels(),
                lockedOf = { false },
                favOf = { false },
                onFav = {},
                onOpen = {}
            )
        }
        capture(activity, "v83-channels-land", 2280, 1080)
    }

    @Test
    fun settingsBehaviourLandscapePhone() {
        val state = AppState(base)
        state.loggedIn = true
        state.user = "mohamed"
        state.pass = "demo"
        state.liveCats = listOf(Category("1", "قنوات عربية"), Category("2", "رياضة"))
        val activity = render { SettingsScreen(state, onBack = {}, initialSection = "player") }
        capture(activity, "v83-settings-land", 2280, 1080)
        // Taller pass so the behaviour card is fully in the picture.
        capture(activity, "v83-settings-behaviour", 2280, 2400)
    }
}
