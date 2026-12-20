package com.atelier.wardrobe.studio

import kotlin.math.cos
import kotlin.math.sin

/**
 * Curated pose library: 27 templates generated from a parametric skeleton in torso space
 * (hip-midpoint origin, torso length = 1). Angle targets are derived from the generated
 * landmark geometry so ghost overlay and matching always agree.
 */
object PoseLibrary {

    private enum class ArmKind { RELAXED, HAND_ON_HIP, HAND_ON_HEAD, POINT_UP, PEACE, CROSSED, IN_POCKET, EXTENDED_SIDE, WAVE }
    private enum class LegKind { STRAIGHT, WIDE, CROSSED, ONE_BENT, LUNGE, SITTING }

    private data class ArmPose(val elbow: Point2, val wrist: Point2, val hand: Point2)

    private fun armPose(kind: ArmKind): ArmPose = when (kind) {
        ArmKind.RELAXED -> ArmPose(Point2(0.58f, -0.45f), Point2(0.62f, 0.05f), Point2(0.63f, 0.14f))
        ArmKind.HAND_ON_HIP -> ArmPose(Point2(0.86f, -0.62f), Point2(0.36f, -0.10f), Point2(0.30f, -0.06f))
        ArmKind.HAND_ON_HEAD -> ArmPose(Point2(0.76f, -1.28f), Point2(0.30f, -1.62f), Point2(0.24f, -1.60f))
        ArmKind.POINT_UP -> ArmPose(Point2(0.60f, -1.30f), Point2(0.50f, -1.80f), Point2(0.49f, -1.92f))
        ArmKind.PEACE -> ArmPose(Point2(0.78f, -1.12f), Point2(0.44f, -1.64f), Point2(0.40f, -1.76f))
        ArmKind.CROSSED -> ArmPose(Point2(0.42f, -0.40f), Point2(-0.18f, -0.62f), Point2(-0.26f, -0.66f))
        ArmKind.IN_POCKET -> ArmPose(Point2(0.60f, -0.45f), Point2(0.34f, 0.02f), Point2(0.30f, 0.10f))
        ArmKind.EXTENDED_SIDE -> ArmPose(Point2(0.80f, -0.85f), Point2(0.98f, -0.72f), Point2(1.05f, -0.68f))
        ArmKind.WAVE -> ArmPose(Point2(0.70f, -1.20f), Point2(0.52f, -1.70f), Point2(0.48f, -1.80f))
    }

    private fun rotate(p: Point2, pivotX: Float, pivotY: Float, deg: Float): Point2 {
        val r = Math.toRadians(deg.toDouble())
        val c = cos(r).toFloat()
        val s = sin(r).toFloat()
        val dx = p.x - pivotX
        val dy = p.y - pivotY
        return Point2(pivotX + dx * c - dy * s, pivotY + dx * s + dy * c)
    }

    private fun legPoints(kind: LegKind, side: Float, stance: Float): List<Point2> {
        val knee: Point2
        val ankle: Point2
        val heel: Point2
        val foot: Point2
        when (kind) {
            LegKind.STRAIGHT -> {
                knee = Point2(stance * side, 0.62f); ankle = Point2(stance * side, 1.25f)
                heel = Point2(stance * side, 1.30f); foot = Point2((stance + 0.05f) * side, 1.38f)
            }
            LegKind.WIDE -> {
                knee = Point2(stance * 1.2f * side, 0.60f); ankle = Point2(stance * 1.5f * side, 1.20f)
                heel = Point2(stance * 1.5f * side, 1.26f); foot = Point2((stance * 1.55f + 0.04f) * side, 1.33f)
            }
            LegKind.CROSSED -> {
                knee = Point2(0.30f * side, 0.62f); ankle = Point2(-0.08f * side, 1.20f)
                heel = Point2(-0.09f * side, 1.25f); foot = Point2(-0.04f * side, 1.30f)
            }
            LegKind.ONE_BENT -> if (side > 0f) {
                knee = Point2(stance, 0.62f); ankle = Point2(stance, 1.25f)
                heel = Point2(stance, 1.30f); foot = Point2(stance + 0.05f, 1.38f)
            } else {
                knee = Point2(-0.40f, 0.58f); ankle = Point2(-0.12f, 0.95f)
                heel = Point2(-0.12f, 1.00f); foot = Point2(-0.08f, 1.04f)
            }
            LegKind.LUNGE -> if (side > 0f) {
                knee = Point2(0.50f, 0.62f); ankle = Point2(0.42f, 1.25f)
                heel = Point2(0.42f, 1.30f); foot = Point2(0.47f, 1.37f)
            } else {
                knee = Point2(-0.20f, 0.72f); ankle = Point2(-0.34f, 1.27f)
                heel = Point2(-0.36f, 1.32f); foot = Point2(-0.30f, 1.38f)
            }
            LegKind.SITTING -> {
                knee = Point2(0.55f * side, 0.14f); ankle = Point2(0.55f * side, 0.80f)
                heel = Point2(0.55f * side, 0.85f); foot = Point2(0.62f * side, 0.87f)
            }
        }
        return listOf(knee, ankle, heel, foot)
    }

