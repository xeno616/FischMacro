package com.fischmacro.app

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class Frame(val w: Int, val h: Int, val px: IntArray) {
    fun at(x: Int, y: Int): Int = px[y * w + x]

    val luma: ByteArray by lazy {
        ByteArray(w * h) { i ->
            val c = px[i]
            ((((c shr 16) and 255) * 77 + ((c shr 8) and 255) * 150 + (c and 255) * 29) shr 8).toByte()
        }
    }

    /** Brightness at full and at half resolution, with running sums so any window's mean/variance is O(1). */
    val lv1: Lv by lazy { Lv(w, h, IntArray(w * h) { luma[it].toInt() and 255 }) }
    val lv2: Lv by lazy {
        val w2 = w / 2; val h2 = h / 2
        Lv(w2, h2, IntArray(w2 * h2) { i ->
            val x = (i % w2) * 2; val y = (i / w2) * 2
            ((luma[y * w + x].toInt() and 255) + (luma[y * w + x + 1].toInt() and 255) +
                (luma[(y + 1) * w + x].toInt() and 255) + (luma[(y + 1) * w + x + 1].toInt() and 255)) / 4
        })
    }
}

class Lv(val w: Int, val h: Int, val l: IntArray) {
    private val s1 = LongArray((w + 1) * (h + 1))
    private val s2 = LongArray((w + 1) * (h + 1))

    init {
        val s = w + 1
        for (y in 0 until h) {
            var r1 = 0L; var r2 = 0L
            for (x in 0 until w) {
                val v = l[y * w + x].toLong()
                r1 += v; r2 += v * v
                s1[(y + 1) * s + x + 1] = s1[y * s + x + 1] + r1
                s2[(y + 1) * s + x + 1] = s2[y * s + x + 1] + r2
            }
        }
    }

    private fun rect(a: LongArray, x: Int, y: Int, tw: Int, th: Int): Long {
        val s = w + 1
        return a[(y + th) * s + x + tw] - a[y * s + x + tw] - a[(y + th) * s + x] + a[y * s + x]
    }
    fun sum(x: Int, y: Int, tw: Int, th: Int) = rect(s1, x, y, tw, th)
    fun sumSq(x: Int, y: Int, tw: Int, th: Int) = rect(s2, x, y, tw, th)
}

fun dist2(a: Int, b: Int): Int {
    val dr = ((a shr 16) and 255) - ((b shr 16) and 255)
    val dg = ((a shr 8) and 255) - ((b shr 8) and 255)
    val db = (a and 255) - (b and 255)
    return dr * dr + dg * dg + db * db
}

data class Reading(
    val rod: RodProfile,
    val barL: Float, val barR: Float,   // player bar, 0..1 of screen width
    val fish: Float?,                   // fish marker, 0..1 of screen width
    val row: Float,                     // row of the bar, 0..1 of screen height
    val score: Float,
) {
    val center get() = (barL + barR) / 2f
    val width get() = barR - barL
}

/** Finds the reel minigame bar. Heuristic, tuned for landscape Fisch. */
object BarReader {
    const val MIN_SCORE = 0.40f

    /** Looks for one rod's bar using that rod's track colour. */
    fun read(f: Frame, rod: RodProfile): Reading? {
        var best: Reading? = null
        val y0 = (f.h * 0.40f).toInt()
        val y1 = (f.h * 0.95f).toInt()
        val step = max(2, f.h / 80)
        var y = y0
        while (y < y1) {
            val r = scanRow(f, y, rod)
            if (r != null && (best == null || r.score > best.score)) best = r
            y += step
        }
        return best
    }

