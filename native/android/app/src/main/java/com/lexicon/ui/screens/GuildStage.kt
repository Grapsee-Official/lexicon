package com.lexicon.ui.screens

import android.annotation.SuppressLint
import android.webkit.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

private const val ORIGIN = "https://alderwick.invalid/"
private const val INDEX = ORIGIN + "index.html"

/** Only bundled scripts can execute. The renderer has no native bridge or player data. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun GuildStage(mode: Int, record: GuildRecord, reduced: Boolean, modifier: Modifier, ready: (Boolean) -> Unit) {
    val command = "window.direct && window.direct($mode,${record.cloth},${record.gear},$reduced)"
    val latest by rememberUpdatedState(command)
    val loaded by rememberUpdatedState(ready)
    var running by remember { mutableStateOf(false) }
    AndroidView(modifier = modifier, factory = { context ->
        WebView(context).apply {
            isFocusable = false
            importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
            settings.apply {
                javaScriptEnabled = true
                allowContentAccess = false
                allowFileAccess = false
                blockNetworkLoads = true
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
                    val file = request.url.toString().removePrefix(ORIGIN)
                    if (file !in setOf("index.html","three.min.js","valley.js"))
                        return WebResourceResponse("text/plain","UTF-8",null)
                    return WebResourceResponse(if (file.endsWith("html")) "text/html" else "application/javascript",
                        "UTF-8", context.assets.open("guild/$file"))
                }
                override fun onPageFinished(view: WebView, url: String) {
                    if (url == INDEX) view.evaluateJavascript("typeof window.direct === 'function'") {
                        running = it == "true"
                        if (running) {
                            view.tag = latest
                            view.evaluateJavascript("try { $latest; true } catch (e) { false }") { rendered ->
                                loaded(rendered == "true")
                            }
                        } else loaded(false)
                    }
                }
            }
            loadUrl(INDEX)
        }
    }, onRelease = { it.stopLoading(); it.destroy() }, update = { view ->
        if (running && view.tag != command) {
            view.tag = command
            view.evaluateJavascript(command,null)
        }
    })
}
