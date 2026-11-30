package com.tiktokdownloader.app.data

import java.io.IOException

/**
 * Resolvedor de YouTube 100 % Kotlin: consulta el reproductor con dos clientes
 * públicos y valida contra la lista blanca cada URL final antes de devolverla.
 */
internal class YouTubeResolver(
    private val playerCall: InnertubePlayerCall = YouTubeInnertubeClient()::player
) : PlatformResolver {

    override suspend fun resolve(url: String): DownloadMedia {
        val validated = Platform.YOUTUBE.extractUrl(url)
            ?: throw IOException("Pega un enlace de YouTube válido")
        val videoId = youtubeVideoId(validated)
            ?: throw IOException("El enlace de YouTube no tiene un identificador válido")

        val player = playerCall(videoId, ANDROID_PROFILE)
        val progressive = player.formats.filter { it.isProgressiveVideo() }
        val video = progressive.maxByOrNull { it.height }
            ?: throw IOException("YouTube no entregó un MP4 con audio para ese vídeo")
        val preview = progressive.minByOrNull { it.height } ?: video

        val audio = runCatching { playerCall(videoId, ANDROID_PROFILE) }
            .onFailure { error ->
                if (error is VerificationRequiredException) throw error
            }
            .getOrNull()
            ?.formats
            ?.filter { it.mimeType.startsWith("audio/mp4", ignoreCase = true) }
            ?.maxByOrNull { it.audioBitrate }

        return DownloadMedia(
            videoUrl = resolveInnertubeUrl(video.url),
            previewUrl = resolveInnertubeUrl(preview.url),
            posterUrl = null,
            mp3Url = audio?.url?.let(::resolveInnertubeUrl),
            audioExtension = audio?.let(::audioExtensionFor).orEmpty(),
            title = player.title.takeIf { it.isNotBlank() },
            duration = formatDuration(player.durationSeconds)
        )
    }
}

private fun InnertubeFormat.isProgressiveVideo(): Boolean =
    progressive && mimeType.startsWith("video/", ignoreCase = true)

/** Sólo se selecciona `audio/mp4`; la extensión se deriva del formato elegido. */
private fun audioExtensionFor(format: InnertubeFormat): String =
    if (format.mimeType.contains("webm", ignoreCase = true)) "webm" else "m4a"

/** Acepta únicamente HTTPS en hosts de YouTube ya incluidos en la lista blanca. */
internal fun resolveInnertubeUrl(raw: String): String {
    val candidate = raw.trim()
    if (!candidate.startsWith(HTTPS_PREFIX, ignoreCase = true)) {
        throw IOException("YouTube no devolvió un enlace de descarga válido")
    }
    if (!AllowedHosts.isAllowed(candidate, AllowedHosts.forPlatform(Platform.YOUTUBE))) {
        throw IOException("El enlace de descarga no pertenece a un host permitido")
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
