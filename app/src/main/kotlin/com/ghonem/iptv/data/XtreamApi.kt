package com.ghonem.iptv.data

import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * serverSide is true when the panel is the problem (no path answered, network, bad reply)
 * and false when the panel answered and rejected the credentials. It decides which single
 * sentence the user sees, never the raw message.
 */
open class XtreamException(message: String, val serverSide: Boolean = true) : Exception(message)

data class UserAgent(val label: String, val value: String)

/**
 * The identity we present to the panel. Some IPTV panels answer 404 to clients they
 * do not recognise, so this is the first thing to change if a working link fails here.
 */
object UserAgents {
    /**
     * What the provider's own app presents: the stock OkHttp default. Panels of this
     * family whitelist it and answer 404 to anything else, which is what we hit.
     */
    /**
     * The app's own name to the provider, carrying the real version. Tried first; if a panel
     * answers 404 to it, the loop over ALL falls back to the value that panel whitelists.
     */
    val APP = UserAgent("GhonemTv", "GhonemTv/" + com.ghonem.iptv.BuildConfig.VERSION_NAME)
    const val PLAYER_VALUE = "okhttp/3.8.0"
    val PLAYER = UserAgent("okhttp/3.8.0", PLAYER_VALUE)
    val BROWSER = UserAgent(
        "متصفح",
        "Mozilla/5.0 (Linux; Android 13; SM-A536B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    )
    val ALL = listOf(APP, PLAYER, BROWSER)
    const val DEFAULT = PLAYER_VALUE
}

/** Wrong username or password: trying another link will not help. */
class CredentialException(message: String) : XtreamException(message, serverSide = false)

data class Attempt(val path: String, val status: Int?, val note: String, val url: String, val agent: String = "")

/**
 * What we ended up talking to on one server.
 * apiPath is null when the panel only exposes an M3U playlist.
 */
data class PanelSession(
    val baseUrl: String,
    val apiPath: String?,
    val m3u: Boolean,
    val auth: AuthResult?,
    val attempts: List<Attempt>,
    val playlistUrl: String? = null
) {
    fun summary(): String = attempts.joinToString(" • ") { it.path + ":" + (it.status?.toString() ?: "x") }
}

data class M3uCatalog(
    val liveCategories: List<Category>,
    val live: List<LiveChannel>,
    val vodCategories: List<Category>,
    val movies: List<VodItem>
)

/**
 * Xtream Codes client with path discovery. Panels of this family put the API at
 * player_api.php, sometimes at panel_api.php, and some expose only get.php as an
 * M3U playlist. connect() finds out which one answers and remembers it.
 */
class XtreamApi(private val client: OkHttpClient) {

    var apiPath: String = "player_api.php"

    private fun endpoint(baseUrl: String, params: Map<String, String>): String {
        val base = baseUrl.trim().trimEnd('/')
        val url = base.toHttpUrlOrNull() ?: throw XtreamException("عنوان السيرفر غير صحيح")
        val builder = url.newBuilder().addPathSegment(apiPath)
        for ((key, value) in params) builder.addQueryParameter(key, value)
        return builder.build().toString()
    }

    private fun panelUrl(baseUrl: String, path: String, user: String, pass: String): String {
        val base = baseUrl.trim().trimEnd('/')
        val url = base.toHttpUrlOrNull() ?: throw XtreamException("عنوان السيرفر غير صحيح")
        val builder = url.newBuilder().addPathSegment(path)
        builder.addQueryParameter("username", user)
        builder.addQueryParameter("password", pass)
        if (path == "get.php") {
            builder.addQueryParameter("type", "m3u_plus")
            builder.addQueryParameter("output", "ts")
        }
        return builder.build().toString()
    }

