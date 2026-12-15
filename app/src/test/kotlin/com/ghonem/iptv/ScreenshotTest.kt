package com.ghonem.iptv

import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Category
import com.ghonem.iptv.data.LiveChannel
import com.ghonem.iptv.data.SeriesItem
import com.ghonem.iptv.data.VodItem
import com.ghonem.iptv.ui.HomeScreen
import com.ghonem.iptv.ui.LoginScreen
import com.ghonem.iptv.ui.theme.GhonemTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private fun seededState(): AppState {
        val state = AppState(ApplicationProvider.getApplicationContext())
        state.loggedIn = true
        state.user = "demo"
        state.pass = "demo"
        state.serverIndex = 0
        state.liveCats = listOf(
            Category("1", "قنوات عربية"),
            Category("2", "رياضة"),
            Category("3", "أفلام أجنبية"),
            Category("4", "قنوات إخبارية"),
            Category("5", "أطفال"),
            Category("6", "وثائقي")
        )
        state.live = listOf(
            LiveChannel(101, "beIN SPORTS 1", null, "2", null),
            LiveChannel(102, "MBC 1", null, "1", null),
            LiveChannel(103, "Al Jazeera", null, "4", null)
        )
        state.vodCats = listOf(Category("10", "أفلام عربية"), Category("11", "أفلام أجنبية"))
        state.vod = listOf(VodItem(201, "فيلم تجريبي", null, "7.5", "mp4", "10"))
        state.seriesCats = listOf(Category("20", "مسلسلات تركية"))
        state.series = listOf(SeriesItem(301, "مسلسل تجريبي", null, "8.1", "20"))
        return state
    }

    private fun save(name: String) {
        compose.mainClock.advanceTimeBy(400)
        val raw = compose.onRoot().captureToImage().asAndroidBitmap()
        val bitmap = if (raw.config == Bitmap.Config.ARGB_8888) raw else raw.copy(Bitmap.Config.ARGB_8888, false)
        val dir = File("build/screenshots")
        dir.mkdirs()
        File(dir, name + ".png").outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    private fun content(block: @androidx.compose.runtime.Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            GhonemTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        block()
                    }
                }
            }
        }
    }

    @Test
    fun loginScreen() {
        val state = AppState(ApplicationProvider.getApplicationContext())
        content { LoginScreen(state) }
        save("01-login")
    }

    @Test
    fun homeScreen() {
        val state = seededState()
        content { HomeScreen(state, onPlay = {}) }
        save("02-home-servers")
    }
}
