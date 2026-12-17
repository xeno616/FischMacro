package com.fischmacro.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent

/** Performs taps and holds for the macro. Needs the user to enable it in Accessibility settings. */
class MacroAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile var instance: MacroAccessibilityService? = null
        private const val CHUNK = 90L
    }

    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: android.content.Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    fun tap(x: Float, y: Float, durMs: Long = 45): Boolean = press(x, y, durMs)

    /** Press and keep the finger down for [durMs] (used for the cast). */
    fun press(x: Float, y: Float, durMs: Long): Boolean {
        val p = Path().apply { moveTo(x, y) }
        val g = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(p, 0, durMs.coerceAtLeast(1))).build()
        val ok = dispatchGesture(g, object : GestureResultCallback() {
            override fun onCancelled(d: GestureDescription?) { EventLog.add("gesture cancelled at ${x.toInt()},${y.toInt()}") }
        }, null)
        if (!ok) EventLog.add("gesture REJECTED by Android at ${x.toInt()},${y.toInt()}")
        return ok
    }

    // --- continuous hold (reel minigame) ---
    private var holding = false
    private var active = false
    private var stroke: GestureDescription.StrokeDescription? = null
    private var holdPath = Path()

    fun holdStart(x: Float, y: Float) {
        if (holding) return
        holding = true
        if (active) return // a previous hold is still finishing; its callback will keep going
        holdPath = Path().apply { moveTo(x, y) }
        val s = GestureDescription.StrokeDescription(holdPath, 0, CHUNK, true)
        stroke = s
        dispatch(s)
    }

    fun holdEnd() { holding = false }

    private fun dispatch(s: GestureDescription.StrokeDescription) {
        active = true
        val ok = dispatchGesture(GestureDescription.Builder().addStroke(s).build(), object : GestureResultCallback() {
            override fun onCompleted(d: GestureDescription?) {
                val prev = stroke ?: run { active = false; return }
                if (holding) {
                    val n = prev.continueStroke(holdPath, 0, CHUNK, true)
                    stroke = n; dispatch(n)
                } else {
                    val n = prev.continueStroke(holdPath, 0, 10, false) // lift the finger
                    stroke = null
                    dispatchGesture(GestureDescription.Builder().addStroke(n).build(), object : GestureResultCallback() {
                        override fun onCompleted(d: GestureDescription?) { active = false }
                        override fun onCancelled(d: GestureDescription?) { active = false }
                    }, null)
                }
            }
            override fun onCancelled(d: GestureDescription?) { active = false; stroke = null; holding = false }
        }, null)
        if (!ok) { active = false; holding = false }
    }
}