    /** Colour-agnostic search: finds long flat strips that are thin, centred and contain a bar. */
    fun readGeneric(f: Frame): Reading? {
        var best: Reading? = null
        val y0 = (f.h * 0.40f).toInt()
        val y1 = (f.h * 0.95f).toInt()
        val step = max(2, f.h / 80)
        val w = f.w
        var y = y0
        while (y < y1) {
            // longest run of near-identical colour on this row
            var runStart = 0; var ref = f.at(0, y)
            var bestLen = 0; var bestStart = 0; var bestColor = ref
            for (x in 1..w) {
                val end = x == w || dist2(f.at(x, y), ref) > 28 * 28
                if (end) {
                    val len = x - runStart
                    if (len > bestLen) { bestLen = len; bestStart = runStart; bestColor = ref }
                    if (x < w) { runStart = x; ref = f.at(x, y) }
                }
            }
            if (bestLen >= w * 0.08f) {
                val cx = bestStart + bestLen / 2
                val dy = (f.h * 0.06f).toInt()
                val up = f.at(cx, max(0, y - dy)); val dn = f.at(cx, min(f.h - 1, y + dy))
                val thin = dist2(up, bestColor) > 45 * 45 || dist2(dn, bestColor) > 45 * 45
                if (thin) {
                    val prof = RodProfile("generic", "Unknown rod", "", "", bestColor and 0xFFFFFF, 42)
                    val r = scanRow(f, y, prof)
                    if (r != null && (best == null || r.score > best.score)) best = r
                }
            }
            y += step
        }
        return best
    }

    internal fun scanRow(f: Frame, y: Int, rod: RodProfile): Reading? {
        val w = f.w
        val tol2 = rod.tol * rod.tol
        val isTrack = BooleanArray(w)
        var runBestL = -1; var runBestLen = 0; var runL = -1
        for (x in 0 until w) {
            if (dist2(f.at(x, y), rod.track) <= tol2) {
                isTrack[x] = true
                if (runL < 0) runL = x
                val len = x - runL + 1
                if (len > runBestLen) { runBestLen = len; runBestL = runL }
            } else runL = -1
        }
        if (runBestLen < w * 0.04f) return null

        // Grow outward from the longest run across gaps (the player bar), ignoring far-away stray pixels.
        val maxGap = (w * 0.30f).toInt()
        var first = runBestL
        var last = runBestL + runBestLen - 1
        var x = first - 1; var seen = first
        while (x >= 0 && seen - x <= maxGap) { if (isTrack[x]) seen = x; x-- }
        first = seen
        x = last + 1; seen = last
        while (x < w && x - seen <= maxGap) { if (isTrack[x]) seen = x; x++ }
        last = seen

        val span = last - first
        if (span < w * 0.22f) return null
        if (abs((first + last) / 2f - w / 2f) > w * 0.14f) return null // the bar sits in the middle of the screen
        var tc = 0
        for (i in first..last) if (isTrack[i]) tc++

        // Non-track runs inside the track span; merge small gaps; widest run = player bar.
        val gap = max(2, (w * 0.012f).toInt())
        var bestL = -1; var bestR = -1
        var rl = -1; var rr = -1; var lastNon = -1
        for (i in first..last) {
            if (!isTrack[i]) {
                if (rl < 0) rl = i
                rr = i; lastNon = i
            } else if (rl >= 0 && i - lastNon > gap) {
                if (rr - rl > bestR - bestL) { bestL = rl; bestR = rr }
                rl = -1
            }
        }
        if (rl >= 0 && rr - rl > bestR - bestL) { bestL = rl; bestR = rr }
        val barPx = bestR - bestL
        if (bestL < 0 || barPx < w * 0.03f || barPx > span * 0.6f) return null
        if (tc + barPx < span * 0.80f) return null

        // Reference colour of the bar (median per channel).
        val n = barPx + 1
        val rs = IntArray(n); val gs = IntArray(n); val bs = IntArray(n)
        for (i in 0 until n) {
            val c = f.at(bestL + i, y)
            rs[i] = (c shr 16) and 255; gs[i] = (c shr 8) and 255; bs[i] = c and 255
        }
        rs.sort(); gs.sort(); bs.sort()
        val barRef = rgb(rs[n / 2], gs[n / 2], bs[n / 2])

        // Fish marker: thin column that differs from its surroundings on three rows.
        val d = max(2, f.h / 60)
        val ya = max(0, y - d); val yb = min(f.h - 1, y + d)
        val margin = (w * 0.02f).toInt()
        var fishX = -1; var fishBestW = 0
        var gStart = -1
        fun closeGroup(endX: Int) {
            if (gStart >= 0) {
                val gw = endX - gStart + 1
                if (gw <= w * 0.03f && gw >= fishBestW) { fishBestW = gw; fishX = (gStart + endX) / 2 }
                gStart = -1
            }
        }
        for (xx in (first + margin)..(last - margin)) {
            val inBar = xx in (bestL - margin / 2)..(bestR + margin / 2)
            val nearEdge = abs(xx - bestL) < margin / 2 || abs(xx - bestR) < margin / 2
            var hits = 0
            val ref = if (inBar) barRef else rod.track
            for (yy in intArrayOf(ya, y, yb)) if (dist2(f.at(xx, yy), ref) > 60 * 60) hits++
            if (hits == 3 && !nearEdge) { if (gStart < 0) gStart = xx } else closeGroup(xx - 1)
        }
        closeGroup(last - margin)
        val fish = if (fishX >= 0) fishX.toFloat() / w else null

        val score = tc.toFloat() / w + barPx.toFloat() / w
        return Reading(rod, bestL.toFloat() / w, bestR.toFloat() / w, fish, y.toFloat() / f.h, score)
    }
}