    /** Returns (httpCode, body); httpCode -1 means we could not reach the host at all. */
    private fun getRaw(url: String, agent: UserAgent = UserAgents.PLAYER): Pair<Int, String> {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", agent.value)
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                Pair(response.code, response.body?.string() ?: "")
            }
        } catch (e: IOException) {
            Pair(-1, e.javaClass.simpleName)
        }
    }

    /**
     * API calls go out as form-encoded POSTs, which is what the provider app sends.
     * If the panel rejects the POST, the same call is retried as a GET, so panels
     * that only accept GET keep working.
     */
    private fun fetch(baseUrl: String, params: Map<String, String>): String {
        val target = endpoint(baseUrl, params)
        val form = FormBody.Builder()
            .apply { for ((key, value) in params) add(key, value) }
            .build()
        val post = Request.Builder()
            .url(target)
            .header("User-Agent", UserAgents.DEFAULT)
            .post(form)
            .build()
        val firstCode = try {
            client.newCall(post).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string()
                    if (body.isNullOrBlank()) throw XtreamException("السيرفر رد فاضي")
                    return body
                }
                response.code
            }
        } catch (e: IOException) {
            -1
        }
        if (firstCode == 401 || firstCode == 403) {
            throw CredentialException("السيرفر رد " + firstCode)
        }
        if (firstCode != 404 && firstCode != 405 && firstCode != 400 && firstCode != -1) {
            throw XtreamException("السيرفر رد بخطأ HTTP " + firstCode)
        }
        val get = Request.Builder()
            .url(target)
            .header("User-Agent", UserAgents.DEFAULT)
            .build()
        try {
            client.newCall(get).execute().use { response ->
                val body = response.body?.string()
                if (response.code == 401 || response.code == 403) {
                    throw CredentialException("السيرفر رد " + response.code)
                }
                if (!response.isSuccessful) throw XtreamException("السيرفر رد بخطأ HTTP " + response.code)
                if (body.isNullOrBlank()) throw XtreamException("السيرفر رد فاضي")
                return body
            }
        } catch (e: XtreamException) {
            throw e
        } catch (e: java.net.SocketTimeoutException) {
            throw XtreamException("السيرفر مش بيرد (انتهت مهلة الاتصال)")
        } catch (e: java.net.ConnectException) {
            throw XtreamException("الاتصال مرفوض (البورت مقفول أو السيرفر واقف)")
        } catch (e: java.net.UnknownHostException) {
            throw XtreamException("اسم السيرفر مش معروف (مشكلة في DNS)")
        } catch (e: java.net.NoRouteToHostException) {
            throw XtreamException("مفيش طريق للسيرفر (الشبكة بتحجبه)")
        } catch (e: javax.net.ssl.SSLException) {
            throw XtreamException("مشكلة في شهادة الأمان")
        } catch (e: IOException) {
            throw XtreamException("مشكلة في الشبكة (" + e.javaClass.simpleName + ")")
        }
    }

    private fun credentials(user: String, pass: String): MutableMap<String, String> {
        val params = mutableMapOf<String, String>()
        params["username"] = user
        params["password"] = pass
        return params
    }

    private fun jsonObject(text: String): JSONObject = try {
        JSONObject(text)
    } catch (e: Exception) {
        throw XtreamException("رد غير مفهوم من السيرفر")
    }

    private fun jsonArray(text: String): JSONArray = try {
        JSONArray(text)
    } catch (e: Exception) {
        throw XtreamException("رد غير مفهوم من السيرفر")
    }

    private fun JSONObject.text(key: String): String? {
        val value = optString(key, "")
        return if (value.isBlank() || value == "null") null else value
    }

    /**
     * Finds the working API path on this server, then falls back to the M3U playlist.
     * The attempts list is kept so the app can tell the user exactly what each path answered.
     */
    fun connect(baseUrl: String, user: String, pass: String): PanelSession =
        connectWith(baseUrl, user, pass, ArrayList())

    /**
     * What the login field does with a pasted link. The link is used exactly as typed:
     * same scheme, same path, same query. If it can be a playlist we fetch it first and
     * never run discovery on it, because discovery would strip the query the panel needs.
     */
    fun connectAny(rawLink: String, user: String, pass: String): PanelSession {
        val link = normaliseLink(rawLink)
        val attempts = ArrayList<Attempt>()

        if (hasQuery(link) || isPlaylistLink(link)) {
            val text = tryFetchPlaylist(link, attempts)
            if (text != null) {
                return PanelSession(originOf(link), null, true, null, attempts, link)
            }
        }

        return connectWith(link, user, pass, attempts)
    }

    private fun connectWith(baseUrl: String, user: String, pass: String, attempts: MutableList<Attempt>): PanelSession {
        val base = baseUrl.trim().trimEnd('/')

        for (path in API_PATHS) {
            val url = panelUrl(base, path, user, pass)
            val found = tryApiPath(base, path, url, attempts)
            if (found != null) return found
        }

        val playlistUrl = panelUrl(base, "get.php", user, pass)
        for (agent in UserAgents.ALL) {
            val (code, body) = getRaw(playlistUrl, agent)
            if (code == 200 && body.contains("#EXTM3U")) {
                attempts.add(Attempt("get.php", 200, "قائمة M3U", playlistUrl, agent.label))
                return PanelSession(base, null, true, null, attempts, playlistUrl)
            }
            attempts.add(Attempt("get.php", code.takeIf { it > 0 }, noteFor(code), playlistUrl, agent.label))
            if (code != 404) break
        }

        val lines = attempts.joinToString("\n") {
            it.path + " → " + (it.status?.toString() ?: "مفيش اتصال") + " (" + it.agent + ")"
        }
        throw XtreamException("مفيش مسار بيرد\n" + lines)
    }

    /** Fetches the link as a playlist, exactly as given. Null means it was not a playlist. */
    private fun tryFetchPlaylist(link: String, attempts: MutableList<Attempt>): String? {
        for (agent in UserAgents.ALL) {
            val (code, body) = getRaw(link, agent)
            if (code == 200 && body.contains("#EXTM3U")) {
                attempts.add(Attempt("الرابط كما هو", 200, "قائمة M3U", link, agent.label))
                return body
            }
            val note = when {
                code == -1 -> "مفيش اتصال"
                code == 200 -> "رد مش قائمة M3U"
                code == 404 -> "مش موجود"
                else -> "خطأ"
            }
            attempts.add(Attempt("الرابط كما هو", code.takeIf { it > 0 }, note, link, agent.label))
            if (code != 404) break
        }
        return null
    }

    /**
     * One API path, tried with each identity. A 404 means "try the next identity",
     * anything else means this path is not the API and we move on.
     */
    private fun tryApiPath(base: String, path: String, url: String, attempts: MutableList<Attempt>): PanelSession? {
        for (agent in UserAgents.ALL) {
            val (code, body) = getRaw(url, agent)
            if (code == 200) {
                val json = try {
                    JSONObject(body)
                } catch (e: Exception) {
                    null
                }
                if (json == null) {
                    attempts.add(Attempt(path, 200, "رد مش JSON", url, agent.label))
                    return null
                }
                val info = json.optJSONObject("user_info")
                val auth = info?.optInt("auth", 0) ?: 0
                if (auth == 1) {
                    attempts.add(Attempt(path, 200, "تمام", url, agent.label))
                    apiPath = path
                    return PanelSession(base, path, false, AuthResult(info?.text("status"), info?.text("exp_date")), attempts)
                }
                attempts.add(Attempt(path, 200, "بيانات غلط", url, agent.label))
                throw CredentialException(info?.text("message") ?: "اسم المستخدم أو كلمة المرور غلط")
            }
            if (code == 401 || code == 403) {
                attempts.add(Attempt(path, code, "بيانات مرفوضة", url, agent.label))
                throw CredentialException("السيرفر رد " + code)
            }
            attempts.add(Attempt(path, code.takeIf { it > 0 }, noteFor(code), url, agent.label))
            if (code != 404) return null
        }
        return null
    }

    /** Round trip to the panel root in milliseconds; null when nothing came back. */
    fun ping(baseUrl: String): Long? {
        val target = baseUrl.trim().trimEnd('/') + "/"
        val request = Request.Builder()
            .url(target)
            .header("User-Agent", UserAgents.DEFAULT)
            .get()
            .build()
        val started = System.nanoTime()
        return try {
            client.newCall(request).execute().use { (System.nanoTime() - started) / 1_000_000 }
        } catch (e: Exception) {
            null
        }
    }

    private fun noteFor(code: Int): String = when (code) {
        -1 -> "مفيش اتصال"
        404 -> "مش موجود"
        else -> "خطأ"
    }

    /** Reads a playlist from a link the operator pasted, exactly as given. */
    fun fetchPlaylistUrl(link: String): String {
        var lastCode = -1
        for (agent in UserAgents.ALL) {
            val (code, body) = getRaw(link.trim(), agent)
            lastCode = code
            if (code == 200 && body.contains("#EXTM3U")) return body
            if (code != 404) break
        }
        if (lastCode == -1) throw XtreamException("مش قادر أوصل للرابط ده")
        if (lastCode == 404) throw XtreamException("الرابط رد 404 (مش موجود) بالاتنين: VLC والمتصفح")
        if (lastCode != 200) throw XtreamException("الرابط رد بخطأ HTTP " + lastCode)
        throw XtreamException("الرد مش قائمة M3U (مفيش #EXTM3U)")
    }

    fun fetchPlaylist(baseUrl: String, user: String, pass: String): String {
        val (code, body) = getRaw(panelUrl(baseUrl.trim().trimEnd('/'), "get.php", user, pass))
        if (code != 200) throw XtreamException("قائمة M3U مش متاحة (" + code + ")")
        if (!body.contains("#EXTM3U")) throw XtreamException("الرد مش قائمة M3U")
        return body
    }

    fun login(baseUrl: String, user: String, pass: String): AuthResult {
        val json = jsonObject(fetch(baseUrl, credentials(user, pass)))
        val info = json.optJSONObject("user_info")
        val auth = info?.optInt("auth", 0) ?: 0
        if (auth != 1) {
            throw CredentialException(info?.text("message") ?: "اسم المستخدم أو كلمة المرور غلط")
        }
        return AuthResult(info?.text("status"), info?.text("exp_date"))
    }

    fun liveCategories(baseUrl: String, user: String, pass: String): List<Category> =
        categories(baseUrl, user, pass, "get_live_categories")

    fun vodCategories(baseUrl: String, user: String, pass: String): List<Category> =
        categories(baseUrl, user, pass, "get_vod_categories")

    fun seriesCategories(baseUrl: String, user: String, pass: String): List<Category> =
        categories(baseUrl, user, pass, "get_series_categories")

    private fun categories(baseUrl: String, user: String, pass: String, action: String): List<Category> {
        val params = credentials(user, pass)
        params["action"] = action
        val array = jsonArray(fetch(baseUrl, params))
        val result = ArrayList<Category>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.text("category_id") ?: continue
            result.add(Category(id, item.text("category_name") ?: id))
        }
        return result
    }

    fun liveStreams(baseUrl: String, user: String, pass: String): List<LiveChannel> {
        val params = credentials(user, pass)
        params["action"] = "get_live_streams"
        val array = jsonArray(fetch(baseUrl, params))
        val result = ArrayList<LiveChannel>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optInt("stream_id", 0)
            if (id == 0) continue
            result.add(
                LiveChannel(
                    id = id,
                    name = item.text("name") ?: "قناة " + id,
                    icon = item.text("stream_icon"),
                    categoryId = item.text("category_id"),
                    epgId = item.text("epg_channel_id")
                )
            )
        }
        return result
    }

    fun vodStreams(baseUrl: String, user: String, pass: String): List<VodItem> {
        val params = credentials(user, pass)
        params["action"] = "get_vod_streams"
        val array = jsonArray(fetch(baseUrl, params))
        val result = ArrayList<VodItem>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optInt("stream_id", 0)
            if (id == 0) continue
            result.add(
                VodItem(
                    id = id,
                    name = item.text("name") ?: "فيلم " + id,
                    icon = item.text("stream_icon"),
                    rating = item.text("rating"),
                    ext = item.text("container_extension") ?: "mp4",
                    categoryId = item.text("category_id"),
                    added = item.text("added")?.toLongOrNull() ?: 0L
                )
            )
        }
        return result
    }

    fun seriesList(baseUrl: String, user: String, pass: String): List<SeriesItem> {
        val params = credentials(user, pass)
        params["action"] = "get_series"
        val array = jsonArray(fetch(baseUrl, params))
        val result = ArrayList<SeriesItem>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optInt("series_id", 0)
            if (id == 0) continue
            result.add(
                SeriesItem(
                    id = id,
                    name = item.text("name") ?: "مسلسل " + id,
                    cover = item.text("cover"),
                    rating = item.text("rating"),
                    categoryId = item.text("category_id"),
                    added = item.text("added")?.toLongOrNull() ?: 0L
                )
            )
        }
        return result
    }

    /** Film metadata: plot, cast, year, runtime, backdrop. */
    fun vodDetails(baseUrl: String, user: String, pass: String, vodId: Int): TitleDetails {
        val params = credentials(user, pass)
        params["action"] = "get_vod_info"
        params["vod_id"] = vodId.toString()
        val json = jsonObject(fetch(baseUrl, params))
        return readDetails(json.optJSONObject("info") ?: json)
    }

    /** Series metadata, same shape as a film's. */
    fun seriesDetails(baseUrl: String, user: String, pass: String, seriesId: Int): TitleDetails {
        val params = credentials(user, pass)
        params["action"] = "get_series_info"
        params["series_id"] = seriesId.toString()
        val json = jsonObject(fetch(baseUrl, params))
        return readDetails(json.optJSONObject("info") ?: json)
    }

    private fun readDetails(info: JSONObject): TitleDetails {
        val backdrops = info.optJSONArray("backdrop_path")
        val backdrop = when {
            backdrops != null && backdrops.length() > 0 -> backdrops.optString(0).takeIf { it.isNotBlank() }
            else -> null
        }
        return TitleDetails(
            plot = info.text("plot"),
            cast = info.text("cast"),
            director = info.text("director"),
            genre = info.text("genre"),
            released = info.text("releasedate") ?: info.text("releaseDate") ?: info.text("release_date"),
            duration = info.text("duration") ?: info.text("episode_run_time"),
            rating = info.text("rating"),
            backdrop = backdrop,
            poster = info.text("movie_image") ?: info.text("cover") ?: info.text("cover_big")
        )
    }

    fun seriesEpisodes(baseUrl: String, user: String, pass: String, seriesId: Int): List<Episode> {
        val params = credentials(user, pass)
        params["action"] = "get_series_info"
        params["series_id"] = seriesId.toString()
        val json = jsonObject(fetch(baseUrl, params))
        val episodes = json.optJSONObject("episodes") ?: return emptyList()
        val result = ArrayList<Episode>()
        val seasons = episodes.keys()
        while (seasons.hasNext()) {
            val seasonKey = seasons.next()
            val seasonNumber = seasonKey.toIntOrNull() ?: 1
            val array = episodes.optJSONArray(seasonKey) ?: continue
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val id = item.text("id") ?: continue
                val number = item.text("episode_num")?.toIntOrNull() ?: (i + 1)
                result.add(
                    Episode(
                        id = id,
                        title = item.text("title") ?: "حلقة " + number,
                        season = seasonNumber,
                        number = number,
                        ext = item.text("container_extension") ?: "mp4",
                        icon = item.text("movie_image")
                    )
                )
            }
        }
        result.sortWith(compareBy({ it.season }, { it.number }))
        return result
    }

    companion object {
        private val API_PATHS = listOf("player_api.php", "panel_api.php")

        private val SECRET_PARAMS = listOf("password", "pass", "token", "api_key", "apikey", "auth")

        /** Replaces secret query values with **** so a screenshot cannot leak them. */
        fun maskSecrets(url: String): String {
            var masked = url
            for (key in SECRET_PARAMS) {
                val pattern = Regex("(?i)([?&]" + key + "=)[^&]*")
                masked = pattern.replace(masked) { match -> match.groupValues[1] + "****" }
            }
            return masked
        }

        /**
         * Masks the password that stream links carry as a path segment:
         * /live/<user>/<password>/<id>.ts
         */
        fun maskStreamUrl(url: String): String {
            val masked = maskSecrets(url)
            val pattern = Regex("(/(?:live|movie|series)/[^/?#]+/)[^/?#]+/")
            return pattern.replace(masked) { match -> match.groupValues[1] + "****/" }
        }

        /** Keeps a link exactly as typed; only adds http:// when no scheme was given. */
        fun normaliseLink(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return trimmed
            val lower = trimmed.lowercase()
            return if (lower.startsWith("http://") || lower.startsWith("https://")) trimmed
            else "http://" + trimmed
        }

        fun hasQuery(link: String): Boolean = link.contains("?")

        /** A link that is a playlist rather than a panel base. */
        fun isPlaylistLink(link: String): Boolean {
            val lower = link.lowercase()
            return lower.contains("get.php") || lower.contains("/playlist") ||
                lower.contains(".m3u") || lower.contains("type=m3u")
        }

        /** scheme://host:port of a link, used for display and for stream urls. */
        fun originOf(link: String): String {
            val parsed = link.trim().toHttpUrlOrNull() ?: return link.trim()
            val port = if (parsed.port == okhttp3.HttpUrl.defaultPort(parsed.scheme)) "" else ":" + parsed.port
            return parsed.scheme + "://" + parsed.host + port
        }
        private val MOVIE_EXTENSIONS = listOf(".mp4", ".mkv", ".avi", ".mov", ".m4v", ".wmv", ".flv")
        private val ATTRIBUTE = Regex("([a-zA-Z0-9-]+)=\"([^\"]*)\"")

        /** Turns an M3U playlist into the same shapes the Xtream path produces. */
        fun parsePlaylist(text: String): M3uCatalog {
            val liveCategories = LinkedHashMap<String, Category>()
            val vodCategories = LinkedHashMap<String, Category>()
            val live = ArrayList<LiveChannel>()
            val movies = ArrayList<VodItem>()
            var pendingInfo: String? = null
            var index = 0
            for (rawLine in text.lineSequence()) {
                val line = rawLine.trim()
                if (line.isEmpty()) continue
                if (line.startsWith("#EXTINF")) {
                    pendingInfo = line
                    continue
                }
                if (line.startsWith("#")) continue
                val info = pendingInfo ?: continue
                pendingInfo = null
                val attributes = HashMap<String, String>()
                for (match in ATTRIBUTE.findAll(info)) {
                    attributes[match.groupValues[1].lowercase()] = match.groupValues[2]
                }
                val name = info.substringAfterLast(",").trim().ifBlank {
                    attributes["tvg-name"] ?: "بدون اسم"
                }
                val group = attributes["group-title"]?.takeIf { it.isNotBlank() } ?: "عام"
                val logo = attributes["tvg-logo"]?.takeIf { it.isNotBlank() }
                val url = line
                index += 1
                val path = url.substringBefore("?").lowercase()
                val isMovie = path.contains("/movie/") || MOVIE_EXTENSIONS.any { path.endsWith(it) }
                if (isMovie) {
                    val categoryId = "v:" + group
                    vodCategories.getOrPut(categoryId) { Category(categoryId, group) }
                    val extension = path.substringAfterLast('.', "")
                    movies.add(VodItem(index, name, logo, null, extension, categoryId, url))
                } else {
                    val categoryId = "l:" + group
                    liveCategories.getOrPut(categoryId) { Category(categoryId, group) }
                    live.add(LiveChannel(index, name, logo, categoryId, null, url))
                }
            }
            return M3uCatalog(liveCategories.values.toList(), live, vodCategories.values.toList(), movies)
        }
    }
}
