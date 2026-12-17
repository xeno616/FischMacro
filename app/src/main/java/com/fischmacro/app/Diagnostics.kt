package com.fischmacro.app

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/**
 * "Detection test": runs every detector on the current screen, then saves two pictures to Pictures/FischMacro:
 * the raw screen and an annotated copy with a text report. Send those to the developer when something is not detected.
 */
object Diagnostics {
    fun run(ctx: Context): String {
        Tpls.init(ctx)
        val f = ScreenCaptureService.latest ?: return "No screen frame. Start screen capture first."
        val raw = Bitmap.createBitmap(f.px, f.w, f.h, Bitmap.Config.ARGB_8888)
        val bmp = raw.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(bmp)
        val box = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 3f }
        val lines = ArrayList<String>()
        lines += "Frame ${f.w}x${f.h}, screen ${ScreenCaptureService.realW}x${ScreenCaptureService.realH}, gestures ${if (MacroAccessibilityService.instance != null) "on" else "OFF"}"

        for (t in Tpls.all) {
            val m = if (t.ready) Buttons.best(t, f) else null
            if (m == null) { lines += "${t.label}: not found"; continue }
            lines += "${t.label}: ${"%.2f".format(m.score)} (need ${"%.2f".format(t.minScore)}) ${if (m.passed) "OK" else "LOW"}  at ${(m.cx * 100).toInt()}%,${(m.cy * 100).toInt()}%  [ncc ${"%.2f".format(m.ncc)} glyph ${"%.2f".format(m.glyph)} dark ${"%.2f".format(m.dark)} extra ${"%.1f".format(m.extra)}]"
            box.color = if (m.passed) Color.GREEN else Color.rgb(255, 160, 0)
            c.drawRect(m.x.toFloat(), m.y.toFloat(), (m.x + m.w).toFloat(), (m.y + m.h).toFloat(), box)
        }

        RodDetector.reset()
        val rd = RodDetector.detect(f)
        RodDetector.reset()
        val gen = BarReader.readGeneric(f)
        lines += if (rd != null) "Reel bar: ${rd.rod.name}, score ${"%.2f".format(rd.score)}, fish ${rd.fish?.let { "%.2f".format(it) } ?: "?"}" else "Reel bar: not found"
        lines += if (gen != null) "Generic bar: score ${"%.2f".format(gen.score)}" else "Generic bar: not found"
        (rd ?: gen)?.let {
            box.color = Color.CYAN
            val y = it.row * f.h
            c.drawRect(it.barL * f.w, y - 10f, it.barR * f.w, y + 10f, box)
            it.fish?.let { fx -> c.drawLine(fx * f.w, y - 30f, fx * f.w, y + 30f, box) }
        }

        val ocr = runCatching { RodText.hotbarLines(f) }
        lines += ocr.fold(
            { l -> "Hotbar text: " + (l.joinToString(" | ") { it.text }.ifEmpty { "(nothing read)" }).take(160) },
            { e -> "Hotbar text failed: ${e.message}" },
        )
        ocr.getOrNull()?.firstOrNull { Regex("\\brod\\b", RegexOption.IGNORE_CASE).containsMatchIn(it.text) }?.let {
            lines += "Rod text found: ${it.text}"
        }

        lines += "--- last actions ---"
        lines += EventLog.last(8)
        val tp = Paint().apply { color = Color.WHITE; textSize = 15f; isAntiAlias = true }
        val bg = Paint().apply { color = Color.argb(200, 0, 0, 0) }
        c.drawRect(0f, 0f, f.w * 0.62f, 22f + lines.size * 19f, bg)
        lines.forEachIndexed { i, s -> c.drawText(s, 8f, 20f + i * 19f, tp) }

        val stamp = System.currentTimeMillis()
        save(ctx, raw, "fisch_raw_$stamp.png")
        save(ctx, bmp, "fisch_test_$stamp.png")
        return lines.joinToString("\n") + "\n\nSaved to Pictures/FischMacro"
    }

    private fun save(ctx: Context, bmp: Bitmap, name: String) {
        if (Build.VERSION.SDK_INT >= 29) {
            val v = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FischMacro")
            }
            val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return
            ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } else {
            val dir = ctx.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: return
            File(dir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
