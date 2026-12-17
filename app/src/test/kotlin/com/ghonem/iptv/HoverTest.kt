package com.ghonem.iptv

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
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
import com.ghonem.iptv.ui.TvActive
import com.ghonem.iptv.ui.tvClickable
import com.ghonem.iptv.ui.theme.GhonemTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The pointer path, driven for real: a mouse moves onto a target and the active visual (the
 * ring, the glow, the lift) has to switch on, then off again when the pointer leaves.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class HoverTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun thePointerLightsTheTargetAndClearsWhenItLeaves() {
        rule.setContent {
            GhonemTheme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    Box(
                        Modifier
                            .align(Alignment.Center)
                            .size(160.dp)
                            .tvClickable { },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("card")
                    }
                }
            }
        }
        val active = SemanticsMatcher.expectValue(TvActive, true)
        val idle = SemanticsMatcher.expectValue(TvActive, false)

        rule.onNodeWithText("card").assert(idle)
        rule.onNodeWithText("card").performMouseInput { moveTo(center) }
        rule.onNodeWithText("card").assert(active)
        rule.onNodeWithText("card").performMouseInput { moveTo(Offset(2f, 2f)) }
        rule.onNodeWithText("card").assert(idle)
    }
}

/** 1.0.49 at TV size: the home screen with his tiles, and the series page on its own. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1920dp-h1080dp-mdpi")
class TvShotsTest {

    private fun seeded(): AppState {
        val state = AppState(ApplicationProvider.getApplicationContext())
        state.loggedIn = true
        state.user = "mohamed"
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

    private fun render(name: String, block: @androidx.compose.runtime.Composable () -> Unit) {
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
            View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, 1920, 1080)
        shadowOf(Looper.getMainLooper()).idle()
        val bitmap = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = File("build/screenshots")
        dir.mkdirs()
        File(dir, "$name.png").outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        println("rendered $name")
    }

    @Test
    fun homeAtTvSize() {
        val state = seeded()
        render("v49-home-tv") { HomeScreen(state, onPlay = {}) }
    }

    @Test
    fun seriesPageAtTvSize() {
        val state = seeded()
        render("v49-series-tv") {
            com.ghonem.iptv.ui.SeriesDetailScreen(
                state = state,
                series = state.series.first(),
                onBack = {},
                onPlay = {}
            )
        }
    }
}
