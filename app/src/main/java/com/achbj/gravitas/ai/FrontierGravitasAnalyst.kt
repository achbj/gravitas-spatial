package com.achbj.gravitas.ai

import android.util.Log
import com.achbj.gravitas.BuildConfig
import com.achbj.gravitas.engine.GravitasPhysicsEngine
import com.achbj.gravitas.model.LabAiReport
import com.achbj.gravitas.model.PhysicsLabTelemetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "GravitasAiAnalyst"

/**
 * Frontier AI Physics Lab Engineer (Gemini 2.5 Flash / Claude Sonnet) with deterministic
 * classical-mechanics fallback when running offline without an API key.
 */
object FrontierGravitasAnalyst {

    suspend fun analyze(telemetry: PhysicsLabTelemetry): LabAiReport = withContext(Dispatchers.IO) {
        val baseline = GravitasPhysicsEngine.analyzeDeterministic(telemetry)
        val geminiKey = BuildConfig.GEMINI_API_KEY.trim()
        val anthropicKey = BuildConfig.ANTHROPIC_API_KEY.trim()

        try {
            val raw = when {
                geminiKey.isNotEmpty() -> callGemini(geminiKey, buildPrompt(telemetry))
                anthropicKey.isNotEmpty() -> callAnthropic(anthropicKey, buildPrompt(telemetry))
                else -> null
            }
            if (!raw.isNullOrBlank()) {
                val parsed = parseJsonSummary(raw, baseline, if (geminiKey.isNotEmpty()) "Gemini 2.5 Flash" else "Claude Sonnet")
                if (parsed != null) return@withContext parsed
            }
        } catch (e: Exception) {
            Log.w(TAG, "Frontier API fallback to deterministic physics solver: ${e.message}")
        }
        baseline
    }

    private fun buildPrompt(t: PhysicsLabTelemetry): String =
        """
        You are a senior structural & classical mechanics physicist inspecting a live PICO OS 6 3D rigid-body physics lab.
        Experiment: ${t.experiment.title}
        Gravity: ${t.planet.label} (${t.planet.gravityY} m/s^2)
        Dynamic Bodies: ${t.activeDynamicCount} (Total mass ${"%.1f".format(t.totalMassKg)} kg)
        Structural Integrity: ${t.structuralIntegrityPct}% (${t.displacedCount}/${t.structuralTotal} displaced)
        Collisions: ${t.collisionCount}, Peak Impulse: ${"%.2f".format(t.peakImpulseNs)} N*s
        Kinetic Energy: ${"%.2f".format(t.kineticEnergyJ)} J, Potential Energy: ${"%.2f".format(t.potentialEnergyJ)} J
        Return ONLY valid JSON: {"headline":"<=6 words","summary":"<=20 words","recommendation":"<=20 words"}.
        """.trimIndent()

    private fun parseJsonSummary(raw: String, baseline: LabAiReport, source: String): LabAiReport? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val obj = JSONObject(raw.substring(start, end + 1))
        val headline = obj.optString("headline").takeIf { it.isNotBlank() } ?: baseline.headline
        val summary = obj.optString("summary").takeIf { it.isNotBlank() } ?: baseline.summary
        val rec = obj.optString("recommendation").takeIf { it.isNotBlank() } ?: baseline.recommendation
        return baseline.copy(
            sourceLabel = source,
            headline = headline,
            summary = summary,
            recommendation = rec,
        )
    }

    private fun callGemini(apiKey: String, prompt: String): String? {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 9000
            readTimeout = 14000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        val payload = JSONObject().put(
            "contents",
            JSONArray().put(
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt))),
            ),
        )
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        if (conn.responseCode !in 200..299) return null
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val root = JSONObject(body)
        return root.optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?.optJSONObject(0)
            ?.optString("text")
    }

    private fun callAnthropic(apiKey: String, prompt: String): String? {
        val url = URL("https://api.anthropic.com/v1/messages")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 9000
            readTimeout = 14000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("x-api-key", apiKey)
            setRequestProperty("anthropic-version", "2023-06-01")
        }
        val payload = JSONObject()
            .put("model", "claude-sonnet-4-20250514")
            .put("max_tokens", 240)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        if (conn.responseCode !in 200..299) return null
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val root = JSONObject(body)
        return root.optJSONArray("content")?.optJSONObject(0)?.optString("text")
    }
}
