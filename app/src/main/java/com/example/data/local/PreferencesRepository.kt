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
    val stripMetadataOnExport: Boolean = true
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val EXPORT_FORMAT = stringPreferencesKey("export_format")
        val KEEP_LOCAL_ONLY = booleanPreferencesKey("keep_local_only")
        val STRIP_METADATA = booleanPreferencesKey("strip_metadata")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE]
        val formatStr = prefs[Keys.EXPORT_FORMAT]
        UserPreferences(
            displayName = prefs[Keys.DISPLAY_NAME]?.takeIf { it.isNotBlank() } ?: "Memory Keeper",
            themeMode = AppThemeMode.entries.firstOrNull { it.name == themeStr } ?: AppThemeMode.PAPER_WARM,
            defaultExportFormat = ExportFormat.entries.firstOrNull { it.name == formatStr } ?: ExportFormat.PNG,
            keepLocalOnly = prefs[Keys.KEEP_LOCAL_ONLY] ?: true,
            stripMetadataOnExport = prefs[Keys.STRIP_METADATA] ?: true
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
}
