package com.ghonem.iptv

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Category
import com.ghonem.iptv.data.LiveChannel
import com.ghonem.iptv.data.SeriesItem
import com.ghonem.iptv.data.VodItem
import com.ghonem.iptv.ui.HomeScreen
import com.ghonem.iptv.ui.ProfileSheet
import com.ghonem.iptv.ui.theme.GhonemTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.util.Locale

/** The profile sheet as the fourth store screenshot, over the home screen it opens from. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w411dp-h731dp-xxhdpi")
class V65ProfileShotTest {

    private fun state(): AppState {
        val s = AppState(ApplicationProvider.getApplicationContext())
        s.loggedIn = true
        s.user = "mohamed"
        s.pass = "demo"
        s.status = "Active"
        val arts = listOf("cat_films", "cat_series", "cat_channels", "cat_favourites", "nav_films", "nav_series", "nav_channels", "nav_favourites")
            .map { "android.resource://com.ghonem.iptv/drawable/" + it }
        fun art(i: Int) = arts[i % arts.size]
        s.liveCats = listOf(Category("1", "قنوات عربية"), Category("2", "رياضة"), Category("3", "أخبار"))
        s.live = (101..108).mapIndexed { i, id -> LiveChannel(id, "قناة " + id, art(i), "1", null) }
        s.vodCats = listOf(Category("10", "أفلام عربية"))
        s.vod = (201..208).mapIndexed { i, id ->
            VodItem(id, "فيلم " + id, art(i + 1), "7." + (id % 9), "mp4", "10", null, 1_700_000_000L + id)
        }
        s.seriesCats = listOf(Category("20", "مسلسلات تركية"))
        s.series = (301..304).mapIndexed { i, id ->
            SeriesItem(id, "مسلسل " + id, art(i + 2), "8." + (id % 9), "20", 1_700_000_000L + id)
        }
        return s
    }

    @Test
    fun profile() {
        Locale.setDefault(Locale.forLanguageTag("ar-EG"))
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val s = state()
        activity.setContent {
            GhonemTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        HomeScreen(s, onPlay = {})
                        ProfileSheet(s, onClose = {}, onAddAccount = {})
                    }
                }
            }
        }
        var waited = 0
        while (waited < 2600) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(50)
            waited += 50
        }
        val base: View = activity.window.decorView
        base.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY)
        )
        base.layout(0, 0, 1080, 1920)
        shadowOf(Looper.getMainLooper()).idle()

        val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        base.draw(canvas)

        val dialog = ShadowDialog.getLatestDialog()
        if (dialog != null && dialog.window != null) {
            val sheet = dialog.window!!.decorView
            sheet.measure(
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.AT_MOST)
            )
            sheet.layout(0, 0, sheet.measuredWidth, sheet.measuredHeight)
            shadowOf(Looper.getMainLooper()).idle()
            canvas.drawColor(Color.argb(150, 0, 0, 0))
            canvas.save()
            canvas.translate(0f, ((1920 - sheet.measuredHeight) / 2).toFloat())
            sheet.draw(canvas)
            canvas.restore()
            println("sheet " + sheet.measuredWidth + "x" + sheet.measuredHeight)
        } else {
            println("no dialog window")
        }
        val dir = File("build/store65")
        dir.mkdirs()
        File(dir, "store-4-profile.png").outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        println("rendered store-4-profile")
    }
}
