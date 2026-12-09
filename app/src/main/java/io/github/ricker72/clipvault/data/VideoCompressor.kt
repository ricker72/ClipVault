package io.github.ricker72.clipvault.data

import android.content.Context
import com.yausername.ffmpeg.FFmpeg
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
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
 * Comprime videos ejecutando el binario FFmpeg incluido por
 * `youtubedl-android:ffmpeg`.
 *
 * La librería expone el binario como `libffmpeg.so` dentro de
 * `nativeLibraryDir` y desempaqueta sus dependencias en
 * `noBackupFilesDir/youtubedl-android/packages/ffmpeg/usr/lib`. Por eso se
 * ejecuta con [ProcessBuilder] y `LD_LIBRARY_PATH`: esta versión de la librería
 * no ofrece una API `execute` de alto nivel para FFmpeg.
 *
 * Usa H.264 con calidad constante (CRF) y copia directa de audio (-c:a copy)
 * para reducir el tamaño sin recodificar el audio.
 */
internal class VideoCompressor(private val context: Context) {

    /** Proceso en curso, si hay uno. [cancel] lo destruye. */
    @Volatile
    private var running: Process? = null

    /**
     * Comprime [inputFile] a [outputFile] usando [preset].
     *
     * [onProgress] recibe 0 f al empezar y 100 f al publicar una salida válida.
     * Plan B sustituye esos extremos por progreso real de FFmpeg.
     */
    suspend fun compress(
        inputFile: File,
        outputFile: File,
        preset: CompressionPreset,
        onProgress: (Float) -> Unit
    ): CompressionResult = withContext(Dispatchers.IO) {
        val originalBytes = inputFile.length()
        val binary = ensureBinary()
        val libDir = ffmpegLibDir()

        outputFile.parentFile?.mkdirs()
        if (outputFile.exists()) outputFile.delete()

        val command = listOf(binary.absolutePath) +
            FfmpegCommandBuilder.compression(inputFile, outputFile, preset)

        val builder = ProcessBuilder(command)
        builder.directory(context.cacheDir)
        builder.environment()["LD_LIBRARY_PATH"] = libDir.absolutePath
        // Un solo flujo evita bloqueos: FFmpeg no llena el buffer de stderr
        // mientras esperamos a que termine.
        builder.redirectErrorStream(true)

        onProgress(0f)

        val process = builder.start()
        running = process

        val output: String
        try {
            // readText() drena el flujo mientras el proceso vive; se llama
            // antes de waitFor() para no dejar al proceso sin lector.
            output = process.inputStream.bufferedReader().use { reader -> reader.readText() }
            process.waitFor()
        } finally {
            if (process.isAlive) {
                process.destroy()
                process.waitFor(2, TimeUnit.SECONDS)
            }
            if (running === process) running = null
        }

        if (!currentCoroutineContext().isActive) {
            throw CancellationException("Compresión cancelada")
        }

        val exit = process.exitValue()
        val tail = output.trim().takeLast(MAX_LOG_CHARS)
        if (exit != 0) {
            throw IOException("FFmpeg terminó con código $exit: $tail")
        }
        if (!outputFile.exists() || outputFile.length() == 0L) {
            throw IOException("FFmpeg no produjo un archivo válido: $tail")
        }

        val compressedBytes = outputFile.length()
        val saved = if (originalBytes > 0L) {
            ((originalBytes - compressedBytes).toDouble() / originalBytes * 100.0).toInt()
        } else {
            0
        }

        onProgress(100f)
        CompressionResult(originalBytes, compressedBytes, saved)
    }

    /**
     * Cancela el proceso en curso. Se llama antes de cancelar el `Job` para
     * que la lectura bloqueante del flujo termine al cerrarse el pipe.
     */
    fun cancel() {
        running?.destroy()
    }

    /** Ruta del binario FFmpeg; lo desempaqueta si aún no existe. */
    private fun ensureBinary(): File {
        val binary = File(context.applicationInfo.nativeLibraryDir, FFMPEG_BINARY)
        if (!binary.isFile) {
            // Fuerza la extracción de las librerías nativas del AAR.
            FFmpeg.getInstance().init(context)
        }
        if (!binary.isFile) {
            throw IOException("No se encontró el binario FFmpeg en ${binary.absolutePath}")
        }
        return binary
    }

    /** Directorio con las dependencias dinámicas que FFmpeg necesita enlazar. */
    private fun ffmpegLibDir(): File = File(context.noBackupFilesDir, FFMPEG_LIB_DIR)

    private companion object {
        private const val FFMPEG_BINARY = "libffmpeg.so"
        private const val FFMPEG_LIB_DIR = "youtubedl-android/packages/ffmpeg/usr/lib"
        private const val MAX_LOG_CHARS = 600
    }
}
