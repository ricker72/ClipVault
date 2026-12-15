package io.github.ricker72.clipvault.data.facebook

import io.github.ricker72.clipvault.data.FACEBOOK_HOSTS
import io.github.ricker72.clipvault.data.decodeObfuscated
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/**
 * Normaliza URLs de Facebook "share" y redirect (fb.watch) a URLs canónicas de video.
 *
 * Los enlaces compartidos desde la app de Facebook suelen ser:
 * - https://www.facebook.com/share/p/... (post)
 * - https://www.facebook.com/share/v/... (video)
 * - https://www.facebook.com/share/r/... (reel)
 * - https://fb.watch/... (redirect corto)
 *
 * Estas URLs sirven páginas intersticiales, no la página del reproductor.
 * Este normalizador sigue las redirecciones HTTP hasta llegar a una URL canónica:
 * - /videos/...
 * - /reel/...
 * - /watch/?v=...
 * - /stories/...
 */
internal object FacebookUrlNormalizer {

    private val SHARE_PATH_PREFIXES = listOf("/share/p/", "/share/v/", "/share/r/")
    private const val MAX_REDIRECTS = 5
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    // User-Agent de escritorio para obtener la página completa con URLs HD
    private const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36"

    // fb.watch host
    private val FB_WATCH_HOST = decodeObfuscated("ZmIud2F0Y2g=")

    /**
     * Normaliza una URL de Facebook si es un enlace share/redirect.
     * Devuelve la URL original si no requiere normalización o si falla la resolución.
     * Nunca lanza excepciones.
     */
    suspend fun normalize(url: String): String = withContext(Dispatchers.IO) {
        val uri = runCatching { URI(url) }.getOrNull() ?: return@withContext url
        val host = uri.host?.lowercase() ?: return@withContext url
        val path = uri.path.orEmpty()

        if (!isFacebookShareUrl(host, path)) {
            return@withContext url
        }

        resolveRedirectsToCanonical(url) ?: url
    }

    /** Detecta si la URL es un enlace share de Facebook o fb.watch. */
    private fun isFacebookShareUrl(host: String, path: String): Boolean {
        val isFacebookHost = host in FACEBOOK_HOSTS || host == FB_WATCH_HOST
        val isSharePath = SHARE_PATH_PREFIXES.any { path.startsWith(it) }
        val isFbWatch = host == FB_WATCH_HOST && path.isNotBlank()
        return isFacebookHost && (isSharePath || isFbWatch)
    }

    /**
     * Sigue redirecciones HTTP manualmente hasta encontrar una URL canónica de video.
     * Usa HEAD primero; si falla con 405/403, reintenta con GET.
     * Nunca lanza excepciones; devuelve null en caso de error.
     */
    private suspend fun resolveRedirectsToCanonical(startUrl: String): String? = withContext(Dispatchers.IO) {
        var current = startUrl
        var redirects = 0

        while (redirects < MAX_REDIRECTS) {
            val connection = openConnection(current)
            connection.requestMethod = "HEAD"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.setRequestProperty("User-Agent", DESKTOP_UA)
            connection.instanceFollowRedirects = false

            val code = try {
                connection.responseCode
            } catch (e: Exception) {
                connection.disconnect()
                break
            }

            // Si HEAD no permitido, reintentar con GET
            if (code == HttpURLConnection.HTTP_BAD_METHOD || code == HttpURLConnection.HTTP_FORBIDDEN) {
                connection.disconnect()
                val getConn = openConnection(current)
                getConn.requestMethod = "GET"
                getConn.connectTimeout = CONNECT_TIMEOUT_MS
                getConn.readTimeout = READ_TIMEOUT_MS
                getConn.setRequestProperty("User-Agent", DESKTOP_UA)
                getConn.instanceFollowRedirects = false
                val getCode = try {
                    getConn.responseCode
                } catch (e: Exception) {
                    getConn.disconnect()
                    break
                }
                if (getCode !in REDIRECT_CODES) {
                    getConn.disconnect()
                    break
                }
                val location = getConn.getHeaderField("Location")
                getConn.disconnect()
                if (location.isNullOrBlank()) break
                current = URI(current).resolve(location).toString()
                redirects++
                if (isCanonicalVideoUrl(current)) return@withContext current
                continue
            }

            if (code !in REDIRECT_CODES) {
                connection.disconnect()
                break
            }

            val location = connection.getHeaderField("Location")
            connection.disconnect()
            if (location.isNullOrBlank()) break

            current = URI(current).resolve(location).toString()
            redirects++

            if (isCanonicalVideoUrl(current)) {
                return@withContext current
            }
        }

        return@withContext if (isCanonicalVideoUrl(current)) current else null
    }

    private fun openConnection(urlString: String): HttpURLConnection {
        return URL(urlString).openConnection() as HttpURLConnection
    }

    /** Códigos de redirección HTTP soportados. */
    private val REDIRECT_CODES = setOf(
        HttpURLConnection.HTTP_MOVED_PERM,   // 301
        HttpURLConnection.HTTP_MOVED_TEMP,   // 302
        HttpURLConnection.HTTP_SEE_OTHER,    // 303
        307,                                 // 307 Temporary Redirect
        308                                  // 308 Permanent Redirect
    )

    /**
     * Detecta si una URL es canónica (apunta directo al video, no a share/redirect).
     * Canónicos: /videos/..., /reel/..., /watch/?v=..., /stories/...
     */
    private fun isCanonicalVideoUrl(url: String): Boolean {
        return try {
            val uri = URI(url)
            val host = uri.host?.lowercase() ?: return false
            val path = uri.path.orEmpty()
            val query = uri.query.orEmpty()

            if (host !in FACEBOOK_HOSTS) return false

            // /videos/<id>/
            if (path.startsWith("/videos/")) return true

            // /reel/<id>/
            if (path.startsWith("/reel/")) return true

            // /watch/?v=<id>
            if (path.startsWith("/watch/") && query.contains("v=")) return true

            // /stories/<id>/
            if (path.startsWith("/stories/")) return true

            false
        } catch (_: Exception) {
            false
        }
    }
}