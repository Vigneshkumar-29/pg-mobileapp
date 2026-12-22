package com.example.data.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Salted PBKDF2-HMAC-SHA256 PIN hashing using standard [Mac] ("HmacSHA256")
 * so it behaves identically across API 24–37+ and local JVM tests.
 *
 * Stored format: `pbkdf2_sha256$<iterations>$<saltHex>$<derivedKeyHex>`
 */
object OwnerPinHasher {

    private const val ALGORITHM_TAG = "pbkdf2_sha256"
    private const val HMAC_ALGORITHM = "HmacSHA256"
    private const val SALT_LENGTH_BYTES = 16
    private const val DERIVED_KEY_LENGTH_BYTES = 32
    const val DEFAULT_ITERATIONS = 100_000
    private const val MIN_ITERATIONS = 10_000
    private const val MAX_ITERATIONS = 1_000_000

    private val secureRandom = SecureRandom()
    private val hexChars = "0123456789abcdef".toCharArray()

    fun isValidPinFormat(pin: String): Boolean {
        return pin.length == 4 && pin.all { it in '0'..'9' }
    }

    fun isHashedPin(stored: String): Boolean {
        val parts = stored.split('$')
        if (parts.size != 4 || parts[0] != ALGORITHM_TAG) return false
        val iterations = parts[1].toIntOrNull() ?: return false
        if (iterations !in MIN_ITERATIONS..MAX_ITERATIONS) return false
        val saltHex = parts[2]
        val hashHex = parts[3]
        return isValidHex(saltHex, minBytes = 8) &&
            isValidHex(hashHex, exactBytes = DERIVED_KEY_LENGTH_BYTES)
    }

    fun isLegacyPlaintextPin(stored: String): Boolean {
        return isValidPinFormat(stored)
    }

    fun hashPin(
        pin: String,
        salt: ByteArray = generateSalt(),
        iterations: Int = DEFAULT_ITERATIONS
    ): String {
        require(isValidPinFormat(pin)) { "PIN must be exactly 4 digits." }
        require(salt.size >= 8) { "Salt must be at least 8 bytes." }
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) { "Invalid PBKDF2 iteration count." }

        val derived = pbkdf2HmacSha256(
            password = pin.toByteArray(Charsets.UTF_8),
            salt = salt,
            iterations = iterations
        )
        return "$ALGORITHM_TAG\$$iterations\$${toHex(salt)}\$${toHex(derived)}"
    }

    fun verifyPin(pin: String, storedHash: String): Boolean {
        if (!isValidPinFormat(pin) || !isHashedPin(storedHash)) return false
        val parts = storedHash.split('$')
        val iterations = parts[1].toIntOrNull() ?: return false
        val salt = fromHex(parts[2]) ?: return false
        val expectedHash = fromHex(parts[3]) ?: return false

        val actualHash = pbkdf2HmacSha256(
            password = pin.toByteArray(Charsets.UTF_8),
            salt = salt,
            iterations = iterations
        )
        return MessageDigest.isEqual(expectedHash, actualHash)
    }

    /**
     * Constant-time comparison strictly for migrating legacy 4-digit plaintext values
     * already stored before salted hashing was enabled.
     */
    fun matchesLegacyPlaintextPin(pin: String, storedPlaintext: String): Boolean {
        if (!isValidPinFormat(pin) || !isLegacyPlaintextPin(storedPlaintext)) return false
        return MessageDigest.isEqual(
            pin.toByteArray(Charsets.UTF_8),
            storedPlaintext.toByteArray(Charsets.UTF_8)
        )
    }

    private fun generateSalt(): ByteArray {
        return ByteArray(SALT_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
    }

    /**
     * Single-block (32-byte) RFC 2898 PBKDF2-HMAC-SHA256.
     */
    private fun pbkdf2HmacSha256(
        password: ByteArray,
        salt: ByteArray,
        iterations: Int
    ): ByteArray {
        val mac = Mac.getInstance(HMAC_ALGORITHM)
        mac.init(SecretKeySpec(password, HMAC_ALGORITHM))

        val blockInput = ByteArray(salt.size + 4)
        System.arraycopy(salt, 0, blockInput, 0, salt.size)
        blockInput[salt.size] = 0
        blockInput[salt.size + 1] = 0
        blockInput[salt.size + 2] = 0
        blockInput[salt.size + 3] = 1

        var u = mac.doFinal(blockInput)
        val result = u.copyOf()
        for (i in 1 until iterations) {
            u = mac.doFinal(u)
            for (j in result.indices) {
                result[j] = (result[j].toInt() xor u[j].toInt()).toByte()
            }
        }
        return result
    }

    private fun toHex(bytes: ByteArray): String {
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = hexChars[v ushr 4]
            out[i * 2 + 1] = hexChars[v and 0x0F]
        }
        return String(out)
    }

    private fun fromHex(hex: String): ByteArray? {
        if (hex.isEmpty() || hex.length % 2 != 0) return null
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = hexDigit(hex[i * 2])
            val lo = hexDigit(hex[i * 2 + 1])
            if (hi < 0 || lo < 0) return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    private fun isValidHex(hex: String, minBytes: Int = 1, exactBytes: Int? = null): Boolean {
        if (hex.isEmpty() || hex.length % 2 != 0) return false
        val byteLen = hex.length / 2
        if (exactBytes != null && byteLen != exactBytes) return false
        if (byteLen < minBytes) return false
        return hex.all { hexDigit(it) >= 0 }
    }

    private fun hexDigit(c: Char): Int = when (c) {
        in '0'..'9' -> c - '0'
        in 'a'..'f' -> c - 'a' + 10
        in 'A'..'F' -> c - 'A' + 10
        else -> -1
    }
}
