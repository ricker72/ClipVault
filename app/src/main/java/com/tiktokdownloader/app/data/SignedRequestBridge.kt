package com.tiktokdownloader.app.data

/** Sesión leída del WebView de confianza, sin credenciales de terceros. */
internal data class YouTubeSession(
    val token: String,
    val cookies: String?,
    val userAgent: String
)

/**
 * Puente de sesión para YouTube. La UI aporta la implementación real; los tests
 * inyectan una sesión fija. El token se obtiene del formulario del sitio y nunca
 * se genera ni se adivina en la app.
 */
internal interface SignedRequestBridge {
    suspend fun session(): YouTubeSession
}
