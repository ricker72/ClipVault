package io.github.ricker72.clipvault.data

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoCompressorTest {

    @Test
    fun compressionPresetValues() {
        assertEquals(20, CompressionPreset.HIGH_FIDELITY_CRF_20.crf)
        assertEquals(23, CompressionPreset.BALANCED_CRF_23.crf)
        assertEquals(26, CompressionPreset.MAXIMUM_SAVING_CRF_26.crf)
    }

    @Test
    fun compressionResultCalculation() {
        val result = CompressionResult(originalBytes = 1000L, compressedBytes = 700L, savedPercentage = 30)
        assertEquals(1000L, result.originalBytes)
        assertEquals(700L, result.compressedBytes)
        assertEquals(30, result.savedPercentage)
    }

    @Test
    fun savedPercentageHandlesEmptyOriginal() {
        assertEquals(0, savedPercentage(originalBytes = 0L, compressedBytes = 0L))
        assertEquals(0, savedPercentage(originalBytes = 0L, compressedBytes = 500L))
    }

    @Test
    fun savedPercentageRoundsDown() {
        assertEquals(30, savedPercentage(originalBytes = 1000L, compressedBytes = 700L))
    }
}
