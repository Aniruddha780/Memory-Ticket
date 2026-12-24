package com.example.ui.security

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class SavedPasskey(
    val id: String,
    val name: String,
    val deviceModel: String,
    val createdAtEpochMs: Long,
    val publicKeyFingerprint: String
) {
    fun formattedCreatedDate(): String =
        SimpleDateFormat("d MMM yyyy, HH:mm", Locale.ENGLISH).format(Date(createdAtEpochMs))
}

/**
 * Persistent storage for two-factor authentication settings:
 * - Email & Phone notification/code toggles
 * - Device passkeys backed by AndroidKeyStore EC P-256 keypairs
 * - Google Authenticator (RFC 6238 TOTP) secret and enabled state
 */
object TwoFactorAuthStorage {
    private const val PREFS_NAME = "tm_two_factor_auth"
    private const val KEY_EMAIL_ENABLED = "tfa_email_enabled"
    private const val KEY_EMAIL_REMOVED_OVERRIDE = "tfa_email_removed_override"
    private const val KEY_PHONE_ENABLED = "tfa_phone_enabled"
    private const val KEY_PHONE_REMOVED_OVERRIDE = "tfa_phone_removed_override"
    private const val KEY_PASSKEYS_JSON = "tfa_passkeys_json"
    private const val KEY_TOTP_ENABLED = "tfa_totp_enabled"
    private const val KEY_TOTP_SECRET = "tfa_totp_secret_base32"
    private const val KEYSTORE_ALIAS_PREFIX = "tm_passkey_"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isEmailEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_EMAIL_ENABLED, false)

    fun setEmailEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_EMAIL_ENABLED, enabled).apply()
    }

    fun isEmailRemovedOverride(context: Context): Boolean =
        prefs(context).getBoolean(KEY_EMAIL_REMOVED_OVERRIDE, false)

    fun setEmailRemovedOverride(context: Context, removed: Boolean) {
        prefs(context).edit().putBoolean(KEY_EMAIL_REMOVED_OVERRIDE, removed).apply()
    }

    fun isPhoneEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_PHONE_ENABLED, false)

    fun setPhoneEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_PHONE_ENABLED, enabled).apply()
    }

    fun isPhoneRemovedOverride(context: Context): Boolean =
        prefs(context).getBoolean(KEY_PHONE_REMOVED_OVERRIDE, false)

    fun setPhoneRemovedOverride(context: Context, removed: Boolean) {
        prefs(context).edit().putBoolean(KEY_PHONE_REMOVED_OVERRIDE, removed).apply()
    }

    fun isTotpEnabled(context: Context): Boolean {
        val p = prefs(context)
        return p.getBoolean(KEY_TOTP_ENABLED, false) &&
            !p.getString(KEY_TOTP_SECRET, null).isNullOrBlank()
    }

    fun getTotpSecret(context: Context): String? =
        prefs(context).getString(KEY_TOTP_SECRET, null)?.takeIf { it.isNotBlank() }

    fun saveTotpSetup(context: Context, secretBase32: String, enabled: Boolean) {
        prefs(context).edit()
            .putString(KEY_TOTP_SECRET, secretBase32)
            .putBoolean(KEY_TOTP_ENABLED, enabled)
            .apply()
    }

    fun disableTotp(context: Context) {
        prefs(context).edit()
            .putBoolean(KEY_TOTP_ENABLED, false)
            .remove(KEY_TOTP_SECRET)
            .apply()
    }

    fun getPasskeys(context: Context): List<SavedPasskey> {
        val raw = prefs(context).getString(KEY_PASSKEYS_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        SavedPasskey(
                            id = obj.getString("id"),
                            name = obj.optString("name", "Passkey"),
                            deviceModel = obj.optString("deviceModel", Build.MODEL.orEmpty()),
                            createdAtEpochMs = obj.optLong("createdAtEpochMs", System.currentTimeMillis()),
                            publicKeyFingerprint = obj.optString("publicKeyFingerprint", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun savePasskeys(context: Context, passkeys: List<SavedPasskey>) {
        val arr = JSONArray()
        passkeys.forEach { pk ->
            arr.put(
                JSONObject().apply {
                    put("id", pk.id)
                    put("name", pk.name)
                    put("deviceModel", pk.deviceModel)
                    put("createdAtEpochMs", pk.createdAtEpochMs)
                    put("publicKeyFingerprint", pk.publicKeyFingerprint)
                }
            )
        }
        prefs(context).edit().putString(KEY_PASSKEYS_JSON, arr.toString()).apply()
    }

    /**
     * Generates a real hardware/AndroidKeyStore-backed EC P-256 passkey credential pair
     * on this device and persists its metadata.
     */
    fun createDevicePasskey(context: Context, label: String): Result<SavedPasskey> = runCatching {
        val passkeyId = "pk_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val alias = KEYSTORE_ALIAS_PREFIX + passkeyId
        val keyPairGenerator = KeyPairGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_EC,
            "AndroidKeyStore"
        )
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
        )
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256)
            .build()
        keyPairGenerator.initialize(spec)
        val keyPair = keyPairGenerator.generateKeyPair()
        val pubDigest = MessageDigest.getInstance("SHA-256")
            .digest(keyPair.public.encoded)
        val fingerprint = Base64.encodeToString(pubDigest, Base64.NO_WRAP).take(12)

        val brand = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        val deviceModel = when {
            model.startsWith(brand, ignoreCase = true) -> model
            brand.isNotBlank() && model.isNotBlank() -> "$brand $model"
            else -> model.ifBlank { "Android device" }
        }
        val safeName = label.trim().ifBlank { "$deviceModel passkey" }.take(60)

        val entry = SavedPasskey(
            id = passkeyId,
            name = safeName,
            deviceModel = deviceModel,
            createdAtEpochMs = System.currentTimeMillis(),
            publicKeyFingerprint = fingerprint
        )
        val updated = listOf(entry) + getPasskeys(context)
        savePasskeys(context, updated)
        entry
    }

    fun removePasskey(context: Context, passkeyId: String) {
        runCatching {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val alias = KEYSTORE_ALIAS_PREFIX + passkeyId
            if (ks.containsAlias(alias)) {
                ks.deleteEntry(alias)
            }
        }
        val updated = getPasskeys(context).filterNot { it.id == passkeyId }
        savePasskeys(context, updated)
    }

    fun hasAnyActiveMethod(context: Context): Boolean =
        isEmailEnabled(context) ||
            isPhoneEnabled(context) ||
            getPasskeys(context).isNotEmpty() ||
            isTotpEnabled(context)

    fun clear(context: Context) {
        getPasskeys(context).forEach { pk ->
            runCatching {
                val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                val alias = KEYSTORE_ALIAS_PREFIX + pk.id
                if (ks.containsAlias(alias)) ks.deleteEntry(alias)
            }
        }
        prefs(context).edit().clear().apply()
    }
}

