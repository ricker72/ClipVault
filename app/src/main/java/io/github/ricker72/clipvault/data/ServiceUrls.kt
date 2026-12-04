package io.github.ricker72.clipvault.data

import java.net.URI

private const val BASE64_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

/** Decodificador Base64 propio: funciona desde API 24 y en los tests JVM sin android.util.Base64. */
internal fun decodeObfuscated(encoded: String): String {
    val bytes = mutableListOf<Byte>()
    var buffer = 0
    var bits = 0
    for (char in encoded) {
        if (char == '=') break
        val index = BASE64_ALPHABET.indexOf(char)
        if (index < 0) continue
        buffer = (buffer shl 6) or index
        bits += 6
        if (bits >= 8) {
            bits -= 8
            bytes.add((buffer shr bits).toByte())
            buffer = buffer and ((1 shl bits) - 1)
        }
    }
    return String(bytes.toByteArray(), Charsets.UTF_8)
}

/** Host del servicio, decodificado en runtime para no dejar la dirección en claro en el código. */
internal val SERVICE_HOST: String by lazy { decodeObfuscated("c3NzdGlrLmlv") }

internal val HTTPS_PREFIX: String by lazy { decodeObfuscated("aHR0cHM6Ly8=") }
internal val HTTP_PREFIX: String by lazy { decodeObfuscated("aHR0cDovLw==") }

internal const val MOBILE_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36"

/**
 * Facebook sirve a los agentes móviles una página reducida que sólo incluye
 * `og:video` en baja resolución. La versión de escritorio publica las URLs
 * completas (`browser_native_hd_url` / `browser_native_sd_url`), así que la
 * lectura de páginas públicas usa este agente.
 */
internal const val FACEBOOK_PAGE_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36"

internal val SERVICE_BASE_URL: String by lazy { "$HTTPS_PREFIX$SERVICE_HOST/" }
internal val SERVICE_RESOLVE_URL: String by lazy { "${SERVICE_BASE_URL}abc?url=dl" }

internal fun serviceOrigin(): String = "$HTTPS_PREFIX$SERVICE_HOST"

/** Endpoint del reproductor de YouTube, contactado directamente desde Kotlin. */
internal val YOUTUBE_API_HOST: String by lazy { decodeObfuscated("d3d3LnlvdXR1YmUuY29t") }
internal val YOUTUBE_PLAYER_PATH: String by lazy {
    decodeObfuscated("L3lvdXR1YmVpL3YxL3BsYXllcj9wcmV0dHlQcmludD1mYWxzZQ==")
}

/** Agentes de los clientes públicos usados para consultar el reproductor. */
internal val YOUTUBE_ANDROID_AGENT: String by lazy {
    decodeObfuscated(
        "Y29tLmdvb2dsZS5hbmRyb2lkLnlvdXR1YmUvMjAuMTAuMzggKExpbnV4OyBVOyBBbmRyb2lkIDEzOyBlbl9VUykgZ3ppcA=="
    )
}
/** Emite un identificador de visitante sin cargar páginas web ni usar cookies. */
internal val YOUTUBE_VISITOR_PATH: String by lazy {
    decodeObfuscated("L3lvdXR1YmVpL3YxL3Zpc2l0b3JfaWQ/cHJldHR5UHJpbnQ9ZmFsc2U=")
}

/**
 * Agente del cliente VISIONOS. Sus URLs firmadas aceptan rangos profundos,
 * mientras que el perfil ANDROID devuelve 403 pasados ~10 MiB.
 */
internal val YOUTUBE_VISIONOS_AGENT: String by lazy {
    decodeObfuscated(
        "TW96aWxsYS81LjAgKE1hY2ludG9zaDsgSW50ZWwgTWFjIE9TIFggMTVfN18zKSBBcHBsZVdlYktpdC82MDUuMS4xNSAoS0hUTUwsIGxpa2UgR2Vja28pIFZlcnNpb24vMjYuMCBTYWZhcmkvNjA1LjEuMTU="
    )
}
internal val FACEBOOK_SITE_HOST: String by lazy { decodeObfuscated("ZmRvd25sb2FkZXIubmV0") }
internal val FACEBOOK_SITE_PATH: String by lazy { decodeObfuscated("L2Vz") }
internal val FACEBOOK_VERIFY_PATH: String by lazy { decodeObfuscated("L2FwaS91c2VydmVyaWZ5") }
internal val FACEBOOK_SEARCH_HOST: String by lazy { decodeObfuscated("djMuZmRvd25sb2FkZXIubmV0") }
internal val FACEBOOK_SEARCH_PATH: String by lazy { decodeObfuscated("L2FwaS9hamF4U2VhcmNo") }

internal fun trustedUrl(host: String, path: String = ""): String = "$HTTPS_PREFIX$host$path"

/**
 * Cabeceras mínimas para pedir el MP4/CDN de una plataforma.
 *
 * Los CDN de TikTok devuelven `204 No Content` si la petición no lleva un
 * `User-Agent`; el reproductor y el gestor de descargas del sistema no siempre
 * envían uno propio. Añadirlo de forma explícita hace que el mismo enlace que
 * resuelve la app se pueda descargar y reproducir.
 */
internal fun mediaRequestHeaders(url: String): Map<String, String> {
    val headers = mutableMapOf(
        "User-Agent" to MOBILE_AGENT,
        "Accept" to "*/*"
    )
    val host = runCatching { URI(url).host }.getOrNull()?.lowercase().orEmpty()
    val isTikTokCdn = host.endsWith("tiktok.com") ||
        host.endsWith("tiktokcdn.com") ||
        host.endsWith("tiktokcdn-us.com") ||
        host.endsWith("tiktokv.com") ||
        host.endsWith("tikcdn.io")
    if (isTikTokCdn) {
        headers["Referer"] = "https://www.tiktok.com/"
        MediaSessionCookies.headerFor(url)?.let { headers["Cookie"] = it }
    }
    return headers
}
