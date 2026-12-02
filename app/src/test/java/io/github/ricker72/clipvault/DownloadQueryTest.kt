package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.ui.downloads.MAX_IDS_PER_QUERY
import io.github.ricker72.clipvault.ui.downloads.uniqueIdBatches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Un carrusel aporta un id por archivo y SQLite limita las variables por
 * consulta; estos tests fijan el troceado que evita el crash.
 */
class DownloadQueryTest {

    @Test
    fun unHistorialGrandeSeTroceaEnTandasSeguras() {
        val ids = (1L..2_000L).toList()

        val batches = uniqueIdBatches(ids)

        assertEquals(4, batches.size)
        assertTrue(batches.all { it.size <= MAX_IDS_PER_QUERY })
        assertEquals(ids, batches.flatten())
    }

    @Test
    fun losIdsRepetidosSeConsultanUnaSolaVez() {
        val batches = uniqueIdBatches(listOf(7L, 7L, 8L, 7L, 9L))

        assertEquals(listOf(listOf(7L, 8L, 9L)), batches)
    }

    @Test
    fun elTopeExactoNoGeneraUnaTandaVacia() {
        val ids = (1L..MAX_IDS_PER_QUERY.toLong()).toList()

        val batches = uniqueIdBatches(ids)

        assertEquals(1, batches.size)
        assertEquals(MAX_IDS_PER_QUERY, batches.single().size)
    }

    @Test
    fun sinIdsNoHayTandas() {
        assertTrue(uniqueIdBatches(emptyList()).isEmpty())
    }
}
