package com.atelier.wardrobe.studio

import kotlin.math.max
import kotlin.math.min

/**
 * Classifies scene lighting from a downsampled luminance plane plus the face box:
 * soft front, loop/Rembrandt, split side, harsh overhead, backlit silhouette,
 * underexposed or overexposed, then scores it against the selected vibe.
 */
object LightingAnalyzer {

    private fun clampBox(plane: LuminancePlane, left: Float, top: Float, right: Float, bottom: Float): FloatArray? {
        val x0 = (left.coerceIn(0f, 1f) * plane.width).toInt()
        val x1 = (right.coerceIn(0f, 1f) * plane.width).toInt()
        val y0 = (top.coerceIn(0f, 1f) * plane.height).toInt()
        val y1 = (bottom.coerceIn(0f, 1f) * plane.height).toInt()
        if (x1 <= x0 || y1 <= y0) return null
        val sx = max(1, (x1 - x0) / 64)
        val sy = max(1, (y1 - y0) / 64)
        var sum = 0f
        var n = 0
        var y = y0
        while (y < y1) {
            val row = y * plane.width
            var x = x0
            while (x < x1) {
                sum += plane.data[row + x]
                n++
                x += sx
            }
            y += sy
        }
        return if (n == 0) null else floatArrayOf(sum / n, n.toFloat())
    }

    private fun meanOf(plane: LuminancePlane, left: Float, top: Float, right: Float, bottom: Float): Float? =
        clampBox(plane, left, top, right, bottom)?.get(0)

    fun classify(plane: LuminancePlane, face: FaceBox): LightingReading {
        val w = face.width
        val h = face.height
        if (w <= 0.01f || h <= 0.01f) return LightingReading(LightingClass.UNDEREXPOSED, 0f, 0f, 0f, 0f, 0f, 1f, 0f, "No face in view")

        val x0 = (face.left.coerceIn(0f, 1f) * plane.width).toInt()
        val x1 = (face.right.coerceIn(0f, 1f) * plane.width).toInt()
        val y0 = (face.top.coerceIn(0f, 1f) * plane.height).toInt()
        val y1 = (face.bottom.coerceIn(0f, 1f) * plane.height).toInt()
        var sum = 0f
        var n = 0
        var shadow = 0
        var highlight = 0
        val sx = max(1, (x1 - x0) / 64)
        val sy = max(1, (y1 - y0) / 64)
        var y = y0
        while (y < y1 && y < plane.height) {
            val row = y * plane.width
            var x = x0
            while (x < x1 && x < plane.width) {
                val v = plane.data[row + x]
                sum += v
                n++
                if (v < 8f) shadow++
                if (v > 250f) highlight++
                x += sx
            }
            y += sy
        }
        val faceMean = if (n == 0) 0f else sum / n
        val shadowClip = if (n == 0) 1f else shadow.toFloat() / n
        val highlightClip = if (n == 0) 0f else highlight.toFloat() / n

        val leftCheek = meanOf(plane, face.left, face.top + 0.45f * h, face.left + 0.30f * w, face.top + 0.85f * h) ?: faceMean
        val rightCheek = meanOf(plane, face.left + 0.70f * w, face.top + 0.45f * h, face.right, face.top + 0.85f * h) ?: faceMean
        val forehead = meanOf(plane, face.left + 0.25f * w, face.top, face.right - 0.25f * w, face.top + 0.30f * h) ?: faceMean

        val bgTop = (face.top - 0.30f).coerceAtLeast(0f)
        var background = if (face.top > 0.02f) meanOf(plane, 0f, bgTop, 1f, face.top) else null
        if (background == null) {
            val leftStrip = meanOf(plane, 0f, 0f, max(0.02f, face.left - 0.05f), 1f)
            val rightStrip = meanOf(plane, min(0.98f, face.right + 0.05f), 0f, 1f, 1f)
            background = when {
                leftStrip != null && rightStrip != null -> (leftStrip + rightStrip) / 2f
                else -> leftStrip ?: rightStrip ?: faceMean
            }
        }

        val cheekMean = (leftCheek + rightCheek) / 2f
        val asym = if (cheekMean < 1f) 0f else kotlin.math.abs(leftCheek - rightCheek) / cheekMean
        val classification = when {
            faceMean < 45f && shadowClip > 0.02f -> LightingClass.UNDEREXPOSED
            faceMean > 215f && highlightClip > 0.05f -> LightingClass.OVEREXPOSED
            background - faceMean > 50f -> LightingClass.BACKLIT_SILHOUETTE
            forehead - cheekMean > 45f -> LightingClass.HARSH_OVERHEAD
            asym > 0.40f -> LightingClass.SPLIT_SIDE
            asym > 0.15f -> LightingClass.LOOP_REMBRANDT
            else -> LightingClass.SOFT_FRONT
        }

        val cue = when (classification) {
            LightingClass.SOFT_FRONT, LightingClass.LOOP_REMBRANDT -> null
            LightingClass.SPLIT_SIDE -> "Dramatic side light — keep it for moody shots"
            LightingClass.HARSH_OVERHEAD -> "Harsh light from above — find shade or soften"
            LightingClass.BACKLIT_SILHOUETTE -> "Light is behind you — turn around or expose for the face"
            LightingClass.UNDEREXPOSED -> "Too dark — move toward the light"
            LightingClass.OVEREXPOSED -> "Blown out — step out of direct sun"
        }
        return LightingReading(
            classification, faceMean, leftCheek, rightCheek, forehead, background,
            shadowClip, highlightClip, cue
        )
    }

