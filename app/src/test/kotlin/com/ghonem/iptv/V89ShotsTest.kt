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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.SavedAccount
import com.ghonem.iptv.ui.LocalTv
import com.ghonem.iptv.ui.LoginScreen
import com.ghonem.iptv.ui.theme.GhonemTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 1.0.86: the login screen with saved users on a landscape phone. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w870dp-h410dp-420dpi")
class V89ShotsTest {

    private fun arabic(): android.content.Context {
        val base = ApplicationProvider.getApplicationContext<android.content.Context>()
        val locale = java.util.Locale("ar", "EG")
        val config = Configuration(base.resources.configuration)
        config.setLocales(android.os.LocaleList(locale))
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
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
        println("rendered $name")
    }

    @Test
    fun loginWithSavedUsers() {
        val state = AppState(ApplicationProvider.getApplicationContext())
        state.accounts = listOf(
            SavedAccount("medo", "x", 0, "2027-03-01 12:00:00"),
            SavedAccount("medo_old", "y", 1, "2025-01-01 00:00:00"),
            SavedAccount("friend", "z", 0, null)
        )
        state.user = "medo"
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ctx = arabic()
        activity.setContent {
            GhonemTheme {
                CompositionLocalProvider(
                    LocalContext provides ctx,
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalTv provides false
                ) {
                    Surface(modifier = Modifier.fillMaxSize()) { LoginScreen(state) }
                }
            }
        }
        var waited = 0
        while (waited < 1400) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(50)
            waited += 50
        }
        capture(activity, "v89-login-users", 2280, 1080)
    }
}
