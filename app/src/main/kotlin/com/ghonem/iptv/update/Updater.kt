package com.ghonem.iptv.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val notes: String?
)

/**
 * Asks GitHub for the newest release of the public repo and compares its version code
 * with the installed one. No token is involved: the repo and the APK are public.
 *
 * versionCode is major*10000 + minor*100 + patch, which is exactly how the build sets
 * it, so a tag of v1.0.20 becomes 10020 and can be compared as a number.
 */
object Updater {

    private const val API = "https://api.github.com/repos/mghonem2500-tech/ghonem-iptv/releases/latest"
    private const val API_LIST = "https://api.github.com/repos/mghonem2500-tech/ghonem-iptv/releases?per_page=100"
    private const val MANIFEST_JSON = "https://raw.githubusercontent.com/mghonem2500-tech/ghonem-iptv/main/update.json"

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun codeFromTag(tag: String): Int {
        val parts = tag.trim().removePrefix("v").split(".", "-", "_").mapNotNull { it.toIntOrNull() }
        if (parts.isEmpty()) return 0
        val major = parts.getOrElse(0) { 0 }
        val minor = parts.getOrElse(1) { 0 }
        val patch = parts.getOrElse(2) { 0 }
        return major * 10000 + minor * 100 + patch
    }

    /**
     * The newest published release that is actually newer than what is installed.
     *
     * It reads the whole release list and takes the highest version code, rather than trusting
     * the "latest" release GitHub points at: that pointer follows creation date, so an older
     * build republished or restored later can become "latest" while a newer one exists. Three
     * sources are tried in order and the highest wins, so one failing endpoint cannot hide an
     * update. Null means "nothing newer or nothing reachable", never an exception.
     */
    suspend fun check(currentVersionCode: Int): UpdateInfo? = withContext(Dispatchers.IO) {
        val found = mutableListOf<UpdateInfo>()
        fetchReleaseList()?.let { found.addAll(it) }
        fetchManifest()?.let { found.add(it) }
        fetchLatest()?.let { found.add(it) }
        pickNewest(found, currentVersionCode)
    }

    /** Pure, so it can be tested: the newest candidate that beats the installed version. */
    fun pickNewest(candidates: List<UpdateInfo>, currentVersionCode: Int): UpdateInfo? =
        candidates
            .filter { it.versionCode > currentVersionCode && it.apkUrl.isNotBlank() }
            .maxByOrNull { it.versionCode }

    private fun http(url: String): String? = try {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "GhonemIPTV")
            .header("Accept", "application/vnd.github+json")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) null else response.body?.string()
        }
    } catch (e: Exception) {
        null
    }

    private fun apkFrom(json: JSONObject): String {
        val assets = json.optJSONArray("assets") ?: return ""
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name", "")
            if (name.endsWith(".apk", true)) return asset.optString("browser_download_url", "")
        }
        return ""
    }

    private fun infoFromRelease(json: JSONObject): UpdateInfo? {
        if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) return null
        val tag = json.optString("tag_name", "")
        val code = codeFromTag(tag)
        if (code <= 0) return null
        val apk = apkFrom(json)
        if (apk.isBlank()) return null
        return UpdateInfo(
            versionCode = code,
            versionName = tag.removePrefix("v"),
            apkUrl = apk,
            notes = json.optString("body", "").ifBlank { null }
        )
    }

    /** Every published release, ignoring drafts and pre-releases. */
    private fun fetchReleaseList(): List<UpdateInfo>? {
        val body = http(API_LIST) ?: return null
        return try {
            val array = org.json.JSONArray(body)
            (0 until array.length()).mapNotNull { i ->
                array.optJSONObject(i)?.let { infoFromRelease(it) }
            }
        } catch (e: Exception) {
            null
        }
    }

    /** The manifest kept in the repo: independent of which release GitHub calls latest. */
    private fun fetchManifest(): UpdateInfo? {
        val body = http(MANIFEST_JSON) ?: return null
        return try {
            val json = JSONObject(body)
            val code = json.optInt("versionCode", 0)
            val apk = json.optString("apkUrl", "")
            if (code <= 0 || apk.isBlank()) return null
            UpdateInfo(
                versionCode = code,
                versionName = json.optString("versionName", "").ifBlank { code.toString() },
                apkUrl = apk,
                notes = json.optString("notes", "").ifBlank { null }
            )
        } catch (e: Exception) {
            null
        }
    }

    /** Last resort: the release GitHub currently calls latest. */
    private fun fetchLatest(): UpdateInfo? {
        val body = http(API) ?: return null
        return try {
            infoFromRelease(JSONObject(body))
        } catch (e: Exception) {
            null
        }
    }

    /** Downloads the APK into the cache and reports 0..100, or null when it failed. */
    suspend fun download(
        context: Context,
        info: UpdateInfo,
        onProgress: (Int) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        val downloader = client.newBuilder().readTimeout(120, TimeUnit.SECONDS).build()
        val request = Request.Builder().url(info.apkUrl).header("User-Agent", "GhonemIPTV").build()
        try {
            downloader.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body ?: return@withContext null
                val total = body.contentLength()
                val dir = File(context.cacheDir, "updates")
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, "GhonemIPTV-" + info.versionCode + ".apk")
                body.byteStream().use { input ->
                    file.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var written = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            written += read
                            if (total > 0) onProgress(((written * 100) / total).toInt().coerceIn(0, 100))
                        }
                    }
                }
                if (file.length() < 1024) return@withContext null
                file
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Android will not install silently: the user taps install in the system dialog. */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(context: Context) {
        try {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + context.packageName)
            )
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            // nothing else we can do; the dialog will tell him
        }
    }

    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".updates", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
