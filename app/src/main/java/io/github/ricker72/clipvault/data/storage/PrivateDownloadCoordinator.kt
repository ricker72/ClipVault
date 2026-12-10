package io.github.ricker72.clipvault.data.storage

import android.content.Context
import io.github.ricker72.clipvault.data.MAX_DOWNLOAD_BYTES
import io.github.ricker72.clipvault.data.SafeDownload
import io.github.ricker72.clipvault.data.mediaRequestHeaders
import io.github.ricker72.clipvault.data.openTrustedDownload
import io.github.ricker72.clipvault.media.DashMuxer
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URI

internal class PrivateDownloadCoordinator(private val context: Context) {
    private val storage = LocalMediaStorageRepository(context)

    /** Downloads directly into encrypted app-private storage; no public staging path is used. */
    fun downloadHttps(url: String, itemId: String, allowedHosts: Set<String>): String {
        requireHttpsUrl(url)
        val connection = openTrustedDownload(
            url = url,
            allowedHosts = allowedHosts,
            headers = mediaRequestHeaders(url),
            requireHttps = true,
            operation = "descarga privada"
        )
        return try {
            val declared = connection.contentLengthLong
            if (declared > MAX_DOWNLOAD_BYTES) {
                throw IOException("Archivo demasiado grande")
            }
            LimitedInputStream(connection.inputStream, MAX_DOWNLOAD_BYTES).use { input ->
                storage.save(input, itemId, SaveDestination.PRIVATE_VAULT)
            }
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Downloads separate video+audio streams to app-private temp files, muxes them,
     * then encrypts the muxed MP4 into the private vault. Temp plaintext is kept
     * only inside app-private cache and removed in finally.
     */
    suspend fun downloadMuxedToVault(
        videoUrl: String,
        audioUrl: String,
        itemId: String,
        allowedHosts: Set<String>
    ): String {
        requireHttpsUrl(videoUrl)
        requireHttpsUrl(audioUrl)
        val workDir = File(context.cacheDir, "vault-mux/" + itemId).apply {
            if (!exists() && !mkdirs()) throw IOException("No se pudo crear directorio temporal")
        }
        val videoFile = File(workDir, "video.mp4")
        val audioFile = File(workDir, "audio.m4a")
        val outputFile = File(workDir, "output.mp4")
        return try {
            SafeDownload.download(videoUrl, allowedHosts, videoFile, requireHttps = true)
            SafeDownload.download(audioUrl, allowedHosts, audioFile, requireHttps = true)
            DashMuxer.mux(videoFile, audioFile, outputFile).getOrThrow()
            if (outputFile.length() > MAX_DOWNLOAD_BYTES) {
                throw IOException("Archivo demasiado grande")
            }
            outputFile.inputStream().use { input ->
                storage.save(input, itemId, SaveDestination.PRIVATE_VAULT)
            }
        } finally {
            runCatching { workDir.deleteRecursively() }
        }
    }

    internal companion object {
        fun requireHttpsUrl(url: String): URI {
            val parsed = URI(url)
            require(parsed.scheme.equals("https", ignoreCase = true)) { "Private downloads require HTTPS" }
            return parsed
        }
    }
}

private class LimitedInputStream(
    private val delegate: InputStream,
    private val maxBytes: Long
) : InputStream() {
    private var total: Long = 0L

    override fun read(): Int {
        val value = delegate.read()
        if (value >= 0) {
            total += 1
            ensureLimit()
        }
        return value
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val count = delegate.read(buffer, offset, length)
        if (count > 0) {
            total += count.toLong()
            ensureLimit()
        }
        return count
    }

    override fun close() {
        delegate.close()
    }

    private fun ensureLimit() {
        if (total > maxBytes) {
            throw IOException("Archivo demasiado grande")
        }
    }
}
