package com.atelier.wardrobe

import com.atelier.wardrobe.studio.AutoShutter
import com.atelier.wardrobe.studio.AutoShutterPhase
import com.atelier.wardrobe.studio.CoachFrame
import com.atelier.wardrobe.studio.CueDebouncer
import com.atelier.wardrobe.studio.FaceBox
import com.atelier.wardrobe.studio.GenderPresentation
import com.atelier.wardrobe.studio.Keypoints
import com.atelier.wardrobe.studio.LuminancePlane
import com.atelier.wardrobe.studio.PoseCoachEngine
import com.atelier.wardrobe.studio.PoseFrame
import com.atelier.wardrobe.studio.PoseLandmark
import com.atelier.wardrobe.studio.PoseLibrary
import com.atelier.wardrobe.studio.PoseMatcher
import com.atelier.wardrobe.studio.PoseNormalizer
import com.atelier.wardrobe.studio.PoseTemplate
import com.atelier.wardrobe.studio.RawFrame
import com.atelier.wardrobe.studio.RgbImage
import com.atelier.wardrobe.studio.ShotType
import com.atelier.wardrobe.studio.ShootingMode
import com.atelier.wardrobe.studio.StudioGeometry
import com.atelier.wardrobe.studio.StudioSelectors
import com.atelier.wardrobe.studio.SubjectBox
import com.atelier.wardrobe.studio.Vibe
import org.junit.Assert.*
import org.junit.Test

/** Stage 2 gates: pose normalization/match, library ranking, debouncer, auto-shutter and the full coach pipeline. */
class PoseCoachEngineTest {

    private fun frameFromTemplate(t: PoseTemplate, hipX: Float = 0.5f, hipY: Float = 0.55f, torsoPx: Float = 0.22f): PoseFrame =
        PoseFrame(List(33) { i ->
            val p = t.landmarks[i]
            if (p == null) PoseLandmark(0f, 0f, 0f, 0f)
            else PoseLandmark(hipX + p.x * torsoPx, hipY + p.y * torsoPx, 0f, 1f)
        })

    private fun faceBox(frame: PoseFrame): FaceBox {
        val idx = listOf(Keypoints.NOSE, Keypoints.LEFT_EYE, Keypoints.RIGHT_EYE, Keypoints.LEFT_EAR, Keypoints.RIGHT_EAR)
        val xs = idx.map { frame[it].x }
        val ys = idx.map { frame[it].y }
        return FaceBox(xs.min() - 0.03f, ys.min() - 0.03f, xs.max() + 0.03f, ys.max() + 0.03f)
    }

    /** A synthetic well-framed frame: eye line on the upper thirds, even front light, navy outfit on a pale wall. */
    private fun idealRaw(t: PoseTemplate, nowMs: Long): RawFrame {
        val torsoPx = (0.70f - 1f / 3f) / 1.57f
        val frame = frameFromTemplate(t, 0.5f, 0.70f, torsoPx)
        val luma = LuminancePlane(96, 72, FloatArray(96 * 72) { 180f })
        val scene = RgbImage(64, 48, IntArray(64 * 48) { 0xFFECE8E4.toInt() })
        val subject = StudioGeometry.subjectBox(frame) ?: SubjectBox(0.31f, 0.29f, 0.69f, 1f)
        for (y in 0 until 48) for (x in 0 until 64) {
            val nx = (x + 0.5f) / 64f
            val ny = (y + 0.5f) / 48f
            if (nx in subject.left..subject.right && ny in subject.top..subject.bottom) {
                scene.pixels[y * 64 + x] = 0xFF141E3C.toInt()
            }
        }
        return RawFrame(
            pose = frame,
            luma = luma,
            face = faceBox(frame),
            scene = scene,
            subject = subject,
            torso = StudioGeometry.torsoBox(frame),
            head = StudioGeometry.headBox(frame),
            shotType = ShotType.HALF_BODY,
            nowMs = nowMs
        )
    }

