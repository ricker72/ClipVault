package io.github.ricker72.clipvault.data

import java.net.URI
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

/** Cookies de TikTok que firman la reproducción/descarga del MP4. */
private val TIKTOK_MEDIA_COOKIES = setOf("tt_chain_token", "ttwid", "msToken")

/** Suficiente para las cookies de sesión de TikTok sin crecer sin control. */
private const val MAX_COOKIE_HEADER_BYTES = 2_048

/**
 * Cookies de sesión en memoria para los medios de TikTok.
 *
 * La página pública entrega `tt_chain_token` (y otras cookies) y el CDN firmado
 * devuelve 403 cuando la petición multimedia no las lleva. No se persisten en
 * disco: viven sólo mientras dure el proceso que resolvió el enlace.
 */
internal object MediaSessionCookies {

    private val tiktokCookies = AtomicReference<String?>(null)

    /** Guarda las cookies útiles de una respuesta de TikTok, sin duplicarlas. */
    fun rememberTikTok(setCookieHeaders: List<String>) {
        if (setCookieHeaders.isEmpty()) return

        val incoming = LinkedHashMap<String, String>()
        setCookieHeaders.forEach { header ->
            val pair = setCookiePair(header) ?: return@forEach
            if (pair.first in TIKTOK_MEDIA_COOKIES) {
                incoming[pair.first] = pair.second
            }
        }
        if (incoming.isEmpty()) return

        val merged = LinkedHashMap<String, String>()
        parseCookieHeader(tiktokCookies.get()).forEach { (name, value) -> merged[name] = value }
        incoming.forEach { (name, value) -> merged[name] = value }

        val header = merged.entries.joinToString("; ") { (name, value) -> "$name=$value" }
        if (header.length <= MAX_COOKIE_HEADER_BYTES) {
            tiktokCookies.set(header)
        }
    }

    /** Devuelve la cabecera `Cookie` sólo para hosts web de TikTok. */
    fun headerFor(url: String): String? {
        val host = runCatching { URI(url).host }.getOrNull()
            ?.lowercase(Locale.ROOT)
            ?: return null
        val isTikTokWebHost = host == "tiktok.com" || host.endsWith(".tiktok.com")
        return if (isTikTokWebHost) tiktokCookies.get() else null
    }

    /** Descarta la sesión en memoria (tests o cierre de un flujo). */
    fun clear() {
        tiktokCookies.set(null)
    }
}

/** Extrae `nombre=valor` del primer segmento de una cabecera `Set-Cookie`. */
internal fun setCookiePair(header: String): Pair<String, String>? {
    val first = header.split(';', limit = 2).firstOrNull()?.trim().orEmpty()
    val separator = first.indexOf('=')
    if (separator <= 0) return null

    val name = first.substring(0, separator).trim()
    val value = first.substring(separator + 1).trim().trim('"')
    if (name.isEmpty() || value.isEmpty()) return null
    if (name.any(Character::isISOControl) || value.any(Character::isISOControl)) return null
    return name to value
}

private fun parseCookieHeader(header: String?): Map<String, String> {
    if (header.isNullOrBlank()) return emptyMap()
    return header.split(';')
        .mapNotNull { entry ->
            val trimmed = entry.trim()
            val separator = trimmed.indexOf('=')
            if (separator <= 0) null else {
                trimmed.substring(0, separator).trim() to trimmed.substring(separator + 1).trim()
            }
        }
        .toMap()
}