    private val angleSpecs: List<Pair<AngleKind, Float>> = listOf(
        AngleKinds.SHOULDER_TILT to 8f,
        AngleKinds.HEAD_TILT to 10f,
        AngleKinds.ELBOW_BEND_L to 35f,
        AngleKinds.ELBOW_BEND_R to 35f,
        AngleKinds.HIP_SHIFT to 0.12f,
        AngleKinds.STANCE_WIDTH to 0.12f,
        AngleKinds.TORSO_LEAN to 8f,
        AngleKinds.WRIST_HEIGHT_L to 0.30f,
        AngleKinds.WRIST_HEIGHT_R to 0.30f
    )

    private fun build(
        id: String,
        name: String,
        genders: List<GenderPresentation>,
        modes: List<ShootingMode>,
        vibes: List<Vibe>,
        shots: List<ShotType>,
        lighting: LightingStyle,
        cues: List<String>,
        shoulderTilt: Float = 0f,
        headTilt: Float = 0f,
        hipShift: Float = 0f,
        stance: Float = 0.32f,
        leftArm: ArmKind = ArmKind.RELAXED,
        rightArm: ArmKind = ArmKind.RELAXED,
        legs: LegKind = LegKind.STRAIGHT
    ): PoseTemplate {
        val points = arrayOfNulls<Point2>(33)
        val tRad = Math.toRadians(shoulderTilt.toDouble())
        val ct = cos(tRad).toFloat()
        val st = sin(tRad).toFloat()
        points[Keypoints.LEFT_SHOULDER] = Point2(0.48f * ct, -1f + 0.48f * st)
        points[Keypoints.RIGHT_SHOULDER] = Point2(-0.48f * ct, -1f - 0.48f * st)
        points[Keypoints.LEFT_HIP] = Point2(hipShift + 0.30f, 0f)
        points[Keypoints.RIGHT_HIP] = Point2(hipShift - 0.30f, 0f)

        val pivotX = 0f
        val pivotY = -1.05f
        fun head(x: Float, y: Float) = rotate(Point2(x, y), pivotX, pivotY, headTilt)
        points[Keypoints.NOSE] = head(0f, -1.50f)
        points[Keypoints.LEFT_EYE_INNER] = head(0.055f, -1.56f)
        points[Keypoints.LEFT_EYE] = head(0.115f, -1.57f)
        points[Keypoints.LEFT_EYE_OUTER] = head(0.175f, -1.56f)
        points[Keypoints.RIGHT_EYE_INNER] = head(-0.055f, -1.56f)
        points[Keypoints.RIGHT_EYE] = head(-0.115f, -1.57f)
        points[Keypoints.RIGHT_EYE_OUTER] = head(-0.175f, -1.56f)
        points[Keypoints.LEFT_EAR] = head(0.255f, -1.54f)
        points[Keypoints.RIGHT_EAR] = head(-0.255f, -1.54f)
        points[Keypoints.MOUTH_LEFT] = head(0.055f, -1.44f)
        points[Keypoints.MOUTH_RIGHT] = head(-0.055f, -1.44f)

        fun arm(kind: ArmKind, side: Float, shoulder: Int, elbow: Int, wrist: Int, pinky: Int, index: Int, thumb: Int) {
            val a = armPose(kind)
            points[elbow] = Point2(a.elbow.x * side, a.elbow.y)
            points[wrist] = Point2(a.wrist.x * side, a.wrist.y)
            points[pinky] = Point2((a.hand.x - 0.02f) * side, a.hand.y + 0.03f)
            points[index] = Point2((a.hand.x + 0.04f) * side, a.hand.y)
            points[thumb] = Point2((a.hand.x - 0.05f) * side, a.hand.y - 0.02f)
        }
        arm(leftArm, 1f, Keypoints.LEFT_SHOULDER, Keypoints.LEFT_ELBOW, Keypoints.LEFT_WRIST, Keypoints.LEFT_PINKY, Keypoints.LEFT_INDEX, Keypoints.LEFT_THUMB)
        arm(rightArm, -1f, Keypoints.RIGHT_SHOULDER, Keypoints.RIGHT_ELBOW, Keypoints.RIGHT_WRIST, Keypoints.RIGHT_PINKY, Keypoints.RIGHT_INDEX, Keypoints.RIGHT_THUMB)

        fun leg(side: Float, hip: Int, knee: Int, ankle: Int, heel: Int, foot: Int) {
            val pts = legPoints(legs, side, stance)
            points[knee] = pts[0]; points[ankle] = pts[1]; points[heel] = pts[2]; points[foot] = pts[3]
        }
        leg(1f, Keypoints.LEFT_HIP, Keypoints.LEFT_KNEE, Keypoints.LEFT_ANKLE, Keypoints.LEFT_HEEL, Keypoints.LEFT_FOOT_INDEX)
        leg(-1f, Keypoints.RIGHT_HIP, Keypoints.RIGHT_KNEE, Keypoints.RIGHT_ANKLE, Keypoints.RIGHT_HEEL, Keypoints.RIGHT_FOOT_INDEX)

        val map = HashMap<Int, Point2>(33)
        for (i in 0 until 33) map[i] = points[i]!!
        val synthetic = NormalizedPose(
            points = List(33) { map[it] },
            hipMid = Point2(hipShift, 0f),
            shoulderMid = Point2(0f, -1f),
            torsoLength = 1f
        )
        val targets = angleSpecs.mapNotNull { (kind, tol) ->
            PoseMatcher.feature(kind, synthetic)?.let { AngleTarget(kind, it, tol) }
        }
        return PoseTemplate(
            id = id, name = name,
            genders = genders.toSet(), modes = modes.toSet(), vibes = vibes.toSet(), shotTypes = shots.toSet(),
            lightingStyle = lighting, landmarks = map, angleTargets = targets, cues = cues
        )
    }

