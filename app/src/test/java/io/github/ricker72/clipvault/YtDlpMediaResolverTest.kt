package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.YtDlpMediaResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YtDlpMediaResolverTest {

    private val resolver = YtDlpMediaResolver(updater = null)

    @Test
    fun tiktokExcluyeDescargaMarcadaYEligeLaMejorVarianteLimpia() {
        val json = """
            {
              "title": "TikTok demo",
              "formats": [
                ${format("download", "https://v16.tiktokcdn.com/video/watermarked.mp4", 1080, 9200, "watermarked", "h264", -2)},
                ${format("play_addr", "https://v16.tiktokcdn.com/video/direct.mp4", 1080, 3200, "Direct video", "h264", -1)},
                ${format("bitrate_1080", "https://v16.tiktokcdn.com/video/1080-hq.mp4", 1080, 4800, "Playback video", "h264", -1)},
                ${format("bitrate_720", "https://v16.tiktokcdn.com/video/720.mp4", 720, 2100, "Playback video", "h264", -1)},
                ${format("bitrate_2160", "https://v16.tiktokcdn.com/video/2160-bytevc2.mp4", 2160, 12000, "UNPLAYABLE", "bytevc2", -1)}
              ]
            }
        """.trimIndent()

        val media = resolver.parseYtDlpJson(json, Platform.TIKTOK)

        assertEquals("https://v16.tiktokcdn.com/video/1080-hq.mp4", media.videoUrl)
        assertEquals(
            listOf(
                "https://v16.tiktokcdn.com/video/1080-hq.mp4",
                "https://v16.tiktokcdn.com/video/720.mp4"
            ),
            media.videoQualities.map { it.videoUrl }
        )
        assertEquals(listOf(1080, 720), media.videoQualities.map { it.height })
        assertFalse(media.videoQualities.any { it.videoUrl.contains("watermarked") })
        assertFalse(media.videoQualities.any { it.videoUrl.contains("bytevc2") })
    }

    @Test
    fun tiktokNoDevuelveVideoCuandoSoloHayFormatoMarcado() {
        val json = """
            {
              "formats": [
                ${format("download", "https://v16.tiktokcdn.com/video/watermarked.mp4", 1080, 9200, "watermarked", "h264", -2)},
                {"format_id":"audio","url":"https://v16.tiktokcdn.com/audio/track.m4a","ext":"m4a","vcodec":"none","acodec":"aac","tbr":128}
              ]
            }
        """.trimIndent()

        val media = resolver.parseYtDlpJson(json, Platform.TIKTOK)

        assertFalse(media.hasVideo)
        assertTrue(media.hasAudio)
        assertNull(media.videoUrl)
    }

    @Test
    fun otrosServiciosConservanLaSeleccionDeFormatosExistente() {
        val json = """
            {
              "formats": [
                ${format("download", "https://cdn.example.test/video.mp4", 1080, 5000, "watermarked", "h264", -2)}
              ]
            }
        """.trimIndent()

        val media = resolver.parseYtDlpJson(json, Platform.FACEBOOK)

        assertTrue(media.hasVideo)
        assertEquals("https://cdn.example.test/video.mp4", media.videoUrl)
    }

    private fun format(
        id: String,
        url: String,
        height: Int,
        bitrate: Long,
        note: String,
        codec: String,
        preference: Int
    ): String = """
        {
          "format_id":"$id",
          "url":"$url",
          "ext":"mp4",
          "vcodec":"$codec",
          "acodec":"none",
          "height":$height,
          "width":${height * 9 / 16},
          "tbr":$bitrate,
          "filesize":${bitrate * 1000},
          "format_note":"$note",
          "preference":$preference,
          "quality":0
        }
    """.trimIndent()
}
