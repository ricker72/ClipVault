package io.github.ricker72.clipvault.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URI
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/**
 * Normaliza URLs de TikTok "short" y redirect (vm.tiktok.com, vt.tiktok.com, tiktok.com/t/)
 * a URLs canónicas de video o photo-mode.
 *
 * Los enlaces compartidos desde la app de TikTok suelen ser:
 * - https://vm.tiktok.com/<code>/
 * - https://vt.tiktok.com/<code>/
 * - https://www.tiktok.com/t/<code>/
 * - https://m.tiktok.com/@user/video/<id> (ya canónico, pero pasa por aquí)
 *
 * Estas URLs sirven páginas intersticiales o de redirect. Este normalizador sigue
 * las redirecciones HTTP hasta llegar a una URL canónica:
 * - /@<user>/video/<id>
 * - /@<user>/photo/<id>
 * - /v/<id>.html (legacy)
 */
internal object TikTokUrlNormalizer {

    private const val TAG = "TikTokUrlNormalizer"

    // Hosts que pueden ser URLs short/redirect de TikTok
    private val TIKTOK_SHORT_HOSTS = setOf(
        "vm.tiktok.com",
        "vt.tiktok.com",
        "m.tiktok.com",
        "www.tiktok.com",
        "tiktok.com"
    )

    private const val MAX_REDIRECTS = 5
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    // User-Agent móvil para simular la app de TikTok y evitar bloqueos
    private const val MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    /**
     * Normaliza una URL de TikTok si es un enlace short/redirect.
     * Devuelve la URL original si no requiere normalización o si falla la resolución.
     */
    suspend fun normalize(url: String): String = withContext(Dispatchers.IO) {
        val uri = runCatching { URI(url) }.getOrNull() ?: return@withContext url
        val host = uri.host?.lowercase() ?: return@withContext url
        val path = uri.path.orEmpty()

        if (!isTikTokShortUrl(host, path)) {
            return@withContext url
        }

        Log.d(TAG, "Normalizing TikTok short URL: $url")
        val canonical = resolveRedirectsToCanonical(url)
        val result = canonical ?: url
        if (result != url) {
            Log.d(TAG, "Normalized to canonical: $result")
        } else {
            Log.d(TAG, "Normalization returned original (no canonical found or error)")
        }
        result
    }

    /** Detecta si la URL es un enlace short/redirect de TikTok. */
    private fun isTikTokShortUrl(host: String, path: String): Boolean {
        val isTikTokHost = host in TIKTOK_SHORT_HOSTS
        if (!isTikTokHost) return false

        // vm.tiktok.com y vt.tiktok.com: cualquier path no vacío es short
        val isVmOrVt = host == "vm.tiktok.com" || host == "vt.tiktok.com"
        if (isVmOrVt && path.isNotBlank()) return true

        // tiktok.com y www.tiktok.com: path /t/<code> es short
        val isTikTokCom = host == "tiktok.com" || host == "www.tiktok.com"
        if (isTikTokCom && path.startsWith("/t/")) return true

        // m.tiktok.com: solo normalizar si parece un path no canónico
        // (los canónicos /@user/video/... y /@user/photo/... se dejan pasar)
        val isM = host == "m.tiktok.com"
        if (isM && path.isNotBlank() && !path.startsWith("/@")) return true

        return false
    }

    /**
     * Sigue redirecciones HTTP usando HttpsURLConnection con followRedirects habilitado.
     * Devuelve la URL canónica final o null si no se encuentra.
     */
    private suspend fun resolveRedirectsToCanonical(startUrl: String): String? = withContext(Dispatchers.IO) {
        var current = startUrl
        var redirects = 0

        Log.d(TAG, "Starting redirect resolution for: $startUrl")

        while (redirects < MAX_REDIRECTS) {
            Log.d(TAG, "Hop $redirects: Requesting for $current")
            val connection = openConnection(current)

            val code = try {
                connection.responseCode
            } catch (e: Exception) {
                Log.w(TAG, "Request failed for $current: ${e::class.simpleName}: ${e.message}")
                connection.disconnect()
                break
            }

            Log.d(TAG, "Hop $redirects: Response code = $code")

            // Si no es redirect, verificar si la URL actual es canónica
            if (code !in REDIRECT_CODES) {
                Log.d(TAG, "Response not a redirect ($code), checking if canonical: $current")
                connection.disconnect()
                return@withContext if (isCanonicalVideoUrl(current)) current else null
            }

            // Es un redirect: obtener Location
            val location = connection.getHeaderField("Location")
            connection.disconnect()

            if (location.isNullOrBlank()) {
                Log.w(TAG, "Redirect with empty Location header at hop $redirects")
                break
            }

            // Resolver URL relativa contra la actual
            current = try {
                URI(current).resolve(location).toString()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to resolve redirect location: $location, error: ${e.message}")
                break
            }

            redirects++
            Log.d(TAG, "Redirect hop $redirects -> $current")

            // Verificar si la nueva URL es canónica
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

    private fun openConnection(urlString: String): HttpsURLConnection {
        val connection = URL(urlString).openConnection() as HttpsURLConnection
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = READ_TIMEOUT_MS
        connection.setRequestProperty("User-Agent", MOBILE_UA)
        connection.instanceFollowRedirects = true
        return connection
    }

    /** Códigos de redirección HTTP soportados. */
    private val REDIRECT_CODES = setOf(
        HttpsURLConnection.HTTP_MOVED_PERM,   // 301
        HttpsURLConnection.HTTP_MOVED_TEMP,   // 302
        HttpsURLConnection.HTTP_SEE_OTHER,    // 303
        307,                                  // 307 Temporary Redirect
        308                                   // 308 Permanent Redirect
    )

    /**
     * Detecta si una URL es canónica (apunta directo al video/photo, no a short/redirect).
     * Canónicos:
     * - /@<user>/video/<id>
     * - /@<user>/photo/<id>
     * - /v/<id>.html (legacy)
     */
    private fun isCanonicalVideoUrl(url: String): Boolean {
        return try {
            val uri = URI(url)
            val host = uri.host?.lowercase() ?: return false
            val path = uri.path.orEmpty()

            // Solo hosts de TikTok principales
            if (host !in TIKTOK_SHORT_HOSTS) return false

            // /@<user>/video/<id>
            if (path.startsWith("/@") && path.contains("/video/")) return true

            // /@<user>/photo/<id>
            if (path.startsWith("/@") && path.contains("/photo/")) return true

            // /v/<id>.html (legacy)
            if (path.startsWith("/v/") && path.endsWith(".html")) return true

            false
        } catch (_: Exception) {
            false
        }
    }
}