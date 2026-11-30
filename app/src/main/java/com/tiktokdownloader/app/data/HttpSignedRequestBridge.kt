package com.tiktokdownloader.app.data

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val FORM_TAG = Regex("""<form\b[^>]*>""", RegexOption.IGNORE_CASE)
private val FORM_ID = Regex("""\bid\s*=\s*(["'])dl-form\1""", RegexOption.IGNORE_CASE)
private val DATA_TOKEN = Regex("""\bdata-token\s*=\s*(["'])([^"']+)\1""", RegexOption.IGNORE_CASE)

/**
 * Sesión de YouTube obtenida únicamente con Kotlin/OkHttp. No abre ni muestra
 * páginas: lee el HTML del servicio por HTTP y extrae el token del formulario.
 * El token se valida antes de viajar en el cuerpo JSON de la resolución.
 */
internal class HttpSignedRequestBridge(
    private val siteHost: String = YOUTUBE_SITE_HOST,
    private val downloadPath: String = YOUTUBE_DOWNLOAD_PATH,
    private val allowedHosts: Set<String> = AllowedHosts.forPlatform(Platform.YOUTUBE),
    private val requireHttps: Boolean = true,
    private val siteAuthority: String = siteHost
) : SignedRequestBridge {

    private val cookieJar = TrustedCookieJar()

    override suspend fun session(): YouTubeSession = withContext(Dispatchers.IO) {
        val scheme = if (requireHttps) HTTPS_PREFIX else HTTP_PREFIX
        val pageUrl = "$scheme$siteAuthority$downloadPath"
        val html = fetchHtml(pageUrl)
        val token = extractFormToken(html)
        YouTubeSession(
            token = validatedSessionToken(token),
            cookies = cookieJar.headerFor(siteHost),
            userAgent = MOBILE_AGENT
        )
    }

    private fun fetchHtml(pageUrl: String): String {
        val connection = openTrustedConnection(
            initialUrl = pageUrl,
            allowHost = { host -> AllowedHosts.hostMatches(host, allowedHosts) },
            configure = {
                requestMethod = "GET"
                setRequestProperty("User-Agent", MOBILE_AGENT)
                setRequestProperty(
                    "Accept",
                    "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"
                )
                setRequestProperty("Accept-Language", "es-419,es;q=0.9")
            },
            requireHttps = requireHttps,
            cookieJar = cookieJar,
            operation = "sesión de YouTube"
        )
        return try {
            readTextLimited(connection)
        } finally {
            connection.disconnect()
        }
    }
}

/** Lee `data-token` del formulario `#dl-form` o del primer `<form>` que lo tenga. */
internal fun extractFormToken(html: String): String {
    val forms = FORM_TAG.findAll(html).toList()
    val preferred = forms.firstOrNull { FORM_ID.containsMatchIn(it.value) }
    val candidates = listOfNotNull(preferred) + forms
    for (form in candidates.distinctBy { it.range }) {
        DATA_TOKEN.find(form.value)?.let { return it.groupValues[2] }
    }
    throw IOException("El formulario del servicio no incluyó un token válido")
}
