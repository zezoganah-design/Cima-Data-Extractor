package com.cimaview.app

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.BitmapFactory
import android.widget.ImageView
import android.os.Handler
import android.os.Looper
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

class DesignPreviewActivity : Activity() {
    private val bg = Color.rgb(9, 13, 24)
    private val panel = Color.rgb(17, 24, 39)
    private val teal = Color.rgb(22, 219, 198)
    private val white = Color.rgb(245, 247, 251)
    private val muted = Color.rgb(168, 180, 200)
    private lateinit var content: LinearLayout
    private var current = "home"
    private val films = listOf("المهمة الأخيرة", "مدينة الظلال", "رحلة مجهولة", "الطريق الطويل")
    private val shows = listOf("القهوة المالحة", "حكاية جديدة", "ليالي المدينة", "ما وراء الباب")
    private var catalogueFetcher: WebView? = null
    private val syncItems = linkedMapOf<String, JSONObject>()
    private var syncPageCount = 0
    private val mainHandler = Handler(Looper.getMainLooper())
    private val cataloguePrefs by lazy { getSharedPreferences("cimaview_catalogue", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        showScreen("home")
        startCatalogueSync()
    }

    private fun rounded(color: Int, radius: Float = 18f): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = radius }

    private fun text(value: String, size: Float = 15f, color: Int = white, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.RIGHT
            textDirection = View.TEXT_DIRECTION_RTL
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 5, 0, 5)
        }

    private fun button(value: String, action: () -> Unit, primary: Boolean = false): Button =
        Button(this).apply {
            text = value
            isAllCaps = false
            textSize = 13f
            setTextColor(if (primary) Color.rgb(6, 33, 31) else white)
            background = rounded(if (primary) teal else Color.rgb(21, 31, 49), 28f)
            setPadding(18, 5, 18, 5)
            setOnClickListener { action() }
        }

    private fun sectionTitle(value: String) {
        content.addView(text(value, 21f, white, true))
    }

    private fun card(title: String, subtitle: String, action: () -> Unit) {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 10, 10, 10)
            background = rounded(panel)
            setOnClickListener { action() }
        }
        val poster = TextView(this).apply {
            text = "▶"
            textSize = 28f
            gravity = Gravity.CENTER
            setTextColor(teal)
            background = rounded(Color.rgb(38, 52, 68), 14f)
            height = dp(145)
        }
        item.addView(poster)
        item.addView(text(title, 14f, white, true))
        item.addView(text(subtitle, 11f, muted))
        content.addView(item, LinearLayout.LayoutParams(0, -2, 1f).apply {
            marginStart = dp(5); marginEnd = dp(5)
        })
    }

    private fun shelf(items: List<String>, kind: String) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        items.take(2).forEach { name ->
            val wrapper = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val poster = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = rounded(Color.rgb(38, 52, 68), 14f)
                layoutParams = LinearLayout.LayoutParams(-1, dp(175))
                clipToOutline = true
            }
            wrapper.addView(poster)
            wrapper.addView(text(name, 14f, white, true))
            wrapper.addView(text(if (kind == "movie") "فيلم · 2026" else "مسلسل · 2025", 11f, muted))
            wrapper.setOnClickListener { showScreen(if (kind == "movie") "movie" else "series") }
            row.addView(wrapper, LinearLayout.LayoutParams(0, -2, 1f).apply {
                marginStart = dp(5); marginEnd = dp(5)
            })
        }
        content.addView(row)
    }

    private fun openCatalog() {
        startActivity(android.content.Intent(this, CatalogBrowserActivity::class.java))
    }


    private fun cachedItems(kind: String): List<JSONObject> {
        val raw = cataloguePrefs.getString("items", null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { array.optJSONObject(it) }
                .filter { it.optString("kind") == kind }
        }.getOrDefault(emptyList())
    }

    private fun openCatalog(itemUrl: String? = null) {
        // Keep the established in-app catalogue flow; it owns the Watch/server/play sequence.
        val intent = android.content.Intent(this, CatalogBrowserActivity::class.java)
        if (!itemUrl.isNullOrBlank()) intent.putExtra("start_url", itemUrl)
        startActivity(intent)
    }

    private fun addCatalogShelf(kind: String, limit: Int) {
        val items = cachedItems(kind).take(limit)
        if (items.isEmpty()) {
            content.addView(text("جارٍ تحميل الأعمال الفعلية من المكتبة...", 12f, muted))
            return
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        items.forEach { item ->
            val title = item.optString("title", "عمل بدون عنوان")
            val wrapper = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(8), dp(8), dp(8), dp(8))
                background = rounded(panel)
                setOnClickListener { openCatalog(item.optString("url")) }
            }
            val poster = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = rounded(Color.rgb(38, 52, 68), 14f)
                layoutParams = LinearLayout.LayoutParams(-1, dp(145))
                clipToOutline = true
            }
            loadPoster(item.optString("image"), poster)
            wrapper.addView(poster)
            wrapper.addView(text(title, 13f, white, true))
            wrapper.addView(text(if (kind == "movie") "فيلم" else "مسلسل", 11f, muted))
            row.addView(wrapper, LinearLayout.LayoutParams(0, -2, 1f).apply {
                marginStart = dp(5); marginEnd = dp(5)
            })
        }
        content.addView(row)
    }

    private fun showCatalogList(kind: String) {
        val items = cachedItems(kind)
        content.addView(text("إجمالي الأعمال المتاحة: ${items.size}", 12f, muted))
        if (items.isEmpty()) {
            content.addView(text("جارٍ تحميل المكتبة الفعلية. اسحب للتحديث أو افتح الكتالوج الكامل.", 13f, muted))
        } else {
            items.forEach { item ->
                val title = item.optString("title", "عمل بدون عنوان")
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                    background = rounded(panel)
                    setOnClickListener { openCatalog(item.optString("url")) }
                }
                val poster = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background = rounded(Color.rgb(38, 52, 68), 10f)
                    layoutParams = LinearLayout.LayoutParams(dp(82), dp(112))
                    clipToOutline = true
                }
                loadPoster(item.optString("image"), poster)
                row.addView(poster)
                row.addView(text(title, 14f, white, true), LinearLayout.LayoutParams(0, -2, 1f).apply {
                    marginStart = dp(12)
                })
                content.addView(row, LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = dp(8)
                })
            }
        }
        content.addView(button("تحميل الصفحة التالية", { loadNextCatalogPage(kind) }, true))
        content.addView(button("فتح الكتالوج الكامل", { openCatalogSection("all") }))
    }

    private fun loadNextCatalogPage(kind: String) {
        val nextUrl = cataloguePrefs.getString("next_page_url", null)
        if (nextUrl.isNullOrBlank()) {
            content.addView(text("لا توجد صفحة تالية محفوظة حالياً. حدّث المكتبة أولاً.", 12f, muted))
            return
        }
        val uri = runCatching { android.net.Uri.parse(nextUrl) }.getOrNull()
        val host = uri?.host.orEmpty().lowercase()
        if (uri == null || uri.scheme != "https" ||
            host !in setOf("cimaa4u.live", "www.cimaa4u.live", "cimaa-4u.cam", "www.cimaa-4u.cam")) {
            content.addView(text("تعذر تحميل الصفحة التالية: رابط غير مسموح.", 12f, muted))
            return
        }
        content.addView(text("جارٍ تحميل أعمال إضافية داخل التطبيق...", 12f, muted))
        val fetcher = WebView(this)
        addContentView(fetcher, android.widget.FrameLayout.LayoutParams(1, 1, Gravity.TOP or Gravity.START))
        fetcher.settings.javaScriptEnabled = true
        fetcher.settings.domStorageEnabled = true
        fetcher.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                val script = """
                    (function() {
                      const found=[], seen=new Set();
                      document.querySelectorAll('.show-card,a.show-card,a[href*="/film/"],a[href*="/movie/"],a[href*="/series/"],a[href*="/episode/"],a[href*="/show/"]').forEach(node=>{
                        try {
                          const a=node.matches('a[href]')?node:(node.querySelector('a[href]')||node.closest('a[href]'));
                          const raw=(a&&a.href)||node.getAttribute('data-href')||node.getAttribute('data-url')||'';
                          if(!raw)return;
                          const u=new URL(raw,location.href);
                          if(!['cimaa4u.live','www.cimaa4u.live','cimaa-4u.cam','www.cimaa-4u.cam'].includes(u.hostname.toLowerCase()))return;
                          const p=u.pathname.toLowerCase();
                          const movie=p.includes('/film/')||p.includes('/movie/');
                          const series=p.includes('/series/')||p.includes('/episode/')||p.includes('/show/');
                          if((!movie&&!series)||seen.has(u.href))return;
                          const img=node.querySelector('img')||(a&&a.querySelector('img'));
                          const titleNode=node.querySelector('h2,h3,.title,[class*="title"]')||(a&&a.querySelector('h2,h3,.title,[class*="title"]'));
                          let title=(titleNode&&titleNode.textContent)||(img&&img.alt)||(a&&a.getAttribute('title'))||node.textContent||'';
                          title=title.replace(/\\s+/g,' ').trim();
                          if(title.length<2)return;
                          let image=img?(img.currentSrc||img.src||img.getAttribute('data-src')||img.getAttribute('data-original')||img.getAttribute('data-lazy-src')||''):'';
                          if(image)image=new URL(image,location.href).href;
                          seen.add(u.href);found.push({title:title,url:u.href,image:image,kind:movie?'movie':'series'});
                        } catch(e) {}
                      });
                      const n=document.querySelector('a[rel="next"],.pagination a.next,a.next.page-numbers,a[aria-label*="التالي"],a[aria-label*="Next"]');
                      return JSON.stringify({items:found,next:n?new URL(n.href,location.href).href:''});
                    })();
                """.trimIndent()
                view.evaluateJavascript(script) { raw ->
                    runCatching {
                        val json = JSONTokener(raw ?: "null").nextValue() as? String ?: ""
                        val result = JSONObject(json)
                        val merged = JSONArray(cataloguePrefs.getString("items", "[]") ?: "[]")
                        val known = mutableSetOf<String>()
                        for (i in 0 until merged.length()) known.add(merged.optJSONObject(i)?.optString("url").orEmpty())
                        val fresh = result.optJSONArray("items") ?: JSONArray()
                        var added = 0
                        for (i in 0 until fresh.length()) {
                            val item = fresh.optJSONObject(i) ?: continue
                            val itemUrl = item.optString("url")
                            if (item.optString("kind") == kind && itemUrl.isNotBlank() && known.add(itemUrl)) {
                                merged.put(item)
                                added++
                            }
                        }
                        val next = result.optString("next")
                        val nextUri = runCatching { android.net.Uri.parse(next) }.getOrNull()
                        val nextHost = nextUri?.host.orEmpty().lowercase()
                        val safeNext = nextUri != null && nextUri.scheme == "https" &&
                            nextHost in setOf("cimaa4u.live", "www.cimaa4u.live", "cimaa-4u.cam", "www.cimaa-4u.cam")
                        cataloguePrefs.edit().putString("items", merged.toString())
                            .putString("next_page_url", if (safeNext) next else "").apply()
                        runOnUiThread {
                            fetcher.stopLoading()
                            fetcher.destroy()
                            showScreen(current)
                            content.addView(text(if (added > 0) "تمت إضافة $added عمل جديد داخل قسم " + (if (kind == "movie") "الأفلام" else "المسلسلات") + ". إجمالي الأعمال: " + cachedItems(kind).size else "لم تُضف أعمال جديدة من نوع هذا القسم في الصفحة التالية.", 12f, muted))
                        }
                    }.onFailure {
                        runOnUiThread {
                            fetcher.stopLoading()
                            fetcher.destroy()
                            content.addView(text("تعذر قراءة الصفحة التالية. حاول مرة أخرى.", 12f, muted))
                        }
                    }
                }
            }
        }
        fetcher.loadUrl(nextUrl)
    }

    private fun openCatalogSection(kind: String) {
        val intent = android.content.Intent(this, CatalogBrowserActivity::class.java)
        intent.putExtra("catalog_filter", kind)
        startActivity(intent)
    }

    private fun loadPoster(url: String, target: ImageView) {
        if (url.isBlank()) return
        Thread {
            val bitmap = runCatching {
                val connection = java.net.URL(url).openConnection().apply {
                    connectTimeout = 8000
                    readTimeout = 10000
                }
                connection.getInputStream().use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bitmap != null) mainHandler.post { target.setImageBitmap(bitmap) }
        }.start()
    }

    private fun startCatalogueSync() {
        if (catalogueFetcher != null) return
        syncItems.clear()
        syncPageCount = 0
        val fetcher = WebView(this)
        catalogueFetcher = fetcher
        addContentView(fetcher, android.widget.FrameLayout.LayoutParams(1, 1, Gravity.TOP or Gravity.START))
        fetcher.settings.javaScriptEnabled = true
        fetcher.settings.domStorageEnabled = true
        fetcher.settings.loadsImagesAutomatically = true
        fetcher.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                syncPageCount++
                val script = """
                    (function() {
                      const found = [], seen = new Set();
                      document.querySelectorAll('.show-card, a.show-card, a[href*="/film/"], a[href*="/series/"], a[href*="/episode/"], a[href*="/show/"]').forEach(node => {
                        try {
                          const a = node.matches('a[href]') ? node : (node.querySelector('a[href]') || node.closest('a[href]'));
                          const rawHref = (a && a.href) || node.getAttribute('data-href') || node.getAttribute('data-url') || '';
                          if (!rawHref) return;
                          const u = new URL(rawHref, location.href);
                          if (!['cimaa4u.live','www.cimaa4u.live','cimaa-4u.cam','www.cimaa-4u.cam'].includes(u.hostname.toLowerCase())) return;
                          const path = u.pathname.toLowerCase();
                          const movie = path.includes('/film/') || path.includes('/movie/');
                          const series = path.includes('/series/') || path.includes('/episode/') || path.includes('/show/');
                          if ((!movie && !series) || seen.has(u.href)) return;
                          const img = node.querySelector('img') || (a && a.querySelector('img'));
                          const titleNode = node.querySelector('h2,h3,.title,[class*="title"]') || (a && a.querySelector('h2,h3,.title,[class*="title"]'));
                          let title = (titleNode && titleNode.textContent) || (img && img.alt) || (a && a.getAttribute('title')) || node.getAttribute('title') || node.textContent || '';
                          title = title.replace(/\s+/g, ' ').trim();
                          if (title.length < 2) return;
                          let image = img ? (img.currentSrc || img.src || img.getAttribute('data-src') || img.getAttribute('data-original') || img.getAttribute('data-lazy-src') || '') : '';
                          if (image) image = new URL(image, location.href).href;
                          seen.add(u.href);
                          found.push({title:title,url:u.href,image:image,kind:movie?'movie':'series'});
                        } catch(e) {}
                      });
                      const next = document.querySelector('a[rel="next"], .pagination a.next, a.next.page-numbers, a[aria-label*="التالي"]');
                      const nextUrl = next ? new URL(next.href, location.href).href : '';
                      return JSON.stringify({items:found, next:nextUrl});
                    })();
                """.trimIndent()
                view.evaluateJavascript(script) { raw ->
                    val json = runCatching { JSONTokener(raw ?: "null").nextValue() as? String }.getOrNull()
                    if (!json.isNullOrBlank()) {
                        runCatching {
                            val result = JSONObject(json)
                            val items = result.optJSONArray("items") ?: JSONArray()
                            for (i in 0 until items.length()) {
                                val item = items.optJSONObject(i) ?: continue
                                val itemUrl = item.optString("url")
                                if (itemUrl.isNotBlank()) syncItems[itemUrl] = item
                            }
                            val next = result.optString("next")
                            val nextUri = runCatching { android.net.Uri.parse(next) }.getOrNull()
                            val host = nextUri?.host.orEmpty().lowercase()
                            val safeNext = nextUri != null && nextUri.scheme == "https" &&
                                host in setOf("cimaa4u.live", "www.cimaa4u.live", "cimaa-4u.cam", "www.cimaa-4u.cam")
                            if (safeNext && syncPageCount < 40 && next != url && syncItems.size < 2000) {
                                view.loadUrl(next)
                            } else if (syncItems.isNotEmpty()) {
                                val all = JSONArray()
                                syncItems.values.forEach { all.put(it) }
                                cataloguePrefs.edit().putString("items", all.toString()).putString("next_page_url", if (safeNext) next else "").apply()
                                runOnUiThread { showScreen(current) }
                            }
                        }
                    }
                }
            }
        }
        fetcher.loadUrl("https://cimaa-4u.cam/")
    }

    private fun showScreen(screen: String) {
        current = screen
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(16), dp(12), dp(16), dp(8))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(text("Cima", 25f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(text("View", 25f, teal, true))
        root.addView(header)
        root.addView(text("ابحث عن فيلم أو مسلسل 　⌕", 14f, muted).apply {
            setPadding(dp(14), dp(12), dp(14), dp(12)); background = rounded(panel)
        })
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(8))
        }
        listOf("الرئيسية" to "home", "الأفلام" to "movies", "المسلسلات" to "series").forEach { pair ->
            tabs.addView(button(pair.first, { showScreen(pair.second) }, screen == pair.second),
                LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(4); marginEnd = dp(4) })
        }
        root.addView(tabs)
        val scroll = ScrollView(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, dp(18))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        when (screen) {
            "home" -> {
                val hero = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(20), dp(24), dp(20), dp(24))
                    background = rounded(Color.rgb(35, 52, 72), 22f)
                }
                hero.addView(text("اكتشف عالم المشاهدة", 27f, white, true))
                hero.addView(text("أفلام ومسلسلات في مكان واحد", 14f, muted))
                hero.addView(button("استكشف الأفلام", { showScreen("movies") }, true))
                content.addView(hero)
                content.addView(button("فتح مكتبة الأفلام والمسلسلات", { openCatalog() }, true))
                sectionTitle("أحدث الأفلام")
                addCatalogShelf("movie", 2)
                content.addView(button("عرض كل الأفلام", { showScreen("movies") }))
                sectionTitle("أحدث المسلسلات")
                addCatalogShelf("series", 2)
                content.addView(button("عرض كل المسلسلات", { showScreen("series") }))
            }
            "movies" -> {
                sectionTitle("الأفلام")
                showCatalogList("movie")
            }
            "series" -> {
                sectionTitle("المسلسلات")
                showCatalogList("series")
            }
            "movie" -> {
                sectionTitle("تفاصيل الفيلم")
                content.addView(text("🎬", 64f, teal))
                content.addView(text("فيلم مختار", 27f, white, true))
                content.addView(text("2026　 •　 خيال علمي　 •　 ★ 8.4", 13f, teal))
                content.addView(text("نبذة عن الفيلم ومعلومات الإنتاج والتصنيف.", 15f, muted))
                content.addView(button("مشاهدة الآن", { showScreen("player") }, true))
                sectionTitle("مصادر المشاهدة")
                content.addView(text("تُضاف المصادر المصرح باستخدامها هنا.", 13f, muted))
            }
            "series-detail" -> {
                sectionTitle("تفاصيل المسلسل")
                content.addView(text("📺", 64f, teal))
                content.addView(text("مسلسل مختار", 27f, white, true))
                content.addView(text("الموسم الأول", 16f, teal, true))
                (1..10).forEach { n ->
                    content.addView(button("الحلقة $n　　▶", { showScreen("player") }))
                }
            }
            "player" -> {
                sectionTitle("مشغل CimaView")
                val player = TextView(this).apply {
                    text = "▶\n\nمعاينة المشغل"
                    textSize = 24f
                    gravity = Gravity.CENTER
                    setTextColor(teal)
                    background = rounded(Color.BLACK, 18f)
                    height = dp(220)
                }
                content.addView(player)
                content.addView(text("واجهة تجريبية فقط؛ لا يتم تشغيل محتوى في هذه المرحلة.", 13f, muted))
            }
        }
        root.addView(button("فتح التطبيق الحالي  ↗", {
            startActivity(android.content.Intent(this, MainActivity::class.java))
        }))
        setContentView(root)
    }

    override fun onDestroy() {
        catalogueFetcher?.let {
            it.stopLoading()
            it.destroy()
            catalogueFetcher = null
        }
        super.onDestroy()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
