package com.ghonem.iptv

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The shipped servers are plain http, so every media URL the app builds is http too.
 * Android refuses cleartext when the network security config does not permit it, and
 * that is exactly how playback broke once. These checks fail the build if the policy
 * is ever turned back off.
 */
class CleartextPolicyTest {

    private val moduleDir = File(System.getProperty("user.dir") ?: ".")
    private val configFile = File(moduleDir, "src/main/res/xml/network_security_config.xml")
    private val manifestFile = File(moduleDir, "src/main/AndroidManifest.xml")
    private val serversFile = File(moduleDir, "src/main/kotlin/com/ghonem/iptv/data/Servers.kt")

    private fun serverUrls(): List<String> {
        val text = serversFile.readText()
        return Regex("baseUrl = \"([^\"]+)\"").findAll(text).map { it.groupValues[1] }.toList()
    }

    @Test
    fun baseConfigPermitsCleartext() {
        assertTrue("missing " + configFile.absolutePath, configFile.exists())
        val xml = configFile.readText()
        val base = Regex("<base-config[^>]*>").find(xml)?.value ?: ""
        assertTrue(
            "base-config must permit cleartext, found: " + base,
            base.contains("cleartextTrafficPermitted=\"true\"")
        )
    }

    @Test
    fun manifestWiresTheConfigAndAllowsCleartext() {
        val xml = manifestFile.readText()
        assertTrue(
            "manifest must point at the network security config",
            xml.contains("android:networkSecurityConfig=\"@xml/network_security_config\"")
        )
        assertTrue(
            "manifest must allow cleartext traffic",
            xml.contains("android:usesCleartextTraffic=\"true\"")
        )
    }

    @Test
    fun anHttpServerIsOnlyShippedWhileCleartextIsPermitted() {
        val urls = serverUrls()
        assertTrue("no servers found in Servers.kt", urls.isNotEmpty())
        val httpServers = urls.filter { it.startsWith("http://") }
        assertTrue("expected at least one plain http server, found: " + urls, httpServers.isNotEmpty())
        val base = Regex("<base-config[^>]*>").find(configFile.readText())?.value ?: ""
        assertTrue(
            "these servers are plain http, so cleartext must be permitted: " + httpServers,
            base.contains("cleartextTrafficPermitted=\"true\"")
        )
    }
}
