package com.ghonem.iptv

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
import com.ghonem.iptv.ui.LocalTv
import com.ghonem.iptv.ui.LoginScreen
import com.ghonem.iptv.ui.theme.GhonemTheme
import com.ghonem.iptv.update.UpdateInfo
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 1.0.84: the login screen on a landscape phone, beside the portrait and TV versions. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w870dp-h410dp-420dpi")
class V84ShotsTest {

    private fun arabic(): android.content.Context {
        val base = ApplicationProvider.getApplicationContext<android.content.Context>()
        val locale = java.util.Locale("ar", "EG")
        val config = android.content.res.Configuration(base.resources.configuration)
        config.setLocales(android.os.LocaleList(locale))
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    private fun render(name: String, tv: Boolean = false, width: Int, height: Int, content: @Composable () -> Unit) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ctx = arabic()
        activity.setContent {
            GhonemTheme {
                CompositionLocalProvider(
                    LocalContext provides ctx,
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalTv provides tv
                ) {
                    Surface(modifier = Modifier.fillMaxSize()) { content() }
                }
            }
        }
        activity.onWindowFocusChanged(true)
        var waited = 0
        while (waited < 1400) {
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
        println("rendered $name ${width}x$height")
    }

    private fun state() = AppState(ApplicationProvider.getApplicationContext())

    @Test
    fun loginLandscapePhone() {
        render("v84-login-land", width = 2280, height = 1080) { LoginScreen(state()) }
    }

    @Test
    fun loginLandscapePhoneWithUpdate() {
        val update = UpdateInfo(10084, "1.0.84", "https://example.invalid/x.apk", "notes")
        render("v84-login-land-update", width = 2280, height = 1080) {
            LoginScreen(state(), update = update, onDownloadUpdate = {})
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
    fun loginPortraitPhone() {
        render("v84-login-portrait", width = 1080, height = 2280) { LoginScreen(state()) }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h720dp-tvdpi")
    fun loginTv() {
        render("v84-login-tv", tv = true, width = 1920, height = 1080) { LoginScreen(state()) }
    }
}
