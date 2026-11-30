package com.tiktokdownloader.app

import com.tiktokdownloader.app.data.HttpSignedRequestBridge
import com.tiktokdownloader.app.data.MOBILE_AGENT
import com.tiktokdownloader.app.data.VerificationRequiredException
import com.tiktokdownloader.app.data.decodeObfuscated
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class HttpSignedRequestBridgeTest {

    private val downloadPath = decodeObfuscated("L2VzL2Rvd25sb2FkMi8=")

    private fun authorityFor(server: MockWebServer): String =
        server.url("/").let { "${it.host}:${it.port}" }

    private fun bridgeFor(server: MockWebServer): HttpSignedRequestBridge = HttpSignedRequestBridge(
        siteHost = server.url("/").host,
        downloadPath = downloadPath,
        allowedHosts = setOf(server.url("/").host),
        requireHttps = false,
        siteAuthority = authorityFor(server)
    )

    @Test
    fun leeTokenYCookiesDelFormularioSinAbrirPaginas() = runBlocking {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setBody("<html><form id=\"dl-form\" data-token=\"${TestUrls.sessionToken}\"></form></html>")
                .setHeader("Set-Cookie", "yv=abc; Path=/")
        )
        server.start()

        try {
            val session = bridgeFor(server).session()

            assertEquals(TestUrls.sessionToken, session.token)
            assertTrue(session.cookies.orEmpty().contains("yv=abc"))
            assertEquals(MOBILE_AGENT, session.userAgent)

            val request = server.takeRequest()
            assertEquals("GET", request.method)
            assertEquals(downloadPath, request.path)
            assertEquals(MOBILE_AGENT, request.getHeader("User-Agent"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun aceptaFormularioConTokenAunSinId() = runBlocking {
        val server = MockWebServer()
        server.enqueue(
            MockResponse().setBody("<form data-token=\"${TestUrls.sessionToken}\"></form>")
        )
        server.start()

        try {
            assertEquals(TestUrls.sessionToken, bridgeFor(server).session().token)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun rechazaHtmlSinTokenDelFormulario() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("<html><form id=\"dl-form\"></form></html>"))
        server.start()

        try {
            val error = assertThrows(IOException::class.java) {
                runBlocking { bridgeFor(server).session() }
            }
            assertTrue(error.message.orEmpty().contains("token"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun propagaLaVerificacionSinIntentarEvadirla() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(403)
                .setHeader("Cf-Mitigated", "challenge")
                .setBody("")
        )
        server.start()

        try {
            val error = assertThrows(VerificationRequiredException::class.java) {
                runBlocking { bridgeFor(server).session() }
            }
            assertTrue(error.message.orEmpty().contains("verificación"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun noDescargaElHtmlDeUnHostFueraDeLaListaBlanca() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse().setBody("<form data-token=\"${TestUrls.sessionToken}\"></form>")
        )
        server.start()

        try {
            val bridge = HttpSignedRequestBridge(
                siteHost = server.url("/").host,
                downloadPath = downloadPath,
                allowedHosts = setOf(TestUrls.forbiddenHost),
                requireHttps = false,
                siteAuthority = authorityFor(server)
            )
            val error = assertThrows(IOException::class.java) {
                runBlocking { bridge.session() }
            }
            assertTrue(error.message.orEmpty().contains("Host no permitido"))
        } finally {
            server.shutdown()
        }
    }
}
