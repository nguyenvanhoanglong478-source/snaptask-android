package com.snaptask.app.data.preferences

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.snaptask.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppLanguage(val tag: String, @StringRes val labelRes: Int) {
    SYSTEM("", R.string.settings_lang_system),
    VI("vi", R.string.settings_lang_vi),
    EN("en", R.string.settings_lang_en);

    companion object {
        fun fromTag(raw: String?): AppLanguage = when (raw?.trim()?.lowercase()) {
            "vi" -> VI
            "en" -> EN
            else -> SYSTEM
        }
    }
}

enum class StartDestination(val key: String, @StringRes val labelRes: Int) {
    CAMERA("camera", R.string.settings_start_camera),
    HOME("home", R.string.settings_start_home);

    companion object {
        fun fromKey(raw: String?): StartDestination =
            if (raw.equals("home", ignoreCase = true)) HOME else CAMERA
    }
}

enum class PhotoQualityPreset(
    val key: String,
    val maxDimension: Int,
    val webpQuality: Int,
    @StringRes val labelRes: Int
) {
    COMPACT("compact", 960, 68, R.string.settings_quality_compact),
    BALANCED("balanced", 1280, 78, R.string.settings_quality_balanced),
    HIGH("high", 1600, 86, R.string.settings_quality_high);

    companion object {
        fun fromKey(raw: String?): PhotoQualityPreset = when (raw?.trim()?.lowercase()) {
            "compact" -> COMPACT
            "high" -> HIGH
            else -> BALANCED
        }
    }
}

@Immutable
data class AppSettings(
    val language: AppLanguage = AppLanguage.SYSTEM,
    val startDestination: StartDestination = StartDestination.CAMERA,
    val hapticsEnabled: Boolean = true,
    val photoQuality: PhotoQualityPreset = PhotoQualityPreset.BALANCED,
    val defaultSnoozeMinutes: Int = DEFAULT_SNOOZE_MINUTES
) {
    companion object {
        const val DEFAULT_SNOOZE_MINUTES = 10
        val SNOOZE_PRESETS = listOf(10, 30, 60)
    }
}

/**
 * Stores lightweight user preferences for language, start destination, haptics,
 * photo compression quality, and default reminder snooze duration.
 */
class AppSettingsRepository(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settingsFlow = MutableStateFlow(readSnapshot())
    val settingsFlow: StateFlow<AppSettings> = _settingsFlow.asStateFlow()

    fun currentSettings(): AppSettings = _settingsFlow.value

    fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE_TAG, language.tag).apply()
        refresh()
    }

    fun setStartDestination(destination: StartDestination) {
        prefs.edit().putString(KEY_START_DEST, destination.key).apply()
        refresh()
    }

    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply()
        refresh()
    }

    fun setPhotoQuality(preset: PhotoQualityPreset) {
        prefs.edit().putString(KEY_PHOTO_QUALITY, preset.key).apply()
        refresh()
    }

    fun setDefaultSnoozeMinutes(minutes: Int) {
        val normalized = normalizeSnoozeMinutes(minutes)
        prefs.edit().putInt(KEY_DEFAULT_SNOOZE_MIN, normalized).apply()
        refresh()
    }

    private fun refresh() {
        _settingsFlow.value = readSnapshot()
    }

    private fun readSnapshot(): AppSettings = AppSettings(
        language = AppLanguage.fromTag(prefs.getString(KEY_LANGUAGE_TAG, "")),
        startDestination = StartDestination.fromKey(prefs.getString(KEY_START_DEST, StartDestination.CAMERA.key)),
        hapticsEnabled = prefs.getBoolean(KEY_HAPTICS_ENABLED, true),
        photoQuality = PhotoQualityPreset.fromKey(prefs.getString(KEY_PHOTO_QUALITY, PhotoQualityPreset.BALANCED.key)),
        defaultSnoozeMinutes = normalizeSnoozeMinutes(prefs.getInt(KEY_DEFAULT_SNOOZE_MIN, AppSettings.DEFAULT_SNOOZE_MINUTES))
    )

    companion object {
        const val PREFS_NAME = "snaptask_app_settings"
        const val KEY_LANGUAGE_TAG = "app_language_tag"
        private const val KEY_START_DEST = "start_destination"
        private const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        private const val KEY_PHOTO_QUALITY = "photo_quality"
        private const val KEY_DEFAULT_SNOOZE_MIN = "default_snooze_minutes"

        fun normalizeSnoozeMinutes(minutes: Int): Int = when (minutes) {
            10, 30, 60 -> minutes
            else -> AppSettings.DEFAULT_SNOOZE_MINUTES
        }

        fun readLanguageTag(context: Context): String {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return prefs.getString(KEY_LANGUAGE_TAG, "") ?: ""
        }

        fun readPhotoQuality(context: Context): PhotoQualityPreset {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return PhotoQualityPreset.fromKey(prefs.getString(KEY_PHOTO_QUALITY, PhotoQualityPreset.BALANCED.key))
        }

        fun readDefaultSnoozeMinutes(context: Context): Int {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return normalizeSnoozeMinutes(prefs.getInt(KEY_DEFAULT_SNOOZE_MIN, AppSettings.DEFAULT_SNOOZE_MINUTES))
        }
    }
}
