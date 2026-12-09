package io.github.ricker72.clipvault.ui.share

import io.github.ricker72.clipvault.data.extractSingleUrl
import io.github.ricker72.clipvault.data.extractTikTokUrl

/** Extrae el primer enlace compartido (genérico o de TikTok). */
internal fun extractShareLink(rawText: String): String? =
    extractSingleUrl(rawText) ?: extractTikTokUrl(rawText)
