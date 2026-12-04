package io.github.ricker72.clipvault.data

import androidx.annotation.StringRes
import io.github.ricker72.clipvault.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URLEncoder

private data class FacebookConfig(
    val expiration: String,
    val token: String
)

private data class FacebookVideo(val url: String, val quality: Int)

/** Resolvedor nativo de Facebook: configuración de la página, verificación y búsqueda. */
internal class FacebookResolver(private val userAgent: String = MOBILE_AGENT) : PlatformResolver {

    override suspend fun resolve(url: String): DownloadMedia = withContext(Dispatchers.IO) {
        val jar = TrustedCookieJar()
        try {
            val validated = Platform.FACEBOOK.extractUrl(url)
                ?: throw localizedException(R.string.error_invalid_platform_link, "Facebook")

            val allowed = AllowedHosts.forPlatform(Platform.FACEBOOK)
            val config = fetchConfig(allowed, jar)
            val verifyBody = "url=${URLEncoder.encode(validated, "UTF-8")}"
            val verifyJson = postTrusted(
                url = trustedUrl(FACEBOOK_SITE_HOST, FACEBOOK_VERIFY_PATH),
                allowedHosts = allowed,
                body = verifyBody.toByteArray(Charsets.UTF_8),
                headers = formHeaders(FACEBOOK_SITE_HOST),
                cookieJar = jar,
                operation = "verificación"
            )
            val accessToken = jsonString(verifyJson, "token")
                ?: throw localizedException(R.string.error_service_no_video_link)

            val searchBody = buildString {
                append("k_exp=").append(URLEncoder.encode(config.expiration, "UTF-8"))
                append("&k_token=").append(URLEncoder.encode(config.token, "UTF-8"))
                append("&q=").append(URLEncoder.encode(validated, "UTF-8"))
                append("&lang=").append(URLEncoder.encode("es", "UTF-8"))
                append("&web=").append(URLEncoder.encode(FACEBOOK_SITE_HOST, "UTF-8"))
                append("&v=v2")
                append("&w=")
                append("&cftoken=").append(URLEncoder.encode(accessToken, "UTF-8"))
            }
            val searchJson = postTrusted(
                url = trustedUrl(FACEBOOK_SEARCH_HOST, FACEBOOK_SEARCH_PATH),
                allowedHosts = allowed,
                body = searchBody.toByteArray(Charsets.UTF_8),
                headers = formHeaders(FACEBOOK_SITE_HOST),
                cookieJar = jar,
                operation = "búsqueda"
            )
            val html = jsonString(searchJson, "data")
                ?: throw localizedException(R.string.error_service_no_results)

            val media = parseFacebookHtml(html)
            if (!media.hasVideo) {
                throw localizedException(R.string.error_facebook_no_formats)
            }
            media
        } finally {
            jar.clear()
        }
    }

    private fun fetchConfig(allowed: Set<String>, jar: TrustedCookieJar): FacebookConfig {
        val connection = openTrustedConnection(
            initialUrl = trustedUrl(FACEBOOK_SITE_HOST, FACEBOOK_SITE_PATH),
            allowHost = { host -> AllowedHosts.hostMatches(host, allowed) },
            configure = {
                setRequestProperty("Accept", "text/html,application/xhtml+xml")
                setRequestProperty("Accept-Language", "es-419,es;q=0.9")
                setRequestProperty("User-Agent", userAgent)
            },
            cookieJar = jar,
            operation = "configuración"
        )
        val html = try {
            readTextLimited(connection)
        } finally {
            connection.disconnect()
        }

        return FacebookConfig(
            expiration = pageValue(html, "k_exp")
                ?: throw localizedException(R.string.error_service_expired),
            token = pageValue(html, "k_token")
                ?: throw localizedException(R.string.error_service_expired)
        )
    }

    private fun formHeaders(originHost: String): Map<String, String> = mapOf(
        "Content-Type" to "application/x-www-form-urlencoded; charset=UTF-8",
        "Accept" to "application/json, text/plain, */*",
        "Accept-Language" to "es-419,es;q=0.9",
        "User-Agent" to userAgent,
        "Origin" to trustedUrl(originHost),
        "Referer" to trustedUrl(FACEBOOK_SITE_HOST, FACEBOOK_SITE_PATH)
    )

    private fun pageValue(html: String, key: String): String? =
        Regex("""\b${Regex.escape(key)}="([^"]+)"""").find(html)?.groupValues?.get(1)
}

/** Parseo puro del fragmento HTML devuelto por el servicio. */
internal fun parseFacebookHtml(html: String): DownloadMedia {
    val decoded = decodeHtmlEntities(html)
    val videos = mutableListOf<FacebookVideo>()
    val allowed = AllowedHosts.forPlatform(Platform.FACEBOOK)

    val tagPattern = Regex("<[a-z]+\\b[^>]*>", RegexOption.IGNORE_CASE)
    tagPattern.findAll(decoded).forEach { match ->
        val tag = match.value
        val href = attribute(tag, "href")
        val quality = attribute(tag, "title")
            ?.let { Regex("""Download\s+(\d+)\s*p""", RegexOption.IGNORE_CASE).find(it) }
            ?.groupValues?.get(1)?.toIntOrNull()
        if (href != null && quality != null) videos += FacebookVideo(href, quality)

        val renderUrl = attribute(tag, "data-videourl")
        val renderQuality = attribute(tag, "data-fquality")?.toIntOrNull()
        if (renderUrl != null && renderQuality != null) videos += FacebookVideo(renderUrl, renderQuality)
    }

    val usable = videos.filter { AllowedHosts.isAllowed(it.url, allowed) }.distinctBy { it.url }
    val ranked = usable.sortedByDescending { it.quality }.distinctBy { it.quality }
    val best = ranked.firstOrNull()
    val preview = ranked.lastOrNull()

    val poster = Regex("<img\\b[^>]*>", RegexOption.IGNORE_CASE)
        .findAll(decoded)
        .mapNotNull { attribute(it.value, "src") }
        .firstOrNull { AllowedHosts.isAllowed(it, allowed) }

    val title = Regex("<h3\\b[^>]*>(.*?)</h3>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        .find(decoded)?.groupValues?.get(1)?.let(::stripTags)
    val duration = Regex("<p\\b[^>]*>(.*?)</p>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        .find(decoded)?.groupValues?.get(1)?.let(::stripTags)

    return DownloadMedia(
        videoUrl = best?.url,
        previewUrl = preview?.url ?: best?.url,
        posterUrl = poster,
        title = title,
        duration = duration,
        videoQualities = ranked.map {
            VideoQuality(label = "${it.quality}p", height = it.quality, videoUrl = it.url)
        }
    )
}

/** Lee un atributo entre comillas con cualquier orden dentro de la etiqueta. */
private fun attribute(tag: String, name: String): String? =
    Regex("""\b${Regex.escape(name)}\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE)
        .find(tag)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }

private fun decodeHtmlEntities(value: String): String = decodeNumericEntities(
    value
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
)

private fun stripTags(value: String): String? =
    Regex("<[^>]+>").replace(value, "").trim().takeIf { it.isNotBlank() }
