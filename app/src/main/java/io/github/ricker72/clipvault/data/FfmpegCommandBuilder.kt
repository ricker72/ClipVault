package io.github.ricker72.clipvault.data

import java.io.File

/**
 * Construye los argumentos de FFmpeg para comprimir video.
 *
 * Es un objeto puro (sin tipos de Android) para poder probarlo en la JVM sin
 * dispositivo. El binario se ejecuta aparte en [VideoCompressor].
 */
internal object FfmpegCommandBuilder {

    /**
     * Comprime [input] a [output] con H.264 (CRF de [preset]) y copia directa
     * del audio. `-progress pipe:1` emite el avance por stdout y `-nostats`
     * evita que el progreso se mezcle con el log de stderr.
     */
    fun compression(
        input: File,
        output: File,
        preset: CompressionPreset
    ): List<String> = listOf(
        "-hide_banner",
        "-nostdin",
        "-y",
        "-progress", "pipe:1",
        "-nostats",
        "-i", input.absolutePath,
        "-c:v", "libx264",
        "-crf", preset.crf.toString(),
        "-preset", "medium",
        "-pix_fmt", "yuv420p",
        "-c:a", "copy",
        "-movflags", "+faststart",
        output.absolutePath
    )

    /** Variante de respaldo: recodifica el audio a AAC si `-c:a copy` falla. */
    fun compressionWithAacAudio(
        input: File,
        output: File,
        preset: CompressionPreset
    ): List<String> = compression(input, output, preset).toMutableList().apply {
        val audio = indexOf("-c:a")
        if (audio >= 0 && audio + 1 < size) {
            this[audio + 1] = "aac"
            add(audio + 2, "-b:a")
            add(audio + 3, "128k")
        }
    }
}
