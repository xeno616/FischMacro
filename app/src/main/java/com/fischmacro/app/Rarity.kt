package com.fischmacro.app

import kotlin.math.max
import kotlin.math.min

enum class Rarity(val title: String, val bang: Int) {
    RED("Red: Trash to Rare", 0xE53935),
    RELIC("Greenish-cyan: Relic", 0x3DDCAA),
    LEGENDARY("Yellow: Legendary", 0xFFE04A),
    MYTHICAL("Pink: Mythical", 0xFF4F9A),
    EXOTIC("Rainbow: Exotic", 0xC0A0FF),
    LIMITED("Blue: Limited", 0x4A5CFF),
    SECRET("Black and white: Secret", 0xBBBBBB),
    UNREAD("\"!\" not read", 0x888888);
}

/** Reads the colour of the hook "!" in a small box above the character. */
object RarityReader {
    // Search box as fractions of the screen. Adjust if your "!" appears elsewhere.
    private const val X0 = 0.38f
    private const val X1 = 0.62f
    private const val Y0 = 0.18f
    private const val Y1 = 0.52f
    private const val MIN_PIXELS = 14

    fun read(f: Frame): Rarity {
        val hue = IntArray(6) // red, yellow, green-cyan, blue, pink, (unused)
        val hueBuckets = BooleanArray(12)
        val bucketCount = IntArray(12)
        var white = 0
        var black = 0
        val hsv = FloatArray(3)
        val xs = (f.w * X0).toInt(); val xe = (f.w * X1).toInt()
        val ys = (f.h * Y0).toInt(); val ye = (f.h * Y1).toInt()
        for (y in ys until ye) for (x in xs until xe) {
            val c = f.at(x, y)
            val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
            val mx = max(r, max(g, b)); val mn = min(r, min(g, b))
            if (mn >= 250) { white++; continue }
            if (mx <= 8) { black++; continue }
            if (mx < 190 || (mx - mn) < 0.6f * mx) continue
            android.graphics.Color.RGBToHSV(r, g, b, hsv)
            val h = hsv[0]
            bucketCount[(h / 30f).toInt().coerceIn(0, 11)]++
            when {
                h < 14f || h >= 350f -> hue[0]++
                h in 40f..68f -> hue[1]++
                h in 140f..188f -> hue[2]++
                h in 215f..258f -> hue[3]++
                h in 310f..348f -> hue[4]++
            }
        }
        for (i in 0 until 12) hueBuckets[i] = bucketCount[i] >= 5
        val distinct = hueBuckets.count { it }
        if (distinct >= 5) return Rarity.EXOTIC
        val best = hue.indices.maxByOrNull { hue[it] } ?: 0
        if (hue[best] >= MIN_PIXELS) {
            return when (best) {
                0 -> Rarity.RED
                1 -> Rarity.LEGENDARY
                2 -> Rarity.RELIC
                3 -> Rarity.LIMITED
                else -> Rarity.MYTHICAL
            }
        }
        if (white >= 10 && black >= 10) return Rarity.SECRET
        return Rarity.UNREAD
    }
}
