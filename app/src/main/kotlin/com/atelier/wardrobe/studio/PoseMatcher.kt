package com.atelier.wardrobe.studio

import kotlin.math.acos
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sqrt

/** Feature extraction from a normalized pose + template/live similarity scoring. */
object PoseMatcher {

    fun shoulderTiltDeg(n: NormalizedPose): Float? {
        val l = n.point(Keypoints.LEFT_SHOULDER) ?: return null
        val r = n.point(Keypoints.RIGHT_SHOULDER) ?: return null
        return Math.toDegrees(kotlin.math.atan2(r.y - l.y, r.x - l.x).toDouble()).toFloat()
    }

    fun headTiltDeg(n: NormalizedPose): Float? {
        val l = n.point(Keypoints.LEFT_EYE) ?: n.point(Keypoints.LEFT_EAR) ?: return null
        val r = n.point(Keypoints.RIGHT_EYE) ?: n.point(Keypoints.RIGHT_EAR) ?: return null
        return Math.toDegrees(kotlin.math.atan2(r.y - l.y, r.x - l.x).toDouble()).toFloat()
    }

    fun torsoLeanDeg(n: NormalizedPose): Float? =
        Math.toDegrees(kotlin.math.atan2(abs(n.hipMid.x - n.shoulderMid.x), abs(n.shoulderMid.y - n.hipMid.y)).toDouble()).toFloat()

    private fun elbowBendDeg(n: NormalizedPose, shoulder: Int, elbow: Int, wrist: Int): Float? {
        val s = n.point(shoulder) ?: return null
        val e = n.point(elbow) ?: return null
        val w = n.point(wrist) ?: return null
        val a1 = sqrt((s.x - e.x).pow(2) + (s.y - e.y).pow(2))
        val a2 = sqrt((w.x - e.x).pow(2) + (w.y - e.y).pow(2))
        if (a1 < 1e-5f || a2 < 1e-5f) return null
        val dot = ((s.x - e.x) * (w.x - e.x) + (s.y - e.y) * (w.y - e.y)) / (a1 * a2)
        return Math.toDegrees(acos(dot.coerceIn(-1f, 1f)).toDouble()).toFloat()
    }

    private fun wristHeight(n: NormalizedPose, wrist: Int): Float? {
        val w = n.point(wrist) ?: return null
        val s = n.point(if (wrist == Keypoints.LEFT_WRIST) Keypoints.LEFT_SHOULDER else Keypoints.RIGHT_SHOULDER) ?: return null
        return w.y - s.y
    }

    /** Value of an angle kind for a normalized pose; null when required points are missing. */
    fun feature(kind: AngleKind, n: NormalizedPose): Float? = when (kind) {
        AngleKinds.SHOULDER_TILT -> shoulderTiltDeg(n)?.let { abs(it) }
        AngleKinds.HEAD_TILT -> headTiltDeg(n)?.let { abs(it) }
        AngleKinds.TORSO_LEAN -> torsoLeanDeg(n)
        AngleKinds.ELBOW_BEND_L -> elbowBendDeg(n, Keypoints.LEFT_SHOULDER, Keypoints.LEFT_ELBOW, Keypoints.LEFT_WRIST)
        AngleKinds.ELBOW_BEND_R -> elbowBendDeg(n, Keypoints.RIGHT_SHOULDER, Keypoints.RIGHT_ELBOW, Keypoints.RIGHT_WRIST)
        AngleKinds.HIP_SHIFT -> StudioGeometry.hipShift(n)
        AngleKinds.STANCE_WIDTH -> stanceWidth(n)
        AngleKinds.WRIST_HEIGHT_L -> wristHeight(n, Keypoints.LEFT_WRIST)
        AngleKinds.WRIST_HEIGHT_R -> wristHeight(n, Keypoints.RIGHT_WRIST)
        else -> null
    }

    private fun stanceWidth(n: NormalizedPose): Float? {
        val l = n.point(Keypoints.LEFT_ANKLE) ?: return null
        val r = n.point(Keypoints.RIGHT_ANKLE) ?: return null
        return abs(l.x - r.x)
    }

    /** 0..1, 1 = the live pose reproduces the template. */
    fun similarity(pose: NormalizedPose, template: PoseTemplate): Float {
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        var used = 0
        for ((index, target) in template.landmarks) {
            val p = pose.point(index) ?: continue
            dot += p.x * target.x + p.y * target.y
            normA += p.x * p.x + p.y * p.y
            normB += target.x * target.x + target.y * target.y
            used++
        }
        if (used == 0 || normA < 1e-9 || normB < 1e-9) return 0f
        val cos = (dot / (sqrt(normA) * sqrt(normB))).coerceIn(-1.0, 1.0)
        val vecFit = ((cos + 1.0) / 2.0).toFloat()
        if (template.angleTargets.isEmpty()) return vecFit
        var angleSum = 0f
        for (t in template.angleTargets) {
            val v = feature(t.kind, pose) ?: continue
            angleSum += max(0f, 1f - abs(v - t.target) / t.tolerance)
        }
        val angleFit = angleSum / template.angleTargets.size
        return (0.65f * vecFit + 0.35f * angleFit).coerceIn(0f, 1f)
    }

    private fun max(a: Float, b: Float) = if (a > b) a else b
}
