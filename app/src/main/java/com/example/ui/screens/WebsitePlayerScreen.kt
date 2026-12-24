package com.example.ui.screens
import kotlinx.coroutines.delay

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.http.SslError
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.StreamItem

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private val maidaanAutoplayJs = """(function(){try{window.open=function(){return null;};var vids=[].slice.call(document.querySelectorAll('video'));var playing=false;vids.forEach(function(v){if(!v.paused&&!v.ended)playing=true;v.setAttribute('playsinline','');v.setAttribute('autoplay','');v.controls=true;var st=v.style;st.position='fixed';st.left='0';st.top='0';st.width='100vw';st.height='100vh';st.maxWidth='100vw';st.maxHeight='100vh';st.objectFit='contain';st.background='#000';st.zIndex='2147483646';var p=v.play();if(p&&p.catch){p.catch(function(){v.muted=true;var q=v.play();if(q&&q.catch)q.catch(function(){});});}});if(!vids.length){var fr=[].slice.call(document.querySelectorAll('iframe'));fr.sort(function(a,b){return (b.offsetWidth*b.offsetHeight)-(a.offsetWidth*a.offsetHeight);});if(fr.length&&fr[0].offsetWidth>200){var fs=fr[0].style;fs.position='fixed';fs.left='0';fs.top='0';fs.width='100vw';fs.height='100vh';fs.zIndex='2147483646';fs.background='#000';}}if(!playing){document.querySelectorAll('button,[role=button]').forEach(function(b){var t=((b.getAttribute('aria-label')||'')+' '+(b.className||'')).toLowerCase();if(t.indexOf('play')>=0&&t.indexOf('pause')<0){try{b.click();}catch(e){}}});}}catch(e){}})();"""

private val maidaanUnmuteJs = """(function(){try{document.querySelectorAll('video').forEach(function(v){v.muted=false;v.volume=1;var p=v.play();if(p&&p.catch)p.catch(function(){});});document.querySelectorAll('button,[role=button]').forEach(function(b){var t=((b.getAttribute('aria-label')||'')+' '+(b.className||'')).toLowerCase();if(t.indexOf('unmute')>=0){try{b.click();}catch(e){}}});}catch(e){}})();"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebsitePlayerContent(url: String, title: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var loading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var landscape by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var customView by remember { mutableStateOf<View?>(null) }
    var customCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    fun exitFullscreen() {
        customCallback?.onCustomViewHidden()
        customView = null
        customCallback = null
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
    BackHandler {
        when {
            customView != null -> exitFullscreen()
            webViewRef?.canGoBack() == true -> webViewRef?.goBack()
            else -> {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                onBack()
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            webViewRef?.apply { stopLoading(); loadUrl("about:blank"); destroy() }
            webViewRef = null
        }
    }
    LaunchedEffect(webViewRef) { repeat(24) { delay(1500); webViewRef?.evaluateJavascript(maidaanAutoplayJs, null) } }
    LaunchedEffect(Unit) { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE; if (android.os.Build.VERSION.SDK_INT >= 30) { activity?.window?.insetsController?.hide(android.view.WindowInsets.Type.systemBars()) } }
    Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)) {
            TextButton(onClick = {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                onBack()
            }) { Text("Back", color = Color.White) }
            Text(text = "", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, modifier = Modifier.weight(1f).padding(top = 10.dp))
            TextButton(onClick = {
                landscape = !landscape
                activity?.requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }) { Text(if (landscape) "Portrait" else "Landscape", color = Color.White) }
            TextButton(onClick = { webViewRef?.evaluateJavascript(maidaanUnmuteJs, null) }) { Text("Sound On") }
            TextButton(onClick = { errorMessage = null; webViewRef?.reload() }) { Text("Reload", color = Color.White) }
        }
        if (loading) { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()); Text(text = "Maidaan Live - loading video...", color = Color.White, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
        errorMessage?.let { msg ->
            Column(modifier = Modifier.fillMaxWidth().background(Color(0xFF2A1215)).padding(12.dp)) {
                Text(msg, color = Color.White, fontSize = 14.sp)
                Button(onClick = { errorMessage = null; webViewRef?.loadUrl(url) }) { Text("Try again") }
            }
        }
        Box(modifier = Modifier.fillMaxSize().weight(1f)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val container = FrameLayout(ctx)
                    val webView = WebView(ctx).apply {
                        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.loadsImagesAutomatically = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.setSupportMultipleWindows(false)
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        settings.userAgentString = settings.userAgentString.replace("; wv", "")
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                val scheme = request.url.scheme?.lowercase()
                                val host = request?.url?.host.orEmpty().lowercase()
                        val adHosts = listOf("doubleclick","googlesyndication","popads","adsterra","propellerclick","exoclick","onclickads","popcash","adcash")
                        return (scheme != "http" && scheme != "https") || adHosts.any { host.contains(it) }
                            }
                            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) { loading = true }
                            override fun onPageFinished(view: WebView, url: String) {
                                loading = false
                                view.evaluateJavascript("(function(){try{document.querySelectorAll('video').forEach(function(v){v.setAttribute('playsinline','');v.muted=false;var p=v.play();if(p&&p.catch){p.catch(function(){v.muted=true;v.play();});}});}catch(e){}})();", null)
                            }
                            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                                if (request.isForMainFrame) {
                                    loading = false
                                    errorMessage = "This website could not be loaded inside the app. It may block in-app playback, or your internet connection may be weak. Please try again later."
                                }
                            }
                            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, errorResponse: WebResourceResponse) {
                                if (request.isForMainFrame && (errorResponse.statusCode == 401 || errorResponse.statusCode == 403 || errorResponse.statusCode == 451)) {
                                    loading = false
                                    errorMessage = "This website is blocking in-app playback (error " + errorResponse.statusCode + "). The video cannot be played inside the app for this link."
                                }
                            }
                            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                                handler.cancel()
                                loading = false
                                errorMessage = "This website has a security certificate problem, so it cannot be opened safely inside the app."
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message?): Boolean { return false }
                        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                                customView = view
                                customCallback = callback
                                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            }
                            override fun onHideCustomView() {
                                customView = null
                                customCallback = null
                                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            }
                        }
                        loadUrl(url)
                    }
                    webViewRef = webView
                    container.addView(webView)
                    container
                },
                update = { container ->
                    val existing = customView
                    if (existing != null && existing.parent !== container) {
                        (existing.parent as? ViewGroup)?.removeView(existing)
                        container.addView(existing, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                    }
                    if (existing == null) {
                        val toRemove = mutableListOf<View>()
                        for (i in 0 until container.childCount) {
                            val child = container.getChildAt(i)
                            if (child !== webViewRef) toRemove.add(child)
                        }
                        toRemove.forEach { container.removeView(it) }
                    }
                }
            )
        }
        Text("Tip: rotate your phone or tap Landscape for a bigger video. If the video does not start, this website may block in-app playback.", color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(10.dp))
    }
}

@Composable
fun WebsitePlayerScreen(stream: StreamItem, onBack: () -> Unit) { WebsitePlayerContent(url = stream.websiteUrl, title = stream.title, onBack = onBack) }

@Composable
fun WebsitePlayerScreen(url: String, title: String, onBack: () -> Unit) { WebsitePlayerContent(url = url, title = title, onBack = onBack) }
