package com.tiktokdownloader.app.data

internal const val DOWNLOAD_FOLDER = "ssdownloader"

/** Ruta relativa dentro de Descargas. El nombre se sanea para evitar subdirectoryos inesperados. */
internal fun downloadRelativePath(fileName: String): String {
    val safeName = fileName.replace('/', '_').replace('\\', '_')
    return "$DOWNLOAD_FOLDER/$safeName"
}
