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

/** Configuracion visual de la app. AMOLED solo aplica cuando el tema efectivo es oscuro. */
@Immutable
internal data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoled: Boolean = false
) {
    fun usesAmoled(systemDark: Boolean): Boolean = amoled && themeMode.isDark(systemDark)
}

internal fun parseThemeMode(raw: String?): ThemeMode =
    ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
