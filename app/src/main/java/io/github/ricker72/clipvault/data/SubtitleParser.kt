package io.github.ricker72.clipvault.data

import java.io.File
import java.nio.charset.StandardCharsets

/**
 * Parser manual para archivos .srt y .vtt (UTF-8).
 * No usa librerías externas.
 */
internal data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

internal data class SubtitleTrack(
    val cues: List<SubtitleCue>
)

internal object SubtitleParser {
    fun parse(file: File): Result<SubtitleTrack> {
        return runCatching {
            val content = file.readText(StandardCharsets.UTF_8)
            val extension = file.extension.lowercase()
            val cues = when (extension) {
                "srt" -> parseSrt(content).getOrThrow()
                "vtt" -> parseVtt(content).getOrThrow()
                else -> throw IllegalArgumentException("Formato de subtítulo no soportado: $extension")
            }
            SubtitleTrack(cues)
        }
    }

    fun parseSrt(content: String): Result<List<SubtitleCue>> {
        return runCatching {
            val blocks = content.trim().split(Regex("\\r?\\n\\r?\\n")).filter { it.isNotBlank() }
            val cues = mutableListOf<SubtitleCue>()

            for (block in blocks) {
                val lines = block.lines().toList()
                if (lines.size < 3) continue

                val timecodeLine = lines[1].trim()
                if (!timecodeLine.contains("-->")) continue

                val timeParts = timecodeLine.split("-->").map { it.trim() }
                if (timeParts.size != 2) continue

                val startMs = parseTimecodeSrt(timeParts[0])
                val endMs = parseTimecodeSrt(timeParts[1])

                val text = lines.drop(2).joinToString("\n").trim()
                if (text.isNotEmpty()) {
                    cues.add(SubtitleCue(startMs, endMs, text))
                }
            }
            cues
        }
    }

    fun parseVtt(content: String): Result<List<SubtitleCue>> {
        return runCatching {
            val lines = content.lines().toList()
            val cues = mutableListOf<SubtitleCue>()
            var i = 0

            while (i < lines.size) {
                val line = lines[i].trim()
                if (line.startsWith("WEBVTT") || line.isEmpty()) {
                    i++
                    continue
                }

                if (line.contains("-->")) {
                    val timeParts = line.split("-->").map { it.trim() }
                    if (timeParts.size == 2) {
                        val startMs = parseTimecodeVtt(timeParts[0])
                        val endMs = parseTimecodeVtt(timeParts[1])

                        i++
                        val textLines = mutableListOf<String>()
                        while (i < lines.size && lines[i].trim().isNotEmpty()) {
                            textLines.add(lines[i])
                            i++
                        }

                        val text = textLines.joinToString("\n").trim()
                        if (text.isNotEmpty()) {
                            cues.add(SubtitleCue(startMs, endMs, text))
                        }
                    }
                } else {
                    i++
                }
            }
            cues
        }
    }

    private fun parseTimecodeSrt(timecode: String): Long {
        val parts = timecode.split(Regex("[:,]"))
        if (parts.size != 4) throw IllegalArgumentException("Timecode SRT inválido: $timecode")
        val hours = parts[0].toLong()
        val minutes = parts[1].toLong()
        val seconds = parts[2].toLong()
        val millis = parts[3].toLong()
        return ((hours * 60 + minutes) * 60 + seconds) * 1000 + millis
    }

    private fun parseTimecodeVtt(timecode: String): Long {
        val cleanTimecode = timecode.split(" ").first()
        val parts = cleanTimecode.split(Regex("[:,.]"))
        if (parts.size == 3) {
            val hours = parts[0].toLong()
            val minutes = parts[1].toLong()
            val secondsParts = parts[2].split(".")
            val seconds = secondsParts[0].toLong()
            val millis = if (secondsParts.size > 1) secondsParts[1].padEnd(3, '0').take(3).toLong() else 0L
            return ((hours * 60 + minutes) * 60 + seconds) * 1000 + millis
        } else if (parts.size == 4) {
            val hours = parts[0].toLong()
            val minutes = parts[1].toLong()
            val seconds = parts[2].toLong()
            val millis = parts[3].padEnd(3, '0').take(3).toLong()
            return ((hours * 60 + minutes) * 60 + seconds) * 1000 + millis
        }
        throw IllegalArgumentException("Timecode VTT inválido: $timecode")
    }
}