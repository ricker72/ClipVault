package io.github.ricker72.clipvault.data

/**
 * Validaciones puras compartidas por los resolvedores. Se mantienen fuera de la
 * UI para poder probarlas en JVM sin depender de clases stub de Android.
 */

/** Elimina caracteres de control y limita el tamaño antes de usar un valor como cabecera. */
internal fun sanitizeHeaderValue(value: String, maxLength: Int = 256): String =
    value.filter { it >= ' ' && it != '\u007F' }.trim().take(maxLength)

/** YouTube pide verificación cuando devuelve estos códigos o textos. */
internal fun isVerificationError(value: String): Boolean {
    val clean = value.lowercase()
    return clean.contains("captcha") ||
        clean.contains("cf-mitigated") ||
        clean.contains("turnstile") ||
        clean.contains("challenge_required") ||
        clean.contains("not a bot") ||
        clean.contains("verification required") ||
        clean.contains("verificación")
}

/** Escapa un valor para insertarlo en un cuerpo JSON sin dependencias externas. */
internal fun jsonQuote(value: String): String = buildString {
    append('"')
    for (char in value) {
        when (char) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            '\b' -> append("\\b")
            '\u000C' -> append("\\f")
            else -> if (char < ' ') append("\\u%04x".format(char.code)) else append(char)
        }
    }
    append('"')
}
