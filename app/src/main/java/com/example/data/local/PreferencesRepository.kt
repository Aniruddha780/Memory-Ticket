package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppThemeMode
import com.example.model.ExportFormat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "ticket_memories_prefs")

data class UserPreferences(
    val displayName: String = "Memory Keeper",
    val themeMode: AppThemeMode = AppThemeMode.PAPER_WARM,
    val defaultExportFormat: ExportFormat = ExportFormat.PNG,
    val keepLocalOnly: Boolean = true,
    val stripMetadataOnExport: Boolean = true,
    val hasAcceptedTerms: Boolean = false,
    val memoriesLockEnabled: Boolean = false,
    val memoriesUseBiometrics: Boolean = true,
    val memoriesPinSalt: String = "",
    val memoriesPinHash: String = ""
) {
    val hasMemoriesPin: Boolean get() = memoriesPinSalt.isNotBlank() && memoriesPinHash.isNotBlank()
}

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val EXPORT_FORMAT = stringPreferencesKey("export_format")
        val KEEP_LOCAL_ONLY = booleanPreferencesKey("keep_local_only")
        val STRIP_METADATA = booleanPreferencesKey("strip_metadata")
        val HAS_ACCEPTED_TERMS = booleanPreferencesKey("has_accepted_terms")
        val MEMORIES_LOCK_ENABLED = booleanPreferencesKey("memories_lock_enabled")
        val MEMORIES_USE_BIOMETRICS = booleanPreferencesKey("memories_use_biometrics")
        val MEMORIES_PIN_SALT = stringPreferencesKey("memories_pin_salt")
        val MEMORIES_PIN_HASH = stringPreferencesKey("memories_pin_hash")
    }

    private val onboardingPrefs by lazy {
        context.applicationContext.getSharedPreferences(ONBOARDING_PREFS_NAME, Context.MODE_PRIVATE)
    }

    /**
     * Synchronous check so app startup never flashes or re-shows the Get Started screen once accepted.
     * Also returns true if the device already has saved ticket photos or voice notes from prior use.
     * Cleared automatically by Android when app storage is cleared or on a fresh install.
     */
    fun hasAcceptedTermsSync(): Boolean {
        if (onboardingPrefs.getBoolean(KEY_TERMS_ACCEPTED, false)) return true
        val hasSavedPhotos = java.io.File(context.filesDir, "photos")
            .listFiles()?.isNotEmpty() == true
        val hasSavedVoiceNotes = java.io.File(context.filesDir, "voice_notes")
            .listFiles()?.isNotEmpty() == true
        if (hasSavedPhotos || hasSavedVoiceNotes) {
            onboardingPrefs.edit().putBoolean(KEY_TERMS_ACCEPTED, true).commit()
            return true
        }
        return false
    }

    fun markTermsAcceptedSync() {
        onboardingPrefs.edit().putBoolean(KEY_TERMS_ACCEPTED, true).commit()
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE]
        val formatStr = prefs[Keys.EXPORT_FORMAT]
        val acceptedFromDataStore = prefs[Keys.HAS_ACCEPTED_TERMS] ?: false
        if (acceptedFromDataStore && !onboardingPrefs.getBoolean(KEY_TERMS_ACCEPTED, false)) {
            onboardingPrefs.edit().putBoolean(KEY_TERMS_ACCEPTED, true).commit()
        }
        UserPreferences(
            displayName = prefs[Keys.DISPLAY_NAME]?.takeIf { it.isNotBlank() } ?: "Memory Keeper",
            themeMode = AppThemeMode.entries.firstOrNull { it.name == themeStr } ?: AppThemeMode.PAPER_WARM,
            defaultExportFormat = ExportFormat.entries.firstOrNull { it.name == formatStr } ?: ExportFormat.PNG,
            keepLocalOnly = prefs[Keys.KEEP_LOCAL_ONLY] ?: true,
            stripMetadataOnExport = prefs[Keys.STRIP_METADATA] ?: true,
            hasAcceptedTerms = acceptedFromDataStore || onboardingPrefs.getBoolean(KEY_TERMS_ACCEPTED, false),
            memoriesLockEnabled = prefs[Keys.MEMORIES_LOCK_ENABLED] ?: false,
            memoriesUseBiometrics = prefs[Keys.MEMORIES_USE_BIOMETRICS] ?: true,
            memoriesPinSalt = prefs[Keys.MEMORIES_PIN_SALT] ?: "",
            memoriesPinHash = prefs[Keys.MEMORIES_PIN_HASH] ?: ""
        )
    }

    suspend fun updateDisplayName(name: String) {
        context.dataStore.edit { it[Keys.DISPLAY_NAME] = name.trim().ifBlank { "Memory Keeper" } }
    }

    suspend fun updateThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateDefaultExportFormat(format: ExportFormat) {
        context.dataStore.edit { it[Keys.EXPORT_FORMAT] = format.name }
    }

    suspend fun updateKeepLocalOnly(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_LOCAL_ONLY] = enabled }
    }

    suspend fun updateStripMetadata(enabled: Boolean) {
        context.dataStore.edit { it[Keys.STRIP_METADATA] = enabled }
    }

    suspend fun acceptTerms() {
        markTermsAcceptedSync()
        context.dataStore.edit { it[Keys.HAS_ACCEPTED_TERMS] = true }
    }

    suspend fun updateMemoriesLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MEMORIES_LOCK_ENABLED] = enabled }
    }

    suspend fun updateMemoriesUseBiometrics(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MEMORIES_USE_BIOMETRICS] = enabled }
    }

    suspend fun setMemoriesPin(salt: String, hash: String, enableLock: Boolean = true) {
        context.dataStore.edit {
            it[Keys.MEMORIES_PIN_SALT] = salt
            it[Keys.MEMORIES_PIN_HASH] = hash
            if (enableLock) {
                it[Keys.MEMORIES_LOCK_ENABLED] = true
            }
        }
    }

    suspend fun clearMemoriesLock() {
        context.dataStore.edit {
            it[Keys.MEMORIES_LOCK_ENABLED] = false
            it[Keys.MEMORIES_PIN_SALT] = ""
            it[Keys.MEMORIES_PIN_HASH] = ""
        }
    }

    companion object {
        private const val ONBOARDING_PREFS_NAME = "ticket_memories_onboarding"
        private const val KEY_TERMS_ACCEPTED = "terms_accepted"
    }
}
