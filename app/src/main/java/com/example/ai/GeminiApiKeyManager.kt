package com.example.ai

import android.content.Context

const val AI_CONNECTION_PREFS_NAME = "socratica_ai_connection_prefs"
const val KEY_GEMINI_API_KEY = "gemini_api_key"
const val KEY_BACKEND_MODE = "ai_backend_mode"
const val PRIMARY_GEMINI_MODEL = "gemini-3.8-flash"
const val FALLBACK_GEMINI_MODEL = "gemini-3.5-flash-lite"

private val API_KEY_REGEX = Regex("^[A-Za-z0-9_\\-]{20,128}$")

enum class AiBackendMode {
    DIRECT_GEMINI,
    FIREBASE_AI
}

data class AiConnectionStatus(
    val mode: AiBackendMode,
    val hasSavedApiKey: Boolean,
    val maskedApiKey: String?,
    val primaryModel: String,
    val fallbackModel: String,
    val apiKeyPortalUrl: String
)

sealed interface GeminiApiKeySaveResult {
    data object Saved : GeminiApiKeySaveResult
    data class InvalidInput(val message: String) : GeminiApiKeySaveResult
}

object GeminiApiKeyManager {

    const val AI_STUDIO_API_KEY_URL = "https://aistudio.google.com/apikey"

    fun sanitizeApiKey(raw: String?): String {
        if (raw == null) return ""
        return raw.replace(Regex("\\s+"), "").trim('"', '\'')
    }

    fun isLikelyValidApiKey(key: String): Boolean {
        return API_KEY_REGEX.matches(key)
    }

    fun maskApiKey(key: String?): String? {
        if (key.isNullOrBlank()) return null
        return if (key.length <= 10) {
            "••••"
        } else {
            "${key.take(6)}…${key.takeLast(4)}"
        }
    }

    private fun prefs(context: Context) =
        (context.applicationContext ?: context)
            .getSharedPreferences(AI_CONNECTION_PREFS_NAME, Context.MODE_PRIVATE)

    fun getSavedApiKey(context: Context): String? {
        val raw = prefs(context).getString(KEY_GEMINI_API_KEY, null) ?: return null
        val clean = sanitizeApiKey(raw)
        return clean.takeIf { isLikelyValidApiKey(it) }
    }

    fun getBackendMode(context: Context): AiBackendMode {
        val storedMode = prefs(context).getString(KEY_BACKEND_MODE, null)
        if (storedMode == AiBackendMode.FIREBASE_AI.name) {
            return AiBackendMode.FIREBASE_AI
        }
        return if (getSavedApiKey(context) != null) {
            AiBackendMode.DIRECT_GEMINI
        } else {
            AiBackendMode.FIREBASE_AI
        }
    }

    fun getActiveApiKey(context: Context): String? {
        return if (getBackendMode(context) == AiBackendMode.DIRECT_GEMINI) {
            getSavedApiKey(context)
        } else {
            null
        }
    }

    fun isDirectModeActive(context: Context): Boolean {
        return getActiveApiKey(context) != null
    }

    fun saveApiKey(context: Context, rawKey: String): GeminiApiKeySaveResult {
        val clean = sanitizeApiKey(rawKey)
        if (!isLikelyValidApiKey(clean)) {
            return GeminiApiKeySaveResult.InvalidInput(
                "La API key no tiene un formato válido. Cópiala completa desde Google AI Studio (empieza con AIza…)."
            )
        }
        prefs(context).edit()
            .putString(KEY_GEMINI_API_KEY, clean)
            .putString(KEY_BACKEND_MODE, AiBackendMode.DIRECT_GEMINI.name)
            .commit()
        return GeminiApiKeySaveResult.Saved
    }

    fun setBackendMode(context: Context, mode: AiBackendMode) {
        prefs(context).edit()
            .putString(KEY_BACKEND_MODE, mode.name)
            .commit()
    }

    fun clearApiKey(context: Context) {
        prefs(context).edit()
            .remove(KEY_GEMINI_API_KEY)
            .putString(KEY_BACKEND_MODE, AiBackendMode.FIREBASE_AI.name)
            .commit()
    }

    fun getStatus(context: Context): AiConnectionStatus {
        val saved = getSavedApiKey(context)
        return AiConnectionStatus(
            mode = getBackendMode(context),
            hasSavedApiKey = saved != null,
            maskedApiKey = maskApiKey(saved),
            primaryModel = PRIMARY_GEMINI_MODEL,
            fallbackModel = FALLBACK_GEMINI_MODEL,
            apiKeyPortalUrl = AI_STUDIO_API_KEY_URL
        )
    }
}
