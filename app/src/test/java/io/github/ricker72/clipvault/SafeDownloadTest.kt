package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.AllowedHosts
import io.github.ricker72.clipvault.data.LocalizedException
import io.github.ricker72.clipvault.data.Platform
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
        // SafeDownload hace una sonda HEAD antes del GET; MockWebServer consume una respuesta por petición.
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
            assertEquals("HEAD", server.takeRequest().method)
            assertEquals("GET", server.takeRequest().method)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun acepta206() = runBlocking {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Length", "16")
        )
        server.enqueue(MockResponse().setResponseCode(206).setBody(Buffer().write(ByteArray(16))))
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
            assertEquals("HEAD", server.takeRequest().method)
            assertEquals("GET", server.takeRequest().method)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun rechazaRedireccionAHostNoPermitido() {
        val redirectServer = MockWebServer()
        // La sonda HEAD y el GET posterior deben recibir cada uno su redirección.
        repeat(2) {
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
            assertEquals("HEAD", redirectServer.takeRequest().method)
            assertEquals("GET", redirectServer.takeRequest().method)
        } finally {
            redirectServer.shutdown()
        }
    }
}
