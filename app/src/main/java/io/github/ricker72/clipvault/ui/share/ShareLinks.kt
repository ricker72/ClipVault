package io.github.ricker72.clipvault.ui.share

import android.content.Intent
import io.github.ricker72.clipvault.data.extractSingleUrl
import io.github.ricker72.clipvault.data.extractTikTokUrl
import java.util.regex.Pattern

/** Extrae el primer enlace compartido (genérico, TikTok o Facebook). */
internal fun extractShareLink(rawText: String): String? =
    extractSingleUrl(rawText) ?: extractTikTokUrl(rawText) ?: extractFacebookUrl(rawText)

/**
 * Extrae URLs de Facebook share/redirect de texto mixto.
 * Patrones soportados:
 * - https://fb.watch/<id>
 * - https://www.facebook.com/share/p/<id>
 * - https://www.facebook.com/share/v/<id>
 * - https://www.facebook.com/share/r/<id>
 * - https://m.facebook.com/share/(p|v|r)/<id>
 */
private fun extractFacebookUrl(text: String): String? {
    val trimmed = text.trim()
    if (trimmed.isBlank()) return null

    // Patterns for Facebook share URLs
    val patterns = listOf(
        // fb.watch/<id>
        Pattern.compile("https?://fb\\.watch/[A-Za-z0-9_-]+"),
        // www.facebook.com/share/(p|v|r)/<id>
        Pattern.compile("https?://(?:www\\.)?facebook\\.com/share/(?:p|v|r)/[A-Za-z0-9_-]+"),
        // m.facebook.com/share/(p|v|r)/<id>
        Pattern.compile("https?://m\\.facebook\\.com/share/(?:p|v|r)/[A-Za-z0-9_-]+")
    )

    for (pattern in patterns) {
        val matcher = pattern.matcher(trimmed)
        if (matcher.find()) {
            val match = matcher.group()
            return stripTrailingPunctuation(match)
        }
    }
    return null
}

/** Quita puntuación final común que no forma parte de la URL. */
private fun stripTrailingPunctuation(url: String): String =
    url.trimEnd(',', '.', ';', '!', '?', ')', ']', '}', '"', '\'')

/** Extrae el enlace compartido desde ACTION_SEND (EXTRA_TEXT) o ACTION_VIEW (data). */
internal fun extractSharedUrl(intent: Intent): String? =
    intent.data?.toString()
        ?: intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }
