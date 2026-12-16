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
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghonem.iptv.data.Messages
import com.ghonem.iptv.ui.ExpiryCard
import com.ghonem.iptv.ui.theme.GhonemTheme
import com.ghonem.iptv.ui.theme.Palette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Draws the renewal reminder so it can be looked at, and pins the sentences it is allowed
 * to say: days only, no dates, no ids, no addresses.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ExpiryDialogRenderTest {

    private fun render(name: String, width: Int = 1080, height: Int = 2280, block: @Composable () -> Unit) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            GhonemTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(modifier = Modifier.fillMaxSize()) { block() }
                }
            }
        }
        var waited = 0
        while (waited < 1500) {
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
        println("rendered $name -> " + File(dir, "$name.png").absolutePath)
    }

    @Test
    fun sevenDaysLeft() {
        render("expiry-7-days") {
            Box(
                modifier = Modifier.fillMaxSize().background(Palette.Bg),
                contentAlignment = Alignment.Center
            ) {
                ExpiryCard(daysLeft = 7, onDismiss = {})
            }
        }
    }

    @Test
    fun threeDaysLeft() {
        render("expiry-3-days") {
            Box(
                modifier = Modifier.fillMaxSize().background(Palette.Bg),
                contentAlignment = Alignment.Center
            ) {
                ExpiryCard(daysLeft = 3, onDismiss = {})
            }
        }
    }

    @Test
    fun alreadyExpired() {
        render("expiry-expired") {
            Box(
                modifier = Modifier.fillMaxSize().background(Palette.Bg),
                contentAlignment = Alignment.Center
            ) {
                ExpiryCard(daysLeft = -2, onDismiss = {})
            }
        }
    }

    @Test
    fun sentencesCarryDaysOnly() {
        assertTrue(Messages.renewalLine(7).contains("7"))
        assertTrue(Messages.renewalLine(0).contains("النهاردة"))
        assertTrue(Messages.renewalLine(-3).contains("انتهى"))
        assertEquals("باقي يوم واحد على آخر الاشتراك. عايز تجدد؟ كلّمنا على واتساب.", Messages.renewalLine(1))
        assertEquals("باقي يومين على آخر الاشتراك. عايز تجدد؟ كلّمنا على واتساب.", Messages.renewalLine(2))
        // No dates, no ids, no addresses anywhere in the reminder.
        for (days in listOf(-5, -1, 0, 1, 2, 5, 7)) {
            val line = Messages.renewalLine(days) + Messages.RENEW_TITLE + Messages.EXPIRED_TITLE
            assertTrue("no slashes or dates in: " + line, !line.contains("/") && !line.contains(":"))
            assertTrue("no http in: " + line, !line.contains("http"))
            assertTrue("no digits beyond the day count in: " + line, !Regex("[0-9]{3,}").containsMatchIn(line))
        }
    }
}
