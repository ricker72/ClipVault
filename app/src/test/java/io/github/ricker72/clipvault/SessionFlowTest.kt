package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.LocalizedException
import io.github.ricker72.clipvault.data.TrustedCookieJar
import io.github.ricker72.clipvault.data.postTrusted
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.InetAddress

class SessionFlowTest {

    @Test
    fun postTrustedPropagaLaSesionYEtiquetaElError() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setBody("ok")
                .addHeader("Set-Cookie", "sid=abc; Path=/; HttpOnly")
        )
        server.enqueue(MockResponse().setResponseCode(403).setBody("no"))
        server.start()

        try {
            val jar = TrustedCookieJar()
            val host = server.url("/").host
            val url = server.url("/paso").toString()
            val body = "a=1".toByteArray(Charsets.UTF_8)

            postTrusted(
                url = url,
                allowedHosts = setOf(host),
                body = body,
                requireHttps = false,
                cookieJar = jar,
                operation = "configuración"
            )
            val error = assertThrows(IOException::class.java) {
                postTrusted(
                    url = url,
                    allowedHosts = setOf(host),
                    body = body,
                    requireHttps = false,
                    cookieJar = jar,
                    operation = "verificación"
                )
            }

            assertTrue(error is LocalizedException)
            assertEquals(R.string.error_service_status, (error as LocalizedException).messageRes)
            assertNull(server.takeRequest().getHeader("Cookie"))
            assertEquals("sid=abc", server.takeRequest().getHeader("Cookie"))
            jar.clear()
            assertNull(jar.headerFor(host))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun guardaLaCookieAunqueLaRespuestaSeaUnError() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(403)
                .addHeader("Set-Cookie", "sesion=abc; Max-Age=60")
        )
        server.start()

        try {
            val jar = TrustedCookieJar()
            val host = server.url("/").host
            val error = assertThrows(IOException::class.java) {
                postTrusted(
                    url = server.url("/verificar").toString(),
                    allowedHosts = setOf(host),
                    body = "a=1".toByteArray(Charsets.UTF_8),
                    requireHttps = false,
                    cookieJar = jar,
                    operation = "verificación"
                )
            }

            assertTrue(error is LocalizedException)
            assertEquals(R.string.error_service_status, (error as LocalizedException).messageRes)
            assertEquals("sesion=abc", jar.headerFor(host))
            assertNull(server.takeRequest().getHeader("Cookie"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun postTrustedNoEnviaLaCookieAOtroHost() {
        val origin = MockWebServer()
        val other = MockWebServer()
        origin.enqueue(
            MockResponse()
                .setBody("ok")
                .addHeader("Set-Cookie", "sid=abc; Path=/")
        )
        other.enqueue(MockResponse().setBody("ok"))
        origin.start(InetAddress.getByName("127.0.0.1"), 0)
        other.start(InetAddress.getByName("127.0.0.2"), 0)

        try {
            val jar = TrustedCookieJar()
            val originHost = origin.url("/").host
            val otherHost = other.url("/").host
            val body = "a=1".toByteArray(Charsets.UTF_8)

            postTrusted(
                url = origin.url("/config").toString(),
                allowedHosts = setOf(originHost),
                body = body,
                requireHttps = false,
                cookieJar = jar
            )
            postTrusted(
                url = other.url("/datos").toString(),
                allowedHosts = setOf(otherHost),
                body = body,
                requireHttps = false,
                cookieJar = jar
            )

            assertNull(origin.takeRequest().getHeader("Cookie"))
            assertNull(other.takeRequest().getHeader("Cookie"))
        } finally {
            origin.shutdown()
            other.shutdown()
        }
    }

    @Test
    fun elMensajeDeErrorSinEtiquetaSeMantieneCompatible() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(422))
        server.start()

        try {
            val error = assertThrows(IOException::class.java) {
                postTrusted(
                    url = server.url("/convertir").toString(),
                    allowedHosts = setOf(server.url("/").host),
                    body = "a=1".toByteArray(Charsets.UTF_8),
                    requireHttps = false
                )
            }
            assertTrue(error is LocalizedException)
            val localized = error as LocalizedException
            assertEquals(R.string.error_service_status, localized.messageRes)
            assertEquals(listOf(422, ""), localized.args)
        } finally {
            server.shutdown()
        }
    }
}
