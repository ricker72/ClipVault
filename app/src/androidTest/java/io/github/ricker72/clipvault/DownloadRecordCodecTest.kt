package io.github.ricker72.clipvault

import android.app.DownloadManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ricker72.clipvault.data.DownloadFormat
import io.github.ricker72.clipvault.data.DownloadPhase
import io.github.ricker72.clipvault.data.DownloadPreview
import io.github.ricker72.clipvault.data.DownloadRecordCodec
import io.github.ricker72.clipvault.data.DownloadSnapshot
import io.github.ricker72.clipvault.data.DownloadSource
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.downloadRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DownloadRecordCodecTest {

    @Test
    fun idaYVueltaConservaLosDatosDeSistema() {
        val original = downloadRecord(
            platform = Platform.YOUTUBE,
            source = DownloadSource.System(listOf(7L, 8L)),
            label = "Video 1080p",
            preview = DownloadPreview(
                format = DownloadFormat.VIDEO,
                videoUrl = "https://example.com/preview.mp4",
                imageUrl = "https://example.com/poster.jpg",
                title = "Título de prueba",
                author = "Canal de prueba"
            ),
            createdAt = 1_234L
        ).copy(
            lastSnapshot = DownloadSnapshot(
                status = DownloadManager.STATUS_SUCCESSFUL,
                progress = 100,
                bytes = 10L,
                total = 10L,
                fileName = "video.mp4",
                localUri = "content://media/external/video/1",
                phase = DownloadPhase.DONE
            )
        )

        val decoded = DownloadRecordCodec.decode(DownloadRecordCodec.encode(listOf(original)))

        assertEquals(1, decoded.size)
        val record = decoded.single()
        assertEquals(original.id, record.id)
        assertEquals(Platform.YOUTUBE, record.platform)
        assertEquals("Video 1080p", record.label)
        assertEquals(DownloadFormat.VIDEO, record.preview.format)
        assertEquals("https://example.com/poster.jpg", record.preview.imageUrl)
        assertEquals("Título de prueba", record.preview.title)
        assertEquals("Canal de prueba", record.preview.author)
        assertNull("La URL de vídeo no se persiste", record.preview.videoUrl)
        assertEquals(original.lastSnapshot, record.lastSnapshot)
    }

    @Test
    fun idaYVueltaConservaUnTrabajoHd() {
        val original = downloadRecord(
            platform = Platform.TIKTOK,
            source = DownloadSource.Hd("job-1"),
            label = "Audio MP3",
            preview = DownloadPreview(format = DownloadFormat.AUDIO),
            createdAt = 99L
        )

        val decoded = DownloadRecordCodec.decode(DownloadRecordCodec.encode(listOf(original))).single()

        assertTrue(decoded.source is DownloadSource.Hd)
        assertEquals("job-1", (decoded.source as DownloadSource.Hd).jobId)
        assertEquals(original.id, decoded.id)
    }

    @Test
    fun unJsonCorruptoNoRompeLaPantalla() {
        assertTrue(DownloadRecordCodec.decode(null).isEmpty())
        assertTrue(DownloadRecordCodec.decode("").isEmpty())
        assertTrue(DownloadRecordCodec.decode("{no-json").isEmpty())
        assertTrue(DownloadRecordCodec.decode("{}").isEmpty())
    }

    @Test
    fun descartaEntradasSinIdentidadOConPlataformaDesconocida() {
        val json = """
            [
              {"kind":"system","ids":[],"platform":"TIKTOK","label":"Sin ids","createdAt":1},
              {"kind":"hd","jobId":"","platform":"TIKTOK","label":"Sin job","createdAt":1},
              {"kind":"system","ids":[1],"platform":"OTRA","label":"Plataforma","createdAt":1},
              {"kind":"sistema","ids":[1],"platform":"TIKTOK","label":"Tipo","createdAt":1}
            ]
        """.trimIndent()

        assertTrue(DownloadRecordCodec.decode(json).isEmpty())
    }

    @Test
    fun descartaUrlsYURIsInseguras() {
        val original = downloadRecord(
            platform = Platform.FACEBOOK,
            source = DownloadSource.System(listOf(3L)),
            label = "Video",
            preview = DownloadPreview(
                format = DownloadFormat.VIDEO,
                imageUrl = "http://example.com/insegura.jpg"
            ),
            createdAt = 5L
        ).copy(
            lastSnapshot = DownloadSnapshot(
                status = DownloadManager.STATUS_SUCCESSFUL,
                localUri = "file:///data/user/0/app/video.mp4"
            )
        )

        val decoded = DownloadRecordCodec.decode(DownloadRecordCodec.encode(listOf(original))).single()

        assertNull(decoded.preview.imageUrl)
        assertNull(decoded.lastSnapshot?.localUri)
    }

    @Test
    fun idaYVueltaConservaLaCancelacion() {
        val original = downloadRecord(
            platform = Platform.TIKTOK,
            source = DownloadSource.System(listOf(9L)),
            label = "Video cancelado",
            preview = DownloadPreview(format = DownloadFormat.VIDEO),
            createdAt = 77L
        ).copy(cancelled = true)

        val decoded = DownloadRecordCodec.decode(DownloadRecordCodec.encode(listOf(original))).single()

        assertTrue(decoded.cancelled)
    }

    @Test
    fun unFormatoDesconocidoCaeEnVideo() {        val json = """
            [{
              "kind":"system",
              "ids":[1],
              "platform":"TIKTOK",
              "label":"Video",
              "createdAt":1,
              "preview":{"format":"OTRO","imageUrl":"https://example.com/p.jpg"}
            }]
        """.trimIndent()

        val record = DownloadRecordCodec.decode(json).single()

        assertEquals(DownloadFormat.VIDEO, record.preview.format)
        assertEquals("https://example.com/p.jpg", record.preview.imageUrl)
    }
}
