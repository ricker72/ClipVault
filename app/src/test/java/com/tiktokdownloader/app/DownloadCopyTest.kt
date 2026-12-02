package com.tiktokdownloader.app

import android.app.DownloadManager
import com.tiktokdownloader.app.data.DownloadFormat
import com.tiktokdownloader.app.data.DownloadOutcome
import com.tiktokdownloader.app.data.DownloadPhase
import com.tiktokdownloader.app.data.DownloadPreview
import com.tiktokdownloader.app.data.DownloadRecord
import com.tiktokdownloader.app.data.DownloadSnapshot
import com.tiktokdownloader.app.data.DownloadSource
import com.tiktokdownloader.app.data.Platform
import com.tiktokdownloader.app.data.isTerminalOutcome
import com.tiktokdownloader.app.ui.downloads.DownloadItemState
import com.tiktokdownloader.app.ui.downloads.downloadCenterLabel
import com.tiktokdownloader.app.ui.downloads.effectiveState
import com.tiktokdownloader.app.ui.downloads.finishedSnapshots
import com.tiktokdownloader.app.ui.downloads.formatBadge
import com.tiktokdownloader.app.ui.downloads.isActiveOutcome
import com.tiktokdownloader.app.ui.downloads.partitionDownloads
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadCopyTest {

    @Test
    fun separaDescargasActivasDelHistorial() {
        val active = record("activa", createdAt = 2L)
        val done = record("terminada", createdAt = 1L)
        val states = mapOf(
            active.id to state(DownloadOutcome.PENDING),
            done.id to state(
                DownloadOutcome.DONE,
                status = DownloadManager.STATUS_SUCCESSFUL
            )
        )

        val sections = partitionDownloads(listOf(done, active), states)

        assertEquals(listOf(active.id), sections.active.map { it.id })
        assertEquals(listOf(done.id), sections.history.map { it.id })
    }

    @Test
    fun usaElUltimoSnapshotCuandoElMotorYaNoTieneElTrabajo() {
        val finished = DownloadSnapshot(
            status = DownloadManager.STATUS_SUCCESSFUL,
            progress = 100,
            fileName = "video.mp4"
        )
        val record = record("hd", lastSnapshot = finished)

        val state = record.effectiveState(live = null)

        assertEquals(DownloadOutcome.DONE, state.outcome)
        assertEquals(finished, state.snapshot)
    }

    @Test
    fun unRegistroNuevoSinSnapshotSiguePendiente() {
        val state = record("nueva").effectiveState(live = null)

        assertEquals(DownloadOutcome.PENDING, state.outcome)
        assertTrue(isActiveOutcome(state.outcome))
    }

    @Test
    fun lasEtiquetasDelCentroDescribenCadaEstado() {
        assertEquals("Completado", downloadCenterLabel(DownloadOutcome.DONE, DownloadPhase.DONE))
        assertEquals("Error en la descarga", downloadCenterLabel(DownloadOutcome.FAILED, DownloadPhase.DOWNLOADING))
        assertEquals("No disponible", downloadCenterLabel(DownloadOutcome.NOT_FOUND, DownloadPhase.DOWNLOADING))
        assertEquals("En pausa", downloadCenterLabel(DownloadOutcome.PAUSED, DownloadPhase.DOWNLOADING))
        assertEquals("Procesando", downloadCenterLabel(DownloadOutcome.PENDING, DownloadPhase.POST_PROCESSING))
        assertEquals("Descargando", downloadCenterLabel(DownloadOutcome.PENDING, DownloadPhase.DOWNLOADING))
    }

    @Test
    fun losBadgesReflejanElFormato() {
        assertEquals("MP4", formatBadge(DownloadFormat.VIDEO))
        assertEquals("IMAGEN", formatBadge(DownloadFormat.IMAGE))
        assertEquals("MP3", formatBadge(DownloadFormat.AUDIO))
    }

    @Test
    fun unaDescargaCanceladaNoQuedaAtrapadaEnCurso() {
        val live = DownloadItemState(
            snapshot = DownloadSnapshot(status = DownloadManager.STATUS_RUNNING, progress = 30),
            outcome = DownloadOutcome.PENDING
        )
        val record = record("cancelada").copy(cancelled = true)

        val state = record.effectiveState(live)

        assertTrue(state.cancelled)
        assertEquals("Cancelada", downloadCenterLabel(state.outcome, state.snapshot.phase, state.cancelled))

        val sections = partitionDownloads(listOf(record), mapOf(record.id to live))
        assertTrue(sections.active.isEmpty())
        assertEquals(listOf(record.id), sections.history.map { it.id })
    }

    @Test
    fun soloPendienteYPausaSeConsideranActivas() {
        assertTrue(isActiveOutcome(DownloadOutcome.PENDING))
        assertTrue(isActiveOutcome(DownloadOutcome.PAUSED))
        assertFalse(isActiveOutcome(DownloadOutcome.DONE))
        assertFalse(isActiveOutcome(DownloadOutcome.FAILED))
        assertFalse(isActiveOutcome(DownloadOutcome.NOT_FOUND))
    }

    @Test
    fun activoYTerminalSonComplementariosParaTodoOutcome() {
        DownloadOutcome.entries.forEach { outcome ->
            assertTrue(
                "$outcome debe ser activo o terminal, no ambos",
                isActiveOutcome(outcome) != isTerminalOutcome(outcome)
            )
        }
    }

    @Test
    fun soloSePersistenLasTerminadasQueCambiaron() {
        val done = record("done")
        val failed = record("failed")
        val active = record("active")
        val unchangedSnapshot = DownloadSnapshot(
            status = DownloadManager.STATUS_SUCCESSFUL,
            progress = 100
        )
        val unchanged = record("unchanged", lastSnapshot = unchangedSnapshot)
        val cancelled = record("cancelled", cancelled = true)

        val states = mapOf(
            done.id to state(DownloadOutcome.DONE, DownloadManager.STATUS_SUCCESSFUL),
            failed.id to state(DownloadOutcome.FAILED, DownloadManager.STATUS_FAILED),
            active.id to state(DownloadOutcome.PENDING, DownloadManager.STATUS_RUNNING),
            unchanged.id to DownloadItemState(unchangedSnapshot, DownloadOutcome.DONE),
            cancelled.id to DownloadItemState(
                DownloadSnapshot(status = DownloadManager.STATUS_SUCCESSFUL),
                DownloadOutcome.DONE
            )
        )

        val finished = finishedSnapshots(
            listOf(done, failed, active, unchanged, cancelled),
            states
        )

        assertEquals(
            mapOf(
                done.id to states.getValue(done.id).snapshot,
                failed.id to states.getValue(failed.id).snapshot
            ),
            finished
        )
    }

    @Test
    fun unCompletadoConservaSuSnapshotSiElMotorLoOlvida() {
        val doneSnapshot = DownloadSnapshot(
            status = DownloadManager.STATUS_SUCCESSFUL,
            progress = 100,
            fileName = "video.mp4",
            localUri = "content://media/external/video/1"
        )
        val record = record("done", lastSnapshot = doneSnapshot)
        val missing = DownloadItemState(
            DownloadSnapshot(status = DownloadManager.STATUS_FAILED),
            DownloadOutcome.NOT_FOUND
        )

        val state = record.effectiveState(missing)

        assertEquals(DownloadOutcome.DONE, state.outcome)
        assertEquals(doneSnapshot, state.snapshot)
        assertTrue(finishedSnapshots(listOf(record), mapOf(record.id to missing)).isEmpty())
    }

    private fun record(
        id: String,
        lastSnapshot: DownloadSnapshot? = null,
        createdAt: Long = 1L,
        cancelled: Boolean = false
    ) = DownloadRecord(
        id = id,
        source = DownloadSource.System(listOf(id.hashCode().toLong().coerceAtLeast(1L))),
        platform = Platform.TIKTOK,
        label = "Video $id",
        preview = DownloadPreview(format = DownloadFormat.VIDEO),
        createdAt = createdAt,
        lastSnapshot = lastSnapshot,
        cancelled = cancelled
    )

    private fun state(
        outcome: DownloadOutcome,
        status: Int = DownloadManager.STATUS_PENDING
    ) = DownloadItemState(
        snapshot = DownloadSnapshot(status = status),
        outcome = outcome
    )
}
