package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.MediaSessionCookies
import io.github.ricker72.clipvault.data.mediaRequestHeaders
import io.github.ricker72.clipvault.data.setCookiePair
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class MediaSessionCookiesTest {

    @Before
    fun setUp() {
        MediaSessionCookies.clear()
    }

    @After
    fun tearDown() {
        MediaSessionCookies.clear()
    }

    @Test
    fun `extrae el par nombre valor de Set-Cookie`() {
        assertEquals(
            "tt_chain_token" to "abc==",
            setCookiePair("tt_chain_token=abc==; path=/; domain=.tiktok.com; secure")
        )
        assertNull(setCookiePair("sin-signo-igual"))
        assertNull(setCookiePair("=valor"))
    }

    @Test
    fun `envia la cookie de TikTok a los hosts web de TikTok`() {
        MediaSessionCookies.rememberTikTok(
            listOf(
                "tt_csrf_token=csrf; path=/; domain=.tiktok.com; secure",
                "tt_chain_token=chain; path=/; domain=.tiktok.com; secure",
                "ttwid=wid; Path=/; Domain=.tiktok.com"
            )
        )

        val headers = mediaRequestHeaders(
            "https://v16-webapp-prime.tiktok.com/video/tos/test/?a=1988"
        )

        assertEquals("tt_chain_token=chain; ttwid=wid", headers["Cookie"])
        assertEquals("https://www.tiktok.com/", headers["Referer"])
        assertFalse(headers.containsKey("Cookie").not())
    }

    @Test
    fun `no envia la cookie de TikTok a otros CDN`() {
        MediaSessionCookies.rememberTikTok(
            listOf("tt_chain_token=chain; path=/; domain=.tiktok.com; secure")
        )

        val headers = mediaRequestHeaders("https://tikcdn.io/ssstik/video.mp4?st=abc&e=1")

        assertNull(headers["Cookie"])
    }

    @Test
    fun `ignora cookies que no pertenecen al flujo multimedia de TikTok`() {
        MediaSessionCookies.rememberTikTok(
            listOf(
                "sessionid=privada; path=/; domain=.tiktok.com; secure",
                "tt_chain_token=chain; path=/; domain=.tiktok.com; secure"
            )
        )

        assertEquals(
            "tt_chain_token=chain",
            mediaRequestHeaders("https://www.tiktok.com/").get("Cookie")
        )
    }
}
