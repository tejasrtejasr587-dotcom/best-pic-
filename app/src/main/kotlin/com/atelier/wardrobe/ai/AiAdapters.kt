package com.atelier.wardrobe.ai

/**
 * Contract for every optional AI engine. Tier 1 engines are always available and run fully
 * offline; Tier 2/3 engines throw [AdapterUnavailableException] unless consent AND a valid
 * user-supplied credential/path are present — they must never fake a response.
 */
open class AdapterUnavailableException(message: String) : Exception(message)

class CutoutUnavailableException(reason: String) : AdapterUnavailableException(reason)
class TaggerUnavailableException(reason: String) : AdapterUnavailableException(reason)
class TryOnUnavailableException(reason: String) : AdapterUnavailableException(reason)

/** Consent + credentials the user configures in Settings for Tier 2/3 engines. */
data class AdapterConfig(
    val externalAiConsent: Boolean = false,
    val apiKey: String? = null,
    val baseUrl: String? = null,
    val modelPath: String? = null
)

/** Result of cutting the subject out of a photo. */
data class CutoutResult(val pngBytes: ByteArray, val usedFallbackOriginal: Boolean = false)

/** Tagging result for a garment photo. */
data class TagResult(val labels: List<String>, val confidence: Float)

/** Output of a virtual try-on render. */
data class TryOnResult(val pngBytes: ByteArray)

interface CutoutEngine {
    val tier: Int
    val name: String
    suspend fun cutout(photoJpeg: ByteArray): CutoutResult
}

interface VisionTagger {
    val tier: Int
    val name: String
    suspend fun tag(photoJpeg: ByteArray, hint: String?): TagResult
}

interface TryOnEngine {
    val tier: Int
    val name: String
    suspend fun render(personPhoto: ByteArray, garmentCutout: ByteArray): TryOnResult
}

object AdapterChecks {
    fun requireConsentAndKey(consent: Boolean, key: String?, what: String) {
        if (!consent) throw AdapterUnavailableException("$what: external AI consent is off in Settings")
        if (key.isNullOrBlank()) throw AdapterUnavailableException("$what: no API key configured in Settings")
    }
}
