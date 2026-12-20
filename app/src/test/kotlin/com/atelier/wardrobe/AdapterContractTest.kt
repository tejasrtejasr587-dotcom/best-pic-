package com.atelier.wardrobe

import com.atelier.wardrobe.ai.*
import com.atelier.wardrobe.data.GarmentEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Phase 0 gate: every adapter honors the consent/credential contract. */
class AdapterContractTest {

    private fun garment() = GarmentEntity(
        id = 1, ownerEmail = "t@x", name = "T", slotGroup = "top", subCategory = "Shirts",
        imageUri = "", primaryHex = "#3366CC"
    )

    @Test
    fun tier1_engines_always_available() = runBlocking {
        val engine = DisabledTryOnEngine()
        assertEquals(1, engine.tier)
        assertEquals("Try-On (disabled)", engine.name)
        val tagger = CielabColorTagger()
        assertEquals(1, tagger.tier)
        val cutout = MlKitCutoutEngine()
        assertEquals(1, cutout.tier)
        // Rule embedder is deterministic
        val e = RuleGraphEmbedder().embed(garment())
        assertEquals(8, e.size)
        assertEquals(0.55f, e[3], 0.001f)
    }

    @Test
    fun tier1_tryon_throws_cleanly() = runBlocking {
        val engine = DisabledTryOnEngine()
        try {
            engine.render(ByteArray(1), ByteArray(1))
            fail("expected TryOnUnavailableException")
        } catch (e: TryOnUnavailableException) {
            assertTrue(e.message!!.contains("Tier 1"))
        }
    }

    @Test
    fun tier2_onnx_requires_consent_then_model(): Unit = runBlocking {
        val engine = OnnxCutoutEngine(config = { AdapterConfig() }, modelsDir = { java.io.File("/tmp") })
        try {
            engine.cutout(ByteArray(1))
            fail("expected CutoutUnavailableException for missing consent")
        } catch (e: CutoutUnavailableException) {
            assertTrue(e.message!!.contains("consent"))
        }
        val withConsent = OnnxCutoutEngine(
            config = { AdapterConfig(externalAiConsent = true, modelPath = "missing.onnx") },
            modelsDir = { java.io.File("/tmp") }
        )
        try {
            withConsent.cutout(ByteArray(1))
            fail("expected CutoutUnavailableException for missing model")
        } catch (e: CutoutUnavailableException) {
            assertTrue(e.message!!.contains("not found"))
        }
    }

    @Test
    fun tier3_nim_requires_consent_then_key(): Unit = runBlocking {
        val tagger = NvidiaNimVisionTagger(config = { AdapterConfig() })
        try {
            tagger.tag(ByteArray(1), null)
            fail("expected TaggerUnavailableException without consent")
        } catch (e: TaggerUnavailableException) {
            assertTrue(e.message!!.contains("consent"))
        }
        val withConsentNoKey = NvidiaNimVisionTagger(config = { AdapterConfig(externalAiConsent = true) })
        try {
            withConsentNoKey.tag(ByteArray(1), null)
            fail("expected TaggerUnavailableException without key")
        } catch (e: TaggerUnavailableException) {
            assertTrue(e.message!!.contains("key"))
        }
    }

    @Test
    fun tier3_fashn_requires_consent_key_and_url(): Unit = runBlocking {
        val engine = FashnVton15Engine(config = { AdapterConfig(externalAiConsent = true, apiKey = "k") })
        try {
            engine.render(ByteArray(1), ByteArray(1))
            fail("expected TryOnUnavailableException without baseUrl")
        } catch (e: TryOnUnavailableException) {
            assertTrue(e.message!!.contains("base URL"))
        }
    }

    @Test
    fun png_encoder_roundtrip() {
        val w = 8; val h = 8
        val px = IntArray(w * h) { i -> if (i % 2 == 0) 0xFF3366CC.toInt() else 0x00000000 }
        val png = PngEncoder.encode(px, w, h)
        // signature + IHDR + IDAT + IEND
        assertEquals(0x89, png[0].toInt() and 0xFF)
        assertEquals('P'.code.toByte(), png[1])
        assertEquals('N'.code.toByte(), png[2])
        assertEquals('G'.code.toByte(), png[3])
        assertTrue(png.size > 57)
        // IHDR chunk: type at 12..15, width 16..19, height 20..23, bit depth 24, colour type 25
        assertEquals("IHDR", String(png, 12, 4, Charsets.US_ASCII))
        assertEquals(8, png[19].toInt() and 0xFF)
        assertEquals(8, png[23].toInt() and 0xFF)
        assertEquals(8, png[24].toInt() and 0xFF)
        assertEquals(6, png[25].toInt() and 0xFF)
    }
}
