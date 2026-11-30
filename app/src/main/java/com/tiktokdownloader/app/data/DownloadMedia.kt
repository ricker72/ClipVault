package com.tiktokdownloader.app.data

/**
 * Resultado de resolver un enlace de TikTok a través del servicio.
 * Todos los campos son opcionales porque el servicio puede devolver sólo
 * algunas variantes según el tipo de publicación (vídeo, carrusel, etc.).
 */
data class DownloadMedia(
    val videoUrl: String? = null,
    val previewUrl: String? = null,
    val posterUrl: String? = null,
    val mp3Url: String? = null,
    /** Extensión real del stream de audio; YouTube entrega AAC en M4A, no MP3. */
    val audioExtension: String = "m4a",
    val imageUrls: List<String> = emptyList(),
    val title: String? = null,
    val author: String? = null,
    val duration: String? = null
) {
    val hasVideo: Boolean get() = !videoUrl.isNullOrBlank()
    val hasPreview: Boolean get() = !previewUrl.isNullOrBlank()
    val hasAudio: Boolean get() = !mp3Url.isNullOrBlank()
    val hasImages: Boolean get() = imageUrls.isNotEmpty()
    val previewImageUrl: String? get() = posterUrl ?: imageUrls.firstOrNull()
}
