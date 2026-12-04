package io.github.ricker72.clipvault.data

import androidx.annotation.StringRes
import io.github.ricker72.clipvault.R
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Perfil público del cliente Innertube usado en la consulta al reproductor. */
internal data class InnertubeProfile(
    val clientName: String,
    val clientVersion: String,
    val clientId: String,
    val userAgent: String,
    val extraJson: String = "",
    /** Cuando es `true`, se obtiene un visitante y se envía en `X-Goog-Visitor-Id`. */
    val needsVisitor: Boolean = false
)

/** Cliente Android: entrega un MP4 progresivo con audio incluido y URL descargable. */
internal val ANDROID_PROFILE = InnertubeProfile(
    clientName = "ANDROID",
    clientVersion = "20.10.38",
    clientId = "3",
    userAgent = YOUTUBE_ANDROID_AGENT,
    extraJson = "\"androidSdkVersion\":33,\"osName\":\"Android\",\"osVersion\":\"13\""
)

/**
 * Cliente VISIONOS: no ofrece formatos progresivos, pero sus URLs adaptativas
 * permiten descargar el archivo completo por rangos. El reproductor exige el
 * visitante (`X-Goog-Visitor-Id`); sin él responde `LOGIN_REQUIRED`.
 */
internal val VISIONOS_PROFILE = InnertubeProfile(
    clientName = "VISIONOS",
    clientVersion = "1.02",
    clientId = "101",
    userAgent = YOUTUBE_VISIONOS_AGENT,
    extraJson = "\"deviceMake\":\"Apple\",\"deviceModel\":\"RealityDevice17,1\"," +
        "\"osName\":\"visionOS\",\"osVersion\":\"26.5.23O471\"",
    needsVisitor = true
)

internal data class InnertubeFormat(
    val itag: Int,
    val url: String,
    val mimeType: String,
    val qualityLabel: String,
    val width: Int,
    val height: Int,
    val contentLength: Long,
    val audioBitrate: Int,
    val audioQuality: String,
    /** `true` cuando viene de `formats` (vídeo con audio); `false` en `adaptiveFormats`. */
    val progressive: Boolean,
    /** Bitrate declarado; desempata calidades iguales (60 fps frente a 30 fps). */
    val bitrate: Int = 0
)

internal data class InnertubePlayerResult(
    val title: String,
    val durationSeconds: Long,
    val formats: List<InnertubeFormat>
)

internal typealias InnertubePlayerCall = suspend (String, InnertubeProfile) -> InnertubePlayerResult

/**
 * Consulta el reproductor de YouTube directamente por HTTPS desde Kotlin.
 * No usa cookies, tokens, claves de API, vistas web ni páginas intermedias.
 */
internal class YouTubeInnertubeClient(
    private val apiHost: String = YOUTUBE_API_HOST,
    private val playerPath: String = YOUTUBE_PLAYER_PATH,
    private val visitorPath: String = YOUTUBE_VISITOR_PATH,
    private val allowedHosts: Set<String> = AllowedHosts.forPlatform(Platform.YOUTUBE),
    private val requireHttps: Boolean = true
) {
    /** El visitante dura horas; se reutiliza mientras viva esta instancia. */
    @Volatile
    private var cachedVisitorId: String? = null

    suspend fun player(videoId: String, profile: InnertubeProfile): InnertubePlayerResult =
        withContext(Dispatchers.IO) {
            val visitorId = if (profile.needsVisitor) visitorId(videoId, profile) else null
            val response = postTrusted(
                url = endpoint(),
                allowedHosts = allowedHosts,
                body = innertubePlayerBody(videoId, profile).toByteArray(Charsets.UTF_8),
                headers = playerHeaders(profile, visitorId),
                requireHttps = requireHttps,
                operation = "consulta del reproductor de YouTube"
            )
            parseInnertubePlayer(response)
        }

    /**
     * Obtiene un identificador de visitante con el mismo contexto de cliente.
     * Se hace por HTTP directo: no requiere cargar la portada ni aceptar cookies.
     */
    private fun visitorId(videoId: String, profile: InnertubeProfile): String? {
        cachedVisitorId?.let { return it }
        val response = postTrusted(
            url = visitorEndpoint(),
            allowedHosts = allowedHosts,
            body = innertubePlayerBody(videoId, profile).toByteArray(Charsets.UTF_8),
            headers = playerHeaders(profile, visitorId = null),
            requireHttps = requireHttps,
            operation = "consulta del visitante de YouTube"
        )
        val visitor = parseVisitorId(response) ?: return null
        cachedVisitorId = visitor
        return visitor
    }

    private fun endpoint(): String =
        if (requireHttps) trustedUrl(apiHost, playerPath) else "$HTTP_PREFIX$apiHost$playerPath"

    private fun visitorEndpoint(): String =
        if (requireHttps) trustedUrl(apiHost, visitorPath) else "$HTTP_PREFIX$apiHost$visitorPath"
}

