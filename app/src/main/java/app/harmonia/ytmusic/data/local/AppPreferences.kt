package app.harmonia.ytmusic.data.local

import android.content.Context
import android.content.SharedPreferences
import app.harmonia.ytmusic.data.model.AudioQuality
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** App theme choice from Settings > Appearance. */
enum class ThemePreference { SYSTEM, DARK, LIGHT }

data class UserSettings(
    val audioQuality: AudioQuality = AudioQuality.BALANCED,
    val offlineModeOnly: Boolean = false,
    val autoplayRadio: Boolean = true,
    val downloadOverWifiOnly: Boolean = false,
    val dynamicArtworkAccent: Boolean = true,
    val themePreference: ThemePreference = ThemePreference.DARK
)

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("harmonia_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    val current: UserSettings get() = _settings.value

    private fun readSettings(): UserSettings {
        val qualityName = prefs.getString(KEY_QUALITY, AudioQuality.BALANCED.name)
        val quality = runCatching { AudioQuality.valueOf(qualityName.orEmpty()) }
            .getOrDefault(AudioQuality.BALANCED)
        return UserSettings(
            audioQuality = quality,
            offlineModeOnly = prefs.getBoolean(KEY_OFFLINE_ONLY, false),
            autoplayRadio = prefs.getBoolean(KEY_AUTOPLAY, true),
            downloadOverWifiOnly = prefs.getBoolean(KEY_WIFI_ONLY, false),
            dynamicArtworkAccent = prefs.getBoolean(KEY_DYNAMIC_ACCENT, true),
            themePreference = runCatching {
                ThemePreference.valueOf(prefs.getString(KEY_THEME, null).orEmpty())
            }.getOrDefault(ThemePreference.DARK)
        )
    }

    fun setAudioQuality(quality: AudioQuality) {
        prefs.edit().putString(KEY_QUALITY, quality.name).apply()
        _settings.value = _settings.value.copy(audioQuality = quality)
    }

    fun setOfflineModeOnly(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OFFLINE_ONLY, enabled).apply()
        _settings.value = _settings.value.copy(offlineModeOnly = enabled)
    }

    fun setAutoplayRadio(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTOPLAY, enabled).apply()
        _settings.value = _settings.value.copy(autoplayRadio = enabled)
    }

    fun setDownloadOverWifiOnly(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WIFI_ONLY, enabled).apply()
        _settings.value = _settings.value.copy(downloadOverWifiOnly = enabled)
    }

    fun setDynamicArtworkAccent(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DYNAMIC_ACCENT, enabled).apply()
        _settings.value = _settings.value.copy(dynamicArtworkAccent = enabled)
    }

    fun setThemePreference(preference: ThemePreference) {
        prefs.edit().putString(KEY_THEME, preference.name).apply()
        _settings.value = _settings.value.copy(themePreference = preference)
    }

    companion object {
        private const val KEY_QUALITY = "audio_quality"
        private const val KEY_OFFLINE_ONLY = "offline_mode_only"
        private const val KEY_AUTOPLAY = "autoplay_radio"
        private const val KEY_WIFI_ONLY = "wifi_only_downloads"
        private const val KEY_DYNAMIC_ACCENT = "dynamic_artwork_accent"
        private const val KEY_THEME = "theme_preference"
    }
}
