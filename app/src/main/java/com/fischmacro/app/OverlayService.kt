package com.fischmacro.app

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Floating panel (Start / Settings) and the settings window. */
class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private val ui = Handler(Looper.getMainLooper())
    private var panel: LinearLayout? = null
    private var panelLp: WindowManager.LayoutParams? = null
    private var settings: View? = null
    private lateinit var startBtn: TextView
    private lateinit var startLabel: TextView
    private lateinit var extra: LinearLayout
    private lateinit var status: TextView

    private val BG = 0xEE15101F.toInt()
    private val CARD = 0xFF1E1730.toInt()
    private val ACCENT = 0xFFB36BFF.toInt()
    private val MUTED = 0xFFA9A0BD.toInt()

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()
    private fun round(color: Int, r: Float, stroke: Int = 0) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(r).toFloat(); if (stroke != 0) setStroke(dp(1.5f), stroke)
    }
    private fun circle(color: Int) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "close") { stopSelf(); return START_NOT_STICKY }
        Prefs.init(this)
        Tpls.init(this)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        if (panel == null) buildPanel()
        return START_NOT_STICKY
    }

    private fun lp(w: Int, h: Int, focusable: Boolean) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        (if (focusable) 0 else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START }

    // ---------- floating panel ----------
    private fun buildPanel() {
        val p = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = round(BG, 28f, ACCENT)
            setPadding(dp(8f), dp(8f), dp(8f), dp(8f))
        }
        startBtn = TextView(this).apply {
            text = "▶"; textSize = 22f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = circle(0xFF2B2340.toInt())
            layoutParams = LinearLayout.LayoutParams(dp(48f), dp(48f))
            setOnClickListener { toggleRun() }
        }
        startLabel = label("Start")
        val setBtn = TextView(this).apply {
            text = "⚙"; textSize = 22f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = circle(ACCENT)
            layoutParams = LinearLayout.LayoutParams(dp(48f), dp(48f)).apply { topMargin = dp(6f) }
            setOnClickListener { toggleSettings() }
        }
        status = TextView(this).apply {
            textSize = 9f; setTextColor(MUTED); gravity = Gravity.CENTER; text = "Idle"
            layoutParams = LinearLayout.LayoutParams(dp(84f), LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        val closeBtn = TextView(this).apply {
            text = "✕"; textSize = 16f; setTextColor(MUTED); gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(48f), dp(34f))
            setOnClickListener { MacroEngine.stop(); stopSelf() }
        }
        extra = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            addView(setBtn); addView(label("Settings")); addView(status); addView(closeBtn)
        }
        p.addView(startBtn); p.addView(startLabel); p.addView(extra)

        val params = lp(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, false)
        params.x = dp(24f); params.y = dp(80f)
        // drag by touching the panel background / label area
        var dx = 0f; var dy = 0f; var sx = 0; var sy = 0
        p.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; sx = params.x; sy = params.y }
                MotionEvent.ACTION_MOVE -> {
                    params.x = sx + (e.rawX - dx).toInt(); params.y = sy + (e.rawY - dy).toInt()
                    wm.updateViewLayout(p, params)
                }
            }
            true
        }
        panel = p; panelLp = params
        wm.addView(p, params)

        MacroEngine.onStatus = { s -> ui.post { status.text = s } }
        MacroEngine.onRunningChanged = { r -> ui.post { renderRunning(r) } }
    }

    private fun label(t: String) = TextView(this).apply {
        text = t; textSize = 11f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
    }

    private fun toggleRun() {
        if (MacroEngine.running) MacroEngine.stop() else {
            closeSettings()
            MacroEngine.start()
        }
    }

    private fun renderRunning(running: Boolean) {
        startBtn.text = if (running) "■" else "▶"
        startLabel.text = if (running) "Stop" else "Start"
        startBtn.background = circle(if (running) 0xFFD84A5F.toInt() else 0xFF2B2340.toInt())
        // Camera mode management: shrink the panel while fishing so it never covers SHAKE taps.
        extra.visibility = if (running && Prefs.cameraMode) View.GONE else View.VISIBLE
    }

    private fun runTest() {
        closeSettings()
        extra.visibility = View.VISIBLE
        status.text = "Test in 5 s. Show the Fisch screen"
        ui.postDelayed({
            status.text = "Testing..."
            Thread {
                val rep = runCatching { Diagnostics.run(applicationContext) }.getOrElse { "Test failed: ${it.message}" }
                ui.post {
                    status.text = "Test saved"
                    android.widget.Toast.makeText(applicationContext, rep, android.widget.Toast.LENGTH_LONG).show()
                }
            }.start()
        }, 5000)
    }

    // ---------- settings window ----------
    private fun toggleSettings() { if (settings != null) closeSettings() else openSettings() }

    private fun closeSettings() {
        settings?.let { runCatching { wm.removeView(it) } }
        settings = null
    }

    private fun openSettings() {
        val dm = resources.displayMetrics
        val w = minOf((dm.widthPixels * 0.62f).toInt(), dp(520f))
        val h = (dm.heightPixels * 0.88f).toInt()

        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14f), dp(12f), dp(14f), dp(12f)) }
        val scroll = ScrollView(this).apply { addView(col) }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = round(0xFF100B1A.toInt(), 22f, ACCENT)
            val head = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16f), dp(12f), dp(12f), dp(4f))
                addView(TextView(context).apply {
                    text = "Settings"; textSize = 20f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                addView(TextView(context).apply {
                    text = "✕"; textSize = 18f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
                    background = circle(0xFF2B2340.toInt())
                    layoutParams = LinearLayout.LayoutParams(dp(38f), dp(38f))
                    setOnClickListener { closeSettings() }
                })
            }
            addView(head)
            addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        }

        col.addView(toggle("Camera mode management", "Collapses this panel while fishing so SHAKE taps land. Also turn on Roblox's hide-UI option.",
            { Prefs.cameraMode }, { Prefs.cameraMode = it }))
        col.addView(toggle("Auto shake", "Taps the SHAKE button", { Prefs.autoShake }, { Prefs.autoShake = it }))
        col.addView(toggle("Auto reel", "Plays the reel minigame (keeps the fish inside the bar)", { Prefs.autoReel }, { Prefs.autoReel = it }))
        col.addView(toggle("Auto cast", "Casts again after every catch", { Prefs.autoCast }, { Prefs.autoCast = it }))
        col.addView(toggle("Auto equip rod", "Reads the hotbar text and taps the slot labelled \"Rod\" (skipped if a rod is already in hand).",
            { Prefs.autoEquip }, { Prefs.autoEquip = it }))
        col.addView(toggle("Auto hide UI while shaking", "Taps ••• then the hide-UI button when shaking starts, and shows the UI again after each catch.",
            { Prefs.autoHideUi }, { Prefs.autoHideUi = it }))
        col.addView(toggle("Ignore rod minigames", "Rarity rules set to Default follow this switch",
            { Prefs.ignoreMinigames }, { Prefs.ignoreMinigames = it }))

        // Cast timing
        col.addView(section("Cast timing", "How long the cast is held before release. Tune until casts land on the perfect zone."))
        col.addView(stepper("Cast hold", { Prefs.castHoldMs }, { Prefs.castHoldMs = it }, 50, "ms"))
        col.addView(stepper("Wait after cast", { Prefs.castSettleMs }, { Prefs.castSettleMs = it }, 100, "ms"))
        col.addView(toggle("Human-like jitter", "Adds a few ms of random variation to each cast", { Prefs.castJitter }, { Prefs.castJitter = it }))

        // Rod select
        col.addView(section("Rod select", "Auto reads the reel bar and finds the matching rod. Manual locks one rod."))
        val rodList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val search = EditText(this).apply {
            hint = "Search rods"; setHintTextColor(MUTED); setTextColor(Color.WHITE); textSize = 14f
            background = round(0xFF0A0710.toInt(), 14f, 0xFF3A2F55.toInt()); setPadding(dp(14f), dp(10f), dp(14f), dp(10f)); setSingleLine()
        }
        val seg = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun rebuildList() {
            rodList.removeAllViews()
            val q = search.text.toString().trim().lowercase()
            val shown = Rods.all.filter { it.name.lowercase().contains(q) }
            val ordered = if (Prefs.rodAuto) shown else shown.sortedBy { if (it.id == Prefs.rodId) 0 else 1 }
            for (r in ordered) rodList.addView(rodCard(r) { rebuildList() })
            rodList.alpha = if (Prefs.rodAuto) 0.45f else 1f
        }
        fun rebuildSeg() {
            seg.removeAllViews()
            for ((label, auto) in listOf("Auto" to true, "Manual" to false)) {
                seg.addView(TextView(this).apply {
                    text = label; textSize = 14f; gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
                    val on = Prefs.rodAuto == auto
                    setTextColor(if (on) Color.BLACK else Color.WHITE)
                    background = round(if (on) ACCENT else 0xFF0A0710.toInt(), 18f, ACCENT)
                    layoutParams = LinearLayout.LayoutParams(0, dp(40f), 1f).apply { marginEnd = dp(6f) }
                    setOnClickListener { Prefs.rodAuto = auto; rebuildSeg(); rebuildList() }
                })
            }
        }
        rebuildSeg()
        col.addView(seg)
        col.addView(section("Rod bar", "Pick the reel bar your rod shows."))
        col.addView(search)
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { rebuildList() }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        rebuildList()
        col.addView(rodList)

        // Rarity rules
        col.addView(section("Rarity rules", "Read from the hook \"!\" colour. Tap to change what the macro does with that fish."))
        for (r in Rarity.values()) col.addView(rarityRow(r))

        col.addView(section("Diagnostics", "Finds the cast, SHAKE, ••• and hide-UI buttons, the reel bar and the hotbar text on the current screen, then saves pictures to Pictures/FischMacro. Open Fisch first."))
        col.addView(button("Run detection test (in 5 s)") { runTest() })
        col.addView(button("Open guidelines") {
            startActivity(Intent(this, GuidelinesActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            closeSettings()
        })

        val params = lp(w, h, true).apply {
            gravity = Gravity.CENTER
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        settings = root
        wm.addView(root, params)
    }

    private fun section(title: String, sub: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(2f), dp(16f), dp(2f), dp(6f))
        addView(TextView(context).apply { text = title; textSize = 17f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD })
        addView(TextView(context).apply { text = sub; textSize = 12f; setTextColor(MUTED) })
    }

    private fun row(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        background = round(CARD, 16f, 0xFF4A3A70.toInt()); setPadding(dp(14f), dp(10f), dp(12f), dp(10f))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8f) }
    }

    private fun texts(title: String, sub: String?) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        addView(TextView(context).apply { text = title; textSize = 15f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD })
        if (sub != null) addView(TextView(context).apply { text = sub; textSize = 12f; setTextColor(MUTED) })
    }

    private fun pill(t: String, on: Boolean) = TextView(this).apply {
        text = t; textSize = 13f; gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
        setTextColor(if (on) Color.WHITE else MUTED)
        background = round(if (on) ACCENT else 0xFF0A0710.toInt(), 18f)
        setPadding(dp(16f), dp(8f), dp(16f), dp(8f))
        minWidth = dp(64f)
    }

    private fun toggle(title: String, sub: String, get: () -> Boolean, set: (Boolean) -> Unit): View {
        val r = row()
        r.addView(texts(title, sub))
        var p = pill(if (get()) "ON" else "OFF", get())
        r.addView(p)
        r.setOnClickListener {
            set(!get()); r.removeView(p); p = pill(if (get()) "ON" else "OFF", get()); r.addView(p)
        }
        return r
    }

    private fun stepper(title: String, get: () -> Int, set: (Int) -> Unit, step: Int, unit: String): View {
        val r = row()
        r.addView(texts(title, null))
        val v = TextView(this).apply { textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; minWidth = dp(70f); text = "${get()} $unit" }
        fun btn(t: String, d: Int) = pill(t, true).apply {
            minWidth = dp(40f); setPadding(dp(10f), dp(6f), dp(10f), dp(6f))
            setOnClickListener { set(get() + d); v.text = "${get()} $unit" }
        }
        r.addView(btn("−", -step)); r.addView(v); r.addView(btn("+", step))
        return r
    }

    private fun rodCard(rod: RodProfile, refresh: () -> Unit): View {
        val sel = Prefs.rodId == rod.id && !Prefs.rodAuto
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = round(CARD, 18f, if (sel) ACCENT else 0xFF2E2547.toInt())
            setPadding(dp(10f), dp(10f), dp(10f), dp(10f))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10f) }
        }
        val resId = resources.getIdentifier("rod_" + rod.id, "drawable", packageName)
        if (resId != 0) {
            card.addView(android.widget.ImageView(this).apply {
                setImageResource(resId)
                adjustViewBounds = true
                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                maxHeight = dp(96f)
                background = round(0xFF0A0710.toInt(), 12f)
                layoutParams = LinearLayout.LayoutParams(-1, -2)
            })
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4f), dp(8f), dp(4f), 0)
        }
        head.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.BOTTOM
                addView(TextView(context).apply { text = rod.name; textSize = 16f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD })
                if (rod.version.isNotEmpty()) addView(TextView(context).apply {
                    text = "  " + rod.version; textSize = 12f; setTextColor(MUTED); typeface = Typeface.DEFAULT_BOLD
                })
            })
            addView(TextView(context).apply {
                text = if (rod.updated.isNotEmpty()) "Updated " + rod.updated else "Tap to use"
                textSize = 12f; setTextColor(MUTED)
            })
        })
        if (sel) head.addView(pill("✓ In use", true).apply { textSize = 12f; setPadding(dp(12f), dp(6f), dp(12f), dp(6f)) })
        card.addView(head)
        card.setOnClickListener { Prefs.rodAuto = false; Prefs.rodId = rod.id; refresh() }
        return card
    }

    private fun rarityRow(r: Rarity): View {
        val row = row()
        row.addView(TextView(this).apply {
            text = "!"; textSize = 22f; typeface = Typeface.DEFAULT_BOLD; setTextColor(0xFF000000.toInt() or r.bang)
            setPadding(0, 0, dp(10f), 0)
        })
        fun sub() = when (Prefs.rarityAction(r)) {
            RarityAction.DEFAULT -> "follows Ignore rod minigames"
            RarityAction.PLAY -> "always plays the minigame"
            RarityAction.SKIP -> "never plays the minigame"
        }
        val t = texts(r.title, sub())
        row.addView(t)
        var p = pill(Prefs.rarityAction(r).label, false)
        row.addView(p)
        row.setOnClickListener {
            val all = RarityAction.values()
            Prefs.setRarityAction(r, all[(Prefs.rarityAction(r).ordinal + 1) % all.size])
            row.removeAllViews()
            row.addView(TextView(this).apply {
                text = "!"; textSize = 22f; typeface = Typeface.DEFAULT_BOLD; setTextColor(0xFF000000.toInt() or r.bang)
                setPadding(0, 0, dp(10f), 0)
            })
            row.addView(texts(r.title, sub()))
            p = pill(Prefs.rarityAction(r).label, false)
            row.addView(p)
        }
        return row
    }

    private fun button(t: String, click: () -> Unit) = pill(t, true).apply {
        layoutParams = LinearLayout.LayoutParams(-1, dp(44f)).apply { topMargin = dp(18f) }
        setOnClickListener { click() }
    }

    override fun onDestroy() {
        MacroEngine.onStatus = null; MacroEngine.onRunningChanged = null
        closeSettings()
        panel?.let { runCatching { wm.removeView(it) } }
        panel = null
        super.onDestroy()
    }
}
