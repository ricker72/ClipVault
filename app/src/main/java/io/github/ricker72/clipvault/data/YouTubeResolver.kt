package io.github.ricker72.clipvault.data

import androidx.annotation.StringRes
import io.github.ricker72.clipvault.R
import java.io.IOException

/**
 * Resolvedor de YouTube 100 % Kotlin: consulta el reproductor con el cliente
 * público de Android para los MP4 progresivos y con el cliente VISIONOS para
 * las pistas adaptativas. Las URLs del perfil ANDROID dejan de responder a
 * partir de ~10 MiB, así que las calidades HD sólo se ofrecen con VISIONOS.
 */
internal class YouTubeResolver(
    private val playerCall: InnertubePlayerCall = YouTubeInnertubeClient()::player
) : PlatformResolver {

    override suspend fun resolve(url: String): DownloadMedia {
        val validated = Platform.YOUTUBE.extractUrl(url)
            ?: throw localizedException(R.string.error_invalid_platform_link, "YouTube")
        val videoId = youtubeVideoId(validated)
            ?: throw localizedException(R.string.error_invalid_youtube_link)

        val androidPlayer = playerCall(videoId, ANDROID_PROFILE)
        val progressive = androidPlayer.formats.filter { it.isProgressiveVideo() }

        // VISIONOS es el único perfil con rangos profundos válidos. Si falla,
        // se degrada al perfil Android para no perder la vista previa ni el 360p.
        val visionosFormats = try {
            playerCall(videoId, VISIONOS_PROFILE).formats
        } catch (verification: VerificationRequiredException) {
            throw verification
        } catch (error: IOException) {
            emptyList()
        }

        val adaptiveSource = visionosFormats.ifEmpty { androidPlayer.formats }
        if (progressive.isEmpty() && adaptiveSource.none { it.isAdaptiveVideo() }) {
            throw localizedException(R.string.error_youtube_no_mp4_audio)
        }

        val audio = adaptiveSource
            .filter { it.mimeType.startsWith("audio/mp4", ignoreCase = true) }
            .maxByOrNull { it.audioBitrate }
            ?: androidPlayer.formats
                .filter { it.mimeType.startsWith("audio/mp4", ignoreCase = true) }
                .maxByOrNull { it.audioBitrate }

        val qualities = buildVideoQualities(progressive, adaptiveSource, audio)
        if (qualities.isEmpty()) {
            throw localizedException(R.string.error_youtube_no_audio)
        }

        val bestProgressive = progressive.maxByOrNull { it.height }
        val preview = progressive.minByOrNull { it.height }
            ?: adaptiveSource.filter { it.isAdaptiveVideo() }.minByOrNull { it.height }
        // La proporción sale del formato que se muestra en la vista previa.
        val geometry = preview ?: bestProgressive

        return DownloadMedia(
            videoUrl = bestProgressive?.url?.let(::resolveInnertubeUrl),
            previewUrl = preview?.url?.let(::resolveInnertubeUrl),
            posterUrl = null,
            mp3Url = audio?.url?.let(::resolveInnertubeUrl),
            audioExtension = audio?.let(::audioExtensionFor).orEmpty(),
            title = androidPlayer.title.takeIf { it.isNotBlank() },
            duration = formatDuration(androidPlayer.durationSeconds),
            videoWidth = geometry?.width ?: 0,
            videoHeight = geometry?.height ?: 0,
            videoQualities = qualities
        )
    }
}

/**
 * Construye las calidades descargables: primero los MP4 progresivos (con audio)
 * y después los adaptativos MP4/AVC, cada uno emparejado con la mejor pista AAC.
 */
private fun buildVideoQualities(
    progressive: List<InnertubeFormat>,
    formats: List<InnertubeFormat>,
    audio: InnertubeFormat?
): List<VideoQuality> {
    val progressiveByHeight = progressive
        .groupBy { it.height }
        .mapValues { (_, equal) -> equal.maxByOrNull { it.contentLength }!! }

    val progressiveOptions = progressiveByHeight.map { (height, format) ->
        VideoQuality(
            label = heightLabel(height),
            height = height,
            videoUrl = resolveInnertubeUrl(format.url),
            audioUrl = null,
            sizeBytes = format.contentLength
        )
    }

    val audioUrl = audio?.url?.let(::resolveInnertubeUrl)
    val adaptiveOptions = if (audio != null && audioUrl != null) {
        formats
            .filter { it.isAdaptiveVideo() }
            .filter { it.height !in progressiveByHeight }
            .filter { it.height in 1..MAX_HD_HEIGHT }
            .groupBy { it.height }
            .map { (height, equal) ->
                val best = equal.maxWithOrNull(
                    compareBy<InnertubeFormat>({ it.bitrate }, { it.contentLength })
                )!!
                VideoQuality(
                    label = heightLabel(height),
                    height = height,
                    videoUrl = resolveInnertubeUrl(best.url),
                    audioUrl = audioUrl,
                    sizeBytes = best.contentLength + audio.contentLength
                )
            }
    } else {
        emptyList()
    }

    return (progressiveOptions + adaptiveOptions)
        .sortedWith(compareByDescending<VideoQuality> { it.height }.thenByDescending { it.sizeBytes })
        .distinctBy { it.height }
}

private fun heightLabel(height: Int): String = if (height > 0) "${height}p" else "Video"

private fun InnertubeFormat.isProgressiveVideo(): Boolean =
    progressive && mimeType.startsWith("video/", ignoreCase = true)

/**
 * Sólo se aceptan pistas MP4 con códecs que `MediaMuxer` puede escribir en un
 * MP4 estándar. AV1/VP9/HEVC quedan fuera para no producir archivos rotos.
 */
private fun InnertubeFormat.isAdaptiveVideo(): Boolean {
    if (progressive) return false
    if (!mimeType.startsWith("video/mp4", ignoreCase = true)) return false
    val codecs = mimeType.lowercase()
    return CODECS_UNSUPPORTED.none { codecs.contains(it) }
}

private val CODECS_UNSUPPORTED = listOf("av01", "vp09", "hev1", "hvc1", "opus", "vorbis")

/** Techo de calidad: el usuario pidió hasta 1080p. */
private const val MAX_HD_HEIGHT = 1080

/** Sólo se selecciona `audio/mp4`; la extensión se deriva del formato elegido. */
private fun audioExtensionFor(format: InnertubeFormat): String =
    if (format.mimeType.contains("webm", ignoreCase = true)) "webm" else "m4a"

/** Acepta únicamente HTTPS en hosts de YouTube ya incluidos en la lista blanca. */
internal fun resolveInnertubeUrl(raw: String): String {
    val candidate = raw.trim()
    if (!candidate.startsWith(HTTPS_PREFIX, ignoreCase = true)) {
        throw localizedException(R.string.error_youtube_no_download_link)
    }
    if (!AllowedHosts.isAllowed(candidate, AllowedHosts.forPlatform(Platform.YOUTUBE))) {
        throw localizedException(R.string.error_youtube_download_host)
    }
    return candidate
}

private fun formatDuration(seconds: Long): String? {
    if (seconds <= 0) return null
    val hours = seconds / 3_600
    val minutes = (seconds % 3_600) / 60
    val remaining = seconds % 60
    return if (hours > 0) {
        "$hours:${minutes.pad2()}:${remaining.pad2()}"
    } else {
        "$minutes:${remaining.pad2()}"
    }
}

private fun Long.pad2(): String = toString().padStart(2, '0')
