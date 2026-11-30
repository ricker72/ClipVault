package com.tiktokdownloader.app

import com.tiktokdownloader.app.data.YOUTUBE_SITE_HOST
import com.tiktokdownloader.app.data.isVerificationError
import com.tiktokdownloader.app.data.parseFacebookHtml
import com.tiktokdownloader.app.data.parseResolveResponse
import com.tiktokdownloader.app.data.parseStatusResponse
import com.tiktokdownloader.app.data.resolveFinalUrl
import com.tiktokdownloader.app.data.trustedUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ResolverParsingTest {

    @Test
    fun resolveLeeProveedorRaizFormatosYDlDelSitio() {
        val video = TestUrls.youtube("v/1080.mp4")
        val audio = TestUrls.youtube("a/128.mp3")
        val json = """
            {
              "ok": true,
              "demo": false,
              "title": "Demo",
              "duration": "3:20",
              "thumbnail": "${TestUrls.youtubePoster}",
              "video": [
                {"kind":"video","label":"1080p","ext":"MP4","size":"80.91 MB",
                 "id":"IR8OOW9T3bAdt5Df","url":"$video","dl":"/download?f=1080"}
              ],
              "audio": [
                {"kind":"audio","label":"MP3","ext":"","size":"3.45 MB",
                 "id":"rVbNz2DH3itALDpw","url":"$audio"}
              ],
              "provider": "youtube",
              "vkey": "youtube:abc"
            }
        """.trimIndent()

        val result = parseResolveResponse(json)

        assertTrue(result.ok)
        assertEquals("Demo", result.title)
        assertEquals("3:20", result.duration)
        assertEquals(TestUrls.youtubePoster, result.thumbnail)
        assertEquals("youtube", result.provider)
        assertEquals("youtube:abc", result.vkey)
        assertEquals(2, result.formats.size)

        val format = result.formats.first()
        assertEquals("video", format.kind)
        assertEquals("1080p", format.label)
        assertEquals("MP4", format.ext)
        assertEquals("80.91 MB", format.size)
        assertEquals("IR8OOW9T3bAdt5Df", format.id)
        assertEquals("youtube", format.provider)
        assertEquals("youtube:abc", format.vkey)
        assertEquals(video, format.url)
        assertEquals("/download?f=1080", format.dl)
        assertEquals(video, resolveFinalUrl(format.url))
        assertEquals(trustedUrl(YOUTUBE_SITE_HOST, "/download?f=1080"), resolveFinalUrl(format.dl))
    }

    @Test
    fun resolveDetectaLaRespuestaDeVerificacionDelSitio() {
        val json = """
            {"ok":false,"info":"<span class=\"error\">Captcha required</span>","code":"CAPTCHA_REQUIRED"}
        """.trimIndent()

        val result = parseResolveResponse(json)

        assertFalse(result.ok)
        assertTrue(isVerificationError(result.error))
        assertTrue(result.error.contains("Captcha required"))
        assertEquals(0, result.formats.size)
    }

    @Test
    fun statusLeeElEnlaceFinalYOtrosEstados() {
        val final = TestUrls.youtube("final.mp4")
        val done = parseStatusResponse(
            """{"ok":true,"state":"done","percent":100,"url":"$final","dl":"/dl/final"}"""
        )

        assertTrue(done.ok)
        assertEquals("done", done.state)
        assertEquals(100, done.percent)
        assertEquals(final, done.directUrl)
        assertEquals("/dl/final", done.downloadUrl)

        val preparing = parseStatusResponse("""{"ok":true,"state":"working","percent":42}""")
        assertEquals("working", preparing.state)
        assertEquals(42, preparing.percent)
        assertTrue(preparing.downloadUrl.isBlank())

        val expired = parseStatusResponse("""{"ok":false,"error":"expired"}""")
        assertFalse(expired.ok)
        assertEquals("expired", expired.error)
    }

    @Test
    fun resolveFinalUrlSoloAceptaHttpsPermitidoORutasPropiasDelSitio() {
        assertEquals(TestUrls.youtube("v/1.mp4"), resolveFinalUrl(TestUrls.youtube("v/1.mp4")))

        assertThrows(IOException::class.java) { resolveFinalUrl(TestUrls.forbidden("v.mp4")) }
        assertThrows(IOException::class.java) { resolveFinalUrl("//${TestUrls.forbiddenHost}/v.mp4") }
        assertThrows(IOException::class.java) { resolveFinalUrl("vista/relativa.mp4") }
        assertThrows(IOException::class.java) { resolveFinalUrl("") }
    }

    @Test
    fun facebookLeeEnlacesConCualquierOrdenDeAtributos() {
        val low = TestUrls.snap("download?token=low")
        val high = TestUrls.snap("download?token=high")
        val html = """
            <div class="content"><h3>Mi <b>video</b></h3><p>2:15</p></div>
            <a href="$low" title="Download 360p">SD</a>
            <a title="Download 720p" href="$high">HD</a>
            <a href="${TestUrls.forbidden("video.mp4")}" title="Download 1080p">X</a>
            <img src="${TestUrls.fbImage("v/t1.jpg")}">
        """.trimIndent()

        val media = parseFacebookHtml(html)

        assertEquals(high, media.videoUrl)
        assertEquals(low, media.previewUrl)
        assertEquals(TestUrls.fbImage("v/t1.jpg"), media.posterUrl)
        assertEquals("Mi video", media.title)
        assertEquals("2:15", media.duration)
    }

    @Test
    fun facebookSinEnlaceDirectoNoDevuelveVideo() {
        val html = """<div class="content"><h3>Sin enlace</h3></div>"""
        val media = parseFacebookHtml(html)

        assertFalse(media.hasVideo)
        assertNull(media.posterUrl)
        assertTrue(media.title == "Sin enlace")
    }
}
