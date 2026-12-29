package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class SessionStartPreset {
    SOCRATIC_CBT,
    FREUD_DIVAN,
    ELENA_LIMITS_IMPULSES,
    MANIPULATION_RADAR
}

enum class SessionMode(val labelEs: String, val shortLabelEs: String) {
    SOCRATIC_CBT("Reestructuración Socrática (TCC)", "Socrática TCC"),
    FREUD_DIVAN("Diván de Freud → Relevo TCC", "Diván Freud");

    companion object {
        fun fromRaw(raw: String?): SessionMode =
            entries.firstOrNull { it.name == raw } ?: SOCRATIC_CBT
    }
}

enum class SessionStatus {
    IN_PROGRESS,
    COMPLETED;

    companion object {
        fun fromRaw(raw: String?): SessionStatus =
            entries.firstOrNull { it.name == raw } ?: IN_PROGRESS
    }
}

enum class SessionStage(val labelEs: String, val shortStep: Int) {
    INTAKE_EVENT("1. Evento desencadenante", 1),
    INTAKE_THOUGHT("2. Pensamiento automático", 2),
    INTAKE_EMOTION("3. Emoción principal", 3),
    DEBATE_EVIDENCE("Debate 1/4 · Evidencia", 4),
    DEBATE_UTILITY("Debate 2/4 · Utilidad", 5),
    DEBATE_WORST_CASE("Debate 3/4 · Peor escenario", 6),
    DEBATE_CONCLUSION("Debate 4/4 · Conclusión y ánimo", 7),
    ACTION_SEAL("Sello conductual · Acción concreta", 8),
    FREUD_EXPLORE("Exploración inconsciente orientada al acto", 1),
    TCC_IMPULSE_ASSESS("Evaluación de límites e impulso", 2),
    TCC_REGULATION("Herramientas prácticas y acción", 3),
    COMPLETED("Sesión sellada", 8);

    companion object {
        fun fromRaw(raw: String?): SessionStage =
            entries.firstOrNull { it.name == raw } ?: INTAKE_EVENT

        val cbtOrder: List<SessionStage> = listOf(
            INTAKE_EVENT,
            INTAKE_THOUGHT,
            INTAKE_EMOTION,
            DEBATE_EVIDENCE,
            DEBATE_UTILITY,
            DEBATE_WORST_CASE,
            DEBATE_CONCLUSION,
            ACTION_SEAL,
            COMPLETED
        )
    }
}

enum class TherapistActor(val displayName: String, val roleSubtitle: String) {
    SOCRATIC_CBT("Terapeuta Socrático", "TCC · Preguntas guiadas"),
    FREUD("Sigmund Freud", "Defensas, resistencias y patrones"),
    ELENA_TCC("Dra. Elena · TCC", "Límites, autocontrol e impulsos");

    companion object {
        fun fromRaw(raw: String?): TherapistActor =
            entries.firstOrNull { it.name == raw } ?: SOCRATIC_CBT
    }
}

enum class ImpulseType(val labelEs: String) {
    NONE("Sin definir"),
    INHIBITED("Impulso inhibido"),
    EXPLOSIVE("Impulso explosivo");

