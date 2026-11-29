package com.tiktokdownloader.app.data

import java.io.IOException
import java.net.URI

private data class YouTubeFormat(
    val url: String,
    val extension: String,
    val quality: Int,
    val hostRank: Int
)

/** Resolvedor de YouTube apoyado en el puente que genera la petición firmada. */
internal class YouTubeResolver(private val bridge: SignedRequestBridge) : PlatformResolver {

    override suspend fun resolve(url: String): DownloadMedia {
        val validated = Platform.YOUTUBE.extractUrl(url)
            ?: throw IOException("Pega un enlace de YouTube válido")
        val response = bridge.convert(validated)
        val media = parseYouTubeResponse(response)
        if (!media.hasVideo && !media.hasAudio) {
            throw IOException("No se encontraron formatos descargables para ese vídeo")
        }
        return media
    }
}

/**
 * Parseo de la respuesta de conversión sin dependencias externas. Se ignora
 * cualquier formato relativo, sin HTTPS o con un host fuera de la lista blanca.
 */
internal fun parseYouTubeResponse(json: String): DownloadMedia {
    val formats = findJsonArray(json, "url")
        ?.let(::splitJsonObjects)
        .orEmpty()
        .mapNotNull(::parseFormat)
        .filter { AllowedHosts.hostMatches(it.hostName, AllowedHosts.forPlatform(Platform.YOUTUBE)) }

    val videos = formats.filter { it.extension == "mp4" }
    val audios = formats.filter { it.extension == "mp3" }

    val bestVideo = videos.maxWithOrNull(compareBy<YouTubeFormat> { it.hostRank }.thenBy { it.quality })?.url
    val bestRank = videos.maxOfOrNull { it.hostRank }
    val previewVideo = videos.filter { it.hostRank == bestRank }.minByOrNull { it.quality }?.url
    val bestAudio = audios.maxWithOrNull(compareBy<YouTubeFormat> { it.hostRank }.thenBy { it.quality })?.url

    val meta = findJsonObject(json, "meta")
    val allowed = AllowedHosts.forPlatform(Platform.YOUTUBE)
    val poster = listOfNotNull(jsonString(json, "thumb"), jsonString(meta, "thumbnails"))
        .firstOrNull { AllowedHosts.isAllowed(it, allowed) }
    return DownloadMedia(
        videoUrl = bestVideo,
        previewUrl = previewVideo ?: bestVideo,
        posterUrl = poster,
        mp3Url = bestAudio,
        title = jsonString(meta, "title"),
        duration = jsonString(meta, "duration")
    )
}

private fun parseFormat(raw: String): YouTubeFormat? {
    val url = jsonString(raw, "url") ?: return null
    if (!url.startsWith(HTTPS_PREFIX, ignoreCase = true)) return null
    if (url.contains("#local-converter", ignoreCase = true)) return null
    val host = runCatching { URI(url).host }.getOrNull() ?: return null
    val extension = (jsonString(raw, "ext") ?: jsonString(raw, "type") ?: "").lowercase()
    if (extension !in setOf("mp4", "mp3")) return null

    val quality = jsonNumber(raw, "qualityNumber")
        ?: jsonString(raw, "quality")?.digits()
        ?: jsonString(raw, "subname")?.digits()
        ?: 0

    // El enlace del convertidor es válido desde cualquier IP; el enlace directo
    // de la CDN puede estar firmado para la IP del servidor que resolvió.
    val hostRank = when {
        host.equals(decodeObfuscated("ZHUuc2YtY29udmVydGVyLmNvbQ=="), true) -> 3
        host.equals(decodeObfuscated("bWVkaWEuc3N5b3V0dWJlLmNvbQ=="), true) -> 2
        host.endsWith(decodeObfuscated("Lmdvb2dsZXZpZGVvLmNvbQ=="), true) -> 1
        else -> 0
    }
    return YouTubeFormat(url, extension, quality, hostRank)
}

private fun String.digits(): Int? = Regex("\\d+").find(this)?.value?.toIntOrNull()

private val YouTubeFormat.hostName: String
    get() = runCatching { URI(url).host }.getOrNull().orEmpty()

/** Extrae el array JSON de una clave respetando cadenas y corchetes anidados. */
private fun findJsonArray(json: String, key: String): String? = findBalanced(json, key, '[', ']')

private fun findJsonObject(json: String, key: String): String = findBalanced(json, key, '{', '}').orEmpty()

private fun findBalanced(json: String, key: String, open: Char, close: Char): String? {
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

private fun splitJsonObjects(array: String): List<String> {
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

private fun jsonNumber(source: String, key: String): Int? {
    val regex = Regex("\"${Regex.escape(key)}\"\\s*:\\s*(-?\\d+)")
    return regex.find(source)?.groupValues?.get(1)?.toIntOrNull()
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
