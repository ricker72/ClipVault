package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.ANDROID_PROFILE
import io.github.ricker72.clipvault.data.LocalizedException
import io.github.ricker72.clipvault.data.VISIONOS_PROFILE
import io.github.ricker72.clipvault.data.VerificationRequiredException
import io.github.ricker72.clipvault.data.YOUTUBE_PLAYER_PATH
import io.github.ricker72.clipvault.data.YOUTUBE_VISITOR_PATH
import io.github.ricker72.clipvault.data.YouTubeInnertubeClient
import io.github.ricker72.clipvault.data.parseVisitorId
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class YouTubeInnertubeClientTest {

    private fun playerJson(
        status: String = "OK",
        reason: String = "",
        includeFormats: Boolean = true
    ): String = buildString {
        append("{\"playabilityStatus\":{\"status\":\"").append(status)
        append("\",\"reason\":\"").append(reason).append("\"},")
        append("\"videoDetails\":{\"title\":\"Demo\",\"lengthSeconds\":\"213\"},")
        append("\"streamingData\":{\"formats\":[")
        if (includeFormats) {
            append("{\"itag\":18,\"url\":\"").append(TestUrls.googleVideo("v/360.mp4"))
            append("\",\"mimeType\":\"video/mp4; codecs=\\\"avc1.42001E, mp4a.40.2\\\"\",")
            append("\"qualityLabel\":\"360p\",\"width\":640,\"height\":360,")
            append("\"contentLength\":\"1000\",\"audioBitrate\":128}")
        }
        append("],\"adaptiveFormats\":[]}}")
    }

    private fun authorityFor(server: MockWebServer): String =
        server.url("/").let { "${it.host}:${it.port}" }

    private fun clientFor(server: MockWebServer) = YouTubeInnertubeClient(
        apiHost = authorityFor(server),
        playerPath = YOUTUBE_PLAYER_PATH,
        allowedHosts = setOf(server.url("/").host),
        requireHttps = false
    )

    @Test
    fun enviaPostAlEndpointConCabecerasDelPerfilYSinCredenciales() = runBlocking {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(playerJson()))
        server.start()

        try {
            val result = clientFor(server).player(TestUrls.youtubeId, ANDROID_PROFILE)
            val request = server.takeRequest()

            assertEquals("POST", request.method)
            assertEquals(YOUTUBE_PLAYER_PATH, request.path)
            assertEquals("application/json", request.getHeader("Content-Type"))
            assertEquals("application/json", request.getHeader("Accept"))
            assertEquals(ANDROID_PROFILE.userAgent, request.getHeader("User-Agent"))
            assertEquals("3", request.getHeader("X-YouTube-Client-Name"))
            assertEquals("20.10.38", request.getHeader("X-YouTube-Client-Version"))
            assertNull(request.getHeader("Origin"))
            assertNull(request.getHeader("Cookie"))
            assertNull(request.getHeader("X-Goog-Visitor-Id"))
            assertFalse(request.headers.map { it.first }.any { it.equals("key", ignoreCase = true) })

            val body = request.body.readUtf8()
            assertTrue(body.contains("\"videoId\":\"${TestUrls.youtubeId}\""))
            assertTrue(body.contains("\"clientName\":\"ANDROID\""))
            assertTrue(body.contains("\"contentCheckOk\":true"))
            assertFalse(body.contains("token"))

            assertEquals("Demo", result.title)
            assertEquals(213L, result.durationSeconds)
            assertEquals(1, result.formats.size)
            assertEquals(360, result.formats.first().height)
            assertEquals(128, result.formats.first().audioBitrate)
            assertTrue(result.formats.first().progressive)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun visionosObtieneElVisitanteYLoEnviaEnElReproductor() = runBlocking {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("{\"responseContext\":{\"visitorData\":\"VISITOR-123\"}}"))
        server.enqueue(MockResponse().setBody(playerJson()))
        server.start()

        try {
            clientFor(server).player(TestUrls.youtubeId, VISIONOS_PROFILE)
            val visitorRequest = server.takeRequest()
            val playerRequest = server.takeRequest()

            assertEquals("POST", visitorRequest.method)
            assertEquals(YOUTUBE_VISITOR_PATH, visitorRequest.path)
            assertEquals("101", visitorRequest.getHeader("X-YouTube-Client-Name"))
            assertEquals("1.02", visitorRequest.getHeader("X-YouTube-Client-Version"))
            assertNull(visitorRequest.getHeader("X-Goog-Visitor-Id"))
            assertEquals("VISIONOS", visitorRequest.body.readUtf8().let { body ->
                Regex("\"clientName\":\"([^\"]+)\"").find(body)?.groupValues?.get(1)
            })

            assertEquals(YOUTUBE_PLAYER_PATH, playerRequest.path)
            assertEquals("VISITOR-123", playerRequest.getHeader("X-Goog-Visitor-Id"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun extraeElVisitanteDelContextoDeRespuesta() {
        assertEquals(
            "VISITOR-123",
            parseVisitorId("{\"responseContext\":{\"visitorData\":\"VISITOR-123\",\"maxAgeSeconds\":0}}")
        )
        assertNull(parseVisitorId("{\"responseContext\":{}}"))
        assertNull(parseVisitorId("{"))
    }

    @Test
    fun loginRequeridoEsUnErrorClaroSinPantallaDeVerificacion() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(playerJson(status = "LOGIN_REQUIRED")))
        server.start()

        try {
            val error = assertThrows(IOException::class.java) {
                runBlocking { clientFor(server).player(TestUrls.youtubeId, ANDROID_PROFILE) }
            }
            assertFalse(error is VerificationRequiredException)
            assertTrue(error is LocalizedException)
            assertEquals(R.string.error_service_login_required, (error as LocalizedException).messageRes)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun unaRazonConCaptchaSeTraduceEnVerificacionVisible() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(playerJson(status = "ERROR", reason = "Captcha required")))
        server.start()

        try {
            assertThrows(VerificationRequiredException::class.java) {
                runBlocking { clientFor(server).player(TestUrls.youtubeId, ANDROID_PROFILE) }
            }
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun unaRespuestaMitigadaSeTraduceEnVerificacionVisible() {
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
                runBlocking { clientFor(server).player(TestUrls.youtubeId, ANDROID_PROFILE) }
            }
            assertTrue(error.message.orEmpty().contains("verificación"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun unCuerpoDeErrorGrandeSeLeeSoloHastaElLimite() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(400)
                .setBody("challenge ".repeat(1_000))
        )
        server.start()

        try {
            assertThrows(VerificationRequiredException::class.java) {
                runBlocking { clientFor(server).player(TestUrls.youtubeId, ANDROID_PROFILE) }
            }
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun unJsonRotoNoFiltraDetallesAlUsuario() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("{"))
        server.start()

        try {
            val error = assertThrows(IOException::class.java) {
                runBlocking { clientFor(server).player(TestUrls.youtubeId, ANDROID_PROFILE) }
            }
            assertTrue(error is LocalizedException)
            assertEquals(R.string.error_youtube_status, (error as LocalizedException).messageRes)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun sinFormatosDevuelveUnErrorClaro() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(playerJson(includeFormats = false)))
        server.start()

        try {
            val error = assertThrows(IOException::class.java) {
                runBlocking { clientFor(server).player(TestUrls.youtubeId, ANDROID_PROFILE) }
            }
            assertTrue(error is LocalizedException)
            assertEquals(R.string.error_youtube_no_formats, (error as LocalizedException).messageRes)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun noConsultaUnHostFueraDeLaListaBlanca() {
        val server = MockWebServer()
        server.start()

        try {
            val client = YouTubeInnertubeClient(
                apiHost = authorityFor(server),
                playerPath = YOUTUBE_PLAYER_PATH,
                allowedHosts = setOf(TestUrls.forbiddenHost),
                requireHttps = false
            )
            val error = assertThrows(IOException::class.java) {
                runBlocking { client.player(TestUrls.youtubeId, ANDROID_PROFILE) }
            }
            assertTrue(error is LocalizedException)
            assertEquals(R.string.error_host_not_allowed, (error as LocalizedException).messageRes)
            assertEquals(0, server.requestCount)
        } finally {
            server.shutdown()
        }
    }
}
