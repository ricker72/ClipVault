package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.ANDROID_PROFILE
import io.github.ricker72.clipvault.data.innertubePlayerBody
import io.github.ricker72.clipvault.data.isVerificationError
import io.github.ricker72.clipvault.data.jsonQuote
import io.github.ricker72.clipvault.data.sanitizeHeaderValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class SignedRequestValidationTest {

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
    fun detectaLosErroresQuePidenVerificacion() {
        assertTrue(isVerificationError("captcha"))
        assertTrue(isVerificationError("CAPTCHA_REQUIRED"))
        assertTrue(isVerificationError("cf-mitigated"))
        assertTrue(isVerificationError("turnstile"))
        assertTrue(isVerificationError("challenge_required"))
        assertTrue(isVerificationError("Sign in to confirm you're not a bot"))
        assertTrue(isVerificationError("Verificación requerida"))
        assertFalse(isVerificationError("UNPLAYABLE"))
        assertFalse(isVerificationError("busy"))
    }

    @Test
    fun jsonQuoteEscapaCaracteresDeControl() {
        assertEquals("\"a\\\"b\\\\c\\n\"", jsonQuote("a\"b\\c\n"))
        assertEquals("\"\\u0001\"", jsonQuote("\u0001"))
    }

    @Test
    fun elCuerpoDePlayerUsaSoloElContextoDelClienteYElIdValidado() {
        val body = innertubePlayerBody(TestUrls.youtubeId, ANDROID_PROFILE)

        assertTrue(body.contains("\"clientName\":\"ANDROID\""))
        assertTrue(body.contains("\"clientVersion\":\"20.10.38\""))
        assertTrue(body.contains("\"videoId\":\"${TestUrls.youtubeId}\""))
        assertTrue(body.contains("\"contentCheckOk\":true"))
        assertTrue(body.contains("\"racyCheckOk\":true"))
        assertFalse(body.contains("token"))
        assertFalse(body.contains("visitorData"))
        assertFalse(body.contains("\"key\""))
    }

    @Test
    fun elCuerpoDePlayerRechazaIdentificadoresInvalidos() {
        listOf("", "abc", TestUrls.youtubeId + "x", "../" + TestUrls.youtubeId).forEach { invalid ->
            assertThrows(IOException::class.java) {
                innertubePlayerBody(invalid, ANDROID_PROFILE)
            }
        }
    }
}
