package com.example.data.chat.crypto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Result of encrypting an image/attachment with a fresh one-time AES-256-GCM key.
 * The key, IV, and SHA-256 digest travel strictly inside the Signal-encrypted message payload.
 */
data class EncryptedAttachment(
    val ciphertext: ByteArray,
    val keyBase64: String,
    val ivBase64: String,
    val sha256Hex: String,
    val plaintextSize: Int
)

/**
 * AES-256-GCM attachment encryption + integrity verification, image compression for low
 * Firestore storage cost, and passphrase-protected key backup/restore.
 *
 * Uses java.util.Base64 (desugared on API 24+ via coreLibraryDesugaring) so the exact same
 * code runs identically on Android and in JVM unit tests without Robolectric mocks.
 */
object AttachmentAndBackupCrypto {

    private const val AES_GCM = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val KEY_BYTES = 32
    private const val IV_BYTES = 12
    private const val SALT_BYTES = 16
    private const val PBKDF2_ITERATIONS = 120_000
    private const val PBKDF2_ALGO = "PBKDF2WithHmacSHA256"

    private val secureRandom = SecureRandom()

    fun sha256Hex(data: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(data)
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            sb.append(String.format("%02x", b))
        }
        return sb.toString()
    }

    fun encryptAttachment(plaintext: ByteArray): EncryptedAttachment {
        val key = ByteArray(KEY_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        val sealed = cipher.doFinal(plaintext)
        val encoder = Base64.getEncoder()
        return EncryptedAttachment(
            ciphertext = sealed,
            keyBase64 = encoder.encodeToString(key),
            ivBase64 = encoder.encodeToString(iv),
            sha256Hex = sha256Hex(sealed),
            plaintextSize = plaintext.size
        )
    }

    fun decryptAttachment(
        ciphertext: ByteArray,
        keyBase64: String,
        ivBase64: String,
        expectedSha256Hex: String
    ): ByteArray {
        val actualHash = sha256Hex(ciphertext)
        if (!MessageDigest.isEqual(
                actualHash.toByteArray(Charsets.UTF_8),
                expectedSha256Hex.lowercase().toByteArray(Charsets.UTF_8)
            )
        ) {
            throw SecurityException("Encrypted attachment integrity check (SHA-256) failed.")
        }
        val decoder = Base64.getDecoder()
        val key = decoder.decode(keyBase64)
        val iv = decoder.decode(ivBase64)
        require(key.size == KEY_BYTES) { "Invalid attachment key length." }
        require(iv.size == IV_BYTES) { "Invalid attachment IV length." }
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    /**
     * Compresses a user-selected image URI into a bounded JPEG well below Firestore's 1 MiB
     * document limit (targeting <= 420 KB plaintext so base64 ciphertext stays <= 600 KB).
     */
    fun compressImageForUpload(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = 1280,
        maxBytes: Int = 420_000
    ): ByteArray {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, boundsOpts)
        } ?: throw IllegalArgumentException("Could not open selected image.")

        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        if (srcW <= 0 || srcH <= 0) {
            throw IllegalArgumentException("Selected file is not a valid image.")
        }

        var sampleSize = 1
        while (srcW / sampleSize > maxDimensionPx * 2 || srcH / sampleSize > maxDimensionPx * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val raw = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOpts)
        } ?: throw IllegalArgumentException("Could not decode selected image.")

        val scale = minOf(
            1f,
            maxDimensionPx.toFloat() / maxOf(raw.width, raw.height).toFloat()
        )
        val scaled = if (scale < 0.999f) {
            Bitmap.createScaledBitmap(
                raw,
                maxOf(1, (raw.width * scale).toInt()),
                maxOf(1, (raw.height * scale).toInt()),
                true
            ).also { if (it !== raw) raw.recycle() }
        } else {
            raw
        }

        try {
            var quality = 82
            val out = ByteArrayOutputStream()
            while (quality >= 32) {
                out.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                if (out.size() <= maxBytes) {
                    return out.toByteArray()
                }
                quality -= 10
            }
            if (out.size() > maxBytes) {
                val smaller = Bitmap.createScaledBitmap(
                    scaled,
                    maxOf(1, (scaled.width * 0.7f).toInt()),
                    maxOf(1, (scaled.height * 0.7f).toInt()),
                    true
                )
                try {
                    out.reset()
                    smaller.compress(Bitmap.CompressFormat.JPEG, 40, out)
                } finally {
                    if (smaller !== scaled) smaller.recycle()
                }
            }
            return out.toByteArray()
        } finally {
            scaled.recycle()
        }
    }

    /**
     * Encrypts a serialized key-backup payload with PBKDF2WithHmacSHA256 (120,000 iterations)
     * and AES-256-GCM. Passphrase is never stored or transmitted.
     */
    fun encryptKeyBackup(plaintextJson: String, passphrase: String): String {
        require(passphrase.length >= 8) { "Backup passphrase must be at least 8 characters." }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val key = deriveBackupKey(passphrase, salt, PBKDF2_ITERATIONS)
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val sealed = cipher.doFinal(plaintextJson.toByteArray(Charsets.UTF_8))
        val encoder = Base64.getEncoder()
        return JSONObject()
            .put("v", 1)
            .put("kdf", PBKDF2_ALGO)
            .put("iter", PBKDF2_ITERATIONS)
            .put("salt", encoder.encodeToString(salt))
            .put("iv", encoder.encodeToString(iv))
            .put("ct", encoder.encodeToString(sealed))
            .toString()
    }

    fun decryptKeyBackup(backupEnvelopeJson: String, passphrase: String): String {
        require(passphrase.isNotEmpty()) { "Enter your backup passphrase." }
        val obj = JSONObject(backupEnvelopeJson)
        require(obj.getInt("v") == 1) { "Unsupported backup format version." }
        val iterations = obj.getInt("iter")
        require(iterations in 10_000..1_000_000) { "Invalid backup KDF iteration count." }
        val decoder = Base64.getDecoder()
        val salt = decoder.decode(obj.getString("salt"))
        val iv = decoder.decode(obj.getString("iv"))
        val ct = decoder.decode(obj.getString("ct"))
        val key = deriveBackupKey(passphrase, salt, iterations)
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    private fun deriveBackupKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_BYTES * 8)
        val secret = SecretKeyFactory.getInstance(PBKDF2_ALGO).generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(secret, "AES")
    }
}
