package io.github.ricker72.clipvault.data

/**
 * GET de páginas públicas con las mismas garantías que el resto de la app:
 * sólo HTTPS, host en lista blanca, sin credenciales y con tamaño acotado.
 */
internal class TrustedPageClient(
    private val userAgent: String = MOBILE_AGENT,
    private val maxBytes: Int = MAX_RESPONSE_BYTES,
    private val acceptLanguage: String = "es-419,es;q=0.9"
) {
    fun get(
        url: String,
        allowedHosts: Set<String>,
        operation: String = "página pública"
    ): String {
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
            },
            operation = operation
        )
        return try {
            readTextLimited(connection, maxBytes)
        } finally {
            connection.disconnect()
        }
    }
}
