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

/** Política del método propio de respaldo para TikTok y Facebook. */
internal enum class NativeFallbackPolicy {
    ASK,
    ALLOW,
    DENY
}

/** Configuracion visual y de idioma de la app. */
@Immutable
internal data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoled: Boolean = false,
    val nativeFallback: NativeFallbackPolicy = NativeFallbackPolicy.ASK,
    val language: AppLanguage = AppLanguage.SYSTEM
) {
    fun usesAmoled(systemDark: Boolean): Boolean = amoled && themeMode.isDark(systemDark)
}

internal fun parseThemeMode(raw: String?): ThemeMode =
    ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM

internal fun parseNativeFallbackPolicy(raw: String?): NativeFallbackPolicy =
    NativeFallbackPolicy.entries.firstOrNull { it.name == raw } ?: NativeFallbackPolicy.ASK
