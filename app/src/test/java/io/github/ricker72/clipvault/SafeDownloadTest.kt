package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.LocalizedException
import io.github.ricker72.clipvault.data.SafeDownload
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

class SafeDownloadTest {

    @Test
    fun descarga200YReportaBytes() = runBlocking {
        val server = MockWebServer()
        // SafeDownload sondea con GET + Range y después descarga; MockWebServer
        // consume una respuesta por petición.
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Length", "4")
        )
        server.enqueue(MockResponse().setBody("hola"))
        server.start()
        try {
            val file = File.createTempFile("safe", ".bin")
            file.deleteOnExit()
            val bytes = SafeDownload.download(
                url = server.url("/file.mp4").toString(),
                allowedHosts = setOf(server.hostName),
                destination = file,
                requireHttps = false
            )
            assertEquals(4L, bytes)
            assertEquals("hola", file.readText())
            val probe = server.takeRequest()
            assertEquals("GET", probe.method)
            assertEquals("bytes=0-0", probe.getHeader("Range"))
            val download = server.takeRequest()
            assertEquals("GET", download.method)
            // El servidor no declaró soporte de rangos: la descarga va sin Range.
            assertEquals(null, download.getHeader("Range"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun acepta206() = runBlocking {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .setHeader("Content-Range", "bytes 0-0/16")
                .setHeader("Content-Length", "1")
                .setBody("x")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .setHeader("Content-Range", "bytes 0-15/16")
                .setBody(Buffer().write(ByteArray(16)))
        )
        server.start()
        try {
            val file = File.createTempFile("partial", ".bin")
            file.deleteOnExit()
            val bytes = SafeDownload.download(
                url = server.url("/part.mp4").toString(),
                allowedHosts = setOf(server.hostName),
                destination = file,
                requireHttps = false
            )
            assertEquals(16L, bytes)
            assertEquals(16L, file.length())
            assertEquals("GET", server.takeRequest().method)
            assertEquals("GET", server.takeRequest().method)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun laDescargaUsaRangeCuandoElServidorLoSoporta() = runBlocking {
        // YouTube devuelve 403 en las pistas adaptativas si el GET no lleva Range.
        val server = MockWebServer()
        val total = 100_000L
        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .setHeader("Content-Range", "bytes 0-0/$total")
                .setHeader("Content-Length", "1")
                .setBody("x")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .setHeader("Content-Range", "bytes 0-${total - 1}/$total")
                .setBody(Buffer().write(ByteArray(total.toInt())))
        )
        server.start()
        try {
            val file = File.createTempFile("range", ".bin")
            file.deleteOnExit()
            val bytes = SafeDownload.download(
                url = server.url("/adaptive.mp4").toString(),
                allowedHosts = setOf(server.hostName),
                destination = file,
                requireHttps = false
            )
            assertEquals(total, bytes)
            val probe = server.takeRequest()
            assertEquals("bytes=0-0", probe.getHeader("Range"))
            val download = server.takeRequest()
            assertEquals("bytes=0-", download.getHeader("Range"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun rechazaRedireccionAHostNoPermitido() {
        val redirectServer = MockWebServer()
        // Sonda con Range, respaldo HEAD y descarga: cada una recibe su redirección.
        repeat(3) {
            redirectServer.enqueue(
                MockResponse().setResponseCode(302).setHeader("Location", "http://evil.test/evil.bin")
            )
        }
        redirectServer.start()
        try {
            val file = File.createTempFile("redir", ".bin")
            file.deleteOnExit()
            val error = try {
                runBlocking {
                    SafeDownload.download(
                        url = redirectServer.url("/r").toString(),
                        allowedHosts = setOf(redirectServer.hostName),
                        destination = file,
                        requireHttps = false
                    )
                }
                null
            } catch (e: IOException) {
                e
            }
            assertTrue("msg=${error?.message}", error is IOException)
            assertTrue(error is LocalizedException)
            assertEquals(R.string.error_host_not_allowed, (error as LocalizedException).messageRes)
            assertTrue(!file.exists() || file.length() == 0L)
            assertEquals("GET", redirectServer.takeRequest().method)
            assertEquals("HEAD", redirectServer.takeRequest().method)
            assertEquals("GET", redirectServer.takeRequest().method)
        } finally {
            redirectServer.shutdown()
        }
    }
}
