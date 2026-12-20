package com.atelier.wardrobe.ai

import com.atelier.wardrobe.engine.ColorScience

/**
 * Tier 1 rule-based local engines: CIELAB dominant-color tagging and a rule-graph
 * embedding used by the stylist's match score. Both run fully offline.
 */
class CielabColorTagger : VisionTagger {
    override val tier = 1
    override val name = "CIELAB Color Tagger (offline)"

    override suspend fun tag(photoJpeg: ByteArray, hint: String?): TagResult {
        // Tier 1 tagging is color-driven; actual garment type comes from the user's form input.
        val labels = try {
            val bmp = android.graphics.BitmapFactory.decodeByteArray(photoJpeg, 0, photoJpeg.size)
                ?: throw TaggerUnavailableException("Could not decode photo")
            val w = bmp.width; val h = bmp.height
            val px = IntArray(w * h)
            bmp.getPixels(px, 0, w, 0, 0, w, h)
            ColorScience.colorFamilyNames(px)
        } catch (e: TaggerUnavailableException) { throw e } catch (e: Exception) {
            throw TaggerUnavailableException("Offline tagging failed: ${e.message ?: e.javaClass.simpleName}")
        }
        return TagResult(labels, confidence = 1.0f)
    }
}

class RuleGraphEmbedder {
    /** Deterministic 8-dim embedding over rule features: color, formality, weather, formality of pattern. */
    fun embed(g: com.atelier.wardrobe.data.GarmentEntity): FloatArray {
        val rgb = ColorScience.hexToRgb(g.primaryHex)
        val lab = ColorScience.srgbToLab(rgb[0], rgb[1], rgb[2])
        val loud = if (g.pattern == "LOUD") 1f else 0f
        return floatArrayOf(
            (lab.l / 100.0).toFloat(), ((lab.a + 128.0) / 255.0).toFloat(), ((lab.b + 128.0) / 255.0).toFloat(),
            g.formality / 100f, loud,
            when (g.weather) { "HOT" -> 1f; "COLD" -> -1f; else -> 0f },
            if (g.rainSafe) 1f else 0f,
            if (g.slotGroup == "full_dress") 1f else 0f
        )
    }
}

class DisabledTryOnEngine : TryOnEngine {
    override val tier = 1
    override val name = "Try-On (disabled)"
    override suspend fun render(personPhoto: ByteArray, garmentCutout: ByteArray): TryOnResult =
        throw TryOnUnavailableException("Try-On is not available on Tier 1 (offline). Enable a Tier 2/3 engine in Settings.")
}
