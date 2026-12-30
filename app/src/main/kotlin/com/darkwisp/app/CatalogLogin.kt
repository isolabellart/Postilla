package com.darkwisp.app

import android.annotation.SuppressLint
import android.webkit.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.darkwisp.app.nostr.*
import kotlinx.coroutines.*
import java.security.MessageDigest

// The signer exists ONLY on this local document. Never inject it into store pages.
private fun loginDocument(key: String, origin: String, capability: String) = """
<!doctype html><meta charset="utf-8">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; connect-src 'self'; base-uri 'none'">
<script>
(async () => {
 const send = x => window.PostillaAuth.postMessage('$capability:' + x);
 const api = async (path, body) => {
   const r = await fetch('/api/nostr/'+path, {credentials:'same-origin',cache:'no-store',
     redirect:'error', method:body?'POST':'GET',
     ...(body?{body:JSON.stringify(body),headers:{'Content-Type':'application/json'}}:{})});
   if(!r.ok) throw Error();
   return r.json();
 };
 try {
   const identity = '$key', target = '$origin', host = new URL(target).hostname;
   const current = await api('me');
   if(current.pubkey && current.pubkey !== identity) throw Error();
   if(!current.pubkey) {
     const c = await api('login/challenge');
     if(typeof c.domain!=="string" || typeof c.challenge!=="string" || c.domain.toLowerCase() !== host || !/^[0-9a-f]{64}$/.test(c.challenge)) throw Error();
     const request = {kind:27235,content:'',created_at:Math.floor(Date.now()/1000),
       tags:[['u',target+'/api/nostr/login/verify'],['method','POST'],['domain',host],['challenge',c.challenge]]};
     window.nostr = Object.freeze({
       getPublicKey:async()=>identity,
       signEvent:async e=>{
         if(e!==request) throw Error();
         return new Promise((resolve,reject)=>{
           PostillaAuth.onmessage = m=>{try{resolve(JSON.parse(m.data))}catch{reject(Error())}};
           send(c.challenge);
         });
       }
     });
     const event = await window.nostr.signEvent(request);
     delete window.nostr;
     const result = await api('login/verify',{event});
     if(!result.ok || result.pubkey!==identity || (await api('me')).pubkey!==identity) throw Error();
   }
   send('ready');
 } catch { send('failed'); }
})();
</script>
"""

// Installed only after the authentication listener is removed. No native interface.
private fun fitStoreMenu(origin: String) = """
(() => {
  if (location.origin !== '$origin' || window.__postillaMenuFit) return;
  window.__postillaMenuFit = true;
  let pending = false;
  const fit = () => {
    pending = false;
    const viewport = window.visualViewport;
    const bottom = viewport ? viewport.offsetTop + viewport.height : window.innerHeight;
    const menus = document.querySelectorAll('.bancarella-storefront .header > #site-menu-mobile.open, .bancarella-storefront .header > .nav-desktop.open > #site-menu');
    for (const menu of menus) {
      const rect = menu.getBoundingClientRect();
      if (!rect.width) continue;
      const space = Math.max(0, Math.floor(bottom - rect.top - 8));
      menu.style.setProperty('max-height', space + 'px', 'important');
      menu.style.setProperty('box-sizing', 'border-box', 'important');
      menu.style.setProperty('overflow-y', 'auto', 'important');
      menu.style.setProperty('overscroll-behavior-y', 'contain', 'important');
      for (const row of menu.children) row.style.setProperty('flex-shrink', '0', 'important');
    }
  };
  const schedule = () => {
    if (!pending) { pending = true; requestAnimationFrame(fit); }
  };
  new MutationObserver(changes => {
    if (changes.some(c => c.target.matches?.('.nav-mobile,.nav-desktop,.header') ||
      (c.type === 'childList' && document.querySelector('#site-menu-mobile.open,.nav-desktop.open')))) schedule();
  }).observe(document.documentElement, {childList:true, subtree:true, attributes:true, attributeFilter:['class']});
  window.addEventListener('resize', schedule);
  window.visualViewport?.addEventListener('resize', schedule);
  window.visualViewport?.addEventListener('scroll', schedule);
  if (document.fonts) document.fonts.ready.then(schedule);
  schedule();
})();
"""

