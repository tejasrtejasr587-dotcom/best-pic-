package com.atelier.wardrobe.engine

import kotlin.math.atan2
import kotlin.math.pow
import kotlin.math.sqrt

/** CIELAB color (D65, sRGB). */
data class Lab(val l: Double, val a: Double, val b: Double)

/**
 * Pure color science for ATELIER: dominant-color extraction (K-Means over opaque pixels),
 * sRGB -> CIELAB conversion, Delta-E distance, harmony classification, neutral detection,
 * color-family naming and cheek-pixel undertone classification. No Android imports, so it
 * runs in JVM unit tests.
 */
object ColorScience {

    fun hexToRgb(hex: String): IntArray {
        val raw = hex.removePrefix("#").trim()
        val h = when (raw.length) {
            3 -> raw.map { "$it$it" }.joinToString("")
            6 -> raw
            else -> raw.padStart(6, '0').takeLast(6)
        }
        require(h.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) { "bad hex: $hex" }
        return intArrayOf(h.substring(0, 2).toInt(16), h.substring(2, 4).toInt(16), h.substring(4, 6).toInt(16))
    }

    fun rgbToHex(r: Int, g: Int, b: Int): String = "#" +
        r.coerceIn(0, 255).toString(16).padStart(2, '0').uppercase() +
        g.coerceIn(0, 255).toString(16).padStart(2, '0').uppercase() +
        b.coerceIn(0, 255).toString(16).padStart(2, '0').uppercase()

    fun srgbToLab(r: Int, g: Int, b: Int): Lab {
        fun lin(c: Int): Double {
            val v = c / 255.0
            return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        val R = lin(r); val G = lin(g); val B = lin(b)
        val x = (R * 0.4124564 + G * 0.3575761 + B * 0.1804375) / 0.95047
        val y = (R * 0.2126729 + G * 0.7151522 + B * 0.0721750)
        val z = (R * 0.0193339 + G * 0.1191920 + B * 0.9503041) / 1.08883
        fun f(t: Double) = if (t > 0.008856) t.pow(1.0 / 3.0) else (7.787 * t) + 16.0 / 116.0
        val fx = f(x); val fy = f(y); val fz = f(z)
        return Lab(116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz))
    }

    /** CIE76 Delta-E. */
    fun labDistance(l1: Lab, l2: Lab): Double =
        sqrt((l1.l - l2.l).pow(2) + (l1.a - l2.a).pow(2) + (l1.b - l2.b).pow(2))

    fun chroma(l: Lab): Double = sqrt(l.a.pow(2) + l.b.pow(2))

    /** A color is "neutral" (gray/black/white family) when chroma is low. */
    fun isNeutral(l: Lab): Boolean = chroma(l) < 12.0

    fun hueAngle(l: Lab): Double {
        val deg = Math.toDegrees(atan2(l.b, l.a))
        return if (deg < 0) deg + 360 else deg
    }

    /**
     * Harmony classification between two colors, checked in order:
     * MONOCHROME: Lab distance < 12, or (after the neutrality check) hue delta < 15 (tonal light/dark pair);
     * NEUTRAL_PAIR: either color is neutral (chroma < 12);
     * ANALOGOUS: hue delta 15..60; COMPLEMENTARY: hue delta >= 90; CONTRAST: everything else.
     */
    fun harmony(l1: Lab, l2: Lab): String {
        val dE = labDistance(l1, l2)
        val neutral = isNeutral(l1) || isNeutral(l2)
        if (dE < 12.0) return "MONOCHROME"
        if (neutral) return "NEUTRAL_PAIR"
        val dh = kotlin.math.abs(hueAngle(l1) - hueAngle(l2)).let { if (it > 180) 360 - it else it }
        return when {
            dh < 15.0 -> "MONOCHROME"
            dh <= 60.0 -> "ANALOGOUS"
            dh >= 90.0 -> "COMPLEMENTARY"
            else -> "CONTRAST"
        }
    }

