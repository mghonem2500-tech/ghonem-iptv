package com.ghonem.iptv.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** One notice shown on the notifications screen. */
data class Notice(
    val id: String,
    val title: String,
    val body: String,
    val url: String? = null,
    val at: Long = 0L
)

/**
 * The messages pushed from the owner's own site.
 *
 * The feed is a plain JSON array, either at the top level or under "notices", of objects
 * with title, body and optional url and date. Nothing else is required, and every failure
 * (empty url, no network, bad json, a slow server) simply returns an empty list: the
 * built-in notices never depend on this.
 *
 * TO CHANGE THE FEED: set FEED_URL to the https address of that json file.
 */
object Notices {

    /** Empty means the external feed is off. Point this at the owner's site when it exists. */
    const val FEED_URL = ""

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun fetch(url: String = FEED_URL): List<Notice> {
        if (url.isBlank()) return emptyList()
        return withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder().url(url).header("User-Agent", "GhonemTv").build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val body = response.body?.string() ?: return@withContext emptyList()
                    parse(body)
                }
            } catch (e: Throwable) {
                Log.w("GhonemIPTV", "notices feed unavailable: " + e.javaClass.simpleName)
                emptyList()
            }
        }
    }

    private fun parse(body: String): List<Notice> {
        val array: JSONArray = try {
            val trimmed = body.trim()
            if (trimmed.startsWith("[")) JSONArray(trimmed)
            else JSONObject(trimmed).optJSONArray("notices") ?: JSONArray()
        } catch (e: Throwable) {
            return emptyList()
        }
        val out = ArrayList<Notice>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val title = item.optString("title", "").ifBlank { continue }
            out.add(
                Notice(
                    id = item.optString("id", "feed-" + index),
                    title = title,
                    body = item.optString("body", ""),
                    url = item.optString("url", "").ifBlank { null },
                    at = item.optLong("date", 0L)
                )
            )
        }
        return out
    }
}
