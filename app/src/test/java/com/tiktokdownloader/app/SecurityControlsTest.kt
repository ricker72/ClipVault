package com.tiktokdownloader.app

import com.tiktokdownloader.app.data.AllowedHosts
import com.tiktokdownloader.app.data.DownloadFormat
import com.tiktokdownloader.app.data.HTTP_PREFIX
import com.tiktokdownloader.app.data.HTTPS_PREFIX
import com.tiktokdownloader.app.data.Platform
import com.tiktokdownloader.app.data.YOUTUBE_CHALLENGE_APEX_HOST
import com.tiktokdownloader.app.data.YOUTUBE_DOWNLOAD_PATH
import com.tiktokdownloader.app.data.YOUTUBE_SITE_HOST
import com.tiktokdownloader.app.data.decodeObfuscated
import com.tiktokdownloader.app.data.mediaFileName
import com.tiktokdownloader.app.data.openTrustedConnection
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
    fun elWebViewDeYouTubeAdmiteElChallengeSinAbrirLaApi() {
        val webViewRules = AllowedHosts.forYouTubeWebView()
        val apiRules = AllowedHosts.forPlatform(Platform.YOUTUBE)
        val apex = "$HTTPS_PREFIX$YOUTUBE_CHALLENGE_APEX_HOST/recurso"
        val subdomain = "${HTTPS_PREFIX}hagen.$YOUTUBE_CHALLENGE_APEX_HOST/recurso"
        val otroDominio = "$HTTPS_PREFIX${decodeObfuscated("b3Ryby5jbG91ZGZsYXJlLmNvbQ==")}/x"

        assertTrue(
            AllowedHosts.isAllowed(
                "$HTTPS_PREFIX$YOUTUBE_SITE_HOST$YOUTUBE_DOWNLOAD_PATH",
                webViewRules
            )
        )
        assertTrue(AllowedHosts.isAllowed(apex, webViewRules))
        assertTrue(AllowedHosts.isAllowed(subdomain, webViewRules))
        assertFalse(AllowedHosts.isAllowed(otroDominio, webViewRules))

        assertFalse(AllowedHosts.isAllowed(apex, apiRules))
        assertFalse(AllowedHosts.isAllowed(subdomain, apiRules))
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
            assertTrue(error.message.orEmpty().contains("Esquema no permitido"))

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
            assertTrue(error.message.orEmpty().contains("Demasiadas redirecciones"))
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
