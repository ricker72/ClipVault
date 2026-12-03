package io.github.ricker72.clipvault.data

import android.content.Context

/** Persistencia de preferencias visuales en `SharedPreferences`. */
internal class SettingsStore(
    context: Context,
    prefsName: String = PREFS_NAME
) {

    private val prefs = context.applicationContext
        .getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    fun read(): AppSettings = AppSettings(
        themeMode = parseThemeMode(
            runCatching { prefs.getString(KEY_THEME_MODE, null) }.getOrNull()
        ),
        amoled = runCatching { prefs.getBoolean(KEY_AMOLED, false) }.getOrDefault(false),
        externalFallback = parseExternalFallbackPolicy(
            runCatching { prefs.getString(KEY_NATIVE_FALLBACK, null) }.getOrNull()
        ),
        language = AppLanguage.fromStored(
            runCatching { prefs.getString(KEY_LANGUAGE, null) }.getOrNull()
        )
    )

    fun write(settings: AppSettings) {
        prefs.edit()
            .putString(KEY_THEME_MODE, settings.themeMode.name)
            .putBoolean(KEY_AMOLED, settings.amoled)
            .putString(KEY_NATIVE_FALLBACK, settings.externalFallback.name)
            .putString(KEY_LANGUAGE, settings.language.name)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "app_settings"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_AMOLED = "amoled"
        const val KEY_NATIVE_FALLBACK = "native_fallback"
        const val KEY_LANGUAGE = "language"
    }
}
