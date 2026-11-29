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
        val json = """
            {
              "meta": {"title": "Demo", "duration": "3:20"},
              "thumb": "https://media.ssyoutube.com/poster.jpg",
              "url": [
                {"url": "https://du.sf-converter.com/v/720.mp4", "ext": "mp4", "qualityNumber": 720},
                {"url": "https://du.sf-converter.com/v/1080.mp4", "ext": "mp4", "qualityNumber": 1080},
                {"url": "https://du.sf-converter.com/a/128.mp3", "ext": "mp3", "qualityNumber": 128},
                {"url": "/video/relativo.mp4", "ext": "mp4"},
                {"url": "https://evil.test/video.mp4", "ext": "mp4"},
                {"url": "https://du.sf-converter.com/x#local-converter", "ext": "mp4"}
              ]
            }
        """.trimIndent()

        val media = parseYouTubeResponse(json)

        assertEquals("https://du.sf-converter.com/v/1080.mp4", media.videoUrl)
        assertEquals("https://du.sf-converter.com/v/720.mp4", media.previewUrl)
        assertEquals("https://du.sf-converter.com/a/128.mp3", media.mp3Url)
        assertEquals("https://media.ssyoutube.com/poster.jpg", media.posterUrl)
        assertEquals("Demo", media.title)
        assertFalse(media.videoUrl.orEmpty().contains("evil.test"))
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
        val html = """
            <div class="content"><h3>Mi <b>video</b></h3><p>2:15</p></div>
            <a href="https://dl.snapcdn.app/download?token=low" title="Download 360p">SD</a>
            <a title="Download 720p" href="https://dl.snapcdn.app/download?token=high">HD</a>
            <a href="https://evil.test/video.mp4" title="Download 1080p">X</a>
            <img src="https://scontent.fbcdn.net/v/t1.jpg">
        """.trimIndent()

        val media = parseFacebookHtml(html)

        assertEquals("https://dl.snapcdn.app/download?token=high", media.videoUrl)
        assertEquals("https://dl.snapcdn.app/download?token=low", media.previewUrl)
        assertEquals("https://scontent.fbcdn.net/v/t1.jpg", media.posterUrl)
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