/**
 * Real RFC 6238 TOTP (HMAC-SHA1, 6 digits, 30-second window) helper compatible with
 * Google Authenticator, Authy, and other standard authenticator apps.
 */
object TotpAuthenticator {
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val TIME_STEP_SECONDS = 30L
    private const val DIGITS = 6
    private const val MODULUS = 1_000_000

    fun generateBase32Secret(numBytes: Int = 20): String {
        val bytes = ByteArray(numBytes)
        SecureRandom().nextBytes(bytes)
        return encodeBase32(bytes)
    }

    fun formatSecretForDisplay(secretBase32: String): String =
        secretBase32.uppercase(Locale.US)
            .filter { it in BASE32_ALPHABET }
            .chunked(4)
            .joinToString(" ")

    fun buildOtpAuthUri(
        accountLabel: String,
        secretBase32: String,
        issuer: String = "Ticket Memories"
    ): String {
        val cleanAccount = accountLabel.trim().ifBlank { "account" }
        val label = "${Uri.encode(issuer)}:${Uri.encode(cleanAccount)}"
        val encodedIssuer = Uri.encode(issuer)
        return "otpauth://totp/$label?secret=$secretBase32&issuer=$encodedIssuer&algorithm=SHA1&digits=$DIGITS&period=$TIME_STEP_SECONDS"
    }

    fun generateQrBitmap(content: String, sizePx: Int = 560): Bitmap? = runCatching {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bitmap = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
        for (x in 0 until matrix.width) {
            for (y in 0 until matrix.height) {
                bitmap.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
            }
        }
        bitmap
    }.getOrNull()

    fun computeCode(
        secretBase32: String,
        epochSeconds: Long = System.currentTimeMillis() / 1000L
    ): String {
        val key = decodeBase32(secretBase32)
        val counter = epochSeconds / TIME_STEP_SECONDS
        val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(key, "HmacSHA1"))
        val hash = mac.doFinal(counterBytes)
        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        val otp = binary % MODULUS
        return otp.toString().padStart(DIGITS, '0')
    }

    /**
     * Verifies a 6-digit TOTP code allowing ±1 time step (±30s) for clock skew.
     */
    fun verifyCode(secretBase32: String, enteredCode: String): Boolean {
        val clean = enteredCode.filter { it.isDigit() }
        if (clean.length != DIGITS || secretBase32.isBlank()) return false
        val nowSeconds = System.currentTimeMillis() / 1000L
        val cleanBytes = clean.toByteArray(Charsets.US_ASCII)
        var matched = false
        for (offset in -1L..1L) {
            val expected = computeCode(secretBase32, nowSeconds + offset * TIME_STEP_SECONDS)
            if (MessageDigest.isEqual(cleanBytes, expected.toByteArray(Charsets.US_ASCII))) {
                matched = true
            }
        }
        return matched
    }

    private fun encodeBase32(data: ByteArray): String {
        val out = StringBuilder()
        var buffer = 0
        var bitsLeft = 0
        for (byte in data) {
            buffer = (buffer shl 8) or (byte.toInt() and 0xFF)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                val index = (buffer shr (bitsLeft - 5)) and 0x1F
                out.append(BASE32_ALPHABET[index])
                bitsLeft -= 5
            }
        }
        if (bitsLeft > 0) {
            val index = (buffer shl (5 - bitsLeft)) and 0x1F
            out.append(BASE32_ALPHABET[index])
        }
        return out.toString()
    }

    private fun decodeBase32(input: String): ByteArray {
        val cleaned = input.uppercase(Locale.US).filter { it in BASE32_ALPHABET }
        val output = ArrayList<Byte>(cleaned.length * 5 / 8)
        var buffer = 0
        var bitsLeft = 0
        for (ch in cleaned) {
            val value = BASE32_ALPHABET.indexOf(ch)
            if (value < 0) continue
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                output.add(((buffer shr (bitsLeft - 8)) and 0xFF).toByte())
                bitsLeft -= 8
            }
        }
        return output.toByteArray()
    }
}
