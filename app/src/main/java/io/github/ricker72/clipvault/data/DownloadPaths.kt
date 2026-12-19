package io.github.ricker72.clipvault.data

import java.net.URI

internal const val DOWNLOAD_FOLDER = "clipvault"

/** Ruta relativa dentro de Descargas. El nombre se sanea para evitar subdirectoryos inesperados. */
internal fun downloadRelativePath(fileName: String): String {
    val safeName = fileName.replace('/', '_').replace('\\', '_')
    return "$DOWNLOAD_FOLDER/$safeName"
}

/** MIME que necesita el Intent de apertura; se deduce del nombre real del archivo. */
internal fun mimeTypeFor(fileName: String): String = when {
    fileName.endsWith(".mp3", ignoreCase = true) ||
        fileName.endsWith(".m4a", ignoreCase = true) ||
        fileName.endsWith(".aac", ignoreCase = true) -> "audio/*"

    fileName.endsWith(".jpg", ignoreCase = true) ||
        fileName.endsWith(".jpeg", ignoreCase = true) ||
        fileName.endsWith(".png", ignoreCase = true) ||
        fileName.endsWith(".webp", ignoreCase = true) ||
        fileName.endsWith(".avif", ignoreCase = true) ||
        fileName.endsWith(".gif", ignoreCase = true) -> "image/*"

    else -> "video/*"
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


/** Preserve the original format returned by the image CDN instead of renaming it to JPG. */
internal fun imageExtensionFromUrl(url: String): String {
    val extension = runCatching {
        URI(url).path.orEmpty().substringAfterLast('.', "").lowercase()
    }.getOrDefault("")
    return when (extension) {
        "jpg", "jpeg", "png", "webp", "avif", "gif" -> extension
        else -> "jpg"
    }
}
