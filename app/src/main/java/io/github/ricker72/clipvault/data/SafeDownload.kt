package io.github.ricker72.clipvault.data

import androidx.annotation.StringRes
import io.github.ricker72.clipvault.R
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Tope de seguridad por archivo descargado (2 GiB). */
internal const val MAX_DOWNLOAD_BYTES = 2L * 1024 * 1024 * 1024

/** Umbral a partir del cual tiene sentido usar multi-conexion (1 MiB). */
private const val MULTI_RANGE_THRESHOLD = 1L * 1024 * 1024

/** Numero de conexiones paralelas por defecto. */
private const val DEFAULT_CONNECTIONS = 4

/**
 * Descarga una URL permitida a un archivo local informando del progreso.
 *
 * - Valida cada salto contra la lista blanca mediante [openTrustedDownload].
 * - Si el servidor soporta Range y el archivo es > 1 MiB, usa multi-conexion.
 * - Si no, cae a descarga simple de un solo stream.
 * - Respeta la cancelacion de la corrutina borrando el archivo parcial.
 */
internal object SafeDownload {

    suspend fun download(
        url: String,
        allowedHosts: Set<String>,
        destination: File,
        requireHttps: Boolean = true,
        connections: Int = DEFAULT_CONNECTIONS,
        headers: Map<String, String> = mediaRequestHeaders(url),
        onProgress: (bytes: Long, total: Long) -> Unit = { _, _ -> }
    ): Long = withContext(Dispatchers.IO) {
        val parent = destination.parentFile
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw localizedException(R.string.error_create_download_directory)
        }
        if (destination.exists()) destination.delete()

        val (totalSize, supportsRange) = probe(url, allowedHosts, requireHttps, headers)

        if (totalSize > MAX_DOWNLOAD_BYTES) {
            throw localizedException(R.string.error_file_too_large)
        }

