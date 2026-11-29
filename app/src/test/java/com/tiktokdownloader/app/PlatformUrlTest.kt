package com.tiktokdownloader.app

import com.tiktokdownloader.app.data.Platform
import com.tiktokdownloader.app.data.extractSingleUrl
import com.tiktokdownloader.app.data.extractTikTokUrl
import com.tiktokdownloader.app.data.extractUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlatformUrlTest {

    @Test
    fun youtubeAceptaSusDominiosYRechazaLosDemas() {
        assertEquals(
            "https://www.youtube.com/watch?v=abc",
            Platform.YOUTUBE.extractUrl("Mira https://www.youtube.com/watch?v=abc")
        )
        assertEquals(
            "https://youtu.be/abc",
            Platform.YOUTUBE.extractUrl("https://youtu.be/abc")
        )
        assertNull(Platform.YOUTUBE.extractUrl("https://www.facebook.com/watch/?v=1"))
    }

    @Test
    fun facebookAceptaSusDominiosYRechazaLosDemas() {
        assertEquals(
            "https://fb.watch/abc/",
            Platform.FACEBOOK.extractUrl("https://fb.watch/abc/")
        )
        assertEquals(
            "https://m.facebook.com/watch/?v=1",
            Platform.FACEBOOK.extractUrl("https://m.facebook.com/watch/?v=1")
        )
        assertNull(Platform.FACEBOOK.extractUrl("https://youtu.be/abc"))
    }

    @Test
    fun nuncaAceptaEnlacesHttp() {
        assertNull(extractSingleUrl("http://www.youtube.com/watch?v=abc"))
        assertNull(Platform.YOUTUBE.extractUrl("http://www.youtube.com/watch?v=abc"))
        assertNull(Platform.FACEBOOK.extractUrl("http://facebook.com/watch/?v=1"))
    }

    @Test
    fun tiktokMantieneSuExtraccion() {
        assertEquals(
            "https://www.tiktok.com/@user/video/123",
            extractTikTokUrl("ver https://www.tiktok.com/@user/video/123")
        )
        assertNull(extractTikTokUrl("https://www.youtube.com/watch?v=abc"))
    }
}
