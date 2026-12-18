package com.ghonem.iptv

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
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Category
import com.ghonem.iptv.data.LiveChannel
import com.ghonem.iptv.data.Programme
import com.ghonem.iptv.ui.GuideScreen
import com.ghonem.iptv.ui.LiveTab
import com.ghonem.iptv.ui.theme.GhonemTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Locale

/** Store shots for the two 1.0.66 features: the guide in use, and a locked channel. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w411dp-h731dp-xxhdpi")
class V66FeatureShotsTest {

    private val channelNames = listOf("قناة الرياضة", "أفلام عربية", "قنوات الأخبار", "مسلسلات تركية", "قنوات الأطفال", "موسيقى")

    private fun state(): AppState {
        val s = AppState(ApplicationProvider.getApplicationContext())
        s.loggedIn = true
        s.user = "mohamed"
        s.pass = "demo"
        s.liveCats = listOf(Category("1", "قنوات عربية"), Category("2", "رياضة"), Category("3", "أخبار"))
        val art = "android.resource://com.ghonem.iptv/drawable/cat_channels"
        s.live = channelNames.mapIndexed { i, name -> LiveChannel(101 + i, name, art, "1", "epg" + (101 + i)) }
        return s
    }

    private fun guideData(): Map<String, List<Programme>> {
        val now = System.currentTimeMillis()
        val hour = 60L * 60L * 1000L
        val base = now - (now % hour)
        val titles = listOf(
            listOf("مباراة الأهلي والزمالك", "تحليل المباراة", "أخبار الرياضة"),
            listOf("فيلم الليلة", "فيلم الأكشن", "فيلم الكوميديا"),
            listOf("نشرة الأخبار", "تقرير الأسبوع", "حوار المساء"),
            listOf("مسلسل الحارة", "مسلسل الجيران", "مسلسل الصحراء"),
            listOf("كرتون الصباح", "حكايات الأطفال", "أغاني الأطفال"),
            listOf("أغاني عربية", "حفلة الليلة", "موسيقى هادئة")
        )
        val out = HashMap<String, List<Programme>>()
        channelNames.forEachIndexed { i, _ ->
            val id = "epg" + (101 + i)
            out[id] = titles[i].mapIndexed { j, title ->
                val start = base + (j - 1) * hour
                Programme(id, title, null, start, start + hour)
            }
        }
        return out
    }

    private fun shot(name: String, build: @androidx.compose.runtime.Composable () -> Unit) {
        Locale.setDefault(Locale.forLanguageTag("ar-EG"))
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            GhonemTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(modifier = Modifier.fillMaxSize()) { build() }
                }
            }
        }
        var waited = 0
        while (waited < 2200) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(50)
            waited += 50
        }
        val view: View = activity.window.decorView
        view.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, 1080, 1920)
        shadowOf(Looper.getMainLooper()).idle()
        val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = File("build/store66")
        dir.mkdirs()
        File(dir, name + ".png").outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        println("rendered " + name)
    }

    @Test
    fun guide() {
        val s = state()
        s.setEpgEnabled(true)
        s.epg = guideData()
        val cat = s.liveCats.first()
        val channels = s.live.filter { it.categoryId == cat.id }
        shot("v66-guide") { GuideScreen(s, channels, cat.name, onBack = {}, onPlay = {}) }
    }

    @Test
    fun parental() {
        val s = state()
        s.setEpgEnabled(true)
        s.epg = guideData()
        s.setParentalPin("1234")
        s.setParentalEnabled(true)
        s.lockChannel("102", true)
        val cat = s.liveCats.first()
        shot("v66-parental") { LiveTab(s, onPlay = {}, initialCategory = cat) }
    }
}
