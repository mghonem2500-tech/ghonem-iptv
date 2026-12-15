package com.ghonem.iptv.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String?,
    val notes: String?
)

/**
 * Reads a tiny manifest from the public repo and compares it with the installed build.
 * The app never carries a token: the manifest and the APK are public files.
 */
object Updater {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun check(currentVersionCode: Int): UpdateInfo? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(UpdateConfig.MANIFEST_URL)
            .header("User-Agent", "GhonemIPTV/1.0")
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body?.string() ?: return@withContext null
                val json = JSONObject(body)
                val code = json.optInt("versionCode", 0)
                val apk = json.optString("apkUrl", "")
                if (code <= currentVersionCode || apk.isBlank()) return@withContext null
                UpdateInfo(
                    versionCode = code,
                    versionName = json.optString("versionName", ""),
                    apkUrl = apk,
                    sha256 = json.optString("sha256", "").ifBlank { null },
                    notes = json.optString("notes", "").ifBlank { null }
                )
            }
        } catch (e: Exception) {
            null
        }
    }

    fun openDownload(context: Context, url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(UpdateConfig.RELEASES_PAGE)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            } catch (ignored: Exception) {
                // no browser available
            }
        }
    }
}
