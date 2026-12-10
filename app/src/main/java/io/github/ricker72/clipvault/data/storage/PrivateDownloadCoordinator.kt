package io.github.ricker72.clipvault.data.storage

import android.content.Context
import java.net.HttpURLConnection
import java.net.URI

internal class PrivateDownloadCoordinator(context: Context) {
    private val storage = LocalMediaStorageRepository(context)

    /** Downloads directly into encrypted app-private storage; no public staging path is used. */
    fun downloadHttps(url: String, itemId: String): String {
        val parsed = requireHttpsUrl(url)
        val connection = parsed.toURL().openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = false
        return try {
            require(connection.responseCode in 200..299) { "Private download failed: ${connection.responseCode}" }
            connection.inputStream.use { input ->
                storage.save(input, itemId, SaveDestination.PRIVATE_VAULT)
            }
        } finally {
            connection.disconnect()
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
