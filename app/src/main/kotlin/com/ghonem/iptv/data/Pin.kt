package com.ghonem.iptv.data

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * The parental PIN is never stored as typed. A per-install random salt is kept beside a
 * SHA-256 of salt + PIN, so a copy of the preferences file does not reveal the PIN and the
 * same PIN on another device hashes differently.
 */
object Pin {

    fun newSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { b -> "%02x".format(b) }
    }

    fun hash(salt: String, pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest((salt + ":" + pin).toByteArray(Charsets.UTF_8))
            .joinToString("") { b -> "%02x".format(b) }
    }

    fun verify(salt: String, storedHash: String, pin: String): Boolean =
        storedHash.isNotBlank() && hash(salt, pin) == storedHash

    fun isValidFormat(pin: String): Boolean = pin.length == 4 && pin.all { it.isDigit() }
}
