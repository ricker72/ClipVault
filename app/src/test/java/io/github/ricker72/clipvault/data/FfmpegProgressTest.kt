package io.github.ricker72.clipvault.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FfmpegProgressTest {

    @Test
    fun halfDuration() {
        assertEquals(50f, FfmpegProgress.percent("out_time_us=5000000", 10_000))
    }

    @Test
    fun legacyMillisKeyIsMicroseconds() {
        assertEquals(25f, FfmpegProgress.percent("out_time_ms=2500000", 10_000))
    }

    @Test
    fun clampsToNinetyNine() {
        assertEquals(99f, FfmpegProgress.percent("out_time_us=20000000", 10_000))
    }

    @Test
    fun detectsEnd() {
        assertEquals(true, FfmpegProgress.isEnd("progress=end"))
        assertEquals(false, FfmpegProgress.isEnd("progress=continue"))
    }

    @Test
    fun ignoresUnrelatedKeys() {
        assertNull(FfmpegProgress.percent("speed=8x", 10_000))
    }

    @Test
    fun ignoresNonNumericValues() {
        assertNull(FfmpegProgress.percent("out_time_us=abc", 10_000))
    }

    @Test
    fun ignoresUnknownDuration() {
        assertNull(FfmpegProgress.percent("out_time_us=1000", 0))
    }
}
