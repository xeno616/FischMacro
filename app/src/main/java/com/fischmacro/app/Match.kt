package com.fischmacro.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** A template resampled to one size: mean-removed brightness plus its length. */
class TS(val w: Int, val h: Int, val tl: IntArray, val tz: FloatArray, val norm: Float, val sub: IntArray)

/**
 * A button template (a small cut-out of the real button). A match must have all of:
 * high brightness-pattern correlation, the bright glyph present, the dark area present, and not much
 * extra bright stuff in the window. [thr] is the brightness the glyph is brighter than.
 */
class Tpl(
    val key: String, val label: String, private val res: String,
    val thr: Int, private val crop: FloatArray, val minScore: Float,
) {
    @Volatile var ready = false
    private var src: Bitmap? = null
    private val cache = HashMap<Int, TS?>()

    fun load(ctx: Context) {
        if (ready) return
        val id = ctx.resources.getIdentifier(res, "drawable", ctx.packageName)
        if (id == 0) return
        val bmp = BitmapFactory.decodeResource(ctx.resources, id, BitmapFactory.Options().apply { inScaled = false }) ?: return
        val x0 = (bmp.width * crop[0]).toInt(); val y0 = (bmp.height * crop[1]).toInt()
        val w = (bmp.width * crop[2]).toInt() - x0; val h = (bmp.height * crop[3]).toInt() - y0
        src = Bitmap.createBitmap(bmp, x0, y0, w, h)
        ready = true
    }

    /** The template at [s] frame-pixels per template-pixel, or null if it is too small/flat. */
    fun at(s: Float): TS? = synchronized(cache) {
        cache.getOrPut((s * 1000).roundToInt()) {
            val b = src ?: return@getOrPut null
            val tw = max(4, (b.width * s).roundToInt()); val th = max(4, (b.height * s).roundToInt())
            val bm = Bitmap.createScaledBitmap(b, tw, th, true)
            val px = IntArray(tw * th); bm.getPixels(px, 0, tw, 0, 0, tw, th)
            val tl = IntArray(px.size) { i ->
                val c = px[i]
                (((c shr 16) and 255) * 77 + ((c shr 8) and 255) * 150 + (c and 255) * 29) shr 8
            }
            var mean = 0.0
            for (v in tl) mean += v
            mean /= tl.size
            val tz = FloatArray(tl.size) { (tl[it] - mean).toFloat() }
            var sq = 0.0
            for (v in tz) sq += v * v
            val norm = sqrt(sq).toFloat()
            if (norm < 4f * sqrt(tl.size.toFloat())) return@getOrPut null // flat picture, nothing to match
            val sub = ArrayList<Int>()
            for (y in 0 until th step 2) for (x in 0 until tw step 2) sub.add(y * tw + x)
            TS(tw, th, tl, tz, norm, sub.toIntArray())
        }
    }
}

object Tpls {
    val CAST = Tpl("cast", "Cast button", "tpl_cast", 85, floatArrayOf(0.18f, 0.18f, 0.82f, 0.82f), 0.55f)
    val SHAKE = Tpl("shake", "SHAKE button", "tpl_shake", 200, floatArrayOf(0f, 0f, 1f, 1f), 0.60f)
    val DOTS = Tpl("dots", "••• button", "tpl_dots", 200, floatArrayOf(0.2f, 0.2f, 0.8f, 0.8f), 0.80f)
    val HIDE = Tpl("hide", "Hide UI button", "tpl_hideui", 200, floatArrayOf(0f, 0f, 1f, 1f), 0.75f)
    val all = listOf(CAST, SHAKE, DOTS, HIDE)

    fun init(ctx: Context) { all.forEach { it.load(ctx) } }
}

data class Match(
    val t: Tpl, val x: Int, val y: Int, val w: Int, val h: Int,
    val score: Float, val ncc: Float, val glyph: Float, val dark: Float, val extra: Float,
    val fw: Int, val fh: Int,
) {
    val cx get() = (x + w / 2f) / fw
    val cy get() = (y + h / 2f) / fh
    val passed get() = score >= t.minScore
}

object Buttons {
    private val FACTORS = floatArrayOf(0.65f, 0.78f, 0.9f, 1f, 1.12f, 1.28f, 1.48f)
    private val lastIdx = HashMap<String, Int>()

    /** Best match even when it is below the pass mark (used by the detection test). */
    fun best(t: Tpl, f: Frame, region: FloatArray? = null): Match? {
        if (!t.ready || f.w < 200) return null
        val base = f.h / 720f // template pixels -> frame pixels (the button pictures were cut on a 720 px tall screen)
        val known = lastIdx[t.key]
        var cands = if (known != null) coarseSearch(t, f, base, listOf(known - 1, known, known + 1).filter { it in FACTORS.indices }, region) else emptyList()
        if (cands.isEmpty() || cands[0].ncc < 0.5f) cands = coarseSearch(t, f, base, FACTORS.indices.toList(), region)
        var best: Match? = null
        for (c in cands) {
            val m = refine(t, f, c) ?: continue
            if (best == null || m.score > best.score) { best = m; if (m.passed) lastIdx[t.key] = c.fi }
        }
        return best
    }

