package com.atelier.wardrobe

import com.atelier.wardrobe.studio.CompositionAnalyzer
import com.atelier.wardrobe.studio.FaceBox
import com.atelier.wardrobe.studio.Keypoints
import com.atelier.wardrobe.studio.LightingAnalyzer
import com.atelier.wardrobe.studio.LightingClass
import com.atelier.wardrobe.studio.LuminancePlane
import com.atelier.wardrobe.studio.PoseLandmark
import com.atelier.wardrobe.studio.RgbImage
import com.atelier.wardrobe.studio.SceneHarmonyAnalyzer
import com.atelier.wardrobe.studio.ShotType
import com.atelier.wardrobe.studio.SubjectBox
import com.atelier.wardrobe.studio.Vibe
import org.junit.Assert.*
import org.junit.Test

/** Stage 2 gates: pure-JVM lighting, scene harmony/clutter and composition analyzers. */
class SceneAndLightingAnalyzerTest {

    private fun plane(w: Int, h: Int, value: Float) = LuminancePlane(w, h, FloatArray(w * h) { value })

    private fun paintPlane(p: LuminancePlane, left: Float, top: Float, right: Float, bottom: Float, value: Float) {
        val x0 = (left * p.width).toInt().coerceIn(0, p.width - 1)
        val x1 = (right * p.width).toInt().coerceIn(x0 + 1, p.width)
        val y0 = (top * p.height).toInt().coerceIn(0, p.height - 1)
        val y1 = (bottom * p.height).toInt().coerceIn(y0 + 1, p.height)
        for (y in y0 until y1) for (x in x0 until x1) p.data[y * p.width + x] = value
    }

    private fun image(w: Int, h: Int, rgb: Int) = RgbImage(w, h, IntArray(w * h) { rgb })

    private fun paintImage(img: RgbImage, left: Float, top: Float, right: Float, bottom: Float, rgb: Int) {
        val x0 = (left * img.width).toInt().coerceIn(0, img.width - 1)
        val x1 = (right * img.width).toInt().coerceIn(x0 + 1, img.width)
        val y0 = (top * img.height).toInt().coerceIn(0, img.height - 1)
        val y1 = (bottom * img.height).toInt().coerceIn(y0 + 1, img.height)
        for (y in y0 until y1) for (x in x0 until x1) img.pixels[y * img.width + x] = rgb
    }

    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun soft_front_light_is_classified_and_preferred_for_casual() {
        val p = plane(80, 60, 180f)
        val reading = LightingAnalyzer.classify(p, FaceBox(0.3f, 0.2f, 0.7f, 0.55f))
        assertEquals(LightingClass.SOFT_FRONT, reading.classification)
        assertEquals(100f, LightingAnalyzer.score(reading, Vibe.CASUAL_NATURAL), 0.01f)
        assertNull(reading.cue)
    }

    @Test
    fun split_side_light_detected() {
        val p = plane(80, 60, 150f)
        paintPlane(p, 0.2f, 0.1f, 0.4f, 0.7f, 235f)
        val reading = LightingAnalyzer.classify(p, FaceBox(0.2f, 0.2f, 0.8f, 0.6f))
        assertEquals(LightingClass.SPLIT_SIDE, reading.classification)
        assertEquals(95f, LightingAnalyzer.score(reading, Vibe.CINEMATIC_MOODY), 0.01f)
        assertNotNull(reading.cue)
    }

    @Test
    fun backlit_silhouette_detected() {
        val p = plane(80, 60, 200f)
        paintPlane(p, 0.3f, 0.3f, 0.7f, 0.6f, 70f)
        val reading = LightingAnalyzer.classify(p, FaceBox(0.3f, 0.3f, 0.7f, 0.6f))
        assertEquals(LightingClass.BACKLIT_SILHOUETTE, reading.classification)
        assertTrue(reading.cue!!.contains("behind you"))
    }

    @Test
    fun underexposed_face_detected() {
        val p = plane(80, 60, 200f)
        paintPlane(p, 0.3f, 0.3f, 0.7f, 0.6f, 3f)
        val reading = LightingAnalyzer.classify(p, FaceBox(0.3f, 0.3f, 0.7f, 0.6f))
        assertEquals(LightingClass.UNDEREXPOSED, reading.classification)
        assertEquals(25f, LightingAnalyzer.score(reading, Vibe.CASUAL_NATURAL), 0.01f)
        assertNotNull(reading.cue)
    }

    @Test
    fun harsh_overhead_light_detected() {
        val p = plane(80, 60, 120f)
        paintPlane(p, 0.35f, 0.2f, 0.65f, 0.35f, 230f)
        val reading = LightingAnalyzer.classify(p, FaceBox(0.2f, 0.2f, 0.8f, 0.7f))
        assertEquals(LightingClass.HARSH_OVERHEAD, reading.classification)
        assertTrue(LightingAnalyzer.score(reading, Vibe.STREETWEAR_URBAN) > LightingAnalyzer.score(reading, Vibe.PROFESSIONAL_LINKEDIN))
    }

