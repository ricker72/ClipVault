package io.github.ricker72.clipvault.data

import android.os.Parcelable
import androidx.compose.runtime.Immutable
import kotlinx.parcelize.Parcelize

/** Formato que se está descargando; determina qué preview se muestra en la pantalla de progreso. */
enum class DownloadFormat { VIDEO, IMAGE, AUDIO }

/**
 * Información visual que acompaña a una descarga en curso.
 * `videoUrl` es un bucle silenciado (MP4 normal o preview del video para MP3).
 * `imageUrl` es la portada o la imagen concreta del carrusel.
 */
@Immutable
@Parcelize
data class DownloadPreview(
    val format: DownloadFormat,
    val videoUrl: String? = null,
    val imageUrl: String? = null,
    val title: String? = null,
    val author: String? = null,
    /** Proporción real del vídeo para no deformarlo en la tarjeta de progreso. */
    val aspectRatio: Float? = null
) : Parcelable

/** Construye la carátula correcta sin volver a consultar el servicio. */
fun buildDownloadPreview(
    media: DownloadMedia,
    format: DownloadFormat,
    imageUrl: String? = null
): DownloadPreview = when (format) {
    DownloadFormat.VIDEO -> DownloadPreview(
        format = format,
        videoUrl = media.previewUrl ?: media.videoUrl,
        imageUrl = media.previewImageUrl,
        title = media.title,
        author = media.author,
        aspectRatio = media.aspectRatio
    )

    DownloadFormat.IMAGE -> DownloadPreview(
        format = format,
        imageUrl = imageUrl ?: media.previewImageUrl,
        title = media.title,
        author = media.author
    )

    DownloadFormat.AUDIO -> DownloadPreview(
        format = format,
        videoUrl = media.previewUrl,
        imageUrl = media.previewImageUrl,
        title = media.title,
        author = media.author,
        aspectRatio = media.aspectRatio
    )
}
