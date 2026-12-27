package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.io.ByteArrayInputStream
import java.net.URI
import com.example.data.StreamItem

object AdBlocker {
    private val hosts=listOf("doubleclick.net","googlesyndication.com","googleadservices.com","adservice.google.com","popads.net","popcash.net","propellerads.com","adsterra.com","exoclick.com","juicyads.com","trafficjunky.net","hilltopads.net","clickadu.com","adnxs.com","taboola.com","outbrain.com","mgid.com","revcontent.com","amazon-adsystem.com","criteo.com","smartadserver.com","yieldmo.com","teads.tv","bidswitch.net","openx.net","pubmatic.com","rubiconproject.com")
    fun isBlocked(rawUrl:String):Boolean{
        val host=try{URI(rawUrl).host?.lowercase().orEmpty()}catch(e:Exception){return false}
        if(hosts.any{host==it||host.endsWith("."+it)})return true
        val u=rawUrl.lowercase()
        return listOf("/popunder","/popup-ads","/ads/pop","adsterra","propellerads").any{u.contains(it)}
    }
}

private const val ENHANCE_JS="""(function(){try{if(window.__mlAuto)return;window.__mlAuto=1;document.documentElement.style.background='#000';if(document.body){document.body.style.background='#000';document.body.style.overflow='hidden';document.body.style.margin='0';}var st=document.createElement('style');st.textContent='video{position:fixed!important;inset:0!important;width:100vw!important;height:100vh!important;max-width:100vw!important;max-height:100vh!important;object-fit:contain!important;background:#000!important;z-index:2147483646!important}';(document.head||document.documentElement).appendChild(st);function playBtn(){var els=document.querySelectorAll('button,[role=button],.play-button,.play-btn,.vjs-big-play-button,.plyr__control--overlaid');for(var i=0;i<els.length;i++){var e=els[i];var t=((e.getAttribute('aria-label')||'')+' '+(e.className||'')+' '+(e.textContent||'')).toLowerCase();if(t.indexOf('play')>=0&&e.offsetParent!==null){try{e.click();}catch(x){}}}}function fix(){var vs=document.querySelectorAll('video');if(!vs.length){playBtn();return;}vs.forEach(function(v){v.autoplay=true;v.playsInline=true;v.setAttribute('playsinline','');v.removeAttribute('muted');v.volume=1;if(v.paused){v.muted=false;var pr=v.play();if(pr&&pr.catch){pr.catch(function(){playBtn();v.muted=true;var q=v.play();if(q&&q.then){q.then(function(){setTimeout(function(){v.muted=false;v.volume=1;},400);});}});}}else{v.muted=false;}if(!v.__mlFs){v.__mlFs=1;try{var f=v.requestFullscreen&&v.requestFullscreen();if(f&&f.catch)f.catch(function(){});}catch(x){}}});}try{document.querySelectorAll('select').forEach(function(sel){var best=null,bv=-1;for(var i=0;i<sel.options.length;i++){var t=sel.options[i].textContent;var m=t.match(/(4320|2160|1440|1080|720)/);if(m&&parseInt(m[1])>bv){bv=parseInt(m[1]);best=i;}}if(best!==null){sel.selectedIndex=best;sel.dispatchEvent(new Event('change',{bubbles:true}));}});}catch(x){}fix();setInterval(fix,800);document.addEventListener('DOMContentLoaded',fix);}catch(e){}})();"""
private const val SOUND_JS="""(function(){document.querySelectorAll('video').forEach(function(v){v.muted=false;v.volume=1;var p=v.play();if(p&&p.catch)p.catch(function(){});});})();"""

