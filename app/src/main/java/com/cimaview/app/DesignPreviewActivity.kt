package com.cimaview.app

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        showScreen("home")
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
            val poster = TextView(this).apply {
                text = "▶"
                gravity = Gravity.CENTER
                textSize = 28f
                setTextColor(teal)
                background = rounded(Color.rgb(38, 52, 68), 14f)
                height = dp(145)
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
                content.addView(button("تصفح مكتبة الأفلام والمسلسلات الفعلية", { openCatalog() }, true))
                sectionTitle("معاينة شكل الأقسام")
                content.addView(text("العناوين التالية أمثلة للتصميم. اضغط زر تصفح المكتبة لعرض المحتوى الفعلي.", 12f, muted))
                sectionTitle("أحدث الأفلام")
                shelf(films, "movie")
                sectionTitle("أحدث المسلسلات")
                shelf(shows, "series")
            }
            "movies" -> {
                sectionTitle("الأفلام")
                content.addView(text("هذه قائمة توضيحية للتصميم وليست بيانات الموقع الحية.", 12f, muted))
                content.addView(button("فتح مكتبة الأفلام الفعلية", { openCatalog() }, true))
                films.forEach { name -> content.addView(button("🎬  $name　　2026", { showScreen("movie") })) }
            }
            "series" -> {
                sectionTitle("المسلسلات")
                content.addView(text("هذه قائمة توضيحية للتصميم وليست بيانات الموقع الحية.", 12f, muted))
                content.addView(button("فتح مكتبة المسلسلات الفعلية", { openCatalog() }, true))
                shows.forEach { name -> content.addView(button("📺  $name　　2025", { showScreen("series-detail") })) }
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

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
