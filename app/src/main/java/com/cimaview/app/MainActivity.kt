package com.cimaview.app

import android.app.Activity
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Message
import android.view.Gravity
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.browser.customtabs.CustomTabsIntent

class MainActivity : Activity() {
    private val homeUrl = "https://cimaa-4u.cam/"
    private lateinit var webView: WebView
    private lateinit var mainWebView: WebView
    private lateinit var webContainer: FrameLayout
    private lateinit var status: TextView
    private lateinit var chromeButton: Button
    private var pendingPopup: WebView? = null
    private var lastAutomaticReplayAt = 0L
    private val diagnosticLog = StringBuilder("CimaView 1.2.15 media diagnostic\n")
    private val loggedMediaUrls = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private fun logMediaCandidate(rawUrl: String?) {
        val value = rawUrl?.trim().orEmpty()
        if (value.isBlank() || !(value.startsWith("https://") || value.startsWith("http://"))) return
        val lower = value.lowercase()
        val looksLikeMedia = listOf(".m3u8", ".mpd", ".mp4", ".m4v", ".webm", ".mp3", ".aac", ".m4s", "videoplayback", "manifest", "playlist", "master.m3u8").any { lower.contains(it) }
        if (!looksLikeMedia || !loggedMediaUrls.add(value)) return
        runOnUiThread {
            diagnosticLog.append("[MEDIA REQUEST] ").append(value).append('\n')
            if (diagnosticLog.length > 24000) diagnosticLog.delete(0, diagnosticLog.length - 20000)
        }
    }
    private val diagnosticBridge = object {
        @JavascriptInterface
        fun report(line: String) {
            runOnUiThread {
                diagnosticLog.append(line).append('\n')
                if (diagnosticLog.length > 14000) diagnosticLog.delete(0, diagnosticLog.length - 12000)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(9, 9, 9)
        window.navigationBarColor = Color.rgb(9, 9, 9)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(9, 9, 9))
        }
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(18, 10, 18, 10)
            setBackgroundColor(Color.rgb(17, 17, 17))
        }
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brandTitle = TextView(this).apply {
            text = "CimaView"
            setTextColor(Color.WHITE)
            textSize = 22f
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        val brandSubtitle = TextView(this).apply {
            text = "عالمك للمشاهدة"
            setTextColor(Color.LTGRAY)
            textSize = 10f
        }
        brand.addView(brandTitle)
        brand.addView(brandSubtitle)
        toolbar.addView(brand, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        chromeButton = Button(this).apply {
            text = "فتح خارجي"
            isAllCaps = false
            setTextColor(Color.WHITE)
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(180, 20, 30))
            visibility = View.GONE
            setOnClickListener { openInChrome() }
        }
        toolbar.addView(chromeButton)
        val status = TextView(this).apply {
            text = "جارٍ تجهيز المشاهدة..."
            setTextColor(Color.LTGRAY)
            textSize = 11f
            setPadding(14, 7, 14, 7)
            maxLines = 2
            setBackgroundColor(Color.rgb(12, 12, 12))
        }

        this.status = status

        mainWebView = WebView(this)
        mainWebView.addJavascriptInterface(diagnosticBridge, "CimaBridge")
        webView = mainWebView
        webContainer = FrameLayout(this)
        webView.setBackgroundColor(Color.BLACK)
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadsImagesAutomatically = true
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(true)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            mediaPlaybackRequiresUserGesture = true
            userAgentString = WebSettings.getDefaultUserAgent(this@MainActivity)
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }
        webView.webChromeClient = object : WebChromeClient() {
            // Keep HTML5 video playback inside CimaView and support its fullscreen mode.
            private var fullScreenView: View? = null
            private var fullScreenCallback: WebChromeClient.CustomViewCallback? = null
            private var previousSystemUiVisibility: Int = 0

            override fun onShowCustomView(view: View, callback: WebChromeClient.CustomViewCallback) {
                if (fullScreenView != null) {
                    callback.onCustomViewHidden()
                    return
                }
                val decor = window.decorView as? FrameLayout
                if (decor == null) {
                    callback.onCustomViewHidden()
                    return
                }
                fullScreenView = view
                fullScreenCallback = callback
                previousSystemUiVisibility = decor.systemUiVisibility
                root.visibility = View.GONE
                decor.addView(view, FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                ))
                decor.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                )
            }

            override fun onHideCustomView() {
                val decor = window.decorView as? FrameLayout
                fullScreenView?.let { decor?.removeView(it) }
                fullScreenView = null
                fullScreenCallback?.onCustomViewHidden()
                fullScreenCallback = null
                decor?.systemUiVisibility = previousSystemUiVisibility
                root.visibility = View.VISIBLE
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                diagnosticLog.append("[KOTLIN] onCreateWindow userGesture=").append(isUserGesture).append(" source=").append(view?.url).append('\n')
                val popup = WebView(this@MainActivity)
                popup.addJavascriptInterface(diagnosticBridge, "CimaBridge")
                popup.setBackgroundColor(Color.BLACK)
                popup.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    javaScriptCanOpenWindowsAutomatically = true
                    setSupportMultipleWindows(true)
                    loadsImagesAutomatically = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    userAgentString = WebSettings.getDefaultUserAgent(this@MainActivity)
                }
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(popup, true)
                }
                // Give the film/player window the same Chrome handling as the main WebView.
                popup.webChromeClient = webView.webChromeClient
                popup.visibility = View.INVISIBLE
                webContainer.addView(popup, FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                ))
                pendingPopup?.let {
                    if (it !== popup) {
                        // If the old popup was the active page, restore the main page
                        // before destroying it so a blocked/new ad popup cannot leave a blank screen.
                        if (webView === it) {
                            mainWebView.visibility = View.VISIBLE
                            webView = mainWebView
                        }
                        webContainer.removeView(it)
                        it.stopLoading()
                        it.destroy()
                    }
                }
                pendingPopup = popup
                popup.webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(v: WebView, request: WebResourceRequest): WebResourceResponse? {
                        logMediaCandidate(request.url.toString())
                        return super.shouldInterceptRequest(v, request)
                    }

                    override fun onLoadResource(v: WebView, url: String) {
                        logMediaCandidate(url)
                        super.onLoadResource(v, url)
                    }

                    override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                        val target = request.url
                        diagnosticLog.append("[POPUP shouldOverride] ").append(target).append(" mainFrame=").append(request.isForMainFrame).append('\n')
                        val scheme = target.scheme.orEmpty().lowercase()
                        val host = target.host.orEmpty().lowercase()
                        if ((scheme != "http" && scheme != "https") ||
                            !isSupportedHost(host)) {
                            status.text = "تم منع إعلان/رابط خارجي من النافذة المنبثقة: " + target
                            if (isPlaybackPage(v.url.orEmpty()) || isFilmDetailsUrl(v.url.orEmpty())) replayLastUserAction(v) else continueToCapturedFilm()
                            return true
                        }
                        return false
                    }

                    override fun onPageStarted(v: WebView, url: String, favicon: android.graphics.Bitmap?) {
                        installClickTracker(v)
                        // Show a popup only when it reaches the known content-details route.
                        // Ad hosts can change, so no ad-domain list is needed.
                        if (isFilmDetailsUrl(url)) {
                            mainWebView.visibility = View.GONE
                            popup.visibility = View.VISIBLE
                            popup.bringToFront()
                            webView = popup
                            status.text = "تم التعرف على صفحة تفاصيل الفيلم: " + url
                        } else if (webView !== popup) {
                            status.text = "تم منع نافذة غير معتمدة؛ جارٍ متابعة الإجراء الأصلي: " + url
                            continueToCapturedFilm()
                        }
                    }

                    override fun onPageFinished(v: WebView, url: String) {
                        status.text = "اكتمل تحميل النافذة: " + url
                        installClickTracker(v)
                    }

                    override fun onReceivedError(
                        v: WebView,
                        request: WebResourceRequest,
                        error: android.webkit.WebResourceError
                    ) {
                        if (request.isForMainFrame) {
                            status.text = "خطأ " + error.errorCode + ": " + error.description + " | " + request.url
                            chromeButton.visibility = View.VISIBLE
                        }
                    }
                }
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                transport.webView = popup
                resultMsg.sendToTarget()
                return true
            }
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val target = request.url
                diagnosticLog.append("[MAIN shouldOverride] ").append(target).append(" mainFrame=").append(request.isForMainFrame).append('\n')
                val scheme = target.scheme.orEmpty().lowercase()
                val host = target.host.orEmpty().lowercase()
                if ((scheme != "http" && scheme != "https") ||
                    !isSupportedHost(host)) {
                    status.text = "تم منع الانتقال إلى رابط خارجي: " + target
                    if (isPlaybackPage(view.url.orEmpty()) || isFilmDetailsUrl(view.url.orEmpty())) replayLastUserAction(view) else continueToCapturedFilm()
                    return true
                }
                status.text = "انتقال إلى: " + target
                return false
            }

            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                logMediaCandidate(request.url.toString())
                return super.shouldInterceptRequest(view, request)
            }

            override fun onLoadResource(view: WebView, url: String) {
                logMediaCandidate(url)
                super.onLoadResource(view, url)
            }

            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                installClickTracker(view)
                status.text = "جارٍ تحميل الرابط: " + url
                chromeButton.visibility = View.GONE
            }

            override fun onPageFinished(view: WebView, url: String) {
                status.text = "اكتمل تحميل الرابط: " + url
                installClickTracker(view)
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: android.webkit.WebResourceError
            ) {
                if (request.isForMainFrame) {
                    status.text = "تعذر تحميل الرابط: " + request.url + " | " + error.errorCode + ": " + error.description
                    chromeButton.visibility = View.VISIBLE
                }
            }

            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: android.net.http.SslError) {
                handler.cancel()
                status.text = "تعذر التحقق من أمان الرابط: " + view.url
                chromeButton.visibility = View.VISIBLE
            }
        }

        webContainer.addView(mainWebView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        val developerLabel = TextView(this).apply {
            text = "تطوير ZezoGana"
            setTextColor(Color.WHITE)
            textSize = 13f
            setTypeface(null, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(14, 7, 14, 7)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.argb(175, 12, 12, 12))
                cornerRadius = 24f
            }
            isClickable = false
            isFocusable = false
        }
        webContainer.addView(developerLabel, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL
        ).apply { topMargin = 12 })
        root.addView(webContainer, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        )
        setContentView(root)

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState)
        } else {
            val requested = intent.getStringExtra("start_url")
            val requestedUri = runCatching { Uri.parse(requested.orEmpty()) }.getOrNull()
            val requestedHost = requestedUri?.host.orEmpty()
            val safeRequested = requestedUri != null &&
                (requestedUri.scheme.equals("https", true) || requestedUri.scheme.equals("http", true)) &&
                isSupportedHost(requestedHost)
            webView.loadUrl(if (safeRequested) requestedUri.toString() else homeUrl)
        }
    }

    private fun installClickTracker(target: WebView) {
        val script = """
            (function() {
              if (window.__cimaClickTrackerInstalled) return;
              window.__cimaClickTrackerInstalled = true;
              window.__cimaLastAction = null;
              window.__cimaLastActionAt = 0;
              window.__cimaLastFilmUrl = null;

              function validContentUrl(value) {
                try {
                  var u = new URL(value, location.href);
                  return (["cimaa4u.live", "www.cimaa4u.live", "cimaa-4u.cam", "www.cimaa-4u.cam"].indexOf(u.hostname.toLowerCase()) !== -1) && (u.pathname.indexOf("/film/") === 0 || u.pathname.indexOf("/episode/") === 0 || u.pathname.indexOf("/series/") === 0 || u.pathname.indexOf("/show/") === 0 || u.pathname.indexOf("/watch/") === 0) ? u.href : "";
                } catch (ignored) { return ""; }
              }

              function findFilmLink(e) {
                var x = e.clientX, y = e.clientY, found = [], seen = new Set();
                function collect(node) {
                  if (!node || node.nodeType !== 1) return;
                  var links = [];
                  if (node.matches && node.matches("a[href]")) links.push(node);
                  if (node.querySelectorAll) {
                    var nested = node.querySelectorAll("a[href]");
                    for (var i = 0; i < nested.length && i < 80; i++) links.push(nested[i]);
                  }
                  links.forEach(function(a) {
                    if (seen.has(a)) return;
                    seen.add(a);
                    var url = validContentUrl(a.href);
                    if (!url) return;
                    var r = a.getBoundingClientRect();
                    var coversPoint = x >= r.left - 2 && x <= r.right + 2 && y >= r.top - 2 && y <= r.bottom + 2;
                    if (coversPoint) found.push({url:url, area:Math.max(1, r.width * r.height)});
                  });
                }
                var stack = (document.elementsFromPoint && Number.isFinite(x) && Number.isFinite(y)) ? document.elementsFromPoint(x, y) : [e.target];
                for (var s = 0; s < Math.min(stack.length, 10); s++) {
                  var n = stack[s];
                  for (var depth = 0; n && depth < 7; depth++, n = n.parentElement) collect(n);
                }
                if (!found.length && e.target && e.target.closest) {
                  var direct = e.target.closest("a[href]");
                  if (direct) { var directUrl = validContentUrl(direct.href); if (directUrl) return directUrl; }
                }
                found.sort(function(a,b) { return a.area - b.area; });
                return found.length ? found[0].url : "";
              }

              function rememberAction(e) {
                var node = e.target;
                if (!node) return;
                var filmUrl = findFilmLink(e);
                if (filmUrl && (e.type === "pointerdown" || e.type === "touchstart" || e.type === "click")) {
                  window.__cimaLastFilmUrl = filmUrl;
                  window.__cimaLastFilmAt = Date.now();
                }
                var anchor = node.closest ? node.closest("a[href]") : null;
                var chosen = node.closest ? (node.closest("a,button,[role=button],[onclick]") || node) : node;
                try { if (window.CimaBridge) window.CimaBridge.report("[WEBVIEW] "+e.type+" page="+location.href+" tag="+(chosen.tagName||"")+" id="+(chosen.id||"")+" class="+(typeof chosen.className==="string"?chosen.className:"")+" href="+(anchor ? anchor.href : (chosen.href||""))+" filmCandidate="+filmUrl+" trusted="+e.isTrusted); } catch (ignored) {}
                // Some ad overlays receive the first touch while the real control is
                // underneath. Search the hit-test stack and remember the real control,
                // not the overlay DIV, so the original action can be replayed.
                var clickable = null;
                try {
                  var stack = (document.elementsFromPoint && Number.isFinite(e.clientX) && Number.isFinite(e.clientY))
                    ? document.elementsFromPoint(e.clientX, e.clientY) : [node];
                  for (var si = 0; si < Math.min(stack.length, 12) && !clickable; si++) {
                    var hit = stack[si];
                    if (!hit || !hit.closest) continue;
                    var candidate = hit.closest("a,button,input,select,textarea,[role=button],[onclick],[tabindex]");
                    if (candidate && candidate.isConnected) {
                      var rect = candidate.getBoundingClientRect();
                      if (e.clientX >= rect.left - 2 && e.clientX <= rect.right + 2 &&
                          e.clientY >= rect.top - 2 && e.clientY <= rect.bottom + 2) clickable = candidate;
                    }
                  }
                } catch (ignored) {}
                if (!clickable && node.closest) clickable = node.closest("a,button,input,select,textarea,[role=button],[onclick],[tabindex]");
                if (clickable && clickable.isConnected) {
                  window.__cimaLastAction = clickable;
                  window.__cimaLastActionAt = Date.now();
                  window.__cimaLastActionDescription = (clickable.tagName || "") + "." +
                    (typeof clickable.className === "string" ? clickable.className : "") +
                    " " + (clickable.innerText || clickable.getAttribute("aria-label") || "").slice(0, 80);
                  try { if (window.CimaBridge) window.CimaBridge.report("[ACTION CAPTURE] " + window.__cimaLastActionDescription); } catch (ignored) {}
                }
              }

              document.addEventListener("pointerdown", rememberAction, true);
              document.addEventListener("mousedown", rememberAction, true);
              document.addEventListener("touchstart", rememberAction, true);
              document.addEventListener("click", rememberAction, true);

              window.__cimaTakeLastFilmUrl = function() {
                var value = window.__cimaLastFilmUrl || "";
                window.__cimaLastFilmUrl = null;
                return value;
              };

              window.__cimaReplayLastAction = function() {
                var age = Date.now() - (window.__cimaLastActionAt || 0);
                var filmUrl = window.__cimaLastFilmUrl;
                if (filmUrl && Date.now() - (window.__cimaLastFilmAt || 0) <= 8000) {
                  window.__cimaLastFilmUrl = null;
                  location.assign(filmUrl);
                  return true;
                }
                var el = window.__cimaLastAction;
                if (!el || !el.isConnected || age > 5000 || el.__cimaReplayed) return false;
                el.__cimaReplayed = true;
                setTimeout(function() {
                  try { el.dispatchEvent(new MouseEvent("click", {bubbles:true, cancelable:true, view:window})); }
                  catch (e) { try { el.click(); } catch (ignored) {} }
                  setTimeout(function() { try { delete el.__cimaReplayed; } catch (e) {} }, 2000);
                }, 300);
                return true;
              };
            })();
        """.trimIndent()
        target.evaluateJavascript(script, null)
        installMediaDiagnostics(target)
    }

    private fun installMediaDiagnostics(target: WebView) {
        val mediaScript = """
            (function() {
              if (window.__cimaMediaProbeInstalled) return;
              window.__cimaMediaProbeInstalled = true;
              window.__cimaMediaSeen = window.__cimaMediaSeen || {};
              function report(kind, raw) {
                if (!raw) return;
                try {
                  var u = new URL(raw, location.href).href;
                  var low = u.toLowerCase();
                  if (!/\\.(m3u8|mpd|mp4|m4v|webm|mp3|aac|m4s)(\\?|$)/.test(low) && !/(videoplayback|manifest|playlist|master\\.m3u8)/.test(low)) return;
                  if (window.__cimaMediaSeen[u]) return;
                  window.__cimaMediaSeen[u] = true;
                  if (window.CimaBridge) window.CimaBridge.report("[MEDIA " + kind + "] " + u);
                } catch (e) {}
              }
              function scan() {
                try {
                  document.querySelectorAll("video, audio, source, iframe").forEach(function(el) {
                    report(el.tagName.toLowerCase() + ":src", el.currentSrc || el.src || el.getAttribute("src"));
                    if (el.querySelectorAll) el.querySelectorAll("source").forEach(function(src) { report("source", src.src || src.getAttribute("src")); });
                  });
                  performance.getEntriesByType("resource").forEach(function(entry) { report("resource", entry.name); });
                } catch (e) {}
              }
              scan();
              new MutationObserver(scan).observe(document.documentElement || document, {childList:true, subtree:true, attributes:true, attributeFilter:["src"]});
              setInterval(scan, 2500);
            })();
        """.trimIndent()
        target.evaluateJavascript(mediaScript, null)
    }
    private fun isSupportedHost(host: String): Boolean {
        return host.equals("cimaa4u.live", ignoreCase = true) ||
            host.equals("www.cimaa4u.live", ignoreCase = true) ||
            host.equals("cimaa-4u.cam", ignoreCase = true) ||
            host.equals("www.cimaa-4u.cam", ignoreCase = true)
    }

    private fun isPlaybackPage(rawUrl: String): Boolean {
        return try {
            val uri = Uri.parse(rawUrl)
            isSupportedHost(uri.host.orEmpty()) &&
                (uri.path.orEmpty().startsWith("/watch/") || uri.path.orEmpty().startsWith("/episode/"))
        } catch (_: Exception) {
            false
        }
    }

    private fun replayLastUserAction(target: WebView? = null) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastAutomaticReplayAt < 1800) return
        lastAutomaticReplayAt = now
        val active = target ?: if (this::webView.isInitialized) webView else mainWebView
        active.evaluateJavascript(
            "(function(){return window.__cimaReplayLastAction ? window.__cimaReplayLastAction() : false;})()"
        ) { result ->
            if (result == "true") {
                status.text = "تم تجاوز الإعلان وإعادة تنفيذ الضغطة تلقائيًا"
            } else {
                status.text = "تم منع الإعلان؛ لا يوجد إجراء سابق صالح لإعادته"
            }
        }
    }

    private fun continueToCapturedFilm() {
        // The click tracker is isolated per WebView. Read both windows before
        // destroying the popup, because the tapped film URL may be stored there.
        val sources = listOfNotNull(pendingPopup, mainWebView)
        readCapturedFilmUrl(sources, 0) { filmUrl ->
            if (!filmUrl.isNullOrBlank() && isFilmDetailsUrl(filmUrl)) {
                status.text = "تم التقاط رابط الفيلم؛ جارٍ فتح صفحة التفاصيل"
                closeAdPopupAndRestoreMain()
                mainWebView.post { mainWebView.loadUrl(filmUrl) }
            } else {
                status.text = "لم يتم التقاط رابط الفيلم من النافذة الرئيسية أو المنبثقة. اضغط نسخ التشخيص."
                closeAdPopupAndRestoreMain()
            }
        }
    }

    private fun readCapturedFilmUrl(
        sources: List<WebView>,
        index: Int,
        onResult: (String?) -> Unit
    ) {
        if (index >= sources.size) {
            onResult(null)
            return
        }
        sources[index].evaluateJavascript(
            "(function(){return window.__cimaTakeLastFilmUrl ? window.__cimaTakeLastFilmUrl() : '';})()"
        ) { rawResult ->
            val candidate = runCatching {
                org.json.JSONTokener(rawResult ?: "null").nextValue() as? String
            }.getOrNull()
            if (!candidate.isNullOrBlank() && isFilmDetailsUrl(candidate)) {
                onResult(candidate)
            } else {
                readCapturedFilmUrl(sources, index + 1, onResult)
            }
        }
    }

    private fun closeAdPopupAndRestoreMain() {
        pendingPopup?.let { popup ->
            webContainer.removeView(popup)
            popup.stopLoading()
            popup.destroy()
            pendingPopup = null
        }
        webView = mainWebView
        mainWebView.visibility = View.VISIBLE
    }

    private fun isFilmDetailsUrl(rawUrl: String): Boolean {
        return try {
            val uri = Uri.parse(rawUrl)
            (uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("http", ignoreCase = true)) &&
                isSupportedHost(uri.host.orEmpty()) &&
                uri.path.orEmpty().let {
                    it.startsWith("/film/") || it.startsWith("/episode/") ||
                        it.startsWith("/series/") || it.startsWith("/show/") ||
                        it.startsWith("/watch/")
                }
        } catch (_: Exception) {
            false
        }
    }

    private fun openInChrome() {
        try {
            CustomTabsIntent.Builder()
                .setShowTitle(true)
                .setToolbarColor(Color.rgb(16, 16, 16))
                .build()
                .launchUrl(this, Uri.parse(webView.url ?: homeUrl))
        } catch (_: Exception) {
            startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(webView.url ?: homeUrl)))
        }
    }

    private fun closePopup() {
        val popup = pendingPopup ?: return
        if (webView === popup) {
            webContainer.removeView(popup)
            popup.stopLoading()
            popup.destroy()
            pendingPopup = null
            mainWebView.visibility = View.VISIBLE
            webView = mainWebView
            status.text = "CimaView — تم الرجوع للصفحة السابقة"
        } else {
            webContainer.removeView(popup)
            popup.stopLoading()
            popup.destroy()
            pendingPopup = null
        }
    }

    private fun navigateBack() {
        if (!this::webView.isInitialized) return
        if (webView.canGoBack()) {
            webView.goBack()
        } else if (pendingPopup != null && webView === pendingPopup) {
            closePopup()
        } else if (webView.url != homeUrl) {
            webView.loadUrl(homeUrl)
        }
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (this::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else if (pendingPopup != null && webView === pendingPopup) {
            closePopup()
        } else {
            super.onBackPressed()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (this::webView.isInitialized) webView.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        pendingPopup?.let {
            if (this::webContainer.isInitialized) webContainer.removeView(it)
            it.stopLoading()
            it.destroy()
            pendingPopup = null
        }
        if (this::mainWebView.isInitialized) {
            mainWebView.stopLoading()
            mainWebView.destroy()
        }
        super.onDestroy()
    }
}
