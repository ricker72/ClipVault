package com.tiktokdownloader.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.regex.Pattern

private const val USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36"

private val TOKEN_PATTERN = Pattern.compile("s_tt\\s*=\\s*'([^']+)'")
private val VIDEO_URL_PATTERN = Pattern.compile("https://tikcdn\\.io/ssstik/\\d+\\?st=[^\"'&<>\\s]+&e=\\d+")
private val VARIANT_URL_PATTERN =
    Pattern.compile("https://tikcdn\\.io/ssstik/(p|v|m|a|s)/[^\"'<>\\s]+", Pattern.CASE_INSENSITIVE)
private val SCRIPT_PATTERN = Pattern.compile("<script[^>]*>(.*?)</script>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)
private val URL_LIST_PATTERN = Pattern.compile("\"urlList\"\\s*:\\s*\\[(.*?)\\]", Pattern.DOTALL)
private val JSON_URL_PATTERN = Pattern.compile("\"(https:[^\"]+)\"")

class SsstikException(message: String) : IOException(message)

internal fun isTikTokHost(host: String): Boolean =
    host.equals("tiktok.com", ignoreCase = true) || host.endsWith(".tiktok.com", ignoreCase = true)

internal fun extractTikTokUrl(text: String): String? {
    val match = Regex("https?://[^\\s]+").find(text.trim()) ?: return null
    val candidate = match.value.trimEnd(',', '.', ';', '!', '?', ')', ']', '}', '"', '\'')
    val host = runCatching { URI(candidate).host }.getOrNull() ?: return null
    return if (isTikTokHost(host)) candidate else null
}

private fun decodeHtml(value: String): String = value
    .replace("&amp;", "&")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&apos;", "'")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&nbsp;", " ")

private fun cleanUrl(value: String): String = decodeHtml(value).trimEnd(';', ',', '.')

private fun matchingText(html: String, className: String): String? {
    val regex = Regex(
        "<[^>]+class=\"[^\"]*${Regex.escape(className)}[^\"]*\"[^>]*>(.*?)</[^>]+>",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )
    val raw = regex.find(html)?.groupValues?.get(1)?.trim() ?: return null
    val text = raw.replace(Regex("<[^>]+>"), "").trim()
    return decodeHtml(text).takeIf { it.isNotBlank() }
}

internal fun parseVideoUrl(html: String): String? = parseDownloadMedia(html).videoUrl

/**
 * Extrae las imágenes originales de un post de fotos desde el JSON público de TikTok.
 * El servicio sólo expone miniaturas de 300x605; aquí vienen en resolución completa
 * (p. ej. 1084x2188). No abre ningún navegador: es una petición HTTP normal.
 */
internal fun parseHdImageUrls(pageHtml: String): List<String> {
    val matcher = SCRIPT_PATTERN.matcher(pageHtml)
    while (matcher.find()) {
        val body = matcher.group(1).orEmpty()
        val imagesArray = extractImagesArray(body) ?: continue

        // Sólo se miran los urlList dentro de imagePost.images (no cover/shareCover).
        val result = mutableListOf<String>()
        val lists = URL_LIST_PATTERN.matcher(imagesArray)
        while (lists.find()) {
            // urlList trae CDNs alternativos de la misma imagen; se toma el primero.
            val urls = JSON_URL_PATTERN.matcher(lists.group(1))
            while (urls.find()) {
                val url = decodeJsonEscapes(urls.group(1))
                if (url.startsWith("https://") && url.contains("tiktokcdn")) {
                    if (url !in result) result += url
                    break
                }
            }
        }
        if (result.isNotEmpty()) return result
    }
    return emptyList()
}

/** Devuelve el array `images` completo, respetando corchetes dentro de cadenas. */
private fun extractImagesArray(body: String): String? {
    val imagePostIndex = body.indexOf("\"imagePost\"")
    if (imagePostIndex < 0) return null
    val open = body.indexOf('[', imagePostIndex)
    if (open < 0) return null

    var depth = 0
    var inString = false
    var escaped = false
    for (index in open until body.length) {
        val char = body[index]
        if (inString) {
            when {
                escaped -> escaped = false
                char == '\\' -> escaped = true
                char == '"' -> inString = false
            }
            continue
        }
        when (char) {
            '"' -> inString = true
            '[' -> depth++
            ']' -> {
                depth--
                if (depth == 0) return body.substring(open, index + 1)
            }
        }
    }
    return null
}

private fun decodeJsonEscapes(value: String): String = value
    .replace("\\u002F", "/", ignoreCase = true)
    .replace("\\/", "/")
    .replace("&amp;", "&")

/** Parser puro: convierte el HTML de la respuesta del servicio en medios descargables. */
internal fun parseDownloadMedia(html: String): DownloadMedia {
    val decoded = decodeHtml(html)

    val videoUrl = VIDEO_URL_PATTERN.matcher(decoded).let { m -> if (m.find()) m.group() else null }

    val variants = mutableListOf<Pair<String, String>>()
    val variantMatcher = VARIANT_URL_PATTERN.matcher(decoded)
    while (variantMatcher.find()) {
        variants += variantMatcher.group(1).orEmpty().lowercase() to cleanUrl(variantMatcher.group())
    }

    val previewVariant = variants.firstOrNull { it.first == "v" }?.second
    val mp3Url = variants.firstOrNull { it.first == "m" }?.second
    val posterUrl = variants.firstOrNull { it.first == "p" }?.second
        ?: variants.firstOrNull { it.first == "s" }?.second

    // Algunas respuestas no exponen el href principal; el variante /v/ es el mismo MP4 sin marca de agua.
    val resolvedVideoUrl = videoUrl ?: previewVariant
    val previewUrl = previewVariant ?: resolvedVideoUrl

    // /a/ es el avatar (100x100), no una imagen de la publicación: se excluye.
    val imageUrls = (listOfNotNull(posterUrl) +
        variants.filter { it.first == "p" || it.first == "s" }.map { it.second })
        .distinct()

    return DownloadMedia(
        videoUrl = resolvedVideoUrl,
        previewUrl = previewUrl,
        posterUrl = posterUrl ?: imageUrls.firstOrNull(),
        mp3Url = mp3Url,
        imageUrls = imageUrls,
        title = matchingText(decoded, "ssr-caption"),
        author = matchingText(decoded, "ssr-author"),
        duration = matchingText(decoded, "ssr-dur")
    )
}

object SsstikRepository {

    suspend fun resolve(videoUrl: String): DownloadMedia = withContext(Dispatchers.IO) {
        val (token, cookie) = fetchToken()

        val body = buildString {
            append("id=").append(URLEncoder.encode(videoUrl, "UTF-8"))
            append("&locale=en")
            append("&tt=").append(URLEncoder.encode(token, "UTF-8"))
        }.toByteArray(Charsets.UTF_8)

        val connection = URL(SERVICE_RESOLVE_URL).openConnection() as HttpURLConnection
        val responseHtml = try {
            connection.apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                setRequestProperty("Accept", "text/html,application/xhtml+xml")
                setRequestProperty("HX-Request", "true")
                setRequestProperty("HX-Current-URL", SERVICE_BASE_URL)
                setRequestProperty("Origin", serviceOrigin())
                setRequestProperty("Referer", SERVICE_BASE_URL)
                if (cookie.isNotBlank()) setRequestProperty("Cookie", cookie)
                setFixedLengthStreamingMode(body.size)
            }
            connection.outputStream.use { it.write(body) }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw SsstikException("El servicio respondió ${connection.responseCode}")
            }
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }

        val media = parseDownloadMedia(responseHtml)
        val enriched = if (!media.hasVideo || media.hasImages) {
            val hdImages = fetchHdImages(videoUrl)
            if (hdImages.isNotEmpty()) {
                media.copy(
                    imageUrls = hdImages,
                    posterUrl = hdImages.first(),
                    previewUrl = media.previewUrl ?: hdImages.first()
                )
            } else media
        } else media

        if (!enriched.hasVideo && !enriched.hasImages) {
            throw SsstikException("El servicio no devolvió un video ni imágenes. Prueba con otro enlace público.")
        }
        enriched
    }

    suspend fun resolveDownloadUrl(videoUrl: String): String =
        resolve(videoUrl).videoUrl
            ?: throw SsstikException("El servicio no devolvió un enlace de video. Prueba con otro enlace público.")

    /** Mejora best-effort: si falla, seguimos con las miniaturas del servicio. */
    private fun fetchHdImages(videoUrl: String): List<String> {
        val connection = URL(videoUrl).openConnection() as HttpURLConnection
        return try {
            connection.apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return emptyList()
            // La URL inicial ya se validó; una redirección no puede salir del dominio de TikTok.
            if (!isTikTokHost(connection.url.host)) return emptyList()
            val html = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseHdImageUrls(html)
        } catch (_: Exception) {
            emptyList()
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchToken(): Pair<String, String> {
        val connection = URL(SERVICE_BASE_URL).openConnection() as HttpURLConnection
        val result = try {
            connection.apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("User-Agent", USER_AGENT)
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw SsstikException("No se pudo conectar con el servicio (${connection.responseCode})")
            }
            val cookie = connection.headerFields["Set-Cookie"]
                ?.map { it.substringBefore(";") }
                ?.joinToString("; ")
                .orEmpty()

            val html = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val matcher = TOKEN_PATTERN.matcher(html)
            val token = if (matcher.find()) matcher.group(1) else null
            if (token.isNullOrBlank()) {
                throw SsstikException("No se pudo obtener el token del servicio")
            }
            token to cookie
        } finally {
            connection.disconnect()
        }
        return result
    }
}
