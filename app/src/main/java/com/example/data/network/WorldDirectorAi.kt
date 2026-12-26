package com.example.data.network

import android.util.Log
import com.example.data.BiomeType
import com.example.data.WeatherType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "WorldDirectorAi"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

enum class AmbientAudioMood(val label: String) {
    OCEAN_BREEZE("Ocean Breeze"),
    SYNTH_HORIZON("Synth Horizon"),
    ALPINE_WIND("Alpine Wind"),
    CITY_HUM("City Hum"),
    THUNDER_RAIN("Rain & Thunder"),
    DESERT_DRIFT("Desert Wind")
}

data class GeneratedWorldSpec(
    val title: String,
    val summary: String,
    val prompt: String,
    val baseBiome: BiomeType,
    val weather: WeatherType,
    val timeOfDayHours: Float,
    val hasOcean: Boolean,
    val roadCurvature: Float,
    val terrainHeightScale: Float,
    val buildingDensity: Float,
    val treeDensity: Float,
    val trafficCount: Int,
    val zenithColorHex: Long,
    val horizonColorHex: Long,
    val fogColorHex: Long,
    val roadColorHex: Long,
    val audioMood: AmbientAudioMood,
    val landmarks: List<String>
)

/**
 * Generates custom, steerable 3D playable world configurations from natural-language prompts
 * via Firebase AI Logic (gemini-4-hydrogen with automatic failover to gemini-3.5-flash-lite).
 */
class WorldDirectorAi {
    private val worldSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short dramatic 2-4 word world name."),
            "summary" to Schema.string(description = "One concise sentence describing atmosphere and driving feel."),
            "baseBiome" to Schema.enumeration(
                values = listOf("COASTAL", "CITY", "TROPICAL", "MOUNTAIN", "FOREST", "DESERT"),
                description = "Closest terrain archetype."
            ),
            "weather" to Schema.enumeration(
                values = listOf("SUNNY", "CLOUDY", "FOG", "RAIN", "THUNDERSTORM", "SNOW"),
                description = "Weather state matching the prompt."
            ),
            "timeOfDayHours" to Schema.double(description = "Hour from 0.0 to 23.9 (17.5 is golden hour, 22.0 is night)."),
            "hasOcean" to Schema.boolean(description = "True if water or sea borders the road."),
            "roadCurvature" to Schema.double(description = "Road twist factor from 0.4 (straight highway) to 2.0 (switchbacks)."),
            "terrainHeightScale" to Schema.double(description = "Mountain height multiplier from 0.2 (flat city) to 2.4 (tall peaks)."),
            "buildingDensity" to Schema.double(description = "0.0 to 1.0 density of buildings/skyscrapers."),
            "treeDensity" to Schema.double(description = "0.0 to 1.0 density of trees/foliage."),
            "trafficCount" to Schema.integer(description = "Number of AI traffic vehicles from 0 to 16."),
            "zenithColorHex" to Schema.string(description = "Sky top hex color like #1C2E4A."),
            "horizonColorHex" to Schema.string(description = "Sky horizon hex color like #F29B4B."),
            "fogColorHex" to Schema.string(description = "Atmospheric fog hex color like #D98A4E."),
            "audioMood" to Schema.enumeration(
                values = listOf("OCEAN_BREEZE", "SYNTH_HORIZON", "ALPINE_WIND", "CITY_HUM", "THUNDER_RAIN", "DESERT_DRIFT"),
                description = "Synchronized procedural ambient sound profile."
            ),
            "landmarks" to Schema.array(
                items = Schema.string(),
                description = "Exactly 4 short landmark names matching the world theme."
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = worldSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generatePlayableWorld(prompt: String): Result<GeneratedWorldSpec> {
        val clean = prompt.trim()
        if (clean.length < 3) {
            return Result.failure(IllegalArgumentException("Describe the world you want to drive through."))
        }
        return try {
            val instruction = """
                You are the Infinite Horizons 3D World Director.
                Convert the user's driving world prompt into a cohesive, vivid, playable 3D world JSON spec.
                User prompt: "$clean"
                Ensure colors are vivid hex strings (#RRGGBB) with strong horizon contrast and atmospheric perspective.
            """.trimIndent()

            val jsonText = runWithFallback { model ->
                val buf = StringBuilder()
                model.generateContentStream(instruction).collect { chunk ->
                    buf.append(chunk.text.orEmpty())
                }
                buf.toString()
            }
            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty world spec."))
            }
            val obj = JSONObject(jsonText)
            val biome = enumValues<BiomeType>().firstOrNull { it.name == obj.optString("baseBiome") }
                ?: BiomeType.COASTAL
            val weather = enumValues<WeatherType>().firstOrNull { it.name == obj.optString("weather") }
                ?: WeatherType.SUNNY
            val mood = enumValues<AmbientAudioMood>().firstOrNull { it.name == obj.optString("audioMood") }
                ?: AmbientAudioMood.SYNTH_HORIZON
            val lmArr = obj.optJSONArray("landmarks")
            val landmarks = if (lmArr != null && lmArr.length() > 0) {
                (0 until minOf(lmArr.length(), 4)).mapNotNull { lmArr.optString(it).takeIf(String::isNotBlank) }
            } else {
                listOf("Horizon Point", "Echo Bridge", "Sunset Ridge", "Final Overlook")
            }

            Result.success(
                GeneratedWorldSpec(
                    title = obj.optString("title", "Custom Horizon").take(38),
                    summary = obj.optString("summary", clean).take(140),
                    prompt = clean,
                    baseBiome = biome,
                    weather = weather,
                    timeOfDayHours = obj.optDouble("timeOfDayHours", 17.5).toFloat().coerceIn(0f, 23.9f),
                    hasOcean = obj.optBoolean("hasOcean", biome.hasOcean),
                    roadCurvature = obj.optDouble("roadCurvature", 1.0).toFloat().coerceIn(0.4f, 2.0f),
                    terrainHeightScale = obj.optDouble("terrainHeightScale", biome.terrainScale.toDouble()).toFloat().coerceIn(0.2f, 2.4f),
                    buildingDensity = obj.optDouble("buildingDensity", biome.buildingDensity.toDouble()).toFloat().coerceIn(0f, 1f),
                    treeDensity = obj.optDouble("treeDensity", biome.treeDensity.toDouble()).toFloat().coerceIn(0f, 1f),
                    trafficCount = obj.optInt("trafficCount", 8).coerceIn(0, 16),
                    zenithColorHex = parseHexColor(obj.optString("zenithColorHex"), 0xFF1A2A44L),
                    horizonColorHex = parseHexColor(obj.optString("horizonColorHex"), 0xFFF29B4BL),
                    fogColorHex = parseHexColor(obj.optString("fogColorHex"), 0xFFD98A4EL),
                    roadColorHex = 0xFF282C34L,
                    audioMood = mood,
                    landmarks = landmarks
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "World generation timed out", e)
            Result.failure(Exception("World generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate world via Firebase AI", e)
            Result.failure(e)
        }
    }

    private fun parseHexColor(raw: String, fallback: Long): Long {
        return try {
            val cleaned = raw.trim().removePrefix("#")
            if (cleaned.length == 6) {
                (0xFF000000L or cleaned.toLong(16))
            } else {
                fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }
}
