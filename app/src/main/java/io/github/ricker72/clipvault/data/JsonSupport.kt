package io.github.ricker72.clipvault.data

/** Utilidades mínimas de JSON para las respuestas HTTP, sin dependencias externas. */

internal fun findJsonObject(json: String, key: String): String? =
    findBalanced(json, key, '{', '}')

/** Extrae el array JSON de una clave respetando cadenas y corchetes anidados. */
internal fun findJsonArray(json: String, key: String): String? =
    findBalanced(json, key, '[', ']')

internal fun findBalanced(json: String, key: String, open: Char, close: Char): String? {
    val match = Regex("\"${Regex.escape(key)}\"\\s*:").find(json) ?: return null
    val start = json.indexOf(open, match.range.last + 1)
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

/** Extrae todas las cadenas de un array JSON asociado a [key]. */
internal fun jsonStringArray(source: String, key: String): List<String> {
    val array = findJsonArray(source, key) ?: return emptyList()
    return Regex("\"((?:\\\\.|[^\"\\\\])*)\"")
        .findAll(array)
        .map { decodeJsonString(it.groupValues[1]) }
        .toList()
}

internal fun jsonLong(source: String, key: String): Long? {
    val match = Regex("\"${Regex.escape(key)}\"\\s*:\\s*(?:\"(-?\\d+)\"|(-?\\d+))")
        .find(source) ?: return null
    return (match.groupValues[1].ifBlank { match.groupValues[2] }).toLongOrNull()
}

internal fun jsonInt(source: String, key: String): Int =
    jsonLong(source, key)
        ?.takeIf { it in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong() }
        ?.toInt()
        ?: 0

internal fun jsonBoolean(source: String, key: String): Boolean =
    Regex("\"${Regex.escape(key)}\"\\s*:\\s*true").containsMatchIn(source)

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
