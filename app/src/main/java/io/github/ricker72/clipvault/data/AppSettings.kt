package io.github.ricker72.clipvault.data

import androidx.compose.runtime.Immutable

/** Preferencia de tema persistida por la app. */
internal enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
    }
}

/** Política del respaldo de yt-dlp para TikTok y Facebook. */
internal enum class ExternalFallbackPolicy {
    ASK,
    ALLOW,
    DENY
}

/** Configuracion visual y de idioma de la app. */
@Immutable
internal data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoled: Boolean = false,
    val externalFallback: ExternalFallbackPolicy = ExternalFallbackPolicy.ASK,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val shareSheetDefaultFormat: String = "ask",
    val shareSheetAutoDownload: Boolean = false,
    val shareSheetAutoCompressDefault: Boolean = false
) {
    fun usesAmoled(systemDark: Boolean): Boolean = amoled && themeMode.isDark(systemDark)
}

internal fun parseThemeMode(raw: String?): ThemeMode =
    ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM

internal fun parseExternalFallbackPolicy(raw: String?): ExternalFallbackPolicy =
    ExternalFallbackPolicy.entries.firstOrNull { it.name == raw } ?: ExternalFallbackPolicy.ASK
