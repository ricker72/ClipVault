package io.github.ricker72.clipvault.data.facebook

import io.github.ricker72.clipvault.data.ANDROID_PROFILE
import io.github.ricker72.clipvault.data.FACEBOOK_BROWSER_HEADERS
import io.github.ricker72.clipvault.data.FACEBOOK_PAGE_AGENT
import io.github.ricker72.clipvault.data.FACEBOOK_PAGE_MAX_BYTES
import io.github.ricker72.clipvault.data.TrustedPageClient
import io.github.ricker72.clipvault.data.VideoQuality
import io.github.ricker72.clipvault.data.decodeHtmlEntities
import io.github.ricker72.clipvault.data.decodeJsonString
import io.github.ricker72.clipvault.data.decodeObfuscated
import io.github.ricker72.clipvault.data.jsonString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.regex.Matcher
import java.util.regex.Pattern

/**
 * Extrae información de vídeo de páginas públicas de Facebook.
 *
 * Utiliza TrustedPageClient para obtener el HTML con cabeceras de navegador
 * y parsea JSON incrustado y meta tags para encontrar URLs de vídeo en
 * múltiples calidades (1080p, 720p, 480p, 240p).
 */
internal class FacebookVideoExtractor(
    private val pageClient: TrustedPageClient = TrustedPageClient(
        userAgent = FACEBOOK_PAGE_AGENT,
        maxBytes = FACEBOOK_PAGE_MAX_BYTES,
        extraHeaders = FACEBOOK_BROWSER_HEADERS
    )
) {

    /**
     * Obtiene el HTML de una página de Facebook.
     * Devuelve null en caso de error de red o HTTP != 200.
     * Nunca lanza excepciones.
     */
    suspend fun fetchPage(url: String, cookies: String? = null): String? = withContext(Dispatchers.IO) {
        return@withContext try {
            val connection = openConnection(url)
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("User-Agent", FACEBOOK_PAGE_AGENT)
            connection.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,image/apng,*/*;q=0.8")
            connection.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            connection.setRequestProperty("Accept-Encoding", "identity")
            connection.setRequestProperty("Sec-Fetch-Dest", "document")
            connection.setRequestProperty("Sec-Fetch-Mode", "navigate")
            connection.setRequestProperty("Sec-Fetch-Site", "none")
            connection.setRequestProperty("Sec-Fetch-User", "?1")
            connection.setRequestProperty("Upgrade-Insecure-Requests", "1")
            cookies?.let { connection.setRequestProperty("Cookie", it) }

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                connection.disconnect()
                null
            } else {
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                body
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun openConnection(urlString: String): HttpURLConnection {
        return URL(urlString).openConnection() as HttpURLConnection
    }

    /**
     * Extrae calidades de vídeo disponibles del HTML.
     * Busca en orden de prioridad:
     * 1. JSON keys: playable_url_quality_hd, playable_url, browser_native_hd_url, browser_native_sd_url
     * 2. HTML video/source tags
     * 3. og:video meta tags
     *
     * Normaliza escapes (\/ -> /, \u0025 -> %) y deduplica por URL.
     * Ordena descendente por altura inferida (hd=1080, sd=480, default=720).
     * Filtra por extensión: mp4, webm.
     */
    fun extractVideoQualities(html: String): List<VideoQuality> {
        val urlsWithQuality = mutableMapOf<String, Int>() // url -> height

        // 1. JSON keys with quality markers
        extractFromJsonKeys(html, urlsWithQuality)

        // 2. HTML video/source tags
        extractFromVideoTags(html, urlsWithQuality)

        // 3. og:video meta tags
        extractFromOgVideo(html, urlsWithQuality)

        // Convert to VideoQuality list, deduplicate, sort by height desc
        return urlsWithQuality.entries
            .filter { (url, _) -> isAllowedVideoUrl(url) }
            .map { (url, height) ->
                VideoQuality(
                    label = qualityLabel(height),
                    height = height,
                    videoUrl = normalizeUrl(url)
                )
            }
            .distinctBy { it.videoUrl }
            .sortedByDescending { it.height }
    }

    private fun extractFromJsonKeys(html: String, target: MutableMap<String, Int>) {
        // HD quality markers
        val hdKeys = listOf(
            "playable_url_quality_hd" to 1080,
            "browser_native_hd_url" to 1080,
            "hd_src" to 1080,
            "playable_url_quality_720p" to 720,
            "playable_url_quality_480p" to 480,
            "playable_url_quality_240p" to 240
        )
        hdKeys.forEach { (key, height) ->
            jsonString(html, key)?.let { raw ->
                val url = normalizeUrl(raw)
                if (isAllowedVideoUrl(url)) {
                    target[url] = height
                }
            }
        }

        // SD quality markers
        val sdKeys = listOf(
            "playable_url" to 720,
            "browser_native_sd_url" to 480,
            "sd_src" to 480
        )
        sdKeys.forEach { (key, height) ->
            jsonString(html, key)?.let { raw ->
                val url = normalizeUrl(raw)
                if (isAllowedVideoUrl(url) && !target.containsKey(url)) {
                    target[url] = height
                }
            }
        }
    }

    private fun extractFromVideoTags(html: String, target: MutableMap<String, Int>) {
        // <video src="..."> and <source src="...">
        val videoSrcPattern = Pattern.compile("""<video[^>]+src\s*=\s*["']([^"']+)["']""", Pattern.CASE_INSENSITIVE)
        val sourceSrcPattern = Pattern.compile("""<source[^>]+src\s*=\s*["']([^"']+)["']""", Pattern.CASE_INSENSITIVE)

        listOf(videoSrcPattern, sourceSrcPattern).forEach { pattern ->
            extractFromPattern(html, pattern, target, 720)
        }
    }

    private fun extractFromOgVideo(html: String, target: MutableMap<String, Int>) {
        // og:video and og:video:secure_url
        val ogVideoPatterns = listOf("og:video", "og:video:secure_url")
        ogVideoPatterns.forEach { property ->
            fbMetaContent(html, property)?.let { raw ->
                val url = normalizeUrl(raw)
                if (isAllowedVideoUrl(url) && !target.containsKey(url)) {
                    target[url] = 720
                }
            }
        }
    }

    private fun extractFromPattern(html: String, pattern: Pattern, target: MutableMap<String, Int>, defaultHeight: Int) {
        val matcher = pattern.matcher(html)
        while (matcher.find()) {
            val raw = matcher.group(1)
            val url = normalizeUrl(raw)
            if (isAllowedVideoUrl(url) && !target.containsKey(url)) {
                target[url] = defaultHeight
            }
        }
    }

    private fun fbMetaContent(html: String, property: String): String? {
        val metaPattern = Pattern.compile("<meta\\b[^>]*>", Pattern.CASE_INSENSITIVE)
        val matcher = metaPattern.matcher(html)
        while (matcher.find()) {
            val tag = matcher.group()
            val key = fbAttribute(tag, "property") ?: fbAttribute(tag, "name") ?: continue
            if (!key.equals(property, ignoreCase = true)) continue
            fbAttribute(tag, "content")?.let { return decodeHtmlEntities(it) }
        }
        return null
    }

    private fun fbAttribute(tag: String, name: String): String? {
        val pattern = Pattern.compile("""\b${Pattern.quote(name)}\s*=\s*"([^"]*)"""", Pattern.CASE_INSENSITIVE)
        val matcher = pattern.matcher(tag)
        if (matcher.find()) {
            return matcher.group(1)?.trim()?.takeIf { it.isNotBlank() }
        }
        return null
    }

    private fun normalizeUrl(raw: String): String {
        return decodeJsonString(raw)
            .replace("\\/", "/")
            .replace("\\u0025", "%")
            .replace("\\u0026", "&")
            .trim()
    }

    private fun isAllowedVideoUrl(url: String): Boolean {
        val lower = url.lowercase()
        return (lower.endsWith(".mp4") || lower.endsWith(".webm") || lower.contains(".mp4?") || lower.contains(".webm?"))
            && (lower.startsWith("https://") || lower.startsWith("http://"))
    }

    private fun qualityLabel(height: Int): String = when (height) {
        1080 -> "HD 1080p"
        720 -> "HD 720p"
        480 -> "SD 480p"
        240 -> "Low 240p"
        else -> "Video ${height}p"
    }

    /**
     * Extrae el título de la publicación.
     * Prioridad: og:description -> og:title -> <title> -> "Facebook video"
     */
    fun extractTitle(html: String): String {
        fbMetaContent(html, "og:description")?.takeIf { it.isNotBlank() }?.let { return it }
        fbMetaContent(html, "og:title")?.takeIf { it.isNotBlank() }?.let { return it }

        val titlePattern = Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.CASE_INSENSITIVE or Pattern.DOTALL)
        val matcher = titlePattern.matcher(html)
        if (matcher.find()) {
            val raw = matcher.group(1)
            decodeHtmlEntities(raw).trim().takeIf { it.isNotBlank() }?.let { return it }
        }

        return "Facebook video"
    }

    /**
     * Detecta si la página requiere autenticación (contenido privado, expirado, etc.).
     * Busca indicadores como "login", "Log in", "content isn't available", "You must log in".
     */
    fun requiresCookies(html: String): Boolean {
        val lower = html.lowercase()
        return lower.contains("login") ||
            lower.contains("log in") ||
            lower.contains("content isn't available") ||
            lower.contains("you must log in") ||
            lower.contains("this content isn't available") ||
            lower.contains("página no disponible") ||
            lower.contains("contenido no disponible") ||
            lower.contains("inicia sesión")
    }
}