package com.atelier.wardrobe.studio

import kotlin.math.abs
import kotlin.math.min

/**
 * Framing checks on raw normalized landmarks: eye line against the upper Rule of Thirds
 * line, headroom for the shot type, shoulder levelness and limb cropping at the frame edge.
 */
object CompositionAnalyzer {
    private const val EDGE_MARGIN = 0.03f
    private const val THIRDS_Y = 1f / 3f

    private fun visible(frame: PoseFrame, index: Int): Boolean = frame[index].visibility >= PoseNormalizer.MIN_VISIBILITY

    fun analyze(frame: PoseFrame, shot: ShotType): CompositionReading {
        val lEye = if (visible(frame, Keypoints.LEFT_EYE)) frame[Keypoints.LEFT_EYE] else null
        val rEye = if (visible(frame, Keypoints.RIGHT_EYE)) frame[Keypoints.RIGHT_EYE] else null
        val nose = if (visible(frame, Keypoints.NOSE)) frame[Keypoints.NOSE] else null
        val eyeY: Float? = when {
            lEye != null && rEye != null -> (lEye.y + rEye.y) / 2f
            lEye != null -> lEye.y
            rEye != null -> rEye.y
            nose != null -> nose.y
            else -> null
        }
        val cues = ArrayList<String>(3)

        var eyeScore = 50f
        if (eyeY != null) {
            val dist = abs(eyeY - THIRDS_Y)
            eyeScore = 100f * (1f - min(1f, dist / 0.25f))
            if (dist > 0.08f) {
                cues += if (eyeY > THIRDS_Y) "Raise the camera — eyes sit near the upper third line"
                else "Lower the camera — eyes sit near the upper third line"
            }
        }

        var headScore = 60f
        if (eyeY != null) {
            val (lo, hi) = when (shot) {
                ShotType.HEADSHOT -> 0.10f to 0.30f
                ShotType.HALF_BODY -> 0.08f to 0.28f
                ShotType.THREE_QUARTER -> 0.07f to 0.26f
                ShotType.FULL_BODY -> 0.06f to 0.25f
            }
            val headroom = eyeY - 0.08f
            headScore = when {
                headroom < lo -> (100f - (lo - headroom) / lo * 100f).coerceAtLeast(0f)
                headroom > hi -> (100f - (headroom - hi) / headroom * 100f).coerceAtLeast(0f)
                else -> 100f
            }
            if (headroom < lo) cues += "Leave a little headroom above your head"
            else if (headroom > hi) cues += "Too much headroom — step closer"
        }

        var levelScore = 60f
        var tilt: Float? = null
        if (visible(frame, Keypoints.LEFT_SHOULDER) && visible(frame, Keypoints.RIGHT_SHOULDER)) {
            val l = frame[Keypoints.LEFT_SHOULDER]
            val r = frame[Keypoints.RIGHT_SHOULDER]
            tilt = Math.toDegrees(kotlin.math.atan2((r.y - l.y).toDouble(), (r.x - l.x).toDouble())).toFloat()
            val absTilt = abs(tilt)
            levelScore = (100f - absTilt / 8f * 100f).coerceIn(0f, 100f)
            if (absTilt > 6f) cues += if (tilt > 0) "Straighten the frame — right shoulder is low" else "Straighten the frame — left shoulder is low"
        }

        val expected: List<Pair<Int, String>> = when (shot) {
            ShotType.HEADSHOT -> listOf(Keypoints.NOSE to "head", Keypoints.LEFT_EYE to "head", Keypoints.RIGHT_EYE to "head")
            ShotType.HALF_BODY -> listOf(
                Keypoints.LEFT_SHOULDER to "shoulder", Keypoints.RIGHT_SHOULDER to "shoulder",
                Keypoints.LEFT_ELBOW to "elbow", Keypoints.RIGHT_ELBOW to "elbow",
                Keypoints.LEFT_WRIST to "wrist", Keypoints.RIGHT_WRIST to "wrist"
            )
            ShotType.THREE_QUARTER -> listOf(
                Keypoints.LEFT_SHOULDER to "shoulder", Keypoints.RIGHT_SHOULDER to "shoulder",
                Keypoints.LEFT_ELBOW to "elbow", Keypoints.RIGHT_ELBOW to "elbow",
                Keypoints.LEFT_WRIST to "wrist", Keypoints.RIGHT_WRIST to "wrist",
                Keypoints.LEFT_HIP to "hip", Keypoints.RIGHT_HIP to "hip",
                Keypoints.LEFT_KNEE to "knee", Keypoints.RIGHT_KNEE to "knee"
            )
            ShotType.FULL_BODY -> listOf(
                Keypoints.LEFT_SHOULDER to "shoulder", Keypoints.RIGHT_SHOULDER to "shoulder",
                Keypoints.LEFT_ELBOW to "elbow", Keypoints.RIGHT_ELBOW to "elbow",
                Keypoints.LEFT_WRIST to "wrist", Keypoints.RIGHT_WRIST to "wrist",
                Keypoints.LEFT_HIP to "hip", Keypoints.RIGHT_HIP to "hip",
                Keypoints.LEFT_KNEE to "knee", Keypoints.RIGHT_KNEE to "knee",
                Keypoints.LEFT_ANKLE to "ankle", Keypoints.RIGHT_ANKLE to "ankle",
                Keypoints.LEFT_FOOT_INDEX to "foot", Keypoints.RIGHT_FOOT_INDEX to "foot"
            )
        }
        val cropped = ArrayList<String>()
        for ((index, name) in expected) {
            if (!visible(frame, index)) continue
            val lm = frame[index]
            val nearEdge = lm.x < EDGE_MARGIN || lm.x > 1f - EDGE_MARGIN || lm.y < EDGE_MARGIN || lm.y > 1f - EDGE_MARGIN
            if (nearEdge && name !in cropped) cropped += name
        }
        val cropScore = (100f - 25f * cropped.size).coerceAtLeast(0f)
        if (cropped.isNotEmpty()) cues += "Step back — ${cropped.joinToString(", ")} cut by the frame"

        val overall = (0.35f * eyeScore + 0.25f * headScore + 0.20f * levelScore + 0.20f * cropScore).coerceIn(0f, 100f)
        return CompositionReading(
            eyeLineY = eyeY,
            headroom = eyeY?.let { it - 0.08f },
            shoulderTiltDeg = tilt,
            croppedLimbs = cropped,
            score = overall,
            cues = cues.take(2)
        )
    }
}
