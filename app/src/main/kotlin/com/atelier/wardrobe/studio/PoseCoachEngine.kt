package com.atelier.wardrobe.studio

import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Cue hysteresis: a new cue set must stay unchanged for [holdMs] before it replaces the
 * one currently shown, so micro-flicker from the detector never reaches the user or TTS.
 */
class CueDebouncer(private val holdMs: Long = 1000L) {
    private var candidate: List<String> = emptyList()
    private var candidateSince: Long = 0L
    private var emitted: List<String> = emptyList()

    fun update(raw: List<String>, nowMs: Long): List<String> {
        if (raw != candidate) {
            candidate = raw
            candidateSince = nowMs
            return emitted
        }
        if (raw != emitted && nowMs - candidateSince >= holdMs) {
            emitted = raw
        }
        return emitted
    }

    fun reset() {
        candidate = emptyList()
        candidateSince = 0L
        emitted = emptyList()
    }
}

/**
 * Auto-shutter: after a steady hold (score >= threshold, stable pose) for [holdMs], run a
 * 3-2-1 countdown and fire one capture. Any dip in score or stability resets it.
 */
class AutoShutter(
    private val scoreThreshold: Int = 88,
    private val holdMs: Long = 1000L,
    private val countdownMs: Long = 3000L
) {
    private var phase: AutoShutterPhase = AutoShutterPhase.IDLE
    private var holdStartedAt: Long = 0L
    private var countdownStartedAt: Long = 0L

    val currentPhase: AutoShutterPhase get() = phase

    fun update(nowMs: Long, score: Int, stable: Boolean, enabled: Boolean): AutoShutterState {
        if (!enabled) {
            reset()
            return AutoShutterState(AutoShutterPhase.IDLE, 0f, 0, false)
        }
        val good = score >= scoreThreshold && stable
        when (phase) {
            AutoShutterPhase.IDLE -> {
                if (good) {
                    phase = AutoShutterPhase.HOLDING
                    holdStartedAt = nowMs
                }
                return AutoShutterState(AutoShutterPhase.HOLDING.takeIf { good } ?: AutoShutterPhase.IDLE, 0f, 0, false)
            }
            AutoShutterPhase.HOLDING -> {
                if (!good) {
                    phase = AutoShutterPhase.IDLE
                    return AutoShutterState(AutoShutterPhase.IDLE, 0f, 0, false)
                }
                val held = nowMs - holdStartedAt
                if (held >= holdMs) {
                    phase = AutoShutterPhase.COUNTDOWN
                    countdownStartedAt = nowMs
                    val remaining = countdownMs
                    return AutoShutterState(
                        AutoShutterPhase.COUNTDOWN, 1f, ceil(remaining / 1000.0).toInt().coerceAtLeast(1), false
                    )
                }
                return AutoShutterState(
                    AutoShutterPhase.HOLDING, (held.toFloat() / holdMs).coerceIn(0f, 1f), 0, false
                )
            }
            AutoShutterPhase.COUNTDOWN -> {
                if (!good) {
                    phase = AutoShutterPhase.IDLE
                    return AutoShutterState(AutoShutterPhase.IDLE, 0f, 0, false)
                }
                val elapsed = nowMs - countdownStartedAt
                val remaining = countdownMs - elapsed
                if (remaining <= 0L) {
                    phase = AutoShutterPhase.IDLE
                    return AutoShutterState(AutoShutterPhase.IDLE, 1f, 0, true)
                }
                val seconds = ceil(remaining / 1000.0).toInt().coerceIn(1, 3)
                return AutoShutterState(
                    AutoShutterPhase.COUNTDOWN, (1f - elapsed.toFloat() / countdownMs).coerceIn(0f, 1f), seconds, false
                )
            }
        }
    }

    fun reset() {
        phase = AutoShutterPhase.IDLE
        holdStartedAt = 0L
        countdownStartedAt = 0L
    }
}

