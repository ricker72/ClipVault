package io.github.ricker72.clipvault.data

import androidx.compose.runtime.Immutable

/**
 * Registro persistente de una descarga.
 *
 * Guarda solo lo necesario para reconstruir la lista: identidad, plataforma,
 * etiqueta técnica, especificación visible, miniatura y el ultimo estado
 * terminal conocido. El motor de descargas sigue siendo la unica fuente de
 * verdad mientras el trabajo vive.
 */
@Immutable
internal data class DownloadRecord(
    val id: String,
    val source: DownloadSource,
    val platform: Platform,
    val label: String,
    val preview: DownloadPreview,
    val createdAt: Long,
    val labelSpec: DownloadLabelSpec = DownloadLabelSpec.Legacy(label),
    val lastSnapshot: DownloadSnapshot? = null,
    val cancelled: Boolean = false
)

internal fun downloadRecord(
    platform: Platform,
    source: DownloadSource,
    label: String,
    preview: DownloadPreview,
    labelSpec: DownloadLabelSpec? = null,
    createdAt: Long = System.currentTimeMillis()
): DownloadRecord {
    val resolvedLabel = labelSpec ?: DownloadLabelSpec.fromLegacy(label)
        ?: DownloadLabelSpec.Legacy(label)
    return DownloadRecord(
        id = source.recordId(),
        source = source,
        platform = platform,
        label = label,
        preview = preview,
        createdAt = createdAt,
        labelSpec = resolvedLabel
    )
}

/** Identidad estable entre sesiones para agrupar los archivos de una misma descarga. */
internal fun DownloadSource.recordId(): String = when (this) {
    is DownloadSource.System -> "system:" + ids.joinToString(",")
    is DownloadSource.Hd -> "hd:$jobId"
    is DownloadSource.Private -> "private:$itemId"
}
