package com.tiktokdownloader.app.data

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Tope de seguridad por archivo descargado (2 GiB). */
internal const val MAX_DOWNLOAD_BYTES = 2L * 1024 * 1024 * 1024

/**
 * Descarga una URL permitida a un archivo local informando del progreso.
 *
 * Valida cada salto contra la lista blanca mediante [openTrustedDownload],
 * escribe con un búfer de 64 KiB y respeta la cancelación de la corrutina
 * borrando el archivo parcial.
 */
internal object SafeDownload {

    suspend fun download(
        url: String,
        allowedHosts: Set<String>,
        destination: File,
        requireHttps: Boolean = true,
        onProgress: (bytes: Long, total: Long) -> Unit = { _, _ -> }
    ): Long = withContext(Dispatchers.IO) {
        val parent = destination.parentFile
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw IOException("No se pudo crear la carpeta de descarga")
        }

        val connection = openTrustedDownload(
            url = url,
            allowedHosts = allowedHosts,
            requireHttps = requireHttps,
            operation = "descarga del archivo"
        )
        try {
            val declared = connection.contentLengthLong
            if (declared > MAX_DOWNLOAD_BYTES) {
                throw IOException("El archivo supera el tamaño máximo permitido")
            }
            var total = if (declared > 0) declared else 0L
            var written = 0L
            var lastReport = 0L

            FileOutputStream(destination).use { output ->
                connection.inputStream.use { input ->
                    val buffer = ByteArray(BUFFER_BYTES)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        written += read
                        if (written > MAX_DOWNLOAD_BYTES) {
                            throw IOException("El archivo supera el tamaño máximo permitido")
                        }
                        val now = System.nanoTime()
                        if (now - lastReport >= REPORT_INTERVAL_NANOS) {
                            onProgress(written, total)
                            lastReport = now
                        }
                    }
                }
            }

            if (total <= 0) total = written
            onProgress(written, total)
            written
        } catch (error: Throwable) {
            destination.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }

    private const val BUFFER_BYTES = 64 * 1024
    private const val REPORT_INTERVAL_NANOS = 200_000_000L
}
