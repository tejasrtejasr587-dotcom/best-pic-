package com.atelier.wardrobe.engine

import com.atelier.wardrobe.data.GarmentEntity
import com.atelier.wardrobe.data.UserProfileEntity
import com.atelier.wardrobe.data.WearLogEntity
import kotlin.math.roundToInt

data class StyleContext(
    val occasion: String = "CASUAL",   // WORK | CASUAL | FORMAL | PARTY | SPORT
    val weather: String = "MILD",      // HOT | MILD | COLD | RAIN
    val onePiece: Boolean = false      // Dress/Saree lane instead of top+bottom
)

data class ScoreBreakdown(val color: Int, val occasion: Int, val weather: Int, val accessories: Int)

data class MatchResult(
    val score: Int,
    val breakdown: ScoreBreakdown,
    val warnings: List<String>,
    val rationale: String,
    val picked: Map<String, GarmentEntity?>
)

/**
 * Rule-graph stylist: pure Kotlin, < 30 ms for typical wardrobes. Scores outfits 0..100 on
 * CIELAB color harmony, occasion fit, weather fit and accessory/metal rules, with warnings
 * for loud-pattern stacking, 7-day repeats, laundry items and rain-unsafe pieces.
 */
class StylistEngine(private val now: () -> Long = System::currentTimeMillis) {

    companion object {
        const val SEVEN_DAYS_MS = 7L * 24 * 60 * 60 * 1000
        private val SCORE_HARMONY = mapOf(
            "MONOCHROME" to 100, "NEUTRAL_PAIR" to 96, "ANALOGOUS" to 92,
            "COMPLEMENTARY" to 88, "CONTRAST" to 72
        )
    }

    private val lab = ColorScience

