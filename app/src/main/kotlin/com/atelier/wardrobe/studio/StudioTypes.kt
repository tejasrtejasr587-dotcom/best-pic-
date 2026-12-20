package com.atelier.wardrobe.studio

/**
 * Pure-JVM types for the Live Pose Studio (no Android imports, unit-testable).
 * Landmark indices follow ML Kit Pose (33 keypoints).
 */
object Keypoints {
    const val NOSE = 0
    const val LEFT_EYE_INNER = 1
    const val LEFT_EYE = 2
    const val LEFT_EYE_OUTER = 3
    const val RIGHT_EYE_INNER = 4
    const val RIGHT_EYE = 5
    const val RIGHT_EYE_OUTER = 6
    const val LEFT_EAR = 7
    const val RIGHT_EAR = 8
    const val MOUTH_LEFT = 9
    const val MOUTH_RIGHT = 10
    const val LEFT_SHOULDER = 11
    const val RIGHT_SHOULDER = 12
    const val LEFT_ELBOW = 13
    const val RIGHT_ELBOW = 14
    const val LEFT_WRIST = 15
    const val RIGHT_WRIST = 16
    const val LEFT_PINKY = 17
    const val RIGHT_PINKY = 18
    const val LEFT_INDEX = 19
    const val RIGHT_INDEX = 20
    const val LEFT_THUMB = 21
    const val RIGHT_THUMB = 22
    const val LEFT_HIP = 23
    const val RIGHT_HIP = 24
    const val LEFT_KNEE = 25
    const val RIGHT_KNEE = 26
    const val LEFT_ANKLE = 27
    const val RIGHT_ANKLE = 28
    const val LEFT_HEEL = 29
    const val RIGHT_HEEL = 30
    const val LEFT_FOOT_INDEX = 31
    const val RIGHT_FOOT_INDEX = 32
    val ALL = listOf(
        LEFT_EYE, RIGHT_EYE, LEFT_EAR, RIGHT_EAR, LEFT_SHOULDER, RIGHT_SHOULDER,
        LEFT_ELBOW, RIGHT_ELBOW, LEFT_WRIST, RIGHT_WRIST, LEFT_HIP, RIGHT_HIP,
        LEFT_KNEE, RIGHT_KNEE, LEFT_ANKLE, RIGHT_ANKLE, LEFT_HEEL, RIGHT_HEEL,
        LEFT_FOOT_INDEX, RIGHT_FOOT_INDEX, NOSE, MOUTH_LEFT, MOUTH_RIGHT,
        LEFT_EYE_INNER, LEFT_EYE_OUTER, RIGHT_EYE_INNER, RIGHT_EYE_OUTER,
        LEFT_PINKY, RIGHT_PINKY, LEFT_INDEX, RIGHT_INDEX, LEFT_THUMB, RIGHT_THUMB
    )
}

/** Normalized image coordinates (0..1, y grows downward), mirroring ML Kit output. */
data class PoseLandmark(
    val x: Float,
    val y: Float,
    val z: Float = 0f,
    val visibility: Float = 1f
)

data class PoseFrame(val landmarks: List<PoseLandmark>) {
    init { require(landmarks.size == 33) { "pose frame needs 33 landmarks" } }
    operator fun get(index: Int): PoseLandmark = landmarks[index]
}

/** 2D point in torso space: origin at hip midpoint, one unit = torso length, y negative upward. */
data class Point2(val x: Float, val y: Float)

/** Pose translated to the hip midpoint and scaled by torso length (translation/scale invariant). */
data class NormalizedPose(
    val points: List<Point2?>,
    val hipMid: Point2,
    val shoulderMid: Point2,
    val torsoLength: Float
) {
    fun point(index: Int): Point2? = points[index]
}

/** Skeleton connections for ghost/overlay drawing (torso-space template or live pose). */
val SKELETON_CONNECTIONS: List<Pair<Int, Int>> = listOf(
    Keypoints.LEFT_SHOULDER to Keypoints.RIGHT_SHOULDER,
    Keypoints.LEFT_HIP to Keypoints.RIGHT_HIP,
    Keypoints.LEFT_SHOULDER to Keypoints.LEFT_HIP,
    Keypoints.RIGHT_SHOULDER to Keypoints.RIGHT_HIP,
    Keypoints.LEFT_SHOULDER to Keypoints.LEFT_ELBOW,
    Keypoints.LEFT_ELBOW to Keypoints.LEFT_WRIST,
    Keypoints.RIGHT_SHOULDER to Keypoints.RIGHT_ELBOW,
    Keypoints.RIGHT_ELBOW to Keypoints.RIGHT_WRIST,
    Keypoints.LEFT_HIP to Keypoints.LEFT_KNEE,
    Keypoints.LEFT_KNEE to Keypoints.LEFT_ANKLE,
    Keypoints.RIGHT_HIP to Keypoints.RIGHT_KNEE,
    Keypoints.RIGHT_KNEE to Keypoints.RIGHT_ANKLE
)

