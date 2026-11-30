package com.tiktokdownloader.app.data

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal typealias YouTubeResolveCall = suspend (String, YouTubeSession, Boolean) -> String
internal typealias YouTubeStatusCall = suspend (YouTubeFormatOption, YouTubeSession) -> String

/**
 * Resolvedor de YouTube apoyado en el contrato real del sitio: lectura de la
 * sesión del formulario, resolución del sitio y, sólo para formatos diferidos,
 * consulta de estado. Todas las URL finales pasan por la lista blanca.
 */
internal class YouTubeResolver(
    private val bridge: SignedRequestBridge,
    private val resolveCall: YouTubeResolveCall = ::defaultYouTubeResolve,
    private val statusCall: YouTubeStatusCall = ::defaultYouTubeStatus
) : PlatformResolver {

    override suspend fun resolve(url: String): DownloadMedia {
        val validated = Platform.YOUTUBE.extractUrl(url)
            ?: throw IOException("Pega un enlace de YouTube válido")
        val session = bridge.session()
        val parsed = parseResolveResponse(resolveCall(validated, session, false))
        ensureOk(parsed.ok, parsed.error)

        val videos = parsed.formats.filter { it.kind.equals("video", ignoreCase = true) }
        val audios = parsed.formats.filter { it.kind.equals("audio", ignoreCase = true) }
        if (videos.isEmpty() && audios.isEmpty()) {
            throw IOException("No se encontraron formatos descargables para ese vídeo")
        }

        val bestVideo = videos.maxByOrNull { it.quality() }
        val previewVideo = videos.minByOrNull { it.quality() } ?: bestVideo
        val bestAudio = audios.maxByOrNull { it.quality() }
        val resolved = mutableMapOf<String, String>()

        val videoUrl = bestVideo?.let { finalUrl(it, validated, session, resolved) }
        val previewUrl = previewVideo?.let { finalUrl(it, validated, session, resolved) }
        val audioUrl = bestAudio?.let { finalUrl(it, validated, session, resolved) }

        // La miniatura del sitio está fuera de la lista blanca de descargas:
        // se descarta en lugar de ampliar la lista por una imagen decorativa.
        val poster = parsed.thumbnail.takeIf {
            it.isNotBlank() && AllowedHosts.isAllowed(it, AllowedHosts.forPlatform(Platform.YOUTUBE))
        }

        return DownloadMedia(
            videoUrl = videoUrl,
            previewUrl = previewUrl ?: videoUrl,
            posterUrl = poster,
            mp3Url = audioUrl,
            title = parsed.title.ifBlank { null },
            duration = parsed.duration.ifBlank { null }
        )
    }

    private suspend fun finalUrl(
        format: YouTubeFormatOption,
        targetUrl: String,
        session: YouTubeSession,
        cache: MutableMap<String, String>
    ): String {
        cache[format.id]?.let { return it }
        val direct = directUrl(format)
        val url = direct ?: waitForStatus(format, targetUrl, session, refreshed = false)
        cache[format.id] = url
        return url
    }

    /** Los formatos con `url` se sirven directamente usando `dl` cuando existe. */
    private fun directUrl(format: YouTubeFormatOption): String? {
        if (format.url.isBlank()) return null
        val raw = format.dl.takeIf { it.isNotBlank() } ?: format.url
        return resolveFinalUrl(raw)
    }

    private suspend fun waitForStatus(
        initial: YouTubeFormatOption,
        targetUrl: String,
        session: YouTubeSession,
        refreshed: Boolean
    ): String {
        var format = initial
        val started = System.currentTimeMillis()
        val waits = listOf(900L, 1_000L, 1_200L, 1_500L, 1_500L, 2_000L, 2_000L, 2_500L)
        var attempt = 0

        while (true) {
            val status = parseStatusResponse(statusCall(format, session))
            if (!status.ok) {
                if (!refreshed && status.error.equals("expired", ignoreCase = true)) {
                    format = refreshFormat(targetUrl, format, session)
                    return waitForStatus(format, targetUrl, session, refreshed = true)
                }
                if (isVerificationError(status.error)) throw VerificationRequiredException()
                throw IOException(friendlyError(status.error))
            }

            val finalRaw = status.downloadUrl.ifBlank { status.directUrl }
            if (status.state.equals("done", ignoreCase = true) && finalRaw.isNotBlank()) {
                return resolveFinalUrl(finalRaw)
            }
            if (System.currentTimeMillis() - started > 180_000) {
                throw IOException("El servicio sigue preparando el archivo. Inténtalo de nuevo.")
            }
            delay(waits.getOrNull(attempt) ?: 3_000L)
            attempt++
        }
    }

    private suspend fun refreshFormat(
        targetUrl: String,
        current: YouTubeFormatOption,
        session: YouTubeSession
    ): YouTubeFormatOption {
        val parsed = parseResolveResponse(resolveCall(targetUrl, session, true))
        ensureOk(parsed.ok, parsed.error)
        return parsed.formats.firstOrNull {
            it.kind.equals(current.kind, ignoreCase = true) &&
                it.label.equals(current.label, ignoreCase = true)
        } ?: throw IOException("El enlace caducó. Vuelve a intentarlo.")
    }
}

private fun ensureOk(ok: Boolean, error: String) {
    if (ok) return
    if (isVerificationError(error)) throw VerificationRequiredException()
    throw IOException(friendlyError(error))
}

