package com.example.security

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom

data class StoredPinHash(
    val hashHex: String,
    val saltHex: String,
)

object PinSecurityHasher {
    const val PIN_LENGTH = 4
    private const val SALT_BYTES = 16
    private const val STRETCH_ITERATIONS = 5_000
    private val secureRandom = SecureRandom()

    fun isValidPin(pin: String): Boolean {
        return pin.length == PIN_LENGTH && pin.all { it in '0'..'9' }
    }

    fun hashPin(pin: String, existingSaltHex: String? = null): StoredPinHash? {
        if (!isValidPin(pin)) return null
        val saltBytes = if (!existingSaltHex.isNullOrBlank()) {
            fromHex(existingSaltHex) ?: return null
        } else {
            ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        }
        val derived = deriveDigest(pin, saltBytes)
        return StoredPinHash(
            hashHex = toHex(derived),
            saltHex = toHex(saltBytes),
        )
    }

    fun verifyPin(
        candidatePin: String,
        storedHashHex: String?,
        storedSaltHex: String?,
    ): Boolean {
        if (!isValidPin(candidatePin)) return false
        if (storedHashHex.isNullOrBlank() || storedSaltHex.isNullOrBlank()) return false
        val expectedBytes = fromHex(storedHashHex) ?: return false
        val saltBytes = fromHex(storedSaltHex) ?: return false
        val actualBytes = deriveDigest(candidatePin, saltBytes)
        return MessageDigest.isEqual(expectedBytes, actualBytes)
    }

    private fun deriveDigest(pin: String, saltBytes: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        val pinBytes = pin.toByteArray(StandardCharsets.UTF_8)
        digest.update(saltBytes)
        digest.update(pinBytes)
        var current = digest.digest()
        repeat(STRETCH_ITERATIONS - 1) {
            digest.reset()
            digest.update(current)
            digest.update(saltBytes)
            current = digest.digest()
        }
        return current
    }

    private fun toHex(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xff
            sb.append(HEX_CHARS[v ushr 4])
            sb.append(HEX_CHARS[v and 0x0f])
        }
        return sb.toString()
    }

    private fun fromHex(hex: String): ByteArray? {
        if (hex.length % 2 != 0 || hex.isEmpty()) return null
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = hex[i * 2].digitToIntOrNull(16) ?: return null
            val lo = hex[i * 2 + 1].digitToIntOrNull(16) ?: return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    private const val HEX_CHARS = "0123456789abcdef"
}
