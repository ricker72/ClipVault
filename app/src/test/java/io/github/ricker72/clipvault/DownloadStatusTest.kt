package io.github.ricker72.clipvault

import android.app.DownloadManager
import io.github.ricker72.clipvault.data.DOWNLOAD_NOT_FOUND
import io.github.ricker72.clipvault.data.DownloadOutcome
import io.github.ricker72.clipvault.data.DownloadSnapshot
import io.github.ricker72.clipvault.data.aggregateOutcome
import io.github.ricker72.clipvault.data.mergeSnapshots
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadStatusTest {

    private fun done(progress: Int = 100) = DownloadSnapshot(
        status = DownloadManager.STATUS_SUCCESSFUL,
        progress = progress,
        bytes = 10L,
        total = 10L,
        fileName = "TikTok_1.jpg",
        localUri = "content://downloads/1"
    )

    @Test
    fun unArchivoCorrectoSeConsideraCompletado() {
        val snapshots = listOf(done())

        assertEquals(DownloadOutcome.DONE, aggregateOutcome(snapshots))
        assertEquals(100, mergeSnapshots(snapshots).progress)
    }

    @Test
    fun unCarruselConUnFalloSeConsideraParcial() {
        val snapshots = listOf(
            done(),
            DownloadSnapshot(status = DownloadManager.STATUS_FAILED, progress = 40),
            done()
        )

        assertEquals(DownloadOutcome.FAILED, aggregateOutcome(snapshots))
    }

    @Test
    fun unCarruselSoloTerminaCuandoTodosTerminan() {
        val pendiente = DownloadSnapshot(status = DownloadManager.STATUS_RUNNING, progress = 50)

        assertEquals(DownloadOutcome.PENDING, aggregateOutcome(listOf(done(), pendiente)))
        assertEquals(DownloadOutcome.DONE, aggregateOutcome(listOf(done(), done())))
    }

    @Test
    fun unaDescargaPausadaNoMantieneElEstadoPendiente() {
        val snapshots = listOf(
            done(),
            DownloadSnapshot(status = DownloadManager.STATUS_PAUSED, progress = 40)
        )

        assertEquals(DownloadOutcome.PAUSED, aggregateOutcome(snapshots))
    }

    @Test
    fun unaFilaAusenteSeConsideraNoEncontrada() {
        val snapshots = listOf(
            done(),
            DownloadSnapshot(status = DOWNLOAD_NOT_FOUND)
        )

        assertEquals(DownloadOutcome.NOT_FOUND, aggregateOutcome(snapshots))
        assertEquals(DOWNLOAD_NOT_FOUND, mergeSnapshots(emptyList()).status)
    }

    @Test
    fun elEstadoAgregadoSumaBytesYExponeLaPrimerRutaUtil() {
        val snapshots = listOf(
            done(),
            done().copy(bytes = 20L, total = 20L, fileName = null, localUri = null)
        )

        val merged = mergeSnapshots(snapshots)

        assertEquals(30L, merged.bytes)
        assertEquals(30L, merged.total)
        assertEquals("TikTok_1.jpg", merged.fileName)
        assertEquals("content://downloads/1", merged.localUri)
    }
}
