package com.ghonem.iptv.data

import android.content.Context
import android.util.Log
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
import java.io.IOException
import java.util.concurrent.TimeUnit

private const val LOG_TAG = "GhonemIPTV"

class AppState(context: Context) {

    private val appContext = context.applicationContext
    val store = Store(context)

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

    var accounts by mutableStateOf<List<SavedAccount>>(emptyList())
        internal set
    var latencyMs by mutableStateOf<Long?>(null)
        internal set
    var latencyBusy by mutableStateOf(false)
        internal set
    var connectionType by mutableStateOf("")
        internal set
    var fastDns by mutableStateOf(false)
        internal set
    var fastDnsNote by mutableStateOf<String?>(null)
        internal set
    var fastDnsBusy by mutableStateOf(false)
        internal set

    init {
        fastDns = store.fastDns()
        accounts = store.accounts()
        progressList = store.progress()
        favList = store.favourites()
        serverIndex = store.serverIndex().coerceIn(0, Servers.list.lastIndex)
    }

    fun currentServer(): ServerConfig {
        if (customActive) {
            val link = session?.baseUrl ?: customLink ?: ""
            return ServerConfig("custom", "رابط مخصص", link)
        }
        return Servers.byIndex(serverIndex)
    }

    /** The active account's status as the panel reported it. */
    fun accountStatus(): String? = session?.auth?.status

    /**
     * Expiry as a readable Arabic date plus the days left. Days are counted between
     * calendar days, not between 24-hour blocks, so a subscription that ends tomorrow
     * reads as one day left instead of zero.
     */
    fun expiryText(): String? {
        val raw = session?.auth?.expires ?: return null
        if (raw.isBlank() || raw == "null") return null
        val epoch = raw.toLongOrNull() ?: return null
        val startOfToday = midnight(java.util.Calendar.getInstance())
        val startOfExpiry = midnight(java.util.Calendar.getInstance().apply { timeInMillis = epoch * 1000L })
        val days = Math.round(
            (startOfExpiry.timeInMillis - startOfToday.timeInMillis).toDouble() / 86_400_000.0
        ).toInt()
        val format = java.text.SimpleDateFormat("d MMMM yyyy", java.util.Locale("ar", "EG"))
        val date = format.format(java.util.Date(epoch * 1000L))
        val remaining = when {
            days < 0 -> "منتهي"
            days == 0 -> "بينتهي النهاردة"
            days == 1 -> "باقي يوم واحد"
            days == 2 -> "باقي يومين"
            days <= 10 -> "باقي " + days + " أيام"
            else -> "باقي " + days + " يوم"
        }
        return "ينتهي " + date + " · " + remaining
    }

    private fun midnight(calendar: java.util.Calendar): java.util.Calendar {
        val copy = calendar.clone() as java.util.Calendar
        copy.set(java.util.Calendar.HOUR_OF_DAY, 0)
        copy.set(java.util.Calendar.MINUTE, 0)
        copy.set(java.util.Calendar.SECOND, 0)
        copy.set(java.util.Calendar.MILLISECOND, 0)
        return copy
    }

    /** Picks up a failed tunnel start and turns the switch back off with one plain line. */
    fun consumeFastDnsFailure() {
        if (store.fastDnsFailed()) {
            store.clearFastDnsFailure()
            fastDns = false
            fastDnsBusy = false
            fastDnsNote = "الـ VPN مشتغلش، غالباً فيه VPN تاني شغال. اقفله وجرب تاني."
        }
    }

    /** Records the DNS toggle. The service itself is started and stopped by the UI. */
    fun setFastDns(on: Boolean, note: String? = null) {
        fastDns = on
        fastDnsNote = note
        store.saveFastDns(on)
    }

    /** Measures the round trip to the active server, and reads the connection type. */
    fun measureConnection() {
        connectionType = Connectivity.type(appContext)
        if (latencyBusy || fastDnsBusy) return
        val server = currentServer()
        scope.launch {
            latencyBusy = true
            latencyMs = kotlinx.coroutines.withTimeoutOrNull(6000L) {
                withContext(Dispatchers.IO) { api.ping(server.baseUrl) }
            }
            latencyBusy = false
        }
    }

