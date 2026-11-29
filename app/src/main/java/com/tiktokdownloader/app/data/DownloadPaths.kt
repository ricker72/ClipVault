package com.tiktokdownloader.app.data

internal const val DOWNLOAD_FOLDER = "ssdownloader"

/** Ruta relativa dentro de Descargas. El nombre se sanea para evitar subdirectoryos inesperados. */
internal fun downloadRelativePath(fileName: String): String {
    val safeName = fileName.replace('/', '_').replace('\\', '_')
    return "$DOWNLOAD_FOLDER/$safeName"
}

/** Nombre común para las tres plataformas, con prefijo visible y extensión correcta. */
internal fun mediaFileName(
    platform: Platform,
    format: DownloadFormat,
    extension: String,
    timestamp: Long,
    index: Int = 0
): String {
    val suffix = if (index > 0) "_$index" else ""
    return "${platform.displayName}_${format.name}_${timestamp}$suffix.$extension"
}
