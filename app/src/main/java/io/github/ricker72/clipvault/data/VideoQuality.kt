package io.github.ricker72.clipvault.data

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Calidad de vídeo disponible para descargar.
 *
 * Cuando [audioUrl] es nulo, el MP4 ya incluye audio (formato progresivo) y se
 * puede descargar con el `DownloadManager`. Cuando no lo es, la app descarga la
 * pista de vídeo y la de audio por separado y las une antes de publicar el MP4.
 */
@Parcelize
data class VideoQuality(
    val label: String,
    val height: Int,
    val videoUrl: String,
    val audioUrl: String? = null,
    val sizeBytes: Long = 0L
) : Parcelable {
    val requiresMux: Boolean get() = audioUrl != null
}
