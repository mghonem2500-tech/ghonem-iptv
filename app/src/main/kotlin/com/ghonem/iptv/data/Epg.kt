package com.ghonem.iptv.data

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** One programme in a channel's schedule. Times are epoch milliseconds. */
data class Programme(
    val channelId: String,
    val title: String,
    val description: String?,
    val startMs: Long,
    val stopMs: Long
)

/**
 * XMLTV, which is what Xtream panels serve at /xmltv.php. Only what the guide shows is
 * parsed: channel id, title, description and the start/stop times.
 */
object Epg {

    /** The guide feed for a panel. Returns "" when there is no usable base address. */
    fun url(baseUrl: String, user: String, pass: String): String {
        val base = baseUrl.trim().trimEnd('/')
        if (base.isBlank() || user.isBlank()) return ""
        val sep = if (base.contains('?')) '&' else '?'
        return base + "/xmltv.php" + sep + "username=" + enc(user) + "&password=" + enc(pass)
    }

    private fun enc(v: String): String = java.net.URLEncoder.encode(v, "UTF-8")

    private val formats = listOf("yyyyMMddHHmmss Z", "yyyyMMddHHmmss", "yyyy-MM-dd HH:mm:ss Z")

    private fun parseTime(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val text = raw.trim()
        for (pattern in formats) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US)
                fmt.timeZone = TimeZone.getTimeZone("UTC")
                return fmt.parse(text)?.time ?: 0L
            } catch (_: Exception) {
            }
        }
        return 0L
    }

    /**
     * Reads the whole document and returns programmes per channel id, each list sorted by
     * start time. A malformed document returns an empty map rather than throwing.
     */
    fun parse(input: InputStream): Map<String, List<Programme>> {
        val out = HashMap<String, MutableList<Programme>>()
        try {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(input, null)
            var event = parser.eventType
            var channelId: String? = null
            var title: String? = null
            var desc: String? = null
            var start = 0L
            var stop = 0L
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> when (parser.name) {
                        "programme" -> {
                            channelId = parser.getAttributeValue(null, "channel")
                            start = parseTime(parser.getAttributeValue(null, "start"))
                            stop = parseTime(parser.getAttributeValue(null, "stop"))
                            title = null
                            desc = null
                        }
                        "title" -> if (channelId != null) title = parser.nextText()
                        "desc" -> if (channelId != null) desc = parser.nextText()
                    }
                    XmlPullParser.END_TAG -> if (parser.name == "programme") {
                        val id = channelId
                        val name = title
                        if (id != null && !name.isNullOrBlank() && start > 0L && stop > start) {
                            out.getOrPut(id) { ArrayList() }.add(
                                Programme(id, name.trim(), desc?.trim(), start, stop)
                            )
                        }
                        channelId = null
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
            return emptyMap()
        }
        return out.mapValues { (_, list) -> list.sortedBy { it.startMs } }
    }
}
