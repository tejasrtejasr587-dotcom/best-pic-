package com.atelier.wardrobe.auth

import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Salted PBKDF2WithHmacSHA256 password hashing (150k iterations). Pure JVM logic. */
class PasswordHasher(private val random: SecureRandom = SecureRandom()) {

    fun newSalt(): ByteArray = ByteArray(16).also { random.nextBytes(it) }

    fun hash(password: CharArray, salt: ByteArray): ByteArray {
        require(password.isNotEmpty()) { "password must not be empty" }
        val spec = PBEKeySpec(password, salt, ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded.also { spec.clearPassword() }
    }

    fun encodeForStore(salt: ByteArray, hash: ByteArray): Pair<String, String> =
        base64Encode(salt) to base64Encode(hash)

    fun verify(password: CharArray, saltB64: String, hashB64: String): Boolean = try {
        val salt = base64Decode(saltB64)
        val expected = base64Decode(hashB64)
        val candidate = hash(password, salt)
        constantTimeEquals(expected, candidate)
    } catch (e: IllegalArgumentException) {
        false
    }

    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
        return diff == 0
    }

    companion object {
        const val ITERATIONS = 150_000
        const val KEY_BITS = 256

        private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

        // Pure-Kotlin Base64 so hashing works in plain JVM unit tests as well as on every API level.
        internal fun base64Encode(bytes: ByteArray): String {
            val sb = StringBuilder(((bytes.size + 2) / 3) * 4)
            var i = 0
            while (i < bytes.size) {
                val b0 = bytes[i].toInt() and 0xFF
                val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
                val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0
                sb.append(ALPHABET[b0 ushr 2])
                sb.append(ALPHABET[((b0 and 0x03) shl 4) or (b1 ushr 4)])
                sb.append(if (i + 1 < bytes.size) ALPHABET[((b1 and 0x0F) shl 2) or (b2 ushr 6)] else '=')
                sb.append(if (i + 2 < bytes.size) ALPHABET[b2 and 0x3F] else '=')
                i += 3
            }
            return sb.toString()
        }

        internal fun base64Decode(text: String): ByteArray {
            val clean = text.trim()
            require(clean.length % 4 == 0) { "invalid base64 length" }
            val out = java.io.ByteArrayOutputStream(clean.length / 4 * 3)
            var i = 0
            while (i < clean.length) {
                val c0 = ALPHABET.indexOf(clean[i])
                val c1 = ALPHABET.indexOf(clean[i + 1])
                require(c0 >= 0 && c1 >= 0) { "invalid base64 character" }
                val c2 = if (clean[i + 2] == '=') -1 else ALPHABET.indexOf(clean[i + 2])
                val c3 = if (clean[i + 3] == '=') -1 else ALPHABET.indexOf(clean[i + 3])
                out.write((c0 shl 2) or (c1 ushr 4))
                if (c2 >= 0) out.write(((c1 and 0x0F) shl 4) or (c2 ushr 2))
                if (c3 >= 0 && c2 >= 0) out.write(((c2 and 0x03) shl 6) or c3)
                i += 4
            }
            return out.toByteArray()
        }
    }
}
