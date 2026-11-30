package com.tiktokdownloader.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.tiktokdownloader.app.data.AllowedHosts
import com.tiktokdownloader.app.data.MOBILE_AGENT
import com.tiktokdownloader.app.data.SignedRequestBridge
import com.tiktokdownloader.app.data.YOUTUBE_DOWNLOAD_PATH
import com.tiktokdownloader.app.data.YOUTUBE_RESOLVE_PATH
import com.tiktokdownloader.app.data.YOUTUBE_SITE_HOST
import com.tiktokdownloader.app.data.YOUTUBE_STATUS_PATH
import com.tiktokdownloader.app.data.YOUTUBE_TRACK_PATH
import com.tiktokdownloader.app.data.YouTubeSession
import com.tiktokdownloader.app.data.isTrustedDownloadPath
import com.tiktokdownloader.app.data.isTrustedSigningOrigin
import com.tiktokdownloader.app.data.isVerificationError
import com.tiktokdownloader.app.data.trustedUrl
import com.tiktokdownloader.app.data.validatedSessionToken
import com.tiktokdownloader.app.data.VerificationRequiredException
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val JS_INTERFACE = "appSession"

/** JS del propio sitio: sólo lee el token del formulario, no interactúa con el challenge. */
private val SESSION_SETUP_SCRIPT: String
    get() = """
(function () {
  function install() {
    var form = document.querySelector('#dl-form') || document.querySelector('form[data-token]');
    if (!form) return false;
    window.__appSession = function (id) {
      try {
        window.$JS_INTERFACE.onSession(
          id,
          form.getAttribute('data-token') || '',
          location.origin,
          location.pathname,
          navigator.userAgent
        );
      } catch (error) {
        window.$JS_INTERFACE.onError(id, String((error && error.message) || error), location.origin);
      }
    };
    window.$JS_INTERFACE.ready(location.origin);
    return true;
  }
  var attempts = 0;
  var timer = setInterval(function () {
    if (install() || ++attempts > 150) clearInterval(timer);
  }, 100);
})();
""".trimIndent()

/**
 * El WebView oculto carga el sitio de confianza y su JavaScript entrega el token
 * del formulario. Las peticiones a la API las hace Kotlin sobre una lista blanca.
 */
internal class WebViewSignedRequestBridge : SignedRequestBridge {

    private var webView: WebView? = null
    private var ready = CompletableDeferred<Unit>()
    private val pending = ConcurrentHashMap<String, CompletableDeferred<YouTubeSession>>()
    private val counter = AtomicInteger()

    fun attach(view: WebView) {
        webView = view
    }

    fun detach() {
        webView = null
        ready = CompletableDeferred()
        pending.values.forEach { it.cancel(CancellationException("WebView liberada")) }
        pending.clear()
    }

    /**
     * Tras una verificación visible, recarga la página del sitio en el WebView
     * oculto para que vuelva a entregar el token del formulario. No inyecta ni
     * automatiza nada: sólo repite la carga que ya hacía el host.
     */
    fun reloadForVerification() {
        ready = CompletableDeferred()
        pending.values.forEach { it.cancel(CancellationException("Sesión reiniciada")) }
        pending.clear()
        webView?.let { view -> view.post { view.reload() } }
    }

    @JavascriptInterface
    fun ready(origin: String) {
        if (isTrustedSigningOrigin(origin)) ready.complete(Unit)
    }

    @JavascriptInterface
    fun onSession(id: String, token: String, origin: String, path: String, userAgent: String) {
        if (!isTrustedSigningOrigin(origin) || !isTrustedDownloadPath(path)) return
        val deferred = pending[id] ?: return
        val result = runCatching {
            YouTubeSession(
                token = validatedSessionToken(token),
                cookies = CookieManager.getInstance()
                    .getCookie(trustedUrl(YOUTUBE_SITE_HOST, "/"))
                    ?.takeIf { it.isNotBlank() },
                userAgent = userAgent
            )
        }
        result.fold(deferred::complete, deferred::completeExceptionally)
    }

    @JavascriptInterface
    fun onError(token: String, message: String, origin: String) {
        if (!isTrustedSigningOrigin(origin)) return
        pending[token]?.completeExceptionally(
            IOException(message.ifBlank { "No se pudo leer la sesión del sitio" })
        )
    }

