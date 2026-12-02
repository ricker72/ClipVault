package io.github.ricker72.clipvault.data

import java.net.HttpURLConnection
import java.util.Locale

private const val MAX_COOKIES_PER_HOST = 24
private const val MAX_COOKIE_VALUE_LENGTH = 512
private const val MAX_COOKIE_HEADER_LENGTH = 1_024

/** Cookie de sesión limitada a un único host, sin atributos de dominio. */
internal data class Cookie(
    val host: String,
    val name: String,
    val value: String,
    val expiresAtMs: Long? = null
) {
    fun isValidFor(host: String, nowMs: Long): Boolean =
        this.host.equals(host, ignoreCase = true) &&
            (expiresAtMs == null || expiresAtMs > nowMs)
}

/**
 * Jar en memoria para propagar cookies de sesión entre peticiones de un mismo
 * flujo. Nunca acepta `Domain`, así una cookie no puede enviarse a host
 * distinto del que la emitió. No persiste en disco y debe limpiarse al terminar
 * la operación.
 */
internal class TrustedCookieJar(
    private val maxCookiesPerHost: Int = MAX_COOKIES_PER_HOST
) {
    private val byHost = HashMap<String, LinkedHashMap<String, Cookie>>()

    /** Guarda todas las cabeceras `Set-Cookie` de una respuesta ya validada. */
    fun store(
        connection: HttpURLConnection,
        host: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val headers = connection.headerFields.entries
            .firstOrNull { it.key.equals("Set-Cookie", ignoreCase = true) }
            ?.value.orEmpty()
        headers.forEach { storeSetCookie(host, it, nowMs) }
    }

    /** Parsea una cabecera `Set-Cookie` y la guarda sólo para [host]. */
    fun storeSetCookie(
        host: String,
        header: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val normalizedHost = host.trim().lowercase(Locale.ROOT)
        if (normalizedHost.isEmpty() || header.isBlank()) return

        val parts = header.split(';')
        val assignment = parts.first().trim()
        val separator = assignment.indexOf('=')
        if (separator <= 0) return

        val name = assignment.substring(0, separator).trim()
        val value = assignment.substring(separator + 1).trim().trim('"')
        if (name.isEmpty() || name.length > 128 || name.any(Character::isISOControl)) return
        if (value.any(Character::isISOControl)) return

        var domainPresent = false
        var maxAge: Long? = null
        for (part in parts.drop(1)) {
            val equals = part.indexOf('=')
            val key = (if (equals >= 0) part.substring(0, equals) else part)
                .trim()
                .lowercase(Locale.ROOT)
            val attribute = if (equals >= 0) part.substring(equals + 1).trim() else ""
            when (key) {
                "domain" -> domainPresent = true
                "max-age" -> maxAge = attribute.toLongOrNull()
            }
        }
        if (domainPresent) return

        val cookies = byHost.getOrPut(normalizedHost) { LinkedHashMap(16, 0.75f, true) }
        if (maxAge != null && maxAge <= 0) {
            cookies.remove(name)
            if (cookies.isEmpty()) byHost.remove(normalizedHost)
            return
        }
        if (value.isEmpty() || value.length > MAX_COOKIE_VALUE_LENGTH) return

        val expiresAtMs = maxAge?.let { age ->
            val capped = minOf(age, Int.MAX_VALUE.toLong() / 1_000)
            nowMs + capped * 1_000
        }
        cookies[name] = Cookie(normalizedHost, name, value, expiresAtMs)
        while (cookies.size > maxCookiesPerHost) {
            cookies.remove(cookies.entries.first().key)
        }
    }

    /** Devuelve el valor de `Cookie` para [host], o null si no hay sesión viva. */
    fun headerFor(host: String, nowMs: Long = System.currentTimeMillis()): String? {
        val normalizedHost = host.trim().lowercase(Locale.ROOT)
        val cookies = byHost[normalizedHost] ?: return null
        val header = StringBuilder()
        val expired = mutableListOf<String>()

        for (cookie in cookies.values.sortedBy { it.name }) {
            if (!cookie.isValidFor(normalizedHost, nowMs)) {
                expired += cookie.name
                continue
            }
            val entry = "${cookie.name}=${cookie.value}"
            val separatorLength = if (header.isEmpty()) 0 else 2
            if (header.length + separatorLength + entry.length > MAX_COOKIE_HEADER_LENGTH) break
            if (header.isNotEmpty()) header.append("; ")
            header.append(entry)
        }

        expired.forEach(cookies::remove)
        if (cookies.isEmpty()) byHost.remove(normalizedHost)
        return header.toString().takeIf { it.isNotEmpty() }
    }

    /** Descarta toda la sesión en memoria. */
    fun clear() {
        byHost.clear()
    }
}
