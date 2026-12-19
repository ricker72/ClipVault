package io.github.ricker72.clipvault.data

import androidx.annotation.StringRes
import io.github.ricker72.clipvault.R
import java.io.IOException
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** La página pública de TikTok es más pequeña que la de Facebook. */
internal const val TIKTOK_PAGE_MAX_BYTES = 2_000_000

private val REHYDRATION_PATTERN = Regex(
    "<script[^>]+id=\"__UNIVERSAL_DATA_FOR_REHYDRATION__\"[^>]*>(.*?)</script>",
    setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
)

/** TikTok movió los datos del vídeo a un script separado con id `api-data`. */
private val API_DATA_PATTERN = Regex(
    "<script[^>]+id=\"api-data\"[^>]*>(.*?)</script>",
    setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
)

private data class TikTokVariant(
    val url: String,
    val qualityHeight: Int,
    val codec: String,
    val bitrate: Long,
    val sizeBytes: Long
)

private data class TikTokUrlKey(
    val codec: String,
    val height: Int,
    val bitrate: Long
)

private val TIKTOK_URL_KEY_PATTERN = Regex("""v[^_]+_([^_]+)_(\d{3,4})p_(\d+)""")

/**
 * Método propio de TikTok: lee la página pública y extrae los medios que la
 * plataforma expone en su JSON de hidratación. Sin cuenta, cookies ni evasión
 * de verificaciones.
 */
internal class TikTokNativeResolver(
    private val pageClient: TrustedPageClient = TrustedPageClient(maxBytes = TIKTOK_PAGE_MAX_BYTES)
) : PlatformResolver {

    override suspend fun resolve(url: String): DownloadMedia = withContext(Dispatchers.IO) {
        val validated = Platform.TIKTOK.extractUrl(url)
            ?: throw localizedException(R.string.error_invalid_platform_link, "TikTok")
        val page = pageClient.getWithCookies(
            url = validated,
            allowedHosts = AllowedHosts.forPlatform(Platform.TIKTOK),
            operation = "página pública de TikTok"
        )
        // El CDN firmado exige la cookie de sesión que entrega esta página.
        MediaSessionCookies.rememberTikTok(page.setCookieHeaders)
        val media = parseTikTokNativePage(page.body)
        if (!media.isUsable) {
            throw localizedException(R.string.error_no_tiktok_media)
        }
        media
    }
}

/** Parser puro de la página pública de TikTok. */
internal fun parseTikTokNativePage(html: String): DownloadMedia {
    val source = extractApiData(html) ?: extractRehydration(html) ?: html
    val item = findJsonObject(source, "itemStruct")
        ?: findJsonObject(source, "itemInfo")?.let { info -> findJsonObject(info, "itemStruct") }
    val allowed = AllowedHosts.forPlatform(Platform.TIKTOK)

    fun trusted(value: String?): String? =
        value?.trim()?.takeIf { AllowedHosts.isAllowed(it, allowed) }

    val video = item?.let { findJsonObject(it, "video") }
    val bitrateQualities = video?.let(::buildBitrateQualities).orEmpty()

    val directPlay = trusted(video?.let { jsonString(it, "playAddr") })
    val fallbackCodec = video?.let { jsonString(it, "CodecType") }.orEmpty().lowercase()
    val fallbackIsUnsupported = fallbackCodec.isUnsupportedTikTokCodec() ||
        video?.let { jsonBoolean(it, "isBytevc2") || jsonBoolean(it, "is_bytevc2") } == true
    val fallbackQuality = directPlay
        ?.takeUnless { fallbackIsUnsupported }
        ?.let {
            val height = shortestSide(video, "width", "height")
            VideoQuality(label = qualityLabel(height), height = height, videoUrl = it)
        }

    val qualities = (bitrateQualities + listOfNotNull(fallbackQuality))
        .distinctBy { it.videoUrl }
        .sortedByDescending { it.height }
        .distinctBy { it.height }

    val imageUrls = parseHdImageUrls(html)
    val cover = trusted(video?.let { jsonString(it, "cover") })
    val poster = cover ?: imageUrls.firstOrNull()

    val music = item?.let { findJsonObject(it, "music") }
    // Si TikTok sólo expone downloadAddr para un vídeo, permite que yt-dlp busque
    // una fuente limpia en lugar de devolver una descarga que sólo contiene audio.
    val audioOnlyFallback = video != null && qualities.isEmpty() && imageUrls.isEmpty()
    val audioUrl = if (audioOnlyFallback) null else trusted(music?.let { jsonString(it, "playUrl") })

    val author = item?.let { findJsonObject(it, "author") }
    val authorName = author?.let { jsonString(it, "uniqueId") }
        ?: author?.let { jsonString(it, "nickname") }

    val width = video?.let { jsonInt(it, "width") } ?: 0
    val height = video?.let { jsonInt(it, "height") } ?: 0
    return DownloadMedia(
        videoUrl = qualities.firstOrNull()?.videoUrl,
        previewUrl = qualities.minByOrNull { it.height }?.videoUrl,
        posterUrl = poster,
        mp3Url = audioUrl,
        audioExtension = audioUrl?.let(::audioExtension) ?: "m4a",
        imageUrls = imageUrls,
        title = item?.let { jsonString(it, "desc") }?.takeIf { it.isNotBlank() },
        author = authorName?.takeIf { it.isNotBlank() },
        duration = video?.let(::formatTikTokDuration),
        videoWidth = width,
        videoHeight = height,
        videoQualities = qualities
    )
}

