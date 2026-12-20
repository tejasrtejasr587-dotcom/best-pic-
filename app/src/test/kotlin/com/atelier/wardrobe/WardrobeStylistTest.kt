package com.atelier.wardrobe

import com.atelier.wardrobe.data.GarmentEntity
import com.atelier.wardrobe.engine.StyleContext
import com.atelier.wardrobe.engine.StylistEngine
import com.atelier.wardrobe.engine.WardrobeStylist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WardrobeStylistTest {
    private val engine = StylistEngine(now = { 1_700_000_000_000L })
    private val separates = StyleContext(occasion = "CASUAL", weather = "MILD", onePiece = false)
    private val onePiece = separates.copy(onePiece = true)

    private fun g(
        id: Long,
        slot: String,
        hex: String = "#1A2B4C",
        occasions: String = "CASUAL,WORK",
        laundry: String = "CLEAN",
        formality: Int = 55
    ) = GarmentEntity(
        id = id, ownerEmail = "u@test.local", name = "$slot-$id", slotGroup = slot,
        subCategory = slot, imageUri = "", primaryHex = hex, occasions = occasions,
        laundryStatus = laundry, formality = formality
    )

    @Test fun matchFromPicks_is_null_when_nothing_is_picked() {
        assertNull(WardrobeStylist.matchFromPicks(mapOf("top" to null), emptyList(), engine, separates))
        assertNull(WardrobeStylist.matchFromPicks(emptyMap(), listOf(g(1, "top")), engine, separates))
    }

    @Test fun separates_mode_ignores_a_stale_dress_pick() {
        val top = g(1, "top"); val bottom = g(2, "bottom"); val dress = g(3, "full_dress")
        val picks = mapOf("top" to 1L, "bottom" to 2L, "full_dress" to 3L)
        val result = WardrobeStylist.matchFromPicks(picks, listOf(top, bottom, dress), engine, separates)
        assertNotNull(result)
        assertEquals(1L, result!!.picked["top"]?.id)
        assertEquals(2L, result.picked["bottom"]?.id)
        assertEquals(
            engine.scoreOutfit(top = top, bottom = bottom, footwear = null, context = separates),
            result
        )
    }

    @Test fun one_piece_mode_scores_the_dress_as_top_and_ignores_top_bottom() {
        val top = g(1, "top"); val bottom = g(2, "bottom"); val dress = g(3, "full_dress"); val shoes = g(4, "footwear")
        val picks = mapOf("full_dress" to 3L, "top" to 1L, "bottom" to 2L, "footwear" to 4L)
        val result = WardrobeStylist.matchFromPicks(picks, listOf(top, bottom, dress, shoes), engine, onePiece)
        assertNotNull(result)
        assertEquals(3L, result!!.picked["top"]?.id)
        assertNull(result.picked["bottom"])
        assertEquals(4L, result.picked["footwear"]?.id)
        assertEquals(
            engine.scoreOutfit(top = dress, bottom = null, footwear = shoes, context = onePiece),
            result
        )
    }

    @Test fun accessory_lane_picks_are_scored_as_accessories() {
        val top = g(1, "top"); val bottom = g(2, "bottom"); val shoes = g(4, "footwear")
        val watch = g(5, "wristwear", hex = "#D4AF37").copy(metalFinish = "GOLD")
        val picks = mapOf("top" to 1L, "bottom" to 2L, "footwear" to 4L, "wristwear" to 5L)
        val result = WardrobeStylist.matchFromPicks(picks, listOf(top, bottom, shoes, watch), engine, separates)
        assertEquals(
            engine.scoreOutfit(top = top, bottom = bottom, footwear = shoes, accessories = listOf(watch), context = separates),
            result
        )
    }

    @Test fun autoMatch_keeps_locked_lanes_and_clears_inactive_core_slots() {
        val top1 = g(1, "top", hex = "#B22222"); val top2 = g(2, "top", hex = "#1A2B4C")
        val bottom = g(3, "bottom", hex = "#222222"); val shoes = g(4, "footwear", hex = "#FFFFFF")
        val dress = g(5, "full_dress", hex = "#336699"); val earrings = g(6, "earrings", hex = "#D4AF37")
        val garments = listOf(top1, top2, bottom, shoes, dress, earrings)
        val outcome = WardrobeStylist.autoMatch(
            picks = mapOf("top" to 2L, "full_dress" to 5L),
            locks = mapOf("top" to true),
            garments = garments, engine = engine, context = separates
        )
        assertNotNull(outcome)
        assertEquals(2L, outcome!!.picks["top"])
        assertNull(outcome.picks["full_dress"])
        assertEquals(3L, outcome.picks["bottom"])
        assertEquals(4L, outcome.picks["footwear"])
        assertEquals(6L, outcome.picks["earrings"])
        assertEquals(2L, outcome.match.picked["top"]?.id)
    }

    @Test fun autoMatch_in_one_piece_mode_picks_dress_and_clears_top_bottom() {
        val top = g(1, "top"); val bottom = g(2, "bottom"); val dress = g(5, "full_dress"); val shoes = g(4, "footwear")
        val outcome = WardrobeStylist.autoMatch(
            picks = mapOf("top" to 1L, "bottom" to 2L),
            locks = emptyMap(),
            garments = listOf(top, bottom, dress, shoes), engine = engine, context = onePiece
        )
        assertNotNull(outcome)
        assertEquals(5L, outcome!!.picks["full_dress"])
        assertNull(outcome.picks["top"])
        assertNull(outcome.picks["bottom"])
        assertEquals(4L, outcome.picks["footwear"])
        assertEquals(5L, outcome.match.picked["top"]?.id)
    }

    @Test fun autoMatch_skips_laundry_when_a_clean_piece_exists() {
        val dirty = g(1, "top", laundry = "LAUNDRY"); val clean = g(2, "top", hex = "#B22222")
        val outcome = WardrobeStylist.autoMatch(
            picks = emptyMap(), locks = emptyMap(),
            garments = listOf(dirty, clean), engine = engine, context = separates
        )
        assertEquals(2L, outcome!!.picks["top"])
    }

    @Test fun autoMatch_returns_null_for_an_empty_wardrobe() {
        assertNull(WardrobeStylist.autoMatch(emptyMap(), emptyMap(), emptyList(), engine, separates))
    }

    @Test fun autoMatch_result_never_selects_an_item_outside_the_active_core_mode() {
        val top = g(1, "top"); val dress = g(5, "full_dress"); val shoes = g(4, "footwear")
        val outcome = WardrobeStylist.autoMatch(
            picks = emptyMap(), locks = emptyMap(),
            garments = listOf(top, dress, shoes), engine = engine, context = separates
        )
        assertNotNull(outcome)
        assertTrue(outcome!!.picks["full_dress"] == null)
        assertFalse(outcome.picks.values.any { it == 5L })
    }
}
