package com.tiktokdownloader.app

import com.tiktokdownloader.app.data.HTTP_PREFIX
import com.tiktokdownloader.app.data.HTTPS_PREFIX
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
            TestUrls.youtubeWatch,
            Platform.YOUTUBE.extractUrl("Mira ${TestUrls.youtubeWatch}")
        )
        assertEquals(
            TestUrls.youtubeShort,
            Platform.YOUTUBE.extractUrl(TestUrls.youtubeShort)
        )
        assertNull(Platform.YOUTUBE.extractUrl(TestUrls.facebookWwwWatch))
    }

    @Test
    fun facebookAceptaSusDominiosYRechazaLosDemas() {
        assertEquals(
            TestUrls.fbWatch,
            Platform.FACEBOOK.extractUrl(TestUrls.fbWatch)
        )
        assertEquals(
            TestUrls.facebookWatch,
            Platform.FACEBOOK.extractUrl(TestUrls.facebookWatch)
        )
        assertNull(Platform.FACEBOOK.extractUrl(TestUrls.youtubeShort))
    }

    @Test
    fun nuncaAceptaEnlacesHttp() {
        val youtubeHttp = TestUrls.youtubeWatch.replace(HTTPS_PREFIX, HTTP_PREFIX)
        val facebookHttp = TestUrls.facebookRoot.replace(HTTPS_PREFIX, HTTP_PREFIX)

        assertNull(extractSingleUrl(youtubeHttp))
        assertNull(Platform.YOUTUBE.extractUrl(youtubeHttp))
        assertNull(Platform.FACEBOOK.extractUrl(facebookHttp))
    }

    @Test
    fun nuncaAceptaCredencialesEmbebidasEnLaUrl() {
        val withCredentials = TestUrls.youtubeWatch.replace(HTTPS_PREFIX, HTTPS_PREFIX + "user:pass@")

        assertNull(extractSingleUrl(withCredentials))
        assertNull(Platform.YOUTUBE.extractUrl(withCredentials))
    }

    @Test
    fun tiktokMantieneSuExtraccion() {
        assertEquals(
            TestUrls.tiktokPost,
            extractTikTokUrl("ver ${TestUrls.tiktokPost}")
        )
        assertNull(extractTikTokUrl(TestUrls.youtubeWatch))
    }
}
