package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.DownloadMedia
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.VideoQuality
import io.github.ricker72.clipvault.ui.components.preview.audioFormatLabel
import io.github.ricker72.clipvault.ui.components.preview.bestQualityLabel
import io.github.ricker72.clipvault.ui.components.preview.imageCountLabel
import io.github.ricker72.clipvault.ui.components.preview.qualityBadge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreviewTextTest {

    @Test
    fun elAudioUsaLaExtensionRealEnYouTubeYSeQuedaEnMp3EnElResto() {
        assertEquals("M4A", audioFormatLabel(Platform.YOUTUBE, "m4a"))
        assertEquals("WEBM", audioFormatLabel(Platform.YOUTUBE, "webm"))
        assertEquals("AUDIO", audioFormatLabel(Platform.YOUTUBE, "  "))
        assertEquals("MP3", audioFormatLabel(Platform.TIKTOK, "m4a"))
        assertEquals("MP3", audioFormatLabel(Platform.FACEBOOK, "m4a"))
    }

    @Test
    fun laMejorCalidadEsLaDeMayorAltura() {
        val media = DownloadMedia(
            videoQualities = listOf(
                quality("720p", 720),
                quality("1080p", 1080),
                quality("360p", 360)
            )
        )

        assertEquals("1080p", bestQualityLabel(media))
    }

    @Test
    fun sinCalidadesSeResumeComoVideoGenerico() {
        assertEquals("Video", bestQualityLabel(DownloadMedia(videoUrl = "https://example.com/v.mp4")))
        assertNull(bestQualityLabel(DownloadMedia()))
    }

    @Test
    fun laInsigniaDistingueHdDeMp4() {
        assertEquals("HD", qualityBadge(quality("1080p", 1080)))
        assertEquals("HD", qualityBadge(quality("720p", 720)))
        assertEquals("MP4", qualityBadge(quality("360p", 360)))
    }

    @Test
    fun elContadorDeImagenesConcuerda() {
        assertEquals("1 imagen", imageCountLabel(1))
        assertEquals("3 imágenes", imageCountLabel(3))
    }

    private fun quality(label: String, height: Int) = VideoQuality(
        label = label,
        height = height,
        videoUrl = "https://example.com/$label.mp4"
    )
}
