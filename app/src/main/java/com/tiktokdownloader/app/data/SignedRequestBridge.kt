package com.tiktokdownloader.app.data

/** Sesión leída del servicio por código, sin credenciales de terceros. */
internal data class YouTubeSession(
    val token: String,
    val cookies: String?,
    val userAgent: String
)

/**
 * Puente de sesión para YouTube. La implementación real obtiene el token del
 * formulario por HTTP; los tests inyectan una sesión fija. El token nunca se
 * genera ni se adivina en la app.
 */
internal interface SignedRequestBridge {
    suspend fun session(): YouTubeSession
}
