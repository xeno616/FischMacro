package com.fischmacro.app

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

/** Last few things the macro did, shown on the detection-test picture. */
object EventLog {
    private val q = ArrayDeque<String>()
    @Synchronized fun add(s: String) {
        val t = (System.currentTimeMillis() / 1000) % 1000
        q.addLast("$t $s")
        while (q.size > 40) q.removeFirst()
    }
    @Synchronized fun last(n: Int): List<String> = q.toList().takeLast(n)
}

/** The fishing loop: equip -> cast -> (hide UI) -> shake -> reel (minigame) -> (show UI) -> repeat. */
object MacroEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    @Volatile var running = false
    @Volatile var onStatus: ((String) -> Unit)? = null
    @Volatile var onRunningChanged: ((Boolean) -> Unit)? = null
    var catches = 0
    private var uiHidden = false

    private fun status(s: String) { onStatus?.invoke(s); EventLog.add(s) }
    private fun a11y() = MacroAccessibilityService.instance
    private fun px(fx: Float) = fx * ScreenCaptureService.realW
    private fun py(fy: Float) = fy * ScreenCaptureService.realH
    private fun tapAt(m: Match) {
        EventLog.add("tap ${m.t.label} ${"%.2f".format(m.score)} at ${(m.cx * 100).toInt()}%,${(m.cy * 100).toInt()}%")
        a11y()?.tap(px(m.cx), py(m.cy))
    }

    fun start() {
        if (running) return
        if (a11y() == null) { status("Enable Accessibility first"); return }
        if (!ScreenCaptureService.running) { status("Start screen capture first"); return }
        Tpls.all.forEach { if (!it.ready) { status("Button pictures missing"); return } }
        running = true
        catches = 0
        uiHidden = false
        onRunningChanged?.invoke(true)
        job = scope.launch {
            try { loop() } catch (e: CancellationException) { throw e } catch (e: Throwable) {
                status("Error: ${e.javaClass.simpleName} ${e.message ?: ""}".take(90))
            } finally {
                a11y()?.holdEnd()
                running = false
                onRunningChanged?.invoke(false)
            }
        }
    }

    fun stop(msg: String = "Stopped") {
        job?.cancel()
        job = null
        a11y()?.holdEnd()
        if (running) { running = false; onRunningChanged?.invoke(false) }
        status(msg)
    }

    private suspend fun waitFrame(): Frame? {
        val t0 = System.currentTimeMillis()
        while (System.currentTimeMillis() - t0 < 3000) {
            ScreenCaptureService.latest?.let { return it }
            delay(60)
        }
        return null
    }

    private suspend fun waitFind(t: Tpl, ms: Long): Match? {
        val t0 = System.currentTimeMillis()
        while (System.currentTimeMillis() - t0 < ms) {
            val f = ScreenCaptureService.latest
            if (f != null) Buttons.find(t, f)?.let { return it }
            delay(120)
        }
        return null
    }

    private suspend fun loop() {
        if (Prefs.autoEquip) equipRod()
        while (scope.isActive && running) {
            ensureUiShown()
            cast()
            val rarity = shakePhase() ?: continue
            reelPhase(rarity)
            RodDetector.reset()
            delay(1300)
        }
    }

    /** Taps the hotbar slot whose label contains "Rod" (read with on-device OCR), unless a rod is already in hand. */
    private suspend fun equipRod() {
        val f = waitFrame() ?: return
        if (Buttons.find(Tpls.CAST, f) != null) { status("Rod already equipped"); return }
        status("Reading hotbar text")
        val line = runCatching { RodText.findRod(f) }.getOrNull()
        if (line == null) { status("No \"Rod\" text in the hotbar"); delay(1500); return }
        status("Equipping: ${line.text}")
        a11y()?.tap(px(line.cx), py(line.cy))
        delay(1200)
    }

    private suspend fun cast() {
        RodDetector.reset()
        val m = waitFind(Tpls.CAST, 2500)
        val x: Float; val y: Float
        if (m != null) { x = px(m.cx); y = py(m.cy) } else { status("Cast button not found, using centre"); x = px(0.5f); y = py(0.62f) }
        var hold = Prefs.castHoldMs
        if (Prefs.castJitter) hold += Random.nextInt(-40, 41)
        status("Casting (${hold} ms)")
        val ok = a11y()?.press(x, y, hold.toLong())
        EventLog.add("cast press at ${x.toInt()},${y.toInt()} accepted=$ok")
        delay(hold + 150L)
        delay(Prefs.castSettleMs.toLong())
    }

    /** ••• then the hide-UI (camera) button. */
    private suspend fun hideUi() {
        status("Opening ••• menu")
        val d = waitFind(Tpls.DOTS, 2500)
        if (d == null) { status("••• button not found"); return }
        tapAt(d)
        delay(600)
        val h = waitFind(Tpls.HIDE, 2500)
        if (h == null) { status("Hide UI button not found"); return }
        tapAt(h)
        delay(500)
        uiHidden = true
        status("UI hidden")
    }

    /** Brings the UI back (so the cast button is visible again). */
    private suspend fun ensureUiShown() {
        if (!uiHidden) return
        status("Showing UI")
        for (attempt in 0 until 2) {
            val h = waitFind(Tpls.HIDE, 1000)
            if (h != null) { tapAt(h); delay(600); break }
            val d = waitFind(Tpls.DOTS, 1000)
            if (d != null) { tapAt(d); delay(600) }
        }
        uiHidden = false
    }

    private fun near(a: Pair<Float, Float>, b: Pair<Float, Float>) =
        Math.abs(a.first - b.first) < 0.02f && Math.abs(a.second - b.second) < 0.02f

    /** Taps SHAKE until the reel bar appears. Returns the rarity read from the "!" or null on timeout. */
    private suspend fun shakePhase(): Rarity? {
        var rarity = Rarity.UNREAD
        if (Prefs.autoHideUi && !uiHidden) hideUi()
        val t0 = System.currentTimeMillis()
        var lastTap: Pair<Float, Float>? = null
        var sameCount = 0
        while (scope.isActive && System.currentTimeMillis() - t0 < 30_000) {
            val f = ScreenCaptureService.latest
            if (f == null) { delay(50); continue }
            val reading = RodDetector.detect(f)
            if (reading != null) {
                status("Reel bar: ${reading.rod.name}")
                return rarity
            }
            val r = RarityReader.read(f)
            if (r != Rarity.UNREAD) rarity = r
            if (Prefs.autoShake) {
                val m = Buttons.find(Tpls.SHAKE, f)
                if (m != null) {
                    status("Shaking")
                    tapAt(m)
                } else {
                    // Fallback: any white button-shaped blob, then random taps in the middle of the screen.
                    val found = ShakeFinder.find(f)
                    val target = if (found != null && !(lastTap != null && near(lastTap, found) && sameCount >= 3)) {
                        sameCount = if (lastTap != null && near(lastTap, found)) sameCount + 1 else 0
                        found
                    } else {
                        sameCount = 0
                        Random.nextFloat() * 0.5f + 0.25f to Random.nextFloat() * 0.45f + 0.2f
                    }
                    lastTap = target
                    status("Shaking (button not seen)")
                    a11y()?.tap(px(target.first), py(target.second))
                }
            } else status("Waiting for shake (manual)")
            delay(110)
        }
        status("Shake timed out, recasting")
        return null
    }

    private suspend fun reelPhase(rarity: Rarity) {
        val play = Prefs.autoReel && Prefs.shouldPlay(rarity)
        val svc = a11y() ?: return
        var lastCenter: Float? = null
        var holding = false
        var missing = 0
        val t0 = System.currentTimeMillis()
        val holdX = px(0.5f); val holdY = py(0.55f)
        while (scope.isActive && System.currentTimeMillis() - t0 < 45_000) {
            val f = ScreenCaptureService.latest
            if (f == null) { delay(30); continue }
            val rd = RodDetector.detect(f)
            if (rd == null) {
                if (++missing >= 40) break // bar gone for ~1 s: fish caught or lost
                delay(25); continue
            }
            missing = 0
            if (!play) { status("Skipping ${rarity.title}"); delay(60); continue }
            val fish = rd.fish
            if (fish == null) { delay(25); continue }
            val vel = if (lastCenter != null) rd.center - lastCenter else 0f
            lastCenter = rd.center
            val predicted = rd.center + vel * 3f
            val dead = rd.width * 0.12f
            val wantHold = if (holding) fish > predicted - dead else fish > predicted + dead
            if (wantHold && !holding) { svc.holdStart(holdX, holdY); holding = true }
            if (!wantHold && holding) { svc.holdEnd(); holding = false }
            status("Reeling ${rd.rod.name}")
            delay(22)
        }
        svc.holdEnd()
        catches++
        status("Catch #$catches (${rarity.title})")
    }
}
