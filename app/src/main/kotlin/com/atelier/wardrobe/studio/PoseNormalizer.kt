package com.atelier.wardrobe.studio

import kotlin.math.abs
import kotlin.math.hypot

/** Translates a raw ML Kit frame into torso space and measures frame-to-frame motion. */
object PoseNormalizer {
    const val MIN_VISIBILITY = 0.3f

    fun normalize(frame: PoseFrame): NormalizedPose? {
        val ls = frame[Keypoints.LEFT_SHOULDER]
        val rs = frame[Keypoints.RIGHT_SHOULDER]
        val lh = frame[Keypoints.LEFT_HIP]
        val rh = frame[Keypoints.RIGHT_HIP]
        if (ls.visibility < MIN_VISIBILITY || rs.visibility < MIN_VISIBILITY ||
            lh.visibility < MIN_VISIBILITY || rh.visibility < MIN_VISIBILITY
        ) return null
        val shoulderMid = Point2((ls.x + rs.x) / 2f, (ls.y + rs.y) / 2f)
        val hipMid = Point2((lh.x + rh.x) / 2f, (lh.y + rh.y) / 2f)
        val torso = hypot(shoulderMid.x - hipMid.x, shoulderMid.y - hipMid.y)
        if (torso < 0.02f) return null
        val points = List(33) { i ->
            val lm = frame[i]
            if (lm.visibility >= MIN_VISIBILITY) {
                Point2((lm.x - hipMid.x) / torso, (lm.y - hipMid.y) / torso)
            } else null
        }
        return NormalizedPose(points, hipMid, shoulderMid, torso)
    }

    /** Mean displacement between two normalized poses (torso units); null points skipped. */
    fun motion(a: NormalizedPose?, b: NormalizedPose?): Float {
        if (a == null || b == null) return 0f
        var sum = 0f
        var count = 0
        for (i in 0 until 33) {
            val p = a.points[i] ?: continue
            val q = b.points[i] ?: continue
            sum += hypot(p.x - q.x, p.y - q.y)
            count++
        }
        return if (count == 0) 0f else sum / count
    }
}

/** Bounding boxes derived from landmarks (pure geometry, unit tested). */
object StudioGeometry {
    fun bbox(indices: List<Int>, frame: PoseFrame, pad: Float = 0f): SubjectBox? {
        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        var any = false
        for (i in indices) {
            val lm = frame[i]
            if (lm.visibility < PoseNormalizer.MIN_VISIBILITY) continue
            any = true
            minX = minOf(minX, lm.x); maxX = maxOf(maxX, lm.x)
            minY = minOf(minY, lm.y); maxY = maxOf(maxY, lm.y)
        }
        if (!any) return null
        return SubjectBox(
            (minX - pad).coerceIn(0f, 1f), (minY - pad).coerceIn(0f, 1f),
            (maxX + pad).coerceIn(0f, 1f), (maxY + pad).coerceIn(0f, 1f)
        )
    }

    fun headBox(frame: PoseFrame): SubjectBox? =
        bbox(listOf(Keypoints.NOSE, Keypoints.LEFT_EYE, Keypoints.RIGHT_EYE, Keypoints.LEFT_EAR, Keypoints.RIGHT_EAR), frame, pad = 0.02f)

    fun torsoBox(frame: PoseFrame): SubjectBox? =
        bbox(listOf(Keypoints.LEFT_SHOULDER, Keypoints.RIGHT_SHOULDER, Keypoints.LEFT_HIP, Keypoints.RIGHT_HIP), frame, pad = 0.03f)

    fun subjectBox(frame: PoseFrame): SubjectBox? = bbox(Keypoints.ALL, frame, pad = 0.05f)

    /** Signed horizontal shift of the hips relative to the shoulders, in torso units. */
    fun hipShift(n: NormalizedPose): Float = n.hipMid.x - n.shoulderMid.x
}
