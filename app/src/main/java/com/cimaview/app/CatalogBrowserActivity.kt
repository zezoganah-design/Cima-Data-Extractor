package com.cimaview.app

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.webkit.WebResourceRequest
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONTokener

/**
 * Loads the public catalogue and presents only visible title/poster metadata
 * in a CimaView-style grid. Playback URLs and hidden page data are not collected.
 */
class CatalogBrowserActivity : Activity() {
    private val homeUrl = "https://cimaa-4u.cam/"
    private lateinit var browser: WebView
    private lateinit var status: TextView
    private val collected = JSONArray()
    private val collectedUrls = mutableSetOf<String>()
    private var nextPageUrl: String? = null
    private var selectedFilter: String = "all"
    private var detailPageMode: Boolean = false

    private fun allowed(url: android.net.Uri): Boolean {
        val host = url.host.orEmpty().lowercase()
        return (url.scheme == "https" || url.scheme == "http") &&
            (host == "cimaa4u.live" || host == "www.cimaa4u.live" ||
             host == "cimaa-4u.cam" || host == "www.cimaa-4u.cam")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedFilter = intent.getStringExtra("catalog_filter")?.takeIf { it == "movie" || it == "series" } ?: "all"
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
            text = "جارٍ تحميل مكتبة CimaView..."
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
        browser.addJavascriptInterface(object {
            @JavascriptInterface
            fun loadMore(filter: String) {
                runOnUiThread {
                    selectedFilter = if (filter == "movie" || filter == "series") filter else "all"
                    val target = nextPageUrl
                    if (target.isNullOrBlank()) {
                        status.text = "لا توجد صفحات إضافية متاحة"
                        return@runOnUiThread
                    }
                    val parsedTarget = runCatching { android.net.Uri.parse(target) }.getOrNull()
                    if (parsedTarget == null || !allowed(parsedTarget)) {
                        status.text = "تعذر فتح الصفحة التالية لأنها خارج نطاق الموقع المسموح"
                        return@runOnUiThread
                    }
                    nextPageUrl = null
                    status.text = "جارٍ تحميل الدفعة التالية..."
                    browser.loadUrl(parsedTarget.toString())
                }
            }
        }, "CimaBridge")
        browser.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (!allowed(request.url)) {
                    status.text = "تم منع الانتقال إلى موقع خارجي"
                    return true
                }
                val path = request.url.path.orEmpty().lowercase()
                val isWorkPage = path.contains("/film/") || path.contains("/movie/") ||
                    path.contains("/series/") || path.contains("/episode/") || path.contains("/show/")
                if (isWorkPage) {
                    detailPageMode = true
                    // Continue the established film-details -> Watch -> server -> play
                    // flow in CimaView's dedicated WebView, never in an external browser.
                    runCatching {
                        startActivity(
                            android.content.Intent(this@CatalogBrowserActivity, MainActivity::class.java)
                                .putExtra("start_url", request.url.toString())
                        )
                    }.onFailure {
                        status.text = "تعذر فتح صفحة العمل داخل CimaView"
                    }
                    return true
                }
                detailPageMode = false
                return false
            }

            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                if (!url.contains("__cimaview_catalog__")) status.text = "جارٍ تحميل الصفحة..."
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (url.contains("__cimaview_catalog__")) {
                    detailPageMode = false
                    status.text = "كتالوج CimaView"
                    return
                }
                if (detailPageMode) {
                    status.text = "صفحة العمل — يمكنك متابعة المشاهدة من مشغل الموقع"
                    return
                }
                status.text = "جارٍ جمع بطاقات الأفلام والمسلسلات..."
                extractVisibleCards()
            }
        }
        root.addView(browser, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        if (savedInstanceState != null) {
            browser.restoreState(savedInstanceState)
        } else {
            val requestedUrl = intent.getStringExtra("start_url")
            val target = requestedUrl?.let { runCatching { android.net.Uri.parse(it) }.getOrNull() }
            val targetPath = target?.path.orEmpty().lowercase()
            val isWorkPage = target != null && allowed(target) && (
                targetPath.contains("/film/") || targetPath.contains("/movie/") ||
                targetPath.contains("/series/") || targetPath.contains("/episode/") ||
                targetPath.contains("/show/")
            )
            if (isWorkPage) {
                runCatching {
                    startActivity(
                        android.content.Intent(this, MainActivity::class.java)
                            .putExtra("start_url", target.toString())
                    )
                }
                finish()
                return
            }
            browser.loadUrl(if (target != null && allowed(target)) target.toString() else homeUrl)
        }
    }

    private fun extractVisibleCards() {
        val script = """
            (function() {
              const found = [];
              const seen = new Set();
              const nodes = document.querySelectorAll('a.show-card, a[href*="/film/"], a[href*="/series/"], a[href*="/episode/"], a[href*="/show/"]');
              nodes.forEach(a => {
                try {
                  const u = new URL(a.href, location.href);
                  const host = u.hostname.toLowerCase();
                  if (!['cimaa4u.live','www.cimaa4u.live','cimaa-4u.cam','www.cimaa-4u.cam'].includes(host)) return;
                  const path = u.pathname.toLowerCase();
                  const isMovie = path.includes('/film/');
                  const isSeries = path.includes('/series/') || path.includes('/episode/') || path.includes('/show/');
                  if (!isMovie && !isSeries) return;
                  if (seen.has(u.href)) return;
                  const img = a.querySelector('img');
                  const titleNode = a.querySelector('h2,h3,.title,[class*="title"]');
                  let title = (titleNode && titleNode.textContent) || (img && img.alt) || a.getAttribute('title') || a.textContent || '';
                  title = title.replace(/\s+/g, ' ').trim();
                  if (!title || title.length < 2) return;
                  let image = img ? (img.currentSrc || img.src || img.getAttribute('data-src') || img.getAttribute('data-original') || '') : '';
                  if (image) image = new URL(image, location.href).href;
                  seen.add(u.href);
                  found.push({title:title, url:u.href, image:image, kind:isMovie?'movie':'series'});
                } catch(e) {}
              });
              const next = document.querySelector(
                'a[rel="next"], link[rel="next"], .pagination a.next, a.next.page-numbers, ' +
                '.page-numbers:not(.current), .nav-links a, a[aria-label*="Next"], a[aria-label*="التالي"]'
              );
              const nextUrl = next ? new URL(next.href, location.href).href : '';
              return JSON.stringify({items:found.slice(0, 80), next:nextUrl});
            })();
        """.trimIndent()
        browser.evaluateJavascript(script) { raw ->
            try {
                val jsonText = JSONTokener(raw ?: "null").nextValue() as? String ?: return@evaluateJavascript
                val result = org.json.JSONObject(jsonText)
                val items = result.optJSONArray("items") ?: JSONArray()
                nextPageUrl = result.optString("next").takeIf { it.isNotBlank() && it != "null" }
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val link = item.optString("url")
                    if (link.isNotBlank() && collectedUrls.add(link)) collected.put(item)
                }
                if (collected.length() == 0) {
                    status.text = "لم نعثر على بطاقات ظاهرة؛ يمكنك تصفح الموقع مباشرة"
                    return@evaluateJavascript
                }
                status.text = "تم تحديث الكتالوج — إجمالي الأعمال: " + collected.length()
                renderCatalog(collected)
            } catch (_: Exception) {
                status.text = "تعذر تجهيز البطاقات؛ يمكنك تصفح الموقع مباشرة"
            }
        }
    }

    private fun escape(value: String): String =
        value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\"", "&quot;").replace("'", "&#39;")

    private fun renderCatalog(items: JSONArray) {
        val cards = StringBuilder()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val title = escape(item.optString("title"))
            val url = escape(item.optString("url"))
            val image = escape(item.optString("image"))
            val kind = escape(item.optString("kind"))
            val visible = selectedFilter == "all" || selectedFilter == kind
            val poster = if (image.isNotBlank()) {
                "background-image:linear-gradient(0deg,#050912dd,transparent 65%),url('$image');"
            } else {
                "background:linear-gradient(145deg,#31556b,#101827 65%,#68456e);"
            }
            cards.append(
                "<a class='card' data-kind='$kind' style='display:${if (visible) "block" else "none"}' href='$url'><div class='poster' style=\"$poster\"></div>" +
                "<div class='name'>$title</div><div class='meta'>${if (kind == "movie") "فيلم" else "مسلسل"}</div></a>"
            )
        }
        val html = """
            <!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8">
            <meta name="viewport" content="width=device-width,initial-scale=1">
            <style>
              *{box-sizing:border-box}body{margin:0;padding:14px;background:#090d18;color:#f5f7fb;font-family:system-ui,sans-serif}
              h2{font-size:21px;margin:8px 2px 14px}.filters{display:flex;gap:8px;margin-bottom:16px}
              button{border:1px solid #29364d;border-radius:22px;padding:9px 16px;background:#151f31;color:#fff}
              button.active{background:#16dbc6;color:#06211f;font-weight:700}
              .grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px}
              .card{display:block;text-decoration:none;color:#f5f7fb;min-width:0}
              .poster{aspect-ratio:2/2.8;border-radius:15px;background-size:cover;background-position:center;background-color:#18243a;border:1px solid #34425a}
              .name{font-size:14px;font-weight:700;padding:8px 3px 2px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
              .meta{font-size:11px;color:#a8b4c8;padding:0 3px 8px}
              .empty{color:#a8b4c8;text-align:center;padding:28px}
              .more{display:inline-block;text-decoration:none;border:1px solid #16dbc6;border-radius:22px;padding:10px 18px;color:#16dbc6}
            </style></head><body>
            <h2>اكتشف مكتبة الأفلام والمسلسلات</h2>
            <div class="filters"><button class="${if (selectedFilter == "all") "active" else ""}" data-filter="all">الكل</button><button class="${if (selectedFilter == "movie") "active" else ""}" data-filter="movie">أفلام</button><button class="${if (selectedFilter == "series") "active" else ""}" data-filter="series">مسلسلات</button></div>
            <div class="grid" id="cards">$cards</div>
            <div style="text-align:center;padding:18px">
              <button class='more' id='loadMore' ${if (nextPageUrl.isNullOrBlank()) "disabled style='opacity:.45'" else ""}>تحميل المزيد</button>
            </div>
            <script>
              document.querySelectorAll('[data-filter]').forEach(b=>b.addEventListener('click',()=>{
                document.querySelectorAll('[data-filter]').forEach(x=>x.classList.toggle('active',x===b));
                document.querySelectorAll('.card').forEach(c=>c.style.display=(b.dataset.filter==='all'||c.dataset.kind===b.dataset.filter)?'block':'none');
              }));
              document.getElementById('loadMore').addEventListener('click',()=>{
                const b=document.getElementById('loadMore');
                if(b.disabled)return;
                b.disabled=true;b.textContent='جارٍ التحميل...';
                if(window.CimaBridge) CimaBridge.loadMore(document.querySelector('[data-filter].active')?.dataset.filter || 'all');
                else {b.disabled=false;b.textContent='تعذر التحميل؛ أعد المحاولة';}
              });
            </script></body></html>
        """.trimIndent()
        browser.loadDataWithBaseURL(
            "https://cimaa-4u.cam/__cimaview_catalog__/",
            html,
            "text/html",
            "UTF-8",
            null
        )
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