    /** Live Match Scorer: score one candidate outfit (any slots may be null). */
    fun scoreOutfit(
        top: GarmentEntity?,
        bottom: GarmentEntity?,
        footwear: GarmentEntity?,
        outerwear: GarmentEntity? = null,
        accessories: List<GarmentEntity> = emptyList(),
        context: StyleContext = StyleContext(),
        profile: UserProfileEntity? = null,
        wearLog: List<WearLogEntity> = emptyList()
    ): MatchResult {
        val pieces = listOfNotNull(top, bottom, footwear, outerwear) + accessories
        val warnings = mutableListOf<String>()
        if (pieces.isEmpty()) {
            return MatchResult(0, ScoreBreakdown(0, 0, 0, 0), listOf("Nothing selected"), "Pick a piece to start a look.", emptyMap())
        }

        // LAUNDRY exclusion
        val inLaundry = pieces.filter { it.laundryStatus == "LAUNDRY" }
        inLaundry.forEach { warnings += "${it.name} is in the laundry" }

        // --- color (0..100) ---
        var colorScore = 100
        val main = listOfNotNull(top, bottom, footwear)
        val colors = main.map { val c = lab.hexToRgb(it.primaryHex); lab.srgbToLab(c[0], c[1], c[2]) }
        var harmonyKind = "MONOCHROME"
        if (colors.size >= 2) {
            var minHarmony = 100
            for (i in colors.indices) for (j in i + 1 until colors.size) {
                val h = lab.harmony(colors[i], colors[j])
                val loudPair = h == "COMPLEMENTARY" && lab.chroma(colors[i]) > 50.0 && lab.chroma(colors[j]) > 50.0
                val s = if (loudPair) 70 else (SCORE_HARMONY[h] ?: 70)
                val kind = if (loudPair) "CONTRAST" else h
                if (s < minHarmony) { minHarmony = s; harmonyKind = kind }
            }
            colorScore = minHarmony
        }
        // loud pattern rule: max 1 loud piece unless profile boldness >= 80
        val boldness = profile?.boldness ?: 50
        val loudCount = pieces.count { it.pattern == "LOUD" }
        if (loudCount > 1 && boldness < 80) {
            colorScore = (colorScore - 18).coerceIn(0, 100)
            warnings += "More than one loud pattern — keep it to one"
        }
        if (inLaundry.isNotEmpty()) colorScore = (colorScore - 30).coerceIn(0, 100)

        // --- occasion (0..100) ---
        var occasionScore = 100
        val weakOccasion = pieces.filter { !it.matchesOccasion(context.occasion) }
        if (weakOccasion.isNotEmpty()) {
            occasionScore = (100 - weakOccasion.size * 30).coerceIn(0, 100)
            warnings += "${weakOccasion.first().name} reads off for ${context.occasion.lowercase()}"
        }

        // --- weather (0..100) ---
        var weatherScore = 100
        val rainy = context.weather == "RAIN"
        val weatherMisfits = pieces.filter {
            (it.weather != "ANY" && it.weather != context.weather) || (rainy && (!it.rainSafe || it.fabric.equals("SUEDE", true)))
        }
        if (weatherMisfits.isNotEmpty()) {
            weatherScore = (100 - weatherMisfits.size * 35).coerceIn(0, 100)
            if (rainy) warnings += "${weatherMisfits.first().name} is not rain-safe"
            else warnings += "${weatherMisfits.first().name} is wrong for ${context.weather.lowercase()} weather"
        }
        // neckline/sleeve face-shape guardrail: full sleeve + high collar in heat
        if (context.weather == "HOT" && listOfNotNull(top).any {
                it.neckline == "COLLAR" && (it.sleeve == "FULL")
            }) {
            weatherScore = (weatherScore - 15).coerceIn(0, 100)
            warnings += "Collar and full sleeves will be hot today"
        }

        // --- accessories / metal vs undertone (0..100) ---
        var accessoryScore = 100
        val undertone = profile?.undertone ?: "NEUTRAL"
        val metals = accessories.mapNotNull { it.metalFinish }
        if (metals.isNotEmpty()) {
            val good = when (undertone) {
                "WARM" -> setOf("GOLD", "ROSE")
                "COOL" -> setOf("SILVER")
                else -> setOf("GOLD", "SILVER", "ROSE")
            }
            val mismatched = metals.count { it !in good }
            if (mismatched > 0) {
                accessoryScore = (100 - mismatched * 25).coerceIn(0, 100)
                val want = if (undertone == "WARM") "gold" else if (undertone == "COOL") "silver" else "either metal"
                warnings += "A ${metals.first().lowercase()} piece fights your $undertone undertone — $want suits better"
            }
        }

        // --- 7-day no-repeat ---
        val sevenDaysAgo = now() - SEVEN_DAYS_MS
        val recentlyWorn = pieces.filter { g -> wearLog.any { it.garmentId == g.id && it.wornAt > 0L && it.wornAt >= sevenDaysAgo } }
        if (recentlyWorn.isNotEmpty()) {
            warnings += "${recentlyWorn.first().name} was worn in the last 7 days"
        }

        val total = (colorScore * 0.40 + occasionScore * 0.25 + weatherScore * 0.25 + accessoryScore * 0.10)
            .roundToInt().coerceIn(0, 100)
            .let { if (inLaundry.isNotEmpty()) minOf(it, 60) else it }
        val verdict = when {
            total >= 90 -> "effortlessly put-together"
            total >= 75 -> "quietly sharp"
            total >= 55 -> "easy and wearable"
            else -> "a base worth refining"
        }
        val harmonyWord = when (harmonyKind) {
            "MONOCHROME" -> "a clean single-tone story"
            "NEUTRAL_PAIR" -> "a calm neutral base"
            "ANALOGOUS" -> "a smooth neighbouring palette"
            "COMPLEMENTARY" -> "a confident complementary pop"
            else -> "a punchy contrast"
        }
        val rationale = "This look earns $verdict with $harmonyKind" +
            (if (warnings.isEmpty()) "." else " — ${warnings.first()}.")
        return MatchResult(
            total,
            ScoreBreakdown(colorScore, occasionScore, weatherScore, accessoryScore),
            warnings,
            rationale,
            mapOf("top" to top, "bottom" to bottom, "footwear" to footwear, "outerwear" to outerwear)
        )
    }

