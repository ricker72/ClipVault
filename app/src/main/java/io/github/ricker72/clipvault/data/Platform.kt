package io.github.ricker72.clipvault.data

import java.net.URI

/** Plataforma seleccionada tras la intro. Cada resolvedor consume enlaces de un dominio distinto. */
enum class Platform {
    TIKTOK,
    YOUTUBE,
    FACEBOOK;

    val displayName: String
        get() = when (this) {
            TIKTOK -> "TikTok"
            YOUTUBE -> "YouTube"
            FACEBOOK -> "Facebook"
        }

    companion object {
        fun from(name: String): Platform = fromOrNull(name) ?: TIKTOK

        /** Devuelve null si el nombre no corresponde a una plataforma conocida. */
        fun fromOrNull(name: String?): Platform? =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}

private val YOUTUBE_HOSTS: Set<String> by lazy {
    setOf(
        decodeObfuscated("eW91dHViZS5jb20="),
        decodeObfuscated("d3d3LnlvdXR1YmUuY29t"),
        decodeObfuscated("bS55b3V0dWJlLmNvbQ=="),
        decodeObfuscated("eW91dHUuYmU=")
    )
}

internal val FACEBOOK_HOSTS: Set<String> by lazy {
    setOf(
        decodeObfuscated("ZmFjZWJvb2suY29t"),
        decodeObfuscated("d3d3LmZhY2Vib29rLmNvbQ=="),
        decodeObfuscated("bS5mYWNlYm9vay5jb20="),
        decodeObfuscated("d2ViLmZhY2Vib29rLmNvbQ=="),
        decodeObfuscated("bWJhc2ljLmZhY2Vib29rLmNvbQ=="),
        decodeObfuscated("ZmIud2F0Y2g=")
    )
}

private val URL_PATTERN: Regex by lazy {
    Regex("(?:${Regex.escape(HTTPS_PREFIX)}|${Regex.escape(HTTP_PREFIX)})[^\\s]+")
}

internal val YOUTUBE_VIDEO_ID_PATTERN: Regex = Regex("[A-Za-z0-9_-]{11}")

/** Extrae el identificador de 11 caracteres de un enlace de YouTube ya validado. */
internal fun youtubeVideoId(url: String): String? {
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    if (!uri.scheme.equals("https", ignoreCase = true)) return null
    val host = uri.host.orEmpty().lowercase()
    if (host !in YOUTUBE_HOSTS) return null

    val path = uri.path.orEmpty()
    val raw = when {
        host == decodeObfuscated("eW91dHUuYmU=") -> path.trim('/').substringBefore('/')
        path == "/watch" -> uri.query.orEmpty().split('&')
            .firstOrNull { it.startsWith("v=", ignoreCase = true) }
            ?.substringAfter('=')
        path.startsWith("/shorts/") || path.startsWith("/live/") ->
            path.substringAfter('/').substringAfter('/').substringBefore('/')
        else -> null
    } ?: return null

    val candidate = raw.substringBefore('&').substringBefore('#')
    return candidate.takeIf { YOUTUBE_VIDEO_ID_PATTERN.matches(it) }
}

/** Extrae un único enlace del texto pegado. Nunca acepta esquemas inseguros. */
internal fun extractSingleUrl(text: String): String? {
    val candidate = URL_PATTERN.find(text.trim())?.value
        ?.trimEnd(',', '.', ';', '!', '?', ')', ']', '}', '"', '\'')
        ?: return null
    if (!candidate.startsWith(HTTPS_PREFIX, ignoreCase = true)) return null
    val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
    val host = uri.host.orEmpty()
    // Un enlace con credenciales embebidas las enviaría al servicio de conversión.
    if (host.isBlank() || uri.userInfo != null) return null
    return candidate
}

/** Valida el dominio de entrada según la plataforma activa. */
internal fun Platform.extractUrl(text: String): String? {
    val candidate = extractSingleUrl(text) ?: return null
    val host = runCatching { URI(candidate).host }.getOrNull() ?: return null
    return when (this) {
        Platform.TIKTOK -> extractTikTokUrl(text)
        Platform.YOUTUBE -> candidate.takeIf { host in YOUTUBE_HOSTS }
        Platform.FACEBOOK -> candidate.takeIf { host in FACEBOOK_HOSTS }
    }
}

/**
 * Detecta automáticamente la plataforma a partir de un texto pegado.
 * Devuelve null si no se puede determinar de forma segura.
 */
internal fun detectPlatform(text: String): Platform? {
    val candidate = extractSingleUrl(text) ?: return null
    val host = runCatching { URI(candidate).host?.lowercase() }.getOrNull() ?: return null
    return when {
        extractTikTokUrl(text) != null -> Platform.TIKTOK
        host in YOUTUBE_HOSTS -> Platform.YOUTUBE
        host in FACEBOOK_HOSTS -> Platform.FACEBOOK
        else -> null
    }
}
