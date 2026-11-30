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

/** Endpoint del reproductor de YouTube, contactado directamente desde Kotlin. */
internal val YOUTUBE_API_HOST: String by lazy { decodeObfuscated("d3d3LnlvdXR1YmUuY29t") }
internal val YOUTUBE_PLAYER_PATH: String by lazy {
    decodeObfuscated("L3lvdXR1YmVpL3YxL3BsYXllcj9wcmV0dHlQcmludD1mYWxzZQ==")
}

/** Agentes de los clientes públicos usados para consultar el reproductor. */
internal val YOUTUBE_VR_AGENT: String by lazy {
    decodeObfuscated(
        "Y29tLmdvb2dsZS5hbmRyb2lkLmFwcHMueW91dHViZS52ci5vY3VsdXMvMS42NS4xMCAoTGludXg7IFU7IEFuZHJvaWQgMTJMOyBldXJla2EtdXNlciBCdWlsZC9TUTNBLjIyMDYwNS4wMDkuQTEpIGd6aXA="
    )
}
internal val YOUTUBE_IOS_AGENT: String by lazy {
    decodeObfuscated(
        "Y29tLmdvb2dsZS5pb3MueW91dHViZS8yMS4yNi40IChpUGhvbmUxNiwyOyBVOyBDUFUgaU9TIDE4XzNfMSBsaWtlIE1hYyBPUyBYOyk="
    )
}

internal val FACEBOOK_SITE_HOST: String by lazy { decodeObfuscated("ZmRvd25sb2FkZXIubmV0") }
internal val FACEBOOK_SITE_PATH: String by lazy { decodeObfuscated("L2Vz") }
internal val FACEBOOK_VERIFY_PATH: String by lazy { decodeObfuscated("L2FwaS91c2VydmVyaWZ5") }
internal val FACEBOOK_SEARCH_HOST: String by lazy { decodeObfuscated("djMuZmRvd25sb2FkZXIubmV0") }
internal val FACEBOOK_SEARCH_PATH: String by lazy { decodeObfuscated("L2FwaS9hamF4U2VhcmNo") }

internal fun trustedUrl(host: String, path: String = ""): String = "$HTTPS_PREFIX$host$path"