    companion object {
        fun fromRaw(raw: String?): ImpulseType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class MessageSender {
    USER,
    ASSISTANT,
    SYSTEM;

    companion object {
        fun fromRaw(raw: String?): MessageSender =
            entries.firstOrNull { it.name == raw } ?: ASSISTANT
    }
}

@Keep
@IgnoreExtraProperties
data class TherapySession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mode: String = SessionMode.SOCRATIC_CBT.name,
    val title: String = "Nueva sesión",
    val status: String = SessionStatus.IN_PROGRESS.name,
    val stage: String = SessionStage.INTAKE_EVENT.name,
    val activeActor: String = TherapistActor.SOCRATIC_CBT.name,
    val triggerEvent: String = "",
    val automaticThought: String = "",
    val primaryEmotion: String = "",
    val initialIntensity: Long = 0L,
    val evidenceSummary: String = "",
    val utilitySummary: String = "",
    val worstCaseSummary: String = "",
    val userConclusion: String = "",
    val finalEmotion: String = "",
    val finalIntensity: Long = 0L,
    val concreteAction: String = "",
    val actionDone: Boolean = false,
    val detectedPatterns: List<String> = emptyList(),
    val overanalysisCount: Long = 0L,
    val impulseType: String = ImpulseType.NONE.name,
    val handoverTriggered: Boolean = false,
    val regulationTechnique: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedMode: SessionMode get() = SessionMode.fromRaw(mode)
    val parsedStatus: SessionStatus get() = SessionStatus.fromRaw(status)
    val parsedStage: SessionStage get() = SessionStage.fromRaw(stage)
    val parsedActor: TherapistActor get() = TherapistActor.fromRaw(activeActor)
    val parsedImpulseType: ImpulseType get() = ImpulseType.fromRaw(impulseType)

    @get:Exclude
    val defenseMechanisms: List<String>
        get() = detectedPatterns
            .filter { it.startsWith(DEFENSE_PREFIX, ignoreCase = true) }
            .map { it.substring(DEFENSE_PREFIX.length).trim() }
            .filter { it.isNotEmpty() }

    @get:Exclude
    val detectedResistances: List<String>
        get() = detectedPatterns
            .filter { it.startsWith(RESISTANCE_PREFIX, ignoreCase = true) }
            .map { it.substring(RESISTANCE_PREFIX.length).trim() }
            .filter { it.isNotEmpty() }

    @get:Exclude
    val detectedManipulations: List<String>
        get() = detectedPatterns
            .filter { it.startsWith(MANIPULATION_PREFIX, ignoreCase = true) }
            .map { it.substring(MANIPULATION_PREFIX.length).trim() }
            .filter { it.isNotEmpty() }

    @get:Exclude
    val unconsciousPatterns: List<String>
        get() = detectedPatterns
            .filter {
                !it.startsWith(DEFENSE_PREFIX, ignoreCase = true) &&
                    !it.startsWith(RESISTANCE_PREFIX, ignoreCase = true) &&
                    !it.startsWith(MANIPULATION_PREFIX, ignoreCase = true)
            }
            .map { item ->
                if (item.startsWith(PATTERN_PREFIX, ignoreCase = true)) {
                    item.substring(PATTERN_PREFIX.length).trim()
                } else {
                    item.trim()
                }
            }
            .filter { it.isNotEmpty() }

    @get:Exclude
    val isDirectElenaSession: Boolean
        get() = parsedMode == SessionMode.FREUD_DIVAN &&
            handoverTriggered &&
            parsedActor == TherapistActor.ELENA_TCC &&
            defenseMechanisms.isEmpty() &&
            detectedResistances.isEmpty() &&
            unconsciousPatterns.isEmpty() &&
            overanalysisCount == 0L

    @get:Exclude
    val isManipulationFocusSession: Boolean
        get() = title.contains("manipulación", ignoreCase = true) ||
            title.contains("manipulacion", ignoreCase = true) ||
            detectedManipulations.isNotEmpty()

    val progressFraction: Float
        get() = when {
            parsedStatus == SessionStatus.COMPLETED -> 1f
            parsedMode == SessionMode.SOCRATIC_CBT -> {
                val idx = SessionStage.cbtOrder.indexOf(parsedStage).coerceAtLeast(0)
                (idx.toFloat() / 8f).coerceIn(0.08f, 0.96f)
            }
            else -> when (parsedStage) {
                SessionStage.FREUD_EXPLORE -> if (overanalysisCount > 0L) 0.38f else 0.2f
                SessionStage.TCC_IMPULSE_ASSESS -> 0.62f
                SessionStage.TCC_REGULATION -> 0.85f
                else -> 1f
            }
        }

    fun formatForExport(): String = if (parsedMode == SessionMode.SOCRATIC_CBT) {
        buildString {
            appendLine("=== FICHA DE REESTRUCTURACIÓN COGNITIVO-CONDUCTUAL ===")
            appendLine("Título: $title")
            appendLine("Estado: ${if (parsedStatus == SessionStatus.COMPLETED) "Sellada" else "En curso"} (${parsedStage.labelEs})")
            appendLine()
            appendLine("1. Evento desencadenante: ${triggerEvent.ifBlank { "—" }}")
            appendLine("2. Pensamiento automático / Creencia: ${automaticThought.ifBlank { "—" }}")
            appendLine("3. Emoción principal inicial: ${primaryEmotion.ifBlank { "—" }} ($initialIntensity%)")
            appendLine()
            appendLine("Debate 1 (Evidencia): ${evidenceSummary.ifBlank { "—" }}")
            appendLine("Debate 2 (Utilidad): ${utilitySummary.ifBlank { "—" }}")
            appendLine("Debate 3 (Lo peor que podría pasar): ${worstCaseSummary.ifBlank { "—" }}")
            appendLine("Debate 4 (Conclusión y ánimo final): ${userConclusion.ifBlank { "—" }} | ${finalEmotion.ifBlank { "—" }} ($finalIntensity%)")
            if (detectedManipulations.isNotEmpty()) {
                appendLine()
                appendLine("Tácticas de manipulación detectadas: ${detectedManipulations.joinToString(" · ")}")
            }
            appendLine()
            appendLine("Sello conductual (Acción concreta): ${concreteAction.ifBlank { "—" }}")
            appendLine("Acción cumplida: ${if (actionDone) "Sí" else "Pendiente"}")
        }
    } else {
        buildString {
            appendLine(
                when {
                    isDirectElenaSession -> "=== BITÁCORA TCC · LÍMITES Y CONTROL DE IMPULSOS ==="
                    isManipulationFocusSession -> "=== BITÁCORA · RADAR DE MANIPULACIÓN (PSICOANÁLISIS + TCC) ==="
                    else -> "=== BITÁCORA DIVÁN DE FREUD → REGULACIÓN TCC ==="
                }
            )
            appendLine("Título: $title")
            appendLine("Terapeuta activo: ${parsedActor.displayName}")
            if (!isDirectElenaSession) {
                appendLine("Relevo por sobreanálisis: ${if (handoverTriggered) "Activado hacia Dra. Elena (TCC)" else "No requerido"}")
                appendLine("Mecanismos de defensa del yo: ${if (defenseMechanisms.isEmpty()) "—" else defenseMechanisms.joinToString(" · ")}")
                appendLine("Resistencias señaladas: ${if (detectedResistances.isEmpty()) "—" else detectedResistances.joinToString(" · ")}")
                appendLine("Sueños / Lapsus / Patrones: ${if (unconsciousPatterns.isEmpty()) "—" else unconsciousPatterns.joinToString(" · ")}")
            }
            if (detectedManipulations.isNotEmpty() || isManipulationFocusSession) {
                appendLine("Tácticas de manipulación detectadas: ${if (detectedManipulations.isEmpty()) "—" else detectedManipulations.joinToString(" · ")}")
            }
            appendLine("Perfil de impulso: ${parsedImpulseType.labelEs}")
            appendLine("Técnica y herramientas prácticas TCC: ${regulationTechnique.ifBlank { "—" }}")
            appendLine("Acción concreta comprometida: ${concreteAction.ifBlank { "—" }}")
            appendLine("Acción cumplida: ${if (actionDone) "Sí" else "Pendiente"}")
        }
    }

    companion object {
        const val DEFENSE_PREFIX = "Defensa: "
        const val RESISTANCE_PREFIX = "Resistencia: "
        const val PATTERN_PREFIX = "Patrón: "
        const val MANIPULATION_PREFIX = "Manipulación: "

        private const val MAX_ENTRY_LENGTH = 120
        private const val MAX_PACKED_ITEMS = 20

        private fun stripCategoryPrefixes(raw: String): String {
            var clean = raw.trim()
            val prefixes = listOf(
                DEFENSE_PREFIX,
                RESISTANCE_PREFIX,
                PATTERN_PREFIX,
                MANIPULATION_PREFIX,
                "Defensa:",
                "Resistencia:",
                "Patrón:",
                "Patron:",
                "Manipulación:",
                "Manipulacion:"
            )
            var stripped = true
            while (stripped) {
                stripped = false
                for (prefix in prefixes) {
                    if (clean.startsWith(prefix, ignoreCase = true)) {
                        clean = clean.substring(prefix.length).trim()
                        stripped = true
                        break
                    }
                }
            }
            return clean
        }

        private fun formatCategoryItems(items: List<String>, prefix: String): List<String> {
            val seen = mutableSetOf<String>()
            val result = mutableListOf<String>()
            for (raw in items) {
                val stripped = stripCategoryPrefixes(raw)
                if (stripped.isEmpty()) continue
                val key = stripped.lowercase()
                if (seen.add(key)) {
                    val maxBodyLen = (MAX_ENTRY_LENGTH - prefix.length).coerceAtLeast(1)
                    result.add("$prefix${stripped.take(maxBodyLen)}".take(MAX_ENTRY_LENGTH))
                }
            }
            return result
        }

        fun packSocraticManipulations(manipulations: List<String>): List<String> =
            formatCategoryItems(manipulations, MANIPULATION_PREFIX).take(10)

        fun packFreudObservations(
            patterns: List<String>,
            defenses: List<String>,
            resistances: List<String>,
            manipulations: List<String> = emptyList()
        ): List<String> {
            val cleanDefenses = formatCategoryItems(defenses, DEFENSE_PREFIX)
            val cleanResistances = formatCategoryItems(resistances, RESISTANCE_PREFIX)
            val cleanPatterns = formatCategoryItems(patterns, PATTERN_PREFIX)
            val cleanManipulations = formatCategoryItems(manipulations, MANIPULATION_PREFIX)

            if (cleanManipulations.isEmpty()) {
                val selectedDefenses = cleanDefenses.take(7)
                val selectedResistances = cleanResistances.take(7)
                val selectedPatterns = cleanPatterns.take(6)

                val packed = mutableListOf<String>()
                packed.addAll(selectedDefenses)
                packed.addAll(selectedResistances)
                packed.addAll(selectedPatterns)

                if (packed.size < MAX_PACKED_ITEMS) {
                    val leftovers = cleanDefenses.drop(selectedDefenses.size) +
                        cleanResistances.drop(selectedResistances.size) +
                        cleanPatterns.drop(selectedPatterns.size)
                    for (item in leftovers) {
                        if (packed.size >= MAX_PACKED_ITEMS) break
                        packed.add(item)
                    }
                }
                return packed.take(MAX_PACKED_ITEMS)
            }

            val selectedManipulations = cleanManipulations.take(5)
            val selectedDefenses = cleanDefenses.take(5)
            val selectedResistances = cleanResistances.take(5)
            val selectedPatterns = cleanPatterns.take(5)

            val packed = mutableListOf<String>()
            packed.addAll(selectedManipulations)
            packed.addAll(selectedDefenses)
            packed.addAll(selectedResistances)
            packed.addAll(selectedPatterns)

            if (packed.size < MAX_PACKED_ITEMS) {
                val leftovers = cleanManipulations.drop(selectedManipulations.size) +
                    cleanDefenses.drop(selectedDefenses.size) +
                    cleanResistances.drop(selectedResistances.size) +
                    cleanPatterns.drop(selectedPatterns.size)
                for (item in leftovers) {
                    if (packed.size >= MAX_PACKED_ITEMS) break
                    packed.add(item)
                }
            }
            return packed.take(MAX_PACKED_ITEMS)
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "",
    val sender: String = MessageSender.ASSISTANT.name,
    val author: String = "",
    val content: String = "",
    val stageTag: String = "",
    val seqOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val parsedSender: MessageSender get() = MessageSender.fromRaw(sender)
}

data class SocraticAiResult(
    val nextStage: String,
    val isCompleted: Boolean,
    val sessionTitle: String,
    val assistantMessage: String,
    val triggerEvent: String,
    val automaticThought: String,
    val primaryEmotion: String,
    val initialIntensity: Int,
    val evidenceSummary: String,
    val utilitySummary: String,
    val worstCaseSummary: String,
    val userConclusion: String,
    val finalEmotion: String,
    val finalIntensity: Int,
    val concreteAction: String,
    val recommendedToolCategory: String = "NONE",
    val practicalToolTip: String = "",
    val detectedManipulations: List<String> = emptyList()
)

data class FreudAiResult(
    val nextStage: String,
    val isCompleted: Boolean,
    val sessionTitle: String,
    val activeActor: String,
    val handoverNow: Boolean,
    val freudFarewellMessage: String,
    val assistantMessage: String,
    val detectedPatterns: List<String>,
    val defenseMechanisms: List<String> = emptyList(),
    val resistances: List<String> = emptyList(),
    val detectedManipulations: List<String> = emptyList(),
    val overanalysisCount: Int,
    val impulseType: String,
    val regulationTechnique: String,
    val practicalTools: List<String> = emptyList(),
    val recommendedToolCategory: String = "NONE",
    val concreteAction: String
)
