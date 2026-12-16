package com.fischmacro.app

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class Frame(val w: Int, val h: Int, val px: IntArray) {
    fun at(x: Int, y: Int): Int = px[y * w + x]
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

/** Finds the reel minigame bar for a rod profile. Heuristic, tuned for landscape Fisch. */
object BarReader {
    fun read(f: Frame, rod: RodProfile): Reading? {
        var best: Reading? = null
        val y0 = (f.h * 0.45f).toInt()
        val y1 = (f.h * 0.94f).toInt()
        val step = max(2, f.h / 80)
        var y = y0
        while (y < y1) {
            val r = scanRow(f, y, rod)
            if (r != null && (best == null || r.score > best.score)) best = r
            y += step
        }
        return best
    }

    private fun scanRow(f: Frame, y: Int, rod: RodProfile): Reading? {
        val w = f.w
        val tol2 = rod.tol * rod.tol
        val isTrack = BooleanArray(w)
        var first = -1; var last = -1; var tc = 0
        for (x in 0 until w) {
            if (dist2(f.at(x, y), rod.track) <= tol2) {
                isTrack[x] = true; tc++
                if (first < 0) first = x
                last = x
            }
        }
        if (first < 0) return null
        val span = last - first
        if (span < w * 0.22f) return null

        // Non-track runs inside the track span; merge small gaps; widest run = player bar.
        val gap = max(2, (w * 0.012f).toInt())
        var bestL = -1; var bestR = -1
        var runL = -1; var runR = -1; var lastNon = -1
        for (x in first..last) {
            if (!isTrack[x]) {
                if (runL < 0) runL = x
                runR = x; lastNon = x
            } else if (runL >= 0 && x - lastNon > gap) {
                if (runR - runL > bestR - bestL) { bestL = runL; bestR = runR }
                runL = -1
            }
        }
        if (runL >= 0 && runR - runL > bestR - bestL) { bestL = runL; bestR = runR }
        val barPx = bestR - bestL
        if (bestL < 0 || barPx < w * 0.03f || barPx > span * 0.6f) return null
        // A real bar is almost entirely track + bar; random dark scenery is not.
        if (tc + barPx < span * 0.88f) return null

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
        var fishSum = 0; var fishCnt = 0; var fishBestW = 0
        var gStart = -1
        fun closeGroup(endX: Int) {
            if (gStart >= 0) {
                val gw = endX - gStart + 1
                if (gw <= w * 0.03f && gw >= fishBestW) {
                    fishBestW = gw; fishSum = (gStart + endX) / 2; fishCnt = 1
                }
                gStart = -1
            }
        }
        for (x in (first + margin)..(last - margin)) {
            val inBar = x in (bestL - margin / 2)..(bestR + margin / 2)
            val nearEdge = abs(x - bestL) < margin / 2 || abs(x - bestR) < margin / 2
            var hits = 0
            for (yy in intArrayOf(ya, y, yb)) {
                val ref = if (inBar) barRef else rod.track
                if (dist2(f.at(x, yy), ref) > 60 * 60) hits++
            }
            val isFish = hits == 3 && !nearEdge
            if (isFish) { if (gStart < 0) gStart = x } else closeGroup(x - 1)
        }
        closeGroup(last - margin)
        val fish = if (fishCnt > 0) fishSum.toFloat() / w else null

        val score = tc.toFloat() / w + barPx.toFloat() / w
        return Reading(rod, bestL.toFloat() / w, bestR.toFloat() / w, fish, y.toFloat() / f.h, score)
    }

    const val MIN_SCORE = 0.45f
}

object RodDetector {
    /** Returns the best reading. In manual mode only the selected rod is checked. */
    fun detect(f: Frame): Reading? {
        val rods = if (Prefs.rodAuto) Rods.all else listOf(Rods.byId(Prefs.rodId))
        var best: Reading? = null
        for (r in rods) {
            val rd = BarReader.read(f, r) ?: continue
            if (rd.score >= BarReader.MIN_SCORE && (best == null || rd.score > best.score)) best = rd
        }
        return best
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