    fun find(t: Tpl, f: Frame, region: FloatArray? = null): Match? = best(t, f, region)?.takeIf { it.passed }

    private class Cand(val ncc: Float, val x: Int, val y: Int, val s: Float, val fi: Int)

    private fun coarseSearch(t: Tpl, f: Frame, base: Float, idxs: List<Int>, region: FloatArray?): List<Cand> {
        val lv = f.lv2
        val out = ArrayList<Cand>()
        for (fi in idxs) {
            val s = base * FACTORS[fi]
            val ts = t.at(s / 2f) ?: continue
            if (ts.w >= lv.w || ts.h >= lv.h) continue
            val n = ts.w * ts.h
            val nSub = ts.sub.size
            val ratio = n.toFloat() / nSub
            val rx0 = ((region?.get(0) ?: 0f) * lv.w).toInt()
            val ry0 = ((region?.get(1) ?: 0f) * lv.h).toInt()
            val rx1 = min(lv.w - ts.w, ((region?.get(2) ?: 1f) * lv.w).toInt())
            val ry1 = min(lv.h - ts.h, ((region?.get(3) ?: 1f) * lv.h).toInt())
            val local = ArrayList<Cand>()
            var y = ry0
            while (y <= ry1) {
                var x = rx0
                while (x <= rx1) {
                    val sum = lv.sum(x, y, ts.w, ts.h).toDouble()
                    val varSum = lv.sumSq(x, y, ts.w, ts.h) - sum * sum / n
                    if (varSum >= n * 16.0) {
                        var dot = 0f
                        val base0 = y * lv.w + x
                        for (k in ts.sub) dot += ts.tz[k] * lv.l[base0 + (k / ts.w) * lv.w + (k % ts.w)]
                        val ncc = (dot * ratio / (sqrt(varSum) * ts.norm)).toFloat()
                        if (ncc > 0.3f) {
                            if (local.size < 6) local.add(Cand(ncc, x, y, s, fi))
                            else {
                                val wi = local.indices.minByOrNull { local[it].ncc }!!
                                if (ncc > local[wi].ncc) local[wi] = Cand(ncc, x, y, s, fi)
                            }
                        }
                    }
                    x += 2
                }
                y += 2
            }
            out.addAll(local)
        }
        // keep the strongest few, skipping near-duplicates
        val kept = ArrayList<Cand>()
        for (c in out.sortedByDescending { it.ncc }) {
            if (kept.size >= 6) break
            if (kept.none { Math.abs(it.x - c.x) < 4 && Math.abs(it.y - c.y) < 4 && it.fi == c.fi }) kept.add(c)
        }
        return kept
    }

    private fun refine(t: Tpl, f: Frame, c: Cand): Match? {
        val lv = f.lv1
        val ts = t.at(c.s) ?: return null
        val n = ts.w * ts.h
        var bn = -1f; var bx = 0; var by = 0
        for (y in (c.y * 2 - 3)..(c.y * 2 + 3)) for (x in (c.x * 2 - 3)..(c.x * 2 + 3)) {
            if (x < 0 || y < 0 || x + ts.w > lv.w || y + ts.h > lv.h) continue
            val sum = lv.sum(x, y, ts.w, ts.h).toDouble()
            val varSum = lv.sumSq(x, y, ts.w, ts.h) - sum * sum / n
            if (varSum < n * 16.0) continue
            var dot = 0f
            for (j in 0 until ts.h) {
                val row = (y + j) * lv.w + x
                val trow = j * ts.w
                for (i in 0 until ts.w) dot += ts.tz[trow + i] * lv.l[row + i]
            }
            val ncc = (dot / (sqrt(varSum) * ts.norm)).toFloat()
            if (ncc > bn) { bn = ncc; bx = x; by = y }
        }
        if (bn < 0.3f) return null
        // glyph present? dark area present? how much extra bright stuff?
        val bt = (t.thr * 0.75f).toInt()
        var brN = 0; var brOk = 0; var drN = 0; var drOk = 0; var extra = 0
        for (j in 0 until ts.h) for (i in 0 until ts.w) {
            val tv = ts.tl[j * ts.w + i]
            val fv = lv.l[(by + j) * lv.w + bx + i]
            if (tv > bt) { brN++; if (fv > bt) brOk++ } else if (fv > bt) extra++
            if (tv < 70) { drN++; if (fv < 110) drOk++ }
        }
        val glyph = if (brN > 0) brOk.toFloat() / brN else 1f
        val dark = if (drN > 0) drOk.toFloat() / drN else 1f
        val ex = extra.toFloat() / max(1, brN)
        val score = bn * glyph * (0.5f + 0.5f * dark) / max(1f, ex / 2f)
        return Match(t, bx, by, ts.w, ts.h, score, bn, glyph, dark, ex, f.w, f.h)
    }
}
