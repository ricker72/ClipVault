package io.github.ricker72.clipvault.data

import android.util.Log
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
 */
internal object FacebookUrlNormalizer {

    private const val TAG = "FacebookUrlNormalizer"

    private val SHARE_PATH_PREFIXES = listOf("/share/p/", "/share/v/", "/share/r/")
    private const val MAX_REDIRECTS = 5
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    // User-Agent de escritorio para obtener la página completa con URLs HD
    private const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36"

    // Conjunto de hosts de Facebook (decodificados desde Platform.kt)
    private val FACEBOOK_HOSTS: Set<String> by lazy {
        setOf(
            decodeObfuscated("ZmFjZWJvb2suY29t"),
            decodeObfuscated("d3d3LmZhY2Vib29rLmNvbQ=="),
            decodeObfuscated("bS5mYWNlYm9vay5jb20="),
            decodeObfuscated("d2ViLmZhY2Vib29rLmNvbQ=="),
            decodeObfuscated("bWJhc2ljLmZhY2Vib29rLmNvbQ=="),
            decodeObfuscated("ZmIud2F0Y2g=")
        )
    }

    private val FB_WATCH_HOST = decodeObfuscated("ZmIud2F0Y2g=")

    /**
     * Normaliza una URL de Facebook si es un enlace share/redirect.
     * Devuelve la URL original si no requiere normalización o si falla la resolución.
     */
    suspend fun normalize(url: String): String = withContext(Dispatchers.IO) {
        val uri = runCatching { URI(url) }.getOrNull() ?: return@withContext url
        val host = uri.host?.lowercase() ?: return@withContext url
        val path = uri.path.orEmpty()

        if (!isFacebookShareUrl(host, path)) {
            Log.d(TAG, "URL not a Facebook share/redirect URL, returning original: $url")
            return@withContext url
        }

        Log.d(TAG, "Normalizing Facebook share URL: $url")
        val canonical = resolveRedirectsToCanonical(url)
        val result = canonical ?: url
        if (result != url) {
            Log.d(TAG, "Normalized to canonical: $result")
        } else {
            Log.w(TAG, "Normalization returned original (no canonical found or error): $url")
        }
        result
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
     */
    private suspend fun resolveRedirectsToCanonical(startUrl: String): String? = withContext(Dispatchers.IO) {
        var current = startUrl
        var redirects = 0

        Log.d(TAG, "Starting redirect resolution for: $startUrl")

        while (redirects < MAX_REDIRECTS) {
            Log.d(TAG, "Hop $redirects: Requesting HEAD for $current")
            val connection = openConnection(current)
            connection.requestMethod = "HEAD"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.setRequestProperty("User-Agent", DESKTOP_UA)
            connection.instanceFollowRedirects = false

            val code = try {
                connection.responseCode
            } catch (e: Exception) {
                Log.w(TAG, "HEAD request failed for $current: ${e::class.simpleName}: ${e.message}")
                connection.disconnect()
                break
            }

            Log.d(TAG, "Hop $redirects: HEAD response code = $code")

            // Si HEAD no permitido (405, 403) o bad request (400), reintentar con GET
            // Facebook a veces devuelve 400 en HEAD para URLs de share
            if (code == HttpURLConnection.HTTP_BAD_METHOD || code == HttpURLConnection.HTTP_FORBIDDEN || code == HttpURLConnection.HTTP_BAD_REQUEST) {
                Log.d(TAG, "HEAD not allowed ($code), retrying with GET for $current")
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
                    Log.w(TAG, "GET request failed for $current: ${e::class.simpleName}: ${e.message}")
                    getConn.disconnect()
                    break
                }
                Log.d(TAG, "Hop $redirects: GET response code = $getCode")
                if (getCode !in REDIRECT_CODES) {
                    Log.d(TAG, "GET response not a redirect ($getCode), stopping at: $current")
                    getConn.disconnect()
                    break
                }
                val location = getConn.getHeaderField("Location")
                getConn.disconnect()
                if (location.isNullOrBlank()) {
                    Log.w(TAG, "Redirect with empty Location header at hop $redirects")
                    break
                }
                current = URI(current).resolve(location).toString()
                redirects++
                Log.d(TAG, "Redirect hop $redirects -> $current")
                if (isCanonicalVideoUrl(current)) {
                    Log.d(TAG, "Found canonical URL at hop $redirects: $current")
                    return@withContext current
                }
                continue
            }

            if (code !in REDIRECT_CODES) {
                Log.d(TAG, "Response not a redirect ($code), stopping at: $current")
                connection.disconnect()
                break
            }

            val location = connection.getHeaderField("Location")
            connection.disconnect()
            if (location.isNullOrBlank()) {
                Log.w(TAG, "Redirect with empty Location header at hop $redirects")
                break
            }

            current = URI(current).resolve(location).toString()
            redirects++
            Log.d(TAG, "Redirect hop $redirects -> $current")

            if (isCanonicalVideoUrl(current)) {
                Log.d(TAG, "Found canonical URL at hop $redirects: $current")
                return@withContext current
            }
        }

        val finalResult = if (isCanonicalVideoUrl(current)) current else null
        if (finalResult != null) {
            Log.d(TAG, "Returning canonical URL after loop: $finalResult")
        } else {
            Log.w(TAG, "Max redirects ($MAX_REDIRECTS) reached or no canonical URL found. Final URL: $current")
        }
        return@withContext finalResult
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