/** Cuerpo JSON de `player`; sólo contiene el contexto del cliente y el id validado. */
internal fun innertubePlayerBody(videoId: String, profile: InnertubeProfile): String {
    val id = videoId.takeIf { YOUTUBE_VIDEO_ID_PATTERN.matches(it) }
        ?: throw localizedException(R.string.error_youtube_invalid_video_id)
    return buildString {
        append('{')
        append("\"context\":{\"client\":{")
        append("\"clientName\":").append(jsonQuote(profile.clientName)).append(',')
        append("\"clientVersion\":").append(jsonQuote(profile.clientVersion)).append(',')
        append("\"userAgent\":").append(jsonQuote(profile.userAgent)).append(',')
        append("\"hl\":\"en\",\"timeZone\":\"UTC\",\"utcOffsetMinutes\":0")
        if (profile.extraJson.isNotBlank()) append(',').append(profile.extraJson)
        append("}},\"videoId\":").append(jsonQuote(id))
        append(",\"contentCheckOk\":true,\"racyCheckOk\":true")
        append('}')
    }
}

private fun playerHeaders(
    profile: InnertubeProfile,
    visitorId: String?
): Map<String, String> = buildMap {
    put("Content-Type", "application/json")
    put("Accept", "application/json")
    put("User-Agent", sanitizeHeaderValue(profile.userAgent))
    put("X-YouTube-Client-Name", sanitizeHeaderValue(profile.clientId, maxLength = 16))
    put("X-YouTube-Client-Version", sanitizeHeaderValue(profile.clientVersion, maxLength = 64))
    visitorId
        ?.takeIf { it.isNotBlank() }
        ?.let { put("X-Goog-Visitor-Id", sanitizeHeaderValue(it, maxLength = 1024)) }
}

/** Extrae `responseContext.visitorData` de la respuesta del emisor de visitantes. */
internal fun parseVisitorId(json: String): String? {
    val context = findJsonObject(json, "responseContext") ?: return null
    return jsonString(context, "visitorData")
        ?.trim()
        ?.takeIf { it.isNotBlank() }
}

internal fun parseInnertubePlayer(json: String): InnertubePlayerResult {
    val statusObject = findJsonObject(json, "playabilityStatus").orEmpty()
    val status = jsonString(statusObject, "status").orEmpty()
    val reason = jsonString(statusObject, "reason").orEmpty()
    if (!status.equals("OK", ignoreCase = true)) {
        if (isVerificationError("$status $reason")) throw VerificationRequiredException()
        if (status.equals("LOGIN_REQUIRED", ignoreCase = true)) {
            throw localizedException(R.string.error_service_login_required)
        }
        throw localizedException(R.string.error_youtube_status, sanitizeHeaderValue(status, 40))
    }

    val details = findJsonObject(json, "videoDetails").orEmpty()
    val title = cleanText(jsonString(details, "title").orEmpty()).take(180)
    val durationSeconds = jsonLong(details, "lengthSeconds") ?: 0L

    val streaming = findJsonObject(json, "streamingData").orEmpty()
    val rawFormats = listOf("formats" to true, "adaptiveFormats" to false).flatMap { (key, progressive) ->
        findJsonArray(streaming, key)
            ?.let(::splitJsonObjects)
            .orEmpty()
            .map { it to progressive }
    }
    if (rawFormats.isNotEmpty() && rawFormats.none { (raw, _) -> jsonString(raw, "url") != null } &&
        rawFormats.any { (raw, _) -> isCipheredFormat(raw) }
    ) {
        throw localizedException(R.string.error_youtube_encrypted)
    }
    val formats = rawFormats.mapNotNull { (raw, progressive) -> parseFormat(raw, progressive) }
    if (formats.isEmpty()) {
        throw localizedException(R.string.error_youtube_no_formats)
    }
    return InnertubePlayerResult(title, durationSeconds, formats)
}

/** Los formatos cifrados no se descifran: se rechazan con un mensaje explícito. */
private fun isCipheredFormat(raw: String): Boolean =
    jsonString(raw, "signatureCipher") != null || jsonString(raw, "cipher") != null

private fun parseFormat(raw: String, progressive: Boolean): InnertubeFormat? {
    val url = jsonString(raw, "url")?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val mimeType = jsonString(raw, "mimeType").orEmpty()
    if (mimeType.isBlank()) return null
    return InnertubeFormat(
        itag = jsonInt(raw, "itag"),
        url = url,
        mimeType = mimeType,
        qualityLabel = jsonString(raw, "qualityLabel").orEmpty(),
        width = jsonInt(raw, "width"),
        height = jsonInt(raw, "height"),
        contentLength = jsonLong(raw, "contentLength") ?: 0L,
        audioBitrate = jsonInt(raw, "audioBitrate")
            .takeIf { it > 0 } ?: jsonInt(raw, "averageBitrate"),
        audioQuality = jsonString(raw, "audioQuality").orEmpty(),
        progressive = progressive,
        bitrate = jsonInt(raw, "bitrate")
    )
}

private fun playabilityError(status: String): String = when (status.uppercase()) {
    "LOGIN_REQUIRED" -> "YouTube pide iniciar sesión para este vídeo."
    "UNPLAYABLE" -> "YouTube no entregó el vídeo. Puede requerir verificación; la app no la realiza."
    "ERROR" -> "YouTube no pudo resolver el vídeo. Inténtalo de nuevo."
    else -> if (status.isBlank()) {
        "YouTube no devolvió un estado válido"
    } else {
        "YouTube no pudo resolver el vídeo (estado: ${sanitizeHeaderValue(status, 40)})"
    }
}

private fun cleanText(value: String): String = value
    .replace(Regex("<[^>]+>"), "")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&amp;", "&")
    .trim()
