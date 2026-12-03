package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.ANDROID_PROFILE
import io.github.ricker72.clipvault.data.HTTPS_PREFIX
import io.github.ricker72.clipvault.data.LocalizedException
import io.github.ricker72.clipvault.data.innertubePlayerBody
import io.github.ricker72.clipvault.data.parseFacebookHtml
import io.github.ricker72.clipvault.data.parseInnertubePlayer
import io.github.ricker72.clipvault.data.resolveInnertubeUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ResolverParsingTest {

    @Test
    fun playerLeeTituloDuracionYFormatosProgresivosYAdaptativos() {
        val progressive = TestUrls.googleVideo("v/360.mp4")
        val audio = TestUrls.googleVideo("a/140.m4a")
        val json = """
            {
              "playabilityStatus": {"status": "OK", "reason": ""},
              "videoDetails": {"title": "Demo", "lengthSeconds": "213"},
              "streamingData": {
                "formats": [
                  {"itag":18,"url":"$progressive",
                   "mimeType":"video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"",
                   "qualityLabel":"360p","width":640,"height":360,
                   "contentLength":"1000","audioBitrate":128}
                ],
                "adaptiveFormats": [
                  {"itag":140,"url":"$audio",
                   "mimeType":"audio/mp4; codecs=\"mp4a.40.2\"",
                   "audioBitrate":128,"audioQuality":"AUDIO_QUALITY_MEDIUM"}
                ]
              }
            }
        """.trimIndent()

        val result = parseInnertubePlayer(json)

        assertEquals("Demo", result.title)
        assertEquals(213L, result.durationSeconds)
        assertEquals(2, result.formats.size)
        assertEquals(18, result.formats.first().itag)
        assertEquals(360, result.formats.first().height)
        assertTrue(result.formats.first().progressive)
        assertEquals(140, result.formats[1].itag)
        assertFalse(result.formats[1].progressive)
        assertEquals(128, result.formats[1].audioBitrate)
    }

    @Test
    fun unFormatoCifradoSeRechazaConMensajeExplicito() {
        val json = """
            {
              "playabilityStatus": {"status": "OK"},
              "videoDetails": {"title": "Demo", "lengthSeconds": "213"},
              "streamingData": {
                "formats": [
                  {"itag":18,"signatureCipher":"s=abc&sp=sig&url=${TestUrls.googleVideo("v/360.mp4")}",
                   "mimeType":"video/mp4","height":360}
                ]
              }
            }
        """.trimIndent()

        val error = assertThrows(IOException::class.java) { parseInnertubePlayer(json) }

        assertTrue(error is LocalizedException)
        assertEquals(R.string.error_youtube_encrypted, (error as LocalizedException).messageRes)
    }

    @Test
    fun decodificaEscapesEnLaUrlDelFormato() {
        val expected = TestUrls.googleVideo("v/1.mp4?a=1&b=2")
        val escaped = expected.replace("/", "\\/").replace("&", "\\u0026")
        val json = """
            {
              "playabilityStatus": {"status": "OK"},
              "videoDetails": {"title": "Demo", "lengthSeconds": "213"},
              "streamingData": {
                "formats": [
                  {"itag":18,"url":"$escaped",
                   "mimeType":"video/mp4","height":360}
                ]
              }
            }
        """.trimIndent()

        val result = parseInnertubePlayer(json)

        assertEquals(expected, result.formats.first().url)
    }

    @Test
    fun sinStreamingDataFallaConUnMensajeClaro() {
        val json = """
            {"playabilityStatus":{"status":"OK"},"videoDetails":{"title":"Demo","lengthSeconds":"213"}}
        """.trimIndent()

        val error = assertThrows(IOException::class.java) { parseInnertubePlayer(json) }

        assertTrue(error is LocalizedException)
        assertEquals(R.string.error_youtube_no_formats, (error as LocalizedException).messageRes)
    }

    @Test
    fun resolveInnertubeUrlSoloAceptaHttpsEnHostsPermitidos() {
        val allowed = TestUrls.googleVideo("v/1.mp4")

        assertEquals(allowed, resolveInnertubeUrl(allowed))
        assertEquals(TestUrls.googleVideo("v/2.mp4"), resolveInnertubeUrl("  ${TestUrls.googleVideo("v/2.mp4")}  "))

        assertThrows(IOException::class.java) { resolveInnertubeUrl(TestUrls.forbidden("v.mp4")) }
        assertThrows(IOException::class.java) { resolveInnertubeUrl("//${TestUrls.forbiddenHost}/v.mp4") }
        assertThrows(IOException::class.java) { resolveInnertubeUrl("vista/relativa.mp4") }
        assertThrows(IOException::class.java) { resolveInnertubeUrl("") }
        assertThrows(IOException::class.java) {
            resolveInnertubeUrl(allowed.replace(HTTPS_PREFIX, "http://"))
        }
    }

    @Test
    fun usaAverageBitrateCuandoElFormatoNoTraeAudioBitrate() {
        fun escaped(url: String) = url.replace("/", "\\/").replace("&", "\\u0026")
        val low = TestUrls.googleVideo("a/139.m4a")
        val high = TestUrls.googleVideo("a/140.m4a")
        val json = """
            {
              "playabilityStatus": {"status": "OK"},
              "videoDetails": {"title": "Demo", "lengthSeconds": "213"},
              "streamingData": {"adaptiveFormats": [
                {"itag":139,"url":"${escaped(low)}","mimeType":"audio/mp4","averageBitrate":48813},
                {"itag":140,"url":"${escaped(high)}","mimeType":"audio/mp4","averageBitrate":129502}
              ]}
            }
        """.trimIndent()

        val result = parseInnertubePlayer(json)

        assertEquals(48_813, result.formats.first { it.itag == 139 }.audioBitrate)
        assertEquals(129_502, result.formats.first { it.itag == 140 }.audioBitrate)
    }

    @Test
    fun innertubePlayerBodyNoIncluyeUrlsNiCredencialesDelDispositivo() {
        val body = innertubePlayerBody(TestUrls.youtubeId, ANDROID_PROFILE)

        assertFalse(body.contains("http"))
        assertFalse(body.contains("Cookie"))
        assertFalse(body.contains("X-Goog"))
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
        assertEquals(listOf("720p", "360p"), media.videoQualities.map { it.label })
        assertEquals(high, media.videoQualities.first { it.label == "720p" }.videoUrl)
        assertEquals(low, media.videoQualities.first { it.label == "360p" }.videoUrl)
    }

    @Test
    fun facebookCalidadDuplicadaDevuelveUnaFilaPorResolucion() {
        val high = TestUrls.snap("download?token=high")
        val highDup = TestUrls.snap("download?token=high-dup")
        val html = """
            <a href="$high" title="Download 720p">HD</a>
            <a href="$highDup" title="Download 720p">HD copia</a>
        """.trimIndent()

        val media = parseFacebookHtml(html)

        assertEquals(1, media.videoQualities.size)
        assertEquals("720p", media.videoQualities.first().label)
        assertEquals(high, media.videoQualities.first().videoUrl)
        assertEquals(high, media.videoUrl)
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