@Composable
internal fun CatalogLogin(link: String, signer: NostrSigner, grants: MutableSet<String>, close: () -> Unit) {
    // A different shop or signer must never inherit the old WebView or its callbacks.
    androidx.compose.runtime.key(link, signer) {
        ScopedCatalogLogin(link, signer, grants, close)
    }
}

@SuppressLint("SetJavaScriptEnabled", "RequiresFeature")
@Composable
private fun ScopedCatalogLogin(link: String, signer: NostrSigner, grants: MutableSet<String>, close: () -> Unit) {
    val context = LocalContext.current
    val origin = remember(link) { catalogOrigin(link) }
    val key = signer.pubkeyHex
    val supported by produceState<Boolean?>(null, link) {
        value = withContext(Dispatchers.IO) {
            runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE) &&
                WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) }.getOrDefault(false)
        }
    }
    if (supported == null) return
    if (supported != true || origin == null || !key.matches(Regex("[a-f0-9]{64}"))) {
        LaunchedEffect(link) { close(); openCatalog(context, link) }
        return
    }
    val profile = remember(origin, key) {
        "catalog_" + MessageDigest.getInstance("SHA-256").digest("$key@$origin".toByteArray())
            .joinToString("") { "%02x".format(it) }
    }
    var approved by remember(profile) { mutableStateOf(false) }
    var checkSession by remember(profile) { mutableStateOf(profile in grants) }
    var failed by remember(profile) { mutableStateOf(false) }
    var ready by remember(profile) { mutableStateOf(false) }
    var loggingOut by remember(profile) { mutableStateOf(false) }
    var browser by remember(profile) { mutableStateOf<WebView?>(null) }
    val external = { close(); openCatalog(context, link) }
    if ((!approved && !checkSession) || failed) {
        LaunchedEffect(failed) { if (failed) grants.remove(profile) }
        AlertDialog(onDismissRequest = close,
            title = { Text("Bancarella · Nostr") },
            text = { Text((if (failed) "⚠ " else "") + origin + "\n\n" + key.take(12) + "…" + key.takeLast(8)) },
            confirmButton = { TextButton(onClick = { checkSession = false; failed = false; approved = true }) {
                Text(stringResource(if (failed) R.string.btn_retry else R.string.auth_log_in))
            } },
            dismissButton = { TextButton(onClick = external) { Text("↗ " + stringResource(R.string.group_flag_open_label)) } })
        return
    }
    val scope = rememberCoroutineScope()
    DisposableEffect(profile) {
        onDispose {
            val previous = browser
            browser = null
            previous?.apply {
                settings.javaScriptEnabled = false
                stopLoading()
                destroy()
            }
        }
    }
    LaunchedEffect(ready) {
        if (!ready) { delay(90000); if (!ready && !loggingOut) failed = true }
    }
    // End only this shop/account session. Preserve the cart, local accounts and other profiles.
    fun disconnect() {
        val view = browser ?: return
        if (loggingOut) return
        loggingOut = true
        grants.remove(profile)
        val cookies = WebViewCompat.getProfile(view).cookieManager
        val wasReady = ready && catalogOrigin(view.url.orEmpty()) == origin
        view.stopLoading()
        scope.launch {
            if (wasReady) {
                view.evaluateJavascript("""
                    (() => {
                      if (location.origin !== '$origin') return;
                      try {
                        localStorage.setItem('nostr:auto-login-disabled','1');
                        localStorage.removeItem('nostr:current-account');
                      } catch {}
                      fetch('/api/nostr/logout', {method:'POST', credentials:'same-origin',
                        redirect:'error', cache:'no-store'}).finally(() => {window.__postillaLogoutDone=true});
                    })()
                """.trimIndent(), null)
                withTimeoutOrNull(3000) {
                    var done = false
                    while (!done) {
                        delay(100)
                        view.evaluateJavascript("window.__postillaLogoutDone === true") { done = it == "true" }
                    }
                }
            }
            view.settings.javaScriptEnabled = false
            cookies.removeAllCookies {
                if (browser === view) close()
            }
        }
    }
    Dialog(onDismissRequest = {
        val w = browser
        if (!loggingOut) { if (ready && w != null && w.canGoBack()) w.goBack() else close() }
    }, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    TextButton(onClick = { if (!loggingOut) close() }) { Text(stringResource(R.string.btn_close)) }
                    Text(origin.removePrefix("https://"), Modifier.weight(1f), maxLines = 2)
                    TextButton(onClick = { disconnect() }) { Text(stringResource(R.string.btn_logout)) }
                }
                if (!ready) LinearProgressIndicator(Modifier.fillMaxWidth())
                AndroidView(modifier = Modifier.fillMaxWidth().weight(1f), factory = { ctx ->
                    val w = WebView(ctx)
                    try {
                        WebViewCompat.setProfile(w, profile)
                        w.settings.apply {
                            allowFileAccess = false
                            allowContentAccess = false
                            javaScriptCanOpenWindowsAutomatically = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            useWideViewPort = true
                            domStorageEnabled = true
                        }
                        val sessionGrant = checkSession && profile in grants
                        val consent = CatalogConsent(approved)
                        val document = CatalogDocument(origin)
                        val html = loginDocument(key, origin, document.capability).toByteArray()
                        val browsing = java.util.concurrent.atomic.AtomicBoolean()
                        var signing = false
                        var firstPage = true
                        w.webViewClient = object : WebViewClient() {
                            // shouldOverrideUrlLoading alone does not cover POST navigation.
                            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                                val target = request.url.toString()
                                if (document.serve(target, request.method, request.isForMainFrame)) {
                                    return WebResourceResponse("text/html", "UTF-8", 200, "OK",
                                        mapOf("Cache-Control" to "no-store", "Referrer-Policy" to "no-referrer"),
                                        html.inputStream())
                                }
                                if (target == document.url || (request.isForMainFrame &&
                                        (!browsing.get() || catalogOrigin(target) != origin))) {
                                    return WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden",
                                        emptyMap(), ByteArray(0).inputStream())
                                }
                                return null
                            }

                            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                                if (view !== browser || failed) return
                                if (loggingOut) { view.stopLoading(); return }
                                if (catalogOrigin(url) != origin || (!ready && url != document.url)) {
                                    view.settings.javaScriptEnabled = false
                                    view.stopLoading()
                                    ready = false
                                    failed = true
                                }
                            }

                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                                loggingOut || !ready || catalogOrigin(request.url.toString()) != origin
                            override fun onPageFinished(view: WebView, url: String) {
                                if (!ready || loggingOut || url == document.url || view !== browser || failed || catalogOrigin(url) != origin) return
                                if (firstPage) {
                                    view.clearHistory()
                                    firstPage = false
                                }
                                view.evaluateJavascript(fitStoreMenu(origin), null)
                            }
                        }
                        WebViewCompat.addWebMessageListener(w, "PostillaAuth", setOf(origin)) { view, msg, source, main, reply ->
                            if ((!approved && !checkSession) || !main || source.toString().trimEnd('/') != origin || browser !== view || ready || failed || loggingOut) return@addWebMessageListener
                            if (msg.type != androidx.webkit.WebMessageCompat.TYPE_STRING) return@addWebMessageListener
                            val data = document.message(view.url, msg.data.orEmpty()) ?: return@addWebMessageListener
                            when {
                                data == "ready" -> {
                                    WebViewCompat.removeWebMessageListener(view, "PostillaAuth")
                                    grants.add(profile)
                                    browsing.set(true)
                                    ready = true
                                    view.loadUrl(link)
                                }
                                data == "failed" -> { grants.remove(profile); failed = true }
                                !signing && catalogTags(origin, data) != null -> {
                                    if (!consent.consume()) {
                                        grants.remove(profile)
                                        checkSession = false
                                        return@addWebMessageListener
                                    }
                                    signing = true
                                    scope.launch {
                                        val signed = runCatching { withContext(Dispatchers.IO) {
                                            signCatalogChallenge(signer, origin, data)
                                        } }.getOrNull()
                                        if (browser === view && !ready && !failed && !loggingOut && isActive) {
                                            if (signed == null) failed = true
                                            else runCatching { reply.postMessage(signed) }.onFailure { failed = true }
                                        }
                                    }
                                }
                            }
                        }
                        // Install the origin and messaging guards before enabling any scripts.
                        val allowed = catalogScriptAllowed(origin, link, approved, sessionGrant)
                        w.settings.javaScriptEnabled = allowed
                        check(allowed)
                        browser = w
                        w.loadUrl(document.url)
                    } catch (_: Exception) {
                        browser = w // DisposableEffect owns cleanup also on initialization failure.
                        w.settings.javaScriptEnabled = false
                        failed = true
                    }
                    w
                })
            }
        }
    }
}
