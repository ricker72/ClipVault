package com.tiktokdownloader.app.data

/** Parseo de las respuestas del sitio sin dependencias externas. */

private fun jsonBoolean(source: String, key: String): Boolean =
    Regex("\"${Regex.escape(key)}\"\\s*:\\s*true").containsMatchIn(source)

private fun jsonInt(source: String, key: String): Int =
    Regex("\"${Regex.escape(key)}\"\\s*:\\s*(-?\\d+)")
        .find(source)?.groupValues?.get(1)?.toIntOrNull() ?: 0

/** Quita etiquetas simples del texto de error devuelto por el sitio. */
private fun cleanError(value: String): String = value
    .replace(Regex("<[^>]+>"), "")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&amp;", "&")
    .trim()

/** Convierte la respuesta de resolución del sitio en formatos tipados. */
internal fun parseResolveResponse(json: String): YouTubeResolveResult {
    val title = jsonString(json, "title").orEmpty()
    val provider = jsonString(json, "provider").orEmpty()
    val vkey = jsonString(json, "vkey").orEmpty()
    val rawError = listOfNotNull(
        jsonString(json, "error"),
        jsonString(json, "code"),
        jsonString(json, "info")
    ).joinToString(" ").let(::cleanError)

    val formats = listOf("video", "audio").flatMap { group ->
        findJsonArray(json, group)?.let(::splitJsonObjects).orEmpty()
    }.mapNotNull { raw ->
        val id = jsonString(raw, "id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val kind = jsonString(raw, "kind")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val label = jsonString(raw, "label")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        YouTubeFormatOption(
            id = id,
            kind = kind,
            label = label,
            ext = jsonString(raw, "ext").orEmpty(),
            size = jsonString(raw, "size").orEmpty(),
            provider = jsonString(raw, "provider")?.takeIf { it.isNotBlank() } ?: provider,
            vkey = jsonString(raw, "vkey")?.takeIf { it.isNotBlank() } ?: vkey,
            title = title,
            url = jsonString(raw, "url").orEmpty(),
            dl = jsonString(raw, "dl").orEmpty()
        )
    }

    return YouTubeResolveResult(
        ok = jsonBoolean(json, "ok"),
        error = rawError,
        title = title,
        duration = jsonString(json, "duration").orEmpty(),
        thumbnail = jsonString(json, "thumbnail").orEmpty(),
        provider = provider,
        vkey = vkey,
        formats = formats
    )
}

/** Convierte la respuesta de estado del sitio en el estado de preparación del archivo. */
internal fun parseStatusResponse(json: String): YouTubeStatusResult = YouTubeStatusResult(
    ok = jsonBoolean(json, "ok"),
    error = cleanError(jsonString(json, "error").orEmpty()),
    state = jsonString(json, "state").orEmpty(),
    percent = jsonInt(json, "percent"),
    downloadUrl = jsonString(json, "dl").orEmpty(),
    directUrl = jsonString(json, "url").orEmpty()
)
