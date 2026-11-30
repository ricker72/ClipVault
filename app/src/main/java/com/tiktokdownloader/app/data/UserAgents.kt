package com.tiktokdownloader.app.data

/**
 * UA de las plataformas que no son TikTok. Se usa el UA real del WebView del
 * dispositivo y se mantiene el perfil fijo sólo como respaldo.
 */
internal fun platformUserAgent(platform: Platform, webViewUserAgent: String): String {
    if (platform == Platform.TIKTOK) return MOBILE_AGENT
    val candidate = sanitizeHeaderValue(webViewUserAgent, maxLength = 256)
    return candidate.takeIf { it.contains("Chrome/", ignoreCase = true) && it.length >= 40 }
        ?: MOBILE_AGENT
}
