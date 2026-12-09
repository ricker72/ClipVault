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
     * del audio, sin tocar la calidad del audio original.
     *
     * `-hide_banner`, `-nostdin` y `-y` van antes de `-i` para que la salida sea
     * determinista y FFmpeg no espere entrada interactiva.
     */
    fun compression(
        input: File,
        output: File,
        preset: CompressionPreset
    ): List<String> = listOf(
        "-hide_banner",
        "-nostdin",
        "-y",
        "-i", input.absolutePath,
        "-c:v", "libx264",
        "-crf", preset.crf.toString(),
        "-preset", "medium",
        "-pix_fmt", "yuv420p",
        "-c:a", "copy",
        "-movflags", "+faststart",
        output.absolutePath
    )
}
