package com.tiktokdownloader.app.data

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

internal val SERVICE_BASE_URL: String by lazy { "$HTTPS_PREFIX$SERVICE_HOST/" }
internal val SERVICE_RESOLVE_URL: String by lazy { "${SERVICE_BASE_URL}abc?url=dl" }

internal fun serviceOrigin(): String = "$HTTPS_PREFIX$SERVICE_HOST"

/** Sitio que entrega la sesión y atiende las peticiones de resolución de YouTube. */
internal val YOUTUBE_SITE_HOST: String by lazy { decodeObfuscated("eW91dHViZXZpZGVvZG93bmxvYWRlci5zaXRl") }
internal val YOUTUBE_DOWNLOAD_PATH: String by lazy { decodeObfuscated("L2VzL2Rvd25sb2FkMi8=") }
internal val YOUTUBE_RESOLVE_PATH: String by lazy { decodeObfuscated("L2FwaS9yZXNvbHZl") }
internal val YOUTUBE_TRACK_PATH: String by lazy { decodeObfuscated("L2FwaS90cmFjaw==") }
internal val YOUTUBE_STATUS_PATH: String by lazy { decodeObfuscated("L2FwaS9zdGF0dXM=") }

/**
 * Host exacto del servicio de verificación. El sufijo con punto inicial cubre
 * además los subdominios de challenge; ninguno se usa en la API ni descargas.
 */
internal val YOUTUBE_CHALLENGE_APEX_HOST: String by lazy {
    decodeObfuscated("Y2hhbGxlbmdlcy5jbG91ZGZsYXJlLmNvbQ==")
}
internal val YOUTUBE_CHALLENGE_HOSTS: String by lazy { decodeObfuscated("LmNoYWxsZW5nZXMuY2xvdWRmbGFyZS5jb20=") }

internal val FACEBOOK_SITE_HOST: String by lazy { decodeObfuscated("ZmRvd25sb2FkZXIubmV0") }
internal val FACEBOOK_SITE_PATH: String by lazy { decodeObfuscated("L2Vz") }
internal val FACEBOOK_VERIFY_PATH: String by lazy { decodeObfuscated("L2FwaS91c2VydmVyaWZ5") }
internal val FACEBOOK_SEARCH_HOST: String by lazy { decodeObfuscated("djMuZmRvd25sb2FkZXIubmV0") }
internal val FACEBOOK_SEARCH_PATH: String by lazy { decodeObfuscated("L2FwaS9hamF4U2VhcmNo") }

internal fun trustedUrl(host: String, path: String = ""): String = "$HTTPS_PREFIX$host$path"
