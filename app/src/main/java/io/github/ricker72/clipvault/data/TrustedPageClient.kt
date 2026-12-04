package io.github.ricker72.clipvault.data

/** Respuesta de una página pública, incluyendo las cookies que emitió. */
internal data class TrustedPage(
    val body: String,
    val setCookieHeaders: List<String> = emptyList()
)

/**
 * GET de páginas públicas con las mismas garantías que el resto de la app:
 * sólo HTTPS, host en lista blanca, sin credenciales y con tamaño acotado.
 */
internal class TrustedPageClient(
    private val userAgent: String = MOBILE_AGENT,
    private val maxBytes: Int = MAX_RESPONSE_BYTES,
    private val acceptLanguage: String = "es-419,es;q=0.9",
    /** Cabeceras adicionales; permiten imitar la navegación de un navegador real. */
    private val extraHeaders: Map<String, String> = emptyMap()
) {
    fun get(
        url: String,
        allowedHosts: Set<String>,
        operation: String = "página pública"
    ): String = getWithCookies(url, allowedHosts, operation).body

    /**
     * Igual que [get], pero conserva las cabeceras `Set-Cookie`. Algunos CDN
     * firman el MP4 con una cookie de la misma página y rechazan la descarga
     * cuando falta.
     */
    fun getWithCookies(
        url: String,
        allowedHosts: Set<String>,
        operation: String = "página pública"
    ): TrustedPage {
        val connection = openTrustedConnection(
            initialUrl = url,
            allowHost = { host -> AllowedHosts.hostMatches(host, allowedHosts) },
            configure = {
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "text/html,application/xhtml+xml")
                setRequestProperty("Accept-Language", acceptLanguage)
                // Sin compresión el parser recibe texto plano y el límite de
                // bytes refleja el tamaño real de la página.
                setRequestProperty("Accept-Encoding", "identity")
                extraHeaders.forEach { (name, value) -> setRequestProperty(name, value) }
            },
            operation = operation
        )
        return try {
            val body = readTextLimited(connection, maxBytes)
            val cookies = connection.headerFields.entries
                .firstOrNull { it.key.equals("Set-Cookie", ignoreCase = true) }
                ?.value
                .orEmpty()
            TrustedPage(body = body, setCookieHeaders = cookies)
        } finally {
            connection.disconnect()
        }
    }
}