    @Test
    fun normalizer_is_translation_and_scale_invariant() {
        val t = PoseLibrary.byId("editorial_hand_on_hip")!!
        val a = PoseNormalizer.normalize(frameFromTemplate(t, 0.4f, 0.6f, 0.18f))!!
        val b = PoseNormalizer.normalize(frameFromTemplate(t, 0.6f, 0.5f, 0.25f))!!
        for (i in 0 until 33) {
            val pa = a.point(i)!!
            val pb = b.point(i)!!
            assertEquals(pa.x, pb.x, 1e-3f)
            assertEquals(pa.y, pb.y, 1e-3f)
        }
    }

    @Test
    fun matcher_scores_identical_pose_full_and_different_pose_lower() {
        val t = PoseLibrary.byId("soft_front_relaxed")!!
        val n = PoseNormalizer.normalize(frameFromTemplate(t))!!
        assertEquals(1f, PoseMatcher.similarity(n, t), 0.02f)
        val other = PoseLibrary.byId("playful_peace_double")!!
        val otherSim = PoseMatcher.similarity(n, other)
        assertTrue("other=$otherSim", otherSim < PoseMatcher.similarity(n, t) - 0.05f)
    }

    @Test
    fun library_has_at_least_24_templates_with_unique_ids() {
        assertTrue(PoseLibrary.all.size >= 24)
        assertEquals(PoseLibrary.all.size, PoseLibrary.all.map { it.id }.toSet().size)
        assertTrue(PoseLibrary.all.all { it.landmarks.size == 33 && it.cues.isNotEmpty() })
    }

    @Test
    fun library_rank_respects_gender_and_is_deterministic() {
        val female = StudioSelectors(GenderPresentation.FEMALE, ShootingMode.MIRROR_SELFIE, Vibe.PLAYFUL_DYNAMIC, ShotType.HALF_BODY)
        val ranked = PoseLibrary.rank(female, null)
        assertEquals(3, ranked.size)
        // mirror_selfie_peace and playful_peace_double tie on selectors; the id tie-break is deterministic.
        assertEquals("mirror_selfie_peace", ranked.first().id)
        assertTrue(ranked.any { it.id == "playful_peace_double" })
        assertEquals(ranked.map { it.id }, PoseLibrary.rank(female, null).map { it.id })
        assertTrue(ranked.all { GenderPresentation.FEMALE in it.genders || GenderPresentation.UNISEX in it.genders })

        val male = StudioSelectors(GenderPresentation.MALE, ShootingMode.MIRROR_SELFIE, Vibe.PLAYFUL_DYNAMIC, ShotType.HALF_BODY)
        val maleRanked = PoseLibrary.rank(male, null)
        assertEquals(3, maleRanked.size)
        assertTrue(maleRanked.none { it.id == "playful_peace_double" })
    }

    @Test
    fun debouncer_ignores_micro_flicker_and_emits_stable_cue() {
        val d = CueDebouncer(1000L)
        var t = 0L
        var flickerEmits = 0
        for (i in 0 until 15) {
            val out = d.update(if (i % 2 == 0) listOf("A") else listOf("B"), t)
            if (out.isNotEmpty()) flickerEmits++
            t += 100
        }
        assertEquals(0, flickerEmits)
        assertEquals(emptyList<String>(), d.update(listOf("C"), 1500))
        assertEquals(emptyList<String>(), d.update(listOf("C"), 2400))
        assertEquals(listOf("C"), d.update(listOf("C"), 2600))
    }

    @Test
    fun auto_shutter_holds_counts_down_and_triggers_once() {
        val shutter = AutoShutter(88, holdMs = 1000L, countdownMs = 3000L)
        assertEquals(AutoShutterPhase.HOLDING, shutter.update(0, 92, true, true).phase)
        val half = shutter.update(500, 92, true, true)
        assertEquals(AutoShutterPhase.HOLDING, half.phase)
        assertEquals(0.5f, half.progress, 1e-3f)
        val countdown = shutter.update(1000, 92, true, true)
        assertEquals(AutoShutterPhase.COUNTDOWN, countdown.phase)
        assertEquals(3, countdown.countdownSeconds)
        assertFalse(countdown.triggerCapture)
        val at2000 = shutter.update(2000, 90, true, true)
        assertEquals(2, at2000.countdownSeconds)
        val fired = shutter.update(4000, 89, true, true)
        assertTrue(fired.triggerCapture)
        assertEquals(AutoShutterPhase.IDLE, fired.phase)
        assertEquals(AutoShutterPhase.HOLDING, shutter.update(4100, 92, true, true).phase)
    }

