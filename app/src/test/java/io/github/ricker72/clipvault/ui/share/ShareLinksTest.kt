package io.github.ricker72.clipvault.ui.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import io.github.ricker72.clipvault.ui.share.extractShareLink

class ShareLinksTest {

    @Test
    fun extractsTikTokUrlFromPlainText() {
        assertEquals(
            "https://www.tiktok.com/@a/video/123?is_from_webapp=1",
            extractShareLink("mira esto https://www.tiktok.com/@a/video/123?is_from_webapp=1")
        )
    }

    @Test
    fun extractsYouTubeShortUrl() {
        assertEquals("https://youtu.be/abc123", extractShareLink("https://youtu.be/abc123"))
    }

    @Test
    fun returnsNullWhenNoUrl() {
        assertNull(extractShareLink("no hay enlace"))
    }

    @Test
    fun keepsValidUrlWithTrailingPunctuation() {
        assertEquals("https://youtu.be/abc123", extractShareLink("https://youtu.be/abc123."))
    }
}
