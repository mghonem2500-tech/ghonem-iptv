package com.ghonem.iptv

import com.ghonem.iptv.update.UpdateInfo
import com.ghonem.iptv.update.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The update notice went missing because the app trusted GitHub's "latest" pointer, which follows
 * creation date: an older release republished later became "latest" while 1.0.61 was the newest.
 * These tests pin the rule that replaced it.
 */
class UpdaterChoiceTest {

    private fun info(code: Int, apk: String = "https://example/GhonemIPTV-$code.apk") =
        UpdateInfo(versionCode = code, versionName = "1.0." + (code % 100), apkUrl = apk, notes = null)

    @Test
    fun tagBecomesVersionCode() {
        assertEquals(10061, Updater.codeFromTag("v1.0.61"))
        assertEquals(10052, Updater.codeFromTag("1.0.52"))
        assertEquals(0, Updater.codeFromTag("nightly"))
    }

    @Test
    fun newestWinsEvenWhenGithubCallsAnOlderReleaseLatest() {
        val candidates = listOf(info(10052), info(10061), info(10060))
        assertEquals(10061, Updater.pickNewest(candidates, 10060)?.versionCode)
    }

    @Test
    fun nothingNewerMeansNoNotice() {
        val candidates = listOf(info(10052), info(10060))
        assertNull(Updater.pickNewest(candidates, 10060))
    }

    @Test
    fun aReleaseWithoutAnApkIsNotOffered() {
        val candidates = listOf(info(10061, apk = ""), info(10060))
        assertNull(Updater.pickNewest(candidates, 10060))
    }

    @Test
    fun theInstalledVersionIsNeverOfferedToItself() {
        assertNull(Updater.pickNewest(listOf(info(10061)), 10061))
    }

    @Test
    fun aSingleReleaseIsStillOffered() {
        // The repository keeps exactly one release now: the newest, with its APK.
        val only = listOf(info(10063))
        assertEquals(10063, Updater.pickNewest(only, 10062)?.versionCode)
    }

    @Test
    fun aSingleReleaseEqualToTheInstalledOneIsNotOffered() {
        assertNull(Updater.pickNewest(listOf(info(10062)), 10062))
    }
}