    @Test
    fun scene_contrast_high_beats_blended_outfit() {
        val high = image(64, 48, rgb(240, 230, 210))
        paintImage(high, 0.35f, 0.2f, 0.65f, 0.95f, rgb(20, 30, 60))
        val highReading = SceneHarmonyAnalyzer.analyze(
            high, SubjectBox(0.35f, 0.2f, 0.65f, 0.95f), SubjectBox(0.4f, 0.35f, 0.6f, 0.6f), SubjectBox(0.42f, 0.05f, 0.58f, 0.2f)
        )
        assertEquals("HIGH", highReading.contrast)
        assertTrue(highReading.deltaE > 25.0)

        val low = image(64, 48, rgb(60, 50, 45))
        paintImage(low, 0.35f, 0.2f, 0.65f, 0.95f, rgb(55, 48, 45))
        val lowReading = SceneHarmonyAnalyzer.analyze(
            low, SubjectBox(0.35f, 0.2f, 0.65f, 0.95f), SubjectBox(0.4f, 0.35f, 0.6f, 0.6f), SubjectBox(0.42f, 0.05f, 0.58f, 0.2f)
        )
        assertEquals("LOW", lowReading.contrast)
        assertTrue(lowReading.score < highReading.score)
        assertNotNull(lowReading.cue)
    }

    @Test
    fun busy_background_behind_head_flagged_as_clutter() {
        val busy = image(64, 48, rgb(128, 128, 128))
        paintImage(busy, 0.35f, 0.25f, 0.65f, 0.95f, rgb(20, 30, 60))
        // 4px checkerboard band behind the head.
        for (y in 0 until 12) for (x in 0 until 64) {
            busy.pixels[y * 64 + x] = if (((x / 4) + (y / 4)) % 2 == 0) rgb(230, 230, 230) else rgb(25, 25, 25)
        }
        val busyReading = SceneHarmonyAnalyzer.analyze(
            busy, SubjectBox(0.35f, 0.25f, 0.65f, 0.95f), SubjectBox(0.4f, 0.35f, 0.6f, 0.6f), SubjectBox(0.42f, 0.05f, 0.58f, 0.2f)
        )
        assertTrue("clutter=${busyReading.clutter}", busyReading.clutter > 0.35f)
        assertTrue(busyReading.cue!!.contains("Busy background"))

        val calm = image(64, 48, rgb(128, 128, 128))
        paintImage(calm, 0.35f, 0.25f, 0.65f, 0.95f, rgb(20, 30, 60))
        val calmReading = SceneHarmonyAnalyzer.analyze(
            calm, SubjectBox(0.35f, 0.25f, 0.65f, 0.95f), SubjectBox(0.4f, 0.35f, 0.6f, 0.6f), SubjectBox(0.42f, 0.05f, 0.58f, 0.2f)
        )
        assertTrue("clutter=${calmReading.clutter}", calmReading.clutter < 0.1f)
        assertNull(calmReading.cue)
        assertTrue(calmReading.score > busyReading.score - 40f)
    }

    private fun emptyFrame(): Array<PoseLandmark> = Array(33) { PoseLandmark(0f, 0f, 0f, 0f) }

    @Test
    fun composition_eye_line_at_upper_thirds_scores_full() {
        val lms = emptyFrame()
        lms[Keypoints.LEFT_EYE] = PoseLandmark(0.45f, 1f / 3f, 0f, 1f)
        lms[Keypoints.RIGHT_EYE] = PoseLandmark(0.55f, 1f / 3f, 0f, 1f)
        lms[Keypoints.NOSE] = PoseLandmark(0.5f, 0.37f, 0f, 1f)
        lms[Keypoints.LEFT_SHOULDER] = PoseLandmark(0.38f, 0.50f, 0f, 1f)
        lms[Keypoints.RIGHT_SHOULDER] = PoseLandmark(0.62f, 0.50f, 0f, 1f)
        val reading = CompositionAnalyzer.analyze(com.atelier.wardrobe.studio.PoseFrame(lms.toList()), ShotType.HALF_BODY)
        assertNotNull(reading.eyeLineY)
        assertEquals(1f / 3f, reading.eyeLineY!!, 0.001f)
        assertEquals(100f, reading.score, 0.5f)
        assertTrue(reading.cues.isEmpty())
    }

    @Test
    fun composition_flags_tilted_shoulders_and_cropped_ankles() {
        val lms = emptyFrame()
        lms[Keypoints.LEFT_EYE] = PoseLandmark(0.45f, 0.33f, 0f, 1f)
        lms[Keypoints.RIGHT_EYE] = PoseLandmark(0.55f, 0.33f, 0f, 1f)
        lms[Keypoints.NOSE] = PoseLandmark(0.5f, 0.37f, 0f, 1f)
        lms[Keypoints.LEFT_SHOULDER] = PoseLandmark(0.38f, 0.45f, 0f, 1f)
        lms[Keypoints.RIGHT_SHOULDER] = PoseLandmark(0.62f, 0.55f, 0f, 1f)
        lms[Keypoints.LEFT_HIP] = PoseLandmark(0.42f, 0.7f, 0f, 1f)
        lms[Keypoints.RIGHT_HIP] = PoseLandmark(0.58f, 0.7f, 0f, 1f)
        lms[Keypoints.LEFT_KNEE] = PoseLandmark(0.42f, 0.85f, 0f, 1f)
        lms[Keypoints.RIGHT_KNEE] = PoseLandmark(0.58f, 0.85f, 0f, 1f)
        lms[Keypoints.LEFT_ANKLE] = PoseLandmark(0.42f, 0.99f, 0f, 1f)
        lms[Keypoints.RIGHT_ANKLE] = PoseLandmark(0.58f, 0.99f, 0f, 1f)
        val reading = CompositionAnalyzer.analyze(com.atelier.wardrobe.studio.PoseFrame(lms.toList()), ShotType.FULL_BODY)
        assertTrue(reading.shoulderTiltDeg!! > 15f)
        assertTrue(reading.croppedLimbs.contains("ankle"))
        assertTrue(reading.cues.any { it.contains("Straighten the frame") })
        assertTrue(reading.cues.any { it.contains("Step back") })
        assertTrue(reading.score < 80f)
    }
}