    /** 0..100: how well the measured light suits the vibe. */
    fun score(reading: LightingReading, vibe: Vibe): Float {
        val table = preference[vibe] ?: preference.getValue(Vibe.CASUAL_NATURAL)
        return (table[reading.classification] ?: 60).toFloat()
    }

    private val preference: Map<Vibe, Map<LightingClass, Int>> = mapOf(
        Vibe.EDITORIAL_CONFIDENT to mapOf(
            LightingClass.SOFT_FRONT to 95, LightingClass.LOOP_REMBRANDT to 100, LightingClass.SPLIT_SIDE to 90,
            LightingClass.HARSH_OVERHEAD to 70, LightingClass.BACKLIT_SILHOUETTE to 45,
            LightingClass.UNDEREXPOSED to 35, LightingClass.OVEREXPOSED to 30
        ),
        Vibe.CASUAL_NATURAL to mapOf(
            LightingClass.SOFT_FRONT to 100, LightingClass.LOOP_REMBRANDT to 92, LightingClass.SPLIT_SIDE to 65,
            LightingClass.HARSH_OVERHEAD to 45, LightingClass.BACKLIT_SILHOUETTE to 30,
            LightingClass.UNDEREXPOSED to 25, LightingClass.OVEREXPOSED to 30
        ),
        Vibe.CINEMATIC_MOODY to mapOf(
            LightingClass.SOFT_FRONT to 65, LightingClass.LOOP_REMBRANDT to 100, LightingClass.SPLIT_SIDE to 95,
            LightingClass.HARSH_OVERHEAD to 70, LightingClass.BACKLIT_SILHOUETTE to 55,
            LightingClass.UNDEREXPOSED to 40, LightingClass.OVEREXPOSED to 25
        ),
        Vibe.MINIMAL_AESTHETIC to mapOf(
            LightingClass.SOFT_FRONT to 100, LightingClass.LOOP_REMBRANDT to 95, LightingClass.SPLIT_SIDE to 70,
            LightingClass.HARSH_OVERHEAD to 55, LightingClass.BACKLIT_SILHOUETTE to 40,
            LightingClass.UNDEREXPOSED to 35, LightingClass.OVEREXPOSED to 30
        ),
        Vibe.STREETWEAR_URBAN to mapOf(
            LightingClass.SOFT_FRONT to 70, LightingClass.LOOP_REMBRANDT to 85, LightingClass.SPLIT_SIDE to 85,
            LightingClass.HARSH_OVERHEAD to 80, LightingClass.BACKLIT_SILHOUETTE to 50,
            LightingClass.UNDEREXPOSED to 45, LightingClass.OVEREXPOSED to 35
        ),
        Vibe.TRADITIONAL_ETHNIC to mapOf(
            LightingClass.SOFT_FRONT to 100, LightingClass.LOOP_REMBRANDT to 95, LightingClass.SPLIT_SIDE to 70,
            LightingClass.HARSH_OVERHEAD to 55, LightingClass.BACKLIT_SILHOUETTE to 40,
            LightingClass.UNDEREXPOSED to 30, LightingClass.OVEREXPOSED to 30
        ),
        Vibe.PROFESSIONAL_LINKEDIN to mapOf(
            LightingClass.SOFT_FRONT to 100, LightingClass.LOOP_REMBRANDT to 92, LightingClass.SPLIT_SIDE to 55,
            LightingClass.HARSH_OVERHEAD to 40, LightingClass.BACKLIT_SILHOUETTE to 25,
            LightingClass.UNDEREXPOSED to 20, LightingClass.OVEREXPOSED to 25
        ),
        Vibe.PLAYFUL_DYNAMIC to mapOf(
            LightingClass.SOFT_FRONT to 95, LightingClass.LOOP_REMBRANDT to 88, LightingClass.SPLIT_SIDE to 75,
            LightingClass.HARSH_OVERHEAD to 65, LightingClass.BACKLIT_SILHOUETTE to 45,
            LightingClass.UNDEREXPOSED to 35, LightingClass.OVEREXPOSED to 35
        )
    )
}
