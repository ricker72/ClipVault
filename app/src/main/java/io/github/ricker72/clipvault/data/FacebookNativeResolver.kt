package io.github.ricker72.clipvault.data

import androidx.annotation.StringRes
import io.github.ricker72.clipvault.R
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Las páginas de escritorio de Facebook incluyen más JSON incrustado que las móviles. */
internal const val FACEBOOK_PAGE_MAX_BYTES = 8_000_000

private val FACEBOOK_META_PATTERN = Regex("<meta\\b[^>]*>", RegexOption.IGNORE_CASE)

/**
 * Facebook devuelve `400 Error Facebook` a peticiones sin las cabeceras de
 * navegación del navegador. Estas las replican sin cargar scripts ni cookies.
 */
private val FACEBOOK_BROWSER_HEADERS = mapOf(
    "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,image/apng,*/*;q=0.8",
    "Sec-Fetch-Dest" to "document",
    "Sec-Fetch-Mode" to "navigate",
    "Sec-Fetch-Site" to "none",
    "Sec-Fetch-User" to "1",
    "Upgrade-Insecure-Requests" to "1"
)

/**
 * Método propio de Facebook: lee sólo páginas públicas y busca el MP4 que la
 * plataforma expone en el HTML (`playable_url*`, `og:video`, `hd_src`...).
 * No inicia sesión ni intenta saltar verificaciones.
 */
internal class FacebookNativeResolver(
    private val userAgent: String = FACEBOOK_PAGE_AGENT,
    private val pageClient: TrustedPageClient = TrustedPageClient(
        userAgent = userAgent,
        maxBytes = FACEBOOK_PAGE_MAX_BYTES,
        extraHeaders = FACEBOOK_BROWSER_HEADERS
    )
) : PlatformResolver {

    override suspend fun resolve(url: String): DownloadMedia = withContext(Dispatchers.IO) {
        val validated = Platform.FACEBOOK.extractUrl(url)
            ?: throw localizedException(R.string.error_invalid_platform_link, "Facebook")
        val html = pageClient.get(
            url = validated,
            allowedHosts = AllowedHosts.forPlatform(Platform.FACEBOOK),
            operation = "página pública de Facebook"
        )
        val media = parseFacebookNativePage(html)
        if (!media.hasVideo) {
            throw localizedException(R.string.error_no_facebook_video)
        }
        media
    }
}

/** Parser puro del HTML público de Facebook. */
internal fun parseFacebookNativePage(html: String): DownloadMedia {
    val allowed = AllowedHosts.forPlatform(Platform.FACEBOOK)

    fun trusted(value: String?): String? =
        value?.let(::fbDecodeEntities)?.trim()?.takeIf { AllowedHosts.isAllowed(it, allowed) }

    val hd = listOf("playable_url_quality_hd", "browser_native_hd_url", "hd_src")
        .firstNotNullOfOrNull { key -> trusted(jsonString(html, key)) }
    val sd = listOf("playable_url", "browser_native_sd_url", "sd_src")
        .firstNotNullOfOrNull { key -> trusted(jsonString(html, key)) }
    val ogVideo = trusted(fbMetaContent(html, "og:video"))
        ?: trusted(fbMetaContent(html, "og:video:secure_url"))

    val qualities = buildList {
        if (hd != null) add(VideoQuality(label = "HD", height = 720, videoUrl = hd))
        if (sd != null && sd != hd) add(VideoQuality(label = "SD", height = 480, videoUrl = sd))
        if (ogVideo != null && ogVideo != hd && ogVideo != sd) {
            add(VideoQuality(label = "Video", height = 0, videoUrl = ogVideo))
        }
    }.distinctBy { it.videoUrl }

    val poster = trusted(fbMetaContent(html, "og:image"))
        ?: trusted(jsonString(html, "thumbnail_url"))

    // Facebook publica las dimensiones del vídeo en el mismo JSON del reproductor.
    val width = jsonLong(html, "video_width")?.toInt() ?: 0
    val height = jsonLong(html, "video_height")?.toInt() ?: 0

    // El `og:video` móvil suele ser la versión de baja resolución; la vista
    // previa usa la mejor calidad completa (HD si está disponible).
    val bestUrl = qualities.firstOrNull()?.videoUrl

    // La página de escritorio antepone las reacciones al `og:title`; la
    // descripción conserva sólo el texto publicado.
    val title = fbMetaContent(html, "og:description")?.takeIf { it.isNotBlank() }
        ?: fbMetaContent(html, "og:title")?.takeIf { it.isNotBlank() }

    return DownloadMedia(
        videoUrl = bestUrl,
        previewUrl = bestUrl,
        posterUrl = poster,
        title = title,
        videoWidth = width,
        videoHeight = height,
        videoQualities = qualities
    )
}

private fun fbMetaContent(html: String, property: String): String? {
    FACEBOOK_META_PATTERN.findAll(html).forEach { match ->
        val tag = match.value
        val key = fbAttribute(tag, "property") ?: fbAttribute(tag, "name") ?: return@forEach
        if (!key.equals(property, ignoreCase = true)) return@forEach
        fbAttribute(tag, "content")?.let { return fbDecodeEntities(it) }
    }
    return null
}

private fun fbAttribute(tag: String, name: String): String? =
    Regex("""\b${Regex.escape(name)}\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE)
        .find(tag)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }

private fun fbDecodeEntities(value: String): String = decodeNumericEntities(
    value
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
)
