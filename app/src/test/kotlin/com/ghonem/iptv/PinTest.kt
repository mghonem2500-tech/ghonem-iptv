package com.ghonem.iptv

import com.ghonem.iptv.data.Pin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinTest {

    @Test
    fun hashIsStableForTheSameSalt() {
        val salt = Pin.newSalt()
        assertEquals(Pin.hash(salt, "1234"), Pin.hash(salt, "1234"))
    }

    @Test
    fun differentSaltsGiveDifferentHashes() {
        val a = Pin.hash(Pin.newSalt(), "1234")
        val b = Pin.hash(Pin.newSalt(), "1234")
        assertNotEquals("the salt must change the stored value", a, b)
    }

    @Test
    fun theStoredValueNeverContainsThePin() {
        val salt = Pin.newSalt()
        val stored = Pin.hash(salt, "1234")
        assertFalse(stored.contains("1234"))
        assertEquals(64, stored.length)
    }

    @Test
    fun verifyAcceptsTheRightPinAndRejectsOthers() {
        val salt = Pin.newSalt()
        val stored = Pin.hash(salt, "4321")
        assertTrue(Pin.verify(salt, stored, "4321"))
        assertFalse(Pin.verify(salt, stored, "1234"))
        assertFalse(Pin.verify(salt, stored, ""))
        assertFalse(Pin.verify(Pin.newSalt(), stored, "4321"))
    }

    @Test
    fun emptyStoredHashNeverVerifies() {
        val salt = Pin.newSalt()
        assertFalse(Pin.verify(salt, "", ""))
        assertFalse(Pin.verify(salt, "", "1234"))
    }

    @Test
    fun formatIsExactlyFourDigits() {
        assertTrue(Pin.isValidFormat("0000"))
        assertTrue(Pin.isValidFormat("9876"))
        assertFalse(Pin.isValidFormat("123"))
        assertFalse(Pin.isValidFormat("12345"))
        assertFalse(Pin.isValidFormat("12a4"))
        assertFalse(Pin.isValidFormat(""))
    }
}