@Composable
fun WebsitePlayerScreen(title:String,url:String,onBack:()->Unit){
    val context=LocalContext.current
    val activity=context as? Activity
    var loading by remember{mutableStateOf(true)}
    var webView by remember{mutableStateOf<WebView?>(null)}
            var reloadCount by remember{mutableStateOf(0)}
            var locked by remember{mutableStateOf(false)}
            LaunchedEffect(loading, reloadCount){ if(loading && reloadCount<3){ delay(20000); if(loading){ reloadCount++; loading=true; webView?.reload() } } }
    BackHandler{onBack()}
    DisposableEffect(activity){
        val window=activity?.window
        val oldOrientation=activity?.requestedOrientation
        activity?.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if(window!=null){val c=WindowCompat.getInsetsController(window,window.decorView);c.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE;c.hide(WindowInsetsCompat.Type.systemBars())}
        onDispose{
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if(window!=null){WindowCompat.getInsetsController(window,window.decorView).show(WindowInsetsCompat.Type.systemBars())}
            if(oldOrientation!=null)activity.requestedOrientation=oldOrientation
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)){
        AndroidView(modifier=Modifier.fillMaxSize(),factory={ctx->
            WebView(ctx).apply{
                webView=this
                keepScreenOn=true
                          setOnKeyListener { _, keyCode, event -> if (keyCode == android.view.KeyEvent.KEYCODE_BACK && event.action == android.view.KeyEvent.ACTION_UP) { onBack(); true } else false }
                setBackgroundColor(AndroidColor.BLACK)
                layoutParams=ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT)
                settings.apply{
                    javaScriptEnabled=true;domStorageEnabled=true;mediaPlaybackRequiresUserGesture=false
                    loadWithOverviewMode=true;useWideViewPort=true;builtInZoomControls=false;displayZoomControls=false
                    setSupportMultipleWindows(false);javaScriptCanOpenWindowsAutomatically=false
                    mixedContentMode=android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    userAgentString="Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
                }
                webViewClient=object:WebViewClient(){
                    override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest):Boolean{
                        val u=request.url.toString();val scheme=request.url.scheme?.lowercase()
                        if(scheme!="http"&&scheme!="https"&&scheme!="data"&&scheme!="blob"&&scheme!="about")return true
                        return AdBlocker.isBlocked(u)
                    }
                    override fun shouldInterceptRequest(view:WebView,request:WebResourceRequest):WebResourceResponse?{
                        return if(AdBlocker.isBlocked(request.url.toString()))WebResourceResponse("text/plain","utf-8",204,"Blocked",emptyMap(),ByteArrayInputStream(ByteArray(0)))else null
                    }
                    override fun onPageStarted(view:WebView,u:String?,favicon:android.graphics.Bitmap?){view.evaluateJavascript(ENHANCE_JS,null)}
                              override fun onPageFinished(view:WebView,u:String?){loading=false;view.evaluateJavascript(ENHANCE_JS,null)}
                }
                webChromeClient=object:WebChromeClient(){
                    private var customView:View?=null
                    private var callback:CustomViewCallback?=null
                    override fun onCreateWindow(view:WebView,isDialog:Boolean,isUserGesture:Boolean,resultMsg:android.os.Message?):Boolean=false
                    override fun onShowCustomView(view:View,cb:CustomViewCallback){
                        if(customView!=null){cb.onCustomViewHidden();return}
                        customView=view;callback=cb;view.keepScreenOn=true
                        val decor=activity?.window?.decorView as? FrameLayout
                        decor?.addView(view,FrameLayout.LayoutParams(-1,-1))
                    }
                    override fun onHideCustomView(){
                        val decor=activity?.window?.decorView as? FrameLayout
                        customView?.let{decor?.removeView(it)};customView=null;callback?.onCustomViewHidden();callback=null
                    }
                }
                loadUrl(url)
            }
        },update={it.keepScreenOn=true})
        if(loading){ CircularProgressIndicator(Modifier.align(Alignment.Center),color=Color.White); Text("Loading video...",color=Color.White,modifier=Modifier.align(Alignment.Center).padding(top=64.dp)) }
        if(!locked) Button(onClick={locked=true},modifier=Modifier.align(Alignment.TopEnd).padding(12.dp)){Text("Lock", fontSize = 18.sp)}
                  Button(onClick={webView?.evaluateJavascript(SOUND_JS,null);webView?.evaluateJavascript(ENHANCE_JS,null)},modifier=Modifier.align(Alignment.BottomEnd).padding(12.dp)){Text("Sound On", fontSize = 20.sp)}
                  if(locked){ Box(Modifier.fillMaxSize().clickable(interactionSource=remember{MutableInteractionSource()},indication=null){}){ Button(onClick={locked=false},modifier=Modifier.align(Alignment.BottomCenter).padding(20.dp)){Text("Unlock", fontSize = 20.sp)} } }
    }
}

@Composable
fun WebsitePlayerScreen(stream: StreamItem, onBack: () -> Unit) { WebsitePlayerScreen(title = stream.title, url = stream.websiteUrl, onBack = onBack) }
