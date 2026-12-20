package com.atelier.wardrobe

import com.atelier.wardrobe.ai.AdapterConfig
import com.atelier.wardrobe.ai.CutoutEngineResolver
import com.atelier.wardrobe.ai.MlKitCutoutEngine
import com.atelier.wardrobe.ai.OnnxCutoutEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CutoutEngineResolverTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun default_config_resolves_to_offline_tier1() {
        val engine = CutoutEngineResolver.resolve(AdapterConfig(), tmp.root)
        assertEquals(1, engine.tier)
        assertTrue(engine is MlKitCutoutEngine)
    }

    @Test fun model_path_without_consent_stays_on_tier1() {
        File(tmp.root, "cutout.onnx").writeBytes(byteArrayOf(1, 2, 3))
        val engine = CutoutEngineResolver.resolve(AdapterConfig(externalAiConsent = false, modelPath = "cutout.onnx"), tmp.root)
        assertTrue(engine is MlKitCutoutEngine)
    }

    @Test fun consent_with_existing_model_resolves_to_tier2() {
        val models = tmp.newFolder("models")
        File(models, "cutout.onnx").writeBytes(byteArrayOf(1, 2, 3))
        val engine = CutoutEngineResolver.resolve(
            AdapterConfig(externalAiConsent = true, modelPath = "cutout.onnx"), models
        )
        assertEquals(2, engine.tier)
        assertTrue(engine is OnnxCutoutEngine)
    }

    @Test fun consent_with_missing_or_blank_model_falls_back_to_tier1() {
        val models = tmp.newFolder("models")
        val missing = CutoutEngineResolver.resolve(
            AdapterConfig(externalAiConsent = true, modelPath = "missing.onnx"), models
        )
        val blank = CutoutEngineResolver.resolve(
            AdapterConfig(externalAiConsent = true, modelPath = "  "), models
        )
        assertTrue(missing is MlKitCutoutEngine)
        assertTrue(blank is MlKitCutoutEngine)
    }

    @Test fun empty_model_file_falls_back_to_tier1() {
        val models = tmp.newFolder("models")
        File(models, "empty.onnx").writeBytes(ByteArray(0))
        val engine = CutoutEngineResolver.resolve(
            AdapterConfig(externalAiConsent = true, modelPath = "empty.onnx"), models
        )
        assertTrue(engine is MlKitCutoutEngine)
    }
}
