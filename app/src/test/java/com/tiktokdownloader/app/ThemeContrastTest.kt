package com.tiktokdownloader.app

import com.tiktokdownloader.app.ui.theme.Contrast
import com.tiktokdownloader.app.ui.theme.Palette
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bloquea la paleta: si un color baja de contraste, la build falla antes de
 * llegar a un dispositivo. Umbrales WCAG 2.1 (AA): 4.5:1 texto normal.
 */
class ThemeContrastTest {

    private fun assertContrast(
        name: String,
        foreground: Long,
        background: Long,
        minimum: Double = 4.5
    ) {
        val ratio = Contrast.ratio(foreground, background)
        assertTrue("$name tiene contraste ${"%.2f".format(ratio)}:1 (< $minimum:1)", ratio >= minimum)
    }

    @Test
    fun textoOscuroEsLegibleSobreTodasLasSuperficies() {
        assertContrast("primario/ink", Palette.TEXT_PRIMARY, Palette.INK)
        assertContrast("primario/surface1", Palette.TEXT_PRIMARY, Palette.SURFACE_1)
        assertContrast("primario/surface2", Palette.TEXT_PRIMARY, Palette.SURFACE_2)
        assertContrast("secundario/ink", Palette.TEXT_SECONDARY, Palette.INK)
        assertContrast("secundario/surface1", Palette.TEXT_SECONDARY, Palette.SURFACE_1)
        assertContrast("secundario/surface2", Palette.TEXT_SECONDARY, Palette.SURFACE_2)
        assertContrast("primario/amoled", Palette.TEXT_PRIMARY, Palette.INK_AMOLED)
        assertContrast("secundario/amoled", Palette.TEXT_SECONDARY, Palette.INK_AMOLED)
    }

    @Test
    fun acentoYAccionSonLegibles() {
        assertContrast("blanco/accion", 0xFFFFFFFF, Palette.PRIMARY_ACTION)
        assertContrast("acento/ink", Palette.ACCENT, Palette.INK, minimum = 3.0)
        assertContrast("exito/ink", Palette.SUCCESS, Palette.INK, minimum = 3.0)
        assertContrast("aviso/ink", Palette.WARNING, Palette.INK, minimum = 3.0)
        assertContrast("error/ink", Palette.ERROR, Palette.INK, minimum = 3.0)
    }

    @Test
    fun temaClaroMantieneElContraste() {
        assertContrast("texto/fondo", Palette.LIGHT_TEXT, Palette.LIGHT_BACKGROUND)
        assertContrast("texto/superficie", Palette.LIGHT_TEXT, Palette.LIGHT_SURFACE)
        assertContrast("texto/superficie2", Palette.LIGHT_TEXT, Palette.LIGHT_SURFACE_2)
        assertContrast("secundario/fondo", Palette.LIGHT_TEXT_SECONDARY, Palette.LIGHT_BACKGROUND)
        assertContrast("secundario/superficie", Palette.LIGHT_TEXT_SECONDARY, Palette.LIGHT_SURFACE)
        assertContrast("blanco/accion", 0xFFFFFFFF, Palette.PRIMARY_ACTION)
    }
}
