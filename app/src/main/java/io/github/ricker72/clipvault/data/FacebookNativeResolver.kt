package io.github.ricker72.clipvault.data

import androidx.annotation.StringRes
import io.github.ricker72.clipvault.R
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Las páginas de Facebook incluyen más JSON incrustado que las de TikTok. */
internal const val FACEBOOK_PAGE_MAX_BYTES = 4_000_000

private val FACEBOOK_META_PATTERN = Regex("<meta\\b[^>]*>", RegexOption.IGNORE_CASE)

/**
 * Método propio de Facebook: lee sólo páginas públicas y busca el MP4 que la
 * plataforma expone en el HTML (`playable_url*`, `og:video`, `hd_src`...).
 * No inicia sesión ni intenta saltar verificaciones.
 */
internal class FacebookNativeResolver(
    private val userAgent: String = MOBILE_AGENT,
    private val pageClient: TrustedPageClient = TrustedPageClient(
        userAgent = userAgent,
        maxBytes = FACEBOOK_PAGE_MAX_BYTES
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

    return DownloadMedia(
        videoUrl = qualities.firstOrNull()?.videoUrl,
        previewUrl = sd ?: ogVideo ?: hd,
        posterUrl = poster,
        title = fbMetaContent(html, "og:title")?.takeIf { it.isNotBlank() },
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

private fun fbDecodeEntities(value: String): String = value
    .replace("&amp;", "&")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&apos;", "'")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&nbsp;", " ")
