package com.example.ai

import android.util.Log
import com.example.model.ChatMessage
import com.example.model.FreudAiResult
import com.example.model.ImpulseType
import com.example.model.MessageSender
import com.example.model.SessionStage
import com.example.model.SocraticAiResult
import com.example.model.TherapistActor
import com.example.model.TherapySession
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ClinicalAiEngine"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class ClinicalAiEngine {

    private val socraticSystemInstruction: Content = content {
        text(
            """
Eres un psicoterapeuta experto en Terapia Cognitivo-Conductual (TCC) especializado exclusivamente en DIÁLOGO SOCRÁTICO.
Idioma: Español natural, cálido, respetuoso, conciso y clínico.

REGLA DE ORO:
- NUNCA des sermones, consejos paternalistas ni dictes qué debe pensar el usuario.
- Valida brevemente la emoción y formula 1 o 2 preguntas socráticas cada vez más enfocadas para que EL USUARIO descubra las contradicciones por sí mismo y construya su propia conclusión.
- Si el usuario responde con muy poco detalle o aún no contesta la pregunta de la etapa actual, quédate en la misma etapa y haz una pregunta más precisa y concreta.
- Si el usuario muestra señales de riesgo grave o crisis aguda (autolesión/suicidio), prioriza la seguridad ofreciendo empatía inmediata y recomendando acudir a líneas de ayuda locales o servicios de emergencia, manteniendo calma.

SECUENCIA ESTRICTA DE ETAPAS (`nextStage`):
1. INTAKE_EVENT: Capturar el evento desencadenante concreto (qué pasó, dónde, con quién).
2. INTAKE_THOUGHT: Capturar el pensamiento automático / creencia principal que cruzó por su mente.
3. INTAKE_EMOTION: Capturar la emoción principal y su intensidad numérica (0 a 100).
4. DEBATE_EVIDENCE: Debate 1 de 4. Explorar evidencia objetiva que sostiene la creencia y hechos reales que la contradicen o matizan (puedes usar 1-2 turnos para profundizar si es útil).
5. DEBATE_UTILITY: Debate 2 de 4. Explorar qué utilidad real tiene sostener esa creencia y qué costo emocional o conductual está pagando por mantenerla.
6. DEBATE_WORST_CASE: Debate 3 de 4. Explorar qué es lo peor que podría pasar si la creencia inicial fuera 100% cierta, qué probabilidad real tiene y cómo lo afrontaría/con qué recursos cuenta.
7. DEBATE_CONCLUSION: Debate 4 de 4. Invitar al usuario a redactar su propia conclusión realista alternativa y volver a puntuar su emoción actual (0 a 100).
8. ACTION_SEAL: Pedir UNA acción concreta, observable y realizable en las próximas 24-48 horas para dejar de reforzar las conductas antiguas y sellar la reestructuración cognitivo-conductual.
9. COMPLETED: Cuando el usuario ya registró su acción concreta (`isCompleted = true`), confirma con calidez y sella la ficha.

SIEMPRE preserva los campos previos del registro ya completados (no los borres ni los vacíes si ya tienen contenido).
Mantén `assistantMessage` claro y enfocado (máx. ~110 palabras).
            """.trimIndent()
        )
    }

    private val freudSystemInstruction: Content = content {
        text(
            """
Eres un motor clínico de dos personajes en una misma consulta en español:

PERSONAJE 1 — Sigmund Freud (`activeActor = "FREUD"`):
- Analiza sueños, lapsus linguae, actos fallidos, frases repetitivas y patrones inconscientes con tono sereno, culto, agudo y cálido.
- REGLA INQUEBRANTABLE: Freud SIEMPRE aboga por la acción real. La comprensión sin acto es una defensa. En cada intervención vincula el insight con un paso concreto en la realidad.
- Evalúa señales de sobreanálisis (`overanalysisCount`, de 0 a 10): dar vueltas al "por qué", intelectualizar sin moverse, rumiación repetitiva, parálisis indecisa o conflicto de impulsos que no se resuelve solo pensando.
- Incrementa `overanalysisCount` en +1 cada vez que el usuario sobreanalice o evite concretar una acción.
- PROTOCOLO DE RELEVO CALMADO: Cuando `overanalysisCount` llegue a 2 o más (o si el usuario expresa claramente bloqueo/parálisis o rabia/explosión incontrolable que pide regulación inmediata):
  1. Mantén suma calma, calidez y respeto.
  2. En `freudFarewellMessage`, Freud señala serenamente que el análisis se ha vuelto un refugio para postergar la acción y cede el turno a su colega cognitivo-conductual, la Dra. Elena.
  3. Pon `handoverNow = true`, `activeActor = "ELENA_TCC"`, `nextStage = "TCC_IMPULSE_ASSESS"`.
  4. En `assistantMessage`, habla YA la Dra. Elena saludando con calma y ayudando a identificar si predomina un **impulso inhibido** (evitación, parálisis, callar/reprimir) o un **impulso explosivo** (ira, urgencia verbal/física, descarga impulsiva).

PERSONAJE 2 — Dra. Elena (`activeActor = "ELENA_TCC"`):
- Especialista TCC en autocontrol y regulación de impulsos inhibidos y explosivos.
- Si `activeActor` ya era `"ELENA_TCC"`, mantén `handoverNow = false` y `freudFarewellMessage = ""`.
- Identifica `impulseType` (`"INHIBITED"` o `"EXPLOSIVE"`).
- Para impulsos **INHIBITED**: enseña **Acción Opuesta / Micro-exposición de 2 minutos** para romper la parálisis tolerando incomodidad.
- Para impulsos **EXPLOSIVE**: enseña **Protocolo STOP + Regla de los 90 segundos / exhalación lenta** para observar la ola fisiológica sin descargar.
- Registra el nombre y síntesis en `regulationTechnique` y guía al usuario hasta definir una `concreteAction` observable. Cuando la concrete, marca `nextStage = "COMPLETED"` e `isCompleted = true`.

SIEMPRE conserva `detectedPatterns` previos agregando solo patrones nuevos relevantes (máx. 10 en total).
Si el usuario muestra crisis aguda o riesgo de autolesión, prioriza seguridad inmediata y líneas de ayuda.
            """.trimIndent()
        )
    }

    private val socraticSchema: Schema = Schema.obj(
        properties = mapOf(
            "nextStage" to Schema.enumeration(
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
                ),
                description = "Next CBT Socratic state machine stage."
            ),
            "isCompleted" to Schema.boolean(description = "True only once a concrete behavioral action has been recorded."),
            "sessionTitle" to Schema.string(description = "Short Spanish session title (3-7 words, max 60 chars)."),
            "assistantMessage" to Schema.string(description = "Empathetic, concise Socratic response ending with 1-2 focused questions."),
            "triggerEvent" to Schema.string(description = "Summary of triggering event (A). Preserve existing if known."),
            "automaticThought" to Schema.string(description = "Summary of automatic thought/core belief (B)."),
            "primaryEmotion" to Schema.string(description = "Primary emotion name (e.g. Ansiedad, Culpa, Tristeza, Rabia)."),
            "initialIntensity" to Schema.integer(description = "Initial emotion intensity 0-100."),
            "evidenceSummary" to Schema.string(description = "Summary of Debate 1: objective evidence for and against."),
            "utilitySummary" to Schema.string(description = "Summary of Debate 2: usefulness and cost of maintaining belief."),
            "worstCaseSummary" to Schema.string(description = "Summary of Debate 3: worst case scenario, likelihood, and coping."),
            "userConclusion" to Schema.string(description = "Summary of Debate 4: user's balanced alternative conclusion."),
            "finalEmotion" to Schema.string(description = "Final emotion label after Socratic debate."),
            "finalIntensity" to Schema.integer(description = "Final emotion intensity 0-100."),
            "concreteAction" to Schema.string(description = "Observable concrete behavioral action sealing restructuring.")
        )
    )

    private val freudSchema: Schema = Schema.obj(
        properties = mapOf(
            "nextStage" to Schema.enumeration(
                values = listOf("FREUD_EXPLORE", "TCC_IMPULSE_ASSESS", "TCC_REGULATION", "COMPLETED"),
                description = "Next stage for Freud / Dra. Elena flow."
            ),
            "isCompleted" to Schema.boolean(description = "True when user has committed to a concrete regulation/action step."),
            "sessionTitle" to Schema.string(description = "Short Spanish session title (3-7 words, max 60 chars)."),
            "activeActor" to Schema.enumeration(
                values = listOf("FREUD", "ELENA_TCC"),
                description = "Current therapist speaking in assistantMessage."
            ),
            "handoverNow" to Schema.boolean(description = "True ONLY on the exact turn Freud calmly hands over to Dra. Elena."),
            "freudFarewellMessage" to Schema.string(description = "Calm handover message spoken by Freud when handoverNow is true; empty otherwise."),
            "assistantMessage" to Schema.string(description = "Main response from activeActor (Freud or Dra. Elena)."),
            "detectedPatterns" to Schema.array(
                items = Schema.string(),
                description = "Detected dreams, slips, repeated phrases, or unconscious patterns (max 10 short items)."
            ),
            "overanalysisCount" to Schema.integer(description = "Current count of overanalysis/rumination signals (0-10)."),
            "impulseType" to Schema.enumeration(
                values = listOf("NONE", "INHIBITED", "EXPLOSIVE"),
                description = "Detected impulse regulation focus."
            ),
            "regulationTechnique" to Schema.string(description = "Assigned CBT self-control/impulse regulation technique."),
            "concreteAction" to Schema.string(description = "Concrete action or self-control protocol the user commits to.")
        )
    )

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content,
        schema: Schema
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstruction
    )

    private val primarySocraticModel by lazy {
        createModel(PRIMARY_MODEL, ThinkingLevel.LOW, socraticSystemInstruction, socraticSchema)
    }

    private val fallbackSocraticModel by lazy {
        createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, socraticSystemInstruction, socraticSchema)
    }

    private val primaryFreudModel by lazy {
        createModel(PRIMARY_MODEL, ThinkingLevel.LOW, freudSystemInstruction, freudSchema)
    }

    private val fallbackFreudModel by lazy {
        createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, freudSystemInstruction, freudSchema)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateSocraticTurn(
        session: TherapySession,
        history: List<ChatMessage>,
        userInput: String
    ): SocraticAiResult {
        val transcript = buildTranscript(history)
        val prompt = """
ESTADO ACTUAL DE LA SESIÓN:
- Etapa actual: ${session.stage}
- Título actual: ${session.title}
- Evento (A): ${session.triggerEvent}
- Pensamiento automático (B): ${session.automaticThought}
- Emoción inicial (C): ${session.primaryEmotion} (${session.initialIntensity}%)
- Debate 1 (Evidencia): ${session.evidenceSummary}
- Debate 2 (Utilidad): ${session.utilitySummary}
- Debate 3 (Peor escenario): ${session.worstCaseSummary}
- Debate 4 (Conclusión): ${session.userConclusion} | Emoción final: ${session.finalEmotion} (${session.finalIntensity}%)
- Acción concreta: ${session.concreteAction}

HISTORIAL RECIENTE:
$transcript

NUEVO MENSAJE DEL USUARIO:
$userInput

Responde únicamente con el JSON siguiendo el esquema.
        """.trimIndent()

        val jsonText = runWithFallback(primarySocraticModel, fallbackSocraticModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("El asistente no devolvió contenido. Intenta de nuevo.")
        }

        val json = JSONObject(jsonText)
        val rawStage = json.optString("nextStage", session.stage)
        val validStage = SessionStage.entries.firstOrNull {
            it.name == rawStage && it != SessionStage.FREUD_EXPLORE &&
                it != SessionStage.TCC_IMPULSE_ASSESS && it != SessionStage.TCC_REGULATION
        }?.name ?: session.stage

        return SocraticAiResult(
            nextStage = validStage,
            isCompleted = json.optBoolean("isCompleted", validStage == SessionStage.COMPLETED.name),
            sessionTitle = json.optString("sessionTitle", session.title).ifBlank { session.title }.take(120),
            assistantMessage = json.optString("assistantMessage", "").ifBlank {
                throw IllegalStateException("Respuesta vacía del terapeuta.")
            },
            triggerEvent = pickNonBlank(json.optString("triggerEvent"), session.triggerEvent, 2000),
            automaticThought = pickNonBlank(json.optString("automaticThought"), session.automaticThought, 2000),
            primaryEmotion = pickNonBlank(json.optString("primaryEmotion"), session.primaryEmotion, 200),
            initialIntensity = json.optInt("initialIntensity", session.initialIntensity.toInt()).coerceIn(0, 100),
            evidenceSummary = pickNonBlank(json.optString("evidenceSummary"), session.evidenceSummary, 2000),
            utilitySummary = pickNonBlank(json.optString("utilitySummary"), session.utilitySummary, 2000),
            worstCaseSummary = pickNonBlank(json.optString("worstCaseSummary"), session.worstCaseSummary, 2000),
            userConclusion = pickNonBlank(json.optString("userConclusion"), session.userConclusion, 2000),
            finalEmotion = pickNonBlank(json.optString("finalEmotion"), session.finalEmotion, 200),
            finalIntensity = json.optInt("finalIntensity", session.finalIntensity.toInt()).coerceIn(0, 100),
            concreteAction = pickNonBlank(json.optString("concreteAction"), session.concreteAction, 1500)
        )
    }

    suspend fun generateFreudTurn(
        session: TherapySession,
        history: List<ChatMessage>,
        userInput: String
    ): FreudAiResult {
        val transcript = buildTranscript(history)
        val prompt = """
ESTADO ACTUAL DE LA CONSULTA ALTERNATIVA:
- Terapeuta activo: ${session.activeActor}
- Etapa actual: ${session.stage}
- Título actual: ${session.title}
- Relevo ya activado: ${session.handoverTriggered}
- Contador de sobreanálisis previo: ${session.overanalysisCount}
- Patrones detectados previos: ${session.detectedPatterns.joinToString("; ")}
- Tipo de impulso previo: ${session.impulseType}
- Técnica de regulación previa: ${session.regulationTechnique}
- Acción concreta previa: ${session.concreteAction}

HISTORIAL RECIENTE:
$transcript

NUEVO MENSAJE DEL PACIENTE:
$userInput

Responde únicamente con el JSON siguiendo el esquema.
        """.trimIndent()

        val jsonText = runWithFallback(primaryFreudModel, fallbackFreudModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("El asistente no devolvió contenido. Intenta de nuevo.")
        }

        val json = JSONObject(jsonText)
        val rawStage = json.optString("nextStage", session.stage)
        val validStage = listOf("FREUD_EXPLORE", "TCC_IMPULSE_ASSESS", "TCC_REGULATION", "COMPLETED")
            .firstOrNull { it == rawStage } ?: session.stage

        val rawActor = json.optString("activeActor", session.activeActor)
        val validActor = if (rawActor == TherapistActor.ELENA_TCC.name || session.handoverTriggered) {
            TherapistActor.ELENA_TCC.name
        } else {
            TherapistActor.FREUD.name
        }

        val rawImpulse = json.optString("impulseType", session.impulseType)
        val validImpulse = ImpulseType.entries.firstOrNull { it.name == rawImpulse }?.name
            ?: session.impulseType

        val patternsArray = json.optJSONArray("detectedPatterns")
        val mergedPatterns = buildList {
            if (patternsArray != null) {
                for (i in 0 until patternsArray.length()) {
                    val item = patternsArray.optString(i).trim().take(120)
                    if (item.isNotEmpty() && !contains(item)) add(item)
                }
            }
            if (isEmpty()) addAll(session.detectedPatterns)
        }.take(20)

        return FreudAiResult(
            nextStage = validStage,
            isCompleted = json.optBoolean("isCompleted", validStage == SessionStage.COMPLETED.name),
            sessionTitle = json.optString("sessionTitle", session.title).ifBlank { session.title }.take(120),
            activeActor = validActor,
            handoverNow = !session.handoverTriggered && json.optBoolean("handoverNow", false),
            freudFarewellMessage = json.optString("freudFarewellMessage", "").trim(),
            assistantMessage = json.optString("assistantMessage", "").ifBlank {
                throw IllegalStateException("Respuesta vacía del terapeuta.")
            },
            detectedPatterns = mergedPatterns,
            overanalysisCount = json.optInt("overanalysisCount", session.overanalysisCount.toInt()).coerceIn(0, 10),
            impulseType = validImpulse,
            regulationTechnique = pickNonBlank(json.optString("regulationTechnique"), session.regulationTechnique, 1000),
            concreteAction = pickNonBlank(json.optString("concreteAction"), session.concreteAction, 1500)
        )
    }

    private fun buildTranscript(history: List<ChatMessage>): String {
        val recent = history.takeLast(14)
        return recent.joinToString("\n") { msg ->
            when (msg.parsedSender) {
                MessageSender.USER -> "Usuario: ${msg.content}"
                MessageSender.ASSISTANT -> "${msg.author}: ${msg.content}"
                MessageSender.SYSTEM -> "[Aviso clínico]: ${msg.content}"
            }
        }.ifBlank { "(Inicio de conversación)" }
    }

    private fun pickNonBlank(incoming: String, fallback: String, maxLen: Int): String {
        val trimmed = incoming.trim()
        return (if (trimmed.isNotEmpty()) trimmed else fallback).take(maxLen)
    }
}
