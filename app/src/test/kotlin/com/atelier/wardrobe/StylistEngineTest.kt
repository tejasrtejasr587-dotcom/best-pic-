package com.atelier.wardrobe

import com.atelier.wardrobe.data.GarmentEntity
import com.atelier.wardrobe.data.UserProfileEntity
import com.atelier.wardrobe.data.WearLogEntity
import com.atelier.wardrobe.engine.StyleContext
import com.atelier.wardrobe.engine.StylistEngine
import org.junit.Assert.*
import org.junit.Test

/** Phase 4 gate: stylist scoring, auto-match, gaps, capsule packing, performance. */
class StylistEngineTest {

    private fun g(
        id: Long, name: String, slot: String, hex: String,
        pattern: String = "SOLID", fabric: String = "COTTON",
        occasions: String = "CASUAL", weather: String = "ANY",
        rainSafe: Boolean = true, formality: Int = 50,
        metal: String? = null, neckline: String? = null, sleeve: String? = null,
        laundry: String = "CLEAN"
    ) = GarmentEntity(
        id = id, ownerEmail = "t", name = name, slotGroup = slot, subCategory = "",
        imageUri = "", primaryHex = hex, pattern = pattern, fabric = fabric,
        occasions = occasions, weather = weather, rainSafe = rainSafe,
        formality = formality, metalFinish = metal, neckline = neckline, sleeve = sleeve,
        laundryStatus = laundry
    )

    private val engine = StylistEngine(now = { 1_000_000L })

    @Test
    fun monochrome_neutrals_scores_high() {
        val result = engine.scoreOutfit(
            top = g(1, "White Shirt", "top", "#FFFFFF"),
            bottom = g(2, "Charcoal Trousers", "bottom", "#3A3A40"),
            footwear = g(3, "Black Boots", "footwear", "#1C1C22"),
            context = StyleContext(occasion = "WORK", weather = "MILD")
        )
        assertTrue("score=${result.score}", result.score >= 75)
        assertTrue(result.warnings.isEmpty())
        assertTrue(result.rationale.isNotBlank())
    }

    @Test
    fun complementary_pop_scores_above_contrast() {
        val base = StyleContext("CASUAL", "MILD")
        val comp = engine.scoreOutfit(
            g(1, "Navy Tee", "top", "#26324F"), g(2, "Rust Chinos", "bottom", "#B3592B"),
            g(3, "Shoes", "footwear", "#1C1C22"), context = base
        )
        val clash = engine.scoreOutfit(
            g(1, "Green Tee", "top", "#2E7D32"), g(2, "Magenta Skirt", "bottom", "#C2185B"),
            g(3, "Shoes", "footwear", "#1C1C22"), context = base
        )
        assertTrue(comp.score > clash.score)
    }

    @Test
    fun loud_patterns_capped_unless_bold() {
        val meek = UserProfileEntity(name = "t", email = "t", passwordSaltB64 = "", passwordHashB64 = "",
            profileType = "F", undertone = "WARM", boldness = 30)
        val bold = meek.copy(boldness = 90)
        val outfit = { profile: UserProfileEntity ->
            engine.scoreOutfit(
                g(1, "Loud Shirt", "top", "#204080", pattern = "LOUD"),
                g(2, "Loud Skirt", "bottom", "#804020", pattern = "LOUD"),
                g(3, "Shoes", "footwear", "#1C1C22"),
                profile = profile
            )
        }
        assertTrue(outfit(meek).score < outfit(bold).score)
        assertTrue(outfit(meek).warnings.any { it.contains("loud pattern", ignoreCase = true) })
    }

    @Test
    fun warm_undertone_penalized_silver() {
        val warm = UserProfileEntity(name = "t", email = "t", passwordSaltB64 = "", passwordHashB64 = "",
            profileType = "F", undertone = "WARM")
        val silver = engine.scoreOutfit(
            g(1, "Top", "top", "#FFFFFF"), g(2, "Bottom", "bottom", "#3A3A40"), g(3, "Shoes", "footwear", "#1C1C22"),
            accessories = listOf(g(9, "Silver Hoops", "earrings", "#C9CDD4", metal = "SILVER")),
            profile = warm
        )
        val gold = engine.scoreOutfit(
            g(1, "Top", "top", "#FFFFFF"), g(2, "Bottom", "bottom", "#3A3A40"), g(3, "Shoes", "footwear", "#1C1C22"),
            accessories = listOf(g(9, "Gold Jhumkas", "earrings", "#D4AF37", metal = "GOLD")),
            profile = warm
        )
        assertTrue(gold.score > silver.score)
        assertTrue(silver.warnings.any { it.contains("undertone") })
    }

    @Test
    fun rainy_suede_penalized() {
        val rain = StyleContext("CASUAL", "RAIN")
        val suede = engine.scoreOutfit(
            g(1, "Top", "top", "#FFF"), g(2, "Bottom", "bottom", "#3A3A40"),
            g(3, "Suede Boots", "footwear", "#6E4B34", fabric = "SUEDE", rainSafe = false),
            context = rain
        )
        val safe = engine.scoreOutfit(
            g(1, "Top", "top", "#FFF"), g(2, "Bottom", "bottom", "#3A3A40"),
            g(4, "Sneakers", "footwear", "#F4F4F6", fabric = "SYNTHETIC", rainSafe = true),
            context = rain
        )
        assertTrue(safe.score > suede.score)
        assertTrue(suede.warnings.any { it.contains("rain", ignoreCase = true) })
    }

