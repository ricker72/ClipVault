package io.github.ricker72.clipvault.ui.components.preview

import io.github.ricker72.clipvault.data.DownloadMedia
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.VideoQuality

/**
 * Copys técnicos de la vista previa que no dependen de Android ni del contexto.
 * Las cantidades localizadas se resuelven con `plurals` en la capa UI.
 */
internal fun audioFormatLabel(platform: Platform, extension: String): String =
    if (platform == Platform.YOUTUBE) {
        extension.trim().uppercase().ifBlank { "AUDIO" }
    } else {
        "MP3"
    }

/** Mejor calidad disponible para resumirla en una píldora. */
internal fun bestQualityLabel(media: DownloadMedia): String? {
    val highest = media.videoQualities.maxByOrNull { it.height }
    return when {
        highest != null -> highest.label
        !media.videoUrl.isNullOrBlank() -> "Video"
        else -> null
    }
}

/** "HD" para calidades altas; el resto se anuncia como MP4. */
internal fun qualityBadge(quality: VideoQuality): String =
    if (quality.height >= 720) "HD" else "MP4"

internal fun imageCountLabel(count: Int): String =
    if (count == 1) "1 imagen" else "$count imágenes"

/** Proporción por defecto mientras no se conocen las dimensiones reales. */
internal const val DEFAULT_PREVIEW_ASPECT = 9f / 16f

private const val MIN_PREVIEW_ASPECT = 0.5f
private const val MAX_PREVIEW_ASPECT = 2f

/**
 * Proporción segura para el contenedor de vídeo: usa la real cuando está
 * disponible y la acota para que un vídeo muy alto no desborde la pantalla.
 */
internal fun previewAspectRatio(value: Float?): Float =
    value?.takeIf { it.isFinite() && it > 0f }
        ?.coerceIn(MIN_PREVIEW_ASPECT, MAX_PREVIEW_ASPECT)
        ?: DEFAULT_PREVIEW_ASPECT
