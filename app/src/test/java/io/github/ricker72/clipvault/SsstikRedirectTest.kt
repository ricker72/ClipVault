package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.LocalizedException
import io.github.ricker72.clipvault.data.openTrustedConnection
import io.github.ricker72.clipvault.data.parseHdImageUrls
import io.github.ricker72.clipvault.data.readTextLimited
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

class SsstikRedirectTest {

    @Test
    fun noSigueUnaRedireccionHaciaUnHostNoPermitido() {
        val forbiddenRequests = AtomicInteger()
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.path) {
                "/forbidden" -> {
                    forbiddenRequests.incrementAndGet()
                    MockResponse().setBody("secreto")
                }
                else -> {
                    val forbidden = server.url("/forbidden").newBuilder()
                        .host(TestUrls.linkLocalIp)
                        .build()
                    MockResponse()
                        .setResponseCode(302)
                        .setHeader("Location", forbidden.toString())
                }
            }
        }
        server.start()

        try {
            val error = assertThrows(IOException::class.java) {
                openTrustedConnection(
                    server.url("/start").toString(),
                    allowHost = { it.equals(server.url("/").host, ignoreCase = true) },
                    requireHttps = false
                )
            }
            assertTrue(error is LocalizedException)
            assertEquals(R.string.error_host_not_allowed, (error as LocalizedException).messageRes)
            assertEquals(0, forbiddenRequests.get())
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun cortaLasCadenasLargasDeRedirecciones() {
        val visited = (0..4).associateWith { AtomicInteger() }
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val step = request.path.orEmpty().trimStart('/').toIntOrNull() ?: return MockResponse()
                visited[step]?.incrementAndGet()
                return if (step == 4) {
                    MockResponse().setBody("final")
                } else {
                    MockResponse()
                        .setResponseCode(302)
                        .setHeader("Location", server.url("/${step + 1}").toString())
                }
            }
        }
        server.start()

        try {
            val error = assertThrows(IOException::class.java) {
                openTrustedConnection(
                    server.url("/0").toString(),
                    allowHost = { true },
                    maxRedirects = 2,
                    requireHttps = false
                )
            }
            assertTrue(error is LocalizedException)
            assertEquals(R.string.error_too_many_redirects, (error as LocalizedException).messageRes)
            assertEquals(0, visited[3]!!.get())
            assertEquals(0, visited[4]!!.get())
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun sigueRedireccionesDentroDeLaListaDeHosts() {
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.path) {
                "/ok" -> MockResponse().setBody("contenido")
                else -> MockResponse()
                    .setResponseCode(302)
                    .setHeader("Location", server.url("/ok").toString())
            }
        }
        server.start()

        try {
            val connection = openTrustedConnection(
                server.url("/start").toString(),
                allowHost = { true },
                requireHttps = false
            )
            try {
                assertEquals("contenido", readTextLimited(connection))
            } finally {
                connection.disconnect()
            }
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun limitaElTamanoDelCuerpoLeido() {
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                MockResponse().setBody("0123456789abcdefghij")
        }
        server.start()

        try {
            val connection = openTrustedConnection(
                server.url("/big").toString(),
                allowHost = { true },
                requireHttps = false
            )
            try {
                assertThrows(IOException::class.java) { readTextLimited(connection, maxBytes = 16) }
            } finally {
                connection.disconnect()
            }
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun rechazaUrlsCuyoHostNoEsCdnAunqueContenganElTexto() {
        val page = """
            <script>{"imagePost":{"images":[{"imageURL":{"urlList":[
              "${TestUrls.jsonEscaped(TestUrls.forbidden("hd.jpg?tiktokcdn=1"))}"
            ]}}]}}</script>
        """.trimIndent()

        assertTrue(parseHdImageUrls(page).isEmpty())
    }
}
