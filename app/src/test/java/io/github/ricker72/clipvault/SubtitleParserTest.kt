package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.SubtitleParser
import io.github.ricker72.clipvault.data.SubtitleTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.charset.StandardCharsets

class SubtitleParserTest {

    @Test
    fun parseSrt_withThreeCues_returnsCorrectTrack() {
        val srtContent = """
            1
            00:00:01,500 --> 00:00:04,200
            Primer subtítulo

            2
            00:00:05,000 --> 00:00:08,000
            Segundo subtítulo con
            múltiples líneas

            3
            00:00:10,000 --> 00:00:12,500
            Tercer subtítulo
        """.trimIndent()

        val file = File.createTempFile("test", ".srt").apply { writeText(srtContent, StandardCharsets.UTF_8) }
        try {
            val result = SubtitleParser.parse(file)
            assertTrue("Parse should succeed", result.isSuccess)

            val track = result.getOrNull() as SubtitleTrack
            assertEquals(3, track.cues.size)

            assertEquals(1500L, track.cues[0].startMs)
            assertEquals(4200L, track.cues[0].endMs)
            assertEquals("Primer subtítulo", track.cues[0].text)

            assertEquals(5000L, track.cues[1].startMs)
            assertEquals(8000L, track.cues[1].endMs)
            assertEquals("Segundo subtítulo con\nmúltiples líneas", track.cues[1].text)

            assertEquals(10000L, track.cues[2].startMs)
            assertEquals(12500L, track.cues[2].endMs)
            assertEquals("Tercer subtítulo", track.cues[2].text)
        } finally {
            file.delete()
        }
    }

    @Test
    fun parseVtt_withTwoCues_returnsCorrectTrack() {
        val vttContent = """
            WEBVTT

            00:00:02.000 --> 00:00:05.000
            Primer cue VTT

            00:00:07.500 --> 00:00:10.250
            Segundo cue VTT
            con dos líneas
        """.trimIndent()

        val file = File.createTempFile("test", ".vtt").apply { writeText(vttContent, StandardCharsets.UTF_8) }
        try {
            val result = SubtitleParser.parse(file)
            assertTrue("Parse should succeed", result.isSuccess)

            val track = result.getOrNull() as SubtitleTrack
            assertEquals(2, track.cues.size)

            assertEquals(2000L, track.cues[0].startMs)
            assertEquals(5000L, track.cues[0].endMs)
            assertEquals("Primer cue VTT", track.cues[0].text)

            assertEquals(7500L, track.cues[1].startMs)
            assertEquals(10250L, track.cues[1].endMs)
            assertEquals("Segundo cue VTT\ncon dos líneas", track.cues[1].text)
        } finally {
            file.delete()
        }
    }

    @Test
    fun parseSrt_withMalformedBlock_skipsGracefully() {
        val srtContent = """
            1
            00:00:01,000 --> 00:00:03,000
            Válido

            2
            timecode inválido
            Este bloque se omite

            3
            00:00:05,000 --> 00:00:07,000
            También válido
        """.trimIndent()

        val file = File.createTempFile("test", ".srt").apply { writeText(srtContent, StandardCharsets.UTF_8) }
        try {
            val result = SubtitleParser.parse(file)
            assertTrue("Parse should succeed", result.isSuccess)

            val track = result.getOrNull() as SubtitleTrack
            assertEquals(2, track.cues.size)
            assertEquals("Válido", track.cues[0].text)
            assertEquals("También válido", track.cues[1].text)
        } finally {
            file.delete()
        }
    }

    @Test
    fun parseVtt_withoutWebvttHeader_parsesSuccessfully() {
        val vttContent = """
            00:00:01.000 --> 00:00:03.000
            Sin cabecera WEBVTT
        """.trimIndent()

        val file = File.createTempFile("test", ".vtt").apply { writeText(vttContent, StandardCharsets.UTF_8) }
        try {
            val result = SubtitleParser.parse(file)
            assertTrue("Parse should succeed", result.isSuccess)

            val track = result.getOrNull() as SubtitleTrack
            assertEquals(1, track.cues.size)
            assertEquals(1000L, track.cues[0].startMs)
            assertEquals(3000L, track.cues[0].endMs)
            assertEquals("Sin cabecera WEBVTT", track.cues[0].text)
        } finally {
            file.delete()
        }
    }

    @Test
    fun parseEmptyFile_returnsEmptyTrack() {
        val file = File.createTempFile("test", ".srt").apply { writeText("", StandardCharsets.UTF_8) }
        try {
            val result = SubtitleParser.parse(file)
            assertTrue("Parse should succeed", result.isSuccess)

            val track = result.getOrNull() as SubtitleTrack
            assertTrue("Track should be empty", track.cues.isEmpty())
        } finally {
            file.delete()
        }
    }

    @Test
    fun parseUnsupportedExtension_returnsFailure() {
        val file = File.createTempFile("test", ".txt").apply { writeText("contenido", StandardCharsets.UTF_8) }
        try {
            val result = SubtitleParser.parse(file)
            assertTrue("Parse should fail for unsupported extension", result.isFailure)
        } finally {
            file.delete()
        }
    }
}