package io.github.ricker72.clipvault.data

import androidx.annotation.StringRes
import io.github.ricker72.clipvault.R
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

internal const val MAX_RESPONSE_BYTES = 2_000_000

private val REDIRECT_CODES = setOf(
    HttpURLConnection.HTTP_MOVED_PERM,
    HttpURLConnection.HTTP_MOVED_TEMP,
    HttpURLConnection.HTTP_SEE_OTHER,
    307,
    308
)

private fun operationSuffix(operation: String): String =
    operation.takeIf { it.isNotBlank() }?.let { " durante $it" }.orEmpty()

/**
 * Abre una conexión HTTP respetando una lista de hosts permitidos.
 *
 * Las redirecciones NO se siguen automáticamente: cada destino se valida antes
 * de lanzar la siguiente petición. Así una URL inicial permitida no puede
 * convertirse en una petición a una IP interna o a otro dominio.
 */
internal fun openTrustedConnection(
    initialUrl: String,
    allowHost: (String) -> Boolean,
    configure: HttpURLConnection.() -> Unit = {},
    prepare: HttpURLConnection.() -> Unit = {},
    maxRedirects: Int = 3,
    requireHttps: Boolean = true,
    cookieJar: TrustedCookieJar? = null,
    acceptedCodes: Set<Int> = setOf(HttpURLConnection.HTTP_OK),
    operation: String = ""
): HttpURLConnection {
    var current = initialUrl

    for (attempt in 0..maxRedirects) {
        val uri = runCatching { URI(current) }.getOrNull() ?: throw localizedException(R.string.error_invalid_url)
        AllowedHosts.trustedHost(current, allowHost, requireHttps)

        val connection = URL(current).openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 15_000
        connection.readTimeout = 20_000
        connection.configure()
        val host = uri.host.orEmpty()
        cookieJar?.headerFor(host)?.let { cookie ->
            connection.setRequestProperty("Cookie", cookie)
        }
        connection.prepare()

        val code = connection.responseCode
        cookieJar?.store(connection, host)
        if (code in REDIRECT_CODES) {
            val location = connection.getHeaderField("Location")
            connection.disconnect()
            if (location.isNullOrBlank()) throw localizedException(R.string.error_no_redirect)
            if (attempt == maxRedirects) throw localizedException(R.string.error_too_many_redirects)
            current = uri.resolve(location).toString()
            continue
        }
        if (code !in acceptedCodes) {
            val errorBody = runCatching {
                connection.errorStream?.use { stream ->
                    String(readBytesLimited(stream, 2_000, truncate = true), Charsets.UTF_8)
                }
            }.getOrNull().orEmpty()
            val mitigation = connection.getHeaderField("Cf-Mitigated").orEmpty()
            connection.disconnect()
            when {
                mitigation.isNotBlank() ||
                    errorBody.contains("cf-mitigated", ignoreCase = true) ||
                    errorBody.contains("challenge", ignoreCase = true) ||
                    errorBody.contains("Verificación de seguridad", ignoreCase = true) ->
                    throw VerificationRequiredException()
                errorBody.contains("CAPTCHA_REQUIRED", ignoreCase = true) ->
                    throw VerificationRequiredException()
            }
            val detail = when {
                errorBody.contains("LOGIN_REQUIRED", ignoreCase = true) ->
                    " (el sitio pide iniciar sesión)"
                else -> ""
            }
            throw localizedException(R.string.error_service_status, code, operation.takeIf { it.isNotBlank() }.orEmpty())
        }
        return connection
    }

    throw localizedException(R.string.error_too_many_redirects)
}

/** Lee como UTF-8 como máximo [maxBytes], para evitar OOM con respuestas enormes. */
internal fun readTextLimited(
    connection: HttpURLConnection,
    maxBytes: Int = MAX_RESPONSE_BYTES
): String = String(readBytesLimited(connection, maxBytes), Charsets.UTF_8)

/** Lee bytes con el mismo límite que [readTextLimited]. */
internal fun readBytesLimited(
    connection: HttpURLConnection,
    maxBytes: Int = MAX_RESPONSE_BYTES
): ByteArray = connection.inputStream.use { readBytesLimited(it, maxBytes) }

private fun readBytesLimited(
    input: InputStream,
    maxBytes: Int,
    truncate: Boolean = false
): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8_192)
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        if (output.size() + read > maxBytes) {
            if (!truncate) throw IOException("Respuesta demasiado grande")
            val remaining = maxBytes - output.size()
            if (remaining > 0) output.write(buffer, 0, remaining)
            break
        }
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}

/**
 * POST sobre una lista blanca. El cuerpo se escribe antes de leer la respuesta
 * y, por defecto, no se siguen redirecciones: así el cuerpo no se reenvía ni
 * siquiera a otro host permitido.
 */
internal fun postTrusted(
    url: String,
    allowedHosts: Set<String>,
    body: ByteArray,
    headers: Map<String, String> = emptyMap(),
    maxRedirects: Int = 0,
    requireHttps: Boolean = true,
    cookieJar: TrustedCookieJar? = null,
    operation: String = ""
): String {
    val connection = openTrustedConnection(
        initialUrl = url,
        allowHost = { host -> AllowedHosts.hostMatches(host, allowedHosts) },
        configure = {
            requestMethod = "POST"
            doOutput = true
            headers.forEach { (key, value) -> setRequestProperty(key, value) }
            setFixedLengthStreamingMode(body.size)
        },
        prepare = { outputStream.use { it.write(body) } },
        maxRedirects = maxRedirects,
        requireHttps = requireHttps,
        cookieJar = cookieJar,
        operation = operation
    )
    return try {
        readTextLimited(connection)
    } finally {
        connection.disconnect()
    }
}

/**
 * GET de descarga sobre la lista blanca. Acepta `200` y `206`, exige
 * `Accept-Encoding: identity` para que el tamaño y el progreso sean reales y
 * valida cada salto de redirección antes de seguirlo.
 */
internal fun openTrustedDownload(
    url: String,
    allowedHosts: Set<String>,
    headers: Map<String, String> = emptyMap(),
    maxRedirects: Int = 3,
    requireHttps: Boolean = true,
    operation: String = ""
): HttpURLConnection = openTrustedConnection(
    initialUrl = url,
    allowHost = { host -> AllowedHosts.hostMatches(host, allowedHosts) },
    configure = {
        requestMethod = "GET"
        headers.forEach { (key, value) -> setRequestProperty(key, value) }
        setRequestProperty("Accept-Encoding", "identity")
    },
    maxRedirects = maxRedirects,
    requireHttps = requireHttps,
    acceptedCodes = setOf(HttpURLConnection.HTTP_OK, HttpURLConnection.HTTP_PARTIAL),
    operation = operation
)
