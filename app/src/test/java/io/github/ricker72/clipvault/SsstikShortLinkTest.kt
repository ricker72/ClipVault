package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.SsstikRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Pruebas de la normalización de enlaces cortos de TikTok (`vm.tiktok.com`, `m.tiktok.com/v/`). */
class SsstikShortLinkTest {

    @Test
    fun urlCanonicaDeVideoSeDevuelveSinCambios() {
        val canonical = "https://www.tiktok.com/@usuario/video/1234567890123456789"
        assertEquals(canonical, SsstikRepository.expandShortLink(canonical))
    }

    @Test
    fun urlCanonicaConParametrosSeDevuelveSinCambios() {
        val canonical = "https://www.tiktok.com/@usuario/video/1234567890123456789?is_copy_url=1"
        assertEquals(canonical, SsstikRepository.expandShortLink(canonical))
    }

    @Test
    fun hostProhibidoDevuelveNullSinRed() {
        assertNull(SsstikRepository.expandShortLink("https://evil.test/video/123456789"))
        assertNull(SsstikRepository.expandShortLink("https://www.tiktok.com.evil.test/video/123"))
    }

    @Test
    fun urlSinPatronDeVideoDevuelveNull() {
        assertNull(SsstikRepository.expandShortLink("https://www.tiktok.com/@usuario"))
        assertNull(SsstikRepository.expandShortLink("https://www.tiktok.com/"))
    }
}
