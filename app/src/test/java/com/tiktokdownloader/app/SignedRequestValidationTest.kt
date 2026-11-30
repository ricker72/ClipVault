package com.tiktokdownloader.app

import com.tiktokdownloader.app.data.isTrustedSigningOrigin
import com.tiktokdownloader.app.data.sanitizeHeaderValue
import com.tiktokdownloader.app.data.signedRequestHeaders
import com.tiktokdownloader.app.data.trustedUrl
import com.tiktokdownloader.app.data.validatedSignedBody
import com.tiktokdownloader.app.data.YOUTUBE_SITE_HOST
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class SignedRequestValidationTest {

    private fun signedBody(target: String, complete: Boolean = true): String = buildString {
        append('{')
        append("\"target_url\":\"").append(target.replace("/", "\\/")).append("\",")
        append("\"ts\":1700000000,")
        append("\"_ts\":1700000000,")
        append("\"_tsc\":\"abc\",")
        if (complete) append("\"_s\":\"def\"")
        append('}')
    }

    @Test
    fun aceptaUnaFirmaCompletaDelMismoEnlace() {
        val body = signedBody(TestUrls.youtubeWatch)

        assertEquals(body, validatedSignedBody(body, TestUrls.youtubeWatch))
    }

    @Test
    fun rechazaUnaFirmaDeOtraPublicacionDelMismoHost() {
        val other = TestUrls.youtubeWatch.replace("v=abc", "v=def")
        val body = signedBody(other)

        val error = assertThrows(IOException::class.java) {
            validatedSignedBody(body, TestUrls.youtubeWatch)
        }
        assertTrue(error.message.orEmpty().contains("no corresponde"))
    }

    @Test
    fun rechazaUnaFirmaQueNoEsDeYouTube() {
        val body = signedBody(TestUrls.facebookWatch)

        assertThrows(IOException::class.java) {
            validatedSignedBody(body, TestUrls.facebookWatch)
        }
    }

    @Test
    fun rechazaUnaFirmaIncompleta() {
        val body = signedBody(TestUrls.youtubeWatch, complete = false)

        val error = assertThrows(IOException::class.java) {
            validatedSignedBody(body, TestUrls.youtubeWatch)
        }
        assertTrue(error.message.orEmpty().contains("incompleta"))
    }

    @Test
    fun rechazaUnCuerpoQueNoEsJson() {
        assertThrows(IOException::class.java) {
            validatedSignedBody("esto no es json", TestUrls.youtubeWatch)
        }
    }

    @Test
    fun soloAceptaElOrigenExactoDelSitioDeFirma() {
        assertTrue(isTrustedSigningOrigin(trustedUrl(YOUTUBE_SITE_HOST)))
        assertTrue(isTrustedSigningOrigin(trustedUrl(YOUTUBE_SITE_HOST).uppercase()))
        assertFalse(isTrustedSigningOrigin(trustedUrl(YOUTUBE_SITE_HOST, "/")))
        assertFalse(isTrustedSigningOrigin(TestUrls.forbidden("firma")))
    }

    @Test
    fun sanitizaElValorDeUnaCabecera() {
        val cleaned = sanitizeHeaderValue("  abc\r\nX-Inyectado: 1\u0000  ".padEnd(400, 'z'))

        assertFalse(cleaned.contains('\r'))
        assertFalse(cleaned.contains('\n'))
        assertFalse(cleaned.contains('\u0000'))
        assertEquals(256, cleaned.length)
        assertTrue(cleaned.startsWith("abc"))
    }

    @Test
    fun signedRequestHeadersIncluyeTokenYCookiesSoloCuandoExisten() {
        val headers = signedRequestHeaders(" tok ", " sid=abc; k=v ")

        assertEquals("tok", headers["x-token"])
        assertEquals("sid=abc; k=v", headers["Cookie"])
        assertEquals("application/json; charset=UTF-8", headers["Content-Type"])
        assertEquals(trustedUrl(YOUTUBE_SITE_HOST), headers["Origin"])
    }

    @Test
    fun signedRequestHeadersOmiteCredencialesVacias() {
        val headers = signedRequestHeaders("", null)

        assertFalse(headers.containsKey("x-token"))
        assertFalse(headers.containsKey("Cookie"))
        assertEquals("application/json; charset=UTF-8", headers["Content-Type"])
    }

    @Test
    fun signedRequestHeadersNoPermiteInyectarCabeceras() {
        val headers = signedRequestHeaders("a\r\nX: 1", "b\r\nX: 1")

        assertFalse(headers.getValue("x-token").contains('\r'))
        assertFalse(headers.getValue("x-token").contains('\n'))
        assertFalse(headers.getValue("Cookie").contains('\r'))
        assertFalse(headers.getValue("Cookie").contains('\n'))
    }

    @Test
    fun signedRequestHeadersUsaElAgenteDelDispositivoYSaneaInyecciones() {
        val deviceAgent = "Mozilla/5.0 (Linux; Android 13) Chrome/157.0.0.0 Mobile"

        assertEquals(deviceAgent, signedRequestHeaders("", null, deviceAgent)["User-Agent"])
        assertFalse(
            signedRequestHeaders("", null, "Mozilla\r\nX: 1")["User-Agent"]!!.contains('\r')
        )
    }
}
