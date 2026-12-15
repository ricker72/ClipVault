package io.github.ricker72.clipvault.data.facebook

import io.github.ricker72.clipvault.data.FACEBOOK_PAGE_AGENT
import io.github.ricker72.clipvault.data.VideoQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Descarga directa de medios de Facebook usando HttpURLConnection.
 *
 * Streamea el archivo al almacenamiento de la app en chunks de 8 KB
 * con reporte de progreso. No re-codifica el contenido.
 */
internal object FacebookDownloader {

    private const val CONNECT_TIMEOUT_MS = 30_000
    private const val READ_TIMEOUT_MS = 60_000
    private const val CHUNK_SIZE = 8192 // 8 KB

    /**
     * Descarga un archivo desde una URL directa.
     *
     * @param url URL directa del medio (MP4, WebM, JPG, PNG, etc.)
     * @param destFile Archivo de destino (se crea si no existe)
     * @param headers Cabeceras HTTP adicionales (Referer, Cookie, etc.)
     * @param onProgress Callback (bytesLeidos, totalBytes) invocado por chunk
     * @return DownloadResult.Success con la ruta, o Failure con el error
     */
    suspend fun download(
        url: String,
        destFile: File,
        headers: Map<String, String> = emptyMap(),
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): DownloadResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        var bytesRead = 0L

        try {
            connection = openConnection(url)
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.setRequestProperty("User-Agent", FACEBOOK_PAGE_AGENT)
            connection.setRequestProperty("Accept", "*/*")
            connection.setRequestProperty("Accept-Encoding", "identity")
            headers.forEach { (key, value) -> connection.setRequestProperty(key, value) }

            // Permitir que el servidor responda con 206 Partial Content si se reanuda
            connection.instanceFollowRedirects = true

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                return@withContext DownloadResult.Failure(
                    reason = "HTTP $responseCode: ${connection.responseMessage}",
                    cause = IOException("HTTP $responseCode")
                )
            }

            val contentLength = connection.contentLengthLong.takeIf { it > 0 } ?: -1L

            destFile.parentFile?.mkdirs()
            val output = destFile.outputStream()
            val input = connection.inputStream.buffered()

