package io.github.ricker72.clipvault

import android.app.DownloadManager
import io.github.ricker72.clipvault.data.DownloadFormat
import io.github.ricker72.clipvault.data.DownloadPreview
import io.github.ricker72.clipvault.data.DownloadRecord
import io.github.ricker72.clipvault.data.DownloadSnapshot
import io.github.ricker72.clipvault.data.DownloadSource
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.applySnapshots
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * El guardado por lote debe actualizar varios registros en una sola pasada,
 * ignorar ids desconocidos y no reescribir snapshots que ya coinciden.
 */
class DownloadRegistryMergeTest {

    private fun record(id: String, snapshot: DownloadSnapshot? = null) = DownloadRecord(
        id = id,
        source = DownloadSource.System(listOf(1L)),
        platform = Platform.TIKTOK,
        label = "Video $id",
        preview = DownloadPreview(format = DownloadFormat.VIDEO),
        createdAt = 1L,
        lastSnapshot = snapshot
    )

    private fun done(name: String) = DownloadSnapshot(
        status = DownloadManager.STATUS_SUCCESSFUL,
        progress = 100,
        fileName = name,
        localUri = "content://media/$name"
    )

    @Test
    fun actualizaVariosRegistrosEnUnaSolaPasada() {
        val first = record("a")
        val second = record("b")
        val snapshots = mapOf("a" to done("a.mp4"), "b" to done("b.mp4"))

        val result = applySnapshots(listOf(first, second), snapshots)

        assertEquals(listOf(done("a.mp4"), done("b.mp4")), result.map { it.lastSnapshot })
        assertEquals(listOf("a", "b"), result.map { it.id })
    }

    @Test
    fun ignoraIdsDesconocidosSinTocarElResto() {
        val keep = record("keep", done("keep.mp4"))

        val result = applySnapshots(listOf(keep), mapOf("otro" to done("otro.mp4")))

        assertEquals(listOf(keep), result)
    }

    @Test
    fun unSnapshotIgualNoReescribeElRegistro() {
        val same = done("same.mp4")
        val record = record("same", same)

        val result = applySnapshots(listOf(record), mapOf("same" to same.copy()))

        assertEquals(record, result.single())
    }

    @Test
    fun conMapaVacioNoCambiaNada() {
        val records = listOf(record("a"), record("b"))

        assertEquals(records, applySnapshots(records, emptyMap()))
    }
}
