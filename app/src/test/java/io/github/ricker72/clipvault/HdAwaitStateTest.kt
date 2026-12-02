package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.HdDownloadRepository
import io.github.ricker72.clipvault.data.HdJobState
import io.github.ricker72.clipvault.data.HdPhase
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HdAwaitStateTest {

    @Test
    fun esperaElPrimerEstadoPublicadoPorElServicio() = runBlocking {
        val jobId = "late-${System.nanoTime()}"
        launch {
            delay(120)
            HdDownloadRepository.update(
                HdJobState(jobId = jobId, phase = HdPhase.DOWNLOADING_VIDEO, fileName = "v.mp4")
            )
        }

        val state = HdDownloadRepository.awaitState(jobId, timeoutMillis = 2_000)

        assertEquals(HdPhase.DOWNLOADING_VIDEO, state?.phase)
    }

    @Test
    fun devuelveNullCuandoElEstadoNoLlega() = runBlocking {
        val state = HdDownloadRepository.awaitState("missing-${System.nanoTime()}", timeoutMillis = 80)

        assertNull(state)
    }

    @Test
    fun devuelveDeInmediatoUnEstadoYaPublicado() = runBlocking {
        val jobId = "ready-${System.nanoTime()}"
        HdDownloadRepository.update(
            HdJobState(jobId = jobId, phase = HdPhase.MUXING, fileName = "v.mp4")
        )

        val state = HdDownloadRepository.awaitState(jobId, timeoutMillis = 1_000)

        assertEquals(HdPhase.MUXING, state?.phase)
    }
}
