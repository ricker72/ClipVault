package com.tiktokdownloader.app.data

/**
 * Calidad de vídeo disponible para descargar.
 *
 * Cuando [audioUrl] es nulo, el MP4 ya incluye audio (formato progresivo) y se
 * puede descargar con el `DownloadManager`. Cuando no lo es, la app descarga la
 * pista de vídeo y la de audio por separado y las une antes de publicar el MP4.
 */
data class VideoQuality(
    val label: String,
    val height: Int,
    val videoUrl: String,
    val audioUrl: String? = null,
    val sizeBytes: Long = 0L
) {
    val requiresMux: Boolean get() = audioUrl != null
}