        if (totalSize >= MULTI_RANGE_THRESHOLD && supportsRange && connections > 1) {
            multiRangeDownload(
                url = url,
                allowedHosts = allowedHosts,
                destination = destination,
                totalSize = totalSize,
                connections = connections,
                requireHttps = requireHttps,
                headers = headers,
                onProgress = onProgress
            )
        } else {
            simpleDownload(
                url = url,
                allowedHosts = allowedHosts,
                destination = destination,
                requireHttps = requireHttps,
                headers = headers,
                knownTotal = totalSize.takeIf { it > 0 },
                useRange = supportsRange,
                onProgress = onProgress
            )
        }
    }

    /**
     * Sondea tamano y soporte Range con un GET de un solo byte.
     *
     * Algunos CDN (por ejemplo el de YouTube) responden `403` a un GET sin
     * `Range` en las pistas adaptativas, pero `206` cuando se pide un rango.
     * Por eso la sonda pide `bytes=0-0` y lee el total de `Content-Range`.
     * Si el servidor no soporta rangos, el `HEAD` queda como respaldo.
     */
    private fun probe(
        url: String,
        allowedHosts: Set<String>,
        requireHttps: Boolean,
        headers: Map<String, String>
    ): Pair<Long, Boolean> {
        probeWithRange(url, allowedHosts, requireHttps, headers)?.let { return it }
        return probeWithHead(url, allowedHosts, requireHttps, headers)
    }

    private fun probeWithRange(
        url: String,
        allowedHosts: Set<String>,
        requireHttps: Boolean,
        headers: Map<String, String>
    ): Pair<Long, Boolean>? {
        return try {
            val connection = openTrustedConnection(
                initialUrl = url,
                allowHost = { host -> AllowedHosts.hostMatches(host, allowedHosts) },
                configure = {
                    requestMethod = "GET"
                    headers.forEach { (name, value) -> setRequestProperty(name, value) }
                    setRequestProperty("Range", "bytes=0-0")
                    setRequestProperty("Accept-Encoding", "identity")
                },
                maxRedirects = 3,
                requireHttps = requireHttps,
                acceptedCodes = setOf(
                    java.net.HttpURLConnection.HTTP_OK,
                    java.net.HttpURLConnection.HTTP_PARTIAL
                ),
                operation = "sonda de tamano"
            )
            try {
                val code = connection.responseCode
                val totalFromRange = connection.getHeaderField("Content-Range")
                    ?.substringAfterLast('/')
                    ?.trim()
                    ?.toLongOrNull()
                val declared = connection.contentLengthLong
                val total = when {
                    totalFromRange != null && totalFromRange > 0 -> totalFromRange
                    code == java.net.HttpURLConnection.HTTP_OK && declared > 0 -> declared
                    else -> -1L
                }
                if (total <= 0) return null
                val acceptRanges = connection.getHeaderField("Accept-Ranges")
                    ?.equals("bytes", ignoreCase = true) == true
                total to (code == java.net.HttpURLConnection.HTTP_PARTIAL || acceptRanges)
            } finally {
                connection.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun probeWithHead(
        url: String,
        allowedHosts: Set<String>,
        requireHttps: Boolean,
        headers: Map<String, String>
    ): Pair<Long, Boolean> {
        return try {
            val connection = openTrustedConnection(
                initialUrl = url,
                allowHost = { host -> AllowedHosts.hostMatches(host, allowedHosts) },
                configure = {
                    requestMethod = "HEAD"
                    headers.forEach { (name, value) -> setRequestProperty(name, value) }
                    setRequestProperty("Accept-Encoding", "identity")
                },
                maxRedirects = 3,
                requireHttps = requireHttps,
                acceptedCodes = setOf(
                    java.net.HttpURLConnection.HTTP_OK,
                    java.net.HttpURLConnection.HTTP_PARTIAL
                ),
                operation = "sonda de tamano"
            )
            try {
                val length = connection.contentLengthLong
                val acceptRanges = connection.getHeaderField("Accept-Ranges")
                    ?.equals("bytes", ignoreCase = true) == true
                val supports = acceptRanges || (length >= MULTI_RANGE_THRESHOLD)
                length to supports
            } finally {
                connection.disconnect()
            }
        } catch (_: Exception) {
            -1L to false
        }
    }

    private suspend fun multiRangeDownload(
        url: String,
        allowedHosts: Set<String>,
        destination: File,
        totalSize: Long,
        connections: Int,
        requireHttps: Boolean,
        headers: Map<String, String>,
        onProgress: (Long, Long) -> Unit
    ): Long = coroutineScope {
        RandomAccessFile(destination, "rw").use { it.setLength(totalSize) }

        val partSize = totalSize / connections
        val downloaded = AtomicLong(0L)
        val lastReportNanos = AtomicLong(0L)

        val jobs = (0 until connections).map { index ->
            async(Dispatchers.IO) {
                val start = index * partSize
                val end = if (index == connections - 1) totalSize - 1 else (start + partSize - 1)
                downloadRange(
                    url = url,
                    allowedHosts = allowedHosts,
                    destination = destination,
                    start = start,
                    end = end,
                    requireHttps = requireHttps,
                    headers = headers
                ) { chunk ->
                    val current = downloaded.addAndGet(chunk)
                    if (current > MAX_DOWNLOAD_BYTES) {
                        throw localizedException(R.string.error_file_too_large)
                    }
                    val now = System.nanoTime()
                    val prev = lastReportNanos.get()
                    if (now - prev >= REPORT_INTERVAL_NANOS &&
                        lastReportNanos.compareAndSet(prev, now)
                    ) {
                        onProgress(current, totalSize)
                    }
                }
            }
        }

        try {
            jobs.awaitAll()
            onProgress(totalSize, totalSize)
            totalSize
        } catch (error: Throwable) {
            destination.delete()
            throw error
        }
    }

    private suspend fun downloadRange(
        url: String,
        allowedHosts: Set<String>,
        destination: File,
        start: Long,
        end: Long,
        requireHttps: Boolean,
        headers: Map<String, String>,
        onChunk: (Long) -> Unit
    ) {
        val connection = openTrustedDownload(
            url = url,
            allowedHosts = allowedHosts,
            headers = headers + mapOf("Range" to "bytes=$start-$end"),
            requireHttps = requireHttps,
            operation = "rango $start-$end"
        )
        try {
            val code = connection.responseCode
            if (code != 206 && code != 200) {
                throw localizedException(R.string.error_range_failed, code)
            }
            connection.inputStream.use { input ->
                RandomAccessFile(destination, "rw").use { raf ->
                    raf.seek(start)
                    val buffer = ByteArray(BUFFER_BYTES)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        raf.write(buffer, 0, read)
                        onChunk(read.toLong())
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun simpleDownload(
        url: String,
        allowedHosts: Set<String>,
        destination: File,
        requireHttps: Boolean,
        headers: Map<String, String>,
        knownTotal: Long?,
        useRange: Boolean,
        onProgress: (Long, Long) -> Unit
    ): Long {
        val requestHeaders = if (useRange) {
            headers + ("Range" to "bytes=0-")
        } else {
            headers
        }
        val connection = openTrustedDownload(
            url = url,
            allowedHosts = allowedHosts,
            headers = requestHeaders,
            requireHttps = requireHttps,
            operation = "descarga del archivo"
        )
        return try {
            val declared = connection.contentLengthLong
            if (declared > MAX_DOWNLOAD_BYTES) {
                throw localizedException(R.string.error_file_too_large)
            }
            var total = when {
                declared > 0 -> declared
                knownTotal != null && knownTotal > 0 -> knownTotal
                else -> 0L
            }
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
                            throw localizedException(R.string.error_file_too_large)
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
