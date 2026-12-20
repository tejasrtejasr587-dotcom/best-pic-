package com.atelier.wardrobe.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenter
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Tier 1: on-device ML Kit Subject Segmentation producing a transparent-background PNG.
 * If the detector is unavailable (model not downloaded / no Play services), the engine
 * returns the original photo flagged as fallback — never a fake cutout.
 */
class MlKitCutoutEngine : CutoutEngine {
    override val tier = 1
    override val name = "ML Kit Subject Cutout"

    private val segmenter: SubjectSegmenter by lazy {
        SubjectSegmentation.getClient(
            SubjectSegmenterOptions.Builder()
                .enableForegroundBitmap()
                .enableForegroundConfidenceMask()
                .build()
        )
    }

    override suspend fun cutout(photoJpeg: ByteArray): CutoutResult {
        val foreground = try {
            val bitmap = android.graphics.BitmapFactory.decodeByteArray(photoJpeg, 0, photoJpeg.size)
                ?: return CutoutResult(photoJpeg, usedFallbackOriginal = true)
            val image = InputImage.fromBitmap(bitmap, 0)
            withTimeout(8_000L) {
                suspendCancellableCoroutine { cont ->
                    segmenter.process(image)
                        .addOnSuccessListener { cont.resume(it) }
                        .addOnFailureListener { cont.resumeWithException(it) }
                }.foregroundBitmap
            }
        } catch (t: TimeoutCancellationException) {
            return CutoutResult(photoJpeg, usedFallbackOriginal = true)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            return CutoutResult(photoJpeg, usedFallbackOriginal = true)
        } ?: return CutoutResult(photoJpeg, usedFallbackOriginal = true)

        return CutoutResult(encodePng(foreground), usedFallbackOriginal = false)
    }

    private fun encodePng(bmp: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

    /** Pixel-array path used by the demo seeder and tests (pure JVM). */
    internal fun cutoutFromPixels(argb: IntArray, w: Int, h: Int): ByteArray = PngEncoder.encode(argb, w, h)
}
