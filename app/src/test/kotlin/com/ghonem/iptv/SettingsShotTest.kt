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
import com.ghonem.iptv.data.SeriesItem
import com.ghonem.iptv.data.VodItem
import com.ghonem.iptv.ui.SettingsScreen
import com.ghonem.iptv.ui.theme.GhonemTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsShotTest {

    private val base = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun localised(tag: String): android.content.Context {
        val locale = if (tag == "en") java.util.Locale("en") else java.util.Locale("ar", "EG")
        val config = Configuration(base.resources.configuration)
        config.setLocales(android.os.LocaleList(locale))
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    private fun render(name: String, tag: String = "ar", block: @Composable () -> Unit) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ctx = localised(tag)
        activity.setContent {
            GhonemTheme {
                CompositionLocalProvider(
                    LocalContext provides ctx,
                    LocalLayoutDirection provides if (tag == "en") LayoutDirection.Ltr else LayoutDirection.Rtl
                ) {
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

    private fun seeded(): AppState {
        val state = AppState(base)
        state.loggedIn = true
        state.user = "mohamed"
        state.pass = "demo"
        state.liveCats = listOf(Category("1", "قنوات عربية"), Category("2", "رياضة"))
        state.vodCats = listOf(Category("10", "أفلام عربية"))
        state.vod = listOf(VodItem(201, "فيلم 201", null, "7.3", "mp4", "10"))
        state.seriesCats = listOf(Category("20", "مسلسلات تركية"))
        state.series = listOf(SeriesItem(301, "مسلسل 301", null, "8.1", "20"))
        return state
    }

    @Test
    fun settingsGrid() {
        val state = seeded()
        render("v45-settings-grid") { SettingsScreen(state, onBack = {}) }
    }

    @Test
    fun settingsPlayerSection() {
        val state = seeded()
        state.setAutoplayNext(true)
        state.setResumeEnabled(false)
        render("v45-settings-player") { SettingsScreen(state, onBack = {}, initialSection = "player") }
    }

    @Test
    fun settingsAvSection() {
        val state = seeded()
        state.setSubtitleOn(true)
        render("v45-settings-av") { SettingsScreen(state, onBack = {}, initialSection = "av") }
    }

    @Test
    fun settingsParentalSection() {
        val state = seeded()
        state.setParentalPin("1234")
        state.lockCategory("2", true)
        render("v45-settings-parental") { SettingsScreen(state, onBack = {}, initialSection = "parental") }
    }
}
