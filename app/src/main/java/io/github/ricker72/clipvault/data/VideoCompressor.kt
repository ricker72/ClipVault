package io.github.ricker72.clipvault.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Build
import com.yausername.ffmpeg.FFmpeg
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Comprime videos ejecutando el binario FFmpeg incluido por
 * `youtubedl-android:ffmpeg`.
 *
 * La librería expone el binario como `libffmpeg.so` dentro de
 * `nativeLibraryDir` y desempaqueta sus dependencias en
 * `noBackupFilesDir/youtubedl-android/packages/ffmpeg/usr/lib`. Por eso se
 * ejecuta con [ProcessBuilder] y `LD_LIBRARY_PATH`: esta versión de la librería
 * no ofrece una API `execute` de alto nivel.
 *
 * Usa H.264 con calidad constante (CRF), publica el resultado de forma atómica
 * y puede reemplazar el original dejando respaldo hasta que el nuevo archivo
 * está en su sitio.
 */
internal class VideoCompressor(private val context: Context) {

    /** Proceso en curso, si hay uno. [cancel] lo destruye. */
    @Volatile
    private var running: Process? = null

    /** Se activa al cancelar para distinguir cancelación de un fallo real. */
    @Volatile
    private var cancelled = false

    /**
     * Comprime [inputFile] a [outputFile].
     *
     * Con [replaceOriginal] = true el destino es el propio [inputFile]
     * (el ViewModel pasa `outputFile == inputFile`): se comprime a un temporal,
     * se aparta el original como respaldo, se publica el temporal y solo
     * entonces se borra el respaldo.
     *
     * [onProgress] recibe porcentajes reales de FFmpeg (0..99) y termina en
     * `100` únicamente cuando el archivo final es válido.
     */
    suspend fun compress(
        inputFile: File,
        outputFile: File,
        preset: CompressionPreset,
        replaceOriginal: Boolean = false,
        onProgress: (Float) -> Unit
    ): CompressionResult = withContext(Dispatchers.IO) {
        cancelled = false

        if (!inputFile.isFile) {
            throw IOException("No existe el video de entrada: ${inputFile.absolutePath}")
        }

        val target = if (replaceOriginal) inputFile else outputFile
        val dir = target.parentFile
            ?: throw IOException("El destino no tiene carpeta: ${target.absolutePath}")
        dir.mkdirs()

        val temp = File(dir, ".${target.nameWithoutExtension}.tmp.mp4")
        val backup = File(dir, ".${inputFile.name}.orig-backup")
        val originalBytes = inputFile.length()
        val duration = durationMs(inputFile)
        val binary = ensureBinary()
        val libDir = ffmpegLibDir()

        var published = false
        var publishingOutput = false

        try {
            if (temp.exists()) temp.delete()
            if (replaceOriginal && backup.exists()) backup.delete()

            onProgress(0f)

            var run = runCommand(
                binary = binary,
                libDir = libDir,
                args = FfmpegCommandBuilder.compression(inputFile, temp, preset),
                durationMs = duration,
                onProgress = onProgress
            )
            var usedAudioFallback = false

            if (run.exit != 0 && isAudioFailure(run.log)) {
                usedAudioFallback = true
                if (temp.exists()) temp.delete()
                onProgress(0f)
                run = runCommand(
                    binary = binary,
                    libDir = libDir,
                    args = FfmpegCommandBuilder.compressionWithAacAudio(inputFile, temp, preset),
                    durationMs = duration,
                    onProgress = onProgress
                )
            }

            currentCoroutineContext().ensureActive()
            if (cancelled) throw CancellationException("Compresión cancelada")

            if (run.exit != 0) {
                throw IOException("FFmpeg (${run.exit}): ${logTail(run.log)}")
            }
            if (!temp.isFile || temp.length() == 0L) {
                throw IOException("FFmpeg no produjo un archivo válido: ${logTail(run.log)}")
            }

            if (replaceOriginal) {
                publishReplacingOriginal(inputFile, temp, backup)
            } else {
                publishingOutput = true
                publish(temp, outputFile)
            }
            published = true

            val compressedBytes = target.length()
            onProgress(100f)
            CompressionResult(
                originalBytes = originalBytes,
                compressedBytes = compressedBytes,
                savedPercentage = savedPercentage(originalBytes, compressedBytes),
                usedAudioFallback = usedAudioFallback
            )
        } finally {
            running = null
            if (!published) {
                runCatching { temp.delete() }
                if (publishingOutput) runCatching { outputFile.delete() }
                if (replaceOriginal) runCatching { backup.delete() }
            }
            running = null
        }
    }