    /** Lock & Auto-Match: keeps locked slots, walks unlocked slots to the best score. */
    fun autoMatch(
        garmentsBySlot: Map<String, List<GarmentEntity>>,
        locked: Map<String, GarmentEntity?>,
        context: StyleContext = StyleContext(),
        profile: UserProfileEntity? = null,
        wearLog: List<WearLogEntity> = emptyList()
    ): MatchResult {
        val available = garmentsBySlot.mapValues { (_, list) ->
            list.filter { it.laundryStatus != "LAUNDRY" }
        }
        val slots = available.keys.toList()
        val picked = slots.associateWith { slot -> locked[slot] ?: available[slot]?.firstOrNull() }
        var best = evaluate(picked, context, profile, wearLog)
        var current = picked.toMutableMap()
        repeat(2) {
            for (slot in slots) {
                if (locked.containsKey(slot) && locked[slot] != null) continue
                for (candidate in available[slot].orEmpty()) {
                    val trial = current.toMutableMap(); trial[slot] = candidate
                    val trialScore = evaluate(trial, context, profile, wearLog)
                    if (trialScore.score > best.score) { best = trialScore; current = trial }
                }
            }
        }
        return best
    }

    private fun evaluate(
        picked: Map<String, GarmentEntity?>,
        context: StyleContext,
        profile: UserProfileEntity?,
        wearLog: List<WearLogEntity>
    ): MatchResult = scoreOutfit(
        top = picked["top"],
        bottom = picked["bottom"],
        footwear = picked["footwear"],
        outerwear = picked["outerwear"],
        accessories = picked.filterKeys { it !in setOf("top", "bottom", "footwear", "outerwear", "full_dress") }
            .values.filterNotNull(),
        context = context,
        profile = profile,
        wearLog = wearLog
    )

    /** Wardrobe Gap Analyzer: which lanes are empty or too thin to style with. */
    fun analyzeGaps(garments: List<GarmentEntity>): List<String> {
        val gaps = mutableListOf<String>()
        val lanes = garments.groupingBy { it.slotGroup }.eachCount()
        for (essential in listOf("top", "bottom", "footwear", "full_dress")) {
            val count = lanes[essential] ?: 0
            if (count == 0) gaps += "No $essential pieces yet"
        }
        if ((lanes["outerwear"] ?: 0) == 0) gaps += "No outerwear for cold days"
        val hasFormal = garments.any { g ->
            g.occasions.split(',').map { it.trim() }.contains("FORMAL") || g.formality >= 70
        }
        if (!hasFormal) gaps += "Nothing formal enough for dressy occasions"
        return gaps
    }

    /** Smart Trip Capsule Packer: a versatile, light capsule for a trip. */
    fun packCapsule(garments: List<GarmentEntity>, days: Int, occasion: String, weather: String): List<GarmentEntity> {
        val eligible = garments.filter { it.laundryStatus != "LAUNDRY" }
            .filter { it.weather == "ANY" || it.weather == weather }
            .sortedByDescending { if (it.occasions.contains(occasion)) 1 else 0 }
        val perLane = if (days <= 3) 2 else 3
        val lanes = listOf("full_dress", "top", "bottom", "outerwear", "footwear", "bag")
        return lanes.flatMap { lane -> eligible.filter { it.slotGroup == lane }.take(perLane) }
            .ifEmpty { eligible.take(perLane * 3) }
    }

    private fun GarmentEntity.matchesOccasion(occasion: String): Boolean =
        occasions.split(',').map { it.trim() }.filter { it.isNotEmpty() }.let { list ->
            list.isEmpty() || list.contains(occasion) || (list.size == 1 && list[0] == "CASUAL")
        }
}
