package io.github.ricker72.clipvault.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FfmpegCommandBuilderTest {

    private val input = File("/tmp/in.mp4")
    private val output = File("/tmp/out.mp4")

    @Test
    fun outputPathIsLast() {
        val args = FfmpegCommandBuilder.compression(input, output, CompressionPreset.BALANCED_CRF_23)
        assertEquals(output.absolutePath, args.last())
    }

    @Test
    fun usesH264AndFaststart() {
        val args = FfmpegCommandBuilder.compression(input, output, CompressionPreset.BALANCED_CRF_23)
        assertSequence(args, listOf("-c:v", "libx264"))
        assertSequence(args, listOf("-pix_fmt", "yuv420p"))
        assertSequence(args, listOf("-movflags", "+faststart"))
    }

    @Test
    fun crfMatchesPreset() {
        CompressionPreset.entries.forEach { preset ->
            val args = FfmpegCommandBuilder.compression(input, output, preset)
            assertSequence(args, listOf("-crf", preset.crf.toString()))
        }
    }

    @Test
    fun emitsProgressOnStdoutWithoutStats() {
        val args = FfmpegCommandBuilder.compression(input, output, CompressionPreset.BALANCED_CRF_23)
        assertSequence(args, listOf("-progress", "pipe:1"))
        assertTrue(args.contains("-nostats"))
    }

    @Test
    fun aacFallbackReplacesCopy() {
        val args = FfmpegCommandBuilder.compressionWithAacAudio(
            input,
            output,
            CompressionPreset.BALANCED_CRF_23
        )
        assertSequence(args, listOf("-c:a", "aac", "-b:a", "128k"))
        assertFalse(args.windowed(2).any { it == listOf("-c:a", "copy") })
    }

    @Test
    fun headerFlagsPrecedeInput() {
        val args = FfmpegCommandBuilder.compression(input, output, CompressionPreset.BALANCED_CRF_23)
        val inputIndex = args.indexOf("-i")
        assertTrue(inputIndex > 0)
        assertTrue(args.indexOf("-hide_banner") < inputIndex)
        assertTrue(args.indexOf("-nostdin") < inputIndex)
        assertTrue(args.indexOf("-y") < inputIndex)
    }

    private fun assertSequence(args: List<String>, expected: List<String>) {
        assertTrue(
            "Se esperaba $expected dentro de $args",
            args.windowed(expected.size).any { it == expected }
        )
    }
}
