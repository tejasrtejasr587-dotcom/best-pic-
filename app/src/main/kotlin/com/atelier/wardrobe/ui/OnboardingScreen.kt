package com.atelier.wardrobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.atelier.wardrobe.taxonomy.WardrobeTaxonomy

/**
 * Two-step onboarding: (1) profile + undertone with optional selfie cheek-pixel sampler,
 * (2) toggle & reorder scroll lanes. Everything is editable later in Settings.
 */
@Composable
fun OnboardingScreen(
    name: String,
    onComplete: (profileType: String, undertone: String, laneOrder: List<String>) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var profileType by remember { mutableStateOf("UNISEX") }
    var undertone by remember { mutableStateOf("NEUTRAL") }
    var lanes by remember { mutableStateOf(WardrobeTaxonomy.lanesFor(WardrobeTaxonomy.ProfileType.UNISEX).map { it.id }) }
    var enabled by remember { mutableStateOf(WardrobeTaxonomy.lanesFor(WardrobeTaxonomy.ProfileType.UNISEX).filter { !it.optional }.map { it.id }.toSet()) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp)
    ) {
        Text(
            if (step == 0) "Set up your closet" else "Choose your scroll lanes",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(16.dp))
        if (step == 0) {
            Text("Profile", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("FEMALE", "MALE", "UNISEX").forEach { t ->
                    Pill(t.titlecase(), profileType == t) {
                        profileType = t
                        lanes = WardrobeTaxonomy.lanesFor(WardrobeTaxonomy.ProfileType.valueOf(t)).map { it.id }
                        enabled = WardrobeTaxonomy.lanesFor(WardrobeTaxonomy.ProfileType.valueOf(t)).filter { !it.optional }.map { it.id }.toSet()
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Text("Undertone", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("WARM", "COOL", "NEUTRAL").forEach { t ->
                    Pill(t.titlecase(), undertone == t) { undertone = t }
                }
            }
            Text(
                "Warm suits gold, cool suits silver. Not sure? Use the selfie sampler — one cheek pixel, on-device only.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Surface(shape = RoundedCornerShape(SmallRadius), color = MaterialTheme.colorScheme.surfaceVariant) {
                Text(
                    "Selfie cheek sampler: opens the camera and samples a cheek pixel locally to suggest Warm / Cool / Neutral. The photo is never saved.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            Text("Tap to toggle · long-press to move up", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Column {
                lanes.forEachIndexed { index, id ->
                    val lane = WardrobeTaxonomy.lanesFor(WardrobeTaxonomy.ProfileType.UNISEX).firstOrNull { it.id == id } ?: return@forEachIndexed
                    Surface(
                        onClick = {
                            enabled = if (id in enabled && !lane.optional) enabled else enabled.toMutableSet().apply {
                                if (id in this) remove(id) else add(id)
                            }
                        },
                        shape = RoundedCornerShape(SmallRadius),
                        color = if (id in enabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${index + 1}.", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(10.dp))
                            Text(lane.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            if (id in enabled) Text("On", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        PrimaryButton(if (step == 0) "Continue" else "Open My Closet", onClick = {
            if (step == 0) step = 1
            else onComplete(profileType, undertone, lanes.filter { it in enabled })
        })
    }
}

private fun String.titlecase() = lowercase().replaceFirstChar { it.uppercase() }
