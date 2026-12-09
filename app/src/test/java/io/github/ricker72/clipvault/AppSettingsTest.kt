package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.AppSettings
import io.github.ricker72.clipvault.data.ExternalFallbackPolicy
import io.github.ricker72.clipvault.data.ThemeMode
import io.github.ricker72.clipvault.data.parseExternalFallbackPolicy
import io.github.ricker72.clipvault.data.parseThemeMode
import io.github.ricker72.clipvault.ui.theme.AmoledAppColors
import io.github.ricker72.clipvault.ui.theme.DarkAppColors
import io.github.ricker72.clipvault.ui.theme.LightAppColors
import io.github.ricker72.clipvault.ui.theme.appColorsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Resolucion pura de preferencias: modo, AMOLED, política de respaldo y paleta efectiva. */
class AppSettingsTest {

    @Test
    fun parseaModosConocidosYDescartaDesconocidos() {
        assertEquals(ThemeMode.SYSTEM, parseThemeMode("SYSTEM"))
        assertEquals(ThemeMode.LIGHT, parseThemeMode("LIGHT"))
        assertEquals(ThemeMode.DARK, parseThemeMode("DARK"))
        assertEquals(ThemeMode.SYSTEM, parseThemeMode(null))
        assertEquals(ThemeMode.SYSTEM, parseThemeMode(""))
        assertEquals(ThemeMode.SYSTEM, parseThemeMode("AMOLED"))
    }

    @Test
    fun elModoSistemaSigueAlDispositivo() {
        assertTrue(ThemeMode.SYSTEM.isDark(systemDark = true))
        assertFalse(ThemeMode.SYSTEM.isDark(systemDark = false))
    }

    @Test
    fun losModosManualesIgnoranAlDispositivo() {
        assertFalse(ThemeMode.LIGHT.isDark(systemDark = true))
        assertFalse(ThemeMode.LIGHT.isDark(systemDark = false))
        assertTrue(ThemeMode.DARK.isDark(systemDark = true))
        assertTrue(ThemeMode.DARK.isDark(systemDark = false))
    }

    @Test
    fun amoledSoloAplicaSobreTemaOscuro() {
        assertFalse(AppSettings(themeMode = ThemeMode.LIGHT, amoled = true).usesAmoled(systemDark = true))
        assertFalse(AppSettings(themeMode = ThemeMode.LIGHT, amoled = true).usesAmoled(systemDark = false))
        assertFalse(AppSettings(themeMode = ThemeMode.SYSTEM, amoled = true).usesAmoled(systemDark = false))
        assertTrue(AppSettings(themeMode = ThemeMode.SYSTEM, amoled = true).usesAmoled(systemDark = true))
        assertTrue(AppSettings(themeMode = ThemeMode.DARK, amoled = true).usesAmoled(systemDark = false))
        assertFalse(AppSettings(themeMode = ThemeMode.DARK, amoled = false).usesAmoled(systemDark = true))
    }

    @Test
    fun laPaletaClaraGanaSobreAmoled() {
        assertEquals(LightAppColors, appColorsFor(darkTheme = false, amoled = true))
        assertEquals(LightAppColors, appColorsFor(darkTheme = false, amoled = false))
    }

    @Test
    fun amoledSoloCambiaLaPaletaOscura() {
        assertEquals(AmoledAppColors, appColorsFor(darkTheme = true, amoled = true))
        assertEquals(DarkAppColors, appColorsFor(darkTheme = true, amoled = false))
    }

    @Test
    fun losValoresPorDefectoSonSistemaSinAmoled() {
        val defaults = AppSettings()

        assertEquals(ThemeMode.SYSTEM, defaults.themeMode)
        assertFalse(defaults.amoled)
        assertEquals(ExternalFallbackPolicy.ASK, defaults.externalFallback)
    }

    @Test
    fun parseaLaPoliticaDeRespaldoYDescartaDesconocidos() {
        assertEquals(ExternalFallbackPolicy.ASK, parseExternalFallbackPolicy("ASK"))
        assertEquals(ExternalFallbackPolicy.ALLOW, parseExternalFallbackPolicy("ALLOW"))
        assertEquals(ExternalFallbackPolicy.DENY, parseExternalFallbackPolicy("DENY"))
        assertEquals(ExternalFallbackPolicy.ASK, parseExternalFallbackPolicy(null))
        assertEquals(ExternalFallbackPolicy.ASK, parseExternalFallbackPolicy(""))
        assertEquals(ExternalFallbackPolicy.ASK, parseExternalFallbackPolicy("SIEMPRE"))
    }
}
