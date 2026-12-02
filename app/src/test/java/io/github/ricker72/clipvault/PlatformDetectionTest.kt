package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.detectPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlatformDetectionTest {

    @Test
    fun detectaCadaPlataforma() {
        assertEquals(Platform.TIKTOK, detectPlatform(TestUrls.tiktokPost))
        assertEquals(Platform.YOUTUBE, detectPlatform(TestUrls.youtubeWatch))
        assertEquals(Platform.YOUTUBE, detectPlatform(TestUrls.youtubeShort))
        assertEquals(Platform.FACEBOOK, detectPlatform(TestUrls.facebookWatch))
        assertEquals(Platform.FACEBOOK, detectPlatform(TestUrls.fbWatch))
    }

    @Test
    fun rechazaTextoHttpCredencialesYHostsDesconocidos() {
        assertNull(detectPlatform(""))
        assertNull(detectPlatform("https://example.com/video"))
        assertNull(detectPlatform(TestUrls.youtubeWatch.replace("https://", "http://")))
        assertNull(detectPlatform(TestUrls.youtubeWatch.replace("https://", "https://user:pass@")))
    }
}
