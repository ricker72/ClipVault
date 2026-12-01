package com.tiktokdownloader.app

import com.tiktokdownloader.app.data.DOWNLOAD_FOLDER
import com.tiktokdownloader.app.data.downloadRelativePath
import com.tiktokdownloader.app.data.mimeTypeFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadPathsTest {

    @Test
    fun guardaElArchivoDentroDeLaCarpetaDeDescargas() {
        val path = downloadRelativePath("TikTok_1.mp4")

        assertEquals("ssdownloader/TikTok_1.mp4", path)
        assertTrue(path.startsWith("$DOWNLOAD_FOLDER/"))
        assertFalse(path.startsWith("/"))
    }

    @Test
    fun saneaElNombreParaNoCrearSubdirectorios() {
        assertEquals("ssdownloader/TikTok_1.jpg", downloadRelativePath("TikTok_1.jpg"))
        assertEquals("ssdownloader/a_b_c.mp4", downloadRelativePath("a/b\\c.mp4"))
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
