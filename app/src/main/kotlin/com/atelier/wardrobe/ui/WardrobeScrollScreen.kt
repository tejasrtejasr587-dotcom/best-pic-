package com.atelier.wardrobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.atelier.wardrobe.data.GarmentEntity
import com.atelier.wardrobe.taxonomy.WardrobeTaxonomy
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

data class LaneSelection(val picks: Map<String, Long?> = emptyMap(), val locks: Map<String, Boolean> = emptyMap())

/**
 * Core screen: stacked Cover-Flow HorizontalPager lanes ("Mix & Match" mode) with symmetric
 * padding so first/last items snap dead-center, graphicsLayer scaling (1.06 center / 0.84
 * neighbours), a center alignment guide, haptic tick on settle, None tile for optional lanes,
 * and per-lane headers with color dot, tabular counter, lock toggle and edit pencil.
 */
@Composable
fun WardrobeScrollScreen(
    garments: List<GarmentEntity>,
    lanes: List<WardrobeTaxonomy.Lane>,
    mode: String,                              // MIX_MATCH | SWIPE_DECK
    onModeChange: (String) -> Unit,
    selection: LaneSelection,
    onSelectionChange: (LaneSelection) -> Unit,
    contextChips: StyleContextChips,
    onContextChange: (StyleContextChips) -> Unit,
    onOpenEdit: (GarmentEntity) -> Unit,
    onOpenDeck: () -> Unit,
    profile: com.atelier.wardrobe.data.UserProfileEntity? = null,
    wearLog: List<com.atelier.wardrobe.data.WearLogEntity> = emptyList(),
    dockBar: @Composable () -> Unit
) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        FrostedTopBar(
            title = "ATELIER",
            subtitle = null,
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Mix & Match", mode == "MIX_MATCH") { onModeChange("MIX_MATCH") }
                    Pill("Swipe Deck", mode == "SWIPE_DECK") { onModeChange("SWIPE_DECK"); onOpenDeck() }
                }
            }
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Pill("Separates", contextChips.onePiece == false) { onContextChange(contextChips.copy(onePiece = false)) }
            Pill("One-Piece / Dress", contextChips.onePiece) { onContextChange(contextChips.copy(onePiece = true)) }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("WORK", "CASUAL", "FORMAL", "PARTY", "SPORT").forEach { o ->
                val on = contextChips.occasion == o
                Pill(o.titlecase(), on) { onContextChange(contextChips.copy(occasion = o)) }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("HOT", "MILD", "COLD", "RAIN").forEach { w ->
                Pill(w.titlecase(), contextChips.weather == w) { onContextChange(contextChips.copy(weather = w)) }
            }
        }

        if (mode == "SWIPE_DECK") {
            SwipeDeckOverlay(
                garments = garments, lanes = lanes, selection = selection, contextChips = contextChips,
                onBackToMix = { onModeChange("MIX_MATCH") },
                onOpenEdit = onOpenEdit,
                profile = profile,
                wearLog = wearLog
            )
        } else {
            Box(Modifier.weight(1f)) {
                // Center vertical alignment guide behind lanes
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                )
                Column(
                    Modifier.fillMaxSize().verticalScrollIfTooTall(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    lanes.forEach { lane ->
                        LaneRow(
                            lane = lane,
                            garments = garments.filter { it.slotGroup == lane.id },
                            selectedId = selection.picks[lane.id],
                            locked = selection.locks[lane.id] ?: false,
                            onPick = { id -> onSelectionChange(selection.copy(picks = selection.picks + (lane.id to id))) },
                            onToggleLock = { onSelectionChange(selection.copy(locks = selection.locks + (lane.id to !(selection.locks[lane.id] ?: false)))) },
                            onEdit = { g -> onOpenEdit(g) }
                        )
                    }
                }
            }
        }
        dockBar()
    }
}

