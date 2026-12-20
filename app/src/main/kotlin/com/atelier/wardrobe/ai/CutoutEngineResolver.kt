package com.atelier.wardrobe.ai

import java.io.File

/**
 * Picks the cutout engine for the current Settings [AdapterConfig]. Tier 1 offline
 * [MlKitCutoutEngine] is the default; Tier 2 [OnnxCutoutEngine] is chosen only when external
 * AI consent is on and the configured model file exists and is non-empty.
 */
object CutoutEngineResolver {
    fun resolve(config: AdapterConfig, modelsDir: File): CutoutEngine {
        val path = config.modelPath?.trim().orEmpty()
        if (config.externalAiConsent && path.isNotEmpty()) {
            val model = File(modelsDir, path.removePrefix("filesDir/models/").trimStart('/'))
            if (model.isFile && model.length() > 0L) {
                return OnnxCutoutEngine(config = { config }, modelsDir = { modelsDir })
            }
        }
        return MlKitCutoutEngine()
    }
}
