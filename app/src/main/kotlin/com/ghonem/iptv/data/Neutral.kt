package com.ghonem.iptv.data

/**
 * Strips server addresses out of any text before it can reach the screen.
 *
 * The rule for this app: no host, port or path is ever shown, including in error
 * messages, because the app gets handed to other people. Every path that can put
 * an exception message or a link on screen goes through [clean].
 */
object Neutral {

    private val withScheme = Regex("(?i)\\b(?:https?|rtsp|rtmp|udp|rtp|m3u8?)\\s*://\\S*")
    private val ipv4 = Regex("\\b\\d{1,3}(?:\\.\\d{1,3}){3}(?::\\d{1,5})?(?:/\\S*)?")
    private val host = Regex("(?i)\\b[a-z0-9](?:[a-z0-9-]*[a-z0-9])?(?:\\.[a-z0-9-]+)*\\.[a-z]{2,}(?::\\d{1,5})?(?:/\\S*)?")

    fun clean(text: String?): String {
        if (text.isNullOrBlank()) return ""
        var out = withScheme.replace(text, " ")
        out = ipv4.replace(out, " ")
        out = host.replace(out, " ")
        out = out.replace(Regex("[ \\t]{2,}"), " ")
        out = out.replace(Regex(" *\\n *"), "\n")
        out = out.replace(Regex("(?m)^\\s*[:،·\\-]+\\s*$"), "")
        out = out.replace(Regex("\\s*[:،·\\-]+\\s*$"), "")
        return out.trim()
    }

    /** Safe text for the screen, never blank. */
    fun message(text: String?, fallback: String): String {
        val cleaned = clean(text)
        return cleaned.ifBlank { fallback }
    }
}
