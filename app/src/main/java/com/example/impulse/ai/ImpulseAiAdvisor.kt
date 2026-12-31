package com.example.impulse.ai

import android.content.Context
import com.example.ai.DirectGeminiClient
import com.example.ai.GeminiApiException
import com.example.ai.GeminiApiKeyManager
import com.example.impulse.model.AutomaticThoughtCycleLog
import com.example.impulse.model.UnderlyingDriver
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

data class ImpulseAiRestructuring(
    val loopInsight: String,
    val cbtChallengeQuestions: List<String>,
    val alternativeThought: String,
    val substitutionIdeas: List<String>,
    val postponementCue: String,
    val sublimationIdea: String
)

data class ImpulseAiCycleReflection(
    val patternInsight: String,
    val cognitiveDistortionHint: String,
    val compassionateClosingPhrase: String,
    val nextTimePlan: String
)

class ImpulseAiAdvisor(
    private val appContext: Context,
    private val directClient: DirectGeminiClient = DirectGeminiClient()
) {

    fun isDirectGeminiConfigured(): Boolean =
        GeminiApiKeyManager.isDirectModeActive(appContext)

    suspend fun generatePersonalizedRestructuring(
        behavior: String,
        drivers: List<UnderlyingDriver>,
        releaseMethods: List<String>,
        contextNote: String,
        permissionThought: String,
        desiredSublimation: String
    ): Result<ImpulseAiRestructuring> {
        val apiKey = GeminiApiKeyManager.getActiveApiKey(appContext)
            ?: return Result.failure(
                IllegalStateException(
                    "No hay API key de Gemini configurada. El flujo guiado local sigue funcionando completo sin internet; puedes activar Gemini opcional en «Configurar IA»."
                )
            )

        val prompt = buildString {
            appendLine("Conducta sexual impulsiva reportada: ${behavior.ifBlank { "No especificada" }}")
            appendLine("Raíces emocionales detectadas: ${drivers.joinToString(", ") { it.labelEs }.ifBlank { "Tensión" }}")
            appendLine("Métodos actuales de descarga: ${releaseMethods.joinToString(", ").ifBlank { "No especificados" }}")
            appendLine("Contexto actual: ${contextNote.ifBlank { "Sin nota adicional" }}")
            appendLine("Pensamiento puente o permiso impulsivo: ${permissionThought.ifBlank { "No especificado" }}")
            appendLine("Actividad deseada / sublimación habitual del usuario: ${desiredSublimation.ifBlank { "Sin definir" }}")
            appendLine("Ofrece una reestructuración TCC concreta, compasiva y accionable en español.")
        }

        return try {
            val rawJson = directClient.generateStructuredJson(
                apiKey = apiKey,
                systemInstruction = RESTRUCTURING_SYSTEM_PROMPT,
                userPrompt = prompt,
                responseSchema = buildRestructuringSchema()
            )
            val json = JSONObject(rawJson)
            Result.success(
                ImpulseAiRestructuring(
                    loopInsight = json.optString("loopInsight").trim(),
                    cbtChallengeQuestions = jsonArrayToList(json.optJSONArray("cbtChallengeQuestions")).take(3),
                    alternativeThought = json.optString("alternativeThought").trim(),
                    substitutionIdeas = jsonArrayToList(json.optJSONArray("substitutionIdeas")).take(3),
                    postponementCue = json.optString("postponementCue").trim(),
                    sublimationIdea = json.optString("sublimationIdea").trim()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: GeminiApiException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "No se pudo conectar con Gemini ahora. Puedes seguir usando la guía TCC local sin conexión.",
                    e
                )
            )
        }
    }

    suspend fun generateThoughtCycleReflection(
        log: AutomaticThoughtCycleLog
    ): Result<ImpulseAiCycleReflection> {
        val apiKey = GeminiApiKeyManager.getActiveApiKey(appContext)
            ?: return Result.failure(
                IllegalStateException(
                    "No hay API key de Gemini configurada. Puedes seguir revisando tus registros en modo local o activar Gemini en «Configurar IA»."
                )
            )

        val prompt = buildString {
            appendLine("Analiza este registro de pensamientos automáticos del ciclo de impulso sexual no deseado:")
            appendLine("Estado: ${if (log.stoppedImpulse) "Detuvo el impulso" else "Episodio ocurrido y analizado"}")
            appendLine("Conducta: ${log.impulsiveBehavior}")
            appendLine("Momento: ${log.momentLabel}")
            appendLine("Lugar: ${log.place}")
            appendLine("Situación desencadenante: ${log.triggerSituation}")
            appendLine("Frases mientras la realiza: ${log.phrasesDuringBehavior}")
            val emotions = (log.emotions + listOfNotNull(log.otherEmotion.takeIf { it.isNotBlank() })).joinToString(", ")
            appendLine("Emociones (${log.emotionIntensity}/100): $emotions")
            val sensations = (log.bodySensations + listOfNotNull(log.otherSensation.takeIf { it.isNotBlank() })).joinToString(", ")
            appendLine("Sensaciones corporales: $sensations")
            val tools = (log.interruptionTools + listOfNotNull(log.otherTool.takeIf { it.isNotBlank() })).joinToString(", ")
            appendLine("Herramientas usadas para cortar: $tools")
            appendLine("Qué pasó después: ${log.whatHappenedAfter}")
            appendLine("Qué se dijo al final del ciclo: ${log.closingSelfTalk}")
        }

        return try {
            val rawJson = directClient.generateStructuredJson(
                apiKey = apiKey,
                systemInstruction = CYCLE_SYSTEM_PROMPT,
                userPrompt = prompt,
                responseSchema = buildCycleSchema()
            )
            val json = JSONObject(rawJson)
            Result.success(
                ImpulseAiCycleReflection(
                    patternInsight = json.optString("patternInsight").trim(),
                    cognitiveDistortionHint = json.optString("cognitiveDistortionHint").trim(),
                    compassionateClosingPhrase = json.optString("compassionateClosingPhrase").trim(),
                    nextTimePlan = json.optString("nextTimePlan").trim()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: GeminiApiException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "No se pudo obtener la reflexión de Gemini. Tus registros siguen guardados en local.",
                    e
                )
            )
        }
    }

    private fun jsonArrayToList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotEmpty()) add(item)
            }
        }
    }

    companion object {
        private val RESTRUCTURING_SYSTEM_PROMPT = """
            Eres un terapeuta cognitivo-conductual especializado en regulación emocional y manejo respetuoso de conductas sexuales impulsivas no deseadas.
            Idioma: Español claro, cálido, clínico y libre de culpa, juicios morales o contenido sexual explícito/gráfico.
            Tu meta es ayudar al usuario a comprender el bucle (tensión/presión/necesidad no expresada/preocupación -> método actual de descarga -> impulso),
            reestructurar el pensamiento puente y ofrecer opciones concretas para las 3 vías adaptativas:
            1) Sustitución (cambio de impulso), 2) Postergación (grounding y respiración), y 3) Sublimación (cambio hacia actividad sexual deseada, consciente y consensuada o energía vital/creativa).
            Si detectas riesgo grave de crisis o autolesión, prioriza seguridad inmediata y apoyo profesional.
        """.trimIndent()

        private val CYCLE_SYSTEM_PROMPT = """
            Eres un terapeuta cognitivo-conductual especializado en autorregistro de pensamientos automáticos e impulsos sexuales no deseados.
            Idioma: Español cálido, objetivo, compasivo y sin juicios ni lenguaje explícito.
            Identifica brevemente el patrón del ciclo (detonante -> frase -> emoción/cuerpo -> cierre), señala una posible distorsión cognitiva suave,
            propón una frase de cierre compasiva y realista (sin vergüenza tóxica) y un micro-plan Si-Entonces para la próxima vez.
            Si hay señales de crisis grave, prioriza seguridad y ayuda profesional.
        """.trimIndent()

        private fun stringSchema(description: String): JSONObject = JSONObject()
            .put("type", "STRING")
            .put("description", description)

        private fun arraySchema(description: String): JSONObject = JSONObject()
            .put("type", "ARRAY")
            .put("items", JSONObject().put("type", "STRING"))
            .put("description", description)

        private fun objectSchema(properties: Map<String, JSONObject>): JSONObject {
            val propsObj = JSONObject()
            val required = JSONArray()
            properties.forEach { (k, v) ->
                propsObj.put(k, v)
                required.put(k)
            }
            return JSONObject()
                .put("type", "OBJECT")
                .put("properties", propsObj)
                .put("required", required)
        }

        fun buildRestructuringSchema(): JSONObject = objectSchema(
            linkedMapOf(
                "loopInsight" to stringSchema("Resumen claro del bucle emocional y conductual (2-3 frases)."),
                "cbtChallengeQuestions" to arraySchema("2 a 3 preguntas TCC incisivas y compasivas."),
                "alternativeThought" to stringSchema("Un pensamiento alternativo realista y creíble."),
                "substitutionIdeas" to arraySchema("2 a 3 acciones breves de sustitución inmediata del impulso."),
                "postponementCue" to stringSchema("Indicación breve de respiración/grounding para postergar el pico."),
                "sublimationIdea" to stringSchema("Propuesta saludable de sublimación hacia actividad sexual deseada o energía vital.")
            )
        )

        fun buildCycleSchema(): JSONObject = objectSchema(
            linkedMapOf(
                "patternInsight" to stringSchema("Observación breve del patrón entre momento/lugar, frase, emoción y cuerpo."),
                "cognitiveDistortionHint" to stringSchema("Distorsión cognitiva probable descrita con tacto."),
                "compassionateClosingPhrase" to stringSchema("Frase de cierre realista y libre de culpa."),
                "nextTimePlan" to stringSchema("Plan concreto Si-Entonces para cortar antes la próxima vez.")
            )
        )
    }
}
