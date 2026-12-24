package com.example.ui.security

import android.content.Context
import android.content.ContextWrapper
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class PasswordRequirementStatus(
    val hasMinLength: Boolean,
    val hasUppercase: Boolean,
    val hasNumber: Boolean,
    val hasSpecialChar: Boolean
) {
    val isValid: Boolean
        get() = hasMinLength && hasUppercase && hasNumber && hasSpecialChar

    fun missingDescriptions(): List<String> = buildList {
        if (!hasMinLength) add("at least 8 characters")
        if (!hasUppercase) add("1 uppercase letter")
        if (!hasNumber) add("1 number")
        if (!hasSpecialChar) add("1 special character")
    }
}

object MemoriesLockHelper {

    private const val PBKDF2_PREFIX = "pbkdf2$"
    private const val PBKDF2_ITERATIONS = 10_000
    private const val PBKDF2_KEY_LENGTH_BITS = 256

    fun evaluatePassword(password: String): PasswordRequirementStatus = PasswordRequirementStatus(
        hasMinLength = password.length >= 8,
        hasUppercase = password.any { it.isUpperCase() },
        hasNumber = password.any { it.isDigit() },
        hasSpecialChar = password.any { !it.isLetterOrDigit() && !it.isWhitespace() }
    )

    fun passwordValidationMessage(password: String): String? {
        val missing = evaluatePassword(password).missingDescriptions()
        if (missing.isEmpty()) return null
        val joined = when (missing.size) {
            1 -> missing.first()
            2 -> "${missing[0]} and ${missing[1]}"
            else -> missing.dropLast(1).joinToString(", ") + ", and " + missing.last()
        }
        return "Password must include $joined."
    }

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun hashPin(pin: String, saltBase64: String): String {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val chars = pin.toCharArray()
        return try {
            val spec = PBEKeySpec(chars, salt, PBKDF2_ITERATIONS, PBKDF2_KEY_LENGTH_BITS)
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val hashed = factory.generateSecret(spec).encoded
            PBKDF2_PREFIX + Base64.encodeToString(hashed, Base64.NO_WRAP)
        } finally {
            chars.fill('\u0000')
        }
    }

    private fun hashLegacySha256(pin: String, saltBase64: String): String {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        val hashed = digest.digest(pin.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(hashed, Base64.NO_WRAP)
    }

    fun verifyPin(pin: String, saltBase64: String, expectedHashBase64: String): Boolean {
        if (saltBase64.isBlank() || expectedHashBase64.isBlank()) return false
        val actual = if (expectedHashBase64.startsWith(PBKDF2_PREFIX)) {
            hashPin(pin, saltBase64)
        } else {
            hashLegacySha256(pin, saltBase64)
        }
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.UTF_8),
            expectedHashBase64.toByteArray(Charsets.UTF_8)
        )
    }

    fun canUseBiometrics(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        return manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun findFragmentActivity(context: Context): FragmentActivity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is FragmentActivity) return current
            current = current.baseContext
        }
        return null
    }

    fun launchBiometricPrompt(
        activity: FragmentActivity,
        title: String = "Unlock Memories",
        subtitle: String = "Verify your fingerprint or face to view saved tickets",
        negativeText: String = "Use password",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                    errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_CANCELED
                ) {
                    onError(errString.toString())
                }
            }
        }
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText(negativeText)
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            )
            .build()

        BiometricPrompt(activity, executor, callback).authenticate(promptInfo)
    }

    /**
     * Checks whether the device has a screen lock (PIN, pattern, password) or biometric
     * enrolled, matching the credential gate used by passkeys and Google Password Manager.
     */
    fun canUseDeviceUnlock(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        val authenticators = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            @Suppress("DEPRECATION")
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }
        if (manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS) {
            return true
        }
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
        return keyguard?.isDeviceSecure == true
    }

    /**
     * Launches the standard Android system unlock prompt (fingerprint, face, or device
     * PIN / pattern / password) used for passkeys and saved password reveal.
     */
    fun launchDeviceUnlockPrompt(
        activity: FragmentActivity,
        title: String = "Unlock Ticket Codes",
        subtitle: String = "Verify with your screen lock, fingerprint, or face to reveal barcode and QR code",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (!canUseDeviceUnlock(activity)) {
            onError("No Screen Lock Set | Set a phone PIN, pattern, password, or biometric in Settings to unlock ticket codes.")
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                    errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_CANCELED
                ) {
                    onError("Unlock Failed | $errString")
                }
            }
        }
        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        } else {
            @Suppress("DEPRECATION")
            builder.setDeviceCredentialAllowed(true)
        }
        runCatching {
            BiometricPrompt(activity, executor, callback).authenticate(builder.build())
        }.onFailure { err ->
            onError("Unlock Unavailable | ${err.localizedMessage ?: "Could not open device unlock prompt."}")
        }
    }
}
