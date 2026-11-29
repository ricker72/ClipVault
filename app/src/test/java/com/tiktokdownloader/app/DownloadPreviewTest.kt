package com.tiktokdownloader.app

import com.tiktokdownloader.app.data.DownloadFormat
import com.tiktokdownloader.app.data.DownloadMedia
import com.tiktokdownloader.app.data.buildDownloadPreview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadPreviewTest {

    private val media = DownloadMedia(
        videoUrl = "https://tikcdn.io/ssstik/123?st=main&e=1",
        previewUrl = "https://tikcdn.io/ssstik/v/123?st=prev&e=1",
        posterUrl = "https://tikcdn.io/ssstik/p/poster.jpg",
        mp3Url = "https://tikcdn.io/ssstik/m/123?st=mp3&e=1",
        imageUrls = listOf("https://tikcdn.io/ssstik/p/1.jpg"),
        title = "Título",
        author = "Autor"
    )

    @Test
    fun videoUsaElPreviewYLaPortada() {
        val preview = buildDownloadPreview(media, DownloadFormat.VIDEO)

        assertEquals(DownloadFormat.VIDEO, preview.format)
        assertEquals("https://tikcdn.io/ssstik/v/123?st=prev&e=1", preview.videoUrl)
        assertEquals("https://tikcdn.io/ssstik/p/poster.jpg", preview.imageUrl)
        assertEquals("Autor", preview.author)
    }

    @Test
    fun videoCaeAlVideoPrincipalCuandoNoHayPreview() {
        val sinPreview = media.copy(previewUrl = null)

        val preview = buildDownloadPreview(sinPreview, DownloadFormat.VIDEO)

        assertEquals("https://tikcdn.io/ssstik/123?st=main&e=1", preview.videoUrl)
    }

    @Test
    fun imagenUsaLaImagenSolicitada() {
        val preview = buildDownloadPreview(
            media,
            DownloadFormat.IMAGE,
            "https://tikcdn.io/ssstik/p/2.jpg"
        )

        assertEquals(DownloadFormat.IMAGE, preview.format)
        assertEquals("https://tikcdn.io/ssstik/p/2.jpg", preview.imageUrl)
        assertNull(preview.videoUrl)
    }

    @Test
    fun mp3UsaElPreviewOriginalDelVideo() {
        val preview = buildDownloadPreview(media, DownloadFormat.AUDIO)

        assertEquals(DownloadFormat.AUDIO, preview.format)
        assertEquals("https://tikcdn.io/ssstik/v/123?st=prev&e=1", preview.videoUrl)
        assertEquals("https://tikcdn.io/ssstik/p/poster.jpg", preview.imageUrl)
    }
}