    /**
     * Cancela el proceso en curso: primero `destroy()` y, si sigue vivo tras
     * 500 ms, `destroyForcibly()` (solo API 26+) desde un hilo auxiliar
     * (no bloquea la UI). `waitFor(long, TimeUnit)` requiere API 26, que
     * supera el minSdk 24, así que se duerme el hilo auxiliar en su lugar.
     */
    fun cancel() {
        cancelled = true
        val process = running ?: return
        process.destroy()
        Thread {
            try {
                Thread.sleep(500)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    process.destroyForcibly()
                } else {
                    process.destroy()
                }
            } catch (_: InterruptedException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    process.destroyForcibly()
                } else {
                    process.destroy()
                }
            }
        }.apply { isDaemon = true }.start()
    }

    /** Ejecuta una pasada de FFmpeg y devuelve código de salida + stderr. */
    private suspend fun runCommand(
        binary: File,
        libDir: File,
        args: List<String>,
        durationMs: Long,
        onProgress: (Float) -> Unit
    ): CommandRun = coroutineScope {
        val builder = ProcessBuilder(listOf(binary.absolutePath) + args)
        builder.directory(context.cacheDir)
        builder.environment()["LD_LIBRARY_PATH"] = libDir.absolutePath
        builder.redirectErrorStream(false)

        val process = builder.start()
        running = process

        val lock = Any()
        val stderr = StringBuilder()

        val stderrJob = launch(Dispatchers.IO) {
            try {
                process.errorStream.bufferedReader().use { reader ->
                    val chunk = CharArray(4096)
                    while (true) {
                        val read = reader.read(chunk)
                        if (read < 0) break
                        synchronized(lock) {
                            stderr.append(chunk, 0, read)
                            if (stderr.length > MAX_LOG_CHARS) {
                                stderr.delete(0, stderr.length - MAX_LOG_CHARS)
                            }
                        }
                    }
                }
            } catch (_: IOException) {
                // El proceso se destruyó al cancelar; el código de salida manda.
            }
        }

        var lastPercent = -1
        try {
            process.inputStream.bufferedReader().useLines { lines ->
                for (line in lines) {
                    val percent = FfmpegProgress.percent(line, durationMs)
                    if (percent != null) {
                        val rounded = percent.toInt()
                        if (rounded != lastPercent) {
                            lastPercent = rounded
                            onProgress(rounded.toFloat())
                        }
                    }
                    if (FfmpegProgress.isEnd(line)) {
                        onProgress(100f)
                    }
                }
            }
        } catch (_: IOException) {
            // Igual que arriba: el flujo se cierra al destruir el proceso.
        }

        val exit = process.waitFor()
        stderrJob.join()

        if (cancelled) throw CancellationException("Compresión cancelada")

        val log = synchronized(lock) { stderr.toString() }
        CommandRun(exit, log)
    }

    /** Publica el temporal sin reemplazar el original. */
    private fun publish(temp: File, outputFile: File) {
        if (outputFile.exists()) outputFile.delete()
        if (!temp.renameTo(outputFile)) {
            try {
                temp.copyTo(outputFile, overwrite = true)
                temp.delete()
            } catch (e: Exception) {
                runCatching { outputFile.delete() }
                throw e
            }
        }
    }

    /**
     * Sustituye [original] por [temp] conservando el original como respaldo
     * hasta que el nuevo archivo está en su ruta. Si la publicación falla, el
     * respaldo vuelve a su sitio.
     */
    private fun publishReplacingOriginal(original: File, temp: File, backup: File) {
        if (backup.exists()) backup.delete()
        if (!original.renameTo(backup)) {
            throw IOException("No se pudo apartar el original: ${original.absolutePath}")
        }
        if (!temp.renameTo(original)) {
            val restored = backup.renameTo(original)
            throw IOException(
                if (restored) "No se pudo reemplazar el original; se restauró el respaldo"
                else "No se pudo reemplazar el original y el respaldo sigue en ${backup.absolutePath}"
            )
        }
        backup.delete()
    }

    /** Duración en milisegundos; `0` si el contenedor no la expone. */
    private fun durationMs(file: File): Long {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val retriever = MediaMetadataRetriever()
            return try {
                retriever.setDataSource(file.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
            } catch (_: Exception) {
                0L
            } finally {
                retriever.release()
            }
        }
        return MediaMetadataRetriever().use { retriever ->
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        }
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

    private fun isAudioFailure(log: String): Boolean {
        val lower = log.lowercase()
        return AUDIO_FAILURE_MARKERS.any { lower.contains(it) }
    }

    private fun logTail(log: String): String =
        log.trim().takeLast(TAIL_CHARS).ifBlank { "sin salida de FFmpeg" }

    private data class CommandRun(val exit: Int, val log: String)

    private companion object {
        private const val FFMPEG_BINARY = "libffmpeg.so"
        private const val FFMPEG_LIB_DIR = "youtubedl-android/packages/ffmpeg/usr/lib"
        private const val MAX_LOG_CHARS = 32 * 1024
        private const val TAIL_CHARS = 600

        private val AUDIO_FAILURE_MARKERS = listOf(
            "codec not currently supported",
            "could not write header",
            "invalid argument",
            "audio codec"
        )
    }
}
