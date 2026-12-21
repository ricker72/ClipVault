package io.github.ricker72.clipvault.data.facebook

import io.github.ricker72.clipvault.data.decodeHtmlEntities
import java.util.regex.Pattern

/**
 * Extrae imágenes y carruseles de publicaciones de Facebook.
 *
 * Busca URLs en meta tags og:image y en atributos src de etiquetas img
 * que apunten a CDN de Facebook (fbcdn.net, scontent.*.fbcdn.net).
 * Filtra píxeles de seguimiento, thumbnails de perfil y sprites de emoji.
 */
internal object FacebookImageExtractor {

    private val FB_CDN_PATTERN = Pattern.compile(
        """https?://[^"'\s<>]*?(?:fbcdn\.net|scontent[^.]*\.fbcdn\.net)[^"'\s<>]*""",
        Pattern.CASE_INSENSITIVE
    )

    private val IMG_SRC_PATTERN = Pattern.compile(
        """<img[^>]+src\s*=\s*["']([^"']+)["']""",
        Pattern.CASE_INSENSITIVE
    )

    private val META_IMAGE_PATTERN = Pattern.compile(
        """<meta[^>]+property\s*=\s*["']og:image["'][^>]+content\s*=\s*["']([^"']+)["']""",
        Pattern.CASE_INSENSITIVE
    )

    private val META_IMAGE_SECURE_PATTERN = Pattern.compile(
        """<meta[^>]+property\s*=\s*["']og:image:secure_url["'][^>]+content\s*=\s*["']([^"']+)["']""",
        Pattern.CASE_INSENSITIVE
    )

    /**
     * Extrae URLs de imágenes del HTML, preservando el orden (importante para carruseles).
     * Devuelve lista deduplicada de URLs de CDN de Facebook.
     */
    fun extractImageUrls(html: String): List<String> {
        val urls = mutableListOf<String>()
        val seen = mutableSetOf<String>()

        // 1. og:image meta tags (prioridad alta, suele ser la imagen principal)
        extractFromMetaTags(html, META_IMAGE_PATTERN, urls, seen)
        extractFromMetaTags(html, META_IMAGE_SECURE_PATTERN, urls, seen)

        // 2. img src attributes que apunten a CDN de Facebook
        val imageMatcher = IMG_SRC_PATTERN.matcher(html)
        while (imageMatcher.find()) {
            val raw = imageMatcher.group(1) ?: continue
            val decoded = decodeHtmlEntities(raw).trim()
            if (isValidFbCdnImage(decoded) && seen.add(decoded)) {
                urls.add(decoded)
            }
        }

        // 3. Buscar cualquier URL de fbcdn.net en el HTML (fallback para JSON incrustado)
        val cdnMatcher = FB_CDN_PATTERN.matcher(html)
        while (cdnMatcher.find()) {
            val raw = cdnMatcher.group()
            val decoded = decodeHtmlEntities(raw).trim()
            if (isValidFbCdnImage(decoded) && seen.add(decoded)) {
                urls.add(decoded)
            }
        }

        return urls
    }

    private fun extractFromMetaTags(
        html: String,
        pattern: Pattern,
        urls: MutableList<String>,
        seen: MutableSet<String>
    ) {
        val matcher = pattern.matcher(html)
        while (matcher.find()) {
            val raw = matcher.group(1) ?: continue
            val decoded = decodeHtmlEntities(raw).trim()
            if (isValidFbCdnImage(decoded) && seen.add(decoded)) {
                urls.add(decoded)
            }
        }
    }

    /**
     * Valida si una URL es una imagen válida del CDN de Facebook.
     * Filtra:
     * - Píxeles de seguimiento (1x1, tracking pixel)
     * - Thumbnails de perfil (dimensiones pequeñas en la URL)
     * - Sprites de emoji
     * - URLs que no sean de imagen (sin extensión de imagen conocida)
     */
    private fun isValidFbCdnImage(url: String): Boolean {
        val lower = url.lowercase()

        // Debe ser HTTPS y de CDN de Facebook
        if (!lower.startsWith("https://")) return false
        if (!lower.contains("fbcdn.net") && !lower.contains("scontent")) return false

        // Debe tener extensión de imagen
        val hasImageExt = lower.contains(".jpg") || lower.contains(".jpeg") ||
            lower.contains(".png") || lower.contains(".webp") ||
            lower.contains(".heic") || lower.contains(".heif")
        if (!hasImageExt) return false

        // Filtrar píxeles de seguimiento (tracking pixels)
        if (lower.contains("tracking") || lower.contains("pixel") ||
            lower.contains("tr/") || lower.contains("/tr?")) return false

        // Filtrar sprites de emoji
        if (lower.contains("emoji") || lower.contains("sprite")) return false

        // Filtrar thumbnails de perfil (suelen tener dimensiones pequeñas en la URL)
        // Patrones como _s.jpg, _n.jpg, _q.jpg, /s100x100/, /c100.100/
        val thumbnailPatterns = listOf(
            "_s.", "_n.", "_q.", "_t.",  // sufijos de thumbnail comunes
            "/s100", "/s75", "/s50", "/s40", "/s32",  // dimensiones explícitas pequeñas
            "/c100.", "/c75.", "/c50.", "/c40.", "/c32.",
            "profile_pic", "profile_picture", "avatar"
        )
        if (thumbnailPatterns.any { lower.contains(it) }) return false

        // Filtrar URLs muy largas que probablemente sean datos incrustados o firmas
        if (url.length > 2000) return false

        return true
    }

    /**
     * Detecta si la publicación es un carrusel (múltiples imágenes).
     * Heurística: 3+ imágenes distintas de CDN + indicadores de carrusel en el HTML.
     */
    fun detectCarousel(html: String): Boolean {
        val imageUrls = extractImageUrls(html)
        if (imageUrls.size < 3) return false

        val lower = html.lowercase()
        val carouselIndicators = listOf(
            "carousel",
            "multi_share",
            "multi_photo",
            "album",
            "media_set"
        )

        return carouselIndicators.any { lower.contains(it) }
    }
}