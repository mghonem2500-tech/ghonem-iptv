package com.ghonem.iptv

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghonem.iptv.R
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Connectivity
import com.ghonem.iptv.data.Messages
import com.ghonem.iptv.data.PanelSession
import com.ghonem.iptv.data.Store
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The path that closed the app on his phone: no network, then a launch. Two things have to
 * hold no matter what the network does, and they are what this file checks.
 *
 * 1. Nothing thrown while loading can escape and kill the process.
 * 2. The screen gets one plain sentence and the app recovers by itself when a network
 *    comes back, without the user pressing retry.
 *
 * The offline state is simulated at the layer the app asks the question (Connectivity),
 * and the failing calls are real OkHttp calls to a dead address, so all six parallel
 * catalogue calls fail the way they do in airplane mode.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class OfflineLaunchTest {

    private lateinit var context: Context
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        Connectivity.override = null
        Store(context).saveLogin("user", "pass", 0)
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val action = request.requestUrl?.queryParameter("action")
                    ?: request.body.readUtf8().split("&")
                        .firstOrNull { it.startsWith("action=") }?.removePrefix("action=")
                val body = when (action) {
                    null, "" -> """{"user_info":{"auth":1,"status":"Active","exp_date":"1767225600"}}"""
                    "get_live_categories" -> """[{"category_id":"1","category_name":"قنوات عربية"}]"""
                    "get_live_streams" -> """[{"stream_id":101,"name":"MBC 1","category_id":"1"}]"""
                    "get_vod_categories" -> """[{"category_id":"10","category_name":"أفلام"}]"""
                    "get_vod_streams" -> """[{"stream_id":201,"name":"فيلم","container_extension":"mkv","category_id":"10"}]"""
                    "get_series_categories" -> """[{"category_id":"20","category_name":"مسلسلات"}]"""
                    "get_series" -> """[{"series_id":301,"name":"مسلسل","category_id":"20"}]"""
                    else -> "[]"
                }
                return MockResponse().setResponseCode(200).setBody(body)
            }
        }
        server.start()
    }

    @After
    fun tearDown() {
        Connectivity.override = null
        server.shutdown()
    }

    /** Runs the main looper until the condition holds, so coroutines on Main can finish. */
    private fun waitUntil(what: String, timeoutMs: Long = 10_000, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            Thread.sleep(20)
        }
        throw AssertionError("timed out waiting for " + what)
    }

    private fun deadSession(): PanelSession = PanelSession(
        baseUrl = "http://127.0.0.1:1",
        apiPath = "player_api.php",
        m3u = false,
        auth = null,
        attempts = emptyList()
    )

    /** Airplane mode at launch: the app opens on the saved login with one sentence. */
    @Test
    fun launchWithNoNetworkOpensTheAppAndSaysSo() {
        Connectivity.override = false
        val state = AppState(context)

        state.restore()
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue("the app must open on the saved login, not sit on a spinner", state.loggedIn)
        assertEquals(context.getString(R.string.msg_no_network), state.catalogueError)
        assertNull("no second, contradictory message", state.error)
        assertTrue("no request may run while the phone is offline", !state.busy)
        assertTrue("catalogue must not claim to be loading", !state.catalogueBusy)
    }

    /** A login attempt with no network answers immediately instead of hanging. */
    @Test
    fun loginWithNoNetworkAnswersWithoutWaiting() {
        Connectivity.override = false
        val state = AppState(context)

        state.login("user", "pass")

        assertEquals(context.getString(R.string.msg_no_network), state.error)
        assertTrue(!state.busy)
    }

    /**
     * The crash itself: six parallel catalogue calls all fail, five of them with nobody
     * awaiting them. Before the fix that reached the thread's default handler and closed
     * the app. Now it must leave one sentence and no exception.
     */
    @Test
    fun everyCallFailingAtOnceLeavesOneSentenceAndNoCrash() {
        Connectivity.override = true
        var escaped: Throwable? = null
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> escaped = e }
        try {
            val state = AppState(context)
            state.user = "user"
            state.pass = "pass"
            state.session = deadSession()
            state.loggedIn = true

            state.loadCatalogue()
            waitUntil("the catalogue load to settle") { !state.catalogueBusy }

            assertEquals(context.getString(R.string.msg_load_failed), state.catalogueError)
            assertNull("no exception may reach the thread handler", escaped)
            assertTrue("the screen must be usable again, not stuck loading", !state.catalogueBusy)
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(previous)
        }
    }

    /** Turning the network back on reloads by itself, with no tap from the user. */
    @Test
    fun catalogueReloadsByItselfWhenTheNetworkComesBack() {
        Connectivity.override = true
        val state = AppState(context)
        state.user = "user"
        state.pass = "pass"
        state.session = deadSession()
        state.loggedIn = true

        state.loadCatalogue()
        waitUntil("the failing load to settle") { !state.catalogueBusy }
        assertEquals(context.getString(R.string.msg_load_failed), state.catalogueError)

        // Same app state, reachable server: this is what the network callback triggers.
        state.session = PanelSession(
            baseUrl = server.url("/").toString().trimEnd('/'),
            apiPath = "player_api.php",
            m3u = false,
            auth = null,
            attempts = emptyList()
        )
        state.onNetworkBack()
        waitUntil("the catalogue to reload") { state.liveCats.isNotEmpty() && !state.catalogueBusy }

        assertNull("the sentence must clear once the load works", state.catalogueError)
        assertEquals(1, state.live.size)
        assertEquals(1, state.liveCats.size)
    }
}
