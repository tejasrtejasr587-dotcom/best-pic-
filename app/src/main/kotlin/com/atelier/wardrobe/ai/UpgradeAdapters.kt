package com.atelier.wardrobe.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import org.json.JSONArray
import org.json.JSONObject

/**
 * Tier 2: ONNX cutout from a user-supplied model in filesDir/models/. Disabled unless
 * externalAiConsent is on and the model file exists.
 */
class OnnxCutoutEngine(private val config: () -> AdapterConfig, private val modelsDir: () -> File) : CutoutEngine {
    override val tier = 2
    override val name = "ONNX Cutout (user model)"

    private fun modelFile(): File {
        val cfg = config()
        if (!cfg.externalAiConsent) throw CutoutUnavailableException("External AI consent is off in Settings")
        val path = cfg.modelPath?.takeIf { it.isNotBlank() } ?: throw CutoutUnavailableException("No ONNX model configured in Settings")
        val f = File(modelsDir(), path.removePrefix("filesDir/models/"))
        if (!f.exists() || f.length() == 0L) throw CutoutUnavailableException("ONNX model not found at ${f.absolutePath}")
        return f
    }

    override suspend fun cutout(photoJpeg: ByteArray): CutoutResult {
        modelFile() // throws cleanly when unavailable
        throw CutoutUnavailableException("ONNX runtime is not bundled in this build; add an ONNX Runtime AAR to enable this engine")
    }
}

/**
 * Tier 3: NVIDIA NIM vision tagging via an OpenAI-compatible chat-completions call with a
 * user-entered Bearer key. Disabled unless consent + key are present.
 */
class NvidiaNimVisionTagger(private val config: () -> AdapterConfig) : VisionTagger {
    override val tier = 3
    override val name = "NVIDIA NIM Vision Tagger"

    private val endpoint = "https://integrate.api.nvidia.com/v1/chat/completions"
    private val defaultModel = "meta/llama-3.2-90b-vision-instruct"

    fun requireReady() {
        val cfg = config()
        if (!cfg.externalAiConsent) throw TaggerUnavailableException("NVIDIA NIM: external AI consent is off in Settings")
        if (cfg.apiKey.isNullOrBlank()) throw TaggerUnavailableException("NVIDIA NIM: no API key configured in Settings")
    }

    override suspend fun tag(photoJpeg: ByteArray, hint: String?): TagResult = withContext(Dispatchers.IO) {
        requireReady()
        val body = JSONObject().apply {
            put("model", defaultModel)
            put("messages", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("content", JSONArray().apply {
                    put(JSONObject().put("type", "text").put("text", (hint ?: "Tag this garment photo.") + " Answer with a comma-separated list of garment tags."))
                    put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put(
                        "url", "data:image/jpeg;base64," + android.util.Base64.encodeToString(photoJpeg, android.util.Base64.NO_WRAP)
                    )))
                })
            }))
            put("max_tokens", 128)
        }
        val response = postJson(endpoint, body.toString(), "Bearer " + config().apiKey)
        val text = response.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
        TagResult(text.split(',').map { it.trim() }.filter { it.isNotEmpty() }, 0.9f)
    }

    private fun postJson(url: String, body: String, auth: String): JSONObject {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Authorization", auth)
        conn.setRequestProperty("Content-Type", "application/json")
        conn.doOutput = true
        conn.outputStream.use { it.write(body.toByteArray()) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.readText() ?: ""
        if (code !in 200..299) throw TaggerUnavailableException("NIM call failed: HTTP $code $text".take(200))
        return JSONObject(text)
    }
}

/**
 * Tier 3: FASHN virtual try-on (v1.5) via user-configured base URL + Bearer key.
 */
class FashnVton15Engine(private val config: () -> AdapterConfig) : TryOnEngine {
    override val tier = 3
    override val name = "FASHN VTON 1.5"

    fun requireReady() {
        val cfg = config()
        if (!cfg.externalAiConsent) throw TryOnUnavailableException("FASHN VTON: external AI consent is off in Settings")
        if (cfg.apiKey.isNullOrBlank()) throw TryOnUnavailableException("FASHN VTON: no API key configured in Settings")
        if (cfg.baseUrl.isNullOrBlank()) throw TryOnUnavailableException("FASHN VTON: no API base URL configured in Settings")
    }

    override suspend fun render(personPhoto: ByteArray, garmentCutout: ByteArray): TryOnResult = withContext(Dispatchers.IO) {
        requireReady()
        val cfg = config()
        try {
            val body = JSONObject().apply {
                put("model_name", "fashn/1.5")
                put("inputs", JSONArray().put(JSONObject().apply {
                    put("model_image", "data:image/jpeg;base64," + android.util.Base64.encodeToString(personPhoto, android.util.Base64.NO_WRAP))
                    put("garment_image", "data:image/png;base64," + android.util.Base64.encodeToString(garmentCutout, android.util.Base64.NO_WRAP))
                }))
            }
            val response = postJson(cfg.baseUrl!!.trimEnd('/') + "/v1/run", body.toString(), "Bearer " + cfg.apiKey)
            val out = response.getJSONArray("output").getString(0)
            TryOnResult(android.util.Base64.decode(out.substringAfter("base64,"), android.util.Base64.DEFAULT))
        } catch (e: TryOnUnavailableException) {
            throw e
        } catch (e: Exception) {
            throw TryOnUnavailableException("FASHN VTON call failed: ${e.message ?: e.javaClass.simpleName}".take(200))
        }
    }

    private fun postJson(url: String, body: String, auth: String): JSONObject {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Authorization", auth)
        conn.setRequestProperty("Content-Type", "application/json")
        conn.doOutput = true
        conn.outputStream.use { it.write(body.toByteArray()) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.readText() ?: ""
        if (code !in 200..299) throw TryOnUnavailableException("FASHN VTON call failed: HTTP $code $text".take(200))
        return JSONObject(text)
    }
}