object RodDetector {
    @Volatile private var locked: RodProfile? = null

    fun reset() { locked = null }

    /** Reads the reel bar. Tries the locked/selected rod first, then a colour-agnostic search, then names the rod. */
    fun detect(f: Frame): Reading? {
        locked?.let { l ->
            val r = BarReader.read(f, l)
            if (r != null && r.score >= BarReader.MIN_SCORE) return r
        }
        if (!Prefs.rodAuto) {
            val sel = Rods.byId(Prefs.rodId)
            val r = BarReader.read(f, sel)
            if (r != null && r.score >= BarReader.MIN_SCORE) { locked = sel; return r }
        }
        val g = BarReader.readGeneric(f) ?: return null
        if (g.score < BarReader.MIN_SCORE) return null
        var out = g
        if (Prefs.rodAuto) {
            // Name the rod: which known track colour matches the row we found?
            val row = (g.row * f.h).toInt()
            var bestScore = 0f
            for (p in Rods.all) {
                val r = BarReader.scanRow(f, row, p) ?: continue
                if (r.score > bestScore) { bestScore = r.score; out = r }
            }
        } else {
            out = g.copy(rod = Rods.byId(Prefs.rodId).copy(track = g.rod.track))
        }
        locked = out.rod
        return out
    }
}

/** Looks for the white SHAKE button. Returns its centre as screen fractions, or null. */
object ShakeFinder {
    fun find(f: Frame): Pair<Float, Float>? {
        val cell = 8
        val cw = f.w / cell; val ch = f.h / cell
        val white = BooleanArray(cw * ch)
        for (cy in (ch * 0.08f).toInt() until (ch * 0.78f).toInt()) for (cx in (cw * 0.08f).toInt() until (cw * 0.92f).toInt()) {
            var n = 0
            var y = cy * cell
            while (y < cy * cell + cell) {
                var x = cx * cell
                while (x < cx * cell + cell) {
                    val c = f.at(x, y)
                    if (((c shr 16) and 255) > 232 && ((c shr 8) and 255) > 232 && (c and 255) > 232) n++
                    x += 2
                }
                y += 2
            }
            if (n >= 12) white[cy * cw + cx] = true // 12 of 16 samples
        }
        val seen = BooleanArray(white.size)
        var best: Pair<Float, Float>? = null
        var bestSize = 0
        val stack = ArrayDeque<Int>()
        for (i in white.indices) {
            if (!white[i] || seen[i]) continue
            var size = 0; var minX = cw; var maxX = 0; var minY = ch; var maxY = 0
            stack.add(i); seen[i] = true
            while (stack.isNotEmpty()) {
                val p = stack.removeLast()
                size++
                val px = p % cw; val py = p / cw
                minX = min(minX, px); maxX = max(maxX, px); minY = min(minY, py); maxY = max(maxY, py)
                for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                    val nx = px + dx; val ny = py + dy
                    if (nx in 0 until cw && ny in 0 until ch) {
                        val q = ny * cw + nx
                        if (white[q] && !seen[q]) { seen[q] = true; stack.add(q) }
                    }
                }
            }
            val bw = (maxX - minX + 1) * cell; val bh = (maxY - minY + 1) * cell
            val okSize = bw in (f.w * 0.04f).toInt()..(f.w * 0.22f).toInt() && bh in (f.h * 0.05f).toInt()..(f.h * 0.30f).toInt()
            val fill = size.toFloat() / ((maxX - minX + 1) * (maxY - minY + 1))
            if (okSize && fill > 0.6f && size > bestSize) {
                bestSize = size
                best = ((minX + maxX + 1) * cell / 2f / f.w) to ((minY + maxY + 1) * cell / 2f / f.h)
            }
        }
        return best
    }
}