    private val ALL = GenderPresentation.UNISEX
    private val M = GenderPresentation.MALE
    private val F = GenderPresentation.FEMALE

    val all: List<PoseTemplate> = listOf(
        build(
            "power_stance", "Power stance", listOf(M), listOf(ShootingMode.SOLO_PORTRAIT, ShootingMode.STREET_CANDID),
            listOf(Vibe.EDITORIAL_CONFIDENT, Vibe.STREETWEAR_URBAN), listOf(ShotType.FULL_BODY, ShotType.THREE_QUARTER),
            LightingStyle.LOOP_REMBRANDT, listOf("Feet wider than hips, weight even", "Shoulders relaxed and down"),
            shoulderTilt = 2f, stance = 0.50f
        ),
        build(
            "editorial_hand_on_hip", "Editorial hand on hip", listOf(F), listOf(ShootingMode.SOLO_PORTRAIT, ShootingMode.OUTFIT_SHOWCASE),
            listOf(Vibe.EDITORIAL_CONFIDENT, Vibe.MINIMAL_AESTHETIC), listOf(ShotType.THREE_QUARTER, ShotType.FULL_BODY),
            LightingStyle.SOFT_FRONT, listOf("Pop one hip out, elbow softly bent", "Lift the chin just a touch"),
            shoulderTilt = 4f, hipShift = 0.08f, leftArm = ArmKind.HAND_ON_HIP
        ),
        build(
            "soft_front_relaxed", "Soft relaxed portrait", listOf(F, M, ALL), listOf(ShootingMode.SOLO_PORTRAIT),
            listOf(Vibe.CASUAL_NATURAL, Vibe.MINIMAL_AESTHETIC), listOf(ShotType.HEADSHOT, ShotType.HALF_BODY),
            LightingStyle.SOFT_FRONT, listOf("Drop your shoulders and breathe", "Angle your body slightly to the light"),
            stance = 0.26f
        ),
        build(
            "linkedin_half_body", "LinkedIn half body", listOf(F, M, ALL), listOf(ShootingMode.SOLO_PORTRAIT),
            listOf(Vibe.PROFESSIONAL_LINKEDIN), listOf(ShotType.HEADSHOT, ShotType.HALF_BODY),
            LightingStyle.SOFT_FRONT, listOf("Turn 15 degrees and look at the lens", "Keep your arms relaxed at your sides"),
            stance = 0.24f
        ),
        build(
            "moody_split_side", "Moody side light", listOf(F, M, ALL), listOf(ShootingMode.SOLO_PORTRAIT, ShootingMode.STREET_CANDID),
            listOf(Vibe.CINEMATIC_MOODY), listOf(ShotType.HEADSHOT, ShotType.HALF_BODY),
            LightingStyle.SPLIT_SIDE, listOf("Turn your cheek toward the light", "Lower your chin slightly"),
            shoulderTilt = 5f, headTilt = 6f
        ),
        build(
            "golden_hour_lean", "Golden hour lean", listOf(F, M, ALL), listOf(ShootingMode.SOLO_PORTRAIT, ShootingMode.STREET_CANDID),
            listOf(Vibe.CASUAL_NATURAL, Vibe.CINEMATIC_MOODY), listOf(ShotType.THREE_QUARTER),
            LightingStyle.GOLDEN_HOUR, listOf("Lean your weight onto one leg", "Let the sun rim the side of your face"),
            hipShift = 0.12f, leftArm = ArmKind.IN_POCKET
        ),
        build(
            "street_lean_wall", "Street wall lean", listOf(F, M, ALL), listOf(ShootingMode.STREET_CANDID, ShootingMode.SOLO_PORTRAIT),
            listOf(Vibe.STREETWEAR_URBAN, Vibe.CASUAL_NATURAL), listOf(ShotType.THREE_QUARTER, ShotType.FULL_BODY),
            LightingStyle.ANY, listOf("Shift your hips over one foot", "One hand in the pocket, look past the lens"),
            hipShift = 0.15f, stance = 0.40f, leftArm = ArmKind.IN_POCKET
        ),
        build(
            "mirror_selfie_peace", "Mirror selfie peace", listOf(F, M, ALL), listOf(ShootingMode.MIRROR_SELFIE),
            listOf(Vibe.PLAYFUL_DYNAMIC, Vibe.STREETWEAR_URBAN, Vibe.CASUAL_NATURAL), listOf(ShotType.HALF_BODY),
            LightingStyle.SOFT_FRONT, listOf("Hold the phone at chest height", "Make a peace sign beside your cheek"),
            rightArm = ArmKind.PEACE
        ),
        build(
            "mirror_selfie_casual", "Mirror selfie casual", listOf(F, M, ALL), listOf(ShootingMode.MIRROR_SELFIE),
            listOf(Vibe.CASUAL_NATURAL, Vibe.MINIMAL_AESTHETIC), listOf(ShotType.HALF_BODY),
            LightingStyle.SOFT_FRONT, listOf("Relax one hand in your pocket", "Tip the phone down a little"),
            leftArm = ArmKind.IN_POCKET
        ),
        build(
            "gym_flex", "Gym double biceps", listOf(M), listOf(ShootingMode.GYM_FITNESS),
            listOf(Vibe.PLAYFUL_DYNAMIC, Vibe.EDITORIAL_CONFIDENT), listOf(ShotType.THREE_QUARTER, ShotType.FULL_BODY),
            LightingStyle.HARSH_OVERHEAD, listOf("Hands up at shoulder height, elbows out", "Squeeze and hold"),
            stance = 0.48f, leftArm = ArmKind.HAND_ON_HEAD, rightArm = ArmKind.HAND_ON_HEAD
        ),
        build(
            "gym_post_run", "Post-run stance", listOf(F, M, ALL), listOf(ShootingMode.GYM_FITNESS),
            listOf(Vibe.CASUAL_NATURAL, Vibe.PLAYFUL_DYNAMIC), listOf(ShotType.FULL_BODY),
            LightingStyle.ANY, listOf("Stand tall, hands loose", "One foot slightly forward"),
            stance = 0.42f
        ),
        build(
            "couple_symmetric", "Couple symmetric", listOf(F, M, ALL), listOf(ShootingMode.COUPLE),
            listOf(Vibe.CASUAL_NATURAL, Vibe.EDITORIAL_CONFIDENT), listOf(ShotType.THREE_QUARTER, ShotType.FULL_BODY),
            LightingStyle.SOFT_FRONT, listOf("Stand shoulder to shoulder", "Turn slightly inward toward each other"),
            stance = 0.30f
        ),
        build(
            "couple_lean_in", "Couple lean in", listOf(F, M, ALL), listOf(ShootingMode.COUPLE),
            listOf(Vibe.PLAYFUL_DYNAMIC, Vibe.CASUAL_NATURAL, Vibe.TRADITIONAL_ETHNIC), listOf(ShotType.HALF_BODY),
            LightingStyle.SOFT_FRONT, listOf("Tilt your head toward your partner", "Keep shoulders relaxed"),
            shoulderTilt = 3f, headTilt = 5f
        ),
        build(
            "group_formation", "Group formation", listOf(F, M, ALL), listOf(ShootingMode.GROUP),
            listOf(Vibe.CASUAL_NATURAL, Vibe.EDITORIAL_CONFIDENT, Vibe.TRADITIONAL_ETHNIC), listOf(ShotType.FULL_BODY),
            LightingStyle.SOFT_FRONT, listOf("Stand in a shallow V", "Arms relaxed, fronts to the camera"),
            stance = 0.35f
        ),
        build(
            "seated_cafe", "Seated cafe", listOf(F, M, ALL), listOf(ShootingMode.SEATED_CAFE),
            listOf(Vibe.CASUAL_NATURAL, Vibe.CINEMATIC_MOODY), listOf(ShotType.THREE_QUARTER, ShotType.HALF_BODY),
            LightingStyle.LOOP_REMBRANDT, listOf("Sit toward the window light", "Cross your arms loosely"),
            legs = LegKind.SITTING, leftArm = ArmKind.CROSSED, rightArm = ArmKind.CROSSED
        ),
        build(
            "seated_lean_forward", "Seated lean forward", listOf(F, M, ALL), listOf(ShootingMode.SEATED_CAFE),
            listOf(Vibe.PROFESSIONAL_LINKEDIN, Vibe.CASUAL_NATURAL), listOf(ShotType.HALF_BODY),
            LightingStyle.SOFT_FRONT, listOf("Lead forward from the chest", "Rest your forearms on your lap"),
            hipShift = 0.10f, legs = LegKind.SITTING
        ),
        build(
            "outfit_showcase_front", "Outfit showcase front", listOf(F, M, ALL), listOf(ShootingMode.OUTFIT_SHOWCASE),
            listOf(Vibe.MINIMAL_AESTHETIC, Vibe.EDITORIAL_CONFIDENT), listOf(ShotType.FULL_BODY),
            LightingStyle.SOFT_FRONT, listOf("Stand square to the camera", "Chin level, arms a little away from the body"),
            stance = 0.28f
        ),
        build(
            "outfit_showcase_walk", "Outfit walk", listOf(F, M, ALL), listOf(ShootingMode.OUTFIT_SHOWCASE, ShootingMode.STREET_CANDID),
            listOf(Vibe.EDITORIAL_CONFIDENT, Vibe.STREETWEAR_URBAN), listOf(ShotType.FULL_BODY),
            LightingStyle.ANY, listOf("Step into the frame mid-stride", "Swing the opposite arm gently"),
            hipShift = 0.06f, leftArm = ArmKind.RELAXED, rightArm = ArmKind.IN_POCKET, legs = LegKind.LUNGE
        ),
        build(
            "over_shoulder_look", "Over-shoulder look", listOf(F, M, ALL), listOf(ShootingMode.SOLO_PORTRAIT, ShootingMode.STREET_CANDID),
            listOf(Vibe.EDITORIAL_CONFIDENT, Vibe.CINEMATIC_MOODY), listOf(ShotType.HALF_BODY, ShotType.THREE_QUARTER),
            LightingStyle.LOOP_REMBRANDT, listOf("Angle your body away, look back over the shoulder", "Keep one hand on the hip"),
            headTilt = 8f, leftArm = ArmKind.HAND_ON_HIP
        ),
        build(
            "playful_peace_double", "Playful double peace", listOf(F), listOf(ShootingMode.SOLO_PORTRAIT, ShootingMode.MIRROR_SELFIE),
            listOf(Vibe.PLAYFUL_DYNAMIC), listOf(ShotType.HALF_BODY),
            LightingStyle.SOFT_FRONT, listOf("Bring both hands up beside the face", "Tilt your head and smile"),
            headTilt = 5f, leftArm = ArmKind.PEACE, rightArm = ArmKind.PEACE
        ),
        build(
            "hands_in_pockets_casual", "Hands in pockets", listOf(M), listOf(ShootingMode.STREET_CANDID, ShootingMode.SOLO_PORTRAIT),
            listOf(Vibe.CASUAL_NATURAL, Vibe.MINIMAL_AESTHETIC), listOf(ShotType.THREE_QUARTER),
            LightingStyle.ANY, listOf("Both hands loosely in your pockets", "Weight on one leg"),
            stance = 0.38f, leftArm = ArmKind.IN_POCKET, rightArm = ArmKind.IN_POCKET
        ),
        build(
            "dramatic_arm_frame", "Dramatic arm frame", listOf(F), listOf(ShootingMode.SOLO_PORTRAIT),
            listOf(Vibe.CINEMATIC_MOODY, Vibe.EDITORIAL_CONFIDENT), listOf(ShotType.HALF_BODY),
            LightingStyle.DRAMATIC_SIDE, listOf("Raise one hand to your hair", "Turn your face into the shadow side a little"),
            headTilt = -6f, leftArm = ArmKind.HAND_ON_HEAD
        ),
        build(
            "traditional_grace", "Traditional grace", listOf(F), listOf(ShootingMode.OUTFIT_SHOWCASE, ShootingMode.SOLO_PORTRAIT),
            listOf(Vibe.TRADITIONAL_ETHNIC), listOf(ShotType.THREE_QUARTER, ShotType.FULL_BODY),
            LightingStyle.SOFT_FRONT, listOf("Fold your hands softly in front", "Stand tall, shoulders back"),
            stance = 0.20f, leftArm = ArmKind.CROSSED, rightArm = ArmKind.CROSSED
        ),
        build(
            "traditional_noble", "Traditional noble", listOf(M), listOf(ShootingMode.OUTFIT_SHOWCASE, ShootingMode.SOLO_PORTRAIT),
            listOf(Vibe.TRADITIONAL_ETHNIC), listOf(ShotType.THREE_QUARTER, ShotType.FULL_BODY),
            LightingStyle.LOOP_REMBRANDT, listOf("One hand at the waist", "Chin slightly lifted"),
            stance = 0.30f, leftArm = ArmKind.HAND_ON_HIP
        ),
        build(
            "fitness_lunge", "Fitness lunge", listOf(F, M, ALL), listOf(ShootingMode.GYM_FITNESS),
            listOf(Vibe.PLAYFUL_DYNAMIC, Vibe.EDITORIAL_CONFIDENT), listOf(ShotType.FULL_BODY),
            LightingStyle.ANY, listOf("Long lunge, front knee over the ankle", "Hands loose, torso tall"),
            stance = 0.42f, legs = LegKind.LUNGE
        ),
        build(
            "minimal_arms_extended", "Minimal arms extended", listOf(F), listOf(ShootingMode.SOLO_PORTRAIT, ShootingMode.OUTFIT_SHOWCASE),
            listOf(Vibe.MINIMAL_AESTHETIC, Vibe.EDITORIAL_CONFIDENT), listOf(ShotType.FULL_BODY),
            LightingStyle.SOFT_FRONT, listOf("Open both arms slightly away from the body", "Look straight into the lens"),
            stance = 0.30f, leftArm = ArmKind.EXTENDED_SIDE, rightArm = ArmKind.EXTENDED_SIDE
        ),
        build(
            "candid_laugh", "Candid laugh", listOf(F, M, ALL), listOf(ShootingMode.STREET_CANDID, ShootingMode.SOLO_PORTRAIT),
            listOf(Vibe.CASUAL_NATURAL, Vibe.PLAYFUL_DYNAMIC), listOf(ShotType.HALF_BODY),
            LightingStyle.ANY, listOf("Relax and let a real smile out", "Tilt your head slightly to one side"),
            shoulderTilt = 3f, headTilt = 6f
        )
    )

