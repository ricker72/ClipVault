package io.github.ricker72.clipvault.data

import androidx.annotation.StringRes
import io.github.ricker72.clipvault.R
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Resolvedor basado en yt-dlp (vía youtubedl-android) para TikTok, YouTube y
 * Facebook.
 *
 * A diferencia del scraping de ssstik.io o fdownloader.net, yt-dlp se
 * auto-actualiza y está mantenido activamente por la comunidad. Cuando un sitio
 * rota sus algoritmos, basta con actualizar el binario de Python sin republicar
 * el APK.
 *
 * Consulta metadatos con `--dump-json --skip-download` (no descarga nada) y
 * devuelve las URLs directas de los formatos disponibles para que la app
 * gestione la descarga con su propio `SafeDownload` / `HdDownloadService`.
 */
internal class YtDlpResolver : PlatformResolver {

    override suspend fun resolve(url: String): DownloadMedia = withContext(Dispatchers.IO) {
        val json = extractJsonInfo(url)
        if (json.isBlank()) {
            throw localizedException(R.string.error_no_downloadable_media)
        }
        parseYtDlpJson(json)
    }

    /** Ejecuta yt-dlp en modo información (sin descarga) y devuelve el JSON de salida. */
    private fun extractJsonInfo(url: String): String {
        var jsonOutput = ""
        val request = YoutubeDLRequest(url).apply {
            addOption("--dump-json")
            addOption("--skip-download")
            addOption("--no-mtime")
            addOption("--no-warnings")
        }
        YoutubeDL.getInstance().execute(request, "resolve") { _, _, line ->
            if (line.isNotBlank()) jsonOutput = line
        }
        return jsonOutput.trim()
    }

    /** Parsea el JSON `--dump-json` de yt-dlp y construye [DownloadMedia]. */
    private fun parseYtDlpJson(json: String): DownloadMedia {
        val title = jsonString(json, "title")
        val uploader = jsonString(json, "uploader") ?: jsonString(json, "creator")
        val durationSeconds = jsonLong(json, "duration") ?: 0L
        val thumbnail = jsonString(json, "thumbnail")

        val duration = formatDuration(durationSeconds)

        // Extrae el array de formatos.
        val formatsArray = findJsonArray(json, "formats") ?: return DownloadMedia(
            previewUrl = thumbnail,
            posterUrl = thumbnail,
            title = title,
            author = uploader,
            duration = duration
        )

        val formatObjects = splitJsonObjects(formatsArray)
        val videoFormats = mutableListOf<YtDlpFormat>()
        var bestAudio: YtDlpFormat? = null

        for (raw in formatObjects) {
            val vcodec = jsonString(raw, "vcodec") ?: "none"
            val acodec = jsonString(raw, "acodec") ?: "none"
            val ext = jsonString(raw, "ext") ?: ""
            val urlStr = jsonString(raw, "url") ?: continue
            val height = jsonInt(raw, "height")
            val width = jsonInt(raw, "width")
            val filesize = jsonLong(raw, "filesize") ?: 0L
            val tbr = jsonLong(raw, "tbr") ?: 0L
            val fps = jsonInt(raw, "fps")

            val format = YtDlpFormat(
                formatId = jsonString(raw, "format_id") ?: "",
                ext = ext,
                url = urlStr,
                vcodec = vcodec,
                acodec = acodec,
                height = height,
                width = width,
                filesize = filesize,
                tbr = tbr,
                fps = fps
            )

            when {
                vcodec != "none" && height > 0 -> videoFormats += format
                vcodec == "none" && acodec != "none" -> {
                    if (bestAudio == null || format.tbr > bestAudio.tbr) {
                        bestAudio = format
                    }
                }
            }
        }

        if (videoFormats.isEmpty() && bestAudio == null) {
            throw localizedException(R.string.error_no_downloadable_media)
        }

        // Ordena video por altura descendente, elimina duplicados de altura.
        videoFormats.sortByDescending { it.height }
        val uniqueVideo = videoFormats.distinctBy { it.height }

        // Construye calidades: video progresivo (con audio embebido) primero,
        // luego video adaptativo + mejor audio por separado (requiere mux).
        val qualities = mutableListOf<VideoQuality>()
        for (vf in uniqueVideo) {
            if (vf.acodec != "none") {
                // Progresivo: vídeo y audio en un solo archivo.
                qualities += VideoQuality(
                    label = if (vf.height > 0) "${vf.height}p" else "Video",
                    height = vf.height,
                    videoUrl = vf.url,
                    audioUrl = null,
                    sizeBytes = vf.filesize
                )
            } else if (bestAudio != null) {
                // Adaptativo: vídeo sin audio, se une con la mejor pista AAC.
                qualities += VideoQuality(
                    label = if (vf.height > 0) "${vf.height}p" else "Video",
                    height = vf.height,
                    videoUrl = vf.url,
                    audioUrl = bestAudio.url,
                    sizeBytes = vf.filesize + bestAudio.filesize
                )
            }
        }

        // Si solo hay audio (sin vídeo), devolver al menos eso.
        if (qualities.isEmpty() && bestAudio != null) {
            return DownloadMedia(
                previewUrl = thumbnail,
                posterUrl = thumbnail,
                mp3Url = bestAudio.url,
                audioExtension = bestAudio.ext,
                title = title,
                author = uploader,
                duration = duration,
                videoQualities = emptyList()
            )
        }

        val bestVideo = uniqueVideo.firstOrNull()
        val previewUrl = bestVideo?.url ?: thumbnail
        val posterUrl = thumbnail

        return DownloadMedia(
            videoUrl = qualities.firstOrNull()?.videoUrl,
            previewUrl = previewUrl,
            posterUrl = posterUrl,
            mp3Url = bestAudio?.url,
            audioExtension = bestAudio?.ext ?: "m4a",
            title = title,
            author = uploader,
            duration = duration,
            videoWidth = bestVideo?.width ?: 0,
            videoHeight = bestVideo?.height ?: 0,
            videoQualities = qualities
        )
    }

    private fun formatDuration(seconds: Long): String? {
        if (seconds <= 0) return null
        val hours = seconds / 3_600
        val minutes = (seconds % 3_600) / 60
        val remaining = seconds % 60
        return if (hours > 0) {
            "$hours:${minutes.toString().padStart(2, '0')}:${remaining.toString().padStart(2, '0')}"
        } else {
            "$minutes:${remaining.toString().padStart(2, '0')}"
        }
    }
}

/** Formato extraído del JSON `--dump-json` de yt-dlp. */
internal data class YtDlpFormat(
    val formatId: String,
    val ext: String,
    val url: String,
    val vcodec: String,
    val acodec: String,
    val height: Int,
    val width: Int,
    val filesize: Long,
    val tbr: Long,
    val fps: Int
)
