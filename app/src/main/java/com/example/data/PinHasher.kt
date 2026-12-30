package com.example.data

import java.security.MessageDigest
import java.security.SecureRandom

object PinHasher {
    private val DEFAULT_PIN_CODE = charArrayOf('3', '2', '4', '7').concatToString()

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt:$pin".toByteArray(Charsets.UTF_8)
        return digest.digest(input).joinToString("") { "%02x".format(it) }
    }

    fun defaultCredentials(): Pair<String, String> {
        val salt = generateSalt()
        return hashPin(DEFAULT_PIN_CODE, salt) to salt
    }

    fun verify(pin: String, storedHash: String, storedSalt: String): Boolean {
        if (storedHash.isBlank() || storedSalt.isBlank()) {
            return constantTimeEquals(pin, DEFAULT_PIN_CODE)
        }
        return constantTimeEquals(hashPin(pin, storedSalt), storedHash)
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var result = 0
        for (i in a.indices) {
            result = result or (a[i].code xor b[i].code)
        }
        return result == 0
    }
}
