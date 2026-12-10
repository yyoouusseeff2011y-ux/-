package com.example.util

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.bobiDataStore by preferencesDataStore(name = "bobi_prefs")

data class BobiPreferences(
    val soundEnabled: Boolean = true,
    val darkModeEnabled: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val languageCode: String = "ar"
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val LANGUAGE = stringPreferencesKey("language_code")
    }

    val preferencesFlow: Flow<BobiPreferences> = context.bobiDataStore.data.map { prefs ->
        BobiPreferences(
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            darkModeEnabled = prefs[Keys.DARK_MODE] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
            languageCode = prefs[Keys.LANGUAGE] ?: "ar"
        )
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.bobiDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setDarkModeEnabled(enabled: Boolean) {
        context.bobiDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.bobiDataStore.edit { it[Keys.NOTIFICATIONS] = enabled }
    }

    suspend fun setLanguageCode(code: String) {
        context.bobiDataStore.edit { it[Keys.LANGUAGE] = code }
    }
}
