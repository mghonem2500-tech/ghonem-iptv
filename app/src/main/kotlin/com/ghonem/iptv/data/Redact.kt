package com.ghonem.iptv.data

/**
 * Xtream stream and API URLs carry the subscription username and password in the path, so any
 * exception message that quotes a URL can leak them into logcat. Everything below the host is
 * dropped before a message reaches a log line.
 */
object Redact {
    private val urlTail = Regex("(https?://[^/\\s\"']+)(/[^\\s\"']*)?")

    fun text(message: String?): String {
        if (message.isNullOrBlank()) return ""
        return urlTail.replace(message) { m -> m.groupValues[1] + "/..." }
    }

    fun throwable(t: Throwable): String = t.javaClass.simpleName + ": " + text(t.message)
}