    /** K-Means dominant colors over pixels with alpha >= 128; returns hex centers, biggest cluster first. */
    fun dominantColors(pixels: IntArray, k: Int = 3): List<String> {
        val opaque = pixels.filter { (it ushr 24) and 0xFF >= 128 }
        if (opaque.isEmpty()) return emptyList()
        val step = maxOf(1, opaque.size / 4096)
        val samples = opaque.filterIndexed { i, _ -> i % step == 0 }
        val centers = pickInitialCenters(samples, k)
        val assign = IntArray(samples.size)
        val counts = IntArray(centers.size)
        repeat(8) {
            counts.fill(0)
            for ((i, p) in samples.withIndex()) {
                var best = 0; var bestD = Int.MAX_VALUE
                for (c in centers.indices) {
                    val d = sqDist(p, centers[c])
                    if (d < bestD) { bestD = d; best = c }
                }
                assign[i] = best
                counts[best]++
            }
            val sums = Array(centers.size) { LongArray(3) }
            for ((i, p) in samples.withIndex()) {
                val s = sums[assign[i]]
                s[0] += (p shr 16) and 0xFF; s[1] += (p shr 8) and 0xFF; s[2] += p and 0xFF
            }
            for (c in centers.indices) if (counts[c] > 0) {
                centers[c][0] = (sums[c][0] / counts[c]).toInt()
                centers[c][1] = (sums[c][1] / counts[c]).toInt()
                centers[c][2] = (sums[c][2] / counts[c]).toInt()
            }
        }
        // Merge near-identical centers, then order by cluster size.
        return centers.indices
            .filter { counts[it] > 0 }
            .sortedByDescending { counts[it] }
            .map { rgbToHex(centers[it][0], centers[it][1], centers[it][2]) }
            .distinctBy {
                val c = hexToRgb(it); val l = srgbToLab(c[0], c[1], c[2])
                Triple(l.l.toInt(), (l.a / 8).toInt(), (l.b / 8).toInt())
            }
    }

    private fun pickInitialCenters(samples: List<Int>, k: Int): Array<IntArray> {
        val centers = ArrayList<IntArray>(k)
        centers.add(intArrayOf((samples[0] shr 16) and 0xFF, (samples[0] shr 8) and 0xFF, samples[0] and 0xFF))
        while (centers.size < k) {
            var far = samples.first(); var farD = -1L
            for (p in samples) {
                var d = Long.MAX_VALUE
                for (c in centers) d = minOf(d, sqDist(p, c).toLong())
                if (d > farD) { farD = d; far = p }
            }
            centers.add(intArrayOf((far shr 16) and 0xFF, (far shr 8) and 0xFF, far and 0xFF))
        }
        return centers.toTypedArray()
    }

    private fun sqDist(p: Int, c: IntArray): Int {
        val dr = ((p shr 16) and 0xFF) - c[0]; val dg = ((p shr 8) and 0xFF) - c[1]; val db = (p and 0xFF) - c[2]
        return dr * dr + dg * dg + db * db
    }

    /** Human family name for one color, e.g. "Deep Blue", "White", "Olive". */
    fun colorFamilyName(hex: String): String {
        val (r, g, b) = hexToRgb(hex)
        val lab = srgbToLab(r, g, b)
        return if (isNeutral(lab)) {
            when {
                lab.l < 20 -> "Black"
                lab.l > 80 -> "White"
                else -> "Gray"
            }
        } else {
            val hue = hueAngle(lab)
            val family = when (hue) {
                in 0.0..20.0, in 350.0..360.0 -> "Red"
                in 20.0..50.0 -> "Orange"
                in 50.0..100.0 -> "Yellow"
                in 100.0..130.0 -> "Olive"
                in 130.0..170.0 -> "Green"
                in 170.0..200.0 -> "Teal"
                in 200.0..310.0 -> "Blue"
                in 310.0..340.0 -> "Purple"
                else -> "Pink"
            }
            when {
                lab.l < 35 -> "Deep $family"
                lab.l > 70 -> "Light $family"
                else -> family
            }
        }
    }

    /** Family names of the two dominant colors of a photo (primary, secondary). */
    fun colorFamilyNames(pixels: IntArray): List<String> {
        val dom = dominantColors(pixels, k = 3)
        return dom.take(2).map { colorFamilyName(it) }.ifEmpty { listOf("Unknown") }
    }

    /** Undertone from cheek CIELAB: yellow-leaning = WARM, pink-leaning = COOL, else NEUTRAL. */
    fun undertoneFromCheekLab(lab: Lab): String = when {
        lab.b > lab.a + 4 -> "WARM"
        lab.a > lab.b + 4 -> "COOL"
        else -> "NEUTRAL"
    }
}
