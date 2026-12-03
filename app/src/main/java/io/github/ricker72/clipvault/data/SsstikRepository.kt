package io.github.ricker72.clipvault.data

import androidx.annotation.StringRes
import io.github.ricker72.clipvault.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.util.regex.Pattern

private const val USER_AGENT = MOBILE_AGENT

private val TIKCDN_HOST: String by lazy { decodeObfuscated("dGlrY2RuLmlv") }
private val SERVICE_PATH_PREFIX: String by lazy { decodeObfuscated("L3Nzc3Rpay8=") }

private val TOKEN_PATTERN = Pattern.compile("s_tt\\s*=\\s*'([^']+)'")
private val VIDEO_URL_PATTERN = Pattern.compile(
    Regex.escape(HTTPS_PREFIX) + Regex.escape(TIKCDN_HOST) + Regex.escape(SERVICE_PATH_PREFIX) +
        "\\d+\\?st=[^\"'&<>\\s]+&e=\\d+"
)
private val VARIANT_URL_PATTERN = Pattern.compile(
    Regex.escape(HTTPS_PREFIX) + Regex.escape(TIKCDN_HOST) + Regex.escape(SERVICE_PATH_PREFIX) +
        "(p|v|m|a|s)/[^\"'<>\\s]+",
    Pattern.CASE_INSENSITIVE
)
private val SCRIPT_PATTERN = Pattern.compile("<script[^>]*>(.*?)</script>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)
private val URL_LIST_PATTERN = Pattern.compile("\"urlList\"\\s*:\\s*\\[(.*?)\\]", Pattern.DOTALL)
private val JSON_URL_PATTERN = Pattern.compile(
    "\"(" + Regex.escape(HTTPS_PREFIX.dropLast(2)) + "[^\"]+)\""
)

/** Ruta directa del boton HD y su token `tt`, extraidos del HTML de respuesta. */
private val HD_DIRECT_PATTERN = Pattern.compile(
    "data-directurl=\"(/abc\\?url=[^\"]+)\""
)
private val HD_TOKEN_PATTERN = Pattern.compile(
    "<input[^>]+name=\"tt\"[^>]*value=\"([^\"]+)\""
)

internal data class HdDownloadRequest(val directPath: String, val token: String)

/**
 * Extrae la petición POST htmx del boton HD (`data-directurl` + `tt`). Devuelve
 * null si faltan alguno de los dos campos.
 */
internal fun parseHdRequest(html: String): HdDownloadRequest? {
    val direct = HD_DIRECT_PATTERN.matcher(html).let { m -> if (m.find()) m.group(1) else null } ?: return null
    val token = HD_TOKEN_PATTERN.matcher(html).let { m -> if (m.find()) m.group(1) else null } ?: return null
    return HdDownloadRequest(direct, token).takeIf { it.token.isNotBlank() }
}

/**
 * Valida la cabecera `hx-redirect` del POST HD: solo https y host permitido de
 * TikTok (incluye `tikcdn.io`). Cualquier otra cosa se descarta.
 */
internal fun parseHdRedirect(value: String?): String? {
    val url = value?.trim() ?: return null
    return if (url.startsWith(HTTPS_PREFIX, ignoreCase = true)
        && AllowedHosts.isAllowed(url, AllowedHosts.forPlatform(Platform.TIKTOK))) {
        url
    } else null
}

/**
 * Construye la lista de calidades de TikTok: HD primero (si se obtuvo) y SD
 * despues, sin duplicados. Cuando no hay HD queda solo la fila SD.
 */
internal fun buildTikTokQualities(sdUrl: String?, hdUrl: String?): List<VideoQuality> {
    val qualities = mutableListOf<VideoQuality>()
    if (!hdUrl.isNullOrBlank()) {
        qualities += VideoQuality(label = "HD", height = 720, videoUrl = hdUrl)
    }
    if (!sdUrl.isNullOrBlank() && sdUrl != hdUrl) {
        qualities += VideoQuality(label = "SD", height = 480, videoUrl = sdUrl)
    }
    return qualities
}

class SsstikException(message: String) : IOException(message)

private val TIKTOK_HOST: String by lazy { decodeObfuscated("dGlrdG9rLmNvbQ==") }
private val TIKTOK_SUBDOMAIN: String by lazy { decodeObfuscated("LnRpa3Rvay5jb20=") }
private val TIKTOK_CDN_HOST: String by lazy { decodeObfuscated("dGlrdG9rY2RuLmNvbQ==") }
private val TIKTOK_CDN_SUBDOMAIN: String by lazy { decodeObfuscated("LnRpa3Rva2Nkbi5jb20=") }
private val TIKTOK_CDN_US: String by lazy { decodeObfuscated("dGlrdG9rY2RuLXVzLmNvbQ==") }
private val TIKTOK_CDN_US_SUBDOMAIN: String by lazy { decodeObfuscated("LnRpa3Rva2Nkbi11cy5jb20=") }
private val TIKTOK_V: String by lazy { decodeObfuscated("dGlrdG9rdi5jb20=") }
private val TIKTOK_V_SUBDOMAIN: String by lazy { decodeObfuscated("LnRpa3Rva3YuY29t") }

internal fun isTikTokHost(host: String): Boolean =
    host.equals(TIKTOK_HOST, ignoreCase = true) || host.endsWith(TIKTOK_SUBDOMAIN, ignoreCase = true)

internal fun isCdnHost(host: String): Boolean =
    host.equals(TIKTOK_CDN_HOST, ignoreCase = true) ||
        host.endsWith(TIKTOK_CDN_SUBDOMAIN, ignoreCase = true) ||
        host.equals(TIKTOK_CDN_US, ignoreCase = true) ||
        host.endsWith(TIKTOK_CDN_US_SUBDOMAIN, ignoreCase = true) ||
        host.equals(TIKTOK_V, ignoreCase = true) ||
        host.endsWith(TIKTOK_V_SUBDOMAIN, ignoreCase = true)

private fun isCdnUrl(url: String): Boolean {
    val host = runCatching { URI(url).host }.getOrNull() ?: return false
    return isCdnHost(host)
}

internal fun extractTikTokUrl(text: String): String? {
    val candidate = extractSingleUrl(text) ?: return null
    val host = runCatching { URI(candidate).host }.getOrNull() ?: return null
    return candidate.takeIf { isTikTokHost(host) }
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
            val urls = JSON_URL_PATTERN.matcher(lists.group(1).orEmpty())
            while (urls.find()) {
                val url = decodeJsonEscapes(urls.group(1).orEmpty())
                if (url.startsWith(HTTPS_PREFIX, ignoreCase = true) && isCdnUrl(url)) {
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

object SsstikRepository : PlatformResolver {

    override suspend fun resolve(videoUrl: String): DownloadMedia = withContext(Dispatchers.IO) {
        val link = extractTikTokUrl(videoUrl)
            ?: throw localizedException(R.string.error_invalid_platform_link, "TikTok")
        // Los enlaces cortos (vm.tiktok.com, m.tiktok.com/v/…) se normalizan a la
        // URL canónica @usuario/video/id antes de pedirla al servicio.
        val validated = expandShortLink(link) ?: link
        val (token, cookie) = fetchToken()

        val body = buildString {
            append("id=").append(URLEncoder.encode(validated, "UTF-8"))
            append("&locale=en")
            append("&tt=").append(URLEncoder.encode(token, "UTF-8"))
        }.toByteArray(Charsets.UTF_8)

        val headers = mutableMapOf(
            "User-Agent" to USER_AGENT,
            "Content-Type" to "application/x-www-form-urlencoded; charset=UTF-8",
            "Accept" to "text/html,application/xhtml+xml",
            "HX-Request" to "true",
            "HX-Current-URL" to SERVICE_BASE_URL,
            "Origin" to serviceOrigin(),
            "Referer" to SERVICE_BASE_URL
        )
        if (cookie.isNotBlank()) headers["Cookie"] = cookie

        val responseHtml = postTrusted(
            url = SERVICE_RESOLVE_URL,
            allowedHosts = setOf(SERVICE_HOST),
            body = body,
            headers = headers
        )

        // Respuesta vacía o "rate limited": el servicio está sobrecargado, no que el
        // enlace no tenga vídeo. Error claro y reintentable.
        if (responseHtml.isBlank() || isServiceUnavailable(responseHtml)) {
            throw localizedException(R.string.error_service_busy)
        }

        val media = parseDownloadMedia(responseHtml)
        val enriched = if (!media.hasVideo || media.hasImages) {
            val hdImages = fetchHdImages(validated)
            if (hdImages.isNotEmpty()) {
                media.copy(
                    imageUrls = hdImages,
                    posterUrl = hdImages.first(),
                    previewUrl = media.previewUrl ?: hdImages.first()
                )
            } else media
        } else media

        val hd = fetchHdVideoUrl(responseHtml, cookie)
        val finalMedia = enriched.copy(
            videoUrl = hd ?: enriched.videoUrl,
            videoQualities = buildTikTokQualities(enriched.videoUrl, hd)
        )

        if (!finalMedia.hasVideo && !finalMedia.hasImages) {
            throw localizedException(R.string.error_service_no_video)
        }
        finalMedia
    }

    suspend fun resolveDownloadUrl(videoUrl: String): String =
        resolve(videoUrl).videoUrl
            ?: throw localizedException(R.string.error_service_no_video_link)

    /** Mejora best-effort: si falla, seguimos con las miniaturas del servicio. */
    private fun fetchHdImages(videoUrl: String): List<String> = try {
        // Cada salto se valida ANTES de hacerse; las redirecciones automáticas
        // permitirían alcanzar hosts internos aunque la URL inicial sea de TikTok.
        val connection = openTrustedConnection(
            videoUrl,
            allowHost = { isTikTokHost(it) || isCdnHost(it) },
            configure = {
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            }
        )
        try {
            parseHdImageUrls(readTextLimited(connection))
        } finally {
            connection.disconnect()
        }
    } catch (_: Exception) {
        emptyList()
    }

    /**
     * Mejor esfuerzo: ejecuta el POST htmx del boton HD y lee la cabecera
     * `hx-redirect`. Cualquier fallo devuelve null sin romper la resolucion.
     */
    private fun fetchHdVideoUrl(responseHtml: String, cookie: String): String? {
        val request = parseHdRequest(responseHtml) ?: return null
        val directUrl = "$SERVICE_BASE_URL${request.directPath}"
        val body = "tt=${URLEncoder.encode(request.token, "UTF-8")}"
        return try {
            val connection = openTrustedConnection(
                initialUrl = directUrl,
                allowHost = { host -> AllowedHosts.hostMatches(host, setOf(SERVICE_HOST)) },
                configure = {
                    requestMethod = "POST"
                    doOutput = true
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                    setRequestProperty("Accept", "text/html,application/xhtml+xml")
                    setRequestProperty("HX-Request", "true")
                    setRequestProperty("HX-Current-URL", SERVICE_BASE_URL)
                    setRequestProperty("Origin", serviceOrigin())
                    setRequestProperty("Referer", SERVICE_BASE_URL)
                    if (cookie.isNotBlank()) setRequestProperty("Cookie", cookie)
                    setFixedLengthStreamingMode(body.toByteArray(Charsets.UTF_8).size)
                },
                prepare = { outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) } }
            )
            try {
                parseHdRedirect(connection.getHeaderField("hx-redirect"))
            } finally {
                connection.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchToken(): Pair<String, String> {
        val connection = openTrustedConnection(
            initialUrl = SERVICE_BASE_URL,
            allowHost = { host -> AllowedHosts.hostMatches(host, setOf(SERVICE_HOST)) },
            configure = { setRequestProperty("User-Agent", USER_AGENT) }
        )
        val result = try {
            val cookie = connection.headerFields["Set-Cookie"]
                ?.map { it.substringBefore(";") }
                ?.joinToString("; ")
                .orEmpty()

            val html = readTextLimited(connection)
            val matcher = TOKEN_PATTERN.matcher(html)
            val token = if (matcher.find()) matcher.group(1) else null
            if (token.isNullOrBlank()) {
                throw localizedException(R.string.error_service_token)
            }
            token to cookie
        } finally {
            connection.disconnect()
        }
        return result
    }

    /**
     * Expande enlaces cortos de TikTok (`vm.tiktok.com/…`, `m.tiktok.com/v/…`) a la
     * URL canónica `@usuario/video/…` siguiendo únicamente redirecciones dentro de
     * tiktok.com. Devuelve null si no se puede expandir de forma segura.
     */
    internal fun expandShortLink(url: String, requireHttps: Boolean = true): String? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val host = uri.host.orEmpty().lowercase()
        val path = uri.path.orEmpty()
        // Ya es una URL canónica de vídeo de TikTok: no hace falta expandir.
        if (host.endsWith("tiktok.com") && path.contains("/video/")) return url

        return try {
            val connection = openTrustedConnection(
                initialUrl = url,
                allowHost = { h -> h.endsWith("tiktok.com", ignoreCase = true) },
                requireHttps = requireHttps
            )
            try {
                val finalUrl = connection.url.toString()
                val finalUri = runCatching { URI(finalUrl) }.getOrNull() ?: return null
                val finalHost = finalUri.host.orEmpty().lowercase()
                val finalPath = finalUri.path.orEmpty()
                if (finalHost.endsWith("tiktok.com") && finalPath.contains("/video/")) finalUrl else null
            } finally {
                connection.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Respuesta vacía o "rate limited" del servicio: está sobrecargado, no es que falte vídeo. */
    internal fun isServiceUnavailable(html: String): Boolean =
        html.isBlank() ||
            Regex("(?i)too many requests|rate limit|temporarily unavailable|service unavailable").containsMatchIn(html)
}
