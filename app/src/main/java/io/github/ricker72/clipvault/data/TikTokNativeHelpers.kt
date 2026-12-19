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
    .replace("&", "&")
    .replace(""", "\"")
    .replace("&#39;", "'")
    .replace("'", "'")
    .replace("<", "<")
    .replace(">", ">")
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
    .replace("&", "&")

/**
 * Puntuación heurística de calidad para una URL de imagen de TikTok.
 * Prefiere originales / display sin parámetros de miniatura y resoluciones altas.
 */
private fun imageUrlQualityScore(url: String): Int {
    val lower = url.lowercase()
    var score = 0
    if ("~tplv" !in lower && "resize" !in lower && "crop" !in lower) score += 50
    if ("original" in lower || "origin" in lower) score += 40
    if ("display" in lower) score += 20
    if ("thumb" in lower || "cover" in lower || "300x" in lower || "405x" in lower) score -= 40
    val dim = Regex("(\\d{3,4})x(\\d{3,4})").find(lower)
    if (dim != null) {
        val w = dim.groupValues[1].toIntOrNull() ?: 0
        val h = dim.groupValues[2].toIntOrNull() ?: 0
        score += minOf(w, h).coerceAtMost(2000) / 10
    }
    score += (url.length / 50).coerceAtMost(10)
    return score
}

/**
 * Extrae las imágenes originales de un post de fotos de TikTok desde el HTML de la
 * página pública. Elige por slide la URL de mayor calidad (sin miniatura).
 */
internal fun parseHdImageUrls(pageHtml: String): List<String> {
    val matcher = SCRIPT_PATTERN.matcher(pageHtml)
    while (matcher.find()) {
        val body = matcher.group(1).orEmpty()
        val imagesArray = extractImagesArray(body) ?: continue

        val result = mutableListOf<String>()
        val lists = URL_LIST_PATTERN.matcher(imagesArray)
        while (lists.find()) {
            val candidates = mutableListOf<String>()
            val urls = JSON_URL_PATTERN.matcher(lists.group(1).orEmpty())
            while (urls.find()) {
                val url = decodeJsonEscapes(urls.group(1).orEmpty())
                if (url.startsWith(HTTPS_PREFIX, ignoreCase = true) && isCdnUrl(url)) {
                    candidates += url
                }
            }
            val best = candidates.maxByOrNull(::imageUrlQualityScore)
            if (best != null && best !in result) result += best
        }
        if (result.isNotEmpty()) return result
    }
    return emptyList()
}
