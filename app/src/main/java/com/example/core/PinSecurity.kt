package com.example.core

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object PinSecurity {
    private const val ITERATIONS = 10_000

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun hashPin(pin: String, saltBase64: String): String {
        val salt = Base64.getDecoder().decode(saltBase64)
        val digest = MessageDigest.getInstance("SHA-256")
        var current = salt + pin.toByteArray(Charsets.UTF_8)
        repeat(ITERATIONS) {
            digest.reset()
            current = digest.digest(current)
        }
        return Base64.getEncoder().encodeToString(current)
    }

    fun verifyPin(pin: String, saltBase64: String, expectedHash: String): Boolean {
        if (saltBase64.isEmpty() || expectedHash.isEmpty()) return false
        val actual = hashPin(pin, saltBase64)
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8)
        )
    }

    fun lockoutDelayMillis(failedAttempts: Int): Long {
        if (failedAttempts < 5) return 0L
        val step = (failedAttempts - 5).coerceAtMost(6)
        return 30_000L shl step
    }
}
