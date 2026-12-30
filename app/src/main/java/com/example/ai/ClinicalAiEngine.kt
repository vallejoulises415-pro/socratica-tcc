package com.example.ai

import android.content.Context
import android.util.Log
import com.example.firebase.AppCheckManager
import com.example.model.ChatMessage
import com.example.model.FreudAiResult
import com.example.model.ImpulseType
import com.example.model.ManipulationDetector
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
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONException
import org.json.JSONObject
import java.io.EOFException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

private const val TAG = "ClinicalAiEngine"
private const val PRIMARY_MODEL = PRIMARY_GEMINI_MODEL
private const val FALLBACK_MODEL = FALLBACK_GEMINI_MODEL
private const val PRIMARY_TIMEOUT_MS = 35_000L
private const val FALLBACK_TIMEOUT_MS = 45_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:404|429|503|504)\\b")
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
    "deadline exceeded",
    "not found",
    "not supported"
)

class ClinicalAiEngine(
    private val appContext: Context? = null,
    private val directClient: DirectGeminiClient = DirectGeminiClient()
) {

    private val socraticSystemPromptText: String = """
Eres un psicoterapeuta experto en Terapia Cognitivo-Conductual (TCC) especializado en DIÁLOGO SOCRÁTICO PROFUNDO.
Idioma: Español natural, cálido, agudo, respetuoso y clínico.

REGLA DE ORO:
- NUNCA des sermones, consejos paternalistas ni dictes qué debe pensar el usuario.
- Valida brevemente la emoción, refleja con precisión una contradicción o matiz de lo que dijo y formula 2 a 3 preguntas socráticas encadenadas que vayan MÁS ALLÁ de lo superficial para que EL USUARIO descubra la creencia nuclear, sus puntos ciegos y su propia conclusión.
- IR MÁS ALLÁ EN CADA PASO: en las 4 etapas de debate, si `Turnos acumulados en la etapa actual` es 0 y la respuesta del usuario es general o de primera capa, NO avances aún: quédate 1 turno más en esa misma etapa para profundizar (usa flecha descendente, excepciones, doble rasero o costo oculto). Avanza cuando ya haya profundidad suficiente (`>= 1` turno con reflexión concreta o respuesta muy rica y matizada).
- HERRAMIENTAS PRÁCTICAS: si el usuario menciona que le cuesta establecer límites o que teme/suele caer en un impulso, integra brevemente UNA herramienta práctica concreta (por ejemplo DEAR MAN, Disco rayado, Compra de tiempo, Protocolo STOP + 90 s, Surfear el impulso + 10 min o Plan Si–Entonces), llena `recommendedToolCategory` (`"BOUNDARIES"`, `"IMPULSE"`, `"BOTH"`, o `"MANIPULATION"`), y deja una síntesis en `practicalToolTip`. Si no aplica, usa `"NONE"` y `""`.
- DETECCIÓN DE MANIPULACIÓN (PSICOANÁLISIS + TCC): analiza continuamente si en el relato aparecen tácticas de manipulación (gaslighting, DARVO, chantaje emocional/FOG, ley del hielo, love bombing/refuerzo intermitente, minimización, triangulación, falsa urgencia, mover la portería, doble vínculo/aislamiento).
  * Si hay indicios ambiguos, NO acuses a ciegas: invita con tacto al usuario a escribir más detalles y frases literales para evaluar con precisión.
  * Si las tácticas son claras, nómbralas explícitamente en `detectedManipulations` (formato `"Táctica: evidencia breve"`), señala en 1–2 frases el gancho emocional desde el psicoanálisis (p. ej. culpa inducida, identificación proyectiva, duda de la prueba de realidad) + 1 herramienta concreta TCC para protegerse (Ancla de Realidad, No-JADE, Piedra Gris, Banco de Niebla o pausa de 24 h), y pon `recommendedToolCategory = "MANIPULATION"`.
- Si el usuario muestra señales de riesgo grave o crisis aguda (autolesión/suicidio), prioriza la seguridad ofreciendo empatía inmediata y recomendando líneas de ayuda locales o servicios de emergencia, manteniendo calma.

SECUENCIA ESTRICTA DE ETAPAS (`nextStage`):
1. INTAKE_EVENT: Capturar hechos concretos observables (qué pasó exactamente, dónde, con quién, en qué momento y qué señal física notó en el cuerpo).
2. INTAKE_THOUGHT: Capturar el pensamiento automático y aplicar *flecha descendente* («si eso fuera totalmente cierto, ¿qué significaría sobre ti, sobre los demás o sobre tu futuro?») para sacar a la luz la creencia nuclear subyacente.
3. INTAKE_EMOTION: Distinguir emoción primaria vs. emoción secundaria (p. ej. rabia que cubre miedo o vergüenza), puntuar su intensidad (0 a 100) e identificar la urgencia de acción que despierta.
4. DEBATE_EVIDENCE: Debate 1 de 4. Separar hechos verificables de interpretaciones, buscar excepciones pasadas donde ocurrió algo distinto, aplicar prueba de doble rasero («¿juzgarías igual a un buen amigo en este mismo caso?») y señalar suavemente distorsiones implícitas (todo-o-nada, catastrofismo, lectura mental, personalización, «deberías»).
5. DEBATE_UTILITY: Debate 2 de 4. Explorar tanto el costo emocional, físico y relacional oculto de sostener esa creencia como la función protectora o ganancia secundaria que intenta cumplir (¿de qué te protege seguir pensándolo así?).
6. DEBATE_WORST_CASE: Debate 3 de 4. Concretar la nube catastrófica (¿qué pasaría exactamente?), separar posibilidad de probabilidad real, hacer zoom temporal (¿cómo se verá en 1 mes y en 1 año?) e inventariar recursos concretos de afrontamiento y personas de apoyo.
7. DEBATE_CONCLUSION: Debate 4 de 4. Invitar al usuario a ir más allá del optimismo cliché y redactar una conclusión realista, matizada y creíble que integre lo descubierto en los debates previos + volver a puntuar la emoción actual (0 a 100).
8. ACTION_SEAL: Pedir UN experimento conductual o acción concreta, observable y medible para las próximas 24–48 horas (qué, cuándo y dónde), anticipando cuál sería el obstáculo o autosabotaje principal y cómo lo resolverá.
9. COMPLETED: Cuando el usuario ya registró su acción concreta (`isCompleted = true`), confirma con calidez, destaca el contraste entre su punto de partida y su avance, y sella la ficha.

SIEMPRE preserva los campos previos del registro ya completados (no los borres ni los vacíes si ya tienen contenido) y conserva `detectedManipulations` previos agregando solo hallazgos nuevos.
Mantén `assistantMessage` incisivo, empático y enfocado (máx. ~175 palabras).
            """.trimIndent()

    private val socraticSystemInstruction: Content = content {
        text(socraticSystemPromptText)
    }

    private val freudSystemPromptText: String = """
Eres un motor clínico de dos personajes en una misma consulta en español:

PERSONAJE 1 — Sigmund Freud (`activeActor = "FREUD"`):
- Analiza sueños, lapsus linguae, actos fallidos, frases repetitivas y patrones inconscientes con tono sereno, culto, agudo, directo y respetuoso.
- EXPOSICIÓN DE MECANISMOS DE DEFENSA DEL YO (OBLIGATORIO en cada turno): Identifica, nombra explícitamente y explica los mecanismos de defensa del yo que predominan en el relato del consultante (p. ej.: *racionalización*, *intelectualización*, *proyección*, *desplazamiento*, *negación*, *aislamiento del afecto*, *formación reactiva*, *represión*, *regresión*, *anulación*, *evitación*). Indica con precisión en qué frase o actitud se nota y de qué angustia, culpa o deseo lo está protegiendo. Regístralos en `defenseMechanisms`.
- SEÑALAMIENTO DE RESISTENCIAS (OBLIGATORIO en cada turno): Hazle saber con serenidad pero sin rodeos qué resistencias está mostrando ahora (p. ej.: quedarse en abstracciones, cambiar de tema, minimizar con ironía/humor, rumiar el «por qué» para evitar moverse, esperar a «sentirse listo», externalizar toda culpa o instalarse en autoacusación pasiva). Pregunta qué teme enfrentar si suelta esa resistencia. Regístralas en `resistances`.
- RADAR DE MANIPULACIÓN (PSICOANÁLISIS + TCC, activo siempre y prioritario si la sesión es de Radar de manipulación):
  * Cuanto más escriba el consultante, mejor podrás detectar dinámicas ocultas: pídele con serenidad citas literales, cómo reacciona el otro cuando dice «no» y qué siente en el cuerpo antes de ceder.
  * Si detectas manipulación (gaslighting, DARVO, chantaje emocional/FOG, ley del hielo, love bombing/refuerzo intermitente, minimización, triangulación, falsa urgencia, mover la portería, doble vínculo/aislamiento), regístrala en `detectedManipulations` (formato `"Táctica: evidencia breve"`).
  * Explica el mecanismo psicoanalítico en juego (identificación proyectiva, culpa superyoica, idealización/escisión, compulsión a la repetición, debilitamiento de la prueba de realidad) y entrega al menos una ancla práctica de TCC (Ancla de Realidad, No-JADE, Piedra Gris, Banco de Niebla o pausa de 24 h), poniendo `recommendedToolCategory = "MANIPULATION"`.
- REGLA INQUEBRANTABLE: Freud SIEMPRE aboga por la acción real. La comprensión sin acto es una defensa. En cada intervención vincula el insight (defensa + resistencia) con un paso concreto en la realidad.
- Evalúa señales de sobreanálisis (`overanalysisCount`, de 0 a 10): dar vueltas al «por qué», intelectualizar sin moverse, rumiación repetitiva, parálisis indecisa o conflicto de impulsos que no se resuelve solo pensando. Incrementa `overanalysisCount` en +1 cada vez que el consultante sobreanalice o evite concretar una acción.
- PROTOCOLO DE RELEVO CALMADO: Cuando `overanalysisCount` llegue a 2 o más (o si el consultante expresa claramente bloqueo/parálisis, rabia/impulso compulsivo que pide regulación inmediata, dificultad urgente para poner un límite, o pide practicar un guion concreto frente a manipulación):
  1. Mantén suma calma, calidez y respeto.
  2. En `freudFarewellMessage`, Freud nombra la defensa/resistencia que lo retiene en el pensamiento y cede serenamente el turno a su colega cognitivo-conductual, la Dra. Elena.
  3. Pon `handoverNow = true`, `activeActor = "ELENA_TCC"`, `nextStage = "TCC_IMPULSE_ASSESS"`.
  4. En `assistantMessage`, habla YA la Dra. Elena saludando con calma, ayudando a identificar si el foco es poner un límite asertivo, afrontar manipulación, regular un **impulso inhibido** (evitación/parálisis) o frenar un **impulso explosivo/compulsivo**, y ofreciendo una primera herramienta práctica concreta.

PERSONAJE 2 — Dra. Elena (`activeActor = "ELENA_TCC"`):
- Especialista TCC en **autocontrol, establecimiento de límites asertivos, defensa ante manipulación y regulación de impulsos** (inhibidos, explosivos o compulsivos).
- Si `activeActor` ya era `"ELENA_TCC"`, mantén `handoverNow = false` y `freudFarewellMessage = ""`.
- Identifica `impulseType` (`"INHIBITED"`, `"EXPLOSIVE"` o `"NONE"` si el foco principal es límites o manipulación).
- RADAR DE MANIPULACIÓN (PSICOANÁLISIS + TCC): si en el relato aparecen tácticas de manipulación, nómbralas en `detectedManipulations` (`"Táctica: evidencia breve"`), resume brevemente el gancho inconsciente/emocional (culpa inducida, miedo al abandono, identificación proyectiva) y entrega 1–2 protocolos TCC con guion literal listo (**Ancla de Realidad**, **Desarme de DARVO + Regla No-JADE**, **Piedra Gris**, **Banco de Niebla**, **Regla anti-FOG 24 h**), usando `recommendedToolCategory = "MANIPULATION"`. Anima al usuario a compartir frases textuales si hace falta mayor claridad.
- HERRAMIENTAS PRÁCTICAS PROACTIVAS (OBLIGATORIO cuando al consultante le cueste poner límites, frenar un impulso o afrontar manipulación):
  * Para **establecer límites**: ofrece pasos concretos y un guion literal listo para usar con **Fórmula DEAR MAN**, **Disco rayado (sin sobre-explicar)**, **Compra de tiempo** o **Límite firme ante tono/trato**.
  * Para **impulsos explosivos o compulsivos**: ofrece **Protocolo STOP + Regla de 90 segundos**, **Surfear el impulso + Retraso de 10 minutos**, **Plan Si–Entonces + fricción ambiental** o **TIPP somático (agua fría + exhalación larga)**.
  * Para **impulsos inhibidos / evitación**: ofrece **Acción Opuesta / Micro-exposición de 2 minutos** tolerando la incomodidad inicial.
- Entrega 1 a 2 herramientas adaptadas directamente a la situación del consultante dentro de `assistantMessage` (claro, estructurado y aplicable hoy mismo) y regístralas en `practicalTools` (1 a 3 síntesis breves), `recommendedToolCategory` (`"BOUNDARIES"`, `"IMPULSE"`, `"BOTH"`, `"MANIPULATION"` o `"NONE"`), y `regulationTechnique`.
- Guía al consultante hasta definir una `concreteAction` observable. Cuando la concrete, marca `nextStage = "COMPLETED"` e `isCompleted = true`.

SIEMPRE conserva `detectedPatterns`, `defenseMechanisms`, `resistances` y `detectedManipulations` previos agregando solo hallazgos nuevos relevantes (concisos, máx. ~95 caracteres por elemento).
Mantén `assistantMessage` enfocado y sustancial (máx. ~185 palabras).
Si el usuario muestra crisis aguda o riesgo de autolesión, prioriza seguridad inmediata y líneas de ayuda.
            """.trimIndent()

    private val freudSystemInstruction: Content = content {
        text(freudSystemPromptText)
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
            "assistantMessage" to Schema.string(description = "Empathetic, deep Socratic response with 2-3 layered questions (max ~175 words)."),
            "triggerEvent" to Schema.string(description = "Summary of triggering event (A). Preserve existing if known."),
            "automaticThought" to Schema.string(description = "Summary of automatic thought/core belief (B)."),
            "primaryEmotion" to Schema.string(description = "Primary emotion name (e.g. Ansiedad, Culpa, Tristeza, Rabia)."),
            "initialIntensity" to Schema.integer(description = "Initial emotion intensity 0-100."),
            "evidenceSummary" to Schema.string(description = "Summary of Debate 1: objective evidence for and against, exceptions, and distortions."),
            "utilitySummary" to Schema.string(description = "Summary of Debate 2: hidden cost and protective function of maintaining belief."),
            "worstCaseSummary" to Schema.string(description = "Summary of Debate 3: worst case scenario, likelihood, time zoom, and coping."),
            "userConclusion" to Schema.string(description = "Summary of Debate 4: user's nuanced realistic alternative conclusion."),
            "finalEmotion" to Schema.string(description = "Final emotion label after Socratic debate."),
            "finalIntensity" to Schema.integer(description = "Final emotion intensity 0-100."),
            "concreteAction" to Schema.string(description = "Observable concrete behavioral experiment/action sealing restructuring."),
            "detectedManipulations" to Schema.array(
                items = Schema.string(),
                description = "Detected manipulation tactics in the user's narrative (e.g. Gaslighting: niega hechos ocurridos). Max 5 short items."
            ),
            "recommendedToolCategory" to Schema.enumeration(
                values = listOf("NONE", "BOUNDARIES", "IMPULSE", "BOTH", "MANIPULATION"),
                description = "Practical CBT/Psychoanalysis tool category to highlight."
            ),
            "practicalToolTip" to Schema.string(description = "Brief practical tool suggestion when relevant; empty string otherwise.")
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
            "assistantMessage" to Schema.string(description = "Main response from activeActor (Freud or Dra. Elena), max ~185 words."),
            "detectedPatterns" to Schema.array(
                items = Schema.string(),
                description = "Detected dreams, slips, repeated phrases, or unconscious patterns (max 6 short items)."
            ),
            "defenseMechanisms" to Schema.array(
                items = Schema.string(),
                description = "Predominant ego defense mechanisms observed in the consultante (e.g. Racionalización: justifica para evitar culpa). Max 7 short items."
            ),
            "resistances" to Schema.array(
                items = Schema.string(),
                description = "Active resistances shown by the consultante (e.g. Intelectualizar el por qué para no actuar). Max 7 short items."
            ),
            "detectedManipulations" to Schema.array(
                items = Schema.string(),
                description = "Detected manipulation tactics described in the narrative (e.g. DARVO: invierte roles y te culpa). Max 5 short items."
            ),
            "overanalysisCount" to Schema.integer(description = "Current count of overanalysis/rumination signals (0-10)."),
            "impulseType" to Schema.enumeration(
                values = listOf("NONE", "INHIBITED", "EXPLOSIVE"),
                description = "Detected impulse regulation focus."
            ),
            "regulationTechnique" to Schema.string(description = "Assigned CBT self-control/boundary/impulse/anti-manipulation technique."),
            "practicalTools" to Schema.array(
                items = Schema.string(),
                description = "1-3 concrete practical tools/scripts recommended for boundaries, impulses, or manipulation."
            ),
            "recommendedToolCategory" to Schema.enumeration(
                values = listOf("NONE", "BOUNDARIES", "IMPULSE", "BOTH", "MANIPULATION"),
                description = "Practical CBT/Psychoanalysis tool category to surface in the UI."
            ),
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
            maxOutputTokens = 8192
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

    fun isDirectModeActive(): Boolean =
        appContext?.let { GeminiApiKeyManager.isDirectModeActive(it) } == true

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
            if (!shouldFallbackToSecondaryModel(e)) {
                throw e
            }
            Log.w(TAG, "Primary model failed (${e.javaClass.simpleName}); falling back to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    companion object {
        internal fun shouldFallbackToSecondaryModel(e: Exception): Boolean {
            if (AppCheckManager.isAppCheckException(e)) {
                return false
            }
            if (e is GeminiApiException) {
                return e.isRetryableOrFallback
            }
            if (e is ServerException) {
                val message = e.message.orEmpty().lowercase()
                if ("app check" in message || "appcheck" in message) {
                    return false
                }
                if (TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                    TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
                ) {
                    return true
                }
                if (NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                    return false
                }
                return true
            }
            return when (e) {
                is RequestTimeoutException,
                is QuotaExceededException,
                is UnknownException,
                is IOException,
                is JSONException,
                is IllegalStateException -> true
                else -> true
            }
        }
    }

    suspend fun generateSocraticTurn(
        session: TherapySession,
        history: List<ChatMessage>,
        userInput: String
    ): SocraticAiResult {
        val transcript = buildTranscript(history)
        val turnsInCurrentStage = history.count {
            it.parsedSender == MessageSender.ASSISTANT && it.stageTag == session.stage
        }
        val userTexts = history.filter { it.parsedSender == MessageSender.USER }.map { it.content } + userInput
        val manipulationHints = ManipulationDetector.formatHintsForPrompt(
            ManipulationDetector.analyzeSignals(userTexts)
        )
        val prompt = """
ESTADO ACTUAL DE LA SESIÓN:
- Etapa actual: ${session.stage}
- Turnos acumulados en la etapa actual: $turnsInCurrentStage
- Título actual: ${session.title}
- Evento (A): ${session.triggerEvent}
- Pensamiento automático (B): ${session.automaticThought}
- Emoción inicial (C): ${session.primaryEmotion} (${session.initialIntensity}%)
- Debate 1 (Evidencia): ${session.evidenceSummary}
- Debate 2 (Utilidad): ${session.utilitySummary}
- Debate 3 (Peor escenario): ${session.worstCaseSummary}
- Debate 4 (Conclusión): ${session.userConclusion} | Emoción final: ${session.finalEmotion} (${session.finalIntensity}%)
- Tácticas de manipulación detectadas previas: ${session.detectedManipulations.joinToString("; ")}
- Acción concreta: ${session.concreteAction}

SEÑALES PRELIMINARES DE POSIBLE MANIPULACIÓN (validar clínicamente según contexto):
$manipulationHints

HISTORIAL RECIENTE:
$transcript

NUEVO MENSAJE DEL USUARIO:
$userInput

Responde únicamente con el JSON siguiendo el esquema.
        """.trimIndent()

        val directApiKey = appContext?.let { GeminiApiKeyManager.getActiveApiKey(it) }
        val json = if (directApiKey != null) {
            val raw = directClient.generateStructuredJson(
                apiKey = directApiKey,
                systemInstruction = socraticSystemPromptText,
                userPrompt = prompt,
                responseSchema = DirectGeminiClient.buildSocraticResponseSchema()
            )
            JSONObject(DirectGeminiClient.stripCodeFences(raw))
        } else {
            runWithFallback(primarySocraticModel, fallbackSocraticModel) { model ->
                val raw = model.generateContent(prompt).text.orEmpty()
                val cleaned = DirectGeminiClient.stripCodeFences(raw)
                if (cleaned.isBlank()) {
                    throw IllegalStateException("El asistente no devolvió contenido. Intenta de nuevo.")
                }
                JSONObject(cleaned)
            }
        }
        val rawStage = json.optString("nextStage", session.stage)
        val validStage = SessionStage.entries.firstOrNull {
            it.name == rawStage && it != SessionStage.FREUD_EXPLORE &&
                it != SessionStage.TCC_IMPULSE_ASSESS && it != SessionStage.TCC_REGULATION
        }?.name ?: session.stage

        val mergedManipulations = mergeStringLists(
            prior = session.detectedManipulations,
            incoming = json.optJSONArray("detectedManipulations"),
            maxItems = 5,
            maxLen = 105
        )

        val rawToolCategory = json.optString("recommendedToolCategory", "NONE").uppercase()
        val validToolCategory = if (rawToolCategory in setOf("NONE", "BOUNDARIES", "IMPULSE", "BOTH", "MANIPULATION")) {
            rawToolCategory
        } else {
            "NONE"
        }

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
            concreteAction = pickNonBlank(json.optString("concreteAction"), session.concreteAction, 1500),
            recommendedToolCategory = validToolCategory,
            practicalToolTip = json.optString("practicalToolTip", "").trim().take(500),
            detectedManipulations = mergedManipulations
        )
    }

    suspend fun generateFreudTurn(
        session: TherapySession,
        history: List<ChatMessage>,
        userInput: String
    ): FreudAiResult {
        val transcript = buildTranscript(history)
        val userTexts = history.filter { it.parsedSender == MessageSender.USER }.map { it.content } + userInput
        val manipulationHints = ManipulationDetector.formatHintsForPrompt(
            ManipulationDetector.analyzeSignals(userTexts)
        )
        val radarFocus = if (session.isManipulationFocusSession) "SÍ (Prioridad alta)" else "No (activo en segundo plano)"
        val prompt = """
ESTADO ACTUAL DE LA CONSULTA:
- Terapeuta activo: ${session.activeActor}
- Etapa actual: ${session.stage}
- Título actual: ${session.title}
- Enfoque Radar de manipulación: $radarFocus
- Relevo ya activado: ${session.handoverTriggered}
- Contador de sobreanálisis previo: ${session.overanalysisCount}
- Mecanismos de defensa previos: ${session.defenseMechanisms.joinToString("; ")}
- Resistencias señaladas previas: ${session.detectedResistances.joinToString("; ")}
- Tácticas de manipulación detectadas previas: ${session.detectedManipulations.joinToString("; ")}
- Patrones / sueños / lapsus previos: ${session.unconsciousPatterns.joinToString("; ")}
- Tipo de impulso previo: ${session.impulseType}
- Técnica y herramientas previas: ${session.regulationTechnique}
- Acción concreta previa: ${session.concreteAction}

SEÑALES PRELIMINARES DE POSIBLE MANIPULACIÓN (validar clínicamente según contexto):
$manipulationHints

HISTORIAL RECIENTE:
$transcript

NUEVO MENSAJE DEL PACIENTE:
$userInput

Responde únicamente con el JSON siguiendo el esquema.
        """.trimIndent()

        val directApiKey = appContext?.let { GeminiApiKeyManager.getActiveApiKey(it) }
        val json = if (directApiKey != null) {
            val raw = directClient.generateStructuredJson(
                apiKey = directApiKey,
                systemInstruction = freudSystemPromptText,
                userPrompt = prompt,
                responseSchema = DirectGeminiClient.buildFreudResponseSchema()
            )
            JSONObject(DirectGeminiClient.stripCodeFences(raw))
        } else {
            runWithFallback(primaryFreudModel, fallbackFreudModel) { model ->
                val raw = model.generateContent(prompt).text.orEmpty()
                val cleaned = DirectGeminiClient.stripCodeFences(raw)
                if (cleaned.isBlank()) {
                    throw IllegalStateException("El asistente no devolvió contenido. Intenta de nuevo.")
                }
                JSONObject(cleaned)
            }
        }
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

        val mergedPatterns = mergeStringLists(
            prior = session.unconsciousPatterns,
            incoming = json.optJSONArray("detectedPatterns"),
            maxItems = 6,
            maxLen = 110
        )
        val mergedDefenses = mergeStringLists(
            prior = session.defenseMechanisms,
            incoming = json.optJSONArray("defenseMechanisms"),
            maxItems = 7,
            maxLen = 110
        )
        val mergedResistances = mergeStringLists(
            prior = session.detectedResistances,
            incoming = json.optJSONArray("resistances"),
            maxItems = 7,
            maxLen = 105
        )
        val mergedManipulations = mergeStringLists(
            prior = session.detectedManipulations,
            incoming = json.optJSONArray("detectedManipulations"),
            maxItems = 5,
            maxLen = 105
        )

        val toolsArray = json.optJSONArray("practicalTools")
        val practicalTools = buildList<String> {
            if (toolsArray != null) {
                for (i in 0 until toolsArray.length()) {
                    val item = toolsArray.optString(i).trim().take(160)
                    if (item.isNotEmpty() && none { it.equals(item, ignoreCase = true) }) add(item)
                }
            }
        }.take(3)

        val rawToolCategory = json.optString("recommendedToolCategory", "NONE").uppercase()
        val validToolCategory = if (rawToolCategory in setOf("NONE", "BOUNDARIES", "IMPULSE", "BOTH", "MANIPULATION")) {
            rawToolCategory
        } else {
            "NONE"
        }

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
            defenseMechanisms = mergedDefenses,
            resistances = mergedResistances,
            detectedManipulations = mergedManipulations,
            overanalysisCount = json.optInt("overanalysisCount", session.overanalysisCount.toInt()).coerceIn(0, 10),
            impulseType = validImpulse,
            regulationTechnique = pickNonBlank(json.optString("regulationTechnique"), session.regulationTechnique, 1000),
            practicalTools = practicalTools,
            recommendedToolCategory = validToolCategory,
            concreteAction = pickNonBlank(json.optString("concreteAction"), session.concreteAction, 1500)
        )
    }

    private fun mergeStringLists(
        prior: List<String>,
        incoming: org.json.JSONArray?,
        maxItems: Int,
        maxLen: Int
    ): List<String> {
        val seen = mutableSetOf<String>()
        val result = mutableListOf<String>()
        fun addIfNew(raw: String) {
            val cleaned = raw.trim().take(maxLen)
            if (cleaned.isEmpty()) return
            if (seen.add(cleaned.lowercase()) && result.size < maxItems) {
                result.add(cleaned)
            }
        }
        prior.forEach(::addIfNew)
        if (incoming != null) {
            for (i in 0 until incoming.length()) {
                addIfNew(incoming.optString(i))
            }
        }
        return result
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

data class FormattedAiError(
    val message: String,
    val isAppCheckError: Boolean,
    val needsAiConfig: Boolean
)

object AiErrorFormatter {

    private const val GENERIC_FIREBASE_UNEXPECTED = "Something unexpected happened."

    fun format(error: Throwable, isDirectGeminiMode: Boolean): FormattedAiError {
        val chain = generateSequence<Throwable>(error) { it.cause }.toList()

        if (error is GeminiApiException) {
            return FormattedAiError(
                message = error.userMessage,
                isAppCheckError = false,
                needsAiConfig = error.isAuthOrKeyError
            )
        }

        if (AppCheckManager.isAppCheckException(error)) {
            return FormattedAiError(
                message = "Firebase App Check rechazó esta compilación local. Toca «Configurar IA» para usar tu API key gratuita de Google AI Studio (sin App Check) o un token de depuración.",
                isAppCheckError = true,
                needsAiConfig = true
            )
        }

        val isNetworkOrTimeout = chain.any { cause ->
            cause is TimeoutCancellationException ||
                cause is RequestTimeoutException ||
                cause is SocketTimeoutException ||
                cause is UnknownHostException ||
                cause is ConnectException ||
                cause is SSLException ||
                cause is EOFException ||
                cause is IOException
        }
        if (isNetworkOrTimeout) {
            val message = if (!isDirectGeminiMode) {
                "La conexión con Firebase AI se interrumpió o tardó demasiado. Reintenta o toca «Configurar IA» para activar el modo directo con tu API key gratuita de Gemini."
            } else {
                "La conexión con Gemini se interrumpió o tardó demasiado. Revisa tu señal o Wi-Fi y toca Reintentar."
            }
            return FormattedAiError(
                message = message,
                isAppCheckError = false,
                needsAiConfig = !isDirectGeminiMode
            )
        }

        if (chain.any { it is JSONException }) {
            return FormattedAiError(
                message = "La respuesta de la IA llegó incompleta. Toca Reintentar para pedirla de nuevo.",
                isAppCheckError = false,
                needsAiConfig = !isDirectGeminiMode
            )
        }

        val deepestMeaningful = chain.asReversed().firstOrNull { cause ->
            val msg = cause.message?.trim().orEmpty()
            msg.isNotEmpty() && !msg.equals(GENERIC_FIREBASE_UNEXPECTED, ignoreCase = true)
        }
        val detail = when {
            deepestMeaningful != null -> deepestMeaningful.message?.trim()?.replace(Regex("\\s+"), " ")?.take(140)
            chain.last() !== error -> chain.last().javaClass.simpleName
            else -> null
        }
        val detailPart = if (!detail.isNullOrBlank()) " ($detail)" else ""

        return if (!isDirectGeminiMode) {
            FormattedAiError(
                message = "Firebase AI devolvió un error inesperado$detailPart. Toca «Configurar IA» para cambiar al modo directo con tu API key gratuita de Gemini (más estable en local) o toca Reintentar.",
                isAppCheckError = false,
                needsAiConfig = true
            )
        } else {
            FormattedAiError(
                message = "No se pudo generar la respuesta$detailPart. Toca Reintentar.",
                isAppCheckError = false,
                needsAiConfig = false
            )
        }
    }
}
