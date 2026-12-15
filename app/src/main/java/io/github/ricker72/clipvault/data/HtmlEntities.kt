package io.github.ricker72.clipvault.data

private val NUMERIC_ENTITY = Regex("&#(x?)([0-9A-Fa-f]+);", RegexOption.IGNORE_CASE)

/**
 * Decodifica referencias numéricas (`&#233;`, `&#x1F4DA;`), que Facebook usa
 * para acentos y emojis dentro de `og:title`. Las entidades con nombre
 * (`&amp;`, `&quot;`...) se resuelven antes con reemplazos directos.
 */
internal fun decodeNumericEntities(value: String): String {
    if (!value.contains("&#")) return value
    return NUMERIC_ENTITY.replace(value) { match ->
        val radix = if (match.groupValues[1].isNotEmpty()) 16 else 10
        val code = match.groupValues[2].toIntOrNull(radix)
        if (code == null || code !in 0..0x10FFFF || code in 0xD800..0xDFFF) {
            match.value
        } else {
            String(Character.toChars(code))
        }
    }
}

/**
 * Decodifica todas las entidades HTML comunes (nombradas y numéricas).
 * Usada por Facebook para limpiar URLs y títulos extraídos del HTML.
 */
internal fun decodeHtmlEntities(value: String): String {
    return decodeNumericEntities(value)
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
}