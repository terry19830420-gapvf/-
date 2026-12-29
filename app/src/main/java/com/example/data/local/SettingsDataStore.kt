package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import com.example.data.model.DisplayScale
import com.example.data.model.VietnameseDialect
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "taiviet_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val CONTINUOUS_MODE = booleanPreferencesKey("continuous_mode")
        val USE_TAIWAN_TERMS = booleanPreferencesKey("use_taiwan_terms")
        val REQUIRE_WIFI = booleanPreferencesKey("require_wifi_download")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val DISPLAY_SCALE = stringPreferencesKey("display_scale")
        val VI_DIALECT = stringPreferencesKey("vietnamese_dialect")
        val PREFERRED_VI_VOICE = stringPreferencesKey("preferred_vi_voice")
        val FIRST_LAUNCH_SETUP_SHOWN = booleanPreferencesKey("first_launch_setup_shown")
    }

    val hasShownFirstLaunchSetup: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.FIRST_LAUNCH_SETUP_SHOWN] ?: false
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val scaleName = prefs[Keys.DISPLAY_SCALE] ?: DisplayScale.NORMAL.name
        val dialectKey = prefs[Keys.VI_DIALECT] ?: VietnameseDialect.SOUTHERN.key
        AppSettings(
            autoSpeak = prefs[Keys.AUTO_SPEAK] ?: true,
            continuousMode = prefs[Keys.CONTINUOUS_MODE] ?: false,
            useTaiwanTerms = prefs[Keys.USE_TAIWAN_TERMS] ?: true,
            requireWifiForDownload = prefs[Keys.REQUIRE_WIFI] ?: false,
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.75f, 1.25f),
            displayScale = DisplayScale.entries.firstOrNull { it.name == scaleName }
                ?: DisplayScale.NORMAL,
            vietnameseDialect = VietnameseDialect.entries.firstOrNull { it.key == dialectKey }
                ?: VietnameseDialect.SOUTHERN,
            preferredViVoiceName = prefs[Keys.PREFERRED_VI_VOICE] ?: "",
        )
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setContinuousMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CONTINUOUS_MODE] = enabled }
    }

    suspend fun setUseTaiwanTerms(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_TAIWAN_TERMS] = enabled }
    }

    suspend fun setRequireWifi(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REQUIRE_WIFI] = enabled }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.dataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.75f, 1.25f) }
    }

    suspend fun setDisplayScale(scale: DisplayScale) {
        context.dataStore.edit { it[Keys.DISPLAY_SCALE] = scale.name }
    }

    suspend fun setVietnameseDialect(dialect: VietnameseDialect) {
        context.dataStore.edit { it[Keys.VI_DIALECT] = dialect.key }
    }

    suspend fun setPreferredViVoiceName(name: String) {
        context.dataStore.edit { it[Keys.PREFERRED_VI_VOICE] = name }
    }

    suspend fun markFirstLaunchSetupShown() {
        context.dataStore.edit { it[Keys.FIRST_LAUNCH_SETUP_SHOWN] = true }
    }
}
