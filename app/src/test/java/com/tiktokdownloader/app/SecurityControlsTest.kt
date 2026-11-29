package com.tiktokdownloader.app

import com.tiktokdownloader.app.data.AllowedHosts
import com.tiktokdownloader.app.data.DownloadFormat
import com.tiktokdownloader.app.data.Platform
import com.tiktokdownloader.app.data.mediaFileName
import com.tiktokdownloader.app.data.postTrusted
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

class SecurityControlsTest {

    @Test
    fun laListaBlancaSoloAceptaHttpsYCoincidenciaExactaOSufijo() {
        val rules = setOf("dl.snapcdn.app", ".fbcdn.net")

        assertTrue(AllowedHosts.isAllowed("https://dl.snapcdn.app/download?token=1", rules))
        assertTrue(AllowedHosts.isAllowed("https://scontent.fbcdn.net/v/t1.jpg", rules))
        assertFalse(AllowedHosts.isAllowed("http://dl.snapcdn.app/download", rules))
        assertFalse(AllowedHosts.isAllowed("https://evil.test/x", rules))
        assertFalse(AllowedHosts.isAllowed("https://dl.snapcdn.app.evil.test/x", rules))
        assertFalse(AllowedHosts.isAllowed("dl.snapcdn.app/x", rules))
    }

    @Test
    fun postTrustedEscribeElCuerpoYleeLaRespuesta() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("{\"ok\":true}"))
        server.start()

        try {
            val response = postTrusted(
                url = server.url("/api").toString(),
                allowedHosts = setOf("127.0.0.1"),
                body = "clave=valor".toByteArray(Charsets.UTF_8),
                headers = mapOf("Content-Type" to "text/plain")
            )

            assertEquals("{\"ok\":true}", response)
            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertEquals("clave=valor", request.body.readUtf8())
            assertEquals("text/plain", request.getHeader("Content-Type"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun postTrustedNoFiltraElCuerpoEnUnaRedireccionAHostNoPermitido() {
        val allowed = MockWebServer()
        val forbidden = MockWebServer()
        val forbiddenHits = AtomicInteger()
        forbidden.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                forbiddenHits.incrementAndGet()
                return MockResponse().setBody("filtrado")
            }
        }
        allowed.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                MockResponse()
                    .setResponseCode(302)
                    .setHeader(
                        "Location",
                        allowed.url("/destino").newBuilder()
                            .host("localhost")
                            .port(forbidden.port)
                            .build()
                            .toString()
                    )
        }
        allowed.start()
        forbidden.start()

        try {
            val error = assertThrows(IOException::class.java) {
                postTrusted(
                    url = allowed.url("/inicio").toString(),
                    allowedHosts = setOf("127.0.0.1"),
                    body = "secreto".toByteArray(Charsets.UTF_8)
                )
            }
            assertTrue(error.message.orEmpty().contains("Host no permitido"))
            assertEquals(0, forbiddenHits.get())
        } finally {
            allowed.shutdown()
            forbidden.shutdown()
        }
    }

    @Test
    fun mediaFileNameIncluyePlataformaFormatoYIndice() {
        assertEquals(
            "YouTube_VIDEO_123.mp4",
            mediaFileName(Platform.YOUTUBE, DownloadFormat.VIDEO, "mp4", 123)
        )
        assertEquals(
            "Facebook_IMAGE_123_2.jpg",
            mediaFileName(Platform.FACEBOOK, DownloadFormat.IMAGE, "jpg", 123, 2)
        )
    }
}
