package io.github.ricker72.clipvault.data

/**
 * Categorías de biblioteca multimedia para clasificar descargas.
 *
 * Permite agrupar registros de descarga en secciones independientes:
 * videos, imágenes y audio, sin mezclar tipos entre sí.
 */
enum class MediaLibraryCategory {
    VIDEOS,
    IMAGES,
    AUDIO
}

/**
 * Clasifica un [DownloadRecord] en una categoría de biblioteca multimedia.
 *
 * Prioriza:
 * 1. El tipo MIME si está disponible.
 * 2. La extensión del archivo (rutina robusta para archivos comprimidos).
 * 3. El tipo de hint del preview (DownloadFormat) como último recurso.
 *
 * @param mimeType Tipo MIME del archivo, si se conoce.
 * @param filePath Ruta al archivo, para extraer la extensión.
 * @param mediaTypeHint Tipo de formato del preview (VIDEO / IMAGE / AUDIO), si está disponible.
 * @return La categoría correspondiente. Si no se puede determinar, devuelve VIDEOS como valor por defecto.
 */
internal fun classifyMediaRecord(
    mimeType: String?,
    filePath: String?,
    mediaTypeHint: DownloadFormat?
): MediaLibraryCategory {
    // 1. Clasificar por MIME type
    mimeType?.lowercase()?.let { mime ->
        when {
            mime.startsWith("video/") -> return MediaLibraryCategory.VIDEOS
            mime.startsWith("image/") -> return MediaLibraryCategory.IMAGES
            mime.startsWith("audio/") -> return MediaLibraryCategory.AUDIO
        }
    }

    // 2. Clasificar por extensión de archivo
    filePath?.lowercase()?.let { path ->
        val ext = path.substringAfterLast('.')
        when (ext) {
            "mp4", "mkv", "webm", "mov", "avi", "flv", "wmv" -> return MediaLibraryCategory.VIDEOS
            "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "tiff", "svg" -> return MediaLibraryCategory.IMAGES
            "mp3", "m4a", "opus", "ogg", "wav", "aac", "flac", "wma" -> return MediaLibraryCategory.AUDIO
        }
    }

    // 3. Fallback al tipo de hint del preview
    return when (mediaTypeHint) {
        DownloadFormat.VIDEO -> MediaLibraryCategory.VIDEOS
        DownloadFormat.IMAGE -> MediaLibraryCategory.IMAGES
        DownloadFormat.AUDIO -> MediaLibraryCategory.AUDIO
        null -> MediaLibraryCategory.VIDEOS // Valor por defecto seguro
    }
}
