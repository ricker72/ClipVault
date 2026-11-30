package com.tiktokdownloader.app

import com.tiktokdownloader.app.data.parseFacebookHtml
import com.tiktokdownloader.app.data.parseYouTubeResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResolverParsingTest {

    @Test
    fun youtubeDescartaFormatosRelativosYEligeLaMejorCalidad() {
        val hd = TestUrls.youtube("v/1080.mp4")
        val sd = TestUrls.youtube("v/720.mp4")
        val audio = TestUrls.youtube("a/128.mp3")
        val json = """
            {
              "meta": {"title": "Demo", "duration": "3:20"},
              "thumb": "${TestUrls.youtubePoster}",
              "url": [
                {"url": "$sd", "ext": "mp4", "qualityNumber": 720},
                {"url": "$hd", "ext": "mp4", "qualityNumber": 1080},
                {"url": "$audio", "ext": "mp3", "qualityNumber": 128},
                {"url": "/video/relativo.mp4", "ext": "mp4"},
                {"url": "${TestUrls.forbidden("video.mp4")}", "ext": "mp4"},
                {"url": "${TestUrls.youtube("x")}#local-converter", "ext": "mp4"}
              ]
            }
        """.trimIndent()

        val media = parseYouTubeResponse(json)

        assertEquals(hd, media.videoUrl)
        assertEquals(sd, media.previewUrl)
        assertEquals(audio, media.mp3Url)
        assertEquals(TestUrls.youtubePoster, media.posterUrl)
        assertEquals("Demo", media.title)
        assertFalse(media.videoUrl.orEmpty().contains(TestUrls.forbiddenHost))
    }

    @Test
    fun youtubeSinFormatosUtilesNoDevuelveMedios() {
        val json = """{"url":[{"url":"/solo/relativo.mp4","ext":"mp4"}]}"""
        val media = parseYouTubeResponse(json)

        assertFalse(media.hasVideo)
        assertFalse(media.hasAudio)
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
