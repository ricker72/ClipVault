package com.tiktokdownloader.app

import com.tiktokdownloader.app.data.SignedRequestBridge
import com.tiktokdownloader.app.data.YOUTUBE_SITE_HOST
import com.tiktokdownloader.app.data.VerificationRequiredException
import com.tiktokdownloader.app.data.YouTubeResolver
import com.tiktokdownloader.app.data.YouTubeSession
import com.tiktokdownloader.app.data.trustedUrl
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

class YouTubeResolverTest {

    private val session = YouTubeSession(TestUrls.sessionToken, "sid=abc", "Mozilla/5.0 Android")

    private class FakeBridge(private val session: YouTubeSession) : SignedRequestBridge {
        override suspend fun session(): YouTubeSession = session
    }

    private fun resolveJson(
        hdUrl: String = "",
        sdUrl: String = "",
        audioUrl: String = ""
    ): String = buildString {
        append('{')
        append("\"ok\":true,\"title\":\"Demo\",\"duration\":\"3:33\",")
        append("\"thumbnail\":\"${TestUrls.youtubePoster}\",")
        append("\"provider\":\"youtube\",\"vkey\":\"youtube:abc\",")
        append("\"video\":[")
        append("{\"kind\":\"video\",\"label\":\"1080p\",\"ext\":\"MP4\",\"id\":\"hd\"")
        if (hdUrl.isNotBlank()) append(",\"url\":\"$hdUrl\",\"dl\":\"/dl/hd\"")
        append('}')
        append(",{\"kind\":\"video\",\"label\":\"360p\",\"ext\":\"MP4\",\"id\":\"sd\"")
        if (sdUrl.isNotBlank()) append(",\"url\":\"$sdUrl\"")
        append('}')
        append("],\"audio\":[")
        append("{\"kind\":\"audio\",\"label\":\"MP3\",\"ext\":\"\",\"id\":\"mp3\"")
        if (audioUrl.isNotBlank()) append(",\"url\":\"$audioUrl\"")
        append('}')
        append("]}")
    }

    @Test
    fun eligeLaMejorCalidadParaVideoYAudioSinLlamarAStatus() = runBlocking {
        val hd = TestUrls.youtube("v/1080.mp4")
        val sd = TestUrls.youtube("v/360.mp4")
        val audio = TestUrls.youtube("a/128.mp3")
        val statusCalls = AtomicInteger()

        val resolver = YouTubeResolver(
            bridge = FakeBridge(session),
            resolveCall = { _, _, _ -> resolveJson(hd, sd, audio) },
            statusCall = { _, _ ->
                statusCalls.incrementAndGet()
                """{"ok":true,"state":"done","url":"$hd"}"""
            }
        )

        val media = resolver.resolve(TestUrls.youtubeWatch)

        assertEquals(trustedUrl(YOUTUBE_SITE_HOST, "/dl/hd"), media.videoUrl)
        assertEquals(sd, media.previewUrl)
        assertEquals(audio, media.mp3Url)
        assertEquals(TestUrls.youtubePoster, media.posterUrl)
        assertEquals("Demo", media.title)
        assertEquals("3:33", media.duration)
        assertEquals(0, statusCalls.get())
    }

    @Test
    fun preparaFormatosDiferidosYRenuevaLaSesionSiElEnlaceCaduca() = runBlocking {
        val refreshes = AtomicInteger()
        val statusCalls = AtomicInteger()
        val finalUrl = TestUrls.youtube("v/final.mp4")

        val resolver = YouTubeResolver(
            bridge = FakeBridge(session),
            resolveCall = { _, _, fresh ->
                if (fresh) refreshes.incrementAndGet()
                resolveJson()
            },
            statusCall = { _, _ ->
                if (statusCalls.incrementAndGet() == 1) {
                    """{"ok":false,"error":"expired"}"""
                } else {
                    """{"ok":true,"state":"done","percent":100,"url":"$finalUrl"}"""
                }
            }
        )

        val media = resolver.resolve(TestUrls.youtubeWatch)

        assertEquals(finalUrl, media.videoUrl)
        assertEquals(1, refreshes.get())
        assertEquals(4, statusCalls.get())
    }

    @Test
    fun elCaptchaDelSitioSeTraduceEnVerificacionVisible() {
        val resolver = YouTubeResolver(
            bridge = FakeBridge(session),
            resolveCall = { _, _, _ ->
                """{"ok":false,"info":"<span class=\"error\">Captcha required</span>","code":"CAPTCHA_REQUIRED"}"""
            },
            statusCall = { _, _ -> """{"ok":true}""" }
        )

        assertThrows(VerificationRequiredException::class.java) {
            runBlocking { resolver.resolve(TestUrls.youtubeWatch) }
        }
    }

    @Test
    fun rechazaUnEnlaceFinalFueraDeLaListaBlanca() {
        val resolver = YouTubeResolver(
            bridge = FakeBridge(session),
            resolveCall = { _, _, _ -> resolveJson() },
            statusCall = { _, _ ->
                """{"ok":true,"state":"done","url":"${TestUrls.forbidden("v.mp4")}"}"""
            }
        )

        val error = assertThrows(IOException::class.java) {
            runBlocking { resolver.resolve(TestUrls.youtubeWatch) }
        }
        assertTrue(error.message.orEmpty().contains("host permitido"))
    }
}
