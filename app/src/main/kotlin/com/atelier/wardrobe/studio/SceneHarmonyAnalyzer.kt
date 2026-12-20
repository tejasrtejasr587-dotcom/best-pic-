package com.atelier.wardrobe.studio

import com.atelier.wardrobe.engine.ColorScience
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Background/outfit colour harmony (reusing ColorScience) and background clutter
 * measured as edge density in the band behind the head.
 */
object SceneHarmonyAnalyzer {

    private fun channel(argb: Int, shift: Int): Int = (argb shr shift) and 0xFF

    fun analyze(
        image: RgbImage,
        subject: SubjectBox?,
        torso: SubjectBox?,
        head: SubjectBox?
    ): SceneReading {
        val w = image.width
        val h = image.height
        if (w < 2 || h < 2) return SceneReading("NEUTRAL_PAIR", 0.0, "LOW", 0f, 0f, null)

        val torsoBox = torso ?: subject?.let {
            val cx = (it.left + it.right) / 2f
            val bw = it.width
            SubjectBox(cx - 0.2f * bw, it.top + 0.2f * it.height, cx + 0.2f * bw, it.top + 0.55f * it.height)
        } ?: SubjectBox(0.35f, 0.4f, 0.65f, 0.7f)

        var tr = 0L; var tg = 0L; var tb = 0L; var tn = 0
        var br = 0L; var bg = 0L; var bb = 0L; var bn = 0
        var ar = 0L; var ag = 0L; var ab = 0L; var an = 0
        val stepX = max(1, w / 64)
        val stepY = max(1, h / 48)
        var y = 0
        while (y < h) {
            val ny = (y + 0.5f) / h
            var x = 0
            while (x < w) {
                val nx = (x + 0.5f) / w
                val p = image.pixels[y * w + x]
                val a = channel(p, 24)
                if (a >= 128) {
                    val r = channel(p, 16); val g = channel(p, 8); val b = channel(p, 0)
                    ar += r; ag += g; ab += b; an++
                    val inTorso = nx in torsoBox.left..torsoBox.right && ny in torsoBox.top..torsoBox.bottom
                    val inSubject = subject != null &&
                        nx in subject.left..subject.right && ny in subject.top..subject.bottom
                    if (inTorso) {
                        tr += r; tg += g; tb += b; tn++
                    } else if (!inSubject) {
                        br += r; bg += g; bb += b; bn++
                    }
                }
                x += stepX
            }
            y += stepY
        }
        if (tn == 0) { tr = ar; tg = ag; tb = ab; tn = max(1, an) }
        if (bn == 0) {
            // Subject fills the frame: use the top strip of the image as background.
            y = 0
            while (y < h / 5) {
                var x = 0
                while (x < w) {
                    val p = image.pixels[y * w + x]
                    br += channel(p, 16); bg += channel(p, 8); bb += channel(p, 0); bn++
                    x += stepX
                }
                y += stepY
            }
        }
        val torsoLab = ColorScience.srgbToLab((tr / tn).toInt(), (tg / tn).toInt(), (tb / tn).toInt())
        val bgLab = ColorScience.srgbToLab((br / max(1, bn)).toInt(), (bg / max(1, bn)).toInt(), (bb / max(1, bn)).toInt())
        val dE = ColorScience.labDistance(torsoLab, bgLab)
        val harmony = ColorScience.harmony(torsoLab, bgLab)
        val contrast = when {
            dE >= 25.0 -> "HIGH"
            dE >= 12.0 -> "MODERATE"
            else -> "LOW"
        }

        val luma = FloatArray(w * h) { i ->
            val p = image.pixels[i]
            0.299f * channel(p, 16) + 0.587f * channel(p, 8) + 0.114f * channel(p, 0)
        }
        val headBox = head ?: SubjectBox(0.32f, 0.02f, 0.68f, 0.26f)
        val headWidth = (headBox.right - headBox.left).coerceAtLeast(0.05f)
        val regLeft = (headBox.left - 0.6f * headWidth).coerceIn(0f, 1f)
        val regRight = (headBox.right + 0.6f * headWidth).coerceIn(0f, 1f)
        val regTop = (headBox.top - 0.05f).coerceIn(0f, 1f)
        val regBottom = (headBox.bottom + 0.25f).coerceIn(0f, 1f)
        val rawClutter = edgeDensity(luma, w, h, regLeft, regTop, regRight, regBottom)
        val clutter = (rawClutter * 3f).coerceIn(0f, 1f)

        var imageMean = 0f
        for (v in luma) imageMean += v
        imageMean /= luma.size
        var maxCell = 0f
        val cellsX = 4
        val cellsY = 4
        val cx0 = (regLeft * w).toInt(); val cx1 = (regRight * w).toInt()
        val cy0 = (regTop * h).toInt(); val cy1 = (regBottom * h).toInt()
        if (cx1 > cx0 && cy1 > cy0) {
            for (cy in 0 until cellsY) for (cx in 0 until cellsX) {
                val xa = cx0 + (cx1 - cx0) * cx / cellsX
                val xb = cx0 + (cx1 - cx0) * (cx + 1) / cellsX
                val ya = cy0 + (cy1 - cy0) * cy / cellsY
                val yb = cy0 + (cy1 - cy0) * (cy + 1) / cellsY
                var s = 0f; var c = 0
                for (yy in ya until yb) for (xx in xa until xb) { s += luma[yy * w + xx]; c++ }
                if (c > 0) maxCell = max(maxCell, s / c)
            }
        }
        val brightSpot = maxCell - imageMean > 70f

        val contrastScore = (dE / 40.0).coerceIn(0.0, 1.0)
        val harmonyScore = when (harmony) {
            "COMPLEMENTARY" -> 1.0
            "ANALOGOUS" -> 0.9
            "MONOCHROME" -> 0.8
            "NEUTRAL_PAIR" -> 0.75
            else -> 0.5
        }
        val clutterScore = 1.0 - clutter
        val score = (100.0 * (0.45 * contrastScore + 0.30 * clutterScore + 0.25 * harmonyScore)).toFloat()

        val cue = when {
            clutter > 0.35f -> "Busy background behind your head — find a clean wall"
            brightSpot -> "Bright spot behind you pulls the eye — shift a step"
            contrast == "LOW" -> "Your outfit blends into the background — move for separation"
            else -> null
        }
        return SceneReading(harmony, dE, contrast, clutter, score, cue)
    }

    /** Mean Sobel gradient magnitude inside a normalized box, normalized to 0..1. */
    fun edgeDensity(luma: FloatArray, w: Int, h: Int, left: Float, top: Float, right: Float, bottom: Float): Float {
        val x0 = (left.coerceIn(0f, 1f) * w).toInt().coerceAtLeast(1)
        val x1 = (right.coerceIn(0f, 1f) * w).toInt().coerceAtMost(w - 1)
        val y0 = (top.coerceIn(0f, 1f) * h).toInt().coerceAtLeast(1)
        val y1 = (bottom.coerceIn(0f, 1f) * h).toInt().coerceAtMost(h - 1)
        if (x1 <= x0 || y1 <= y0) return 0f
        var sum = 0f
        var n = 0
        for (y in y0 until y1) {
            for (x in x0 until x1) {
                val gx = luma[y * w + (x + 1)] - luma[y * w + (x - 1)]
                val gy = luma[(y + 1) * w + x] - luma[(y - 1) * w + x]
                sum += min(255f, sqrt(gx * gx + gy * gy) / 2f)
                n++
            }
        }
        return if (n == 0) 0f else (sum / n) / 255f
    }
}
