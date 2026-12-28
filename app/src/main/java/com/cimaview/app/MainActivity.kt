package com.cimaview.app

import android.app.Activity
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.browser.customtabs.CustomTabsIntent

class MainActivity : Activity() {
    private val homeUrl = "https://cimaa4u.live/"
    private var tabOpened = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(9, 9, 9)
        window.navigationBarColor = Color.rgb(9, 9, 9)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 28, 28, 28)
            setBackgroundColor(Color.rgb(9, 9, 9))
        }
        val title = TextView(this).apply {
            text = "CimaView"
            setTextColor(Color.WHITE)
            textSize = 28f
            gravity = Gravity.CENTER
        }
        val message = TextView(this).apply {
            text = "يتم فتح الموقع عبر متصفح Chrome لضمان توافق الاتصال وتشغيل الصفحات."
            setTextColor(Color.LTGRAY)
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 24)
        }
        val openButton = Button(this).apply {
            text = "فتح الموقع"
            setOnClickListener { openWebsite() }
        }
        root.addView(title)
        root.addView(message)
        root.addView(openButton)
        setContentView(root)

        if (savedInstanceState == null) openWebsite()
        else tabOpened = savedInstanceState.getBoolean("tab_opened", false)
    }

    private fun openWebsite() {
        try {
            val customTabs = CustomTabsIntent.Builder()
                .setShowTitle(true)
                .setToolbarColor(Color.rgb(16, 16, 16))
                .build()
            tabOpened = true
            customTabs.launchUrl(this, Uri.parse(homeUrl))
        } catch (_: Exception) {
            tabOpened = false
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(homeUrl))
            startActivity(intent)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("tab_opened", tabOpened)
        super.onSaveInstanceState(outState)
    }
}