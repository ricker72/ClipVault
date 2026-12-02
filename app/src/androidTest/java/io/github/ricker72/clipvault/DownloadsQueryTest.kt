package io.github.ricker72.clipvault

import android.app.DownloadManager
import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.ricker72.clipvault.data.DOWNLOAD_NOT_FOUND
import io.github.ricker72.clipvault.data.DownloadSource
import io.github.ricker72.clipvault.ui.downloads.querySnapshots
import io.github.ricker72.clipvault.ui.downloads.systemSnapshots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Consulta real al DownloadManager: ids vacios, ids desconocidos y un historial
 * que supera el limite de variables de SQLite no deben lanzar ni perder ids.
 */
@RunWith(AndroidJUnit4::class)
class DownloadsQueryTest {

    private val manager = InstrumentationRegistry.getInstrumentation()
        .targetContext
        .getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    @Test
    fun sinIdsNoConsultaAlMotor() {
        assertTrue(querySnapshots(manager, emptyList()).isEmpty())
    }

    @Test
    fun unIdDesconocidoSeReportaComoNoDisponible() {
        val id = Long.MAX_VALUE

        val snapshots = querySnapshots(manager, listOf(id))

        assertEquals(setOf(id), snapshots.keys)
        assertEquals(DOWNLOAD_NOT_FOUND, snapshots.getValue(id).status)
    }

    @Test
    fun unHistorialGrandeNoSuperaElLimiteDeSqlite() {
        val ids = (1L..1_200L).map { it + Long.MAX_VALUE / 2 }

        val snapshots = querySnapshots(manager, ids)

        assertEquals(ids.size, snapshots.size)
        assertTrue(snapshots.values.all { it.status == DOWNLOAD_NOT_FOUND })
    }

    @Test
    fun agrupaLasFuentesEnUnaSolaRespuestaOrdenada() {
        val missing = DownloadSource.System(listOf(Long.MAX_VALUE, Long.MAX_VALUE - 1))

        val result = systemSnapshots(manager, listOf(DownloadSource.System(emptyList()), missing))

        assertTrue(result[0].isEmpty())
        assertEquals(2, result[1].size)
        assertTrue(result[1].all { it.status == DOWNLOAD_NOT_FOUND })
    }
}
