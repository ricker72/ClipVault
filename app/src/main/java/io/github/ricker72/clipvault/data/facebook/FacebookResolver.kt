package io.github.ricker72.clipvault.data.facebook

import io.github.ricker72.clipvault.data.DownloadMedia
import io.github.ricker72.clipvault.data.FACEBOOK_HOSTS
import io.github.ricker72.clipvault.data.FacebookUrlNormalizer
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.PlatformResolver
import io.github.ricker72.clipvault.data.YtDlpMediaResolver
import io.github.ricker72.clipvault.data.isUsable
import io.github.ricker72.clipvault.data.localizedException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Resolvedor principal de Facebook que orquesta:
 * 1. Normalización de URL (share -> canonical)
 * 2. Validación y extracción de ID
 * 3. Detección de tipo de medio (video, reel, story, image, carousel)
 * 4. Extracción de calidades/imágenes desde HTML
 * 5. Fallback a yt-dlp si la extracción directa falla
 *
 * Implementa [PlatformResolver] para integrarse en ResolverChain.
 */
internal class FacebookResolver(
    private val videoExtractor: FacebookVideoExtractor = FacebookVideoExtractor(),
    private val ytDlpFallback: YtDlpMediaResolver = YtDlpMediaResolver(null)
) : PlatformResolver {

    override suspend fun resolve(url: String): DownloadMedia = withContext(Dispatchers.IO) {
        // 1. Normalizar URL (share/fb.watch -> canonical)
        val normalizedUrl = FacebookUrlNormalizer.normalize(url)

        // 2. Validar URL
        if (!validateUrl(normalizedUrl)) {
            throw localizedException(io.github.ricker72.clipvault.R.string.error_invalid_platform_link, "Facebook")
        }

        // 3. Obtener HTML
        val html = videoExtractor.fetchPage(normalizedUrl)
            ?: throw localizedException(io.github.ricker72.clipvault.R.string.error_generic)

        // 4. Detectar si requiere cookies
        val needsCookies = videoExtractor.requiresCookies(html)

        // 5. Detectar tipo de medio
        val mediaType = detectMediaType(normalizedUrl, html)

        // 6. Extraer según tipo
        val facebookMedia = when (mediaType) {
            FacebookMediaType.VIDEO, FacebookMediaType.REEL, FacebookMediaType.STORY -> {
                val qualities = videoExtractor.extractVideoQualities(html)
                val title = videoExtractor.extractTitle(html)
                if (qualities.isEmpty() && !needsCookies) {
                    throw localizedException(io.github.ricker72.clipvault.R.string.error_no_facebook_video)
                }
                FacebookMedia(
                    sourceUrl = normalizedUrl,
                    title = title,
                    type = mediaType,
                    videoQualities = qualities,
                    requiresCookies = needsCookies
                )
            }
            FacebookMediaType.IMAGE -> {
                val imageUrls = FacebookImageExtractor.extractImageUrls(html)
                val title = videoExtractor.extractTitle(html)
                if (imageUrls.isEmpty() && !needsCookies) {
                    throw localizedException(io.github.ricker72.clipvault.R.string.error_no_facebook_video)
                }
                FacebookMedia(
                    sourceUrl = normalizedUrl,
                    title = title,
                    type = FacebookMediaType.IMAGE,
                    imageUrls = imageUrls,
                    requiresCookies = needsCookies
                )
            }
            FacebookMediaType.CAROUSEL -> {
                val imageUrls = FacebookImageExtractor.extractImageUrls(html)
                val isCarousel = FacebookImageExtractor.detectCarousel(html)
                val title = videoExtractor.extractTitle(html)
                val type = if (isCarousel) FacebookMediaType.CAROUSEL else FacebookMediaType.IMAGE
                if (imageUrls.isEmpty() && !needsCookies) {
                    throw localizedException(io.github.ricker72.clipvault.R.string.error_no_facebook_video)
                }
                FacebookMedia(
                    sourceUrl = normalizedUrl,
                    title = title,
                    type = type,
                    imageUrls = imageUrls,
                    requiresCookies = needsCookies
                )
            }
        }

        // 7. Convertir a DownloadMedia
        mapToDownloadMedia(facebookMedia).also { media ->
            if (!media.isUsable && !needsCookies) {
                throw localizedException(io.github.ricker72.clipvault.R.string.error_no_downloadable_media)
            }
        }
    }

    /**
     * Resuelve el medio con fallback a yt-dlp si la extracción directa falla.
     * Este método es usado por la UI para intentar el método propio primero
     * y luego delegar a yt-dlp automáticamente.
     */
    suspend fun resolveWithFallback(url: String): DownloadMedia = withContext(Dispatchers.IO) {
        return@withContext try {
            resolve(url)
        } catch (e: Exception) {
            // Fallback a yt-dlp
            try {
                ytDlpFallback.resolve(url)
            } catch (ytDlpError: Exception) {
                // Si ambos fallan, relanzar el error original
                throw e
            }
        }
    }

    /** Valida que la URL sea de Facebook y use HTTPS. */
    fun validateUrl(url: String): Boolean {
        return try {
            val uri = java.net.URI(url)
            uri.scheme.equals("https", ignoreCase = true) &&
                uri.host?.let { it in FACEBOOK_HOSTS || it == "fb.watch" } == true
        } catch (_: Exception) {
            false
        }
    }

    /** Extrae el ID de vídeo/publicación de la URL. */
    fun extractVideoId(url: String): String? {
        val patterns = listOf(
            Regex("/videos/(\\d+)"),
            Regex("/reel/(\\d+)"),
            Regex("/reels/(\\d+)"),
            Regex("[?&]v=(\\d+)"),
            Regex("/story\\.php\\?story_fbid=(\\d+)"),
            Regex("fb\\.watch/([A-Za-z0-9_-]+)")
        )

        return patterns
            .mapNotNull { pattern ->
                pattern.find(url)?.groupValues?.get(1)
            }
            .firstOrNull()
    }

    /** Detecta el tipo de medio basándose en la URL y el HTML. */
    fun detectMediaType(url: String, html: String = ""): FacebookMediaType {
        val uri = try { java.net.URI(url) } catch (_: Exception) { return FacebookMediaType.VIDEO }
        val path = uri.path.orEmpty().lowercase()
        val query = uri.query.orEmpty().lowercase()

        return when {
            path.contains("/reel/") || path.contains("/reels/") -> FacebookMediaType.REEL
            path.contains("/stories/") || path.contains("/story.php") -> FacebookMediaType.STORY
            path.contains("/photo") || path.contains("/photos/") -> FacebookMediaType.IMAGE
            path.contains("/posts/") || path.contains("/permalink/") -> {
                // Verificar en HTML si es carrusel
                if (html.isNotBlank() && FacebookImageExtractor.detectCarousel(html)) {
                    FacebookMediaType.CAROUSEL
                } else {
                    FacebookMediaType.VIDEO
                }
            }
            query.contains("v=") -> FacebookMediaType.VIDEO
            path.contains("/videos/") -> FacebookMediaType.VIDEO
            path.contains("/watch/") -> FacebookMediaType.VIDEO
            else -> FacebookMediaType.VIDEO
        }
    }

    /** Convierte FacebookMedia a DownloadMedia para la UI. */
    private fun mapToDownloadMedia(media: FacebookMedia): DownloadMedia {
        return when (media.type) {
            FacebookMediaType.VIDEO, FacebookMediaType.REEL, FacebookMediaType.STORY -> {
                val bestQuality = media.videoQualities.firstOrNull()
                DownloadMedia(
                    videoUrl = bestQuality?.videoUrl,
                    previewUrl = media.videoQualities.minByOrNull { it.height }?.videoUrl ?: bestQuality?.videoUrl,
                    posterUrl = null,
                    title = media.title.takeIf { it.isNotBlank() },
                    videoQualities = media.videoQualities,
                    videoWidth = 0,
                    videoHeight = bestQuality?.height ?: 0
                )
            }
            FacebookMediaType.IMAGE -> {
                val firstImage = media.imageUrls.firstOrNull()
                DownloadMedia(
                    previewUrl = firstImage,
                    posterUrl = firstImage,
                    imageUrls = media.imageUrls,
                    title = media.title.takeIf { it.isNotBlank() }
                )
            }
            FacebookMediaType.CAROUSEL -> {
                val firstImage = media.imageUrls.firstOrNull()
                DownloadMedia(
                    previewUrl = firstImage,
                    posterUrl = firstImage,
                    imageUrls = media.imageUrls,
                    title = media.title.takeIf { it.isNotBlank() }
                )
            }
        }
    }
}