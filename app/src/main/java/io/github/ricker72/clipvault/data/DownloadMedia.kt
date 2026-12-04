package io.github.ricker72.clipvault.data

import android.os.Parcelable
import androidx.compose.runtime.Immutable
import kotlinx.parcelize.Parcelize

/**
 * Resultado de resolver un enlace de TikTok a través del servicio.
 * Todos los campos son opcionales porque el servicio puede devolver sólo
 * algunas variantes según el tipo de publicación (vídeo, carrusel, etc.).
 * Las listas se construyen al resolver y no se mutan después.
 */
@Immutable
@Parcelize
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
    val duration: String? = null,
    /** Dimensiones reales del vídeo cuando la fuente las expone. */
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    /** Calidades listas para descargar; YouTube añade las adaptativas HD. */
    val videoQualities: List<VideoQuality> = emptyList()
) : Parcelable {
    val hasVideo: Boolean get() = !videoUrl.isNullOrBlank() || videoQualities.isNotEmpty()
    val hasPreview: Boolean get() = !previewUrl.isNullOrBlank()
    val hasAudio: Boolean get() = !mp3Url.isNullOrBlank()
    val hasImages: Boolean get() = imageUrls.isNotEmpty()
    val previewImageUrl: String? get() = posterUrl ?: imageUrls.firstOrNull()

    /**
     * Relación ancho/alto real del vídeo. Sin dimensiones se usa null para que
     * la interfaz aplique su proporción vertical por defecto.
     */
    val aspectRatio: Float?
        get() = if (videoWidth > 0 && videoHeight > 0) {
            videoWidth.toFloat() / videoHeight.toFloat()
        } else {
            null
        }
}
