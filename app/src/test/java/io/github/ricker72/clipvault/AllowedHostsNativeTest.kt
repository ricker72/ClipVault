package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.AllowedHosts
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.decodeObfuscated
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class AllowedHostsNativeTest {

    @Test
    fun elNombreDePlataformaSeResuelveSinAceptarDesconocidos() {
        assertEquals(Platform.TIKTOK, Platform.fromOrNull("TIKTOK"))
        assertEquals(Platform.FACEBOOK, Platform.fromOrNull("facebook"))
        assertNull(Platform.fromOrNull(null))
        assertNull(Platform.fromOrNull("VIMEO"))
    }

    @Test
    fun laListaBlancaSeSeleccionaPorPlataforma() {
        assertEquals(
            AllowedHosts.forPlatform(Platform.TIKTOK),
            AllowedHosts.allowedHostsFor("TIKTOK")
        )
        assertEquals(
            AllowedHosts.forPlatform(Platform.FACEBOOK),
            AllowedHosts.allowedHostsFor("FACEBOOK")
        )
    }

    @Test
    fun unNombreDePlataformaDesconocidoNoTocaLaRed() {
        assertThrows(IOException::class.java) {
            AllowedHosts.allowedHostsFor("VIMEO")
        }
        assertThrows(IOException::class.java) {
            AllowedHosts.allowedHostsFor(null)
        }
    }

    @Test
    fun facebookAceptaSusDominiosPublicos() {
        val rules = AllowedHosts.forPlatform(Platform.FACEBOOK)

        assertTrue(AllowedHosts.isAllowed(TestUrls.facebookWwwWatch, rules))
        assertTrue(AllowedHosts.isAllowed(TestUrls.fbWatch, rules))
        assertTrue(
            AllowedHosts.isAllowed(
                "$HTTPS${decodeObfuscated("d2ViLmZhY2Vib29rLmNvbQ==")}/watch/?v=2",
                rules
            )
        )
        assertFalse(AllowedHosts.isAllowed(TestUrls.forbidden("video.mp4"), rules))
    }

    @Test
    fun tiktokAceptaLosCdnQueDevuelveSuPaginaPublica() {
        val rules = AllowedHosts.forPlatform(Platform.TIKTOK)
        val usCdn = decodeObfuscated("cDE2LnRpa3Rva2Nkbi11cy5jb20=")
        val tiktokv = decodeObfuscated("djE2LnRpa3Rva3YuY29t")

        assertTrue(AllowedHosts.isAllowed(TestUrls.cdn("video.mp4"), rules))
        assertTrue(AllowedHosts.isAllowed("$HTTPS$usCdn/video.mp4", rules))
        assertTrue(AllowedHosts.isAllowed("$HTTPS$tiktokv/video.mp4", rules))
        assertFalse(AllowedHosts.isAllowed(TestUrls.forbidden("video.mp4"), rules))
    }

    @Test
    fun tiktokAceptaLosCdnDeVideoPrimeraYWebapp() {
        val rules = AllowedHosts.forPlatform(Platform.TIKTOK)
        val prime = decodeObfuscated("djE2LXdlYmFwcC1wcmltZS50aWt0b2suY29t") // v16-webapp-prime.tiktok.com
        val webapp = decodeObfuscated("djE2LXdlYmFwcC50aWt0b2suY29t") // v16-webapp.tiktok.com

        assertTrue(AllowedHosts.isAllowed("$HTTPS$prime/video.mp4", rules))
        assertTrue(AllowedHosts.isAllowed("$HTTPS$webapp/video.mp4", rules))
        assertFalse(AllowedHosts.isAllowed(TestUrls.forbidden("video.mp4"), rules))
    }

    private companion object {
        val HTTPS: String = io.github.ricker72.clipvault.data.HTTPS_PREFIX
    }
}
