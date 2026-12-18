package com.ghonem.iptv

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Category
import com.ghonem.iptv.data.LiveChannel
import com.ghonem.iptv.data.SectionState
import com.ghonem.iptv.data.SeriesItem
import com.ghonem.iptv.data.VodItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * A server switch has to leave nothing behind. If any of this fails, the new server's screen can
 * show the old server's catalogue until the app is restarted, which is the bug he hit.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SwitchInvalidationTest {

    private fun loaded(): AppState {
        val s = AppState(ApplicationProvider.getApplicationContext())
        s.loggedIn = true
        s.user = "mohamed"
        s.pass = "demo"
        s.liveCats = listOf(Category("1", "قنوات"))
        s.vodCats = listOf(Category("2", "أفلام"))
        s.seriesCats = listOf(Category("3", "مسلسلات"))
        s.live = listOf(LiveChannel(1, "قناة", null, "1", null))
        s.vod = listOf(VodItem(2, "فيلم", null, "7.0", "mp4", "2"))
        s.series = listOf(SeriesItem(3, "مسلسل", null, "8.0", "3"))
        s.liveSection = SectionState.DONE
        s.vodSection = SectionState.DONE
        s.seriesSection = SectionState.DONE
        s.catalogueBusy = true
        return s
    }

    @Test
    fun switchLeavesNoCatalogueBehind() {
        val s = loaded()
        s.invalidateCatalogue()
        assertTrue("live must be empty", s.live.isEmpty())
        assertTrue("vod must be empty", s.vod.isEmpty())
        assertTrue("series must be empty", s.series.isEmpty())
        assertTrue("live categories must be empty", s.liveCats.isEmpty())
        assertTrue("vod categories must be empty", s.vodCats.isEmpty())
        assertTrue("series categories must be empty", s.seriesCats.isEmpty())
        assertEquals(SectionState.IDLE, s.liveSection)
        assertEquals(SectionState.IDLE, s.vodSection)
        assertEquals(SectionState.IDLE, s.seriesSection)
        assertFalse("nothing may still look like it is loading", s.catalogueBusy)
        assertEquals(null, s.catalogueError)
    }
}
