package com.fischmacro.app

import android.graphics.Bitmap
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/** Reads the hotbar text (offline, on-device) to find the slot whose label contains the word "Rod". */
object RodText {
    class Line(val text: String, val cx: Float, val cy: Float)

    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private val rodWord = Regex("\\brod\\b", RegexOption.IGNORE_CASE)
    private const val TOP = 0.68f // hotbar lives in the bottom third

    /** Must be called off the main thread. */
    fun hotbarLines(f: Frame): List<Line> {
        val full = Bitmap.createBitmap(f.px, f.w, f.h, Bitmap.Config.ARGB_8888)
        val y0 = (f.h * TOP).toInt()
        val crop = Bitmap.createBitmap(full, 0, y0, f.w, f.h - y0)
        val big = Bitmap.createScaledBitmap(crop, crop.width * 2, crop.height * 2, true)
        val text = Tasks.await(recognizer.process(InputImage.fromBitmap(big, 0)))
        val out = ArrayList<Line>()
        for (b in text.textBlocks) for (l in b.lines) {
            val r = l.boundingBox ?: continue
            out.add(Line(l.text, (r.centerX() / 2f) / f.w, (y0 + r.centerY() / 2f) / f.h))
        }
        return out
    }

    /** The line to tap to equip a rod: contains the word "Rod"; prefers the rod chosen in Manual mode, else the leftmost. */
    fun findRod(f: Frame): Line? {
        val rods = hotbarLines(f).filter { rodWord.containsMatchIn(it.text) }
        if (rods.isEmpty()) return null
        if (!Prefs.rodAuto) {
            val words = Rods.byId(Prefs.rodId).name.lowercase().split(' ', '(', ')', ':').filter { it.length > 3 && it != "skin" }
            val pick = rods.firstOrNull { l -> words.any { l.text.lowercase().contains(it) } }
            if (pick != null) return pick
        }
        return rods.minByOrNull { it.cx }
    }
}