    fun byId(id: String): PoseTemplate? = all.firstOrNull { it.id == id }

    fun lightingFit(style: LightingStyle, measured: LightingClass): Float = when (style) {
        LightingStyle.ANY -> 0.5f
        LightingStyle.SOFT_FRONT -> softFrontFit(measured)
        LightingStyle.LOOP_REMBRANDT -> when (measured) {
            LightingClass.SOFT_FRONT -> 0.7f; LightingClass.LOOP_REMBRANDT -> 1f; LightingClass.SPLIT_SIDE -> 0.7f
            LightingClass.HARSH_OVERHEAD -> 0.5f; LightingClass.BACKLIT_SILHOUETTE -> 0.4f
            LightingClass.UNDEREXPOSED -> 0.2f; LightingClass.OVEREXPOSED -> 0.25f
        }
        LightingStyle.SPLIT_SIDE, LightingStyle.DRAMATIC_SIDE -> when (measured) {
            LightingClass.SPLIT_SIDE -> 1f; LightingClass.LOOP_REMBRANDT -> 0.8f; LightingClass.HARSH_OVERHEAD -> 0.6f
            LightingClass.SOFT_FRONT -> 0.5f; LightingClass.BACKLIT_SILHOUETTE -> 0.5f
            LightingClass.UNDEREXPOSED -> 0.25f; LightingClass.OVEREXPOSED -> 0.25f
        }
        LightingStyle.HARSH_OVERHEAD -> when (measured) {
            LightingClass.HARSH_OVERHEAD -> 1f; LightingClass.SPLIT_SIDE -> 0.7f; LightingClass.LOOP_REMBRANDT -> 0.5f
            LightingClass.SOFT_FRONT -> 0.4f; LightingClass.BACKLIT_SILHOUETTE -> 0.4f
            LightingClass.UNDEREXPOSED -> 0.2f; LightingClass.OVEREXPOSED -> 0.2f
        }
        LightingStyle.GOLDEN_HOUR -> when (measured) {
            LightingClass.LOOP_REMBRANDT -> 0.9f; LightingClass.SOFT_FRONT -> 0.85f; LightingClass.BACKLIT_SILHOUETTE -> 0.8f
            LightingClass.SPLIT_SIDE -> 0.7f; LightingClass.HARSH_OVERHEAD -> 0.4f
            LightingClass.UNDEREXPOSED -> 0.3f; LightingClass.OVEREXPOSED -> 0.2f
        }
    }

