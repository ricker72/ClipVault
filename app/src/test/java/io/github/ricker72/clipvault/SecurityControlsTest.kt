package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.AllowedHosts
import io.github.ricker72.clipvault.data.DownloadFormat
import io.github.ricker72.clipvault.data.HTTP_PREFIX
import io.github.ricker72.clipvault.data.HTTPS_PREFIX
import io.github.ricker72.clipvault.data.LocalizedException
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.YOUTUBE_API_HOST
import io.github.ricker72.clipvault.data.decodeObfuscated
import io.github.ricker72.clipvault.data.mediaFileName
import io.github.ricker72.clipvault.data.openTrustedConnection
import io.github.ricker72.clipvault.data.postTrusted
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
    fun laListaBlancaSoloAceptaHttpsCoincidenciaExactaOSufijoYSinCredenciales() {
        val rules = setOf(TestUrls.snapHost, ".${TestUrls.fbCdnHost}")

        assertTrue(AllowedHosts.isAllowed(TestUrls.snap("download?token=1"), rules))
        assertTrue(AllowedHosts.isAllowed(TestUrls.fbImage("v/t1.jpg"), rules))
        assertFalse(
            AllowedHosts.isAllowed(
                TestUrls.snap("download").replace(HTTPS_PREFIX, HTTP_PREFIX),
                rules
            )
        )
        assertFalse(AllowedHosts.isAllowed(TestUrls.forbidden("x"), rules))
        assertFalse(AllowedHosts.isAllowed("$HTTPS_PREFIX${TestUrls.snapHost}.${TestUrls.forbiddenHost}/y", rules))
        assertFalse(AllowedHosts.isAllowed("${TestUrls.snapHost}/x", rules))
        assertFalse(
            AllowedHosts.isAllowed(
                TestUrls.snap("x").replace(HTTPS_PREFIX, HTTPS_PREFIX + "user:pass@"),
                rules
            )
        )
    }

    @Test
    fun laListaDeYouTubeSoloAceptaElReproductorYGoogleVideo() {
        val apiRules = AllowedHosts.forPlatform(Platform.YOUTUBE)
        val challengeApex = decodeObfuscated("Y2hhbGxlbmdlcy5jbG91ZGZsYXJlLmNvbQ==")

        assertTrue(AllowedHosts.isAllowed("$HTTPS_PREFIX$YOUTUBE_API_HOST/x", apiRules))
        assertTrue(AllowedHosts.isAllowed(TestUrls.googleVideo("video.mp4"), apiRules))
        assertFalse(AllowedHosts.isAllowed("$HTTPS_PREFIX$challengeApex/x", apiRules))
        assertFalse(AllowedHosts.isAllowed("${HTTPS_PREFIX}hagen.$challengeApex/x", apiRules))
        assertFalse(AllowedHosts.isAllowed(TestUrls.forbidden("video.mp4"), apiRules))
        assertFalse(
            AllowedHosts.isAllowed(TestUrls.googleVideoSpoofed("v.mp4"), apiRules)
        )
    }

    @Test
    fun openTrustedConnectionExigeHttpsSalvoEnTestsLocales() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("local"))
        server.start()

        try {
            val url = server.url("/api").toString()
            val error = assertThrows(IOException::class.java) {
                openTrustedConnection(url, allowHost = { true })
            }
            assertTrue(error is LocalizedException)
            assertEquals(R.string.error_scheme_not_allowed, (error as LocalizedException).messageRes)

            val connection = openTrustedConnection(
                url,
                allowHost = { true },
                requireHttps = false
            )
            try {
                assertEquals("local", connection.inputStream.bufferedReader().readText())
            } finally {
                connection.disconnect()
            }
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun postTrustedEscribeElCuerpoYleeLaRespuesta() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("{\"ok\":true}"))
        server.start()

        try {
            val response = postTrusted(
                url = server.url("/api").toString(),
                allowedHosts = setOf(server.url("/").host),
                body = "clave=valor".toByteArray(Charsets.UTF_8),
                headers = mapOf("Content-Type" to "text/plain"),
                requireHttps = false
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
                    .setHeader("Location", forbidden.url("/destino").toString())
        }
        allowed.start()
        forbidden.start()

        try {
            val error = assertThrows(IOException::class.java) {
                postTrusted(
                    url = allowed.url("/inicio").toString(),
                    allowedHosts = setOf(allowed.url("/").host),
                    body = "secreto".toByteArray(Charsets.UTF_8),
                    requireHttps = false
                )
            }
            assertTrue(error is LocalizedException)
            assertEquals(R.string.error_too_many_redirects, (error as LocalizedException).messageRes)
            assertEquals(0, forbiddenHits.get())
        } finally {
            allowed.shutdown()
            forbidden.shutdown()
        }
    }

    @Test
    fun postTrustedNoReenviaElCuerpoNiSiquieraAUnHostPermitido() {
        val first = MockWebServer()
        val second = MockWebServer()
        val secondHits = AtomicInteger()
        second.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                secondHits.incrementAndGet()
                return MockResponse().setBody("cuerpo reenviado")
            }
        }
        first.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                MockResponse()
                    .setResponseCode(307)
                    .setHeader("Location", second.url("/destino").toString())
        }
        first.start()
        second.start()

        try {
            val allowed = setOf(first.url("/").host, second.url("/").host)
            assertThrows(IOException::class.java) {
                postTrusted(
                    url = first.url("/inicio").toString(),
                    allowedHosts = allowed,
                    body = "secreto".toByteArray(Charsets.UTF_8),
                    requireHttps = false
                )
            }
            assertEquals(0, secondHits.get())
        } finally {
            first.shutdown()
            second.shutdown()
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
