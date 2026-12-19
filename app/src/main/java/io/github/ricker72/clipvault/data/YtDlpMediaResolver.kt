package io.github.ricker72.clipvault.data

import android.util.Log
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

    companion object {
        private const val TAG = "YtDlpMediaResolver"
    }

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
        val platform = detectPlatform(url)
        val request = YoutubeDLRequest(url).apply {
            addOption("--dump-json")
            addOption("--skip-download")
            addOption("--no-check-certificates")
            addOption("--no-warnings")
            addOption("--no-call-home")
            addOption("--no-check-formats")
            when (platform) {
                Platform.YOUTUBE -> {
                    // Clientes alternativos de YouTube para evitar throttling y firmas.
                    addOption("--extractor-args", "youtube:player_client=android_vr,web_safari")
                    // User-Agent moderno para evitar bloqueos por agente obsoleto.
                    addOption("--user-agent", "com.google.android.youtube/19.31.37 (Linux; U; Android 14) gzip")
                }
                Platform.FACEBOOK -> {
                    // User-Agent de escritorio para evitar la página intersticial móvil
                    // y obtener las URLs HD completas (browser_native_hd_url, etc.).
                    addOption("--user-agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36")
                    // Extractor args para Facebook (yt-dlp 0.18+)
                    addOption("--extractor-args", "facebook:skip_download=true")
                    // TODO: Add cookies support via --cookies or --cookies-from-browser when user provides them
                }
                Platform.TIKTOK -> {
                    // User-Agent de escritorio + Referer requerido por TikTok para evitar 403/bloqueos.
                    addOption("--user-agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36")
                    addOption("--referer", "https://www.tiktok.com/")
                    // Extractor args para TikTok (yt-dlp 0.18+)
                    addOption("--extractor-args", "tiktok:webpage_download=true")
                    // TODO: Add cookies support via --cookies or --cookies-from-browser when user provides them
                }
                else -> {
                    // No platform-specific options for other platforms
                }
            }
        }

        Log.d(TAG, "Resolving URL with yt-dlp: $url (platform: $platform)")
        Log.d(TAG, "yt-dlp request options configured for $platform")

        val processId = "resolve-info-${UUID.randomUUID()}"
        val output = StringBuilder()
        YoutubeDL.getInstance().execute(request, processId) { _, _, line ->
            if (!line.isNullOrBlank()) {
                if (output.isNotEmpty()) output.append('\n')
                output.append(line.trim())
            }
        }

        val rawOutput = output.toString()
        Log.d(TAG, "yt-dlp raw output length: ${rawOutput.length} chars")
        if (rawOutput.isNotBlank()) {
            // Log first 500 chars of output for debugging
            Log.d(TAG, "yt-dlp output preview: ${rawOutput.take(500)}")
        } else {
            Log.w(TAG, "yt-dlp produced empty output for: $url")
        }

        val jsonPayload = selectJsonPayload(rawOutput)
        Log.d(TAG, "Selected JSON payload length: ${jsonPayload.length} chars")
        if (jsonPayload.isNotBlank()) {
            Log.d(TAG, "JSON payload preview: ${jsonPayload.take(500)}")
        } else {
            Log.w(TAG, "No valid JSON payload found in yt-dlp output for: $url")
        }

        return parseYtDlpJson(jsonPayload, platform)
    }

    private fun selectJsonPayload(output: String): String {
        if (output.isBlank()) return ""
        val lines = output.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val candidate = lines.asReversed().firstOrNull { it.startsWith("{") && it.endsWith("}") }
        return candidate ?: output.trim()
    }

    internal fun parseYtDlpJson(json: String, platform: Platform?): DownloadMedia {
        if (json.isBlank()) {
            Log.w(TAG, "parseYtDlpJson: Empty JSON, returning empty DownloadMedia")
            return DownloadMedia()
        }

        val title = jsonString(json, "title")
        val uploader = jsonString(json, "uploader") ?: jsonString(json, "creator")
        val durationSeconds = jsonLong(json, "duration") ?: 0L
        val thumbnail = jsonString(json, "thumbnail")

        Log.d(TAG, "Parsing yt-dlp JSON: title='$title', uploader='$uploader', duration=$durationSeconds")

        val formatsArray = findJsonArray(json, "formats")
        if (formatsArray == null) {
            Log.w(TAG, "No 'formats' array in JSON, returning media with thumbnail only")
            return DownloadMedia(
                previewUrl = thumbnail,
                posterUrl = thumbnail,
                title = title,
                author = uploader,
                duration = formatDuration(durationSeconds)
            )
        }

        val formatObjects = splitJsonObjects(formatsArray)
        Log.d(TAG, "Found ${formatObjects.size} format objects in JSON")

        val videoFormats = mutableListOf<YtDlpFormat>()
        var bestAudio: YtDlpFormat? = null

        for (raw in formatObjects) {
            val vcodec = jsonString(raw, "vcodec") ?: "none"
            val acodec = jsonString(raw, "acodec") ?: "none"
            val ext = jsonString(raw, "ext") ?: ""
            val urlStr = jsonString(raw, "url") ?: continue
            val height = jsonInt(raw, "height")
            val width = jsonInt(raw, "width")
            val filesize = jsonLong(raw, "filesize") ?: jsonLong(raw, "filesize_approx") ?: 0L
            val tbr = jsonLong(raw, "tbr") ?: 0L
            val formatId = jsonString(raw, "format_id") ?: ""
            val formatNote = jsonString(raw, "format_note").orEmpty()
            val preference = jsonInt(raw, "preference")
            val quality = jsonInt(raw, "quality")

            val format = YtDlpFormat(
                formatId = formatId,
                ext = ext,
                url = urlStr,
                vcodec = vcodec,
                acodec = acodec,
                height = height,
                width = width,
                filesize = filesize,
                tbr = tbr,
                fps = jsonInt(raw, "fps"),
                formatNote = formatNote,
                preference = preference,
                quality = quality
            )

            Log.d(TAG, "Format: id=$formatId, ext=$ext, vcodec=$vcodec, acodec=$acodec, height=$height, width=$width, tbr=$tbr, hasUrl=${urlStr.isNotBlank()}")

            when {
                vcodec != "none" && height > 0 -> videoFormats += format
                vcodec == "none" && acodec != "none" -> {
                    if (bestAudio == null || format.tbr > bestAudio.tbr) {
                        bestAudio = format
                    }
                }
            }
        }

        Log.d(TAG, "Video formats found: ${videoFormats.size}, Best audio: ${bestAudio?.formatId ?: "none"}")

        val uniqueVideo = selectYtDlpVideoFormats(videoFormats, platform)

        if (uniqueVideo.isEmpty() && bestAudio == null) {
            Log.w(TAG, "No usable video formats or audio found")
            return DownloadMedia()
        }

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

        Log.d(TAG, "Built ${qualities.size} quality entries")

        if (qualities.isEmpty() && bestAudio != null) {
            Log.d(TAG, "Only audio available, returning audio-only media")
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
        val result = DownloadMedia(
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

        Log.d(TAG, "parseYtDlpJson result: hasVideo=${result.hasVideo}, hasAudio=${result.hasAudio}, qualities=${result.videoQualities.size}")
        return result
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

/**
 * Selecciona una variante por resolución. TikTok filtra primero los formatos
 * marcados/no reproducibles y desempata por preferencia de calidad y bitrate.
 * Se mantiene como función pura para poder cubrir la política con tests JVM.
 */
internal fun selectYtDlpVideoFormats(
    videoFormats: List<YtDlpFormat>,
    platform: Platform?
): List<YtDlpFormat> {
    val selectable = if (platform == Platform.TIKTOK) {
        videoFormats.filterNot { it.isWatermarkedOrUnplayableTikTok() }
    } else {
        videoFormats
    }
    val ordered = if (platform == Platform.TIKTOK) {
        selectable.sortedWith(
            compareByDescending<YtDlpFormat> { it.height }
                .thenByDescending { it.quality }
                .thenByDescending { tikTokCodecPreference(it.vcodec) }
                .thenByDescending { it.preference }
                .thenByDescending { it.tbr }
                .thenByDescending { it.filesize }
        )
    } else {
        selectable.sortedByDescending { it.height }
    }
    return ordered.distinctBy { it.height }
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
    val fps: Int,
    val formatNote: String = "",
    val preference: Int = 0,
    val quality: Int = 0
) {
    fun isWatermarkedOrUnplayableTikTok(): Boolean {
        val note = formatNote.lowercase()
        val id = formatId.lowercase()
        val codec = vcodec.lowercase()
        return Regex("""\bwatermarked\b""").containsMatchIn(note) ||
            note.contains("unplayable") ||
            id == "download" ||
            id == "download_addr" ||
            codec.contains("bytevc2") ||
            codec.contains("h266") ||
            codec.contains("vvc")
    }
}

private fun tikTokCodecPreference(codec: String): Int = when {
    codec.contains("h264", ignoreCase = true) || codec.contains("avc", ignoreCase = true) -> 2
    codec.contains("h265", ignoreCase = true) ||
        codec.contains("hevc", ignoreCase = true) ||
        codec.contains("bytevc1", ignoreCase = true) -> 1
    else -> 0
}
