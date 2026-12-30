package com.example.ai

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

private const val DIRECT_GEMINI_TAG = "DirectGeminiClient"

data class GeminiHttpResponse(
    val statusCode: Int,
    val body: String
)

typealias GeminiHttpExecutor = (
    url: String,
    apiKey: String,
    requestBody: String,
    timeoutMs: Int
) -> GeminiHttpResponse

class GeminiApiException(
    val httpCode: Int,
    val apiStatus: String?,
    val userMessage: String,
    val isAuthOrKeyError: Boolean,
    val isRetryableOrFallback: Boolean,
    cause: Throwable? = null
) : Exception(userMessage, cause)

sealed interface GeminiKeyTestResult {
    data class Success(val modelUsed: String) : GeminiKeyTestResult
    data class Failure(val userMessage: String, val technicalDetail: String) : GeminiKeyTestResult
}

class DirectGeminiClient(
    private val httpExecutor: GeminiHttpExecutor = ::executeHttpsPost
) {

    fun buildGenerateContentRequestBody(
        systemInstruction: String?,
        userPrompt: String,
        responseSchema: JSONObject?,
        thinkingLevel: String,
        maxOutputTokens: Int = MAX_OUTPUT_TOKENS
    ): String {
        val root = JSONObject()

        if (!systemInstruction.isNullOrBlank()) {
            root.put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemInstruction))
                )
            )
        }

        root.put(
            "contents",
            JSONArray().put(
                JSONObject()
                    .put("role", "user")
                    .put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", userPrompt))
                    )
            )
        )

        val generationConfig = JSONObject()
            .put("maxOutputTokens", maxOutputTokens)
            .put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevel))

        if (responseSchema != null) {
            generationConfig.put("responseMimeType", "application/json")
            generationConfig.put("responseSchema", responseSchema)
        }

        root.put("generationConfig", generationConfig)
        return root.toString()
    }

    fun extractTextFromResponse(responseBody: String): String {
        val root = JSONObject(responseBody)
        val candidates = root.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            val blockReason = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
            if (blockReason.isNotBlank()) {
                throw IllegalStateException(
                    "La solicitud fue bloqueada por los filtros de seguridad de Gemini ($blockReason)."
                )
            }
            throw IllegalStateException("Gemini no devolvió candidatos. Intenta de nuevo.")
        }

        val firstCandidate = candidates.optJSONObject(0)
        val parts = firstCandidate?.optJSONObject("content")?.optJSONArray("parts")
        val textBuilder = StringBuilder()
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (part.optBoolean("thought", false)) continue
                if (!part.isNull("text")) {
                    val piece = part.optString("text", "")
                    if (piece.isNotEmpty()) {
                        textBuilder.append(piece)
                    }
                }
            }
        }

        val cleaned = stripCodeFences(textBuilder.toString())
        if (cleaned.isBlank()) {
            throw IllegalStateException("Gemini no devolvió contenido. Intenta de nuevo.")
        }
        return cleaned
    }

    fun parseHttpError(statusCode: Int, responseBody: String): GeminiApiException {
        var apiStatus: String? = null
        var detail = ""
        try {
            val errObj = JSONObject(responseBody).optJSONObject("error")
            if (errObj != null) {
                apiStatus = errObj.optString("status").takeIf { it.isNotBlank() }
                detail = errObj.optString("message", "").trim()
            }
        } catch (_: Exception) {
            detail = responseBody.trim()
        }
        val shortDetail = detail.replace(Regex("\\s+"), " ").take(220)
        val combinedLower = "${apiStatus.orEmpty()} $shortDetail".lowercase()

        val isAuthOrKeyError = statusCode == 401 || (
            (statusCode == 400 || statusCode == 403) &&
                AUTH_ERROR_PHRASES.any { it in combinedLower }
            )
        if (isAuthOrKeyError) {
            return GeminiApiException(
                httpCode = statusCode,
                apiStatus = apiStatus,
                userMessage = "Tu API key de Gemini fue rechazada por Google AI Studio. Revísala o genera una nueva en «Configurar IA».",
                isAuthOrKeyError = true,
                isRetryableOrFallback = false
            )
        }

        val isQuota = statusCode == 429 || QUOTA_ERROR_PHRASES.any { it in combinedLower }
        if (isQuota) {
            return GeminiApiException(
                httpCode = statusCode,
                apiStatus = apiStatus,
                userMessage = "Se alcanzó temporalmente el límite gratuito de Gemini. Espera unos segundos e inténtalo de nuevo.",
                isAuthOrKeyError = false,
                isRetryableOrFallback = true
            )
        }

        val isTransientOrMissingModel = statusCode in TRANSIENT_OR_MISSING_CODES ||
            TRANSIENT_ERROR_PHRASES.any { it in combinedLower }
        if (isTransientOrMissingModel) {
            return GeminiApiException(
                httpCode = statusCode,
                apiStatus = apiStatus,
                userMessage = "El servicio de Gemini no respondió a tiempo o el modelo está saturado. Intenta de nuevo.",
                isAuthOrKeyError = false,
                isRetryableOrFallback = true
            )
        }

        return GeminiApiException(
            httpCode = statusCode,
            apiStatus = apiStatus,
            userMessage = "Error de Gemini (HTTP $statusCode): ${shortDetail.ifBlank { "solicitud rechazada" }}",
            isAuthOrKeyError = false,
            isRetryableOrFallback = false
        )
    }

    private suspend fun executeModelCall(
        model: String,
        apiKey: String,
        requestBody: String,
        timeoutMs: Long
    ): String {
        val url = "$BASE_URL/$model:generateContent"
        val response = withTimeout(timeoutMs) {
            withContext(Dispatchers.IO) {
                httpExecutor(url, apiKey, requestBody, timeoutMs.toInt())
            }
        }
        if (response.statusCode !in 200..299) {
            throw parseHttpError(response.statusCode, response.body)
        }
        return extractTextFromResponse(response.body)
    }

    suspend fun generateStructuredJson(
        apiKey: String,
        systemInstruction: String,
        userPrompt: String,
        responseSchema: JSONObject
    ): String {
        val primaryBody = buildGenerateContentRequestBody(
            systemInstruction = systemInstruction,
            userPrompt = userPrompt,
            responseSchema = responseSchema,
            thinkingLevel = PRIMARY_THINKING_LEVEL,
            maxOutputTokens = MAX_OUTPUT_TOKENS
        )
        try {
            val primaryText = executeModelCall(
                model = PRIMARY_MODEL,
                apiKey = apiKey,
                requestBody = primaryBody,
                timeoutMs = PRIMARY_TIMEOUT_MS
            )
            // Validate JSON before returning so truncated/malformed primary output triggers fallback.
            JSONObject(primaryText)
            return primaryText
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(DIRECT_GEMINI_TAG, "Primary model $PRIMARY_MODEL timed out; falling back to $FALLBACK_MODEL")
        } catch (e: CancellationException) {
            throw e
        } catch (e: GeminiApiException) {
            if (!e.isRetryableOrFallback) throw e
            Log.w(
                DIRECT_GEMINI_TAG,
                "Primary model $PRIMARY_MODEL hit retryable/fallback error (HTTP ${e.httpCode}); falling back to $FALLBACK_MODEL"
            )
        } catch (e: IOException) {
            Log.w(DIRECT_GEMINI_TAG, "Primary model $PRIMARY_MODEL hit IOException; falling back to $FALLBACK_MODEL", e)
        } catch (e: JSONException) {
            Log.w(DIRECT_GEMINI_TAG, "Primary model $PRIMARY_MODEL returned malformed JSON; falling back to $FALLBACK_MODEL", e)
        } catch (e: IllegalStateException) {
            Log.w(DIRECT_GEMINI_TAG, "Primary model $PRIMARY_MODEL returned empty/blocked output; falling back to $FALLBACK_MODEL", e)
        }

        val fallbackBody = buildGenerateContentRequestBody(
            systemInstruction = systemInstruction,
            userPrompt = userPrompt,
            responseSchema = responseSchema,
            thinkingLevel = FALLBACK_THINKING_LEVEL,
            maxOutputTokens = MAX_OUTPUT_TOKENS
        )
        val fallbackText = executeModelCall(
            model = FALLBACK_MODEL,
            apiKey = apiKey,
            requestBody = fallbackBody,
            timeoutMs = FALLBACK_TIMEOUT_MS
        )
        JSONObject(fallbackText)
        return fallbackText
    }

    suspend fun verifyApiKeyLive(rawApiKey: String): GeminiKeyTestResult {
        val cleanKey = GeminiApiKeyManager.sanitizeApiKey(rawApiKey)
        if (!GeminiApiKeyManager.isLikelyValidApiKey(cleanKey)) {
            return GeminiKeyTestResult.Failure(
                userMessage = "La API key no tiene un formato válido. Cópiala completa desde Google AI Studio.",
                technicalDetail = "Formato de clave inválido"
            )
        }

        val primaryBody = buildGenerateContentRequestBody(
            systemInstruction = null,
            userPrompt = "Responde únicamente con OK.",
            responseSchema = null,
            thinkingLevel = PRIMARY_THINKING_LEVEL,
            maxOutputTokens = VERIFY_MAX_OUTPUT_TOKENS
        )
        try {
            executeModelCall(
                model = PRIMARY_MODEL,
                apiKey = cleanKey,
                requestBody = primaryBody,
                timeoutMs = VERIFY_TIMEOUT_MS
            )
            return GeminiKeyTestResult.Success(modelUsed = PRIMARY_MODEL)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(DIRECT_GEMINI_TAG, "Verify on $PRIMARY_MODEL timed out; trying $FALLBACK_MODEL")
        } catch (e: CancellationException) {
            throw e
        } catch (e: GeminiApiException) {
            if (!e.isRetryableOrFallback) {
                return GeminiKeyTestResult.Failure(
                    userMessage = e.userMessage,
                    technicalDetail = "HTTP ${e.httpCode}${e.apiStatus?.let { " ($it)" }.orEmpty()}"
                )
            }
            Log.w(DIRECT_GEMINI_TAG, "Verify on $PRIMARY_MODEL hit HTTP ${e.httpCode}; trying $FALLBACK_MODEL")
        } catch (e: Exception) {
            return GeminiKeyTestResult.Failure(
                userMessage = "No se pudo conectar con Google AI Studio. Revisa tu conexión a internet e intenta de nuevo.",
                technicalDetail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
            )
        }

        return try {
            val fallbackBody = buildGenerateContentRequestBody(
                systemInstruction = null,
                userPrompt = "Responde únicamente con OK.",
                responseSchema = null,
                thinkingLevel = FALLBACK_THINKING_LEVEL,
                maxOutputTokens = VERIFY_MAX_OUTPUT_TOKENS
            )
            executeModelCall(
                model = FALLBACK_MODEL,
                apiKey = cleanKey,
                requestBody = fallbackBody,
                timeoutMs = VERIFY_TIMEOUT_MS
            )
            GeminiKeyTestResult.Success(modelUsed = FALLBACK_MODEL)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            GeminiKeyTestResult.Failure(
                userMessage = "La verificación con Google AI Studio tardó demasiado. Revisa tu conexión e intenta de nuevo.",
                technicalDetail = "Timeout tras 15 s"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: GeminiApiException) {
            GeminiKeyTestResult.Failure(
                userMessage = e.userMessage,
                technicalDetail = "HTTP ${e.httpCode}${e.apiStatus?.let { " ($it)" }.orEmpty()}"
            )
        } catch (e: Exception) {
            GeminiKeyTestResult.Failure(
                userMessage = "No se pudo validar la clave con Google AI Studio. Revisa tu conexión e intenta de nuevo.",
                technicalDetail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
            )
        }
    }

    companion object {
        const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
        const val PRIMARY_MODEL = PRIMARY_GEMINI_MODEL
        const val FALLBACK_MODEL = FALLBACK_GEMINI_MODEL
        // gemini-3.8-flash rejects MINIMAL thinking level with HTTP 400; use LOW on primary.
        const val PRIMARY_THINKING_LEVEL = "LOW"
        const val FALLBACK_THINKING_LEVEL = "MINIMAL"
        const val PRIMARY_TIMEOUT_MS = 35_000L
        const val FALLBACK_TIMEOUT_MS = 45_000L
        const val VERIFY_TIMEOUT_MS = 15_000L
        const val MAX_OUTPUT_TOKENS = 8192
        private const val VERIFY_MAX_OUTPUT_TOKENS = 256

        private val TRANSIENT_OR_MISSING_CODES = setOf(404, 408, 500, 502, 503, 504)
        private val AUTH_ERROR_PHRASES = listOf(
            "api_key_invalid",
            "api key not valid",
            "api key expired",
            "invalid api key",
            "permission_denied",
            "unauthenticated"
        )
        private val QUOTA_ERROR_PHRASES = listOf(
            "resource_exhausted",
            "quota",
            "rate limit"
        )
        private val TRANSIENT_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "not found"
        )

        fun stripCodeFences(raw: String): String {
            var text = raw.trim()
            if (text.startsWith("```")) {
                val firstNewline = text.indexOf('\n')
                text = if (firstNewline >= 0) text.substring(firstNewline + 1) else text.removePrefix("```")
                if (text.trimEnd().endsWith("```")) {
                    text = text.trimEnd().removeSuffix("```")
                }
            }
            return text.trim()
        }

        private fun enumStringSchema(description: String, values: List<String>): JSONObject =
            JSONObject()
                .put("type", "STRING")
                .put("description", description)
                .put("enum", JSONArray(values))

        private fun stringSchema(description: String): JSONObject =
            JSONObject()
                .put("type", "STRING")
                .put("description", description)

        private fun booleanSchema(description: String): JSONObject =
            JSONObject()
                .put("type", "BOOLEAN")
                .put("description", description)

        private fun integerSchema(description: String): JSONObject =
            JSONObject()
                .put("type", "INTEGER")
                .put("description", description)

        private fun stringArraySchema(description: String): JSONObject =
            JSONObject()
                .put("type", "ARRAY")
                .put("items", JSONObject().put("type", "STRING"))
                .put("description", description)

        private fun objectSchema(properties: Map<String, JSONObject>): JSONObject {
            val propsObj = JSONObject()
            val requiredArr = JSONArray()
            properties.forEach { (name, schema) ->
                propsObj.put(name, schema)
                requiredArr.put(name)
            }
            return JSONObject()
                .put("type", "OBJECT")
                .put("properties", propsObj)
                .put("required", requiredArr)
        }

        fun buildSocraticResponseSchema(): JSONObject = objectSchema(
            linkedMapOf(
                "nextStage" to enumStringSchema(
                    description = "Next CBT Socratic state machine stage.",
                    values = listOf(
                        "INTAKE_EVENT",
                        "INTAKE_THOUGHT",
                        "INTAKE_EMOTION",
                        "DEBATE_EVIDENCE",
                        "DEBATE_UTILITY",
                        "DEBATE_WORST_CASE",
                        "DEBATE_CONCLUSION",
                        "ACTION_SEAL",
                        "COMPLETED"
                    )
                ),
                "isCompleted" to booleanSchema("True only once a concrete behavioral action has been recorded."),
                "sessionTitle" to stringSchema("Short Spanish session title (3-7 words, max 60 chars)."),
                "assistantMessage" to stringSchema("Empathetic, deep Socratic response with 2-3 layered questions (max ~175 words)."),
                "triggerEvent" to stringSchema("Summary of triggering event (A). Preserve existing if known."),
                "automaticThought" to stringSchema("Summary of automatic thought/core belief (B)."),
                "primaryEmotion" to stringSchema("Primary emotion name (e.g. Ansiedad, Culpa, Tristeza, Rabia)."),
                "initialIntensity" to integerSchema("Initial emotion intensity 0-100."),
                "evidenceSummary" to stringSchema("Summary of Debate 1: objective evidence for and against, exceptions, and distortions."),
                "utilitySummary" to stringSchema("Summary of Debate 2: hidden cost and protective function of maintaining belief."),
                "worstCaseSummary" to stringSchema("Summary of Debate 3: worst case scenario, likelihood, time zoom, and coping."),
                "userConclusion" to stringSchema("Summary of Debate 4: user's nuanced realistic alternative conclusion."),
                "finalEmotion" to stringSchema("Final emotion label after Socratic debate."),
                "finalIntensity" to integerSchema("Final emotion intensity 0-100."),
                "concreteAction" to stringSchema("Observable concrete behavioral experiment/action sealing restructuring."),
                "detectedManipulations" to stringArraySchema(
                    "Detected manipulation tactics in the user's narrative (e.g. Gaslighting: niega hechos ocurridos). Max 5 short items."
                ),
                "recommendedToolCategory" to enumStringSchema(
                    description = "Practical CBT/Psychoanalysis tool category to highlight.",
                    values = listOf("NONE", "BOUNDARIES", "IMPULSE", "BOTH", "MANIPULATION")
                ),
                "practicalToolTip" to stringSchema("Brief practical tool suggestion when relevant; empty string otherwise.")
            )
        )

        fun buildFreudResponseSchema(): JSONObject = objectSchema(
            linkedMapOf(
                "nextStage" to enumStringSchema(
                    description = "Next stage for Freud / Dra. Elena flow.",
                    values = listOf("FREUD_EXPLORE", "TCC_IMPULSE_ASSESS", "TCC_REGULATION", "COMPLETED")
                ),
                "isCompleted" to booleanSchema("True when user has committed to a concrete regulation/action step."),
                "sessionTitle" to stringSchema("Short Spanish session title (3-7 words, max 60 chars)."),
                "activeActor" to enumStringSchema(
                    description = "Current therapist speaking in assistantMessage.",
                    values = listOf("FREUD", "ELENA_TCC")
                ),
                "handoverNow" to booleanSchema("True ONLY on the exact turn Freud calmly hands over to Dra. Elena."),
                "freudFarewellMessage" to stringSchema("Calm handover message spoken by Freud when handoverNow is true; empty otherwise."),
                "assistantMessage" to stringSchema("Main response from activeActor (Freud or Dra. Elena), max ~185 words."),
                "detectedPatterns" to stringArraySchema(
                    "Detected dreams, slips, repeated phrases, or unconscious patterns (max 6 short items)."
                ),
                "defenseMechanisms" to stringArraySchema(
                    "Predominant ego defense mechanisms observed in the consultante (e.g. Racionalización: justifica para evitar culpa). Max 7 short items."
                ),
                "resistances" to stringArraySchema(
                    "Active resistances shown by the consultante (e.g. Intelectualizar el por qué para no actuar). Max 7 short items."
                ),
                "detectedManipulations" to stringArraySchema(
                    "Detected manipulation tactics described in the narrative (e.g. DARVO: invierte roles y te culpa). Max 5 short items."
                ),
                "overanalysisCount" to integerSchema("Current count of overanalysis/rumination signals (0-10)."),
                "impulseType" to enumStringSchema(
                    description = "Detected impulse regulation focus.",
                    values = listOf("NONE", "INHIBITED", "EXPLOSIVE")
                ),
                "regulationTechnique" to stringSchema("Assigned CBT self-control/boundary/impulse/anti-manipulation technique."),
                "practicalTools" to stringArraySchema(
                    "1-3 concrete practical tools/scripts recommended for boundaries, impulses, or manipulation."
                ),
                "recommendedToolCategory" to enumStringSchema(
                    description = "Practical CBT/Psychoanalysis tool category to surface in the UI.",
                    values = listOf("NONE", "BOUNDARIES", "IMPULSE", "BOTH", "MANIPULATION")
                ),
                "concreteAction" to stringSchema("Concrete action or self-control protocol the user commits to.")
            )
        )

        private fun readStreamSafely(stream: InputStream?): String {
            if (stream == null) return ""
            return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                reader.readText()
            }
        }

        private fun executeHttpsPost(
            url: String,
            apiKey: String,
            requestBody: String,
            timeoutMs: Int
        ): GeminiHttpResponse {
            val connection = (URL(url).openConnection() as HttpURLConnection)
            return try {
                connection.requestMethod = "POST"
                connection.connectTimeout = timeoutMs.coerceAtMost(15_000)
                connection.readTimeout = timeoutMs
                connection.doInput = true
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.setRequestProperty("Accept", "application/json")
                // Keep the API key strictly in the header rather than the URL query string.
                connection.setRequestProperty("x-goog-api-key", apiKey)

                val payloadBytes = requestBody.toByteArray(Charsets.UTF_8)
                connection.outputStream.use { out ->
                    out.write(payloadBytes)
                    out.flush()
                }

                val statusCode = connection.responseCode
                val body = if (statusCode in 200..299) {
                    readStreamSafely(connection.inputStream)
                } else {
                    readStreamSafely(connection.errorStream)
                }
                GeminiHttpResponse(statusCode = statusCode, body = body)
            } finally {
                connection.disconnect()
            }
        }
    }
}