    @Test
    fun auto_shutter_resets_on_score_dip_or_motion() {
        val shutter = AutoShutter(88, holdMs = 1000L, countdownMs = 3000L)
        shutter.update(0, 92, true, true)
        assertEquals(AutoShutterPhase.IDLE, shutter.update(500, 70, true, true).phase)
        assertEquals(AutoShutterPhase.HOLDING, shutter.update(600, 92, true, true).phase)
        assertEquals(AutoShutterPhase.IDLE, shutter.update(700, 92, false, true).phase)
        assertEquals(AutoShutterPhase.HOLDING, shutter.update(1700, 92, true, true).phase)
        assertEquals(AutoShutterPhase.COUNTDOWN, shutter.update(2700, 92, true, true).phase)
        assertEquals(AutoShutterPhase.IDLE, shutter.update(2900, 60, true, true).phase)
        assertEquals(AutoShutterPhase.HOLDING, shutter.update(3000, 92, true, true).phase)
        assertEquals(AutoShutterPhase.IDLE, shutter.update(3100, 92, true, false).phase)
    }

    @Test
    fun coach_ideal_frame_reaches_auto_shutter_threshold() {
        val t = PoseLibrary.byId("soft_front_relaxed")!!
        val engine = PoseCoachEngine()
        val selectors = StudioSelectors(GenderPresentation.FEMALE, ShootingMode.SOLO_PORTRAIT, Vibe.CASUAL_NATURAL, ShotType.HALF_BODY)
        val cf = engine.frame(selectors, idealRaw(t, 0))
        assertTrue("total=${cf.totalScore} pose=${cf.poseScore} light=${cf.lightingScore} scene=${cf.sceneScore} framing=${cf.framingScore}", cf.totalScore >= 88)
        assertEquals(100, cf.poseScore)
        assertEquals("soft_front_relaxed", cf.activeTemplateId)
        assertTrue(cf.stable)
        assertEquals(AutoShutterPhase.HOLDING, cf.autoShutter.phase)
        assertTrue(cf.cues.isEmpty())
    }

    @Test
    fun coach_without_person_cues_after_debounce() {
        val engine = PoseCoachEngine()
        val selectors = StudioSelectors()
        val rawAt = { now: Long ->
            RawFrame(null, LuminancePlane(32, 24, FloatArray(32 * 24) { 180f }), null, null, null, null, null, ShotType.HALF_BODY, now)
        }
        val first: CoachFrame = engine.frame(selectors, rawAt(0))
        assertEquals(0, first.poseScore)
        assertTrue(first.cues.isEmpty())
        val second = engine.frame(selectors, rawAt(1200))
        assertEquals(1, second.cues.size)
        assertTrue(second.cues.first().contains("Step into frame"))
    }

    @Test
    fun full_pure_engine_pipeline_under_ten_ms_per_frame() {
        val t = PoseLibrary.byId("soft_front_relaxed")!!
        val selectors = StudioSelectors(GenderPresentation.FEMALE, ShootingMode.SOLO_PORTRAIT, Vibe.CASUAL_NATURAL, ShotType.HALF_BODY)
        val engine = PoseCoachEngine()
        var now = 0L
        repeat(40) { engine.frame(selectors, idealRaw(t, now++)) }
        val frames = 200
        val start = System.nanoTime()
        repeat(frames) { engine.frame(selectors, idealRaw(t, now++)) }
        val avgMs = (System.nanoTime() - start) / 1_000_000.0 / frames
        assertTrue("avg=${avgMs}ms", avgMs < 10.0)
    }
}
