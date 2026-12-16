package com.fischmacro.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private val REQ_CAPTURE = 42
    private lateinit var col: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        Tpls.init(this)
        col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(36), dp(20), dp(24))
        }
        setContentView(ScrollView(this).apply { setBackgroundColor(0xFF100B1A.toInt()); addView(col) })
        if (!Prefs.seenGuide) startActivity(Intent(this, GuidelinesActivity::class.java))
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
    }

    override fun onResume() { super.onResume(); render() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun render() {
        col.removeAllViews()
        col.addView(TextView(this).apply { text = "Fisch Macro"; textSize = 30f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD })
        col.addView(TextView(this).apply { text = "Unofficial fishing macro for Fisch (Roblox). Complete the steps below."; textSize = 14f; setTextColor(0xFFA9A0BD.toInt()) })

        val overlay = Settings.canDrawOverlays(this)
        val a11y = MacroAccessibilityService.instance != null
        val cap = ScreenCaptureService.running

        step("1. Display over other apps", overlay) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        step("2. Accessibility service", a11y) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        step("3. Screen capture", cap) {
            val mpm = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            @Suppress("DEPRECATION")
            startActivityForResult(mpm.createScreenCaptureIntent(), REQ_CAPTURE)
        }
        step("4. Show floating panel", false, enabled = overlay && a11y && cap, label = "Show") {
            startService(Intent(this, OverlayService::class.java))
            moveTaskToBack(true)
        }
        col.addView(button("Guidelines") { startActivity(Intent(this, GuidelinesActivity::class.java)) })
        col.addView(TextView(this).apply {
            text = if (a11y) "" else "Tip: on Android 13+ you may need App info > ⋮ > Allow restricted settings before Accessibility can be enabled."
            textSize = 12f; setTextColor(0xFFA9A0BD.toInt()); setPadding(0, dp(18), 0, 0)
        })
    }

    private fun step(title: String, done: Boolean, enabled: Boolean = true, label: String = "Open", onClick: () -> Unit) {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(0xFF1E1730.toInt()); setPadding(dp(16), dp(14), dp(12), dp(14))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) }
        }
        r.addView(TextView(this).apply {
            text = (if (done) "✓ " else "") + title; textSize = 16f
            setTextColor(if (done) 0xFF7DDC9A.toInt() else Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        r.addView(TextView(this).apply {
            text = label; textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setBackgroundColor(if (enabled) 0xFFB36BFF.toInt() else 0xFF3A3250.toInt())
            setPadding(dp(18), dp(8), dp(18), dp(8))
            if (enabled) setOnClickListener { onClick() }
        })
        col.addView(r)
    }

    private fun button(t: String, click: () -> Unit) = TextView(this).apply {
        text = t; textSize = 16f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        setBackgroundColor(0xFF2B2340.toInt()); setPadding(0, dp(14), 0, dp(14))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(22) }
        setOnClickListener { click() }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_CAPTURE && resultCode == RESULT_OK && data != null) {
            val i = Intent(this, ScreenCaptureService::class.java)
                .putExtra(ScreenCaptureService.EXTRA_CODE, resultCode)
                .putExtra(ScreenCaptureService.EXTRA_DATA, data)
            startForegroundService(i)
            col.postDelayed({ render() }, 800)
        }
    }
}
