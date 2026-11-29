package com.tiktokdownloader.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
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
import com.tiktokdownloader.app.data.extractUrl
import com.tiktokdownloader.app.data.postTrusted
import com.tiktokdownloader.app.data.trustedUrl
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.URI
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
          window.$JS_INTERFACE.onSigned(token, JSON.stringify(body), workerToken);
        })['catch'](function (error) {
          window.$JS_INTERFACE.onError(token, String((error && error.message) || error));
        });
      } catch (error) {
        window.$JS_INTERFACE.onError(token, String((error && error.message) || error));
      }
    };
    window.$JS_INTERFACE.ready();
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
    fun ready() {
        ready.complete(Unit)
    }

    @JavascriptInterface
    fun onSigned(token: String, body: String, xToken: String) {
        pending[token]?.complete(SignedPayload(body, xToken))
    }

    @JavascriptInterface
    fun onError(token: String, message: String) {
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
            if (payload.xToken.isNotBlank()) headers["x-token"] = payload.xToken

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

/**
 * El sitio es de terceros: una firma aceptada debe corresponder al enlace que el
 * usuario pidió y contener todos los campos que el servicio espera. Así un script
 * inyectado no puede convertir la llamada en un envío arbitrario a la API.
 */
private fun validatedSignedBody(body: String, targetUrl: String): String {
    val json = runCatching { JSONObject(body) }.getOrNull()
        ?: throw IOException("El sitio no devolvió una petición firmada. Inténtalo de nuevo.")
    val signedTarget = Platform.YOUTUBE.extractUrl(json.optString("target_url").orEmpty())
        ?: throw IOException("La firma no corresponde a un enlace de YouTube")
    val expectedHost = runCatching { URI(targetUrl).host }.getOrNull()
    val signedHost = runCatching { URI(signedTarget).host }.getOrNull()
    if (expectedHost == null || !expectedHost.equals(signedHost, ignoreCase = true)) {
        throw IOException("La firma no corresponde al enlace solicitado")
    }
    val required = listOf("ts", "_ts", "_tsc", "_s")
    if (required.any { json.optString(it).isBlank() }) {
        throw IOException("La firma de YouTube está incompleta. Inténtalo de nuevo.")
    }
    return body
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
@Composable
internal fun YouTubeSigningHost(
    bridge: WebViewSignedRequestBridge,
    modifier: Modifier = Modifier
) {
    val webViewRef = remember { arrayOfNulls<WebView>(1) }
    AndroidView(
        modifier = modifier.size(1.dp),
        factory = { context: Context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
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
            webViewRef[0]?.destroy()
            webViewRef[0] = null
        }
    }
}
