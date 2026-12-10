package io.github.ricker72.clipvault.data

import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import io.github.ricker72.clipvault.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Resolvedor basado en yt-dlp con resiliencia anti-bloqueo.
 *
 * Configura opciones seguras comunes; para YouTube aplica extractor-args/User-Agent
 * específicos. Ante errores de extractor dispara [YtDlpUpdater.forceUpdateIfNeeded]
 * y reintenta una vez antes de reportar fallo.
 */
internal class YtDlpMediaResolver(
    private val updater: YtDlpUpdater?
) : PlatformResolver {

    override suspend fun resolve(url: String): DownloadMedia = withContext(Dispatchers.IO) {
        val parsed = tryParse(url)
        if (parsed.isUsable) return@withContext parsed

        // Fallo de extracción: intentar actualizar yt-dlp y reintentar una vez.
        val updated = updater?.forceUpdateIfNeeded() ?: false
        if (updated) {
            val retry = tryParse(url)
            if (retry.isUsable) return@withContext retry
        }

        throw localizedException(R.string.error_no_downloadable_media)
    }

    private fun tryParse(url: String): DownloadMedia {
        val request = YoutubeDLRequest(url).apply {
            addOption("--dump-json")
            addOption("--skip-download")
            addOption("--no-check-certificates")
            addOption("--no-warnings")
            addOption("--no-call-home")
            addOption("--no-check-formats")
            if (detectPlatform(url) == Platform.YOUTUBE) {
                // Clientes alternativos de YouTube para evitar throttling y firmas.
                addOption("--extractor-args", "youtube:player_client=android_vr,web_safari")
                // User-Agent moderno para evitar bloqueos por agente obsoleto.
                addOption("--user-agent", "com.google.android.youtube/19.31.37 (Linux; U; Android 14) gzip")
            }
        }

        val processId = "resolve-info-${UUID.randomUUID()}"
        val output = StringBuilder()
        YoutubeDL.getInstance().execute(request, processId) { _, _, line ->
            if (!line.isNullOrBlank()) {
                if (output.isNotEmpty()) output.append('\n')
                output.append(line.trim())
            }
        }

        return parseYtDlpJson(selectJsonPayload(output.toString()))
    }

    private fun selectJsonPayload(output: String): String {
        if (output.isBlank()) return ""
        val lines = output.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val candidate = lines.asReversed().firstOrNull { it.startsWith("{") && it.endsWith("}") }
        return candidate ?: output.trim()
    }

    private fun parseYtDlpJson(json: String): DownloadMedia {
        if (json.isBlank()) {
            return DownloadMedia()
        }

        val title = jsonString(json, "title")
        val uploader = jsonString(json, "uploader") ?: jsonString(json, "creator")
        val durationSeconds = jsonLong(json, "duration") ?: 0L
        val thumbnail = jsonString(json, "thumbnail")

        val formatsArray = findJsonArray(json, "formats") ?: return DownloadMedia(
            previewUrl = thumbnail,
            posterUrl = thumbnail,
            title = title,
            author = uploader,
            duration = formatDuration(durationSeconds)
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
                fps = jsonInt(raw, "fps")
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
            return DownloadMedia()
        }

        videoFormats.sortByDescending { it.height }
        val uniqueVideo = videoFormats.distinctBy { it.height }

        val qualities = mutableListOf<VideoQuality>()
        for (vf in uniqueVideo) {
            if (vf.acodec != "none") {
                qualities += VideoQuality(
                    label = if (vf.height > 0) "${vf.height}p" else "Video",
                    height = vf.height,
                    videoUrl = vf.url,
                    audioUrl = null,
                    sizeBytes = vf.filesize
                )
            } else if (bestAudio != null) {
                qualities += VideoQuality(
                    label = if (vf.height > 0) "${vf.height}p" else "Video",
                    height = vf.height,
                    videoUrl = vf.url,
                    audioUrl = bestAudio.url,
                    sizeBytes = vf.filesize + bestAudio.filesize
                )
            }
        }

        if (qualities.isEmpty() && bestAudio != null) {
            return DownloadMedia(
                previewUrl = thumbnail,
                posterUrl = thumbnail,
                mp3Url = bestAudio.url,
                audioExtension = bestAudio.ext,
                title = title,
                author = uploader,
                duration = formatDuration(durationSeconds),
                videoQualities = emptyList()
            )
        }

        val bestVideo = uniqueVideo.firstOrNull()
        return DownloadMedia(
            videoUrl = qualities.firstOrNull()?.videoUrl,
            previewUrl = bestVideo?.url ?: thumbnail,
            posterUrl = thumbnail,
            mp3Url = bestAudio?.url,
            audioExtension = bestAudio?.ext ?: "m4a",
            title = title,
            author = uploader,
            duration = formatDuration(durationSeconds),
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
