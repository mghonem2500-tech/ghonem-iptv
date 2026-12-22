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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import java.io.IOException
import java.lang.ref.WeakReference
import java.util.concurrent.TimeUnit

private const val LOG_TAG = "GhonemIPTV"

private const val SWITCH_TIMEOUT_MS = 20_000L

/** The panel accepted the connection and then never answered; it is not a credentials problem. */
private class SwitchTimeout : IOException("switch timeout")

class AppState(context: Context) {

    private val appContext = context.applicationContext
    val store = Store(context)

    /**
     * No idle sockets are kept. OkHttp's default pool holds a finished request's socket open for
     * five minutes, and a provider panel counts every open socket from the line as a connection:
     * the API socket left by opening the film plus the stream's own socket reads as two
     * connections for one film. With an empty pool a finished API call closes its socket at once.
     */
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .connectionPool(okhttp3.ConnectionPool(0, 1, TimeUnit.SECONDS))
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
            if (loggedIn) catalogueError = Messages.loadFailed(appContext) else error = Messages.cannotReach(appContext)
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
    // A server switch is its own state, separate from the general busy flag: the screen shows a
    // centred progress card for exactly as long as this is true.
    var switching by mutableStateOf(false)
        internal set
    var switchError by mutableStateOf<String?>(null)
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
    // How many section loads are in flight, so one finishing cannot clear the flag for another.
    private var loadDepth = 0
    // Bumped every time the server or the account changes. A catalogue job remembers the value it
    // started with and refuses to publish anything if it has moved on: that is what stops a slow
    // answer from the previous server landing in the new server's screen.
    private var loadEpoch = 0
    private val sectionJobs = mutableListOf<Job>()
    var catalogueError by mutableStateOf<String?>(null)

    /** True while the launch flow runs: connect, then the first catalogue. */
    var booting by mutableStateOf(false)

    /** Messages pushed from the owner's feed. Empty whenever the feed is off or unreachable. */
    var feedNotices by mutableStateOf<List<Notice>>(emptyList())
        internal set

