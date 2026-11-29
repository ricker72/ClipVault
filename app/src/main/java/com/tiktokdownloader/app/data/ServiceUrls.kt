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
private val SERVICE_HOST: String by lazy { decodeObfuscated("c3NzdGlrLmlv") }

internal val SERVICE_BASE_URL: String by lazy { "https://$SERVICE_HOST/" }
internal val SERVICE_RESOLVE_URL: String by lazy { "${SERVICE_BASE_URL}abc?url=dl" }

internal fun serviceOrigin(): String = "https://$SERVICE_HOST"