    private fun softFrontFit(measured: LightingClass): Float = when (measured) {
        LightingClass.SOFT_FRONT -> 1f; LightingClass.LOOP_REMBRANDT -> 0.85f; LightingClass.SPLIT_SIDE -> 0.45f
        LightingClass.HARSH_OVERHEAD -> 0.3f; LightingClass.BACKLIT_SILHOUETTE -> 0.35f
        LightingClass.UNDEREXPOSED -> 0.2f; LightingClass.OVEREXPOSED -> 0.25f
    }

    /**
     * Ranks templates for the active selectors; confidence is boosted by how closely the live
     * pose already matches, and by how well the template suits the measured light.
     */
    fun rank(
        selectors: StudioSelectors,
        live: NormalizedPose?,
        lighting: LightingClass? = null,
        limit: Int = 3
    ): List<PoseTemplate> = rank(all, selectors, live, lighting, limit)

    fun rank(
        candidates: List<PoseTemplate>,
        selectors: StudioSelectors,
        live: NormalizedPose?,
        lighting: LightingClass? = null,
        limit: Int = 3
    ): List<PoseTemplate> {
        val scored = candidates.mapNotNull { t ->
            val genderScore: Float = when {
                selectors.gender == GenderPresentation.UNISEX ->
                    if (GenderPresentation.UNISEX in t.genders) 1f else 0.85f
                selectors.gender in t.genders -> 1f
                GenderPresentation.UNISEX in t.genders -> 0.7f
                else -> return@mapNotNull null
            }
            val modeScore = if (selectors.mode in t.modes) 1f else 0.5f
            val vibeScore = if (selectors.vibe in t.vibes) 1f else 0.45f
            val shotScore = if (selectors.shotType in t.shotTypes) 1f else 0.5f
            var score = genderScore * 2f + modeScore * 1.5f + vibeScore * 1.2f + shotScore * 1.0f
            if (live != null) score += PoseMatcher.similarity(live, t) * 1.0f
            if (lighting != null) score += lightingFit(t.lightingStyle, lighting) * 0.6f
            t to score
        }
        return scored
            .sortedWith(compareByDescending<Pair<PoseTemplate, Float>> { it.second }.thenBy { it.first.id })
            .take(limit)
            .map { it.first }
    }
}
