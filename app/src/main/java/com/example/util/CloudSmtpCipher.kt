package com.example.util

import com.example.data.SmtpConfig
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Zero-knowledge client-side encryption for syncing SmtpConfig through Firestore.
 *
 * Uses PBKDF2-HMAC-SHA256 (210,000 iterations) with a random 16-byte salt to derive a 256-bit
 * AES key from the IT Sync Passphrase, and encrypts the serialized SmtpConfig with AES-256-GCM
 * using a fresh random 12-byte IV on every save.
 *
 * Ciphertext format: "enc:v2:<hexSalt>:<hexIv>:<hexCiphertextWithTag>"
 */
object CloudSmtpCipher {
    private const val PREFIX = "enc:v2:"
    private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PBKDF2_ITERATIONS = 210_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_LENGTH_BYTES = 16
    private const val IV_LENGTH_BYTES = 12
    private const val GCM_TAG_LENGTH_BITS = 128

    private val secureRandom = SecureRandom()

    fun isEncryptedPayload(value: String?): Boolean {
        return value != null && value.startsWith(PREFIX)
    }

    fun encryptSmtpConfig(config: SmtpConfig, passphrase: String): String {
        require(passphrase.isNotBlank()) { "Sync passphrase cannot be blank" }
        val salt = ByteArray(SALT_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
        val key = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        val plainBytes = config.toJson().toByteArray(Charsets.UTF_8)
        val cipherBytes = cipher.doFinal(plainBytes)

        return "$PREFIX${toHex(salt)}:${toHex(iv)}:${toHex(cipherBytes)}"
    }

    fun decryptSmtpConfig(encryptedPayload: String?, passphrase: String): SmtpConfig? {
        if (encryptedPayload.isNullOrBlank() || passphrase.isBlank()) return null
        if (!encryptedPayload.startsWith(PREFIX)) return null

        return try {
            val parts = encryptedPayload.removePrefix(PREFIX).split(":")
            if (parts.size != 3) return null
            val salt = fromHex(parts[0]) ?: return null
            val iv = fromHex(parts[1]) ?: return null
            val cipherBytes = fromHex(parts[2]) ?: return null
            if (salt.size != SALT_LENGTH_BYTES || iv.size != IV_LENGTH_BYTES || cipherBytes.isEmpty()) {
                return null
            }

            val key = deriveKey(passphrase, salt)
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            val plainBytes = cipher.doFinal(cipherBytes)
            SmtpConfig.fromJson(String(plainBytes, Charsets.UTF_8))
        } catch (_: Throwable) {
            null
        }
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
            val keyBytes = factory.generateSecret(spec).encoded
            SecretKeySpec(keyBytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun toHex(bytes: ByteArray): String {
        val hexChars = "0123456789abcdef"
        val out = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            out.append(hexChars[v ushr 4])
            out.append(hexChars[v and 0x0F])
        }
        return out.toString()
    }

    private fun fromHex(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = Character.digit(hex[i * 2], 16)
            val lo = Character.digit(hex[i * 2 + 1], 16)
            if (hi == -1 || lo == -1) return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }
}
