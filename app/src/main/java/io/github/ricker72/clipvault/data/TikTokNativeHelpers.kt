package io.github.ricker72.clipvault.data

import java.net.URI
import java.util.regex.Pattern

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

/** Extrae un enlace de TikTok de un texto pegado. Devuelve null si no pertenece a TikTok. */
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

private val SCRIPT_PATTERN = Pattern.compile("<script[^>]*>(.*?)</script>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)
private val URL_LIST_PATTERN = Pattern.compile("\"urlList\"\\s*:\\s*\\[(.*?)\\]", Pattern.DOTALL)
private val JSON_URL_PATTERN = Pattern.compile(
    "\"(" + Regex.escape(HTTPS_PREFIX.dropLast(2)) + "[^\"]+)\""
)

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

/**
 * Extrae las imágenes originales de un post de fotos de TikTok desde el HTML de la
 * página pública. Las miniaturas del servicio son de 300x605; aquí vienen en resolucion
 * completa. Es una petición HTTP normal, no abre navegador.
 */
internal fun parseHdImageUrls(pageHtml: String): List<String> {
    val matcher = SCRIPT_PATTERN.matcher(pageHtml)
    while (matcher.find()) {
        val body = matcher.group(1).orEmpty()
        val imagesArray = extractImagesArray(body) ?: continue

        val result = splitJsonObjects(imagesArray).mapNotNull { image ->
            val source = findJsonObject(image, "imageURL")
                ?: findJsonObject(image, "displayImage")
                ?: findJsonObject(image, "display_image")
                ?: return@mapNotNull null
            val candidates = jsonStringArray(source, "urlList")
                .ifEmpty { jsonStringArray(source, "url_list") }
                .map(::decodeJsonEscapes)
                .filter { it.startsWith(HTTPS_PREFIX, ignoreCase = true) && isCdnUrl(it) }
            selectBestTikTokImageUrl(candidates)
        }.distinct()

        if (result.isNotEmpty()) return result
    }
    return emptyList()
}

/**
 * Elige la variante con mayor dimensión explícita. Si las URLs no declaran
 * tamaño, conserva la primera variante oficial que entrega TikTok.
 */
internal fun selectBestTikTokImageUrl(urls: List<String>): String? =
    urls.withIndex()
        .filter { isCdnUrl(it.value) }
        .maxWithOrNull(
            compareBy<IndexedValue<String>> { imageUrlPixelArea(it.value) }
                .thenBy { -it.index }
        )
        ?.value

private fun imageUrlPixelArea(url: String): Long {
    val tplv = Regex("""(?i)~tplv[^/?#]*:(\d{2,5}):(\d{2,5})""").find(url)
    if (tplv != null) {
        val width = tplv.groupValues[1].toLongOrNull() ?: 0L
        val height = tplv.groupValues[2].toLongOrNull() ?: 0L
        return width * height
    }

    val width = Regex("""(?i)(?:[?&]|\b)(?:width|w)=(\d{2,5})""")
        .find(url)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
    val height = Regex("""(?i)(?:[?&]|\b)(?:height|h)=(\d{2,5})""")
        .find(url)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
    if (width > 0L && height > 0L) return width * height
    if (width > 0L || height > 0L) return maxOf(width, height) * maxOf(width, height)

    val dimensions = Regex("""(?i)(?:^|[/_=-])(\d{2,5})x(\d{2,5})(?:[/_.?&=-]|$)""")
        .find(url) ?: return 0L
    val w = dimensions.groupValues[1].toLongOrNull() ?: 0L
    val h = dimensions.groupValues[2].toLongOrNull() ?: 0L
    return w * h
}
