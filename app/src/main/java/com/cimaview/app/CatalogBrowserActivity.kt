package com.cimaview.app

import android.app.Activity
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * A simple, user-driven browser for the site's public catalogue.
 * It deliberately does not replay clicks, suppress ads, extract media URLs,
 * or open third-party destinations.
 */
class CatalogBrowserActivity : Activity() {
    private val homeUrl = "https://cimaa4u.live/"
    private lateinit var browser: WebView
    private lateinit var status: TextView

    private fun allowed(uri: Uri): Boolean {
        val host = uri.host.orEmpty().lowercase()
        return (uri.scheme == "https" || uri.scheme == "http") &&
            (host == "cimaa4u.live" || host == "www.cimaa4u.live" ||
             host == "cimaa-4u.cam" || host == "www.cimaa-4u.cam")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(9, 13, 24)
        window.navigationBarColor = Color.rgb(9, 13, 24)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(9, 13, 24))
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(8, 6, 8, 6)
            setBackgroundColor(Color.rgb(17, 24, 39))
        }
        bar.addView(Button(this).apply {
            text = "رجوع"
            setOnClickListener { if (browser.canGoBack()) browser.goBack() else finish() }
        })
        bar.addView(Button(this).apply {
            text = "الرئيسية"
            setOnClickListener { browser.loadUrl(homeUrl) }
        })
        status = TextView(this).apply {
            text = "مكتبة الأفلام والمسلسلات"
            setTextColor(Color.LTGRAY)
            textSize = 12f
            setPadding(12, 8, 12, 8)
        }
        root.addView(bar)
        root.addView(status)
        browser = WebView(this)
        browser.settings.javaScriptEnabled = true
        browser.settings.domStorageEnabled = true
        browser.settings.loadsImagesAutomatically = true
        browser.settings.javaScriptCanOpenWindowsAutomatically = false
        browser.settings.setSupportMultipleWindows(false)
        browser.settings.mediaPlaybackRequiresUserGesture = true
        browser.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val target = request.url
                if (!allowed(target)) {
                    status.text = "تم منع الانتقال إلى موقع خارجي"
                    return true
                }
                return false
            }
            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                status.text = "جارٍ تحميل المكتبة..."
            }
            override fun onPageFinished(view: WebView, url: String) {
                status.text = "المكتبة جاهزة"
            }
        }
        root.addView(browser, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        if (savedInstanceState != null) browser.restoreState(savedInstanceState) else browser.loadUrl(homeUrl)
    }

    override fun onBackPressed() {
        if (::browser.isInitialized && browser.canGoBack()) browser.goBack() else super.onBackPressed()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::browser.isInitialized) browser.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        if (::browser.isInitialized) {
            browser.stopLoading()
            browser.destroy()
        }
        super.onDestroy()
    }
}
