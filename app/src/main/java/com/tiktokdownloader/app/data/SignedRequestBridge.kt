package com.tiktokdownloader.app.data

/**
 * Puente para servicios que firman el cuerpo de la petición en JavaScript.
 * La UI aporta la implementación real; los tests inyectan una respuesta fija.
 */
internal interface SignedRequestBridge {
    /** Devuelve el cuerpo JSON de la respuesta de conversión para [targetUrl]. */
    suspend fun convert(targetUrl: String): String
}
