package com.ghonem.iptv

import com.ghonem.iptv.data.XtreamApi
import com.ghonem.iptv.data.XtreamException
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

class XtreamApiTest {

    /** Reads a parameter from the form body, falling back to the query string. */
    private fun param(request: RecordedRequest, key: String): String? {
        val fromQuery = request.requestUrl?.queryParameter(key)
        if (fromQuery != null) return fromQuery
        val body = request.body.readUtf8()
        if (body.isBlank()) return null
        for (pair in body.split("&")) {
            val parts = pair.split("=", limit = 2)
            if (parts.size == 2 && parts[0] == key) return parts[1]
        }
        return null
    }

    private lateinit var server: MockWebServer
    private lateinit var api: XtreamApi

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val url = request.requestUrl!!
                assertEquals("/player_api.php", url.encodedPath)
                val user = param(request, "username")
                val action = param(request, "action")
                val body = when {
                    user == "blocked" -> """{"user_info":{"auth":0,"message":"الحساب موقوف"}}"""
                    action == null -> """{"user_info":{"auth":1,"status":"Active","exp_date":"1767225600"}}"""
                    action == "get_live_categories" -> """[{"category_id":"1","category_name":"قنوات عربية"},{"category_id":"2","category_name":"رياضة"}]"""
                    action == "get_live_streams" -> """[{"stream_id":101,"name":"MBC 1","stream_icon":"http://img/1.png","category_id":"1","epg_channel_id":"mbc1"}]"""
                    action == "get_vod_streams" -> """[{"stream_id":201,"name":"فيلم","rating":"7.5","container_extension":"mkv","category_id":"10"}]"""
                    action == "get_series" -> """[{"series_id":301,"name":"مسلسل","cover":"http://img/c.png","rating":"8.1","category_id":"20"}]"""
                    action == "get_series_info" -> """{"episodes":{"2":[{"id":"9002","episode_num":1,"title":"عودة","container_extension":"mp4"}],"1":[{"id":"9001","episode_num":1,"title":"بداية","container_extension":"mp4"}]}}"""
                    else -> "[]"
                }
                return MockResponse().setResponseCode(200).setBody(body)
            }
        }
        server.start()
        api = XtreamApi(OkHttpClient())
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun base(): String = server.url("/").toString()

    @Test
    fun loginSendsCredentialsAndReadsStatus() {
        val result = api.login(base(), "user1", "pass1")
        assertEquals("Active", result.status)
        assertEquals("1767225600", result.expires)
        val request = server.takeRequest()
        assertEquals("user1", param(request, "username"))
        assertEquals("pass1", param(request, "password"))
    }

    @Test
    fun rejectedLoginRaisesWithServerMessage() {
        try {
            api.login(base(), "blocked", "pass1")
            throw AssertionError("expected XtreamException")
        } catch (e: XtreamException) {
            assertTrue(e.message!!.contains("موقوف"))
        }
    }

    @Test
    fun categoriesAndStreamsParse() {
        val categories = api.liveCategories(base(), "user1", "pass1")
        assertEquals(2, categories.size)
        assertEquals("قنوات عربية", categories[0].name)

        val channels = api.liveStreams(base(), "user1", "pass1")
        assertEquals(1, channels.size)
        assertEquals(101, channels[0].id)
        assertEquals("mbc1", channels[0].epgId)

        val movies = api.vodStreams(base(), "user1", "pass1")
        assertEquals("mkv", movies[0].ext)

        val shows = api.seriesList(base(), "user1", "pass1")
        assertEquals(301, shows[0].id)
    }

    @Test
    fun episodesComeBackSortedAcrossSeasons() {
        val episodes = api.seriesEpisodes(base(), "user1", "pass1", 301)
        assertEquals(2, episodes.size)
        assertEquals(1, episodes[0].season)
        assertEquals(2, episodes[1].season)
        assertEquals("9001", episodes[0].id)
    }

    @Test
    fun requestUrlIsSentExactlyAsConfigured() {
        api.connect(base(), "user1", "pass1")
        val request = server.takeRequest()
        val expected = server.url("/player_api.php?username=user1&password=pass1").toString()
        assertEquals(expected, request.requestUrl.toString())
    }

    @Test
    fun fallsBackToPanelApiWhenPlayerApiIs404() {
        val fallback = MockWebServer()
        fallback.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl!!.encodedPath
                return when (path) {
                    "/player_api.php" -> MockResponse().setResponseCode(404).setBody("Not Found")
                    "/panel_api.php" -> MockResponse().setResponseCode(200)
                        .setBody("""{"user_info":{"auth":1,"status":"Active","exp_date":"1767225600"}}""")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        fallback.start()
        try {
            val session = api.connect(fallback.url("/").toString(), "user1", "pass1")
            assertEquals("panel_api.php", session.apiPath)
            assertEquals(false, session.m3u)
            assertEquals("Active", session.auth!!.status)
            assertEquals("player_api.php", session.attempts[0].path)
            assertEquals(404, session.attempts[0].status)
        } finally {
            fallback.shutdown()
        }
    }

    @Test
    fun pastedPlaylistLinkIsReadAndParsed() {
        val panel = MockWebServer()
        panel.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val body = "#EXTM3U\n" +
                    "#EXTINF:-1 tvg-logo=\"http://img/1.png\" group-title=\"قنوات عربية\",MBC 1\n" +
                    "http://stream.example/1.m3u8\n" +
                    "#EXTINF:-1 group-title=\"أفلام\",فيلم تجريبي\n" +
                    "http://stream.example/movie/9.mp4\n"
                return MockResponse().setResponseCode(200).setBody(body)
            }
        }
        panel.start()
        try {
            val link = panel.url("/get.php?username=u&password=p&type=m3u_plus&output=ts").toString()
            assertTrue(XtreamApi.isPlaylistLink(link))
            val client = XtreamApi(OkHttpClient())
            val catalog = XtreamApi.parsePlaylist(client.fetchPlaylistUrl(link))
            assertEquals(1, catalog.live.size)
            assertEquals("MBC 1", catalog.live[0].name)
            assertEquals("http://stream.example/1.m3u8", catalog.live[0].url)
            assertEquals("قنوات عربية", catalog.liveCategories[0].name)
            assertEquals(1, catalog.movies.size)
            assertEquals("mp4", catalog.movies[0].ext)
            assertEquals(XtreamApi.originOf(link), "http://" + panel.hostName + ":" + panel.port)
        } finally {
            panel.shutdown()
        }
    }

    @Test
    fun providerLinkWithTypeAndOutputIsSentVerbatim() {
        val panel = MockWebServer()
        panel.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val url = request.requestUrl!!
                val body = if (param(request, "type") == "m3u_plus" && param(request, "output") == "ts") {
                    "#EXTM3U\n#EXTINF:-1 group-title=\"عام\",قناة\nhttp://stream.example/1.ts\n"
                } else {
                    "not a playlist"
                }
                return MockResponse().setResponseCode(200).setBody(body)
            }
        }
        panel.start()
        try {
            val link = panel.url("/get.php?username=testuser&password=secret&type=m3u_plus&output=ts").toString()
            val client = XtreamApi(OkHttpClient())
            val text = client.fetchPlaylistUrl(link)
            val catalog = XtreamApi.parsePlaylist(text)
            assertEquals(1, catalog.live.size)
            val sent = panel.takeRequest()
            assertEquals("m3u_plus", param(sent, "type"))
            assertEquals("ts", param(sent, "output"))
            assertEquals("testuser", param(sent, "username"))
        } finally {
            panel.shutdown()
        }
    }

    @Test
    fun streamLinkPasswordIsMaskedBeforeItIsShown() {
        val masked = XtreamApi.maskStreamUrl("http://un-cf.space:2095/live/user1/pass1/101.ts")
        assertEquals("http://un-cf.space:2095/live/user1/****/101.ts", masked)
        assertTrue(!masked.contains("pass1"))
        val movie = XtreamApi.maskStreamUrl("http://panel.example/movie/user1/pass1/201.mp4")
        assertTrue(!movie.contains("pass1"))
    }

    @Test
    fun largePlaylistParsesQuickly() {
        val builder = StringBuilder("#EXTM3U\n")
        for (i in 1..5000) {
            builder.append("#EXTINF:-1 tvg-logo=\"http://img/").append(i)
                .append(".png\" group-title=\"جروب ").append(i % 20).append("\",قناة رقم ")
                .append(i).append("\n")
            builder.append("http://stream.example/live/").append(i).append(".ts\n")
        }
        for (i in 1..1000) {
            builder.append("#EXTINF:-1 group-title=\"أفلام\",فيلم ").append(i).append("\n")
            builder.append("http://stream.example/movie/").append(i).append(".mp4\n")
        }
        val text = builder.toString()
        val started = System.currentTimeMillis()
        val catalog = XtreamApi.parsePlaylist(text)
        val elapsed = System.currentTimeMillis() - started
        println("parsed 6000 entries in " + elapsed + " ms")
        assertEquals(5000, catalog.live.size)
        assertEquals(1000, catalog.movies.size)
        assertEquals(20, catalog.liveCategories.size)
        assertTrue("parse took too long: " + elapsed + " ms", elapsed < 3000)
    }

    @Test
    fun aPanelThatRejectsOneUserAgentStillWorks() {
        val panel = MockWebServer()
        panel.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val agent = request.getHeader("User-Agent") ?: ""
                return if (agent.contains("okhttp")) {
                    MockResponse().setResponseCode(404).setBody("Not Found")
                } else {
                    MockResponse().setResponseCode(200)
                        .setBody("""{"user_info":{"auth":1,"status":"Active","exp_date":"1767225600"}}""")
                }
            }
        }
        panel.start()
        try {
            val client = XtreamApi(OkHttpClient())
            val session = client.connect(panel.url("/").toString(), "user1", "pass1")
            assertEquals("player_api.php", session.apiPath)
            val success = session.attempts.first { it.status == 200 }
            assertEquals("متصفح", success.agent)
            assertTrue(session.attempts.any { it.agent == "okhttp/3.8.0" && it.status == 404 })
        } finally {
            panel.shutdown()
        }
    }

    @Test
    fun pastedHttpPlaylistLinkKeepsItsSchemeAndIsFetchedVerbatim() {
        val panel = MockWebServer()
        panel.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return MockResponse().setResponseCode(200).setBody(
                    "#EXTM3U\n#EXTINF:-1 group-title=\"عام\",قناة\nhttp://stream.example/1.ts\n"
                )
            }
        }
        panel.start()
        try {
            val client = XtreamApi(OkHttpClient())
            val pasted = panel.url("/get.php?username=testuser&password=testpass1&type=m3u_plus&output=ts").toString()
            assertTrue(pasted.startsWith("http://"))
            val session = client.connectAny(pasted, "testuser", "testpass1")
            assertTrue(session.m3u)
            assertNull(session.apiPath)
            assertEquals(pasted, session.playlistUrl)

            val first = panel.takeRequest()
            assertTrue("scheme changed: " + first.requestUrl, first.requestUrl.toString().startsWith("http://"))
            assertEquals("/get.php", first.requestUrl!!.encodedPath)
            assertEquals("m3u_plus", param(first, "type"))
            assertEquals("ts", param(first, "output"))
            assertEquals("testpass1", param(first, "password"))
            assertNull("discovery ran on a pasted playlist link", panel.takeRequest(1, java.util.concurrent.TimeUnit.MILLISECONDS))
        } finally {
            panel.shutdown()
        }
    }

    @Test
    fun pastedHttpBaseNeverBecomesHttps() {
        val panel = MockWebServer()
        panel.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                MockResponse().setResponseCode(404).setBody("Not Found")
        }
        panel.start()
        try {
            val client = XtreamApi(OkHttpClient())
            val base = "http://" + panel.hostName + ":" + panel.port
            try {
                client.connectAny(base, "u", "p")
                throw AssertionError("expected failure")
            } catch (e: XtreamException) {
                val message = e.message.orEmpty()
                // No address, host, port or path may reach the screen: the failure is one plain
                // sentence and the technical detail stays in logcat.
                assertTrue("host leaked to the screen: " + message, !message.contains(panel.hostName))
                assertTrue("scheme was upgraded: " + message, !message.contains("https://"))
                assertTrue(message, message.contains("404"))
            }
        } finally {
            panel.shutdown()
        }
    }

    @Test
    fun aLinkWithoutSchemeGetsHttpNotHttps() {
        assertEquals(
            "http://un-cf.space:2095/get.php?username=a&password=b&type=m3u_plus&output=ts",
            XtreamApi.normaliseLink("un-cf.space:2095/get.php?username=a&password=b&type=m3u_plus&output=ts")
        )
        assertEquals("http://a:1/x", XtreamApi.normaliseLink("http://a:1/x"))
        assertEquals("https://a:1/x", XtreamApi.normaliseLink("https://a:1/x"))
        assertEquals("http://a:1/x", XtreamApi.normaliseLink("  http://a:1/x  "))
    }

    @Test
    fun secretsAreMaskedBeforeAnythingIsShown() {
        val raw = "http://host:2095/player_api.php?username=testuser&password=testpass1&type=m3u_plus"
        val masked = XtreamApi.maskSecrets(raw)
        assertTrue(masked, masked.contains("password=****"))
        assertTrue(masked, !masked.contains("testpass1"))
        assertTrue(masked, masked.contains("host:2095"))
        assertTrue(masked, masked.contains("/player_api.php"))
        assertTrue(masked, masked.contains("username=testuser"))
        assertEquals("http://h/x?token=****", XtreamApi.maskSecrets("http://h/x?token=abc123"))
        assertEquals("http://h/x?a=1", XtreamApi.maskSecrets("http://h/x?a=1"))
    }

    @Test
    fun loginIsAPostWithTheProvidersUserAgent() {
        val panel = MockWebServer()
        panel.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return MockResponse().setResponseCode(200)
                    .setBody("""{"user_info":{"auth":1,"status":"Active","exp_date":"1767225600"}}""")
            }
        }
        panel.start()
        try {
            val client = XtreamApi(OkHttpClient())
            client.login(panel.url("/").toString(), "user1", "pass1")
            val request = panel.takeRequest()
            assertEquals("POST", request.method)
            assertEquals("okhttp/3.8.0", request.getHeader("User-Agent"))
            assertTrue(request.getHeader("Content-Type").orEmpty().contains("application/x-www-form-urlencoded"))
            assertEquals("user1", param(request, "username"))
            assertEquals("pass1", param(request, "password"))
        } finally {
            panel.shutdown()
        }
    }

    @Test
    fun fallsBackToGetWhenThePanelRejectsThePost() {
        val panel = MockWebServer()
        panel.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return if (request.method == "POST") {
                    MockResponse().setResponseCode(405).setBody("Method Not Allowed")
                } else {
                    MockResponse().setResponseCode(200)
                        .setBody("""{"user_info":{"auth":1,"status":"Active","exp_date":"1767225600"}}""")
                }
            }
        }
        panel.start()
        try {
            val client = XtreamApi(OkHttpClient())
            val result = client.login(panel.url("/").toString(), "user1", "pass1")
            assertEquals("Active", result.status)
            assertEquals("POST", panel.takeRequest().method)
            assertEquals("GET", panel.takeRequest().method)
        } finally {
            panel.shutdown()
        }
    }
}