    /** Set once the notifications screen has been opened in this run. */
    var noticesRead by mutableStateOf(false)
        internal set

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
    // True while a film or series detail screen is on top: the app bar above it steps out of
    // the way there, because that screen carries its own back arrow and title.
    var detailOpen by mutableStateOf(false)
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
        scope.launch { feedNotices = Notices.fetch() }
    }

    /** The red dot on the bell: anything worth reading that has not been opened yet. */
    fun hasUnreadNotices(): Boolean {
        if (noticesRead) return false
        val days = daysLeft()
        return feedNotices.isNotEmpty() || (days != null && days <= 7)
    }

    fun markNoticesRead() {
        noticesRead = true
    }

    /** Deletes the cached catalogue and the poster cache. Nothing else is touched. */
    fun clearCache() {
        try {
            cacheDir.deleteRecursively()
        } catch (e: Throwable) {
            Log.w(LOG_TAG, "cache clear failed: " + e.javaClass.simpleName)
        }
        try {
            appContext.cacheDir.resolve("posters").deleteRecursively()
        } catch (e: Throwable) {
            Log.w(LOG_TAG, "poster cache clear failed: " + e.javaClass.simpleName)
        }
    }

    /** Opens a link from a pushed notice in the browser. */
    fun openNotice(url: String?) {
        if (url.isNullOrBlank()) return
        try {
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
        } catch (e: Throwable) {
            Log.w(LOG_TAG, "notice link failed: " + e.javaClass.simpleName)
        }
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
    /**
     * The user's own way out of a switch card. Whatever the coroutine is doing, the card goes
     * away and the app stays usable on the data it already has.
     */
    fun cancelSwitch() {
        switching = false
        switchError = null
        busy = false
    }

    fun switchToAccount(account: SavedAccount) {
        if (busy) return
        // On the login screen the same name can already be typed in the field; that must still
        // sign in, so only a session that is already open is skipped.
        if (account.user == user && loggedIn) return
        chooseServer(account.serverIndex)
        login(account.user, account.pass, "")
    }

    /** Working, expired or unknown, from the expiry date the panel last reported. */
    fun accountState(account: SavedAccount): AccountState {
        val raw = account.expires?.trim().orEmpty()
        if (raw.isBlank() || raw.equals("null", ignoreCase = true)) return AccountState.UNKNOWN
        val millis = runCatching {
            java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).parse(raw)?.time
        }.getOrNull()
            ?: raw.toLongOrNull()?.let { if (it < 100_000_000_000L) it * 1000L else it }
            ?: return AccountState.UNKNOWN
        return if (millis > System.currentTimeMillis()) AccountState.WORKING else AccountState.EXPIRED
    }

    /** Forgets a saved account. Logging out of the active one is the caller's choice. */
    fun deleteAccount(username: String) {
        val updated = accounts.filterNot { it.user == username }
        accounts = updated
        store.saveAccounts(updated)
        if (user == username) logout()
    }

    private fun rememberAccount(username: String, password: String, index: Int, expires: String? = null) {
        val previous = accounts.firstOrNull { it.user == username }
        val updated = accounts.filterNot { it.user == username } +
            SavedAccount(username, password, index, expires ?: previous?.expires)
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

    fun login(
        username: String,
        password: String,
        link: String? = null,
        showBoot: Boolean = true
    ) {
        if (busy) return
        if (!Connectivity.hasNetwork(appContext)) {
            error = Messages.noNetwork(appContext)
            return
        }
        val pasted = link?.trim().orEmpty()
        if (pasted.isNotBlank()) {
            loginWithLink(pasted, username, password)
            return
        }
        error = null
        switchError = null
        busy = true
        // Login is not a switch: it must never raise the switch card. That was the bug: this
        // flag was set here and nothing on the login path ever cleared it.
        customActive = false
        customLink = null
        store.saveCustomLink(null)
        // A login for the account that is already on screen keeps its lists and its cache.
        // Wiping them here is what made every section ask the panel for its groups again.
        val sameAccount = loggedIn && user != null && user == username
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
                rememberAccount(username, password, serverIndex, connected.auth?.expires)
                loggedIn = true
                busy = false
                error = null
                booting = showBoot
                if (!sameAccount) invalidateCatalogue()
                // One load at open for all three lists, not one per section entry.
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
                loadHome()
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
        switchError = null
        busy = true
        switching = true
        customActive = false
        customLink = null
        store.saveCustomLink(null)
        val target = Servers.byIndex(index)
        scope.launch {
            try {
                // A panel that never answers must not leave the progress card up forever, so the
                // connect gets a hard ceiling; past it the switch fails like any other failure.
                val connected = withContext(Dispatchers.IO) {
                    withTimeoutOrNull(SWITCH_TIMEOUT_MS) { api.connect(target.baseUrl, username, password) }
                } ?: throw SwitchTimeout()
                serverIndex = index
                session = connected
                status = describe(connected, null)
                store.saveLogin(username, password, index)
                store.saveSessionShape(connected.m3u, connected.apiPath)
                rememberAccount(username, password, index, connected.auth?.expires)
                // The server changed under everything that was on screen, so nothing from the
                // old one may survive: drop the lists, the in-flight requests and the disk copy,
                // then fetch the home sections against the new server.
                invalidateCatalogue()
                loadCatalogue()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                val message = friendly(e, target)
                error = message
                switchError = message
            } finally {
                // Every way out of a switch lands here: success, failure, timeout, or the job
                // being cancelled because the screen went away. The card cannot outlive it.
                busy = false
                switching = false
            }
        }
    }

    private var bootWatchdog: Job? = null

    /**
     * Nothing may leave the app on a spinner. A boot or a load that has not answered after
     * twenty seconds gives up, says what happened and leaves the screen usable, because a
     * weak connection can otherwise leave "جارٍ" up forever with no way out.
     */
    private fun armWatchdog() {
        bootWatchdog?.cancel()
        val epoch = loadEpoch
        bootWatchdog = scope.launch {
            delay(20_000)
            if (epoch != loadEpoch) return@launch
            val stuck = booting || liveSection == SectionState.LOADING ||
                vodSection == SectionState.LOADING || seriesSection == SectionState.LOADING
            if (!stuck) return@launch
            booting = false
            busy = false
            if (liveSection == SectionState.LOADING) liveSection = SectionState.FAILED
            if (vodSection == SectionState.LOADING) vodSection = SectionState.FAILED
            if (seriesSection == SectionState.LOADING) seriesSection = SectionState.FAILED
            loadDepth = 0
            catalogueBusy = false
            if (catalogueError == null) {
                catalogueError = if (Connectivity.hasNetwork(appContext)) {
                    Messages.loadFailed(appContext)
                } else {
                    Messages.noNetwork(appContext)
                }
            }
        }
    }

    /** The retry under the message on the home screen: starts the same work again from zero. */
    fun retryHome() {
        catalogueError = null
        armWatchdog()
        if (session == null) restore() else loadCatalogue()
    }

    fun restore() {
        armWatchdog()
        val savedLink = store.customLink()
        val savedUser = store.user()
        val savedPass = store.pass()
        if (savedLink == null && (savedUser == null || savedPass == null)) return
        if (loggedIn || busy) return
        // Anything on disk is drawn at once: the home screen is there before a request is
        // even made, and the refresh happens behind it.
        if (hydrateFromCache()) {
            user = savedUser
            pass = savedPass
            customActive = savedLink != null
            customLink = savedLink
            session = PanelSession(
                baseUrl = savedLink ?: Servers.byIndex(serverIndex).baseUrl,
                apiPath = store.sessionApiPath(),
                m3u = store.sessionM3u(),
                auth = null,
                attempts = emptyList(),
                playlistUrl = null
            )
            loggedIn = true
            booting = false
            catalogueError = null
            if (Connectivity.hasNetwork(appContext)) {
                login(savedUser.orEmpty(), savedPass.orEmpty(), savedLink, showBoot = false)
            } else {
                catalogueError = Messages.noNetwork(appContext)
            }
            return
        }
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


    // ---------------------------------------------------------------- catalogue cache

    private val cacheDir = java.io.File(appContext.filesDir, "catalogue")

    private fun cacheFile(): java.io.File {
        val server = if (customActive) "custom" else Servers.byIndex(serverIndex).id
        val who = (user ?: "").replace(Regex("[^A-Za-z0-9_.-]"), "_")
        return java.io.File(cacheDir, server + "_" + who + ".json")
    }

    /**
     * Writes what we just loaded, so the next launch draws the home screen from disk
     * instead of waiting for the network. Best effort: a failure here is not worth a word
     * to the user.
     */
    private fun saveCatalogueCache() {
        try {
            if (!cacheDir.exists()) cacheDir.mkdirs()
            val root = org.json.JSONObject()
            root.put("savedAt", System.currentTimeMillis())
            root.put("liveCats", catsJson(liveCats))
            root.put("vodCats", catsJson(vodCats))
            root.put("seriesCats", catsJson(seriesCats))
            root.put("live", org.json.JSONArray().also { array ->
                live.forEach { item ->
                    array.put(org.json.JSONObject().apply {
                        put("id", item.id)
                        put("name", item.name)
                        put("icon", item.icon)
                        put("categoryId", item.categoryId)
                        put("epgId", item.epgId)
                        put("url", item.url)
                    })
                }
            })
            root.put("vod", org.json.JSONArray().also { array ->
                vod.forEach { item ->
                    array.put(org.json.JSONObject().apply {
                        put("id", item.id)
                        put("name", item.name)
                        put("icon", item.icon)
                        put("rating", item.rating)
                        put("ext", item.ext)
                        put("categoryId", item.categoryId)
                        put("url", item.url)
                    })
                }
            })
            root.put("series", org.json.JSONArray().also { array ->
                series.forEach { item ->
                    array.put(org.json.JSONObject().apply {
                        put("id", item.id)
                        put("name", item.name)
                        put("cover", item.cover)
                        put("rating", item.rating)
                        put("categoryId", item.categoryId)
                    })
                }
            })
            cacheFile().writeText(root.toString())
        } catch (e: Throwable) {
            Log.w(LOG_TAG, "catalogue cache write failed: " + e.javaClass.simpleName)
        }
    }

    private fun catsJson(list: List<Category>): org.json.JSONArray =
        org.json.JSONArray().also { array ->
            list.forEach { array.put(org.json.JSONObject().apply { put("id", it.id); put("name", it.name) }) }
        }

    /**
     * Fills the screen from the last successful load. Returns true when there was
     * something to show, which is what lets the home screen appear before any request.
     */
    private fun hydrateFromCache(): Boolean {
        val file = try { cacheFile() } catch (e: Throwable) { return false }
        if (!file.exists() || file.length() == 0L) return false
        return try {
            val root = org.json.JSONObject(file.readText())
            fun cats(key: String): List<Category> {
                val array = root.optJSONArray(key) ?: return emptyList()
                return (0 until array.length()).mapNotNull { index ->
                    val item = array.optJSONObject(index) ?: return@mapNotNull null
                    Category(item.optString("id"), item.optString("name"))
                }
            }
            fun text(item: org.json.JSONObject, key: String): String? =
                item.optString(key, "").ifBlank { null }
            val liveList = root.optJSONArray("live") ?: org.json.JSONArray()
            val vodList = root.optJSONArray("vod") ?: org.json.JSONArray()
            val showsList = root.optJSONArray("series") ?: org.json.JSONArray()
            liveCats = cats("liveCats")
            vodCats = cats("vodCats")
            seriesCats = cats("seriesCats")
            live = (0 until liveList.length()).mapNotNull { index ->
                val item = liveList.optJSONObject(index) ?: return@mapNotNull null
                LiveChannel(
                    id = item.optInt("id"),
                    name = item.optString("name"),
                    icon = text(item, "icon"),
                    categoryId = text(item, "categoryId"),
                    epgId = text(item, "epgId"),
                    url = text(item, "url")
                )
            }
            vod = (0 until vodList.length()).mapNotNull { index ->
                val item = vodList.optJSONObject(index) ?: return@mapNotNull null
                VodItem(
                    id = item.optInt("id"),
                    name = item.optString("name"),
                    icon = text(item, "icon"),
                    rating = text(item, "rating"),
                    ext = item.optString("ext", "mp4"),
                    categoryId = text(item, "categoryId"),
                    url = text(item, "url")
                )
            }
            series = (0 until showsList.length()).mapNotNull { index ->
                val item = showsList.optJSONObject(index) ?: return@mapNotNull null
                SeriesItem(
                    id = item.optInt("id"),
                    name = item.optString("name"),
                    cover = text(item, "cover"),
                    rating = text(item, "rating"),
                    categoryId = text(item, "categoryId")
                )
            }
            val anything = live.isNotEmpty() || vod.isNotEmpty() || series.isNotEmpty()
            if (anything) {
                liveSection = SectionState.DONE
                vodSection = SectionState.DONE
                seriesSection = SectionState.DONE
            }
            anything
        } catch (e: Throwable) {
            Log.w(LOG_TAG, "catalogue cache read failed: " + e.javaClass.simpleName)
            false
        }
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
        catalogueError = Messages.noNetwork(appContext)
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
     * Loads the catalogue. The three sections run as three independent jobs, and each one
     * publishes to the screen the moment it is done, so the home screen fills in section by
     * section instead of waiting for the slowest call. Whatever arrives is also written to
     * the cache, so the next launch does not wait for any of this.
     */
    fun loadCatalogue(sections: Set<String> = SECTIONS_ALL) {
        val current = session ?: return
        val username = user.orEmpty()
        val password = pass.orEmpty()
        val server = currentServer()
        // Only the sections asked for are fetched, and never one that is already in flight.
        // Home needs the films and series rails; the live list waits until he opens مباشر.
        val wanted = sections.filter {
            when (it) {
                "live" -> liveSection != SectionState.LOADING
                "vod" -> vodSection != SectionState.LOADING
                else -> seriesSection != SectionState.LOADING
            }
        }.toSet()
        if (wanted.isEmpty()) return
        val epoch = loadEpoch
        armWatchdog()
        loadDepth += 1
        catalogueBusy = true
        catalogueError = null
        // A section that already has its list keeps it on screen while it refreshes: a loading
        // state over content that is already there is what made moving around feel slow.
        if ("live" in wanted && live.isEmpty()) liveSection = SectionState.LOADING
        if ("vod" in wanted && vod.isEmpty()) vodSection = SectionState.LOADING
        if ("series" in wanted && series.isEmpty()) seriesSection = SectionState.LOADING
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
                    // Each section owns its own two calls and its own state. A dead network
                    // fails all of them at once, and each failure stays a value: nothing here
                    // can reach a thread handler and close the app.
                    val liveJob = if ("live" in wanted) launch {
                        val cats = guarded { withContext(Dispatchers.IO) { api.liveCategories(current.baseUrl, username, password) } }
                        val streams = guarded { withContext(Dispatchers.IO) { api.liveStreams(current.baseUrl, username, password) } }
                        keep(cats)
                        keep(streams)
                        if (epoch != loadEpoch) return@launch
                        cats.getOrNull()?.let { liveCats = it }
                        streams.getOrNull()?.let { live = it }
                        liveSection = if (cats.isSuccess && streams.isSuccess) SectionState.DONE else SectionState.FAILED
                        saveCatalogueCache()
                    } else null
                    val vodJob = if ("vod" in wanted) launch {
                        val cats = guarded { withContext(Dispatchers.IO) { api.vodCategories(current.baseUrl, username, password) } }
                        val streams = guarded { withContext(Dispatchers.IO) { api.vodStreams(current.baseUrl, username, password) } }
                        keep(cats)
                        keep(streams)
                        if (epoch != loadEpoch) return@launch
                        cats.getOrNull()?.let { vodCats = it }
                        streams.getOrNull()?.let { vod = it }
                        vodSection = if (cats.isSuccess && streams.isSuccess) SectionState.DONE else SectionState.FAILED
                        saveCatalogueCache()
                    } else null
                    val seriesJob = if ("series" in wanted) launch {
                        val cats = guarded { withContext(Dispatchers.IO) { api.seriesCategories(current.baseUrl, username, password) } }
                        val items = guarded { withContext(Dispatchers.IO) { api.seriesList(current.baseUrl, username, password) } }
                        keep(cats)
                        keep(items)
                        if (epoch != loadEpoch) return@launch
                        cats.getOrNull()?.let { seriesCats = it }
                        items.getOrNull()?.let { series = it }
                        seriesSection = if (cats.isSuccess && items.isSuccess) SectionState.DONE else SectionState.FAILED
                        saveCatalogueCache()
                    } else null
                    listOfNotNull(liveJob, vodJob, seriesJob).forEach { sectionJobs.add(it) }
                    liveJob?.join()
                    vodJob?.join()
                    seriesJob?.join()
                    listOfNotNull(liveJob, vodJob, seriesJob).forEach { sectionJobs.remove(it) }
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
                loadDepth = (loadDepth - 1).coerceAtLeast(0)
                catalogueBusy = loadDepth > 0
            }
        }
    }

    /**
     * Everything that came from the previous server goes: the lists, the section states, any
     * request still in flight, and the cached copy on disk. After this the only thing on screen
     * can be what the new server answers.
     */
    internal fun invalidateCatalogue() {
        loadEpoch += 1
        sectionJobs.forEach { runCatching { it.cancel() } }
        sectionJobs.clear()
        loadDepth = 0
        catalogueBusy = false
        catalogueError = null
        liveCats = emptyList()
        vodCats = emptyList()
        seriesCats = emptyList()
        live = emptyList()
        vod = emptyList()
        series = emptyList()
        liveSection = SectionState.IDLE
        vodSection = SectionState.IDLE
        seriesSection = SectionState.IDLE
        runCatching { cacheFile().delete() }
    }

    /** Home shows films and series rails, so that is all it fetches at launch. */
    fun loadHome() = loadCatalogue(setOf("vod", "series"))

    fun ensureLive() = ensureSection("live")

    fun ensureVod() = ensureSection("vod")

    fun ensureSeries() = ensureSection("series")

    /** Fetches a section the first time it is opened, and retries it if it failed empty. */
    private fun ensureSection(name: String) {
        val state = when (name) {
            "live" -> liveSection
            "vod" -> vodSection
            else -> seriesSection
        }
        val empty = when (name) {
            "live" -> live.isEmpty()
            "vod" -> vod.isEmpty()
            else -> series.isEmpty()
        }
        if (state == SectionState.IDLE || (state == SectionState.FAILED && empty)) {
            loadCatalogue(setOf(name))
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

    /** The episode list the series screen already loaded, for the player's episode strip. */
    fun cachedEpisodes(seriesId: Int?): List<Episode> {
        if (seriesId == null) return emptyList()
        return episodeCache[seriesId].orEmpty()
    }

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
                // The panel serves both forms; which one goes first is the user's setting.
                if (store.streamFormat() == "m3u8") {
                    out.add(head + ".m3u8")
                    out.add(head + ".ts")
                } else {
                    out.add(head + ".ts")
                    out.add(head + ".m3u8")
                }
            }
        }
        if (primary.isNotBlank() && !out.contains(primary)) out.add(primary)
        return out
    }

    /** False = the app runs landscape (the default on a phone). True = portrait. */
    var portrait by mutableStateOf(store.portraitMode())
        private set
    fun setPortraitMode(v: Boolean) {
        portrait = v
        store.setPortraitMode(v)
    }

    fun subtitleOn(): Boolean = store.subtitleOn()
    fun setSubtitleOn(v: Boolean) = store.setSubtitleOn(v)
    fun subtitleSize(): Int = store.subtitleSize()
    fun setSubtitleSize(v: Int) = store.setSubtitleSize(v)
    fun subtitleColor(): Int = store.subtitleColor()
    fun setSubtitleColor(v: Int) = store.setSubtitleColor(v)
    fun subtitleLanguage(): String = store.subtitleLanguage()
    fun setSubtitleLanguage(v: String) = store.setSubtitleLanguage(v)
    fun audioLanguage(): String = store.audioLanguage()
    fun setAudioLanguage(v: String) = store.setAudioLanguage(v)
    fun autoplayNext(): Boolean = store.autoplayNext()
    fun setAutoplayNext(v: Boolean) = store.setAutoplayNext(v)
    fun resumeEnabled(): Boolean = store.resumeEnabled()
    fun setResumeEnabled(v: Boolean) = store.setResumeEnabled(v)
    fun clock24(): Boolean = store.clock24()
    fun setClock24(v: Boolean) = store.setClock24(v)
    fun softwareDecoder(): Boolean = store.softwareDecoder()
    fun setSoftwareDecoder(v: Boolean) = store.setSoftwareDecoder(v)
    fun externalPlayer(): String = store.externalPlayer()
    fun setExternalPlayer(v: String) = store.setExternalPlayer(v)
    fun useExternalPlayer(): Boolean = store.useExternalPlayer()
    fun setUseExternalPlayer(v: Boolean) = store.setUseExternalPlayer(v)
    // ---- parental lock ----
    var parentalOn by mutableStateOf(store.parentalEnabled())
        private set
    var parentalUnlocked by mutableStateOf(false)
        internal set

    fun setParentalEnabled(v: Boolean) {
        store.setParentalEnabled(v)
        parentalOn = v
        if (!v) parentalUnlocked = false
    }

    fun parentalPinSet(): Boolean = store.pinHash().isNotBlank()

    /** Stores a salted hash, never the PIN itself, and clears any legacy plaintext copy. */
    fun setParentalPin(pin: String) {
        if (!Pin.isValidFormat(pin)) return
        store.setPinHash(Pin.hash(store.pinSalt(), pin))
        store.setParentalPin("")
        parentalUnlocked = false
    }

    fun checkParentalPin(entered: String): Boolean {
        if (!Pin.isValidFormat(entered)) return false
        return Pin.verify(store.pinSalt(), store.pinHash(), entered)
    }

    /** Recovery that needs no reinstall: clearing the lock also clears what it locked. */
    fun clearParentalLock() {
        store.setPinHash("")
        store.setParentalPin("")
        store.setLockedCategories(emptySet())
        store.setLockedChannels(emptySet())
        parentalUnlocked = false
    }

    fun lockedCategories(): Set<String> = store.lockedCategories()
    fun setLockedCategories(v: Set<String>) = store.setLockedCategories(v)
    fun lockCategory(id: String, locked: Boolean) {
        val set = store.lockedCategories().toMutableSet()
        if (locked) set.add(id) else set.remove(id)
        store.setLockedCategories(set)
    }
    fun isCategoryLocked(id: String?): Boolean =
        parentalOn && id != null && store.lockedCategories().contains(id) && !parentalUnlocked

    fun lockedChannels(): Set<String> = store.lockedChannels()
    fun lockChannel(id: String, locked: Boolean) {
        val set = store.lockedChannels().toMutableSet()
        if (locked) set.add(id) else set.remove(id)
        store.setLockedChannels(set)
    }
    fun isChannelLocked(id: String?): Boolean =
        parentalOn && id != null && store.lockedChannels().contains(id) && !parentalUnlocked

    // ---- TV guide ----
    var epgOn by mutableStateOf(store.epgEnabled())
        private set
    var epg by mutableStateOf<Map<String, List<Programme>>>(emptyMap())
        internal set
    var epgBusy by mutableStateOf(false)
        private set
    var epgNoGuide by mutableStateOf(false)
        internal set
    var epgError by mutableStateOf<String?>(null)
        private set
    private var epgServer = -1

    fun setEpgEnabled(v: Boolean) {
        store.setEpgEnabled(v)
        epgOn = v
        if (v) ensureEpg(true)
    }

    /** Loads the provider's XMLTV once per server; a panel with no guide is remembered as such. */
    fun ensureEpg(force: Boolean = false) {
        if (!epgOn || epgBusy) return
        // Weak mode does not fetch the guide in the background; opening the guide asks for it.
        if (weakMode && !force) return
        val index = store.serverIndex()
        if (epgServer == index) return
        val u = user
        val p = pass
        if (u.isNullOrBlank() || p.isNullOrBlank()) {
            epgNoGuide = true
            epgError = null
            return
        }
        epgBusy = true
        epgError = null
        scope.launch {
            var loaded: Map<String, List<Programme>> = emptyMap()
            var failed = false
            try {
                val target = Epg.url(Servers.byIndex(index).baseUrl, u, p)
                if (target.isBlank()) {
                    failed = true
                } else {
                    val request = okhttp3.Request.Builder()
                        .url(target)
                        .header("User-Agent", UserAgents.PLAYER.value)
                        .build()
                    client.newCall(request).execute().use { response ->
                        val stream = response.body?.byteStream()
                        if (response.isSuccessful && stream != null) {
                            loaded = Epg.parse(stream)
                        } else {
                            failed = true
                        }
                    }
                }
            } catch (e: Exception) {
                failed = true
                Log.w(LOG_TAG, "guide fetch failed | " + Redact.throwable(e))
            }
            // Keep a day and a half of schedule: a full XMLTV can be tens of thousands of
            // programmes, and the rest is never looked at on a low-memory device.
            val cut = System.currentTimeMillis() - 12L * 60L * 60L * 1000L
            val ceiling = System.currentTimeMillis() + 36L * 60L * 60L * 1000L
            epg = loaded.mapValues { (_, list) -> list.filter { it.stopMs > cut && it.startMs < ceiling } }
                .filterValues { it.isNotEmpty() }
            epgServer = if (failed) -1 else index
            epgNoGuide = loaded.isEmpty()
            epgError = if (failed) Messages.loadFailed(appContext) else null
            epgBusy = false
        }
    }

    /** What is on now and what follows it on a channel, if the guide knows the channel. */
    fun nowNext(channel: LiveChannel, atMs: Long = System.currentTimeMillis()): Pair<Programme?, Programme?> {
        val id = channel.epgId ?: return null to null
        val list = epg[id] ?: return null to null
        val now = list.firstOrNull { atMs >= it.startMs && atMs < it.stopMs }
        val next = list.firstOrNull { it.startMs > atMs && it.channelId == id }
        return now to next
    }

    fun scheduleFor(channel: LiveChannel): List<Programme> {
        val id = channel.epgId ?: return emptyList()
        return epg[id] ?: emptyList()
    }

    fun language(): String = store.language()
    fun setLanguage(value: String) = store.setLanguage(value)

    fun aspect(): Int = store.aspect()
    fun setAspect(value: Int) = store.setAspect(value)
    fun streamFormat(): String = store.streamFormat()
    fun setStreamFormat(value: String) = store.setStreamFormat(value)
    fun bufferLevel(): Int = store.bufferLevel()
    fun setBufferLevel(value: Int) = store.setBufferLevel(value)

    /** Buffer windows in milliseconds for the three settings. */
    fun bufferDurations(): IntArray = if (weakMode) {
        // Weak mode starts playback a moment later and then runs without stalling.
        intArrayOf(45_000, 90_000, 6_000, 12_000)
    } else when (store.bufferLevel()) {
        0 -> intArrayOf(10_000, 20_000, 2_000, 4_000)
        2 -> intArrayOf(60_000, 120_000, 5_000, 10_000)
        else -> intArrayOf(25_000, 50_000, 3_000, 6_000)
    }

    // ---- weak connection ----
    /**
     * Called when the player closes. Every exit path ends in the same onClose, the player
     * screen then leaves composition and releases its player. What can outlive that is the
     * app's own HTTP client, whose keep-alive sockets keep a line looking active on a panel,
     * so those are dropped here as well.
     */
    fun releaseStreamConnections() {
        runCatching { client.connectionPool.evictAll() }
    }

    val weakNet = WeakNet()
    var weakDetected by mutableStateOf(false)
        internal set
    /** Test hook only: lets a render show the player watermark without a live stream. */
    internal var demoWatermark by mutableStateOf(false)
    var weakBannerDismissed by mutableStateOf(false)
        private set
    /** Session only: on while the app is open, off again at the next start. Never persisted. */
    var weakMode by mutableStateOf(false)
        private set

    /** One playback measurement, about once a second while a stream is open. */
    fun notePlayback(playing: Boolean, buffering: Boolean, bufferedAheadMs: Long) {
        weakNet.sample(System.currentTimeMillis(), playing, buffering, bufferedAheadMs)
        if (weakNet.weak != weakDetected) {
            weakDetected = weakNet.weak
            if (!weakDetected) weakBannerDismissed = false
        }
    }

    fun dismissWeakBanner() {
        weakBannerDismissed = true
    }

    fun enableWeakMode() {
        weakMode = true
        weakBannerDismissed = true
    }

    fun disableWeakMode() {
        weakMode = false
    }

    /** In weak mode the next server is tried once, and only when a load actually failed. */
    private fun failoverIfWeak() {
        if (!weakMode || switching || busy) return
        val current = store.serverIndex()
        val next = if (current == 0) 1 else 0
        if (next !in Servers.list.indices) return
        switchServer(next)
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
            !Connectivity.hasNetwork(appContext) -> Messages.noNetwork(appContext)
            e is SwitchTimeout -> appContext.getString(com.ghonem.iptv.R.string.server_switch_timeout)
            e is CredentialException -> Messages.credentials(appContext)
            else -> Messages.cannotReach(appContext)
        }
        Log.w(LOG_TAG, "login/switch failed on " + server.id + " -> " + text + " | " + Redact.throwable(e))
        return text
    }

    /** Catalogue, film and series failures after a working login. */
    private fun loadFailure(e: Throwable, server: ServerConfig): String {
        Log.w(LOG_TAG, "load failed on " + server.id + " | " + Redact.throwable(e))
        if (Connectivity.hasNetwork(appContext)) failoverIfWeak()
        return if (!Connectivity.hasNetwork(appContext)) Messages.noNetwork(appContext) else Messages.loadFailed(appContext)
    }

    companion object {
        private val SECTIONS_ALL = setOf("live", "vod", "series")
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
