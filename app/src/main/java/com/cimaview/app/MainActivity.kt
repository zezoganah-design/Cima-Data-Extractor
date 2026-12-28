package com.cimaview.app

import android.app.Activity
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Message
import android.view.Gravity
import android.view.View
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.browser.customtabs.CustomTabsIntent

class MainActivity : Activity() {
    private val homeUrl = "https://cimaa4u.live/"
    private lateinit var webView: WebView
    private lateinit var status: TextView
    private lateinit var chromeButton: Button
    private var pendingPopup: WebView? = null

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
            setPadding(8, 6, 8, 6)
            setBackgroundColor(Color.rgb(18, 18, 18))
        }
        val backButton = Button(this).apply {
            text = "رجوع"
            setOnClickListener { navigateBack() }
        }
        val homeButton = Button(this).apply {
            text = "الرئيسية"
            setOnClickListener { webView.loadUrl(homeUrl) }
        }
        chromeButton = Button(this).apply {
            text = "Chrome"
            setOnClickListener { openInChrome() }
        }
        toolbar.addView(backButton)
        toolbar.addView(homeButton)
        toolbar.addView(chromeButton)

        status = TextView(this).apply {
            text = "CimaView — يتم تجهيز المتصفح الداخلي"
            setTextColor(Color.LTGRAY)
            textSize = 12f
            setPadding(12, 6, 12, 6)
            setBackgroundColor(Color.rgb(12, 12, 12))
        }

        webView = WebView(this)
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
            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val popup = WebView(this@MainActivity)
                popup.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    javaScriptCanOpenWindowsAutomatically = true
                    setSupportMultipleWindows(false)
                    loadsImagesAutomatically = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                }
                CookieManager.getInstance().setAcceptThirdPartyCookies(popup, true)
                pendingPopup?.let {
                    it.stopLoading()
                    it.destroy()
                }
                pendingPopup = popup
                var forwarded = false
                popup.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(v: WebView, url: String) {
                        if (!forwarded && (url.startsWith("https://") || url.startsWith("http://")) && url != "about:blank") {
                            forwarded = true
                            webView.loadUrl(url)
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
                return false
            }

            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                return super.shouldInterceptRequest(view, request)
            }

            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                status.text = "CimaView — جارٍ تحميل الصفحة"
                chromeButton.visibility = View.GONE
            }

            override fun onPageFinished(view: WebView, url: String) {
                status.text = "CimaView — تم تحميل الصفحة"
                pendingPopup?.let {
                    it.stopLoading()
                    it.destroy()
                    pendingPopup = null
                }
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: android.webkit.WebResourceError
            ) {
                if (request.isForMainFrame) {
                    status.text = "تعذر تحميل الموقع داخل المتصفح الداخلي. يمكنك فتحه عبر Chrome."
                    chromeButton.visibility = View.VISIBLE
                }
            }

            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: android.net.http.SslError) {
                handler.cancel()
                status.text = "تعذر التحقق من أمان اتصال الموقع."
                chromeButton.visibility = View.VISIBLE
            }
        }

        root.addView(toolbar)
        root.addView(status)
        root.addView(webView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState)
        } else {
            webView.loadUrl(homeUrl)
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

    private fun navigateBack() {
        if (!this::webView.isInitialized) return
        if (webView.canGoBack()) {
            webView.goBack()
        } else if (webView.url != homeUrl) {
            webView.loadUrl(homeUrl)
        }
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (this::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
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
            it.stopLoading()
            it.destroy()
            pendingPopup = null
        }
        if (this::webView.isInitialized) {
            webView.stopLoading()
            webView.destroy()
        }
        super.onDestroy()
    }
}
