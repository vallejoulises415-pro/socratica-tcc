package com.example.impulse.model

import java.util.UUID

enum class ImpulseSection(val labelEs: String) {
    LOOP_CBT("Bucle y TCC"),
    TOKENS("Fichas"),
    THOUGHTS("Pensamientos")
}

enum class UnderlyingDriver(
    val labelEs: String,
    val subtitleEs: String,
    val underlyingNeedHint: String
) {
    TENSION(
        labelEs = "Tensión",
        subtitleEs = "Estrés acumulado, agitación física o saturación mental",
        underlyingNeedHint = "Descarga física segura y descanso nervioso"
    ),
    PRESSURE(
        labelEs = "Presión",
        subtitleEs = "Autoexigencia, carga laboral/familiar o sensación de no poder fallar",
        underlyingNeedHint = "Alivio de exigencia, límites claros y permiso para pausar"
    ),
    UNEXPRESSED_NEED(
        labelEs = "Necesidad no expresada",
        subtitleEs = "Deseo callado de afecto, cercanía, descanso, validación o límites",
        underlyingNeedHint = "Nombrar y atender la necesidad real sin anestesiarla"
    ),
    WORRY(
        labelEs = "Preocupación",
        subtitleEs = "Incertidumbre, rumiación o miedo ante problemas pendientes",
        underlyingNeedHint = "Bajar al presente y separar preocupación de acción real"
    );

    companion object {
        fun fromRaw(raw: String?): UnderlyingDriver? =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase() }
    }
}

enum class AdaptivePathway(
    val labelEs: String,
    val shortSubtitleEs: String
) {
    SUBSTITUTION(
        labelEs = "Sustitución",
        shortSubtitleEs = "Cambiar el impulso por una acción alternativa inmediata"
    ),
    POSTPONEMENT(
        labelEs = "Postergación",
        shortSubtitleEs = "Grounding y respiración para dejar pasar el pico"
    ),
    SUBLIMATION(
        labelEs = "Sublimación",
        shortSubtitleEs = "Transformar la conducta sexual no deseada en otra deseada o vital"
    );

    companion object {
        fun fromRaw(raw: String?): AdaptivePathway =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: POSTPONEMENT
    }
}

data class BreathingPhase(
    val labelEs: String,
    val seconds: Int,
    val targetScale: Float
)

enum class BreathingPattern(
    val labelEs: String,
    val descriptionEs: String,
    val phases: List<BreathingPhase>
) {
    PHYSIOLOGICAL_SIGH(
        labelEs = "Suspiro fisiológico",
        descriptionEs = "Doble inhalación + exhalación larga para bajar activación en ~1 minuto.",
        phases = listOf(
            BreathingPhase("Inhala profundo", 3, 0.85f),
            BreathingPhase("Segunda inhalación corta", 1, 1.0f),
            BreathingPhase("Exhala lento por la boca", 6, 0.42f)
        )
    ),
    RELAX_4_7_8(
        labelEs = "4–7–8",
        descriptionEs = "Ralentiza el ritmo cardíaco y calma la urgencia física.",
        phases = listOf(
            BreathingPhase("Inhala por la nariz", 4, 1.0f),
            BreathingPhase("Sostén suave", 7, 1.0f),
            BreathingPhase("Exhala despacio", 8, 0.42f)
        )
    ),
    BOX_4_4_4_4(
        labelEs = "Caja 4–4–4–4",
        descriptionEs = "Recupera foco mental y sensación de control paso a paso.",
        phases = listOf(
            BreathingPhase("Inhala", 4, 1.0f),
            BreathingPhase("Sostén", 4, 1.0f),
            BreathingPhase("Exhala", 4, 0.42f),
            BreathingPhase("Pausa", 4, 0.42f)
        )
    )
}

enum class SobrietyDayStatus {
    SOBER,
    RELAPSE;

    companion object {
        fun fromRaw(raw: String?): SobrietyDayStatus? =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase() }
    }
}

