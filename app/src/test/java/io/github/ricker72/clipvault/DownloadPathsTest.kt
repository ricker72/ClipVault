package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.DOWNLOAD_FOLDER
import io.github.ricker72.clipvault.data.downloadRelativePath
import io.github.ricker72.clipvault.data.mimeTypeFor
import io.github.ricker72.clipvault.data.imageExtensionFromUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadPathsTest {

    @Test
    fun guardaElArchivoDentroDeLaCarpetaDeDescargas() {
        val path = downloadRelativePath("TikTok_1.mp4")

        assertEquals("clipvault", DOWNLOAD_FOLDER)
        assertEquals("clipvault/TikTok_1.mp4", path)
        assertTrue(path.startsWith("$DOWNLOAD_FOLDER/"))
        assertFalse(path.startsWith("/"))
    }

    @Test
    fun saneaElNombreParaNoCrearSubdirectorios() {
        assertEquals("clipvault/TikTok_1.jpg", downloadRelativePath("TikTok_1.jpg"))
        assertEquals("clipvault/a_b_c.mp4", downloadRelativePath("a/b\\c.mp4"))
    }

    @Test
    fun conservaLaExtensionOriginalDeLaImagen() {
        assertEquals("webp", imageExtensionFromUrl("https://cdn.example.test/photo.webp?size=full"))
        assertEquals("png", imageExtensionFromUrl("https://cdn.example.test/photo.png"))
        assertEquals("jpg", imageExtensionFromUrl("https://cdn.example.test/photo"))
    }

    @Test
    fun deduceElMimeDelArchivoReal() {
        assertEquals("video/*", mimeTypeFor("TikTok_VIDEO_1.mp4"))
        assertEquals("audio/*", mimeTypeFor("YouTube_AUDIO_1.m4a"))
        assertEquals("audio/*", mimeTypeFor("TikTok_AUDIO_1.MP3"))
        assertEquals("image/*", mimeTypeFor("TikTok_IMAGE_1.jpeg"))
        assertEquals("video/*", mimeTypeFor("archivo-sin-extension"))
    }
}
