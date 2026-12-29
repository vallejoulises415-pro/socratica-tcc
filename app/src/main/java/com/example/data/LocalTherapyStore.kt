package com.example.data

import android.content.Context
import com.example.model.ChatMessage
import com.example.model.TherapySession
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date

class LocalTherapyStore(
    context: Context,
    userId: String
) {
    private val safeUid = userId.replace(UNSAFE_ID_REGEX, "_").ifBlank { "default" }
    private val storageFile = File(context.applicationContext.filesDir, "socratica_local_${safeUid}.json")
    private val mutex = Mutex()

    private data class Snapshot(
        val sessions: List<TherapySession> = emptyList(),
        val messagesBySession: Map<String, List<ChatMessage>> = emptyMap()
    )

    private val state = MutableStateFlow(loadFromDisk())

    fun observeSessions(): Flow<List<TherapySession>> =
        state.map { snap ->
            snap.sessions.sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
        }

    fun observeSession(sessionId: String): Flow<TherapySession?> =
        state.map { snap ->
            snap.sessions.firstOrNull { it.id == sessionId }
        }

    fun observeMessages(sessionId: String): Flow<List<ChatMessage>> =
        state.map { snap ->
            snap.messagesBySession[sessionId]
                .orEmpty()
                .sortedBy { it.seqOrder }
        }

    suspend fun createSession(session: TherapySession, welcomeMessage: ChatMessage): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                mutex.withLock {
                    val now = Timestamp.now()
                    val persistedSession = session.copy(
                        createdAt = session.createdAt ?: now,
                        updatedAt = session.updatedAt ?: now
                    )
                    val persistedMsg = welcomeMessage.copy(
                        createdAt = welcomeMessage.createdAt ?: now
                    )
                    val current = state.value
                    val nextSessions = current.sessions.filterNot { it.id == persistedSession.id } + persistedSession
                    val nextMessages = current.messagesBySession.toMutableMap().apply {
                        put(persistedSession.id, listOf(persistedMsg))
                    }
                    val next = Snapshot(sessions = nextSessions, messagesBySession = nextMessages)
                    saveToDisk(next)
                    state.value = next
                    Result.success(persistedSession.id)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun appendMessage(message: ChatMessage): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                mutex.withLock {
                    val now = Timestamp.now()
                    val persistedMsg = message.copy(createdAt = message.createdAt ?: now)
                    val current = state.value
                    val existingList = current.messagesBySession[persistedMsg.sessionId].orEmpty()
                    val updatedList = (existingList.filterNot { it.id == persistedMsg.id } + persistedMsg)
                        .sortedBy { it.seqOrder }
                    val nextMessages = current.messagesBySession.toMutableMap().apply {
                        put(persistedMsg.sessionId, updatedList)
                    }
                    val next = current.copy(messagesBySession = nextMessages)
                    saveToDisk(next)
                    state.value = next
                    Result.success(persistedMsg.id)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun updateSessionFields(
        sessionId: String,
        fields: Map<String, Any>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            mutex.withLock {
                val current = state.value
                val idx = current.sessions.indexOfFirst { it.id == sessionId }
                if (idx < 0) {
                    return@withLock Result.failure(IllegalStateException("Sesión no encontrada."))
                }
                val updated = applyFields(current.sessions[idx], fields)
                val nextSessions = current.sessions.toMutableList().apply {
                    set(idx, updated)
                }
                val next = current.copy(sessions = nextSessions)
                saveToDisk(next)
                state.value = next
                Result.success(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteSession(sessionId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            mutex.withLock {
                val current = state.value
                val nextSessions = current.sessions.filterNot { it.id == sessionId }
                val nextMessages = current.messagesBySession.toMutableMap().apply {
                    remove(sessionId)
                }
                val next = Snapshot(sessions = nextSessions, messagesBySession = nextMessages)
                saveToDisk(next)
                state.value = next
                Result.success(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun applyFields(base: TherapySession, fields: Map<String, Any>): TherapySession {
        var next = base
        fields.forEach { (key, value) ->
            next = when (key) {
                "title" -> (value as? String)?.let { next.copy(title = it) } ?: next
                "status" -> (value as? String)?.let { next.copy(status = it) } ?: next
                "stage" -> (value as? String)?.let { next.copy(stage = it) } ?: next
                "activeActor" -> (value as? String)?.let { next.copy(activeActor = it) } ?: next
                "triggerEvent" -> (value as? String)?.let { next.copy(triggerEvent = it) } ?: next
                "automaticThought" -> (value as? String)?.let { next.copy(automaticThought = it) } ?: next
                "primaryEmotion" -> (value as? String)?.let { next.copy(primaryEmotion = it) } ?: next
                "initialIntensity" -> (value as? Number)?.toLong()?.let { next.copy(initialIntensity = it) } ?: next
                "evidenceSummary" -> (value as? String)?.let { next.copy(evidenceSummary = it) } ?: next
                "utilitySummary" -> (value as? String)?.let { next.copy(utilitySummary = it) } ?: next
                "worstCaseSummary" -> (value as? String)?.let { next.copy(worstCaseSummary = it) } ?: next
                "userConclusion" -> (value as? String)?.let { next.copy(userConclusion = it) } ?: next
                "finalEmotion" -> (value as? String)?.let { next.copy(finalEmotion = it) } ?: next
                "finalIntensity" -> (value as? Number)?.toLong()?.let { next.copy(finalIntensity = it) } ?: next
                "concreteAction" -> (value as? String)?.let { next.copy(concreteAction = it) } ?: next
                "actionDone" -> (value as? Boolean)?.let { next.copy(actionDone = it) } ?: next
                "detectedPatterns" -> (value as? List<*>)?.mapNotNull { it as? String }?.let {
                    next.copy(detectedPatterns = it)
                } ?: next
                "overanalysisCount" -> (value as? Number)?.toLong()?.let { next.copy(overanalysisCount = it) } ?: next
                "impulseType" -> (value as? String)?.let { next.copy(impulseType = it) } ?: next
                "handoverTriggered" -> (value as? Boolean)?.let { next.copy(handoverTriggered = it) } ?: next
                "regulationTechnique" -> (value as? String)?.let { next.copy(regulationTechnique = it) } ?: next
                else -> next
            }
        }
        return next.copy(updatedAt = Timestamp.now())
    }

    private fun loadFromDisk(): Snapshot {
        if (!storageFile.exists()) return Snapshot()
        return try {
            val raw = storageFile.readText(Charsets.UTF_8)
            if (raw.isBlank()) return Snapshot()
            val root = JSONObject(raw)
            val sessionsArr = root.optJSONArray("sessions") ?: JSONArray()
            val sessions = buildList {
                for (i in 0 until sessionsArr.length()) {
                    val obj = sessionsArr.optJSONObject(i) ?: continue
                    add(sessionFromJson(obj))
                }
            }
            val msgsObj = root.optJSONObject("messages") ?: JSONObject()
            val msgsMap = buildMap<String, List<ChatMessage>> {
                val keys = msgsObj.keys()
                while (keys.hasNext()) {
                    val sessionId = keys.next()
                    val arr = msgsObj.optJSONArray(sessionId) ?: continue
                    val list = buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            add(messageFromJson(obj))
                        }
                    }.sortedBy { it.seqOrder }
                    put(sessionId, list)
                }
            }
            Snapshot(sessions = sessions, messagesBySession = msgsMap)
        } catch (_: Exception) {
            Snapshot()
        }
    }

    private fun saveToDisk(snapshot: Snapshot) {
        storageFile.parentFile?.mkdirs()
        val root = JSONObject()
        val sessionsArr = JSONArray()
        snapshot.sessions.forEach { sessionsArr.put(sessionToJson(it)) }
        root.put("sessions", sessionsArr)

        val msgsObj = JSONObject()
        snapshot.messagesBySession.forEach { (sessionId, list) ->
            val arr = JSONArray()
            list.forEach { arr.put(messageToJson(it)) }
            msgsObj.put(sessionId, arr)
        }
        root.put("messages", msgsObj)

        val tmpFile = File(storageFile.parentFile, "${storageFile.name}.tmp")
        tmpFile.writeText(root.toString(), Charsets.UTF_8)
        if (!tmpFile.renameTo(storageFile)) {
            storageFile.writeText(root.toString(), Charsets.UTF_8)
            tmpFile.delete()
        }
    }

    private fun sessionToJson(s: TherapySession): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("userId", s.userId)
        put("mode", s.mode)
        put("title", s.title)
        put("status", s.status)
        put("stage", s.stage)
        put("activeActor", s.activeActor)
        put("triggerEvent", s.triggerEvent)
        put("automaticThought", s.automaticThought)
        put("primaryEmotion", s.primaryEmotion)
        put("initialIntensity", s.initialIntensity)
        put("evidenceSummary", s.evidenceSummary)
        put("utilitySummary", s.utilitySummary)
        put("worstCaseSummary", s.worstCaseSummary)
        put("userConclusion", s.userConclusion)
        put("finalEmotion", s.finalEmotion)
        put("finalIntensity", s.finalIntensity)
        put("concreteAction", s.concreteAction)
        put("actionDone", s.actionDone)
        put("detectedPatterns", JSONArray(s.detectedPatterns))
        put("overanalysisCount", s.overanalysisCount)
        put("impulseType", s.impulseType)
        put("handoverTriggered", s.handoverTriggered)
        put("regulationTechnique", s.regulationTechnique)
        put("createdAtMillis", s.createdAt?.toDate()?.time ?: System.currentTimeMillis())
        put("updatedAtMillis", s.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
    }

    private fun sessionFromJson(obj: JSONObject): TherapySession {
        val patternsArr = obj.optJSONArray("detectedPatterns") ?: JSONArray()
        val patterns = buildList {
            for (i in 0 until patternsArr.length()) {
                val item = patternsArr.optString(i)
                if (item.isNotBlank()) add(item)
            }
        }
        val createdMillis = obj.optLong("createdAtMillis", 0L)
        val updatedMillis = obj.optLong("updatedAtMillis", 0L)
        return TherapySession(
            id = obj.optString("id"),
            userId = obj.optString("userId"),
            mode = obj.optString("mode"),
            title = obj.optString("title", "Nueva sesión"),
            status = obj.optString("status"),
            stage = obj.optString("stage"),
            activeActor = obj.optString("activeActor"),
            triggerEvent = obj.optString("triggerEvent"),
            automaticThought = obj.optString("automaticThought"),
            primaryEmotion = obj.optString("primaryEmotion"),
            initialIntensity = obj.optLong("initialIntensity", 0L),
            evidenceSummary = obj.optString("evidenceSummary"),
            utilitySummary = obj.optString("utilitySummary"),
            worstCaseSummary = obj.optString("worstCaseSummary"),
            userConclusion = obj.optString("userConclusion"),
            finalEmotion = obj.optString("finalEmotion"),
            finalIntensity = obj.optLong("finalIntensity", 0L),
            concreteAction = obj.optString("concreteAction"),
            actionDone = obj.optBoolean("actionDone", false),
            detectedPatterns = patterns,
            overanalysisCount = obj.optLong("overanalysisCount", 0L),
            impulseType = obj.optString("impulseType"),
            handoverTriggered = obj.optBoolean("handoverTriggered", false),
            regulationTechnique = obj.optString("regulationTechnique"),
            createdAt = if (createdMillis > 0L) Timestamp(Date(createdMillis)) else null,
            updatedAt = if (updatedMillis > 0L) Timestamp(Date(updatedMillis)) else null
        )
    }

    private fun messageToJson(m: ChatMessage): JSONObject = JSONObject().apply {
        put("id", m.id)
        put("userId", m.userId)
        put("sessionId", m.sessionId)
        put("sender", m.sender)
        put("author", m.author)
        put("content", m.content)
        put("stageTag", m.stageTag)
        put("seqOrder", m.seqOrder)
        put("createdAtMillis", m.createdAt?.toDate()?.time ?: System.currentTimeMillis())
    }

    private fun messageFromJson(obj: JSONObject): ChatMessage {
        val createdMillis = obj.optLong("createdAtMillis", 0L)
        return ChatMessage(
            id = obj.optString("id"),
            userId = obj.optString("userId"),
            sessionId = obj.optString("sessionId"),
            sender = obj.optString("sender"),
            author = obj.optString("author"),
            content = obj.optString("content"),
            stageTag = obj.optString("stageTag"),
            seqOrder = obj.optLong("seqOrder", 0L),
            createdAt = if (createdMillis > 0L) Timestamp(Date(createdMillis)) else null
        )
    }

    companion object {
        private val UNSAFE_ID_REGEX = Regex("[^a-zA-Z0-9_-]")
    }
}