private fun friendlyError(code: String): String = when (code.lowercase()) {
    "rate" -> "Demasiadas solicitudes. Espera un minuto e inténtalo de nuevo."
    "busy" -> "El servicio está ocupado. Inténtalo de nuevo en unos instantes."
    "failed" -> "No pudimos encontrar ese vídeo. Revisa el enlace e inténtalo de nuevo."
    "unsupported" -> "Este sitio aún no es compatible. Pega un enlace de YouTube."
    "expired" -> "El enlace caducó. Vuelve a intentarlo."
    else -> if (code.isBlank()) "No se pudo resolver el vídeo" else code
}

/** Acepta la ruta propia del sitio o un enlace directo permitido, nunca texto arbitrario. */
internal fun resolveFinalUrl(raw: String): String {
    val candidate = when {
        raw.startsWith(HTTPS_PREFIX, ignoreCase = true) -> raw
        raw.startsWith("/") && !raw.startsWith("//") -> trustedUrl(YOUTUBE_SITE_HOST, raw)
        else -> throw IOException("El sitio no devolvió un enlace de descarga válido")
    }
    if (!AllowedHosts.isAllowed(candidate, AllowedHosts.forPlatform(Platform.YOUTUBE))) {
        throw IOException("El enlace de descarga no pertenece a un host permitido")
    }
    return candidate
}

private suspend fun defaultYouTubeResolve(
    url: String,
    session: YouTubeSession,
    fresh: Boolean
): String {
    val body = if (fresh) youtubeRefreshRequestBody(url, session.token)
    else youtubeResolveRequestBody(url, session.token)
    return withContext(Dispatchers.IO) {
        postTrusted(
            url = trustedUrl(YOUTUBE_SITE_HOST, YOUTUBE_RESOLVE_PATH),
            allowedHosts = AllowedHosts.forPlatform(Platform.YOUTUBE),
            body = body.toByteArray(Charsets.UTF_8),
            headers = signedRequestHeaders(session.cookies, session.userAgent),
            operation = if (fresh) "renovación de YouTube" else "resolución de YouTube"
        )
    }
}

private suspend fun defaultYouTubeStatus(
    format: YouTubeFormatOption,
    session: YouTubeSession
): String {
    val body = youtubeStatusRequestBody(format, session.token)
    return withContext(Dispatchers.IO) {
        postTrusted(
            url = trustedUrl(YOUTUBE_SITE_HOST, YOUTUBE_STATUS_PATH),
            allowedHosts = AllowedHosts.forPlatform(Platform.YOUTUBE),
            body = body.toByteArray(Charsets.UTF_8),
            headers = signedRequestHeaders(session.cookies, session.userAgent),
            operation = "preparación de YouTube"
        )
    }
}

private fun YouTubeFormatOption.quality(): Int =
    Regex("\\d+").find(label)?.value?.toIntOrNull() ?: 0

/** Extrae el array JSON de una clave respetando cadenas y corchetes anidados. */
internal fun findJsonArray(json: String, key: String): String? = findBalanced(json, key, '[', ']')

internal fun findBalanced(json: String, key: String, open: Char, close: Char): String? {
    val keyIndex = json.indexOf("\"$key\"")
    if (keyIndex < 0) return null
    val start = json.indexOf(open, keyIndex + key.length + 2)
    if (start < 0) return null

    var depth = 0
    var inString = false
    var escaped = false
    for (index in start until json.length) {
        val char = json[index]
        if (inString) {
            when {
                escaped -> escaped = false
                char == '\\' -> escaped = true
                char == '"' -> inString = false
            }
            continue
        }
        when (char) {
            '"' -> inString = true
            open -> depth++
            close -> {
                depth--
                if (depth == 0) return json.substring(start, index + 1)
            }
        }
    }
    return null
}

internal fun splitJsonObjects(array: String): List<String> {
    val result = mutableListOf<String>()
    var depth = 0
    var inString = false
    var escaped = false
    var start = -1
    for (index in array.indices) {
        val char = array[index]
        if (inString) {
            when {
                escaped -> escaped = false
                char == '\\' -> escaped = true
                char == '"' -> inString = false
            }
            continue
        }
        when (char) {
            '"' -> inString = true
            '{' -> {
                if (depth == 0) start = index
                depth++
            }
            '}' -> {
                depth--
                if (depth == 0 && start >= 0) {
                    result += array.substring(start, index + 1)
                    start = -1
                }
            }
        }
    }
    return result
}

internal fun jsonString(source: String, key: String): String? {
    val regex = Regex("\"${Regex.escape(key)}\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
    return regex.find(source)?.groupValues?.get(1)?.let(::decodeJsonString)
}

internal fun decodeJsonString(value: String): String = buildString {
    var index = 0
    while (index < value.length) {
        val char = value[index]
        if (char != '\\' || index + 1 >= value.length) {
            append(char)
            index++
            continue
        }
        when (val next = value[index + 1]) {
            'n' -> append('\n')
            'r' -> append('\r')
            't' -> append('\t')
            'b' -> append('\b')
            'f' -> append('\u000C')
            '"' -> append('"')
            '\\' -> append('\\')
            '/' -> append('/')
            'u' -> {
                val hex = value.substring(index + 2, minOf(index + 6, value.length))
                val code = hex.toIntOrNull(16)
                if (code != null) append(code.toChar())
                index += 4
            }
            else -> append(next)
        }
        index += 2
    }
}
