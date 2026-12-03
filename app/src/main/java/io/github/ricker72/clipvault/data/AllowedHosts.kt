package io.github.ricker72.clipvault.data

import androidx.annotation.StringRes
import io.github.ricker72.clipvault.R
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
            decodeObfuscated("dGlrdG9rY2RuLXVzLmNvbQ=="),
            decodeObfuscated("LnRpa3Rva2Nkbi11cy5jb20="),
            decodeObfuscated("dGlrdG9rdi5jb20="),
            decodeObfuscated("LnRpa3Rva3YuY29t"),
            decodeObfuscated("dGlrY2RuLmlv")
        )
    }

    private val YOUTUBE: Set<String> by lazy {
        setOf(
            YOUTUBE_API_HOST,
            decodeObfuscated("Lmdvb2dsZXZpZGVvLmNvbQ==")
        )
    }

    private val FACEBOOK: Set<String> by lazy {
        setOf(
            FACEBOOK_SITE_HOST,
            FACEBOOK_SEARCH_HOST,
            decodeObfuscated("ZmFjZWJvb2suY29t"),
            decodeObfuscated("LmZhY2Vib29rLmNvbQ=="),
            decodeObfuscated("ZmIud2F0Y2g="),
            decodeObfuscated("ZGwuc25hcGNkbi5hcHA="),
            decodeObfuscated("LmZiY2RuLm5ldA==")
        )
    }

    fun forPlatform(platform: Platform): Set<String> = when (platform) {
        Platform.TIKTOK -> TIKTOK
        Platform.YOUTUBE -> YOUTUBE
        Platform.FACEBOOK -> FACEBOOK
    }

    /**
     * Resuelve los hosts a partir del nombre guardado en una solicitud de
     * descarga. Un nombre desconocido se rechaza antes de tocar la red.
     */
    fun allowedHostsFor(platformName: String?): Set<String> {
        val platform = Platform.fromOrNull(platformName)
            ?: throw localizedException(R.string.error_unknown_platform)
        return forPlatform(platform)
    }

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
        val uri = runCatching { URI(url) }.getOrNull() ?: throw localizedException(R.string.error_invalid_url)
        val scheme = uri.scheme.orEmpty()
        if (requireHttps && !scheme.equals("https", ignoreCase = true)) {
            throw localizedException(R.string.error_scheme_not_allowed)
        }
        if (uri.userInfo != null) throw localizedException(R.string.error_url_credentials)
        val host = uri.host.orEmpty()
        if (host.isBlank() || !allowHost(host)) throw localizedException(R.string.error_host_not_allowed)
        return host
    }

    /** Valida esquema, credenciales y host antes de cualquier petición o encolado. */
    internal fun isAllowed(url: String, rules: Set<String>): Boolean =
        runCatching { trustedHost(url, { hostMatches(it, rules) }) }.isSuccess
}