data class TokenReward(
    val id: String = "rew_${UUID.randomUUID().toString().take(8)}",
    val title: String,
    val description: String = "",
    val costTokens: Int,
    val isCustom: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class TokenRedemption(
    val id: String = "red_${UUID.randomUUID().toString().take(8)}",
    val rewardId: String,
    val rewardTitle: String,
    val costTokens: Int,
    val redeemedAtMillis: Long = System.currentTimeMillis()
)

data class ImpulseRestructuringEntry(
    val id: String = "rst_${UUID.randomUUID().toString().take(8)}",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val impulsiveBehavior: String,
    val drivers: List<UnderlyingDriver>,
    val releaseMethods: List<String>,
    val contextNote: String = "",
    val initialIntensity: Int = 60,
    val permissionThought: String = "",
    val cbtReflectionAnswer: String = "",
    val alternativeThought: String = "",
    val chosenPathway: AdaptivePathway = AdaptivePathway.POSTPONEMENT,
    val chosenActionDetail: String = "",
    val finalIntensity: Int = 35,
    val aiAssisted: Boolean = false,
    val aiSummary: String = ""
)

data class AutomaticThoughtCycleLog(
    val id: String = "log_${UUID.randomUUID().toString().take(8)}",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val impulsiveBehavior: String,
    val momentLabel: String,
    val place: String,
    val triggerSituation: String,
    val phrasesDuringBehavior: String,
    val emotions: List<String>,
    val otherEmotion: String = "",
    val emotionIntensity: Int = 60,
    val bodySensations: List<String>,
    val otherSensation: String = "",
    val interruptionTools: List<String>,
    val otherTool: String = "",
    val whatHappenedAfter: String,
    val closingSelfTalk: String,
    val stoppedImpulse: Boolean = false,
    val aiReflection: String = ""
)

data class ImpulseModuleData(
    val targetBehavior: String = "",
    val desiredSublimationActivity: String = "",
    val customSubstitutions: List<String> = emptyList(),
    val dayStatuses: Map<String, SobrietyDayStatus> = emptyMap(),
    val bonusTokenDates: Set<String> = emptySet(),
    val claimedMilestoneDays: Set<Int> = emptySet(),
    val rewards: List<TokenReward> = ImpulseCbtCatalog.defaultRewards(),
    val redemptions: List<TokenRedemption> = emptyList(),
    val restructuringEntries: List<ImpulseRestructuringEntry> = emptyList(),
    val thoughtLogs: List<AutomaticThoughtCycleLog> = emptyList()
)

data class TokenEconomyStats(
    val currentStreakDays: Int,
    val bestStreakDays: Int,
    val totalSoberDays: Int,
    val totalRelapseDays: Int,
    val earnedTokens: Int,
    val spentTokens: Int,
    val availableTokens: Int,
    val nextMilestoneDays: Int?,
    val daysToNextMilestone: Int,
    val todayStatus: SobrietyDayStatus?
) {
    companion object {
        val MILESTONE_BONUSES: Map<Int, Int> = linkedMapOf(
            3 to 1,
            7 to 2,
            14 to 3,
            30 to 5,
            60 to 8,
            90 to 12
        )

        fun milestoneBonusFor(days: Int): Int = MILESTONE_BONUSES[days] ?: 0

        fun compute(data: ImpulseModuleData, todayKey: String): TokenEconomyStats {
            val (currentStreak, bestStreak) = ImpulseDateUtils.calculateStreaks(
                dayStatuses = data.dayStatuses,
                todayKey = todayKey
            )
            val totalSober = data.dayStatuses.values.count { it == SobrietyDayStatus.SOBER }
            val totalRelapse = data.dayStatuses.values.count { it == SobrietyDayStatus.RELAPSE }
            val milestoneBonusSum = data.claimedMilestoneDays.sumOf { milestoneBonusFor(it) }
            val earned = totalSober + data.bonusTokenDates.size + milestoneBonusSum
            val spent = data.redemptions.sumOf { it.costTokens }
            val available = (earned - spent).coerceAtLeast(0)
            val nextMilestone = MILESTONE_BONUSES.keys.firstOrNull { it > currentStreak }
            val daysToNext = if (nextMilestone != null) (nextMilestone - currentStreak).coerceAtLeast(0) else 0

            return TokenEconomyStats(
                currentStreakDays = currentStreak,
                bestStreakDays = bestStreak,
                totalSoberDays = totalSober,
                totalRelapseDays = totalRelapse,
                earnedTokens = earned,
                spentTokens = spent,
                availableTokens = available,
                nextMilestoneDays = nextMilestone,
                daysToNextMilestone = daysToNext,
                todayStatus = data.dayStatuses[todayKey]
            )
        }
    }
}
