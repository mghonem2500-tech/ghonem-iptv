package com.ghonem.iptv.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class AppState(context: Context) {


    val store = Store(context)
    private val appContext = context.applicationContext

    var netMs by mutableStateOf<Int?>(null)
    var netFailed by mutableStateOf(false)
    var netKind by mutableStateOf<String?>(null)
    private var probing = false

    var accounts by mutableStateOf<List<Account>>(emptyList())
    var activeAccount by mutableStateOf(0)
    var switchingAccount by mutableStateOf<Int?>(null)

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val api = XtreamApi(client)

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    var user by mutableStateOf<String?>(null)
        internal set
    var pass by mutableStateOf<String?>(null)
        internal set
    var serverIndex by mutableStateOf(0)
        internal set
    var loggedIn by mutableStateOf(false)
        internal set
    var busy by mutableStateOf(false)
        internal set
    var error by mutableStateOf<String?>(null)
    var status by mutableStateOf<String?>(null)
        internal set
    var session by mutableStateOf<PanelSession?>(null)
        internal set
    var customActive by mutableStateOf(false)
        internal set
    var customLink by mutableStateOf<String?>(null)
        internal set

    var catalogueBusy by mutableStateOf(false)
        internal set
    var catalogueError by mutableStateOf<String?>(null)

    var liveCats by mutableStateOf<List<Category>>(emptyList())
        internal set
    var vodCats by mutableStateOf<List<Category>>(emptyList())
        internal set
    var seriesCats by mutableStateOf<List<Category>>(emptyList())
        internal set
    var live by mutableStateOf<List<LiveChannel>>(emptyList())
        internal set
    var vod by mutableStateOf<List<VodItem>>(emptyList())
        internal set
    var series by mutableStateOf<List<SeriesItem>>(emptyList())
        internal set

    var progressList by mutableStateOf<List<ProgressEntry>>(emptyList())
        internal set
    var favList by mutableStateOf<List<FavEntry>>(emptyList())
        internal set

    init {
        progressList = store.progress()
        favList = store.favourites()
        loadAccounts()
        serverIndex = store.serverIndex().coerceIn(0, Servers.list.lastIndex)
    }

    fun currentServer(): ServerConfig {
        if (customActive) {
            val link = session?.baseUrl ?: customLink ?: ""
            return ServerConfig("custom", "رابط مخصص", link)
        }
        return Servers.byIndex(serverIndex)
    }

    fun login(username: String, password: String, link: String? = null) {
        if (busy) return
        val pasted = link?.trim().orEmpty()
        if (pasted.isNotBlank()) {
            loginWithLink(pasted, username, password)
            return
        }
        error = null
        busy = true
        customActive = false
        customLink = null
        store.saveCustomLink(null)
        scope.launch {
            val order = ArrayList<Int>()
            order.add(serverIndex)
            for (index in Servers.list.indices) {
                if (index != serverIndex) order.add(index)
            }
            var lastError: String? = null
            for (index in order) {
                val server = Servers.byIndex(index)
                try {
                    val connected = withContext(Dispatchers.IO) { api.connect(server.baseUrl, username, password) }
                    val previous = Servers.byIndex(serverIndex).label
                    val switched = index != serverIndex
                    serverIndex = index
                    session = connected
                    user = username
                    pass = password
                    status = describe(connected, if (switched) previous + " مش بيرد، اتصلت بـ " + server.label else null)
                    store.saveLogin(username, password, index)
                    loggedIn = true
                    busy = false
                    error = null
                    loadCatalogue()
                    return@launch
                } catch (e: CredentialException) {
                    busy = false
                    loggedIn = false
                    error = friendly(e, server)
                    return@launch
                } catch (e: Exception) {
                    lastError = friendly(e, server)
                }
            }
            busy = false
            loggedIn = false
            error = lastError ?: "مش قادر أوصل لأي سيرفر من الموجودين"
        }
    }

    private fun loginWithLink(link: String, username: String, password: String) {
        error = null
        busy = true
        scope.launch {
            try {
                val connected = withContext(Dispatchers.IO) { api.connectAny(link, username, password) }
                customLink = XtreamApi.normaliseLink(link)
                customActive = true
                session = connected
                store.saveCustomLink(customLink)
                user = username.ifBlank { null }
                pass = password.ifBlank { null }
                status = describe(connected, "رابط مخصص")
                store.saveLogin(username, password, serverIndex)
                rememberAccount(username, password, serverIndex)
                loggedIn = true
                busy = false
                error = null
                loadCatalogue()
            } catch (e: Exception) {
                busy = false
                loggedIn = false
                error = "الرابط المخصص: " + (e.message ?: "خطأ غير معروف")
            }
        }
    }

    /** Index of the server being connected right now, so the UI can show progress on it. */
    var switchingTo by mutableStateOf<Int?>(null)

    /** Saved accounts and which one is active, so several subscriptions can live here. */

    fun loadAccounts() {
        var saved = store.accounts()
        if (saved.isEmpty()) {
            val u = store.user()
            val p = store.pass()
            if (u != null && p != null) {
                saved = listOf(Account(u, p, store.serverIndex()))
                store.saveAccounts(saved)
            }
        }
        accounts = saved
        activeAccount = store.activeAccount().coerceIn(0, (saved.size - 1).coerceAtLeast(0))
    }

    /** Adds or updates an account, then makes it the active one. */
    fun rememberAccount(user: String, pass: String, serverIndex: Int) {
        val list = ArrayList(accounts)
        val existing = list.indexOfFirst { it.user.equals(user, true) }
        val account = Account(user, pass, serverIndex)
        if (existing >= 0) list[existing] = account else list.add(account)
        accounts = list
        activeAccount = list.indexOfFirst { it.user.equals(user, true) }.coerceAtLeast(0)
        store.saveAccounts(list)
        store.saveActiveAccount(activeAccount)
    }

    fun switchAccount(index: Int) {
        if (busy) return
        val account = accounts.getOrNull(index) ?: return
        if (index == activeAccount) return
        busy = true
        switchingAccount = index
        error = null
        scope.launch {
            try {
                val target = Servers.byIndex(account.serverIndex)
                val connected = withContext(Dispatchers.IO) { api.connect(target.baseUrl, account.user, account.pass) }
                user = account.user
                pass = account.pass
                serverIndex = account.serverIndex
                session = connected
                status = describe(connected, null)
                activeAccount = index
                store.saveActiveAccount(index)
                store.saveLogin(account.user, account.pass, account.serverIndex)
                loggedIn = true
                clearCatalogue()
                busy = false
                switchingAccount = null
                loadCatalogue()
            } catch (e: Exception) {
                busy = false
                switchingAccount = null
                error = friendly(e, Servers.byIndex(account.serverIndex))
            }
        }
    }

    fun addAccount(user: String, pass: String, serverIndex: Int, onResult: (Boolean, String?) -> Unit) {
        if (busy) return
        val name = user.trim()
        if (name.isBlank() || pass.isBlank()) {
            onResult(false, "اكتب اسم المستخدم وكلمة المرور")
            return
        }
        val index = serverIndex.coerceIn(0, Servers.list.lastIndex)
        busy = true
        scope.launch {
            try {
                val target = Servers.byIndex(index)
                val connected = withContext(Dispatchers.IO) { api.connect(target.baseUrl, name, pass) }
                rememberAccount(name, pass, index)
                this@AppState.user = name
                this@AppState.pass = pass
                this@AppState.serverIndex = index
                session = connected
                status = describe(connected, null)
                loggedIn = true
                clearCatalogue()
                busy = false
                loadCatalogue()
                onResult(true, null)
            } catch (e: Exception) {
                busy = false
                onResult(false, friendly(e, Servers.byIndex(index)))
            }
        }
    }

    fun deleteAccount(index: Int) {
        val list = ArrayList(accounts)
        if (index !in list.indices) return
        list.removeAt(index)
        accounts = list
        store.saveAccounts(list)
        if (list.isEmpty()) {
            activeAccount = 0
            store.saveActiveAccount(0)
            logout()
            return
        }
        val next = activeAccount.coerceAtMost(list.lastIndex)
        activeAccount = next
        store.saveActiveAccount(next)
        if (index == activeAccount) switchAccount(next)
    }

    private fun clearCatalogue() {
        liveCats = emptyList()
        vodCats = emptyList()
        seriesCats = emptyList()
        live = emptyList()
        vod = emptyList()
        series = emptyList()
    }

    fun switchServer(index: Int) {
        if (busy) return
        if (index == serverIndex && !customActive) return
        if (index < 0 || index > Servers.list.lastIndex) return
        val username = user ?: return
        val password = pass ?: return
        error = null
        busy = true
        customActive = false
        customLink = null
        store.saveCustomLink(null)
        val target = Servers.byIndex(index)
        scope.launch {
            try {
                val connected = withContext(Dispatchers.IO) { api.connect(target.baseUrl, username, password) }
                serverIndex = index
                session = connected
                status = describe(connected, null)
                store.saveLogin(username, password, index)
                liveCats = emptyList()
                vodCats = emptyList()
                seriesCats = emptyList()
                live = emptyList()
                vod = emptyList()
                series = emptyList()
                busy = false
                switchingTo = null
                loadCatalogue()
            } catch (e: Exception) {
                busy = false
                switchingTo = null
                error = friendly(e, target)
            }
        }
    }

    fun restore() {
        val savedLink = store.customLink()
        val savedUser = store.user()
        val savedPass = store.pass()
        if (savedLink == null && (savedUser == null || savedPass == null)) return
        if (loggedIn || busy) return
        login(savedUser.orEmpty(), savedPass.orEmpty(), savedLink)
    }

    fun logout() {
        store.clearLogin()
        store.saveCustomLink(null)
        customActive = false
        customLink = null
        loggedIn = false
        user = null
        pass = null
        status = null
        error = null
        session = null
        liveCats = emptyList()
        vodCats = emptyList()
        seriesCats = emptyList()
        live = emptyList()
        vod = emptyList()
        series = emptyList()
    }

    fun loadCatalogue() {
        val current = session ?: return
        val username = user.orEmpty()
        val password = pass.orEmpty()
        catalogueBusy = true
        catalogueError = null
        scope.launch {
            try {
                if (current.m3u) {
                    val text = withContext(Dispatchers.IO) {
                        val link = current.playlistUrl
                        if (link != null) api.fetchPlaylistUrl(link)
                        else api.fetchPlaylist(current.baseUrl, username, password)
                    }
                    val catalog = withContext(Dispatchers.Default) { XtreamApi.parsePlaylist(text) }
                    liveCats = catalog.liveCategories
                    live = catalog.live
                    vodCats = catalog.vodCategories
                    vod = catalog.movies
                    seriesCats = emptyList()
                    series = emptyList()
                    status = describe(current, null) + "  •  " + live.size + " قناة و" + vod.size + " فيلم"
                } else {
                    api.apiPath = current.apiPath ?: "player_api.php"
                    val liveCategories = async(Dispatchers.IO) { api.liveCategories(current.baseUrl, username, password) }
                    val liveStreams = async(Dispatchers.IO) { api.liveStreams(current.baseUrl, username, password) }
                    val vodCategories = async(Dispatchers.IO) { api.vodCategories(current.baseUrl, username, password) }
                    val vodStreams = async(Dispatchers.IO) { api.vodStreams(current.baseUrl, username, password) }
                    val seriesCategories = async(Dispatchers.IO) { api.seriesCategories(current.baseUrl, username, password) }
                    val seriesItems = async(Dispatchers.IO) { api.seriesList(current.baseUrl, username, password) }
                    liveCats = liveCategories.await()
                    live = liveStreams.await()
                    vodCats = vodCategories.await()
                    vod = vodStreams.await()
                    seriesCats = seriesCategories.await()
                    series = seriesItems.await()
                }
            } catch (e: Exception) {
                catalogueError = friendly(e, currentServer())
            } finally {
                catalogueBusy = false
            }
        }
    }

    fun vodDetails(vodId: Int, onResult: (TitleDetails?, String?) -> Unit) {
        val server = currentServer()
        val username = user
        val password = pass
        if (username == null || password == null) return
        if (session?.m3u == true) {
            onResult(null, "السيرفر ده بيوفر قائمة M3U بس، فمفيش تفاصيل")
            return
        }
        scope.launch {
            try {
                val details = withContext(Dispatchers.IO) {
                    api.vodDetails(base(), username, password, vodId)
                }
                onResult(details, null)
            } catch (e: Exception) {
                onResult(null, friendly(e, server))
            }
        }
    }

    fun seriesDetails(seriesId: Int, onResult: (TitleDetails?, String?) -> Unit) {
        val server = currentServer()
        val username = user
        val password = pass
        if (username == null || password == null) return
        if (session?.m3u == true) {
            onResult(null, "السيرفر ده بيوفر قائمة M3U بس، فمفيش تفاصيل")
            return
        }
        scope.launch {
            try {
                val details = withContext(Dispatchers.IO) {
                    api.seriesDetails(base(), username, password, seriesId)
                }
                onResult(details, null)
            } catch (e: Exception) {
                onResult(null, friendly(e, server))
            }
        }
    }

    fun episodesFor(seriesId: Int, onResult: (List<Episode>?, String?) -> Unit) {
        val server = currentServer()
        val username = user ?: return
        val password = pass ?: return
        if (session?.m3u == true) {
            onResult(null, "السيرفر ده بيوفر قائمة M3U بس، فمفيش تفاصيل مسلسلات")
            return
        }
        scope.launch {
            try {
                val list = withContext(Dispatchers.IO) { api.seriesEpisodes(server.baseUrl, username, password, seriesId) }
                onResult(list, null)
            } catch (e: Exception) {
                onResult(null, friendly(e, server))
            }
        }
    }

    /** Set only by tests and previews so they can point at a local server. */
    var baseUrlOverride: String? = null

    private fun base(): String = (baseUrlOverride ?: currentServer().baseUrl).trim().trimEnd('/')

    fun streamUrl(kind: String, id: String, ext: String): String {
        val numeric = id.toIntOrNull()
        if (numeric != null) {
            if (kind == "live") {
                live.firstOrNull { it.id == numeric && it.url != null }?.url?.let { return it }
            }
            if (kind == "movie") {
                vod.firstOrNull { it.id == numeric && it.url != null }?.url?.let { return it }
            }
        }
        val username = user ?: return ""
        val password = pass ?: return ""
        val extension = ext.ifBlank { "mp4" }
        return when (kind) {
            "live" -> base() + "/live/" + username + "/" + password + "/" + id + ".m3u8"
            "movie" -> base() + "/movie/" + username + "/" + password + "/" + id + "." + extension
            "episode" -> base() + "/series/" + username + "/" + password + "/" + id + "." + extension
            else -> ""
        }
    }

    /**
     * URLs to try for one item, in order. Live channels are served as .ts by this
     * panel, so that comes first, with the .m3u8 form as the second try.
     */
    fun streamAlternatives(kind: String, id: String, ext: String, primary: String): List<String> {
        val out = ArrayList<String>()
        if (kind == "live") {
            val u = user
            val p = pass
            if (u != null && p != null && id.isNotBlank()) {
                val head = base() + "/live/" + u + "/" + p + "/" + id
                out.add(head + ".ts")
                out.add(head + ".m3u8")
            }
        }
        if (primary.isNotBlank() && !out.contains(primary)) out.add(primary)
        return out
    }

    fun recentSearches(): List<String> = store.recentSearches()

    fun addRecentSearch(term: String) = store.addRecentSearch(term)

    fun clearRecentSearches() = store.clearRecentSearches()

    fun resumeFor(key: String): Long = progressList.firstOrNull { it.key == key }?.posMs ?: 0L

    fun saveProgress(entry: ProgressEntry) {
        store.saveProgress(entry)
        progressList = store.progress()
    }

    fun isFavourite(key: String): Boolean = favList.any { it.key == key }

    fun toggleFavourite(entry: FavEntry): Boolean {
        val list = favList.toMutableList()
        val existing = list.indexOfFirst { it.key == entry.key }
        val added: Boolean
        if (existing >= 0) {
            list.removeAt(existing)
            added = false
        } else {
            list.add(0, entry)
            added = true
        }
        store.persistFavourites(list)
        favList = list
        return added
    }

    fun accountStatus(): String? = session?.auth?.status

    fun accountExpiry(): String? = expiryLabel(session?.auth?.expires)

    fun currentServerLabel(): String = currentServer().label

    /** One short request to the active server, timed, for the connection row in the profile sheet. */
    fun probeNetwork() {
        if (probing) return
        probing = true
        netKind = connectionKind()
        val target = currentServer()
        scope.launch {
            val started = System.nanoTime()
            val ms = withContext(Dispatchers.IO) {
                try {
                    val request = Request.Builder()
                        .url(target.baseUrl + "/player_api.php")
                        .header("User-Agent", UserAgents.DEFAULT)
                        .get()
                        .build()
                    client.newBuilder()
                        .connectTimeout(4, TimeUnit.SECONDS)
                        .readTimeout(4, TimeUnit.SECONDS)
                        .build()
                        .newCall(request)
                        .execute()
                        .use { it.code > 0 }
                    ((System.nanoTime() - started) / 1_000_000L).toInt()
                } catch (e: Exception) {
                    -1
                }
            }
            netMs = ms
            netFailed = ms < 0
            probing = false
        }
    }

    private fun connectionKind(): String {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? android.net.ConnectivityManager ?: return "غير معروف"
        val network = cm.activeNetwork ?: return "مفيش اتصال"
        val caps = cm.getNetworkCapabilities(network) ?: return "غير معروف"
        return when {
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "واي فاي"
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "بيانات"
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) -> "إيثرنت"
            else -> "غير معروف"
        }
    }

    private fun describe(connected: PanelSession, note: String?): String {
        val parts = ArrayList<String>()
        if (note != null) parts.add(note)
        if (connected.m3u) {
            parts.add("متصل بقائمة M3U")
        } else {
            connected.auth?.status?.let { parts.add("الحساب: " + it) }
            expiryLabel(connected.auth?.expires)?.let { parts.add(it) }
        }
        return parts.joinToString("  •  ")
    }

    /**
     * Turns the panel's exp_date (unix seconds) into something a person can read:
     * a date, a countdown when it is close, and a clear expiry when it has passed.
     */
    private fun expiryLabel(raw: String?): String? {
        if (raw == null) return null
        val text = raw.trim()
        if (text.isEmpty() || text.equals("null", true)) return null
        val seconds = text.toLongOrNull() ?: return null
        if (seconds <= 0L) return null
        val expiry = java.util.Date(seconds * 1000L)
        val now = System.currentTimeMillis()
        val remaining = expiry.time - now
        val dayMs = 24L * 60L * 60L * 1000L
        val formatter = java.text.SimpleDateFormat("d MMMM yyyy", java.util.Locale("ar"))
        if (remaining <= 0L) return "منتهي"
        val days = remaining / dayMs
        return if (days <= 30L) {
            "باقي " + days + (if (days == 1L) " يوم" else " يوم") + " · ينتهي " + formatter.format(expiry)
        } else {
            "ينتهي " + formatter.format(expiry)
        }
    }

    private fun friendly(e: Exception, server: ServerConfig): String {
        val message = e.message.orEmpty()
        val leaks = message.contains("http", true) || message.contains(server.baseUrl, true) ||
            message.contains("://") || message.contains("player_api") || message.contains("get.php")
        if (leaks || message.isBlank()) {
            return "تعذّر الاتصال بـ" + server.label + "، جرّب سيرفر تاني"
        }
        return server.label + ": " + message
    }
}
