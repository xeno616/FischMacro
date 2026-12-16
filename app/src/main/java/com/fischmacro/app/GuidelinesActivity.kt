package com.fischmacro.app

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class GuidelinesActivity : Activity() {
    private val sections = listOf(
        "Read this first" to
            "Fisch Macro automates taps on your own phone while you play Fisch. It is an unofficial tool and is not affiliated with Roblox or the Fisch developers.\n\n" +
            "Automation can break the Roblox Terms of Use and may get your account warned or banned. You use it at your own risk. Use an alt account if you want to be safe. Never share your Roblox login with any app, including this one.",
        "What the app needs (and why)" to
            "• Display over other apps: shows the floating Start / Settings panel.\n" +
            "• Accessibility service: performs the taps and holds. It does not read your messages or passwords and sends nothing anywhere.\n" +
            "• Screen capture: reads the screen to find the SHAKE button, the reel bar and the \"!\" colour. Frames stay in memory on your phone and are never saved or uploaded.",
        "Setup in 4 steps" to
            "1. Open the app and grant the three permissions on the home screen.\n" +
            "2. Tap \"Show floating panel\".\n" +
            "3. Open Fisch in LANDSCAPE, stand at a fishing spot and hold your rod (or turn on Auto equip rod).\n" +
            "4. Tap Start on the floating panel. Tap Stop (■) any time.",
        "Features" to
            "Auto cast: holds the screen for the Cast hold time, then waits for the Wait after cast time.\n\n" +
            "Auto shake: finds the white SHAKE button and taps it. If it cannot find one it taps around the middle of the screen.\n\n" +
            "Auto reel: plays the reel minigame by holding to move the bar right and releasing to let it fall left, following the fish marker.\n\n" +
            "Read and detect rods: Auto mode compares the reel bar colours on screen with the known rods and picks the match. Manual mode locks the rod you choose from the preview list (80 rods, type in the search box to find yours).\n\n" +
            "Rarity rules: the macro reads the colour of the hook \"!\". For each rarity you can choose Default (follows \"Ignore rod minigames\"), Play, or Skip.\n\n" +
            "Camera mode management: while the macro runs, the panel shrinks to a single Stop button so it never blocks SHAKE taps. Turn on Roblox's own hide-UI option as well for best results.",
        "Tuning cast timing" to
            "Start with Cast hold at 800 ms. If casts land short, raise it by 50 ms; if they overshoot, lower it. Leave jitter on so every cast is slightly different. Phones with a different frame rate may need a different value.",
        "Troubleshooting" to
            "• Nothing happens: check Accessibility is enabled and screen capture shows \"running\" on the home screen. Android may stop the capture if you swipe the app away; start it again.\n" +
            "• Taps land in the wrong place: play in landscape and keep the display size/zoom at default.\n" +
            "• Rod not detected: switch to Manual and pick your rod. Track colours were estimated from each rod's preview picture and a few may be off; adjust that rod's colour in Rods.kt.\n" +
            "• Wrong rarity read: the \"!\" must sit inside the box above your character. Set the rule to Play or Skip for that rarity.\n" +
            "• Bar drifts away: the macro reads the screen several times a second. Lower graphics quality and close other apps for smoother results.\n" +
            "• Panel is in the way: drag it by its border to move it.",
        "Good habits" to
            "Do not leave the macro running unattended for hours. Watch for game updates because they can change the UI and break detection. Keep the phone plugged in and screen on while it runs.",
        "Privacy" to
            "This app has no internet permission. It collects nothing and sends nothing.",
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        Prefs.seenGuide = true
        val d = resources.displayMetrics.density
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((20 * d).toInt(), (28 * d).toInt(), (20 * d).toInt(), (28 * d).toInt())
        }
        col.addView(TextView(this).apply { text = "Guidelines"; textSize = 28f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD })
        for ((t, b) in sections) {
            col.addView(TextView(this).apply {
                text = t; textSize = 18f; setTextColor(0xFFB36BFF.toInt()); typeface = Typeface.DEFAULT_BOLD
                setPadding(0, (20 * d).toInt(), 0, (6 * d).toInt())
            })
            col.addView(TextView(this).apply { text = b; textSize = 14.5f; setTextColor(0xFFE6E0F2.toInt()); setLineSpacing(0f, 1.2f) })
        }
        col.addView(TextView(this).apply {
            text = "Close"; textSize = 16f; setTextColor(Color.WHITE); gravity = android.view.Gravity.CENTER
            setBackgroundColor(0xFFB36BFF.toInt()); setPadding(0, (14 * d).toInt(), 0, (14 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = (24 * d).toInt() }
            setOnClickListener { finish() }
        })
        setContentView(ScrollView(this).apply { setBackgroundColor(0xFF100B1A.toInt()); addView(col) })
    }
}
