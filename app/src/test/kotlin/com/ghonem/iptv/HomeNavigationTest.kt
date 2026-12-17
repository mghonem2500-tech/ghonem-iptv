package com.ghonem.iptv

import android.content.Context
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
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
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
import com.ghonem.iptv.update.UpdateInfo
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private fun seededState(): AppState {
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

/**
 * The click path, not just the picture: a series card on the home screen has to open the
 * series detail. It used to do nothing at all, which is what he reported.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class HomeNavigationTest {

    @get:Rule
    val rule = createComposeRule()

    private fun home() {
        val state = seededState()
        rule.setContent {
            GhonemTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        HomeScreen(state, onPlay = {})
                    }
                }
            }
        }
    }

    private fun backLabel(): String =
        ApplicationProvider.getApplicationContext<Context>().getString(R.string.back)

    @Test
    fun tappingASeriesInTheLatestSliderOpensTheSeries() {
        home()
        val cards = rule.onAllNodesWithTag("latest-card")
        assertTrue("the latest slider rendered no cards", cards.fetchSemanticsNodes().isNotEmpty())
        cards[0].performClick()
        rule.onNodeWithContentDescription(backLabel()).assertExists()
    }

    @Test
    fun tappingASeriesInTheSeriesRailOpensTheSeries() {
        home()
        // The rail sits below the fold, so the feed has to be scrolled to it first, exactly
        // as a person would scroll to reach it.
        rule.onNodeWithTag("home-feed").performScrollToNode(hasTestTag("home-series-card"))
        val cards = rule.onAllNodesWithTag("home-series-card")
        val nodes = cards.fetchSemanticsNodes()
        assertTrue("the series rail was not on screen to click", nodes.isNotEmpty())
        cards[0].performClick()
        rule.onNodeWithContentDescription(backLabel()).assertExists()
    }
}

/** 1.0.48 screenshots: the home screen with the slider, art tiles and glass bar, and the
 *  login screen carrying the update notice. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class V48ShotsTest {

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
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, 1080, 2280)
        shadowOf(Looper.getMainLooper()).idle()
        val bitmap = Bitmap.createBitmap(1080, 2280, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = File("build/screenshots")
        dir.mkdirs()
        File(dir, "$name.png").outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        println("rendered $name")
    }

    @Test
    fun home() {
        val state = seededState()
        render("v48-home") { HomeScreen(state, onPlay = {}) }
    }

    @Test
    fun loginWithUpdate() {
        val state = AppState(ApplicationProvider.getApplicationContext())
        state.loggedIn = false
        render("v48-login-update") {
            LoginScreen(
                state,
                update = UpdateInfo(10048, "1.0.48", "https://example.com/app.apk", null),
                onDownloadUpdate = {}
            )
        }
    }
}
