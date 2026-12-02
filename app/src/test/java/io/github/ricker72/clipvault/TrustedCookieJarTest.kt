package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.TrustedCookieJar
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

class TrustedCookieJarTest {

    @Test
    fun guardaLasCookiesSoloParaElHostExacto() {
        val jar = TrustedCookieJar()
        val host = TestUrls.fbCdnHost

        jar.storeSetCookie(host, "sid=abc; Path=/; HttpOnly", nowMs = 1_000)

        assertEquals("sid=abc", jar.headerFor(host, 1_000))
        assertNull(jar.headerFor("v3.$host", 1_000))
        assertNull(jar.headerFor(TestUrls.forbiddenHost, 1_000))
    }

    @Test
    fun rechazaCookiesConDominioParaNoAmpliarElDestino() {
        val jar = TrustedCookieJar()
        val host = TestUrls.fbCdnHost

        jar.storeSetCookie(host, "sid=abc; Path=/")
        jar.storeSetCookie(host, "global=mal; Domain=.$host")

        assertEquals("sid=abc", jar.headerFor(host))
    }

    @Test
    fun maxAgeCeroEliminaLaSesionAunqueElValorEsteVacio() {
        val jar = TrustedCookieJar()
        val host = TestUrls.fbCdnHost

        jar.storeSetCookie(host, "sid=abc; Max-Age=60", nowMs = 1_000)
        jar.storeSetCookie(host, "sid=; Max-Age=0", nowMs = 1_000)

        assertNull(jar.headerFor(host, 1_000))
    }

    @Test
    fun respetaLaCaducidadDeMaxAge() {
        val jar = TrustedCookieJar()
        val host = TestUrls.fbCdnHost

        jar.storeSetCookie(host, "sid=abc; Max-Age=2", nowMs = 1_000)

        assertEquals("sid=abc", jar.headerFor(host, 2_999))
        assertNull(jar.headerFor(host, 3_001))
    }

    @Test
    fun descartaCabecerasConCaracteresDeControl() {
        val jar = TrustedCookieJar()
        val host = TestUrls.fbCdnHost

        jar.storeSetCookie(host, "sid=abc\r\nX-Inyectado: 1")

        assertNull(jar.headerFor(host))
    }

    @Test
    fun limitaElNumeroDeCookiesPorHost() {
        val jar = TrustedCookieJar()
        val host = TestUrls.fbCdnHost

        repeat(40) { index -> jar.storeSetCookie(host, "c$index=$index") }

        val header = jar.headerFor(host) ?: ""
        assertEquals(24, header.split("; ").size)
        assertFalse(header.contains("c0="))
    }

    @Test
    fun storeLeeTodasLasCabecerasSetCookieDeLaRespuesta() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setBody("ok")
                .addHeader("Set-Cookie", "a=1; Path=/; HttpOnly")
                .addHeader("Set-Cookie", "b=2; Max-Age=60")
        )
        server.start()

        val connection = URL(server.url("/config").toString()).openConnection() as HttpURLConnection
        try {
            assertEquals(HttpURLConnection.HTTP_OK, connection.responseCode)
            val jar = TrustedCookieJar()
            jar.store(connection, server.url("/").host, nowMs = 1_000)

            assertEquals("a=1; b=2", jar.headerFor(server.url("/").host, 1_000))
        } finally {
            connection.disconnect()
            server.shutdown()
        }
    }
}
