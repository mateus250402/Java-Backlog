package com.gamesbacklog.app.data

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import kotlin.coroutines.resume

/**
 * Loads a page in an invisible WebView, like a real browser, and returns its content. Used when a site
 * (Exophase, behind Cloudflare) refuses plain HTTP requests with 403: the WebView runs the site's check,
 * keeps its cookie, and the next loads go straight through.
 */
object BrowserFetch {
    private var web: WebView? = null

    /** JSON shown as text (an API response) comes back as that text; any other page as its HTML. */
    private const val READ_JS =
        "(function(){var t=document.body?document.body.innerText:'';var s=t.trim();" +
            "var blocked=document.title.indexOf('Just a moment')>=0||!!document.getElementById('challenge-form')||" +
            "document.documentElement.outerHTML.indexOf('cf-chl')>=0&&s.length<2000;" +
            "if(blocked)return '';" +
            "return (s.charAt(0)=='{'||s.charAt(0)=='[')?s:document.documentElement.outerHTML;})()"

    private val lock = Mutex()

    suspend fun get(context: Context, url: String, timeoutMs: Long = 25_000): String? = lock.withLock { load(context, url, timeoutMs) }

    private suspend fun load(context: Context, url: String, timeoutMs: Long): String? = withContext(Dispatchers.Main) {
        val view = webView(context)
        val loaded = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                view.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(v: WebView, u: String) {
                        if (cont.isActive) cont.resume(true)
                    }
                }
                view.loadUrl(url)
            }
        }
        if (loaded == null) return@withContext null
        // A Cloudflare check reloads the page by itself after a few seconds: read until real content shows up.
        withTimeoutOrNull(timeoutMs) {
            var content = read(view)
            while (content.isNullOrBlank()) {
                delay(700)
                content = read(view)
            }
            content
        }
    }

    private suspend fun read(view: WebView): String? = suspendCancellableCoroutine { cont ->
        view.evaluateJavascript(READ_JS) { raw ->
            val text = runCatching { JSONArray("[$raw]").getString(0) }.getOrNull()
            if (cont.isActive) cont.resume(text)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun webView(context: Context): WebView = web ?: WebView(context.applicationContext).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.blockNetworkImage = true
        web = this
    }
}
