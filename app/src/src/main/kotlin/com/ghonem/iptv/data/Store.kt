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

data class Account(val user: String, val pass: String, val serverIndex: Int)

class Store(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("ghonem_iptv", Context.MODE_PRIVATE)

    fun user(): String? = prefs.getString("user", null)
    fun pass(): String? = prefs.getString("pass", null)
    fun serverIndex(): Int = prefs.getInt("server", 0)

    fun saveLogin(user: String, pass: String, serverIndex: Int) {
        prefs.edit().putString("user", user).putString("pass", pass).putInt("server", serverIndex).apply()
    }

    fun customLink(): String? = prefs.getString("custom_link", null)

    fun saveCustomLink(link: String?) {
        if (link == null) prefs.edit().remove("custom_link").apply()
        else prefs.edit().putString("custom_link", link).apply()
    }

    fun recentSearches(): List<String> {
        val raw = prefs.getString("recent_searches", null) ?: return emptyList()
        return raw.split("\u0001").map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun addRecentSearch(term: String) {
        val clean = term.trim()
        if (clean.length < 2) return
        val list = ArrayList(recentSearches())
        list.removeAll { it.equals(clean, true) }
        list.add(0, clean)
        while (list.size > 8) list.removeAt(list.size - 1)
        prefs.edit().putString("recent_searches", list.joinToString("\u0001")).apply()
    }

    fun clearRecentSearches() {
        prefs.edit().remove("recent_searches").apply()
    }

    fun clearLogin() {
        prefs.edit().remove("user").remove("pass").apply()
    }

    /** Every saved account, in the order he added them. */
    fun accounts(): List<Account> {
        val raw = prefs.getString("accounts", null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val out = ArrayList<Account>(array.length())
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val user = o.optString("user", "")
                if (user.isBlank()) continue
                out.add(Account(user, o.optString("pass", ""), o.optInt("server", 0)))
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveAccounts(list: List<Account>) {
        val array = JSONArray()
        for (account in list) {
            array.put(
                JSONObject()
                    .put("user", account.user)
                    .put("pass", account.pass)
                    .put("server", account.serverIndex)
            )
        }
        prefs.edit().putString("accounts", array.toString()).apply()
    }

    fun activeAccount(): Int = prefs.getInt("active_account", 0)

    fun saveActiveAccount(index: Int) {
        prefs.edit().putInt("active_account", index).apply()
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