/** Extrae el cuerpo del script `api-data` (formato actual de TikTok sin login). */
private fun extractApiData(html: String): String? =
    API_DATA_PATTERN.find(html)?.groupValues?.get(1)?.takeIf { it.contains("itemStruct") }

/** Extrae el cuerpo del script `__UNIVERSAL_DATA_FOR_REHYDRATION__` (formato previo). */
private fun extractRehydration(html: String): String? =
    REHYDRATION_PATTERN.find(html)?.groupValues?.get(1)?.takeIf { it.contains("itemStruct") }

private fun buildBitrateQualities(video: String): List<VideoQuality> {
    val array = findJsonArray(video, "bitrateInfo") ?: return emptyList()
    val allowed = AllowedHosts.forPlatform(Platform.TIKTOK)

    return splitJsonObjects(array)
        .mapNotNull { entry ->
            val play = findJsonObject(entry, "PlayAddr") ?: return@mapNotNull null
            val url = jsonStringArray(play, "UrlList")
                .firstOrNull { AllowedHosts.isAllowed(it, allowed) }
                ?: return@mapNotNull null
            val urlKey = parseTikTokUrlKey(jsonString(play, "UrlKey"))
            val geom = findJsonObject(entry, "Geom")
            val height = shortestSide(geom ?: entry, "Width", "Height")
                .takeIf { it > 0 }
                ?: urlKey?.height
                ?: (jsonLong(play, "Height")?.toInt() ?: 0)
            val codec = jsonString(entry, "CodecType")
                ?.takeIf { it.isNotBlank() }
                ?.lowercase()
                ?: urlKey?.codec.orEmpty()
            if (codec.isUnsupportedTikTokCodec()) return@mapNotNull null

            TikTokVariant(
                url = url,
                qualityHeight = height,
                codec = codec,
                bitrate = jsonLong(entry, "Bitrate")
                    ?: jsonLong(entry, "bit_rate")
                    ?: jsonLong(entry, "bitrate")
                    ?: urlKey?.bitrate
                    ?: 0L,
                sizeBytes = jsonLong(play, "DataSize")
                    ?: jsonLong(entry, "DataSize")
                    ?: 0L
            )
        }
        .distinctBy { it.url }
        .sortedWith(
            compareByDescending<TikTokVariant> { it.qualityHeight }
                .thenByDescending { it.codec.tikTokCodecPreference() }
                .thenByDescending { it.bitrate }
                .thenByDescending { it.sizeBytes }
        )
        .distinctBy { it.qualityHeight }
        .map { variant ->
            VideoQuality(
                label = qualityLabel(variant.qualityHeight),
                height = variant.qualityHeight,
                videoUrl = variant.url,
                sizeBytes = variant.sizeBytes
            )
        }
}

private fun parseTikTokUrlKey(value: String?): TikTokUrlKey? {
    val match = value?.let(TIKTOK_URL_KEY_PATTERN::find) ?: return null
    return TikTokUrlKey(
        codec = match.groupValues[1].lowercase(),
        height = match.groupValues[2].toIntOrNull() ?: 0,
        bitrate = match.groupValues[3].toLongOrNull() ?: 0L
    )
}

private fun String.isUnsupportedTikTokCodec(): Boolean =
    contains("bytevc2") || contains("h266") || contains("vvc")

private fun String.tikTokCodecPreference(): Int = when {
    contains("h264") || contains("avc") -> 2
    contains("h265") || contains("hevc") || contains("bytevc1") -> 1
    else -> 0
}

/** Para vídeos verticales la calidad útil es el lado corto (1080p, no 1920p). */
private fun shortestSide(source: String?, firstKey: String, secondKey: String): Int {
    if (source == null) return 0
    val first = jsonLong(source, firstKey)?.toInt() ?: 0
    val second = jsonLong(source, secondKey)?.toInt() ?: 0
    return when {
        first > 0 && second > 0 -> minOf(first, second)
        first > 0 -> first
        second > 0 -> second
        else -> 0
    }
}

private fun qualityLabel(height: Int): String = if (height > 0) "${height}p" else "Video"

private fun audioExtension(url: String): String {
    val path = runCatching { URI(url).path }.getOrNull().orEmpty()
    return when (path.substringAfterLast('.', "").lowercase()) {
        "mp3" -> "mp3"
        "aac" -> "aac"
        "mp4", "m4a" -> "m4a"
        else -> "m4a"
    }
}

private fun formatTikTokDuration(video: String): String? {
    val seconds = jsonLong(video, "duration") ?: return null
    if (seconds <= 0L) return null
    val minutes = seconds / 60
    val rest = seconds % 60
    return "$minutes:${rest.toString().padStart(2, '0')}"
}
