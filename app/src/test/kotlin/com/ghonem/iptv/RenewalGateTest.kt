package com.ghonem.iptv

import com.ghonem.iptv.ui.shouldShowRenewalCard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The renewal card may only appear on a home screen that is already up and settled. While the
 * loading screen is still up it stays away, which is what 1.0.46 fixed.
 */
class RenewalGateTest {

    @Test
    fun neverShowsWhileTheLoadingScreenIsStillUp() {
        assertFalse(shouldShowRenewalCard(homeSettled = false, playing = false, daysLeft = 3, dismissed = false))
        assertFalse(shouldShowRenewalCard(homeSettled = false, playing = false, daysLeft = -2, dismissed = false))
    }

    @Test
    fun showsOnASettledHomeScreenWithinAWeek() {
        assertTrue(shouldShowRenewalCard(homeSettled = true, playing = false, daysLeft = 7, dismissed = false))
        assertTrue(shouldShowRenewalCard(homeSettled = true, playing = false, daysLeft = 0, dismissed = false))
        assertTrue(shouldShowRenewalCard(homeSettled = true, playing = false, daysLeft = -3, dismissed = false))
    }

    @Test
    fun staysAwayOutsideTheWindowOrOnceClosed() {
        assertFalse(shouldShowRenewalCard(homeSettled = true, playing = false, daysLeft = 8, dismissed = false))
        assertFalse(shouldShowRenewalCard(homeSettled = true, playing = false, daysLeft = 3, dismissed = true))
        assertFalse(shouldShowRenewalCard(homeSettled = true, playing = false, daysLeft = null, dismissed = false))
    }

    @Test
    fun neverOpensOverThePlayer() {
        assertFalse(shouldShowRenewalCard(homeSettled = true, playing = true, daysLeft = 3, dismissed = false))
        assertFalse(shouldShowRenewalCard(homeSettled = true, playing = true, daysLeft = -2, dismissed = false))
        // and it comes back the moment playback stops, since dismissal is still per launch
        assertTrue(shouldShowRenewalCard(homeSettled = true, playing = false, daysLeft = 3, dismissed = false))
    }
}
