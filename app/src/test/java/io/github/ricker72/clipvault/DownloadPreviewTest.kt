package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.DownloadFormat
import io.github.ricker72.clipvault.data.DownloadMedia
import io.github.ricker72.clipvault.data.buildDownloadPreview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadPreviewTest {

    private val mainVideo = TestUrls.tiktok("123?st=main&e=1")
    private val previewVideo = TestUrls.tiktok("v/123?st=prev&e=1")
    private val poster = TestUrls.tiktok("p/poster.jpg")
    private val mp3 = TestUrls.tiktok("m/123?st=mp3&e=1")

    private val media = DownloadMedia(
        videoUrl = mainVideo,
        previewUrl = previewVideo,
        posterUrl = poster,
        mp3Url = mp3,
        imageUrls = listOf(TestUrls.tiktok("p/1.jpg")),
        title = "Título",
        author = "Autor"
    )

    @Test
    fun videoUsaElPreviewYLaPortada() {
        val preview = buildDownloadPreview(media, DownloadFormat.VIDEO)

        assertEquals(DownloadFormat.VIDEO, preview.format)
        assertEquals(previewVideo, preview.videoUrl)
        assertEquals(poster, preview.imageUrl)
        assertEquals("Autor", preview.author)
    }

    @Test
    fun videoCaeAlVideoPrincipalCuandoNoHayPreview() {
        val sinPreview = media.copy(previewUrl = null)

        val preview = buildDownloadPreview(sinPreview, DownloadFormat.VIDEO)

        assertEquals(mainVideo, preview.videoUrl)
    }

    @Test
    fun imagenUsaLaImagenSolicitada() {
        val image = TestUrls.tiktok("p/2.jpg")
        val preview = buildDownloadPreview(media, DownloadFormat.IMAGE, image)

        assertEquals(DownloadFormat.IMAGE, preview.format)
        assertEquals(image, preview.imageUrl)
        assertNull(preview.videoUrl)
    }

    @Test
    fun mp3UsaElPreviewOriginalDelVideo() {
        val preview = buildDownloadPreview(media, DownloadFormat.AUDIO)

        assertEquals(DownloadFormat.AUDIO, preview.format)
        assertEquals(previewVideo, preview.videoUrl)
        assertEquals(poster, preview.imageUrl)
    }

    @Test
    fun laPreviewConservaLaProporcionRealDelVideo() {
        val vertical = media.copy(videoWidth = 1080, videoHeight = 1920)

        val preview = buildDownloadPreview(vertical, DownloadFormat.VIDEO)

        assertEquals(1080f / 1920f, preview.aspectRatio!!, 0.0001f)
    }
}
