package com.ghonem.iptv

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghonem.iptv.data.Epg
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class EpgParserTest {

    private fun stream(xml: String) = ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8))

    private fun epoch(text: String): Long {
        val fmt = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.parse(text).time
    }

    @Test
    fun parsesProgrammesAndSortsThem() {
        val xml = """
            <tv>
              <programme start="20260101130000 +0000" stop="20260101140000 +0000" channel="c1">
                <title>الثانية</title>
              </programme>
              <programme start="20260101120000 +0000" stop="20260101130000 +0000" channel="c1">
                <title>الأولى</title>
                <desc>وصف</desc>
              </programme>
            </tv>
        """.trimIndent()
        val guide = Epg.parse(stream(xml))
        val list = guide["c1"]
        assertTrue("channel c1 should be present", list != null)
        assertEquals(2, list!!.size)
        assertEquals("الأولى", list[0].title)
        assertEquals("الثانية", list[1].title)
        assertEquals(epoch("20260101120000 +0000"), list[0].startMs)
        assertEquals(epoch("20260101130000 +0000"), list[0].stopMs)
        assertEquals("وصف", list[0].description)
    }

    @Test
    fun malformedFeedReturnsNoGuide() {
        val guide = Epg.parse(stream("<tv><programme start=\"20260101120000 +0000\" channel=\"c1\"><title>قطع"))
        assertTrue("a broken document must not throw and must yield nothing", guide.isEmpty())
    }

    @Test
    fun programmeWithoutChannelIsSkipped() {
        val xml = """
            <tv>
              <programme start="20260101120000 +0000" stop="20260101130000 +0000">
                <title>بلا قناة</title>
              </programme>
              <programme start="20260101120000 +0000" stop="20260101130000 +0000" channel="c2">
                <title>لها قناة</title>
              </programme>
            </tv>
        """.trimIndent()
        val guide = Epg.parse(stream(xml))
        assertEquals(setOf("c2"), guide.keys)
        assertEquals(1, guide["c2"]!!.size)
    }

    @Test
    fun badTimestampsAreSkipped() {
        val xml = """
            <tv>
              <programme start="not-a-time" stop="20260101130000 +0000" channel="c1">
                <title>بداية خاطئة</title>
              </programme>
              <programme start="20260101140000 +0000" stop="20260101130000 +0000" channel="c1">
                <title>نهاية قبل البداية</title>
              </programme>
              <programme start="20260101120000 +0000" stop="20260101130000 +0000" channel="c1">
                <title>سليمة</title>
              </programme>
            </tv>
        """.trimIndent()
        val list = Epg.parse(stream(xml))["c1"]
        assertTrue(list != null)
        assertEquals(1, list!!.size)
        assertEquals("سليمة", list[0].title)
    }

    @Test
    fun programmeWithoutTitleIsSkipped() {
        val xml = """
            <tv>
              <programme start="20260101120000 +0000" stop="20260101130000 +0000" channel="c1">
              </programme>
            </tv>
        """.trimIndent()
        assertTrue(Epg.parse(stream(xml)).isEmpty())
    }

    @Test
    fun feedUrlUsesTheProviderBase() {
        val url = Epg.url("http://panel.example:2095/", "user1", "pass1")
        assertEquals("http://panel.example:2095/xmltv.php?username=user1&password=pass1", url)
        assertEquals("", Epg.url("", "user1", "pass1"))
    }
}
