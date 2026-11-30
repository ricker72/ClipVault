package com.tiktokdownloader.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.tiktokdownloader.app.data.AllowedHosts
import com.tiktokdownloader.app.data.MOBILE_AGENT
import com.tiktokdownloader.app.data.Platform
import com.tiktokdownloader.app.data.SignedRequestBridge
import com.tiktokdownloader.app.data.YOUTUBE_API_HOST
import com.tiktokdownloader.app.data.YOUTUBE_CONVERT_PATH
import com.tiktokdownloader.app.data.YOUTUBE_SITE_HOST
import com.tiktokdownloader.app.data.isTrustedSigningOrigin
import com.tiktokdownloader.app.data.postTrusted
import com.tiktokdownloader.app.data.sanitizeHeaderValue
import com.tiktokdownloader.app.data.trustedUrl
import com.tiktokdownloader.app.data.validatedSignedBody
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

private data class SignedPayload(val body: String, val xToken: String)

private const val JS_INTERFACE = "appSigner"

/** JS inyectado en el sitio para que sea él quien genere la firma de la petición. */
private val SIGN_SETUP_SCRIPT: String
    get() = """
(function () {
  function install() {
    var root = document.querySelector('#main');
    var vm = root && root.__vue__;
    if (!vm || typeof vm.subscribeSignedRequestBody !== 'function') return false;
    if (typeof vm.getSignedRequestBody !== 'function') return false;
    window.__appSign = function (token, url) {
      try {
        vm.subscribeSignedRequestBody({ target_url: url }).then(function (body) {
          var workerToken = '';
          try { workerToken = localStorage.getItem('whToken') || ''; } catch (e) {}
          window.$JS_INTERFACE.onSigned(token, JSON.stringify(body), workerToken, location.origin);
        })['catch'](function (error) {
          window.$JS_INTERFACE.onError(token, String((error && error.message) || error), location.origin);
        });
      } catch (error) {
        window.$JS_INTERFACE.onError(token, String((error && error.message) || error), location.origin);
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
 * Puente firmado: el WebView oculto carga el sitio y su propio JavaScript calcula
 * los campos `ts`, `_ts`, `_tsc` y `_s`. La petición a la API la hace Kotlin sobre
 * una lista blanca, sin depender del `fetch` de la página.
 */
internal class WebViewSignedRequestBridge : SignedRequestBridge {

    private var webView: WebView? = null
    private var ready = CompletableDeferred<Unit>()
    private val pending = ConcurrentHashMap<String, CompletableDeferred<SignedPayload>>()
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

    @JavascriptInterface
    fun ready(origin: String) {
        if (isTrustedSigningOrigin(origin)) ready.complete(Unit)
    }

    @JavascriptInterface
    fun onSigned(token: String, body: String, xToken: String, origin: String) {
        if (!isTrustedSigningOrigin(origin)) return
        pending[token]?.complete(SignedPayload(body, xToken))
    }

    @JavascriptInterface
    fun onError(token: String, message: String, origin: String) {
        if (!isTrustedSigningOrigin(origin)) return
        pending[token]?.completeExceptionally(IOException(message.ifBlank { "No se pudo firmar la petición" }))
    }

    override suspend fun convert(targetUrl: String): String {
        val view = webView ?: throw IOException("El puente de YouTube no está disponible")
        withTimeout(20_000) { ready.await() }

        val token = "r${counter.incrementAndGet()}"
        val deferred = CompletableDeferred<SignedPayload>()
        pending[token] = deferred

        try {
            val script = "window.__appSign(${JSONObject.quote(token)}, ${JSONObject.quote(targetUrl)})"
            withContext(Dispatchers.Main.immediate) {
                view.evaluateJavascript(script, null)
            }

            val payload = withTimeout(45_000) { deferred.await() }
            val signedBody = validatedSignedBody(payload.body, targetUrl)

            val headers = mutableMapOf(
                "Content-Type" to "application/json; charset=UTF-8",
                "Accept" to "application/json, text/plain, */*",
                "Accept-Language" to "es-419,es;q=0.9",
                "User-Agent" to MOBILE_AGENT,
                "Origin" to trustedUrl(YOUTUBE_SITE_HOST),
                "Referer" to trustedUrl(YOUTUBE_SITE_HOST, "/")
            )
            val cleanToken = sanitizeHeaderValue(payload.xToken)
            if (cleanToken.isNotBlank()) headers["x-token"] = cleanToken

            return withContext(Dispatchers.IO) {
                postTrusted(
                    url = trustedUrl(YOUTUBE_API_HOST, YOUTUBE_CONVERT_PATH),
                    allowedHosts = AllowedHosts.forPlatform(Platform.YOUTUBE),
                    body = signedBody.toByteArray(Charsets.UTF_8),
                    headers = headers
                )
            }
        } finally {
            pending.remove(token)
        }
    }
}

private class SigningWebViewClient : WebViewClient() {

    private val allowed = AllowedHosts.forPlatform(Platform.YOUTUBE)

    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest): WebResourceResponse? {
        val uri = request.url
        val host = uri.host.orEmpty()
        val path = uri.path.orEmpty()

        if (host.equals(YOUTUBE_API_HOST, ignoreCase = true) && path == YOUTUBE_CONVERT_PATH) {
            // La app firma y envía la petición desde Kotlin; se bloquea cualquier
            // petición propia de la página para no duplicar tráfico externo.
            return emptyResponse()
        }
        if (!AllowedHosts.isAllowed(uri.toString(), allowed)) return emptyResponse()
        return null
    }

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest): Boolean =
        !request.url.toString().startsWith(trustedUrl(YOUTUBE_SITE_HOST, "/"), ignoreCase = true)

    override fun onPageFinished(view: WebView?, url: String?) {
        view?.evaluateJavascript(SIGN_SETUP_SCRIPT, null)
    }

    private fun emptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
}

/** WebView de 1dp e invisible: sólo se usa para ejecutar el script de firma del sitio. */
@SuppressLint("SetJavaScriptEnabled")
@Suppress("DEPRECATION")
@Composable
internal fun YouTubeSigningHost(
    bridge: WebViewSignedRequestBridge,
    modifier: Modifier = Modifier,
    enableSigningHost: Boolean = true
) {
    if (!enableSigningHost) return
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
                webViewClient = SigningWebViewClient()
                addJavascriptInterface(bridge, JS_INTERFACE)
                loadUrl(trustedUrl(YOUTUBE_SITE_HOST, "/"))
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
