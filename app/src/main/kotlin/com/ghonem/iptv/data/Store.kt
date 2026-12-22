package com.ghonem.iptv.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ProgressEntry(
    val key: String,
    val kind: String,
    val title: String,
    val subtitle: String,
    val icon: String?,
    val id: String,
    val ext: String,
    val posMs: Long,
    val durMs: Long,
    val at: Long
)

data class FavEntry(
    val key: String,
    val kind: String,
    val title: String,
    val subtitle: String,
    val icon: String?,
    val id: String,
    val ext: String
)

class Store(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("ghonem_iptv", Context.MODE_PRIVATE)

    fun user(): String? = prefs.getString("user", null)
    fun pass(): String? = prefs.getString("pass", null)
    fun serverIndex(): Int = prefs.getInt("server", 0)

    fun accounts(): List<SavedAccount> {
        val raw = prefs.getString("accounts", null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val user = item.optString("user", "")
                if (user.isBlank()) null
                else SavedAccount(
                    user,
                    item.optString("pass", ""),
                    item.optInt("server", 0),
                    item.optString("expires", "").ifBlank { null }
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveAccounts(list: List<SavedAccount>) {
        val array = JSONArray()
        for (account in list) {
            array.put(JSONObject().apply {
                put("user", account.user)
                put("pass", account.pass)
                put("server", account.serverIndex)
                put("expires", account.expires ?: "")
            })
        }
        prefs.edit().putString("accounts", array.toString()).apply()
    }

    fun fastDns(): Boolean = prefs.getBoolean("fast_dns", false)

    fun saveFastDns(on: Boolean) {
        prefs.edit().putBoolean("fast_dns", on).apply()
    }

    /** The tunnel could not be established, so the toggle must not claim it is on. */
    fun saveFastDnsFailure() {
        prefs.edit().putBoolean("fast_dns_failed", true).putBoolean("fast_dns", false).apply()
    }

    fun fastDnsFailed(): Boolean = prefs.getBoolean("fast_dns_failed", false)

    fun clearFastDnsFailure() {
        prefs.edit().remove("fast_dns_failed").apply()
    }

    fun saveServerIndex(index: Int) {
        prefs.edit().putInt("server", index).apply()
    }

    fun saveLogin(user: String, pass: String, serverIndex: Int) {
        prefs.edit().putString("user", user).putString("pass", pass).putInt("server", serverIndex).apply()
    }

    // ---- player, subtitles, audio, parental ----
    /** Landscape is the default on a phone; this is the one switch that overrides it. */
    fun portraitMode(): Boolean = prefs.getBoolean("portrait_mode", false)
    fun setPortraitMode(v: Boolean) { prefs.edit().putBoolean("portrait_mode", v).apply() }
    fun subtitleOn(): Boolean = prefs.getBoolean("subtitle_on", true)
    fun setSubtitleOn(v: Boolean) { prefs.edit().putBoolean("subtitle_on", v).apply() }
    fun subtitleSize(): Int = prefs.getInt("subtitle_size", 1)
    fun setSubtitleSize(v: Int) { prefs.edit().putInt("subtitle_size", v).apply() }
    fun subtitleColor(): Int = prefs.getInt("subtitle_color", 0)
    fun setSubtitleColor(v: Int) { prefs.edit().putInt("subtitle_color", v).apply() }
    fun subtitleLanguage(): String = prefs.getString("subtitle_lang", "") ?: ""
    fun setSubtitleLanguage(v: String) { prefs.edit().putString("subtitle_lang", v).apply() }
    fun audioLanguage(): String = prefs.getString("audio_lang", "") ?: ""
    fun setAudioLanguage(v: String) { prefs.edit().putString("audio_lang", v).apply() }
    fun autoplayNext(): Boolean = prefs.getBoolean("autoplay_next", true)
    fun setAutoplayNext(v: Boolean) { prefs.edit().putBoolean("autoplay_next", v).apply() }
    fun resumeEnabled(): Boolean = prefs.getBoolean("resume_enabled", true)
    fun setResumeEnabled(v: Boolean) { prefs.edit().putBoolean("resume_enabled", v).apply() }
    fun clock24(): Boolean = prefs.getBoolean("clock_24", false)
    fun setClock24(v: Boolean) { prefs.edit().putBoolean("clock_24", v).apply() }
    fun softwareDecoder(): Boolean = prefs.getBoolean("software_decoder", false)
    fun setSoftwareDecoder(v: Boolean) { prefs.edit().putBoolean("software_decoder", v).apply() }
    fun externalPlayer(): String = prefs.getString("external_player", "") ?: ""
    fun setExternalPlayer(v: String) { prefs.edit().putString("external_player", v).apply() }
    fun useExternalPlayer(): Boolean = prefs.getBoolean("use_external", false)
    fun setUseExternalPlayer(v: Boolean) { prefs.edit().putBoolean("use_external", v).apply() }
    /** Legacy plaintext slot, kept only so an old install can be migrated and cleared. */
    fun parentalPin(): String = prefs.getString("parental_pin", "") ?: ""
    fun setParentalPin(v: String) { prefs.edit().putString("parental_pin", v).apply() }

    // ---- guide and parental lock ----
    fun epgEnabled(): Boolean = prefs.getBoolean("epg_enabled", false)
    fun setEpgEnabled(v: Boolean) { prefs.edit().putBoolean("epg_enabled", v).apply() }

    fun parentalEnabled(): Boolean = prefs.getBoolean("parental_enabled", false)
    fun setParentalEnabled(v: Boolean) { prefs.edit().putBoolean("parental_enabled", v).apply() }

    /** Per-install salt, created once and kept beside the PIN hash. */
    fun pinSalt(): String {
        val existing = prefs.getString("pin_salt", null)
        if (!existing.isNullOrBlank()) return existing
        val fresh = Pin.newSalt()
        prefs.edit().putString("pin_salt", fresh).apply()
        return fresh
    }

    fun pinHash(): String = prefs.getString("pin_hash", "") ?: ""
    fun setPinHash(v: String) { prefs.edit().putString("pin_hash", v).apply() }

    fun lockedChannels(): Set<String> =
        prefs.getStringSet("locked_channels", emptySet())?.toSet() ?: emptySet()
    fun setLockedChannels(v: Set<String>) { prefs.edit().putStringSet("locked_channels", v).apply() }
    fun lockedCategories(): Set<String> =
        (prefs.getString("locked_categories", "") ?: "").split(",").filter { it.isNotBlank() }.toSet()
    fun setLockedCategories(v: Set<String>) { prefs.edit().putString("locked_categories", v.joinToString(",")).apply() }

    /** 0 = fit, 1 = fill, 2 = zoom. Read by the player and by the settings row. */
    /** "ar" or "en". Applied to the whole app by MainActivity. */
    fun language(): String = prefs.getString("language", "ar") ?: "ar"
    fun setLanguage(value: String) { prefs.edit().putString("language", value).apply() }

    fun aspect(): Int = prefs.getInt("aspect", 0)
    fun setAspect(value: Int) { prefs.edit().putInt("aspect", value).apply() }

    /** "ts" or "m3u8": which form of a live stream is tried first. */
    fun streamFormat(): String = prefs.getString("stream_format", "ts") ?: "ts"
    fun setStreamFormat(value: String) { prefs.edit().putString("stream_format", value).apply() }

    /** 0 = small, 1 = normal, 2 = large. Turned into LoadControl durations by the player. */
    fun bufferLevel(): Int = prefs.getInt("buffer_level", 1)
    fun setBufferLevel(value: Int) { prefs.edit().putInt("buffer_level", value).apply() }

    /** How the last working session was shaped, so an offline launch can reopen it. */
    fun saveSessionShape(m3u: Boolean, apiPath: String?) {
        prefs.edit()
            .putBoolean("session_m3u", m3u)
            .putString("session_api_path", apiPath)
            .apply()
    }

    fun sessionM3u(): Boolean = prefs.getBoolean("session_m3u", false)
    fun sessionApiPath(): String? = prefs.getString("session_api_path", null)

    fun customLink(): String? = prefs.getString("custom_link", null)

    fun saveCustomLink(link: String?) {
        if (link == null) prefs.edit().remove("custom_link").apply()
        else prefs.edit().putString("custom_link", link).apply()
    }

    private fun recentsKey(scope: Int): String =
        if (scope == 0) "recent_searches" else "recent_searches_" + scope

    fun recentSearches(scope: Int = 0): List<String> {
        val raw = prefs.getString(recentsKey(scope), null) ?: return emptyList()
        return raw.split("\u0001").map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun addRecentSearch(term: String, scope: Int = 0) {
        val clean = term.trim()
        if (clean.length < 2) return
        val list = ArrayList(recentSearches(scope))
        list.removeAll { it.equals(clean, true) }
        list.add(0, clean)
        while (list.size > 8) list.removeAt(list.size - 1)
        prefs.edit().putString(recentsKey(scope), list.joinToString("\u0001")).apply()
    }

    fun clearRecentSearches(scope: Int = 0) {
        prefs.edit().remove(recentsKey(scope)).apply()
    }

    fun clearLogin() {
        prefs.edit().remove("user").remove("pass").apply()
    }

    fun progress(): List<ProgressEntry> {
        val raw = prefs.getString("progress", null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val out = ArrayList<ProgressEntry>(array.length())
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                out.add(
                    ProgressEntry(
                        key = o.optString("key"),
                        kind = o.optString("kind"),
                        title = o.optString("title"),
                        subtitle = o.optString("subtitle"),
                        icon = o.optString("icon").ifBlank { null },
                        id = o.optString("id"),
                        ext = o.optString("ext"),
                        posMs = o.optLong("pos"),
                        durMs = o.optLong("dur"),
                        at = o.optLong("at")
                    )
                )
            }
            out.sortedByDescending { it.at }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveProgress(entry: ProgressEntry) {
        val current = progress().filter { it.key != entry.key }.toMutableList()
        current.add(entry)
        val trimmed = current.sortedByDescending { it.at }.take(40)
        val array = JSONArray()
        for (e in trimmed) {
            val o = JSONObject()
            o.put("key", e.key)
            o.put("kind", e.kind)
            o.put("title", e.title)
            o.put("subtitle", e.subtitle)
            o.put("icon", e.icon ?: "")
            o.put("id", e.id)
            o.put("ext", e.ext)
            o.put("pos", e.posMs)
            o.put("dur", e.durMs)
            o.put("at", e.at)
            array.put(o)
        }
        prefs.edit().putString("progress", array.toString()).apply()
    }

    fun favourites(): List<FavEntry> {
        val raw = prefs.getString("favourites", null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val out = ArrayList<FavEntry>(array.length())
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                out.add(
                    FavEntry(
                        key = o.optString("key"),
                        kind = o.optString("kind"),
                        title = o.optString("title"),
                        subtitle = o.optString("subtitle"),
                        icon = o.optString("icon").ifBlank { null },
                        id = o.optString("id"),
                        ext = o.optString("ext")
                    )
                )
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun persistFavourites(list: List<FavEntry>) {
        val array = JSONArray()
        for (e in list) {
            val o = JSONObject()
            o.put("key", e.key)
            o.put("kind", e.kind)
            o.put("title", e.title)
            o.put("subtitle", e.subtitle)
            o.put("icon", e.icon ?: "")
            o.put("id", e.id)
            o.put("ext", e.ext)
            array.put(o)
        }
        prefs.edit().putString("favourites", array.toString()).apply()
    }
}