/**
 * Full pure-JVM frame pipeline: pose normalization + matching, lighting, scene harmony,
 * composition, weighted 0-100 score, cue debouncing and the auto-shutter state machine.
 * Weights: pose 40, lighting 25, scene 20, framing 15.
 */
class PoseCoachEngine(
    private val cueHoldMs: Long = 1000L,
    private val autoShutter: AutoShutter = AutoShutter()
) {
    private val debouncer = CueDebouncer(cueHoldMs)
    private var previousPose: NormalizedPose? = null
    private var lastFrame: CoachFrame? = null

    fun frame(selectors: StudioSelectors, raw: RawFrame, autoShutterEnabled: Boolean = true): CoachFrame {
        val pose = raw.pose
        val normalized = pose?.let { PoseNormalizer.normalize(it) }
        val motion = PoseNormalizer.motion(previousPose, normalized)
        previousPose = normalized

        val lighting = if (raw.luma != null && raw.face != null) LightingAnalyzer.classify(raw.luma, raw.face) else null
        val scene = if (raw.scene != null) {
            SceneHarmonyAnalyzer.analyze(raw.scene, raw.subject, raw.torso, raw.head)
        } else null
        val ranked = PoseLibrary.rank(selectors, normalized, lighting?.classification, limit = 3)
        val composition = pose?.let { CompositionAnalyzer.analyze(it, raw.shotType) }

        val alignments: Map<String, Float> = if (normalized != null) {
            ranked.associate { it.id to PoseMatcher.similarity(normalized, it) }
        } else emptyMap()
        val alignment = alignments[ranked.firstOrNull()?.id] ?: 0f
        val poseScore = if (normalized == null) 0 else (alignment * 100f).roundToInt().coerceIn(0, 100)
        val lightingScore = lighting?.let { LightingAnalyzer.score(it, selectors.vibe).roundToInt() } ?: 50
        val sceneScore = scene?.score?.roundToInt() ?: 50
        val framingScore = composition?.score?.roundToInt() ?: 0
        val total = (0.40f * poseScore + 0.25f * lightingScore + 0.20f * sceneScore + 0.15f * framingScore)
            .roundToInt().coerceIn(0, 100)

        val stable = normalized != null && motion < STABILITY_MOTION
        val rawCues = buildCues(normalized, ranked, alignment, lighting, composition, scene)
        val cues = debouncer.update(rawCues, raw.nowMs)
        val auto = autoShutter.update(raw.nowMs, total, stable, autoShutterEnabled)

        return CoachFrame(
            totalScore = total,
            poseScore = poseScore,
            lightingScore = lightingScore,
            sceneScore = sceneScore,
            framingScore = framingScore,
            poseAlignment = alignment,
            activeTemplateId = ranked.firstOrNull()?.id,
            ranked = ranked,
            alignments = alignments,
            cues = cues,
            autoShutter = auto,
            motion = motion,
            stable = stable,
            pose = pose
        ).also { lastFrame = it }
    }

    fun lastEvaluation(): CoachFrame? = lastFrame

    fun reset() {
        debouncer.reset()
        autoShutter.reset()
        previousPose = null
        lastFrame = null
    }

    private fun buildCues(
        normalized: NormalizedPose?,
        ranked: List<PoseTemplate>,
        alignment: Float,
        lighting: LightingReading?,
        composition: CompositionReading?,
        scene: SceneReading?
    ): List<String> {
        val out = ArrayList<String>(4)
        if (normalized == null) {
            out += "Step into frame so your shoulders and hips are visible"
            return out
        }
        lighting?.cue?.let { out += it }
        composition?.cues?.firstOrNull()?.let { out += it }
        if (alignment < 0.82f) {
            ranked.firstOrNull()?.cues?.firstOrNull()?.let { out += it }
        }
        scene?.cue?.let { out += it }
        return out.take(2)
    }

    companion object {
        const val STABILITY_MOTION = 0.06f
    }
}
