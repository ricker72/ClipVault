package io.github.ricker72.clipvault.data

import android.content.Context
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Perfiles de compresión con valor CRF (menor = mejor calidad, mayor archivo). */
enum class CompressionPreset(val crf: Int) {
    HIGH_FIDELITY_CRF_20(20),
    BALANCED_CRF_23(23),
    MAXIMUM_SAVING_CRF_26(26)
}

/** Resultado de una compresión de video. */
data class CompressionResult(
    val originalBytes: Long,
    val compressedBytes: Long,
    val savedPercentage: Int
)

/**
 * Comprime videos usando FFmpeg (incluido en youtubedl-android:ffmpeg).
 *
 * Usa códec H.264 con calidad constante (CRF) y copia directa de audio (-c:a copy)
 * para reducir el tamaño del archivo sin alterar la calidad visual ni el audio.
 */
internal class VideoCompressor(private val context: Context) {

    /**
     * Comprime [inputFile] a [outputFile] usando [preset].
     *
     * El callback [onProgress] recibe el porcentaje de progreso (0f a 100f).
     */
    suspend fun compress(
        inputFile: File,
        outputFile: File,
        preset: CompressionPreset,
        onProgress: (Float) -> Unit
    ): CompressionResult = withContext(Dispatchers.IO) {
        val originalBytes = inputFile.length()

        val command = buildCommand(inputFile, outputFile, preset)

        // Ejecutar FFmpeg con el comando construido
        val processId = "compress_${System.currentTimeMillis()}"
        com.yausername.ffmpeg.FFmpeg.getInstance().execute(command, processId)

        val compressedBytes = outputFile.length()
        val saved = if (originalBytes > 0L) {
            ((originalBytes - compressedBytes).toDouble() / originalBytes * 100.0).toInt()
        } else {
            0
        }
        CompressionResult(originalBytes, compressedBytes, saved)
    }

    /** Cancela un proceso de compresión en curso por su ID. */
    fun cancel(processId: String) {
        com.yausername.ffmpeg.FFmpeg.getInstance().kill(processId)
    }

    /** Construye el comando de FFmpeg para compresión con CRF y copia de audio. */
    private fun buildCommand(inputFile: File, outputFile: File, preset: CompressionPreset): Array<String> {
        return arrayOf(
            "-i", inputFile.absolutePath,
            "-c:v", "libx264",
            "-crf", preset.crf.toString(),
            "-preset", "medium",
            "-pix_fmt", "yuv420p",
            "-c:a", "copy",
            "-movflags", "+faststart",
            "-y",
            outputFile.absolutePath
        )
    }
}
