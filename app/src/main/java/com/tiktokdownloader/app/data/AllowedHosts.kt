package com.tiktokdownloader.app.data

import java.io.IOException
import java.net.URI

/**
 * Lista blanca de hosts por plataforma. Las reglas que empiezan por punto son
 * sufijos; el resto exige coincidencia exacta. Nunca se acepta texto plano.
 */
internal object AllowedHosts {

    private val TIKTOK: Set<String> by lazy {
        setOf(
            SERVICE_HOST,
            decodeObfuscated("dGlrdG9rLmNvbQ=="),
            decodeObfuscated("LnRpa3Rvay5jb20="),
            decodeObfuscated("dGlrdG9rY2RuLmNvbQ=="),
            decodeObfuscated("LnRpa3Rva2Nkbi5jb20="),
            decodeObfuscated("dGlrY2RuLmlv")
        )
    }

    private val YOUTUBE: Set<String> by lazy {
        setOf(
            YOUTUBE_SITE_HOST,
            decodeObfuscated("bWVkaWEuc3N5b3V0dWJlLmNvbQ=="),
            decodeObfuscated("ZHUuc2YtY29udmVydGVyLmNvbQ=="),
            decodeObfuscated("Lmdvb2dsZXZpZGVvLmNvbQ==")
        )
    }

    /**
     * Lista exclusiva del WebView que muestra la verificación al usuario. No se
     * usa para la API ni para las descargas: permite el sitio, el host exacto del
     * challenge y sus subdominios para que la persona pueda completarlo ella misma.
     */
    private val YOUTUBE_WEBVIEW: Set<String> by lazy {
        setOf(YOUTUBE_SITE_HOST, YOUTUBE_CHALLENGE_APEX_HOST, YOUTUBE_CHALLENGE_HOSTS)
    }

    private val FACEBOOK: Set<String> by lazy {
        setOf(
            FACEBOOK_SITE_HOST,
            FACEBOOK_SEARCH_HOST,
            decodeObfuscated("ZGwuc25hcGNkbi5hcHA="),
            decodeObfuscated("LmZiY2RuLm5ldA==")
        )
    }

    fun forPlatform(platform: Platform): Set<String> = when (platform) {
        Platform.TIKTOK -> TIKTOK
        Platform.YOUTUBE -> YOUTUBE
        Platform.FACEBOOK -> FACEBOOK
    }

    /** Hosts que el WebView de YouTube puede cargar, incluida la verificación visible. */
    fun forYouTubeWebView(): Set<String> = YOUTUBE_WEBVIEW

    internal fun hostMatches(host: String, rules: Set<String>): Boolean =
        rules.any { rule ->
            if (rule.startsWith(".")) {
                host.endsWith(rule, ignoreCase = true)
            } else {
                host.equals(rule, ignoreCase = true)
            }
        }

    /**
     * Valida una URL antes de cualquier petición o encolado y devuelve su host.
     * [requireHttps] sólo se desactiva en tests locales con MockWebServer.
     */
    internal fun trustedHost(
        url: String,
        allowHost: (String) -> Boolean,
        requireHttps: Boolean = true
    ): String {
        val uri = runCatching { URI(url) }.getOrNull() ?: throw IOException("URL no válida: $url")
        val scheme = uri.scheme.orEmpty()
        if (requireHttps && !scheme.equals("https", ignoreCase = true)) {
            throw IOException("Esquema no permitido: ${scheme.ifBlank { "vacío" }}")
        }
        if (uri.userInfo != null) throw IOException("URL con credenciales no permitida")
        val host = uri.host.orEmpty()
        if (host.isBlank() || !allowHost(host)) throw IOException("Host no permitido: $host")
        return host
    }

    /** Valida esquema, credenciales y host antes de cualquier petición o encolado. */
    internal fun isAllowed(url: String, rules: Set<String>): Boolean =
        runCatching { trustedHost(url, { hostMatches(it, rules) }) }.isSuccess
}
