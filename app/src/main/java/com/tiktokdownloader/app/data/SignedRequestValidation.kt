package com.tiktokdownloader.app.data

import java.io.IOException

/**
 * Validaciones puras del puente de sesión. Se mantienen fuera de la UI para poder
 * probarlas en JVM sin depender de las clases stub de Android.
 */

/** Acepta únicamente el origen del sitio que entrega la sesión. */
internal fun isTrustedSigningOrigin(origin: String): Boolean =
    origin.equals(trustedUrl(YOUTUBE_SITE_HOST), ignoreCase = true)

/** Acepta únicamente la ruta del formulario que entrega el token. */
internal fun isTrustedDownloadPath(path: String): Boolean =
    path.equals(YOUTUBE_DOWNLOAD_PATH, ignoreCase = true)

/** Elimina caracteres de control y limita el tamaño antes de usar un valor como cabecera. */
internal fun sanitizeHeaderValue(value: String, maxLength: Int = 256): String =
    value.filter { it >= ' ' && it != '\u007F' }.trim().take(maxLength)

/** Cabeceras de la resolución, con credenciales saneadas y sólo si existen. */
internal fun signedRequestHeaders(
    cookies: String?,
    userAgent: String? = MOBILE_AGENT
): Map<String, String> {
    val safeAgent = userAgent?.let(::sanitizeHeaderValue)?.takeIf { it.isNotBlank() } ?: MOBILE_AGENT
    val headers = mutableMapOf(
        "Content-Type" to "application/json; charset=UTF-8",
        "Accept" to "application/json, text/plain, */*",
        "Accept-Language" to "es-419,es;q=0.9",
        "User-Agent" to safeAgent,
        "Origin" to trustedUrl(YOUTUBE_SITE_HOST),
        "Referer" to trustedUrl(YOUTUBE_SITE_HOST, YOUTUBE_DOWNLOAD_PATH)
    )

    val cleanCookies = cookies?.let { sanitizeHeaderValue(it, maxLength = 1_024) }
    if (!cleanCookies.isNullOrBlank()) headers["Cookie"] = cleanCookies

    return headers
}

/** El sitio pide verificación cuando devuelve estos códigos o textos. */
internal fun isVerificationError(value: String): Boolean {
    val clean = value.lowercase()
    return clean.contains("captcha") ||
        clean.contains("cf-mitigated") ||
        clean.contains("turnstile") ||
        clean.contains("challenge_required")
}

private val SESSION_TOKEN = Regex("^\\d{9,13}\\.[a-f0-9]{64}$")

/** Valida el token del formulario antes de reenviarlo en el cuerpo JSON. */
internal fun validatedSessionToken(token: String): String {
    val clean = token.trim()
    if (!SESSION_TOKEN.matches(clean)) {
        throw IOException("El sitio no devolvió una sesión válida. Inténtalo de nuevo.")
    }
    return clean
}

/** Escapa un valor para insertarlo en un cuerpo JSON sin dependencias externas. */
internal fun jsonQuote(value: String): String = buildString {
    append('"')
    for (char in value) {
        when (char) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            '\b' -> append("\\b")
            '\u000C' -> append("\\f")
            else -> if (char < ' ') append("\\u%04x".format(char.code)) else append(char)
        }
    }
    append('"')
}

/** Cuerpo de resolución para el enlace pedido y la sesión del formulario. */
internal fun youtubeResolveRequestBody(targetUrl: String, token: String): String {
    val validated = Platform.YOUTUBE.extractUrl(targetUrl)
        ?: throw IOException("El enlace de YouTube no es válido")
    val safeToken = validatedSessionToken(token)
    return buildString {
        append('{')
        append("\"url\":").append(jsonQuote(validated)).append(',')
        append("\"token\":").append(jsonQuote(safeToken)).append(',')
        append("\"website\":").append(jsonQuote("")).append(',')
        append("\"lang\":").append(jsonQuote("es")).append(',')
        append("\"page\":").append(jsonQuote(YOUTUBE_DOWNLOAD_PATH))
        append('}')
    }
}

/** Cuerpo de resolución cuando un enlace preparado caducó y hay que repetir la búsqueda. */
internal fun youtubeRefreshRequestBody(targetUrl: String, token: String): String {
    val validated = Platform.YOUTUBE.extractUrl(targetUrl)
        ?: throw IOException("El enlace de YouTube no es válido")
    val safeToken = validatedSessionToken(token)
    return buildString {
        append('{')
        append("\"url\":").append(jsonQuote(validated)).append(',')
        append("\"token\":").append(jsonQuote(safeToken)).append(',')
        append("\"website\":").append(jsonQuote("")).append(',')
        append("\"fresh\":true,")
        append("\"lang\":").append(jsonQuote("es")).append(',')
        append("\"page\":").append(jsonQuote(YOUTUBE_DOWNLOAD_PATH))
        append('}')
    }
}

/** Cuerpo de consulta de estado para un formato diferido del sitio. */
internal fun youtubeStatusRequestBody(format: YouTubeFormatOption, token: String): String {
    val safeToken = validatedSessionToken(token)
    require(format.provider.equals("youtube", ignoreCase = true)) {
        "El formato no pertenece a YouTube"
    }
    require(format.id.matches(Regex("[A-Za-z0-9_-]{1,64}"))) {
        "El identificador del formato no es válido"
    }
    require(format.kind.equals("video", ignoreCase = true) || format.kind.equals("audio", ignoreCase = true)) {
        "El tipo de formato no es válido"
    }
    require(format.label.matches(Regex("[A-Za-z0-9 ._-]{1,24}"))) {
        "La calidad del formato no es válida"
    }
    require(format.vkey.matches(Regex("[A-Za-z0-9_:-]{1,128}"))) {
        "La clave del formato no es válida"
    }
    return buildString {
        append('{')
        append("\"provider\":").append(jsonQuote(format.provider)).append(',')
        append("\"id\":").append(jsonQuote(format.id)).append(',')
        append("\"token\":").append(jsonQuote(safeToken)).append(',')
        append("\"vkey\":").append(jsonQuote(format.vkey)).append(',')
        append("\"name\":").append(jsonQuote(sanitizeHeaderValue(format.title))).append(',')
        append("\"kind\":").append(jsonQuote(format.kind.lowercase())).append(',')
        append("\"fmt\":").append(jsonQuote(format.label))
        append('}')
    }
}
