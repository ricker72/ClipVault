package io.github.ricker72.clipvault.ui.share

import io.github.ricker72.clipvault.data.AppSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareAutoCompressPrefTest {

    @Test
    fun inicializaAutoCompressEnabledDesdeSettings() {
        val settings = AppSettings(shareSheetAutoCompressDefault = true)
        assertTrue(settings.shareSheetAutoCompressDefault)
    }

    @Test
    fun inicializaAutoCompressEnabledFalsoPorDefecto() {
        val settings = AppSettings()
        assertFalse(settings.shareSheetAutoCompressDefault)
    }

    @Test
    fun toggleAutoCompressCambiaEstado() {
        val settings = AppSettings(shareSheetAutoCompressDefault = false)
        assertFalse(settings.shareSheetAutoCompressDefault)

        // Simular toggle
        val settings2 = settings.copy(shareSheetAutoCompressDefault = true)
        assertTrue(settings2.shareSheetAutoCompressDefault)

        val settings3 = settings2.copy(shareSheetAutoCompressDefault = false)
        assertFalse(settings3.shareSheetAutoCompressDefault)
    }
}
