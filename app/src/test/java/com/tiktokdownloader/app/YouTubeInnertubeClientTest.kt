package com.tiktokdownloader.app

import com.tiktokdownloader.app.data.ANDROID_VR_PROFILE
import com.tiktokdownloader.app.data.VerificationRequiredException
import com.tiktokdownloader.app.data.YOUTUBE_PLAYER_PATH
import com.tiktokdownloader.app.data.YouTubeInnertubeClient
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
            val result = clientFor(server).player(TestUrls.youtubeId, ANDROID_VR_PROFILE)
            val request = server.takeRequest()

            assertEquals("POST", request.method)
            assertEquals(YOUTUBE_PLAYER_PATH, request.path)
            assertEquals("application/json", request.getHeader("Content-Type"))
            assertEquals("application/json", request.getHeader("Accept"))
            assertEquals(ANDROID_VR_PROFILE.userAgent, request.getHeader("User-Agent"))
            assertEquals("28", request.getHeader("X-YouTube-Client-Name"))
            assertEquals("1.65.10", request.getHeader("X-YouTube-Client-Version"))
            assertNull(request.getHeader("Origin"))
            assertNull(request.getHeader("Cookie"))
            assertNull(request.getHeader("X-Goog-Visitor-Id"))
            assertFalse(request.headers.map { it.first }.any { it.equals("key", ignoreCase = true) })

            val body = request.body.readUtf8()
            assertTrue(body.contains("\"videoId\":\"${TestUrls.youtubeId}\""))
            assertTrue(body.contains("\"clientName\":\"ANDROID_VR\""))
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
    fun loginRequeridoEsUnErrorClaroSinPantallaDeVerificacion() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(playerJson(status = "LOGIN_REQUIRED")))
        server.start()

        try {
            val error = assertThrows(IOException::class.java) {
                runBlocking { clientFor(server).player(TestUrls.youtubeId, ANDROID_VR_PROFILE) }
            }
            assertFalse(error is VerificationRequiredException)
            assertTrue(error.message.orEmpty().contains("iniciar sesión"))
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
                runBlocking { clientFor(server).player(TestUrls.youtubeId, ANDROID_VR_PROFILE) }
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
                runBlocking { clientFor(server).player(TestUrls.youtubeId, ANDROID_VR_PROFILE) }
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
                runBlocking { clientFor(server).player(TestUrls.youtubeId, ANDROID_VR_PROFILE) }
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
                runBlocking { clientFor(server).player(TestUrls.youtubeId, ANDROID_VR_PROFILE) }
            }
            assertTrue(error.message.orEmpty().contains("estado válido"))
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
                runBlocking { clientFor(server).player(TestUrls.youtubeId, ANDROID_VR_PROFILE) }
            }
            assertTrue(error.message.orEmpty().contains("formatos"))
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
                runBlocking { client.player(TestUrls.youtubeId, ANDROID_VR_PROFILE) }
            }
            assertTrue(error.message.orEmpty().contains("Host no permitido"))
            assertEquals(0, server.requestCount)
        } finally {
            server.shutdown()
        }
    }
}
