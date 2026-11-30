package com.tiktokdownloader.app

import com.tiktokdownloader.app.data.MOBILE_AGENT
import com.tiktokdownloader.app.data.YOUTUBE_DOWNLOAD_PATH
import com.tiktokdownloader.app.data.YOUTUBE_SITE_HOST
import com.tiktokdownloader.app.data.YouTubeFormatOption
import com.tiktokdownloader.app.data.isTrustedDownloadPath
import com.tiktokdownloader.app.data.isTrustedSigningOrigin
import com.tiktokdownloader.app.data.isVerificationError
import com.tiktokdownloader.app.data.sanitizeHeaderValue
import com.tiktokdownloader.app.data.signedRequestHeaders
import com.tiktokdownloader.app.data.trustedUrl
import com.tiktokdownloader.app.data.validatedSessionToken
import com.tiktokdownloader.app.data.youtubeRefreshRequestBody
import com.tiktokdownloader.app.data.youtubeResolveRequestBody
import com.tiktokdownloader.app.data.youtubeStatusRequestBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class SignedRequestValidationTest {

    private val token = TestUrls.sessionToken

    private fun format(
        id: String = "IR8OOW9T3bAdt5Df",
        kind: String = "video",
        label: String = "1080p",
        provider: String = "youtube",
        vkey: String = "youtube:abc"
    ) = YouTubeFormatOption(
        id = id,
        kind = kind,
        label = label,
        ext = "MP4",
        size = "80.91 MB",
        provider = provider,
        vkey = vkey,
        title = "Demo",
        url = "",
        dl = ""
    )

    @Test
    fun soloAceptaElTokenConLaFormaDelFormulario() {
        assertEquals(token, validatedSessionToken("  $token  "))

        listOf("", "abc", "${token}x", token.replace('.', ':')).forEach { invalid ->
            val error = assertThrows(IOException::class.java) {
                validatedSessionToken(invalid)
            }
            assertTrue(error.message.orEmpty().contains("sesión válida"))
        }
    }

    @Test
    fun elCuerpoDeResolveUsaSoloElEnlaceDeYouTubeYLaSesion() {
        val body = youtubeResolveRequestBody(TestUrls.youtubeWatch, token)

        assertEquals(
            "{\"url\":\"${TestUrls.youtubeWatch}\",\"token\":\"$token\",\"website\":\"\"," +
                "\"lang\":\"es\",\"page\":\"$YOUTUBE_DOWNLOAD_PATH\"}",
            body
        )
        assertFalse(body.contains(TestUrls.forbiddenHost))
    }

    @Test
    fun elCuerpoDeRefreshMarcaLaPeticionComoFresca() {
        val body = youtubeRefreshRequestBody(TestUrls.youtubeWatch, token)

        assertTrue(body.contains("\"fresh\":true"))
        assertTrue(body.contains("\"website\":\"\""))
        assertTrue(body.contains("\"url\":\"${TestUrls.youtubeWatch}\""))
    }

    @Test
    fun elCuerpoDeStatusIncluyeProveedorClaveYNombreDelFormato() {
        val body = youtubeStatusRequestBody(format(), token)

        assertEquals(
            "{\"provider\":\"youtube\",\"id\":\"IR8OOW9T3bAdt5Df\",\"token\":\"$token\"," +
                "\"vkey\":\"youtube:abc\",\"name\":\"Demo\",\"kind\":\"video\",\"fmt\":\"1080p\"}",
            body
        )
    }

    @Test
    fun elCuerpoDeStatusRechazaFormatosQueNoPertenecenASuSesion() {
        listOf(
            format(provider = "otro"),
            format(id = "../ruta"),
            format(kind = "otro"),
            format(label = "1080p\"}"),
            format(vkey = "clave con espacios")
        ).forEach { invalid ->
            assertThrows(IllegalArgumentException::class.java) {
                youtubeStatusRequestBody(invalid, token)
            }
        }
    }

    @Test
    fun soloAceptaElOrigenYLaRutaDelFormularioDelSitio() {
        assertTrue(isTrustedSigningOrigin(trustedUrl(YOUTUBE_SITE_HOST)))
        assertTrue(isTrustedSigningOrigin(trustedUrl(YOUTUBE_SITE_HOST).uppercase()))
        assertFalse(isTrustedSigningOrigin(trustedUrl(YOUTUBE_SITE_HOST, "/")))
        assertFalse(isTrustedSigningOrigin(TestUrls.forbidden("firma")))

        assertTrue(isTrustedDownloadPath(YOUTUBE_DOWNLOAD_PATH))
        assertFalse(isTrustedDownloadPath("/otro"))
        assertFalse(isTrustedDownloadPath("//${YOUTUBE_DOWNLOAD_PATH.trimStart('/')}"))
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
    fun signedRequestHeadersIncluyeCookiesSoloCuandoExisten() {
        val headers = signedRequestHeaders(" sid=abc; k=v ", "Mozilla/5.0 Android")

        assertEquals("sid=abc; k=v", headers["Cookie"])
        assertEquals("application/json; charset=UTF-8", headers["Content-Type"])
        assertEquals("application/json, text/plain, */*", headers["Accept"])
        assertEquals("Mozilla/5.0 Android", headers["User-Agent"])
        assertEquals(trustedUrl(YOUTUBE_SITE_HOST), headers["Origin"])
        assertEquals(trustedUrl(YOUTUBE_SITE_HOST, YOUTUBE_DOWNLOAD_PATH), headers["Referer"])
        assertFalse(headers.containsKey("x-token"))
    }

    @Test
    fun signedRequestHeadersOmiteCredencialesVaciasYSaneaInyecciones() {
        val empty = signedRequestHeaders("", null)
        assertFalse(empty.containsKey("Cookie"))
        assertEquals(MOBILE_AGENT, empty["User-Agent"])

        val headers = signedRequestHeaders("a\r\nX: 1", "Mozilla\r\nX: 1")
        assertFalse(headers.getValue("Cookie").contains('\r'))
        assertFalse(headers.getValue("Cookie").contains('\n'))
        assertFalse(headers.getValue("User-Agent").contains('\r'))
    }

    @Test
    fun detectaLosErroresQuePidenVerificacion() {
        assertTrue(isVerificationError("captcha"))
        assertTrue(isVerificationError("CAPTCHA_REQUIRED"))
        assertTrue(isVerificationError("cf-mitigated"))
        assertTrue(isVerificationError("challenge_required"))
        assertFalse(isVerificationError("busy"))
    }
}
