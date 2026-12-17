package com.ghonem.iptv.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.IOException
import java.lang.ref.WeakReference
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

    /**
     * Last line of defence. A coroutine that fails without anyone awaiting it would
     * otherwise reach the thread's default handler and close the app, which is exactly
     * what a dead DNS made the parallel catalogue calls do. Here it becomes a message.
     */
    private val coroutineErrors = CoroutineExceptionHandler { _, e ->
        Log.e(LOG_TAG, "uncaught coroutine failure", e)
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            busy = false
            catalogueBusy = false
            if (loggedIn) catalogueError = Messages.LOAD_FAILED else error = Messages.CANNOT_REACH
        }
    }

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + coroutineErrors)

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

    /** True while the launch flow runs: connect, then the first catalogue. */
    var booting by mutableStateOf(false)

    /** What the loading screen shows, one per section. */
    var liveSection by mutableStateOf(SectionState.IDLE)
        internal set
    var vodSection by mutableStateOf(SectionState.IDLE)
        internal set
    var seriesSection by mutableStateOf(SectionState.IDLE)
        internal set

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

    init {
        accounts = store.accounts()
        progressList = store.progress()
        favList = store.favourites()
        serverIndex = store.serverIndex().coerceIn(0, Servers.list.lastIndex)
        registerNetworkWatcher()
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

    /**
     * Whole calendar days until the subscription ends, counted the same way as
     * [expiryText]: negative once it has passed, null when the licence check told us
     * nothing. The renewal reminder reads only this.
     */
    fun daysLeft(): Int? {
        val raw = session?.auth?.expires ?: return null
        if (raw.isBlank() || raw == "null") return null
        val epoch = raw.toLongOrNull() ?: return null
        val startOfToday = midnight(java.util.Calendar.getInstance())
        val startOfExpiry = midnight(java.util.Calendar.getInstance().apply { timeInMillis = epoch * 1000L })
        return Math.round(
            (startOfExpiry.timeInMillis - startOfToday.timeInMillis).toDouble() / 86_400_000.0
        ).toInt()
    }

    /** The expiry as a plain readable Arabic date, or null when the panel gave none. */
    fun expiryDateText(): String? {
        val raw = session?.auth?.expires ?: return null
        if (raw.isBlank() || raw == "null") return null
        val epoch = raw.toLongOrNull() ?: return null
        val format = java.text.SimpleDateFormat("d MMMM yyyy", java.util.Locale("ar", "EG"))
        return format.format(java.util.Date(epoch * 1000L))
    }

    private fun midnight(calendar: java.util.Calendar): java.util.Calendar {
        val copy = calendar.clone() as java.util.Calendar
        copy.set(java.util.Calendar.HOUR_OF_DAY, 0)
        copy.set(java.util.Calendar.MINUTE, 0)
        copy.set(java.util.Calendar.SECOND, 0)
        copy.set(java.util.Calendar.MILLISECOND, 0)
        return copy
    }

    /** Measures the round trip to the active server, and reads the connection type. */
    fun measureConnection() {
        connectionType = Connectivity.type(appContext)
        if (latencyBusy) return
        val server = currentServer()
        scope.launch {
            latencyBusy = true
            latencyMs = guarded {
                kotlinx.coroutines.withTimeoutOrNull(6000L) {
                    withContext(Dispatchers.IO) { api.ping(server.baseUrl) }
                }
            }.getOrNull()
            latencyBusy = false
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
        if (!Connectivity.hasNetwork(appContext)) {
            error = Messages.NO_NETWORK
            return
        }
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
                store.saveSessionShape(connected.m3u, connected.apiPath)
                rememberAccount(username, password, serverIndex)
                loggedIn = true
                busy = false
                error = null
                booting = true
                loadCatalogue()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                busy = false
                loggedIn = false
                booting = false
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
                store.saveSessionShape(connected.m3u, connected.apiPath)
                loggedIn = true
                busy = false
                error = null
                loadCatalogue()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                busy = false
                loggedIn = false
                booting = false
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
                store.saveSessionShape(connected.m3u, connected.apiPath)
                rememberAccount(username, password, index)
                liveCats = emptyList()
                vodCats = emptyList()
                seriesCats = emptyList()
                live = emptyList()
                vod = emptyList()
                series = emptyList()
                busy = false
                loadCatalogue()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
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
        booting = true
        if (!Connectivity.hasNetwork(appContext)) {
            // Airplane mode: open the app on the saved login and say so in one sentence.
            openOffline(savedUser, savedPass, savedLink)
            return
        }
        login(savedUser.orEmpty(), savedPass.orEmpty(), savedLink)
    }

    fun logout() {
        booting = false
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

    // ---------------------------------------------------------------- offline

    /**
     * Opens the app on the saved login when the phone has no network at all, so a launch
     * in airplane mode shows the normal screen with one sentence instead of failing the
     * login and closing. Nothing is contacted here.
     */
    private fun openOffline(savedUser: String?, savedPass: String?, savedLink: String?) {
        val server = Servers.byIndex(serverIndex)
        session = PanelSession(
            baseUrl = savedLink ?: server.baseUrl,
            apiPath = store.sessionApiPath(),
            m3u = store.sessionM3u(),
            auth = null,
            attempts = emptyList(),
            playlistUrl = null
        )
        customActive = savedLink != null
        customLink = savedLink
        user = savedUser
        pass = savedPass
        status = null
        loggedIn = true
        busy = false
        error = null
        connectionType = "مفيش نت"
        catalogueError = Messages.NO_NETWORK
        liveSection = SectionState.FAILED
        vodSection = SectionState.FAILED
        seriesSection = SectionState.FAILED
        booting = false
        Log.i(LOG_TAG, "opened offline on " + server.id)
    }

    private fun registerNetworkWatcher() {
        val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        current = WeakReference(this)
        if (watcherRegistered) return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    current.get()?.onNetworkBack()
                }
            }
        }
        try {
            if (android.os.Build.VERSION.SDK_INT >= 24) {
                manager.registerDefaultNetworkCallback(callback)
            } else {
                manager.registerNetworkCallback(android.net.NetworkRequest.Builder().build(), callback)
            }
            watcherRegistered = true
        } catch (e: Throwable) {
            Log.w(LOG_TAG, "network watcher not registered: " + e.javaClass.simpleName)
        }
    }

    /**
     * Called when a network becomes usable again. Whatever failed while the phone was
     * offline reloads by itself, so he never has to press retry after turning data back on.
     */
    internal fun onNetworkBack() {
        connectionType = Connectivity.type(appContext)
        if (!loggedIn) {
            if (user != null && pass != null) restore()
            return
        }
        if (busy) return
        if (catalogueBusy) return
        if (catalogueError != null || live.isEmpty()) {
            Log.i(LOG_TAG, "network back, reloading catalogue")
            loadCatalogue()
        }
        measureConnection()
    }

    /** Runs one call and keeps its failure as a value, so no child coroutine can die. */
    private suspend fun <T> guarded(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    /**
     * Loads the whole catalogue. Every call is isolated: whatever one of them throws
     * becomes a message, and whatever the others returned still reaches the screen. Each
     * of the three sections reports its own state, which is what the loading screen draws.
     */
    fun loadCatalogue() {
        val current = session ?: return
        val username = user.orEmpty()
        val password = pass.orEmpty()
        val server = currentServer()
        catalogueBusy = true
        catalogueError = null
        liveSection = SectionState.LOADING
        vodSection = SectionState.LOADING
        seriesSection = SectionState.LOADING
        scope.launch {
            var firstFailure: Throwable? = null
            fun keep(result: Result<*>) {
                result.exceptionOrNull()?.let { if (firstFailure == null) firstFailure = it }
            }
            try {
                if (current.m3u) {
                    val text = guarded {
                        withContext(Dispatchers.IO) {
                            val link = current.playlistUrl
                            if (link != null) api.fetchPlaylistUrl(link)
                            else api.fetchPlaylist(current.baseUrl, username, password)
                        }
                    }
                    keep(text)
                    val raw = text.getOrNull()
                    if (raw != null) {
                        val catalog = guarded {
                            withContext(Dispatchers.Default) { XtreamApi.parsePlaylist(raw) }
                        }
                        keep(catalog)
                        catalog.getOrNull()?.let { parsed ->
                            liveCats = parsed.liveCategories
                            live = parsed.live
                            vodCats = parsed.vodCategories
                            vod = parsed.movies
                            seriesCats = emptyList()
                            series = emptyList()
                            status = describe(current, null) + "  •  " + live.size + " قناة و" + vod.size + " فيلم"
                        }
                    }
                    val worked = firstFailure == null
                    liveSection = if (worked) SectionState.DONE else SectionState.FAILED
                    vodSection = if (worked) SectionState.DONE else SectionState.FAILED
                    seriesSection = if (worked) SectionState.DONE else SectionState.FAILED
                } else {
                    api.apiPath = current.apiPath ?: "player_api.php"
                    // Six calls in parallel. Each one hands back its failure as a value:
                    // one dead network fails all six at once, and before this the five
                    // nobody awaited took the process down instead of showing a message.
                    val liveCategoriesCall = async(Dispatchers.IO) {
                        guarded { api.liveCategories(current.baseUrl, username, password) }
                    }
                    val liveStreamsCall = async(Dispatchers.IO) {
                        guarded { api.liveStreams(current.baseUrl, username, password) }
                    }
                    val vodCategoriesCall = async(Dispatchers.IO) {
                        guarded { api.vodCategories(current.baseUrl, username, password) }
                    }
                    val vodStreamsCall = async(Dispatchers.IO) {
                        guarded { api.vodStreams(current.baseUrl, username, password) }
                    }
                    val seriesCategoriesCall = async(Dispatchers.IO) {
                        guarded { api.seriesCategories(current.baseUrl, username, password) }
                    }
                    val seriesCall = async(Dispatchers.IO) {
                        guarded { api.seriesList(current.baseUrl, username, password) }
                    }
                    var liveFailed = false
                    var vodFailed = false
                    var seriesFailed = false

                    val liveCategoriesResult = liveCategoriesCall.await()
                    keep(liveCategoriesResult)
                    liveCategoriesResult.getOrNull()?.let { liveCats = it } ?: run { liveFailed = true }
                    val liveStreamsResult = liveStreamsCall.await()
                    keep(liveStreamsResult)
                    liveStreamsResult.getOrNull()?.let { live = it } ?: run { liveFailed = true }
                    liveSection = if (liveFailed) SectionState.FAILED else SectionState.DONE

                    val vodCategoriesResult = vodCategoriesCall.await()
                    keep(vodCategoriesResult)
                    vodCategoriesResult.getOrNull()?.let { vodCats = it } ?: run { vodFailed = true }
                    val vodStreamsResult = vodStreamsCall.await()
                    keep(vodStreamsResult)
                    vodStreamsResult.getOrNull()?.let { vod = it } ?: run { vodFailed = true }
                    vodSection = if (vodFailed) SectionState.FAILED else SectionState.DONE

                    val seriesCategoriesResult = seriesCategoriesCall.await()
                    keep(seriesCategoriesResult)
                    seriesCategoriesResult.getOrNull()?.let { seriesCats = it } ?: run { seriesFailed = true }
                    val seriesResult = seriesCall.await()
                    keep(seriesResult)
                    seriesResult.getOrNull()?.let { series = it } ?: run { seriesFailed = true }
                    seriesSection = if (seriesFailed) SectionState.FAILED else SectionState.DONE
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (firstFailure == null) firstFailure = e
                if (liveSection == SectionState.LOADING) liveSection = SectionState.FAILED
                if (vodSection == SectionState.LOADING) vodSection = SectionState.FAILED
                if (seriesSection == SectionState.LOADING) seriesSection = SectionState.FAILED
            } finally {
                firstFailure?.let { catalogueError = loadFailure(it, server) }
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                onResult(null, loadFailure(e, server))
            }
        }
    }

    private val episodeCache = mutableMapOf<Int, List<Episode>>()

    /** Bumped whenever an episode list arrives, so screens can recompute "next". */
    var episodeCacheVersion by mutableStateOf(0)
        internal set

    /** The next episode in the same season, or null at the end of that season. */
    fun nextEpisode(request: PlayRequest): Episode? {
        if (request.kind != "episode") return null
        val seriesId = request.seriesId ?: return null
        val season = request.season ?: return null
        val number = request.number ?: return null
        val all = episodeCache[seriesId] ?: return null
        return all.filter { it.season == season && it.number > number }.minByOrNull { it.number }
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
                episodeCache[seriesId] = list
                episodeCacheVersion += 1
                onResult(list, null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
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
    private fun friendly(e: Throwable, server: ServerConfig): String {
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
    private fun loadFailure(e: Throwable, server: ServerConfig): String {
        Log.w(LOG_TAG, "load failed on " + server.id + " | " +
            e.javaClass.simpleName + ": " + e.message)
        return if (!Connectivity.hasNetwork(appContext)) Messages.NO_NETWORK else Messages.LOAD_FAILED
    }

    companion object {
        /** One watcher per process: the activity is recreated, AppState comes back with it. */
        private var watcherRegistered = false
        private var current = WeakReference<AppState>(null)

        /**
         * Set when the renewal reminder is closed. Snapshot state on purpose: a plain flag
         * left the dialog on screen because nothing recomposed. It lives for the process,
         * so closing it hides it until the next launch and never for good.
         */
        var renewalDismissed by mutableStateOf(false)
    }
}