/** One cover-flow lane. */
@Composable
fun LaneRow(
    lane: WardrobeTaxonomy.Lane,
    garments: List<GarmentEntity>,
    selectedId: Long?,
    locked: Boolean,
    onPick: (Long?) -> Unit,
    onToggleLock: () -> Unit,
    onEdit: (GarmentEntity) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    // Index 0 is the None/Skip tile for optional lanes (and empty lanes).
    val tiles: List<GarmentEntity?> = remember(garments, lane) {
        (if (lane.optional || garments.isEmpty()) listOf<GarmentEntity?>(null) else emptyList()) + garments
    }
    val pagerState = rememberPagerState(pageCount = { tiles.size })
    val scope = rememberCoroutineScope()

    // Auto-Match / deck changes move selectedId; glide the pager to the newly picked tile.
    LaunchedEffect(selectedId, tiles) {
        val target = tiles.indexOfFirst { it?.id == selectedId }
        if (target >= 0 && target != pagerState.currentPage) pagerState.animateScrollToPage(target)
    }

    Column {
        // Header: color dot + name, tabular counter, lock, edit
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val dotHex = garments.firstOrNull()?.primaryHex ?: "#8A8A93"
            ColorDot(dotHex)
            Spacer(Modifier.width(8.dp))
            Text(lane.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                "${(selectedId?.let { id -> garments.indexOfFirst { it.id == id } })?.let { if (it >= 0) it + 1 else 0 } ?: 0}/${garments.size}",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontSize = 13.sp
            )
            Spacer(Modifier.width(8.dp))
            Surface(onClick = onToggleLock, shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                Text(
                    if (locked) "🔒" else "🔓",
                    modifier = Modifier.padding(6.dp),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Surface(
                onClick = { selectedId?.let { id -> garments.firstOrNull { it.id == id }?.let(onEdit) } },
                shape = CircleShape, color = MaterialTheme.colorScheme.surface
            ) { Text("✏️", modifier = Modifier.padding(6.dp), style = MaterialTheme.typography.labelMedium) }
        }

        // Symmetric horizontal padding: first/last items can snap dead-center.
        val symmetric = 390.dp / 2 - 96.dp
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = symmetric),
            pageSpacing = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val item = tiles[page]
            val center = page == pagerState.currentPage
            val distance = (pagerState.currentPage - page).toFloat().absoluteValue
            val scale = if (center) 1.06f else 0.84f
            val alpha = if (center) 1f else 0.40f
            LaunchedEffect(pagerState.currentPage) {
                if (pagerState.currentPage == page) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPick(item?.id)
                }
            }
            Surface(
                onClick = { scope.launch { pagerState.animateScrollToPage(page) } },
                shape = RoundedCornerShape(LargeRadius),
                color = if (item == null) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (center) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .size(192.dp)
                    .graphicsLayer {
                        scaleX = scale; scaleY = scale; this.alpha = alpha
                    }
            ) {
                if (item == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("None", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    AsyncImage(
                        model = item.cutoutUri ?: item.imageUri,
                        contentDescription = item.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(10.dp)
                    )
                }
            }
        }
    }
}

/** Swipe deck overlay: AI-ranked complete outfit cards with fine-tune crossover. */
@Composable
fun SwipeDeckOverlay(
    garments: List<GarmentEntity>,
    lanes: List<WardrobeTaxonomy.Lane>,
    selection: LaneSelection,
    contextChips: StyleContextChips,
    onBackToMix: () -> Unit,
    onOpenEdit: (GarmentEntity) -> Unit,
    profile: com.atelier.wardrobe.data.UserProfileEntity? = null,
    wearLog: List<com.atelier.wardrobe.data.WearLogEntity> = emptyList(),
    engine: com.atelier.wardrobe.engine.StylistEngine = remember { com.atelier.wardrobe.engine.StylistEngine() }
) {
    val styleContext = StyleContextChips.toStyleContext(contextChips)
    // Cost of scoring every candidate once per garment/context/profile change; the list is small.
    val ranked = remember(garments, contextChips, profile, wearLog) {
        val tops = garments.filter { it.slotGroup == "top" }
        val bottoms = garments.filter { it.slotGroup == "bottom" }
        val shoes = garments.filter { it.slotGroup == "footwear" }
        val dresses = garments.filter { it.slotGroup == "full_dress" }
        val combos = mutableListOf<Triple<GarmentEntity?, GarmentEntity?, GarmentEntity?>>()
        if (contextChips.onePiece) dresses.forEach { d -> shoes.firstOrNull()?.let { combos += Triple(d, null, it) } }
        else tops.take(6).forEach { t -> bottoms.take(6).forEach { b -> shoes.firstOrNull()?.let { s -> combos += Triple(t, b, s) } } }
        combos.map { c ->
            c to engine.scoreOutfit(
                top = c.first, bottom = c.second, footwear = c.third,
                context = styleContext, profile = profile, wearLog = wearLog
            )
        }.sortedByDescending { it.second.score }
    }
    var deckIndex by remember(ranked) { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Swipe Deck", style = MaterialTheme.typography.headlineSmall)
        if (ranked.isEmpty()) {
            EmptyHint("Add a few pieces and the deck fills with ranked looks.", "Back to Mix & Match", onBackToMix)
            return@Column
        }
        val (outfit, result) = ranked[deckIndex % ranked.size]
        Text("Look ${(deckIndex % ranked.size) + 1} of ${ranked.size} · ranked by score", style = MaterialTheme.typography.labelMedium)
        Surface(shape = RoundedCornerShape(LargeRadius), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Column(Modifier.padding(20.dp)) {
                Text("Match ${result.score}", style = MaterialTheme.typography.displaySmall)
                Text(result.rationale, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOfNotNull(outfit.first, outfit.second, outfit.third).forEach { g ->
                        Surface(onClick = { onOpenEdit(g) }, shape = RoundedCornerShape(SmallRadius), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Text(g.name, Modifier.padding(10.dp), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton("Next look", {
                deckIndex = (deckIndex + 1) % ranked.size
            }, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.secondary)
            PrimaryButton("Fine-Tune by Scrolling", {
                onBackToMix()
            }, modifier = Modifier.weight(1f))
        }
    }
}

data class StyleContextChips(
    val onePiece: Boolean = false,
    val occasion: String = "CASUAL",
    val weather: String = "MILD"
) {
    companion object {
        fun toStyleContext(c: StyleContextChips) = com.atelier.wardrobe.engine.StyleContext(
            occasion = c.occasion, weather = c.weather, onePiece = c.onePiece
        )
    }
}

private fun String.titlecase() = lowercase().replaceFirstChar { it.uppercase() }

@Composable
private fun Modifier.verticalScrollIfTooTall(): Modifier {
    val s = androidx.compose.foundation.rememberScrollState()
    return this.then(Modifier.verticalScroll(s))
}
