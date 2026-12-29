package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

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
    TCC_IMPULSE_ASSESS("Evaluación de impulso", 2),
    TCC_REGULATION("Técnica de autocontrol y acción", 3),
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
    FREUD("Sigmund Freud", "Sueños, lapsus y patrones"),
    ELENA_TCC("Dra. Elena · TCC", "Autocontrol e impulsos");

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
            appendLine()
            appendLine("Sello conductual (Acción concreta): ${concreteAction.ifBlank { "—" }}")
            appendLine("Acción cumplida: ${if (actionDone) "Sí" else "Pendiente"}")
        }
    } else {
        buildString {
            appendLine("=== BITÁCORA DIVÁN DE FREUD → REGULACIÓN TCC ===")
            appendLine("Título: $title")
            appendLine("Terapeuta activo: ${parsedActor.displayName}")
            appendLine("Relevo por sobreanálisis: ${if (handoverTriggered) "Activado hacia Dra. Elena (TCC)" else "No requerido"}")
            appendLine("Patrones / sueños / lapsus: ${if (detectedPatterns.isEmpty()) "—" else detectedPatterns.joinToString(" · ")}")
            appendLine("Perfil de impulso: ${parsedImpulseType.labelEs}")
            appendLine("Técnica de autocontrol: ${regulationTechnique.ifBlank { "—" }}")
            appendLine("Acción concreta comprometida: ${concreteAction.ifBlank { "—" }}")
            appendLine("Acción cumplida: ${if (actionDone) "Sí" else "Pendiente"}")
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
    val concreteAction: String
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
    val overanalysisCount: Int,
    val impulseType: String,
    val regulationTechnique: String,
    val concreteAction: String
)
