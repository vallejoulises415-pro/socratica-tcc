package com.example.impulse.data

import android.content.Context
import com.example.impulse.model.AdaptivePathway
import com.example.impulse.model.AutomaticThoughtCycleLog
import com.example.impulse.model.ImpulseCbtCatalog
import com.example.impulse.model.ImpulseDateUtils
import com.example.impulse.model.ImpulseModuleData
import com.example.impulse.model.ImpulseRestructuringEntry
import com.example.impulse.model.SobrietyDayStatus
import com.example.impulse.model.TokenEconomyStats
import com.example.impulse.model.TokenRedemption
import com.example.impulse.model.TokenReward
import com.example.impulse.model.UnderlyingDriver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 100% local JSON persistence stored exclusively in app filesDir.
 * Never synced to Cloud Firestore or any remote server.
 */
class LocalImpulseStore(
    context: Context,
    userId: String
) {
    private val safeUid = userId.replace(UNSAFE_ID_REGEX, "_").ifBlank { "default" }
    private val storageFile = File(
        (context.applicationContext ?: context).filesDir,
        "socratica_impulse_private_${safeUid}.json"
    )
    private val mutex = Mutex()
    private val state = MutableStateFlow(loadFromDisk())

    fun observeData(): Flow<ImpulseModuleData> = state.asStateFlow()

    suspend fun updateTargetBehavior(behavior: String): Result<Unit> = mutate { current ->
        current.copy(targetBehavior = behavior.trim().take(240)) to Unit
    }

    suspend fun updateDesiredSublimation(activity: String): Result<Unit> = mutate { current ->
        current.copy(desiredSublimationActivity = activity.trim().take(300)) to Unit
    }

    suspend fun addCustomSubstitution(idea: String): Result<Unit> = mutate { current ->
        val clean = idea.trim().take(220)
        if (clean.isEmpty()) {
            return@mutate current to Unit
        }
        if (current.customSubstitutions.any { it.equals(clean, ignoreCase = true) }) {
            return@mutate current to Unit
        }
        current.copy(customSubstitutions = (listOf(clean) + current.customSubstitutions).take(25)) to Unit
    }

    suspend fun removeCustomSubstitution(idea: String): Result<Unit> = mutate { current ->
        current.copy(
            customSubstitutions = current.customSubstitutions.filterNot { it == idea }
        ) to Unit
    }

    /**
     * Saves a restructuring entry. If [awardBonusDateKey] is non-null and not yet awarded,
     * awards 1 bonus token for that date and returns true.
     */
    suspend fun saveRestructuringEntry(
        entry: ImpulseRestructuringEntry,
        awardBonusDateKey: String?
    ): Result<Boolean> = mutate { current ->
        val updatedEntries = (listOf(entry) + current.restructuringEntries.filterNot { it.id == entry.id })
            .sortedByDescending { it.createdAtMillis }
        val normalizedBehavior = current.targetBehavior.ifBlank { entry.impulsiveBehavior.trim().take(240) }
        val awardedBonus = !awardBonusDateKey.isNullOrBlank() &&
            awardBonusDateKey !in current.bonusTokenDates
        val nextBonusDates = if (awardedBonus) {
            current.bonusTokenDates + awardBonusDateKey
        } else {
            current.bonusTokenDates
        }
        val next = current.copy(
            targetBehavior = normalizedBehavior,
            restructuringEntries = updatedEntries,
            bonusTokenDates = nextBonusDates
        )
        next to awardedBonus
    }

    suspend fun deleteRestructuringEntry(entryId: String): Result<Unit> = mutate { current ->
        current.copy(
            restructuringEntries = current.restructuringEntries.filterNot { it.id == entryId }
        ) to Unit
    }

    /**
     * Sets (or clears if null) the status for [dateKey].
     * Automatically unlocks newly reached streak milestones (without duplicating bonuses).
     * Returns list of newly unlocked milestone day counts.
     */
    suspend fun setDayStatus(
        dateKey: String,
        status: SobrietyDayStatus?,
        todayKey: String = ImpulseDateUtils.todayDateKey()
    ): Result<List<Int>> = mutate { current ->
        if (ImpulseDateUtils.parseDateKey(dateKey) == null) {
            throw IllegalArgumentException("Fecha inválida: $dateKey")
        }
        val nextStatuses = current.dayStatuses.toMutableMap().apply {
            if (status == null) remove(dateKey) else put(dateKey, status)
        }
        val (_, bestStreak) = ImpulseDateUtils.calculateStreaks(nextStatuses, todayKey)
        val newlyUnlocked = TokenEconomyStats.MILESTONE_BONUSES.keys.filter { threshold ->
            bestStreak >= threshold && threshold !in current.claimedMilestoneDays
        }
        val nextClaimed = current.claimedMilestoneDays + newlyUnlocked
        val next = current.copy(
            dayStatuses = nextStatuses,
            claimedMilestoneDays = nextClaimed
        )
        next to newlyUnlocked
    }

    suspend fun addReward(
        title: String,
        description: String,
        costTokens: Int
    ): Result<Unit> = mutate { current ->
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty()) {
            throw IllegalArgumentException("Escribe un nombre para la recompensa.")
        }
        if (costTokens !in 1..365) {
            throw IllegalArgumentException("El costo debe estar entre 1 y 365 fichas.")
        }
        val reward = TokenReward(
            title = cleanTitle,
            description = description.trim().take(240),
            costTokens = costTokens,
            isCustom = true
        )
        current.copy(rewards = current.rewards + reward) to Unit
    }

    suspend fun deleteReward(rewardId: String): Result<Unit> = mutate { current ->
        current.copy(rewards = current.rewards.filterNot { it.id == rewardId }) to Unit
    }

    suspend fun redeemReward(
        rewardId: String,
        todayKey: String = ImpulseDateUtils.todayDateKey()
    ): Result<TokenRedemption> = mutate { current ->
        val reward = current.rewards.firstOrNull { it.id == rewardId }
            ?: throw IllegalStateException("Recompensa no encontrada.")
        val stats = TokenEconomyStats.compute(current, todayKey)
        if (stats.availableTokens < reward.costTokens) {
            throw IllegalStateException(
                "Necesitas ${reward.costTokens} fichas y tienes ${stats.availableTokens} disponibles."
            )
        }
        val redemption = TokenRedemption(
            rewardId = reward.id,
            rewardTitle = reward.title,
            costTokens = reward.costTokens
        )
        val next = current.copy(
            redemptions = (listOf(redemption) + current.redemptions)
                .sortedByDescending { it.redeemedAtMillis }
        )
        next to redemption
    }

    suspend fun saveThoughtLog(log: AutomaticThoughtCycleLog): Result<Unit> = mutate { current ->
        val nextLogs = (listOf(log) + current.thoughtLogs.filterNot { it.id == log.id })
            .sortedByDescending { it.createdAtMillis }
        val normalizedBehavior = current.targetBehavior.ifBlank { log.impulsiveBehavior.trim().take(240) }
        current.copy(
            targetBehavior = normalizedBehavior,
            thoughtLogs = nextLogs
        ) to Unit
    }

    suspend fun deleteThoughtLog(logId: String): Result<Unit> = mutate { current ->
        current.copy(
            thoughtLogs = current.thoughtLogs.filterNot { it.id == logId }
        ) to Unit
    }

    private suspend fun <T> mutate(
        transform: (ImpulseModuleData) -> Pair<ImpulseModuleData, T>
    ): Result<T> = withContext(Dispatchers.IO) {
        try {
            mutex.withLock {
                val current = state.value
                val (next, result) = transform(current)
                saveToDisk(next)
                state.value = next
                Result.success(result)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun loadFromDisk(): ImpulseModuleData {
        if (!storageFile.exists()) return ImpulseModuleData()
        return try {
            val raw = storageFile.readText(Charsets.UTF_8)
            if (raw.isBlank()) return ImpulseModuleData()
            val root = JSONObject(raw)

            val customSubs = jsonArrayToStrings(root.optJSONArray("customSubstitutions"))

            val statusesObj = root.optJSONObject("dayStatuses") ?: JSONObject()
            val statuses = buildMap<String, SobrietyDayStatus> {
                val keys = statusesObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val status = SobrietyDayStatus.fromRaw(statusesObj.optString(key))
                    if (status != null && ImpulseDateUtils.parseDateKey(key) != null) {
                        put(key, status)
                    }
                }
            }

            val bonusDates = jsonArrayToStrings(root.optJSONArray("bonusTokenDates")).toSet()

            val claimedArr = root.optJSONArray("claimedMilestoneDays") ?: JSONArray()
            val claimed = buildSet {
                for (i in 0 until claimedArr.length()) {
                    val value = claimedArr.optInt(i, -1)
                    if (value > 0) add(value)
                }
            }

            val rewardsArr = root.optJSONArray("rewards")
            val rewards = if (rewardsArr == null) {
                ImpulseCbtCatalog.defaultRewards()
            } else {
                buildList {
                    for (i in 0 until rewardsArr.length()) {
                        val obj = rewardsArr.optJSONObject(i) ?: continue
                        add(rewardFromJson(obj))
                    }
                }
            }

            val redemptionsArr = root.optJSONArray("redemptions") ?: JSONArray()
            val redemptions = buildList {
                for (i in 0 until redemptionsArr.length()) {
                    val obj = redemptionsArr.optJSONObject(i) ?: continue
                    add(redemptionFromJson(obj))
                }
            }.sortedByDescending { it.redeemedAtMillis }

            val restructuringArr = root.optJSONArray("restructuringEntries") ?: JSONArray()
            val restructuring = buildList {
                for (i in 0 until restructuringArr.length()) {
                    val obj = restructuringArr.optJSONObject(i) ?: continue
                    add(restructuringFromJson(obj))
                }
            }.sortedByDescending { it.createdAtMillis }

            val logsArr = root.optJSONArray("thoughtLogs") ?: JSONArray()
            val logs = buildList {
                for (i in 0 until logsArr.length()) {
                    val obj = logsArr.optJSONObject(i) ?: continue
                    add(thoughtLogFromJson(obj))
                }
            }.sortedByDescending { it.createdAtMillis }

            ImpulseModuleData(
                targetBehavior = root.optString("targetBehavior", ""),
                desiredSublimationActivity = root.optString("desiredSublimationActivity", ""),
                customSubstitutions = customSubs,
                dayStatuses = statuses,
                bonusTokenDates = bonusDates,
                claimedMilestoneDays = claimed,
                rewards = rewards,
                redemptions = redemptions,
                restructuringEntries = restructuring,
                thoughtLogs = logs
            )
        } catch (_: Exception) {
            ImpulseModuleData()
        }
    }

    private fun saveToDisk(data: ImpulseModuleData) {
        storageFile.parentFile?.mkdirs()
        val root = JSONObject().apply {
            put("targetBehavior", data.targetBehavior)
            put("desiredSublimationActivity", data.desiredSublimationActivity)
            put("customSubstitutions", JSONArray(data.customSubstitutions))

            val statusesObj = JSONObject()
            data.dayStatuses.forEach { (key, status) ->
                statusesObj.put(key, status.name)
            }
            put("dayStatuses", statusesObj)

            put("bonusTokenDates", JSONArray(data.bonusTokenDates.toList()))
            put("claimedMilestoneDays", JSONArray(data.claimedMilestoneDays.toList()))

            put(
                "rewards",
                JSONArray().apply { data.rewards.forEach { put(rewardToJson(it)) } }
            )
            put(
                "redemptions",
                JSONArray().apply { data.redemptions.forEach { put(redemptionToJson(it)) } }
            )
            put(
                "restructuringEntries",
                JSONArray().apply { data.restructuringEntries.forEach { put(restructuringToJson(it)) } }
            )
            put(
                "thoughtLogs",
                JSONArray().apply { data.thoughtLogs.forEach { put(thoughtLogToJson(it)) } }
            )
        }

        val tmpFile = File(storageFile.parentFile, "${storageFile.name}.tmp")
        tmpFile.writeText(root.toString(), Charsets.UTF_8)
        if (!tmpFile.renameTo(storageFile)) {
            storageFile.writeText(root.toString(), Charsets.UTF_8)
            tmpFile.delete()
        }
    }

    private fun jsonArrayToStrings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotEmpty()) add(item)
            }
        }
    }

    private fun rewardToJson(r: TokenReward): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("title", r.title)
        put("description", r.description)
        put("costTokens", r.costTokens)
        put("isCustom", r.isCustom)
        put("createdAtMillis", r.createdAtMillis)
    }

    private fun rewardFromJson(obj: JSONObject): TokenReward = TokenReward(
        id = obj.optString("id"),
        title = obj.optString("title"),
        description = obj.optString("description"),
        costTokens = obj.optInt("costTokens", 1).coerceAtLeast(1),
        isCustom = obj.optBoolean("isCustom", false),
        createdAtMillis = obj.optLong("createdAtMillis", 0L)
    )

    private fun redemptionToJson(r: TokenRedemption): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("rewardId", r.rewardId)
        put("rewardTitle", r.rewardTitle)
        put("costTokens", r.costTokens)
        put("redeemedAtMillis", r.redeemedAtMillis)
    }

    private fun redemptionFromJson(obj: JSONObject): TokenRedemption = TokenRedemption(
        id = obj.optString("id"),
        rewardId = obj.optString("rewardId"),
        rewardTitle = obj.optString("rewardTitle"),
        costTokens = obj.optInt("costTokens", 1).coerceAtLeast(1),
        redeemedAtMillis = obj.optLong("redeemedAtMillis", 0L)
    )

    private fun restructuringToJson(e: ImpulseRestructuringEntry): JSONObject = JSONObject().apply {
        put("id", e.id)
        put("createdAtMillis", e.createdAtMillis)
        put("impulsiveBehavior", e.impulsiveBehavior)
        put("drivers", JSONArray(e.drivers.map { it.name }))
        put("releaseMethods", JSONArray(e.releaseMethods))
        put("contextNote", e.contextNote)
        put("initialIntensity", e.initialIntensity)
        put("permissionThought", e.permissionThought)
        put("cbtReflectionAnswer", e.cbtReflectionAnswer)
        put("alternativeThought", e.alternativeThought)
        put("chosenPathway", e.chosenPathway.name)
        put("chosenActionDetail", e.chosenActionDetail)
        put("finalIntensity", e.finalIntensity)
        put("aiAssisted", e.aiAssisted)
        put("aiSummary", e.aiSummary)
    }

    private fun restructuringFromJson(obj: JSONObject): ImpulseRestructuringEntry = ImpulseRestructuringEntry(
        id = obj.optString("id"),
        createdAtMillis = obj.optLong("createdAtMillis", 0L),
        impulsiveBehavior = obj.optString("impulsiveBehavior"),
        drivers = jsonArrayToStrings(obj.optJSONArray("drivers")).mapNotNull { UnderlyingDriver.fromRaw(it) },
        releaseMethods = jsonArrayToStrings(obj.optJSONArray("releaseMethods")),
        contextNote = obj.optString("contextNote"),
        initialIntensity = obj.optInt("initialIntensity", 60).coerceIn(0, 100),
        permissionThought = obj.optString("permissionThought"),
        cbtReflectionAnswer = obj.optString("cbtReflectionAnswer"),
        alternativeThought = obj.optString("alternativeThought"),
        chosenPathway = AdaptivePathway.fromRaw(obj.optString("chosenPathway")),
        chosenActionDetail = obj.optString("chosenActionDetail"),
        finalIntensity = obj.optInt("finalIntensity", 35).coerceIn(0, 100),
        aiAssisted = obj.optBoolean("aiAssisted", false),
        aiSummary = obj.optString("aiSummary")
    )

    private fun thoughtLogToJson(l: AutomaticThoughtCycleLog): JSONObject = JSONObject().apply {
        put("id", l.id)
        put("createdAtMillis", l.createdAtMillis)
        put("impulsiveBehavior", l.impulsiveBehavior)
        put("momentLabel", l.momentLabel)
        put("place", l.place)
        put("triggerSituation", l.triggerSituation)
        put("phrasesDuringBehavior", l.phrasesDuringBehavior)
        put("emotions", JSONArray(l.emotions))
        put("otherEmotion", l.otherEmotion)
        put("emotionIntensity", l.emotionIntensity)
        put("bodySensations", JSONArray(l.bodySensations))
        put("otherSensation", l.otherSensation)
        put("interruptionTools", JSONArray(l.interruptionTools))
        put("otherTool", l.otherTool)
        put("whatHappenedAfter", l.whatHappenedAfter)
        put("closingSelfTalk", l.closingSelfTalk)
        put("stoppedImpulse", l.stoppedImpulse)
        put("aiReflection", l.aiReflection)
    }

    private fun thoughtLogFromJson(obj: JSONObject): AutomaticThoughtCycleLog = AutomaticThoughtCycleLog(
        id = obj.optString("id"),
        createdAtMillis = obj.optLong("createdAtMillis", 0L),
        impulsiveBehavior = obj.optString("impulsiveBehavior"),
        momentLabel = obj.optString("momentLabel"),
        place = obj.optString("place"),
        triggerSituation = obj.optString("triggerSituation"),
        phrasesDuringBehavior = obj.optString("phrasesDuringBehavior"),
        emotions = jsonArrayToStrings(obj.optJSONArray("emotions")),
        otherEmotion = obj.optString("otherEmotion"),
        emotionIntensity = obj.optInt("emotionIntensity", 60).coerceIn(0, 100),
        bodySensations = jsonArrayToStrings(obj.optJSONArray("bodySensations")),
        otherSensation = obj.optString("otherSensation"),
        interruptionTools = jsonArrayToStrings(obj.optJSONArray("interruptionTools")),
        otherTool = obj.optString("otherTool"),
        whatHappenedAfter = obj.optString("whatHappenedAfter"),
        closingSelfTalk = obj.optString("closingSelfTalk"),
        stoppedImpulse = obj.optBoolean("stoppedImpulse", false),
        aiReflection = obj.optString("aiReflection")
    )

    companion object {
        private val UNSAFE_ID_REGEX = Regex("[^a-zA-Z0-9_-]")
    }
}
