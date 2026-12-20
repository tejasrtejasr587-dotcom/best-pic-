package com.atelier.wardrobe.studio

import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseDetector
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Bundled on-device ML Kit pose detection (33 keypoints, stream mode for live analysis).
 * Returns null when no person is found or the detector fails; never fakes a pose.
 */
class PoseDetectorEngine {
    private val detector: PoseDetector = PoseDetection.getClient(
        PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
            .build()
    )

    @androidx.annotation.OptIn(ExperimentalGetImage::class)
    suspend fun detect(image: ImageProxy): PoseFrame? {
        val mediaImage = image.image ?: return null
        val rotation = image.imageInfo.rotationDegrees
        val rotatedW = if (rotation % 180 == 0) image.width else image.height
        val rotatedH = if (rotation % 180 == 0) image.height else image.width
        val input = InputImage.fromMediaImage(mediaImage, rotation)
        return suspendCancellableCoroutine { cont ->
            detector.process(input)
                .addOnSuccessListener { pose ->
                    if (cont.isActive) cont.resume(toFrame(pose, rotatedW, rotatedH))
                }
                .addOnFailureListener { e ->
                    if (cont.isActive) {
                        if (e is CancellationException) cont.cancel(e) else cont.resume(null)
                    }
                }
        }
    }

    private fun toFrame(pose: com.google.mlkit.vision.pose.Pose, width: Int, height: Int): PoseFrame? {
        val lms = pose.allPoseLandmarks
        if (lms.isEmpty() || width <= 0 || height <= 0) return null
        val byType = HashMap<Int, com.google.mlkit.vision.pose.PoseLandmark>(lms.size)
        for (lm in lms) byType[lm.landmarkType] = lm
        val out = ArrayList<PoseLandmark>(33)
        for (i in 0 until 33) {
            val lm = byType[i]
            if (lm == null) {
                out += PoseLandmark(0f, 0f, 0f, 0f)
            } else {
                val pos = lm.position
                out += PoseLandmark(
                    x = pos.x / width,
                    y = pos.y / height,
                    z = lm.position3D.z / width,
                    visibility = lm.inFrameLikelihood.coerceIn(0f, 1f)
                )
            }
        }
        return PoseFrame(out)
    }

    fun close() {
        try {
            detector.close()
        } catch (_: Throwable) {
        }
    }
}