            val buffer = ByteArray(CHUNK_SIZE)
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                output.write(buffer, 0, read)
                bytesRead += read
                if (contentLength > 0) {
                    onProgress(bytesRead, contentLength)
                }
            }

            output.flush()
            output.close()
            input.close()

            if (contentLength > 0 && bytesRead != contentLength) {
                destFile.delete()
                return@withContext DownloadResult.Failure(
                    reason = "Descarga incompleta: $bytesRead de $contentLength bytes",
                    cause = IOException("Incomplete download")
                )
            }

            DownloadResult.Success(
                filePath = destFile.absolutePath,
                quality = extractQualityFromUrl(url)
            )

        } catch (e: IOException) {
            destFile.delete()
            DownloadResult.Failure(reason = e.message ?: "Error de E/S", cause = e)
        } catch (e: Exception) {
            destFile.delete()
            DownloadResult.Failure(reason = "Error inesperado: ${e.message}", cause = e)
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Descarga el mejor medio disponible de un FacebookMedia.
     *
     * - VIDEO/REEL/STORY: selecciona la mayor calidad (o la solicitada)
     * - IMAGE: descarga la primera imagen
     * - CAROUSEL: descarga todas las imágenes secuencialmente en el directorio
     *
     * @param media Modelo FacebookMedia con las URLs disponibles
     * @param destDir Directorio de destino
     * @param quality Nivel de calidad solicitado (null = mejor disponible)
     * @param onProgress Callback de progreso (bytesLeidos, totalBytes)
     * @return DownloadResult con la ruta del archivo o directorio
     */
    suspend fun downloadBest(
        media: FacebookMedia,
        destDir: File,
        quality: QualityLevel? = null,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): DownloadResult = withContext(Dispatchers.IO) {
        destDir.mkdirs()

        return@withContext when (media.type) {
            FacebookMediaType.VIDEO, FacebookMediaType.REEL, FacebookMediaType.STORY -> {
                val selectedQuality = selectVideoQuality(media.videoQualities, quality)
                if (selectedQuality == null) {
                    DownloadResult.Failure(reason = "No hay calidades de vídeo disponibles")
                } else {
                    val ext = selectedQuality.videoUrl.substringAfterLast('.', "").lowercase()
                    val fileName = sanitizeFileName("${media.title}.$ext")
                    val destFile = File(destDir, fileName)
                    val headers = buildHeaders(media.sourceUrl)
                    download(selectedQuality.videoUrl, destFile, headers, onProgress)
                }
            }

            FacebookMediaType.IMAGE -> {
                val imageUrl = media.imageUrls.firstOrNull()
                if (imageUrl == null) {
                    DownloadResult.Failure(reason = "No hay imágenes disponibles")
                } else {
                    val ext = extractExtension(imageUrl)
                    val fileName = sanitizeFileName("${media.title}.$ext")
                    val destFile = File(destDir, fileName)
                    val headers = buildHeaders(media.sourceUrl)
                    download(imageUrl, destFile, headers, onProgress)
                }
            }

            FacebookMediaType.CAROUSEL -> {
                if (media.imageUrls.isEmpty()) {
                    DownloadResult.Failure(reason = "Carrusel sin imágenes")
                } else {
                    var lastResult: DownloadResult = DownloadResult.Failure(reason = "Sin descargas")
                    var successCount = 0
                    media.imageUrls.forEachIndexed { index, imageUrl ->
                        val ext = extractExtension(imageUrl)
                        val fileName = sanitizeFileName("${media.title}_${index + 1}.$ext")
                        val destFile = File(destDir, fileName)
                        val headers = buildHeaders(media.sourceUrl)
                        val result = download(imageUrl, destFile, headers, onProgress)
                        if (result is DownloadResult.Success) {
                            successCount++
                            lastResult = result
                        } else {
                            lastResult = result
                        }
                    }
                    if (successCount > 0) {
                        DownloadResult.Success(
                            filePath = destDir.absolutePath,
                            quality = "Carrusel ($successCount imágenes)"
                        )
                    } else {
                        lastResult
                    }
                }
            }
        }
    }

    private fun selectVideoQuality(qualities: List<VideoQuality>, requested: QualityLevel?): VideoQuality? {
        if (qualities.isEmpty()) return null

        // Si no se especifica calidad, tomar la mayor
        if (requested == null) return qualities.maxByOrNull { it.height }

        // Buscar la calidad que coincida o la más cercana sin pasar de la solicitada
        val targetHeight = requested.height
        return qualities
            .filter { it.height <= targetHeight && it.height > 0 }
            .maxByOrNull { it.height }
            ?: qualities.minByOrNull { abs(it.height - targetHeight) }
    }

    private fun buildHeaders(sourceUrl: String): Map<String, String> {
        return mapOf(
            "Referer" to sourceUrl,
            "Origin" to "https://www.facebook.com"
        )
    }

    private fun extractQualityFromUrl(url: String): String {
        val lower = url.lowercase()
        return when {
            lower.contains("1080") || lower.contains("hd") -> "HD 1080p"
            lower.contains("720") -> "HD 720p"
            lower.contains("480") -> "SD 480p"
            lower.contains("240") -> "Low 240p"
            else -> "Video"
        }
    }

    private fun extractExtension(url: String): String {
        val path = URL(url).path
        val ext = path.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "jpg", "jpeg", "png", "webp", "heic", "heif", "mp4", "webm" -> ext
            else -> "jpg"
        }
    }

    private fun sanitizeFileName(name: String): String {
        return name
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(200)
    }

    private fun openConnection(urlString: String): HttpURLConnection {
        return URL(urlString).openConnection() as HttpURLConnection
    }
}