enum class GenderPresentation { MALE, FEMALE, UNISEX }
enum class ShootingMode { SOLO_PORTRAIT, COUPLE, GROUP, MIRROR_SELFIE, STREET_CANDID, GYM_FITNESS, OUTFIT_SHOWCASE, SEATED_CAFE }
enum class Vibe { EDITORIAL_CONFIDENT, CASUAL_NATURAL, CINEMATIC_MOODY, MINIMAL_AESTHETIC, STREETWEAR_URBAN, TRADITIONAL_ETHNIC, PROFESSIONAL_LINKEDIN, PLAYFUL_DYNAMIC }
enum class ShotType { HEADSHOT, HALF_BODY, THREE_QUARTER, FULL_BODY }
enum class GridStyle { OFF, RULE_OF_THIRDS, GOLDEN_RATIO, CENTER }

/** Target style a template is designed for (used for ranking + lighting preference). */
enum class LightingStyle { SOFT_FRONT, LOOP_REMBRANDT, SPLIT_SIDE, HARSH_OVERHEAD, DRAMATIC_SIDE, GOLDEN_HOUR, ANY }

/** Measured light class (from the luminance plane). */
enum class LightingClass { SOFT_FRONT, LOOP_REMBRANDT, SPLIT_SIDE, HARSH_OVERHEAD, BACKLIT_SILHOUETTE, UNDEREXPOSED, OVEREXPOSED }

data class AngleKind(val id: String)
object AngleKinds {
    val SHOULDER_TILT = AngleKind("shoulder_tilt")
    val HEAD_TILT = AngleKind("head_tilt")
    val ELBOW_BEND_L = AngleKind("elbow_bend_l")
    val ELBOW_BEND_R = AngleKind("elbow_bend_r")
    val HIP_SHIFT = AngleKind("hip_shift")
    val STANCE_WIDTH = AngleKind("stance_width")
    val TORSO_LEAN = AngleKind("torso_lean")
    val WRIST_HEIGHT_L = AngleKind("wrist_height_l")
    val WRIST_HEIGHT_R = AngleKind("wrist_height_r")
}

data class AngleTarget(val kind: AngleKind, val target: Float, val tolerance: Float)

data class PoseTemplate(
    val id: String,
    val name: String,
    val genders: Set<GenderPresentation>,
    val modes: Set<ShootingMode>,
    val vibes: Set<Vibe>,
    val shotTypes: Set<ShotType>,
    val lightingStyle: LightingStyle,
    /** Target keypoints in torso space (hip-mid origin, torso length = 1). */
    val landmarks: Map<Int, Point2>,
    val angleTargets: List<AngleTarget>,
    val cues: List<String>
)

data class StudioSelectors(
    val gender: GenderPresentation = GenderPresentation.UNISEX,
    val mode: ShootingMode = ShootingMode.SOLO_PORTRAIT,
    val vibe: Vibe = Vibe.CASUAL_NATURAL,
    val shotType: ShotType = ShotType.HALF_BODY
)

/** Normalized rectangles in image coordinates (0..1). */
data class FaceBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

data class SubjectBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

/** Downsampled luminance plane, values 0..255. */
data class LuminancePlane(val width: Int, val height: Int, val data: FloatArray)

/** Downsampled ARGB image used for outfit/background sampling. */
data class RgbImage(val width: Int, val height: Int, val pixels: IntArray)

data class LightingReading(
    val classification: LightingClass,
    val faceMean: Float,
    val leftCheek: Float,
    val rightCheek: Float,
    val forehead: Float,
    val backgroundMean: Float,
    val shadowClip: Float,
    val highlightClip: Float,
    val cue: String?
)

data class SceneReading(
    val harmony: String,
    val deltaE: Double,
    val contrast: String,
    val clutter: Float,
    val score: Float,
    val cue: String?
)

data class CompositionReading(
    val eyeLineY: Float?,
    val headroom: Float?,
    val shoulderTiltDeg: Float?,
    val croppedLimbs: List<String>,
    val score: Float,
    val cues: List<String>
)

/** One camera frame with everything the coach needs (raw planes; engine does the analysis). */
data class RawFrame(
    val pose: PoseFrame?,
    val luma: LuminancePlane?,
    val face: FaceBox?,
    val scene: RgbImage?,
    val subject: SubjectBox?,
    val torso: SubjectBox?,
    val head: SubjectBox?,
    val shotType: ShotType,
    val nowMs: Long
)

enum class AutoShutterPhase { IDLE, HOLDING, COUNTDOWN }

data class AutoShutterState(
    val phase: AutoShutterPhase,
    val progress: Float,
    val countdownSeconds: Int,
    val triggerCapture: Boolean
)

data class CoachFrame(
    val totalScore: Int,
    val poseScore: Int,
    val lightingScore: Int,
    val sceneScore: Int,
    val framingScore: Int,
    val poseAlignment: Float,
    val activeTemplateId: String?,
    val ranked: List<PoseTemplate>,
    /** Alignment 0..1 for every ranked template id. */
    val alignments: Map<String, Float>,
    val cues: List<String>,
    val autoShutter: AutoShutterState,
    val motion: Float,
    val stable: Boolean,
    /** Raw landmarks of the analyzed frame (for the live overlay). */
    val pose: PoseFrame? = null
)
