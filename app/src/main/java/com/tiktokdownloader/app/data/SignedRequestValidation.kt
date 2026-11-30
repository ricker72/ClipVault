package com.tiktokdownloader.app.data

import java.io.IOException

/**
 * Validaciones puras del puente de firma. Se mantienen fuera de la UI para poder
 * probarlas en JVM sin depender de las clases stub de Android.
 */

/** Acepta únicamente el origen del sitio que genera la firma. */
internal fun isTrustedSigningOrigin(origin: String): Boolean =
    origin.equals(trustedUrl(YOUTUBE_SITE_HOST), ignoreCase = true)

/** Elimina caracteres de control y limita el tamaño antes de usar un valor como cabecera. */
internal fun sanitizeHeaderValue(value: String, maxLength: Int = 256): String =
    value.filter { it >= ' ' && it != '\u007F' }.trim().take(maxLength)

/** Cabeceras de la conversión firmada, con credenciales saneadas y sólo si existen. */
internal fun signedRequestHeaders(
    xToken: String,
    cookies: String?,
    userAgent: String = MOBILE_AGENT
): Map<String, String> {
    val safeAgent = sanitizeHeaderValue(userAgent).takeIf { it.isNotBlank() } ?: MOBILE_AGENT
    val headers = mutableMapOf(
        "Content-Type" to "application/json; charset=UTF-8",
        "Accept" to "application/json, text/plain, */*",
        "Accept-Language" to "es-419,es;q=0.9",
        "User-Agent" to safeAgent,
        "Origin" to trustedUrl(YOUTUBE_SITE_HOST),
        "Referer" to trustedUrl(YOUTUBE_SITE_HOST, "/")
    )

    val cleanToken = sanitizeHeaderValue(xToken)
    if (cleanToken.isNotBlank()) headers["x-token"] = cleanToken

    val cleanCookies = cookies?.let { sanitizeHeaderValue(it, maxLength = 1_024) }
    if (!cleanCookies.isNullOrBlank()) headers["Cookie"] = cleanCookies

    return headers
}

/**
 * Una firma aceptada debe corresponder exactamente al enlace pedido y contener
 * todos los campos que espera la API. Así un script inyectado no puede convertir
 * la llamada en la conversión de otra publicación ni en un envío arbitrario.
 */
internal fun validatedSignedBody(body: String, targetUrl: String): String {
    val signedTarget = jsonString(body, "target_url")
        ?.let { Platform.YOUTUBE.extractUrl(it) }
        ?: throw IOException("El sitio no devolvió una petición firmada. Inténtalo de nuevo.")

    if (signedTarget != targetUrl) {
        throw IOException("La firma no corresponde al enlace solicitado")
    }

    val required = listOf("ts", "_ts", "_tsc", "_s")
    if (required.any { signedField(body, it).isNullOrBlank() }) {
        throw IOException("La firma de YouTube está incompleta. Inténtalo de nuevo.")
    }
    return body
}

/** Acepta tanto campos_string como numéricos, que es como llegan `ts` y `_ts`. */
private fun signedField(source: String, key: String): String? {
    jsonString(source, key)?.let { return it }
    val regex = Regex(
        "\"${Regex.escape(key)}\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?|true|false|null)"
    )
    return regex.find(source)?.groupValues?.get(1)?.takeIf { it != "null" }
}
