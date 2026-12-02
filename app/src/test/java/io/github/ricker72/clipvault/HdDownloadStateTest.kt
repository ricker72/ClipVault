package io.github.ricker72.clipvault

import android.app.DownloadManager
import io.github.ricker72.clipvault.data.DownloadOutcome
import io.github.ricker72.clipvault.data.DownloadPhase
import io.github.ricker72.clipvault.data.HdJobState
import io.github.ricker72.clipvault.data.HdPhase
import io.github.ricker72.clipvault.data.aggregateOutcome
import io.github.ricker72.clipvault.data.toSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class HdDownloadStateTest {

    @Test
    fun hdMuxingSeReportaComoPostProceso() {
        val snapshot = HdJobState(
            jobId = "job-1",
            phase = HdPhase.MUXING,
            fileName = "video.mp4",
            bytes = 100L,
            total = 100L
        ).toSnapshot()

        assertEquals(DownloadManager.STATUS_RUNNING, snapshot.status)
        assertEquals(DownloadPhase.POST_PROCESSING, snapshot.phase)
        assertEquals(DownloadOutcome.PENDING, aggregateOutcome(listOf(snapshot)))
    }

    @Test
    fun hdCompletadoPublicaUriLocal() {
        val snapshot = HdJobState(
            jobId = "job-2",
            phase = HdPhase.DONE,
            fileName = "video.mp4",
            localUri = "content://downloads/1"
        ).toSnapshot()

        assertEquals(DownloadManager.STATUS_SUCCESSFUL, snapshot.status)
        assertEquals(DownloadPhase.DONE, snapshot.phase)
        assertEquals("content://downloads/1", snapshot.localUri)
        assertEquals(DownloadOutcome.DONE, aggregateOutcome(listOf(snapshot)))
    }
}