    /** Holds the DNS switch for a few seconds so a second tap cannot start a second tunnel. */
    fun beginFastDnsStart() {
        if (fastDnsBusy) return
        fastDnsBusy = true
        scope.launch {
            kotlinx.coroutines.delay(5000L)
            fastDnsBusy = false
        }
    }

    /** Switches to another saved account: its own credentials and its own last server. */
    fun switchToAccount(account: SavedAccount) {
        if (busy) return
        if (account.user == user) return
        chooseServer(account.serverIndex)
        login(account.user, account.pass, "")
    }

    /** Forgets a saved account. Logging out of the active one is the caller's choice. */
    fun deleteAccount(username: String) {
        val updated = accounts.filterNot { it.user == username }
        accounts = updated
        store.saveAccounts(updated)
        if (user == username) logout()
    }

    private fun rememberAccount(username: String, password: String, index: Int) {
        val updated = accounts.filterNot { it.user == username } + SavedAccount(username, password, index)
        accounts = updated
        store.saveAccounts(updated)
    }

    /** Picks the server the login will authenticate against. Nothing is contacted here. */
    fun chooseServer(index: Int) {
        if (index < 0 || index >= Servers.list.size) return
        if (index == serverIndex) return
        serverIndex = index
        store.saveServerIndex(index)
        error = null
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
            // Only the server picked on the login screen is tried. No silent fallback:
            // what the chooser says is what the login uses.
            val server = Servers.byIndex(serverIndex)
            try {
                val connected = withContext(Dispatchers.IO) { api.connect(server.baseUrl, username, password) }
                session = connected
                user = username
                pass = password
                status = describe(connected, null)
                store.saveLogin(username, password, serverIndex)
                rememberAccount(username, password, serverIndex)
                loggedIn = true
                busy = false
                error = null
                loadCatalogue()
            } catch (e: Exception) {
                busy = false
                loggedIn = false
                error = friendly(e, server)
            }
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
                loggedIn = true
                busy = false
                error = null
                loadCatalogue()
            } catch (e: Exception) {
                busy = false
                loggedIn = false
                error = friendly(e, Servers.byIndex(serverIndex))
            }
        }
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
                rememberAccount(username, password, index)
                liveCats = emptyList()
                vodCats = emptyList()
                seriesCats = emptyList()
                live = emptyList()
                vod = emptyList()
                series = emptyList()
                busy = false
                loadCatalogue()
            } catch (e: Exception) {
                busy = false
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
                catalogueError = loadFailure(e, currentServer())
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
                onResult(null, loadFailure(e, server))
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
                onResult(null, loadFailure(e, server))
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
                onResult(null, loadFailure(e, server))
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

    fun recentSearches(scope: Int = 0): List<String> = store.recentSearches(scope)

    fun addRecentSearch(term: String, scope: Int = 0) = store.addRecentSearch(term, scope)

    fun clearRecentSearches(scope: Int = 0) = store.clearRecentSearches(scope)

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

    private fun describe(connected: PanelSession, note: String?): String {
        val parts = ArrayList<String>()
        if (note != null) parts.add(note)
        if (connected.m3u) {
            parts.add("متصل بقائمة M3U")
        } else {
            connected.auth?.status?.let { parts.add("الحساب: " + it) }
            connected.auth?.expires?.let { if (it != "null" && it.isNotBlank()) parts.add("ينتهي: " + it) }
            // The panel path stays off screen on purpose.
        }
        return parts.joinToString("  •  ")
    }

    /**
     * Login, switching and adding an account all end here. The user gets one sentence;
     * the technical reason (path, status, user agent, exception) goes to logcat only.
     */
    private fun friendly(e: Exception, server: ServerConfig): String {
        val text = when {
            !Connectivity.hasNetwork(appContext) -> Messages.NO_NETWORK
            e is CredentialException -> Messages.CREDENTIALS
            else -> Messages.CANNOT_REACH
        }
        Log.w(LOG_TAG, "login/switch failed on " + server.id + " -> " + text + " | " +
            e.javaClass.simpleName + ": " + e.message)
        return text
    }

    /** Catalogue, film and series failures after a working login. */
    private fun loadFailure(e: Exception, server: ServerConfig): String {
        Log.w(LOG_TAG, "load failed on " + server.id + " | " +
            e.javaClass.simpleName + ": " + e.message)
        return if (!Connectivity.hasNetwork(appContext)) Messages.NO_NETWORK else Messages.LOAD_FAILED
    }
}
