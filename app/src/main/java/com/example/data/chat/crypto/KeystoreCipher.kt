package com.example.data.chat.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypts sensitive local Signal Protocol state (private identity keys, prekeys,
 * Double Ratchet session records, and group sender keys) before storing them in Room.
 */
interface LocalAtRestCipher {
    fun encrypt(plaintext: ByteArray): ByteArray
    fun decrypt(ciphertext: ByteArray): ByteArray
}

/**
 * Hardware-backed (when supported by device TEE/StrongBox) AndroidKeyStore AES-256-GCM
 * cipher. The master wrapping key never leaves AndroidKeyStore.
 *
 * Wire format of each wrapped blob:
 *   [1 byte version=1][1 byte ivLen][iv bytes][ciphertext + 128-bit GCM auth tag]
 */
class AndroidKeystoreCipher(
    private val alias: String = DEFAULT_KEY_ALIAS
) : LocalAtRestCipher {

    private val lock = Any()

    private fun getOrCreateKey(): SecretKey {
        synchronized(lock) {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry
            if (existing != null) {
                return existing.secretKey
            }
            val generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )
            val spec = KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            generator.init(spec)
            return generator.generateKey()
        }
    }

    override fun encrypt(plaintext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val sealed = cipher.doFinal(plaintext)
        val out = ByteArray(2 + iv.size + sealed.size)
        out[0] = FORMAT_VERSION
        out[1] = iv.size.toByte()
        System.arraycopy(iv, 0, out, 2, iv.size)
        System.arraycopy(sealed, 0, out, 2 + iv.size, sealed.size)
        return out
    }

    override fun decrypt(ciphertext: ByteArray): ByteArray {
        require(ciphertext.size > 2) { "Encrypted local blob is truncated." }
        require(ciphertext[0] == FORMAT_VERSION) { "Unsupported local cipher format version." }
        val ivLen = ciphertext[1].toInt() and 0xFF
        require(ciphertext.size > 2 + ivLen) { "Encrypted local blob IV is invalid." }
        val iv = ciphertext.copyOfRange(2, 2 + ivLen)
        val payload = ciphertext.copyOfRange(2 + ivLen, ciphertext.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(payload)
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val FORMAT_VERSION: Byte = 1
        private const val GCM_TAG_BITS = 128
        private const val DEFAULT_KEY_ALIAS = "ticket_memories_e2ee_master_v1"
    }
}

/**
 * Software AES-256-GCM cipher used ONLY inside local JVM unit tests where AndroidKeyStore
 * is unavailable. Never used in production Android runtime.
 */
class SoftwareTestCipher(
    keyBytes: ByteArray = ByteArray(32).also { SecureRandom().nextBytes(it) }
) : LocalAtRestCipher {
    private val key: SecretKey = SecretKeySpec(keyBytes.copyOf(32), "AES")
    private val random = SecureRandom()

    override fun encrypt(plaintext: ByteArray): ByteArray {
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val sealed = cipher.doFinal(plaintext)
        return byteArrayOf(1, iv.size.toByte()) + iv + sealed
    }

    override fun decrypt(ciphertext: ByteArray): ByteArray {
        val ivLen = ciphertext[1].toInt() and 0xFF
        val iv = ciphertext.copyOfRange(2, 2 + ivLen)
        val payload = ciphertext.copyOfRange(2 + ivLen, ciphertext.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(payload)
    }
}

internal fun ByteArray.toB64(): String = Base64.encodeToString(this, Base64.NO_WRAP)
internal fun String.fromB64(): ByteArray = Base64.decode(this, Base64.NO_WRAP)
