package com.tiktokdownloader.app

import android.app.DownloadManager
import com.tiktokdownloader.app.data.DownloadOutcome
import com.tiktokdownloader.app.data.DownloadPhase
import com.tiktokdownloader.app.data.HdJobState
import com.tiktokdownloader.app.data.HdPhase
import com.tiktokdownloader.app.data.aggregateOutcome
import com.tiktokdownloader.app.data.toSnapshot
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