    override suspend fun session(): YouTubeSession {
        val view = webView ?: throw IOException("El puente de YouTube no está disponible")
        val available = runCatching { withTimeout(20_000) { ready.await() } }
        if (available.isFailure) throw VerificationRequiredException()

        val id = "s${counter.incrementAndGet()}"
        val deferred = CompletableDeferred<YouTubeSession>()
        pending[id] = deferred

        try {
            val script = "window.__appSession && window.__appSession(${JSONObject.quote(id)})"
            withContext(Dispatchers.Main.immediate) {
                view.evaluateJavascript(script, null)
            }
            val result = runCatching { withTimeout(25_000) { deferred.await() } }
            if (result.isFailure) {
                val cause = result.exceptionOrNull()
                if (cause is IOException && isVerificationError(cause.message.orEmpty())) {
                    throw VerificationRequiredException()
                }
                throw VerificationRequiredException()
            }
            return result.getOrThrow()
        } finally {
            pending.remove(id)
        }
    }
}

private fun webViewAllowed(uri: Uri, allowed: Set<String>): Boolean {
    val host = uri.host.orEmpty()
    return uri.scheme?.equals("https", ignoreCase = true) == true &&
        host.isNotBlank() && AllowedHosts.hostMatches(host, allowed)
}

private fun emptyResponse(): WebResourceResponse =
    WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))

/** WebView oculto: únicamente lee la sesión del formulario del sitio de confianza. */
private class SessionWebViewClient : WebViewClient() {

    private val allowed = AllowedHosts.forYouTubeWebView()

    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest): WebResourceResponse? {
        val uri = request.url
        val host = uri.host.orEmpty()
        val path = uri.path.orEmpty()
        if (host.equals(YOUTUBE_SITE_HOST, ignoreCase = true) &&
            (path == YOUTUBE_STATUS_PATH || path == YOUTUBE_RESOLVE_PATH || path == YOUTUBE_TRACK_PATH)
        ) {
            return emptyResponse()
        }
        if (host.isBlank() || webViewAllowed(uri, allowed)) return null
        return emptyResponse()
    }

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest): Boolean =
        !webViewAllowed(request.url, allowed)

    override fun onPageFinished(view: WebView?, url: String?) {
        view?.evaluateJavascript(SESSION_SETUP_SCRIPT, null)
    }
}

/**
 * WebView visible para la verificación del sitio. No inyecta scripts, no pulsa
 * nada y no intenta evadir nada: la persona completa el challenge por sí misma.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun YouTubeVerificationWebView(modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier.fillMaxWidth().height(420.dp),
        factory = { context: Context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.javaScriptCanOpenWindowsAutomatically = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.saveFormData = false
                settings.mediaPlaybackRequiresUserGesture = true
                settings.userAgentString = WebSettings.getDefaultUserAgent(context)
                webViewClient = VerificationWebViewClient()
                loadUrl(trustedUrl(YOUTUBE_SITE_HOST, YOUTUBE_DOWNLOAD_PATH))
            }
        }
    )
}

private class VerificationWebViewClient : WebViewClient() {

    private val allowed = AllowedHosts.forYouTubeWebView()

    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest): WebResourceResponse? {
        val host = request.url.host.orEmpty()
        if (host.isBlank() || webViewAllowed(request.url, allowed)) return null
        return emptyResponse()
    }

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest): Boolean =
        !webViewAllowed(request.url, allowed)
}

@SuppressLint("SetJavaScriptEnabled")
@Suppress("DEPRECATION")
@Composable
internal fun YouTubeSessionHost(
    bridge: WebViewSignedRequestBridge,
    modifier: Modifier = Modifier,
    enableSessionHost: Boolean = true
) {
    if (!enableSessionHost) return
    val webViewRef = remember { arrayOfNulls<WebView>(1) }
    AndroidView(
        modifier = modifier.size(1.dp),
        factory = { context: Context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.saveFormData = false
                settings.mediaPlaybackRequiresUserGesture = true
                settings.userAgentString = MOBILE_AGENT
                webViewClient = SessionWebViewClient()
                addJavascriptInterface(bridge, JS_INTERFACE)
                loadUrl(trustedUrl(YOUTUBE_SITE_HOST, YOUTUBE_DOWNLOAD_PATH))
            }.also { webViewRef[0] = it }
        },
        update = { webView ->
            webViewRef[0] = webView
            bridge.attach(webView)
        }
    )
    DisposableEffect(bridge) {
        onDispose {
            bridge.detach()
            webViewRef[0]?.let { view ->
                view.clearCache(true)
                CookieManager.getInstance().removeAllCookies(null)
                WebStorage.getInstance().deleteAllData()
                view.destroy()
            }
            webViewRef[0] = null
        }
    }
}
