package com.gamesbacklog.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.gamesbacklog.core.Psn

/**
 * Sony's own sign-in page in a full-screen WebView (a WebView inside a Compose Dialog stayed blank).
 * The redirect to the PlayStation app's scheme carries the code, returned as [EXTRA_CODE].
 */
class PsnLoginActivity : ComponentActivity() {
    private var web: WebView? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var progress by remember { mutableIntStateOf(0) }
            var error by remember { mutableStateOf<String?>(null) }
            MaterialTheme(colorScheme = darkColorScheme()) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).systemBarsPadding()) {
                    Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { finish() }) { Icon(Icons.Rounded.Close, "Fechar", tint = MaterialTheme.colorScheme.onSurface) }
                        Text(
                            "Entrar na PSN",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { error = null; web?.loadUrl(Psn.loginUrl) }) {
                            Icon(Icons.Rounded.Refresh, "Recarregar", tint = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    if (progress in 1..99) LinearProgressIndicator(progress = { progress / 100f }, Modifier.fillMaxWidth())
                    error?.let {
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                    Box(Modifier.fillMaxSize().background(Color.White)) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    web = this
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.databaseEnabled = true
                                    settings.loadWithOverviewMode = true
                                    settings.useWideViewPort = true
                                    // Sony's page may refuse an embedded browser: present a plain mobile Chrome.
                                    settings.userAgentString = settings.userAgentString
                                        .replace("; wv", "")
                                        .replace(Regex("Version/\\S+ "), "")
                                    CookieManager.getInstance().setAcceptCookie(true)
                                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onProgressChanged(view: WebView, newProgress: Int) {
                                            progress = newProgress
                                        }
                                    }
                                    webViewClient = object : WebViewClient() {
                                        private fun handle(url: String): Boolean {
                                            if (!url.startsWith(Psn.REDIRECT)) return false
                                            val code = Psn.codeFrom(url)
                                            if (code != null) {
                                                setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_CODE, code))
                                                finish()
                                            } else {
                                                // Not signed in yet: Sony sends us here instead of its form; show the form.
                                                error = null
                                            }
                                            return true
                                        }

                                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                                            handle(request.url.toString())

                                        @Deprecated("Deprecated in Java")
                                        override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean = handle(url)

                                        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                            if (url.startsWith(Psn.REDIRECT)) handle(url)
                                        }

                                        override fun onReceivedError(view: WebView, request: WebResourceRequest, err: WebResourceError) {
                                            if (request.isForMainFrame && !request.url.toString().startsWith(Psn.REDIRECT)) {
                                                error = "Não carregou a página da Sony (${err.description}). Toque em recarregar."
                                            }
                                        }

                                        override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                                            if (request.isForMainFrame) error = "A Sony respondeu com erro ${response.statusCode}. Toque em recarregar."
                                        }
                                    }
                                    loadUrl(Psn.loginUrl)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val w = web
        if (w != null && w.canGoBack()) w.goBack() else @Suppress("DEPRECATION") super.onBackPressed()
    }

    override fun onDestroy() {
        web?.destroy()
        web = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_CODE = "code"
    }
}
