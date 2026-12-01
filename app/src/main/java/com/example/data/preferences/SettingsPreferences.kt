package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AppLanguage(val key: String) {
    EN("en"),
    UR("ur");

    companion object {
        fun fromKey(key: String?): AppLanguage =
            entries.firstOrNull { it.key == key } ?: EN
    }
}

data class AppSettings(
    val currencyCode: String = "PKR",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.EN
)

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setCurrency(currencyCode: String)
    suspend fun setThemeMode(themeMode: ThemeMode)
    suspend fun setLanguage(language: AppLanguage)
    suspend fun updateAll(settings: AppSettings)
}

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "expense_settings")

class DataStoreSettingsRepository(private val context: Context) : SettingsRepository {
    private object Keys {
        val CURRENCY = stringPreferencesKey("currency_code")
        val THEME = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
    }

    override val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            currencyCode = prefs[Keys.CURRENCY]?.takeIf { it.isNotBlank() } ?: "PKR",
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME]),
            language = AppLanguage.fromKey(prefs[Keys.LANGUAGE])
        )
    }

    override suspend fun setCurrency(currencyCode: String) {
        val cleaned = currencyCode.trim().uppercase().take(8).ifEmpty { "PKR" }
        context.settingsDataStore.edit { it[Keys.CURRENCY] = cleaned }
    }

    override suspend fun setThemeMode(themeMode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME] = themeMode.key }
    }

    override suspend fun setLanguage(language: AppLanguage) {
        context.settingsDataStore.edit { it[Keys.LANGUAGE] = language.key }
    }

    override suspend fun updateAll(settings: AppSettings) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.CURRENCY] = settings.currencyCode.trim().uppercase().take(8).ifEmpty { "PKR" }
            prefs[Keys.THEME] = settings.themeMode.key
            prefs[Keys.LANGUAGE] = settings.language.key
        }
    }
}

class InMemorySettingsRepository(
    initial: AppSettings = AppSettings()
) : SettingsRepository {
    private val _state = MutableStateFlow(initial)
    override val settings: Flow<AppSettings> = _state

    override suspend fun setCurrency(currencyCode: String) {
        val cleaned = currencyCode.trim().uppercase().take(8).ifEmpty { "PKR" }
        _state.value = _state.value.copy(currencyCode = cleaned)
    }

    override suspend fun setThemeMode(themeMode: ThemeMode) {
        _state.value = _state.value.copy(themeMode = themeMode)
    }

    override suspend fun setLanguage(language: AppLanguage) {
        _state.value = _state.value.copy(language = language)
    }

    override suspend fun updateAll(settings: AppSettings) {
        _state.value = settings
    }
}
