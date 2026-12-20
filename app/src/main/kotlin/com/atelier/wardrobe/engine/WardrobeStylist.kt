package com.atelier.wardrobe.engine

import com.atelier.wardrobe.data.GarmentEntity
import com.atelier.wardrobe.data.UserProfileEntity
import com.atelier.wardrobe.data.WearLogEntity

/** Lane picks produced by Auto-Match, keyed by lane id, plus the score of the winning look. */
data class AutoMatchOutcome(val picks: Map<String, Long?>, val match: MatchResult)

/**
 * Pure glue between lane picks and [StylistEngine]. `full_dress` is scored as the top piece
 * when the context is one-piece; accessories are every picked lane outside the core slots.
 */
object WardrobeStylist {
    private val CORE_SLOTS = setOf("top", "bottom", "footwear", "outerwear", "full_dress")

    fun matchFromPicked(
        chosen: List<GarmentEntity>,
        engine: StylistEngine,
        context: StyleContext,
        profile: UserProfileEntity? = null,
        wearLog: List<WearLogEntity> = emptyList()
    ): MatchResult? {
        if (chosen.isEmpty()) return null
        val bySlot = chosen.associateBy { it.slotGroup }
        val dress = if (context.onePiece) bySlot["full_dress"] else null
        val accessories = chosen.filter { it.slotGroup !in CORE_SLOTS }
        return engine.scoreOutfit(
            top = dress ?: if (context.onePiece) null else bySlot["top"],
            bottom = if (context.onePiece) null else bySlot["bottom"],
            footwear = bySlot["footwear"],
            outerwear = bySlot["outerwear"],
            accessories = accessories,
            context = context,
            profile = profile,
            wearLog = wearLog
        )
    }

    fun matchFromPicks(
        picks: Map<String, Long?>,
        garments: List<GarmentEntity>,
        engine: StylistEngine,
        context: StyleContext,
        profile: UserProfileEntity? = null,
        wearLog: List<WearLogEntity> = emptyList()
    ): MatchResult? {
        val byId = garments.associateBy { it.id }
        val chosen = picks.values.filterNotNull().mapNotNull { byId[it] }
        return matchFromPicked(chosen, engine, context, profile, wearLog)
    }

    /**
     * Lock & Auto-Match: locked lanes (including a locked None) stay exactly as picked; every
     * other active lane is scanned for the piece with the highest outfit score. Inactive core
     * lanes (top/bottom when one-piece, full_dress when separates) are cleared to null.
     */
    fun autoMatch(
        picks: Map<String, Long?>,
        locks: Map<String, Boolean>,
        garments: List<GarmentEntity>,
        engine: StylistEngine,
        context: StyleContext,
        profile: UserProfileEntity? = null,
        wearLog: List<WearLogEntity> = emptyList()
    ): AutoMatchOutcome? {
        val available = garments.groupBy { it.slotGroup }
        val core = if (context.onePiece) listOf("full_dress", "footwear", "outerwear")
        else listOf("top", "bottom", "footwear", "outerwear")
        val optional = available.keys.filter { it !in CORE_SLOTS }.sorted()
        val slots = (core + optional).filter { available[it]?.isNotEmpty() == true }
        if (slots.isEmpty()) return null
        val lockedSlots = locks.filterValues { it }.keys

        fun garmentOf(slot: String, id: Long?): GarmentEntity? =
            id?.let { pickedId -> available[slot]?.firstOrNull { it.id == pickedId } }

        var current = slots.associateWith { slot ->
            if (slot in lockedSlots) garmentOf(slot, picks[slot])
            else available[slot].orEmpty().firstOrNull { it.laundryStatus != "LAUNDRY" }
                ?: available[slot].orEmpty().firstOrNull()
        }.toMutableMap()

        fun scoreOf(map: Map<String, GarmentEntity?>): Int =
            matchFromPicked(map.values.filterNotNull(), engine, context, profile, wearLog)?.score ?: 0

        var best = scoreOf(current)
        repeat(2) {
            for (slot in slots) {
                if (slot in lockedSlots) continue
                for (candidate in available[slot].orEmpty().filter { it.laundryStatus != "LAUNDRY" }) {
                    val trial = current.toMutableMap()
                    trial[slot] = candidate
                    val score = scoreOf(trial)
                    if (score > best) {
                        best = score
                        current = trial
                    }
                }
            }
        }

        val newPicks = picks.toMutableMap()
        for (slot in slots) newPicks[slot] = current[slot]?.id
        if (context.onePiece) {
            newPicks["top"] = null
            newPicks["bottom"] = null
        } else {
            newPicks["full_dress"] = null
        }
        val match = matchFromPicked(current.values.filterNotNull(), engine, context, profile, wearLog) ?: return null
        return AutoMatchOutcome(newPicks, match)
    }
}