    @Test
    fun laundry_excluded_and_flagged() {
        val laundryTop = g(1, "Shirt in wash", "top", "#FFFFFF", laundry = "LAUNDRY")
        val result = engine.scoreOutfit(
            top = laundryTop, bottom = g(2, "Trousers", "bottom", "#3A3A40"),
            footwear = g(3, "Shoes", "footwear", "#1C1C22")
        )
        assertTrue(result.warnings.any { it.contains("laundry") })
        assertTrue(result.score < 75)
    }

    @Test
    fun seven_day_no_repeat_warns() {
        val shirt = g(1, "Shirt", "top", "#FFFFFF")
        val log = listOf(WearLogEntity(ownerEmail = "t", garmentId = 1, wornAt = StylistEngine.SEVEN_DAYS_MS + 900_000L))
        // engine now()=1_000_000; wornAt within last 7 days -> warns
        val result = engine.scoreOutfit(
            top = shirt, bottom = g(2, "Trousers", "bottom", "#3A3A40"),
            footwear = g(3, "Shoes", "footwear", "#1C1C22"), wearLog = log
        )
        assertTrue(result.warnings.any { it.contains("last 7 days") })
        val oldLog = listOf(WearLogEntity(ownerEmail = "t", garmentId = 1, wornAt = 0L))
        val clean = engine.scoreOutfit(
            top = shirt, bottom = g(2, "Trousers", "bottom", "#3A3A40"),
            footwear = g(3, "Shoes", "footwear", "#1C1C22"), wearLog = oldLog
        )
        assertFalse(clean.warnings.any { it.contains("last 7 days") })
    }

    @Test
    fun occasion_mismatch_warns() {
        val result = engine.scoreOutfit(
            g(1, "Beach Shorts", "top", "#FFF", occasions = "SPORT,CASUAL"),
            g(2, "Trousers", "bottom", "#3A3A40", occasions = "FORMAL"),
            g(3, "Shoes", "footwear", "#1C1C22"),
            context = StyleContext("FORMAL", "MILD")
        )
        assertTrue(result.warnings.any { it.contains("off for formal", ignoreCase = true) })
    }

    @Test
    fun auto_match_fills_unlocked_slots() {
        val wardrobe = mapOf(
            "top" to listOf(g(1, "Tee", "top", "#FFFFFF"), g(2, "Polo", "top", "#204080")),
            "bottom" to listOf(g(3, "Jeans", "bottom", "#2A3550"), g(4, "Trousers", "bottom", "#3A3A40")),
            "footwear" to listOf(g(5, "Sneakers", "footwear", "#F4F4F6"), g(6, "Boots", "footwear", "#1C1C22"))
        )
        val result = engine.autoMatch(
            wardrobe, locked = mapOf("top" to wardrobe["top"]!!.first()),
            context = StyleContext("WORK", "MILD")
        )
        assertEquals(1L, result.picked["top"]!!.id)
        assertNotNull(result.picked["bottom"])
        assertNotNull(result.picked["footwear"])
        assertTrue(result.score in 1..100)
    }

    @Test
    fun gap_analyzer_flags_missing_essentials() {
        val gaps = engine.analyzeGaps(emptyList())
        assertTrue(gaps.any { it.contains("top") })
        assertTrue(gaps.any { it.contains("outerwear") })
        val full = listOf(
            g(1, "T", "top", "#FFF"), g(2, "B", "bottom", "#333"), g(3, "S", "footwear", "#111"),
            g(4, "D", "full_dress", "#C0603A", occasions = "FORMAL"), g(5, "O", "outerwear", "#26324F", occasions = "FORMAL")
        )
        assertTrue(engine.analyzeGaps(full).isEmpty())
    }

    @Test
    fun capsule_packer_fills_lanes() {
        val wardrobe = listOf(
            g(1, "Dress", "full_dress", "#C0603A"),
            g(2, "Tee", "top", "#FFF"), g(3, "Polo", "top", "#204080"), g(4, "Shirt", "top", "#DCE4EF"),
            g(5, "Jeans", "bottom", "#2A3550"), g(6, "Chinos", "bottom", "#B7AF9F"),
            g(7, "Sneakers", "footwear", "#F4F4F6"), g(8, "Boots", "footwear", "#1C1C22"),
            g(9, "Jacket", "outerwear", "#26324F"),
            g(10, "Tote", "bag", "#9C7B52")
        )
        val capsule = engine.packCapsule(wardrobe, days = 4, occasion = "CASUAL", weather = "MILD")
        assertTrue(capsule.size >= 8)
        assertTrue(capsule.none { it.laundryStatus == "LAUNDRY" })
    }

    @Test
    fun scoring_under_30ms_for_typical_wardrobe() {
        val wardrobe = (1..40).map { g(it.toLong(), "Top $it", "top", "#2040${(it % 90 + 10).toString(16)}") } +
            (51..90L).map { g(it, "Bottom", "bottom", "#2A3550") } +
            (91..100L).map { g(it, "Shoes", "footwear", "#1C1C22") }
        val bySlot = wardrobe.groupBy { it.slotGroup }
        val start = System.nanoTime()
        repeat(10) { engine.autoMatch(bySlot, locked = emptyMap()) }
        val perCallMs = (System.nanoTime() - start) / 1_000_000.0 / 10
        assertTrue("autoMatch took ${perCallMs}ms", perCallMs < 30.0)
    }
}
