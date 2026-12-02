package io.github.ricker72.clipvault.ui.components.preview

import io.github.ricker72.clipvault.data.DownloadMedia
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.VideoQuality

/**
 * Copys de la vista previa que no dependen de Android ni del contexto.
 * Se mantienen aqui para poder bloquearlos con tests JVM.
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
