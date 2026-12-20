package com.atelier.wardrobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.atelier.wardrobe.ai.AdapterConfig
import com.atelier.wardrobe.data.UserProfileEntity
import com.atelier.wardrobe.taxonomy.WardrobeTaxonomy

/**
 * Settings: Light / Dark / System theme, edit profile & lanes, AI engine tier selector
 * with the external-AI consent gate.
 */
@Composable
fun SettingsScreen(
    profile: UserProfileEntity?,
    theme: String,
    onThemeChange: (String) -> Unit,
    adapterConfig: AdapterConfig,
    onAdapterConfigChange: (AdapterConfig) -> Unit,
    onEditOnboarding: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))

        Text("Theme", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("LIGHT", "DARK", "SYSTEM").forEach { t ->
                Pill(t.titlecase(), theme == t) { onThemeChange(t) }
            }
        }
        Spacer(Modifier.height(16.dp))

        Text("Profile & lanes", style = MaterialTheme.typography.titleMedium)
        Text(
            profile?.let { "${it.name} · ${it.profileType} · ${it.undertone} undertone" } ?: "Not signed in",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Edit profile & lanes", onEditOnboarding)
        Spacer(Modifier.height(16.dp))

        Text("AI engine tier", style = MaterialTheme.typography.titleMedium)
        Text(
            "Tier 1 runs fully offline and is always on. Tiers 2-3 need your consent and your own key or model file; they fail cleanly when unavailable.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Surface(shape = RoundedCornerShape(SmallRadius), color = MaterialTheme.colorScheme.surfaceVariant) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("External AI consent " + if (adapterConfig.externalAiConsent) "on" else "off", adapterConfig.externalAiConsent) {
                    onAdapterConfigChange(adapterConfig.copy(externalAiConsent = !adapterConfig.externalAiConsent))
                }
                if (adapterConfig.externalAiConsent) {
                    OutlinedTextField(
                        value = adapterConfig.apiKey ?: "",
                        onValueChange = { onAdapterConfigChange(adapterConfig.copy(apiKey = it)) },
                        label = { Text("API key (stays on device)") }
                    )
                    OutlinedTextField(
                        value = adapterConfig.baseUrl ?: "",
                        onValueChange = { onAdapterConfigChange(adapterConfig.copy(baseUrl = it)) },
                        label = { Text("FASHN base URL") }
                    )
                    OutlinedTextField(
                        value = adapterConfig.modelPath ?: "",
                        onValueChange = { onAdapterConfigChange(adapterConfig.copy(modelPath = it)) },
                        label = { Text("ONNX model file (filesDir/models/…)") }
                    )
                }
                Text("Tier 2: ONNX cutout · Tier 3: NVIDIA NIM tagging, FASHN VTON 1.5",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Sign out", onSignOut, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(24.dp))
    }
}

private fun String.titlecase() = lowercase().replaceFirstChar { it.uppercase() }
