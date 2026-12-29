package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ClinicalAiEngine
import com.example.ai.GeminiApiException
import com.example.data.TherapyRepository
import com.example.firebase.AppCheckManager
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.SessionMode
import com.example.model.SessionStage
import com.example.model.SessionStartPreset
import com.example.model.SessionStatus
import com.example.model.TherapistActor
import com.example.model.TherapySession
import com.example.model.ToolCategory
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "TherapyViewModel"

enum class AppTab {
    HOME,
    SESSIONS,
    ACTIONS
}

sealed interface SessionsUiState {
    data object Loading : SessionsUiState
    data class Success(val sessions: List<TherapySession>) : SessionsUiState
    data class Error(val message: String) : SessionsUiState
}

sealed interface ChatSendState {
    data object Idle : ChatSendState
    data class Thinking(val actorName: String) : ChatSendState
    data class Error(
        val message: String,
        val failedUserText: String,
        val isAppCheckError: Boolean = false,
        val needsAiConfig: Boolean = isAppCheckError
    ) : ChatSendState
}

@OptIn(ExperimentalCoroutinesApi::class)
class TherapyViewModel(
    private val repository: TherapyRepository,
    private val aiEngine: ClinicalAiEngine
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    private val _chatSendState = MutableStateFlow<ChatSendState>(ChatSendState.Idle)
    val chatSendState: StateFlow<ChatSendState> = _chatSendState.asStateFlow()

    private val _isCreatingSession = MutableStateFlow(false)
    val isCreatingSession: StateFlow<Boolean> = _isCreatingSession.asStateFlow()

    private val _transientBanner = MutableStateFlow<String?>(null)
    val transientBanner: StateFlow<String?> = _transientBanner.asStateFlow()

    private val _recommendedToolCategory = MutableStateFlow<ToolCategory?>(null)
    val recommendedToolCategory: StateFlow<ToolCategory?> = _recommendedToolCategory.asStateFlow()

    val sessionsState: StateFlow<SessionsUiState> = repository.observeSessions()
        .map<List<TherapySession>, SessionsUiState> { SessionsUiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            emit(SessionsUiState.Error(root.message ?: "No se pudieron cargar tus sesiones."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = SessionsUiState.Loading
        )

    val activeSession: StateFlow<TherapySession?> = _activeSessionId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(null)
            else repository.observeSession(id).catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                Log.e(TAG, "Error observing active session", error)
                emit(null)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    val activeMessages: StateFlow<List<ChatMessage>> = _activeSessionId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMessages(id).catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                Log.e(TAG, "Error observing messages", error)
                emit(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun openSession(sessionId: String) {
        _chatSendState.value = ChatSendState.Idle
        _recommendedToolCategory.value = null
        _activeSessionId.value = sessionId
    }

    fun closeChat() {
        _chatSendState.value = ChatSendState.Idle
        _recommendedToolCategory.value = null
        _activeSessionId.value = null
    }

    fun dismissBanner() {
        _transientBanner.value = null
    }

    fun dismissChatError() {
        _chatSendState.value = ChatSendState.Idle
    }

    fun createAndOpenSession(mode: SessionMode) {
        val preset = if (mode == SessionMode.SOCRATIC_CBT) {
            SessionStartPreset.SOCRATIC_CBT
        } else {
            SessionStartPreset.FREUD_DIVAN
        }
        createAndOpenSession(preset)
    }

    fun createAndOpenSession(preset: SessionStartPreset) {
        if (_isCreatingSession.value) return
        viewModelScope.launch {
            _isCreatingSession.value = true
            val result = repository.createSession(preset)
            _isCreatingSession.value = false
            result.onSuccess { sessionId ->
                _chatSendState.value = ChatSendState.Idle
                _recommendedToolCategory.value = when (preset) {
                    SessionStartPreset.ELENA_LIMITS_IMPULSES -> ToolCategory.BOUNDARIES
                    SessionStartPreset.MANIPULATION_RADAR -> ToolCategory.MANIPULATION
                    else -> null
                }
                _activeSessionId.value = sessionId
            }.onFailure { err ->
                _transientBanner.value = err.localizedMessage ?: "No se pudo crear la sesión."
            }
        }
    }

    fun sendMessage(rawText: String, alreadyPersistedUserMsg: Boolean = false) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        val session = activeSession.value ?: return
        val currentMessages = activeMessages.value
        if (session.parsedStatus == SessionStatus.COMPLETED) return
        if (_chatSendState.value is ChatSendState.Thinking) return

        viewModelScope.launch {
            val nextSeqBase = (currentMessages.maxOfOrNull { it.seqOrder } ?: 0L) + 1L
            _chatSendState.value = ChatSendState.Thinking(session.parsedActor.displayName)

            if (!alreadyPersistedUserMsg) {
                val writeUser = repository.appendMessage(
                    sessionId = session.id,
                    sender = MessageSender.USER,
                    author = "Tú",
                    content = text,
                    stageTag = session.stage,
                    seqOrder = nextSeqBase
                )
                if (writeUser.isFailure) {
                    _chatSendState.value = ChatSendState.Error(
                        writeUser.exceptionOrNull()?.localizedMessage
                            ?: "No se pudo guardar tu mensaje.",
                        failedUserText = text
                    )
                    return@launch
                }
            }

            try {
                if (session.parsedMode == SessionMode.SOCRATIC_CBT) {
                    handleSocraticTurn(session, currentMessages, text, nextSeqBase)
                } else {
                    handleFreudTurn(session, currentMessages, text, nextSeqBase)
                }
                _chatSendState.value = ChatSendState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI request timed out", e)
                _chatSendState.value = ChatSendState.Error(
                    "La respuesta tardó demasiado. Intenta reenviar.",
                    failedUserText = text
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI turn failed", e)
                if (e is GeminiApiException) {
                    _chatSendState.value = ChatSendState.Error(
                        message = e.userMessage,
                        failedUserText = text,
                        isAppCheckError = false,
                        needsAiConfig = e.isAuthOrKeyError
                    )
                } else {
                    val appCheckFailure = AppCheckManager.isAppCheckException(e)
                    val message = if (appCheckFailure) {
                        "Firebase App Check rechazó esta compilación local. Toca «Configurar IA» para usar tu API key gratuita de Google AI Studio (sin App Check) o un token de depuración."
                    } else {
                        e.localizedMessage ?: "Error al generar la respuesta terapéutica."
                    }
                    _chatSendState.value = ChatSendState.Error(
                        message = message,
                        failedUserText = text,
                        isAppCheckError = appCheckFailure,
                        needsAiConfig = appCheckFailure
                    )
                }
            }
        }
    }

    private suspend fun handleSocraticTurn(
        session: TherapySession,
        history: List<ChatMessage>,
        userText: String,
        nextSeqBase: Long
    ) {
        val ai = aiEngine.generateSocraticTurn(session, history, userText)
        val completed = ai.isCompleted || ai.nextStage == SessionStage.COMPLETED.name
        val statusStr = if (completed) SessionStatus.COMPLETED.name else SessionStatus.IN_PROGRESS.name
        val stageStr = if (completed) SessionStage.COMPLETED.name else ai.nextStage

        val botWrite = repository.appendMessage(
            sessionId = session.id,
            sender = MessageSender.ASSISTANT,
            author = TherapistActor.SOCRATIC_CBT.displayName,
            content = ai.assistantMessage,
            stageTag = stageStr,
            seqOrder = nextSeqBase + 1L
        )
        botWrite.getOrThrow()

        val parsedToolCategory = ToolCategory.fromRaw(ai.recommendedToolCategory)
        when {
            parsedToolCategory != null -> _recommendedToolCategory.value = parsedToolCategory
            ai.detectedManipulations.isNotEmpty() -> _recommendedToolCategory.value = ToolCategory.MANIPULATION
        }

        val updates = mutableMapOf<String, Any>(
            "title" to ai.sessionTitle.take(120),
            "status" to statusStr,
            "stage" to stageStr,
            "activeActor" to TherapistActor.SOCRATIC_CBT.name,
            "triggerEvent" to ai.triggerEvent.take(2000),
            "automaticThought" to ai.automaticThought.take(2000),
            "primaryEmotion" to ai.primaryEmotion.take(200),
            "initialIntensity" to ai.initialIntensity.toLong().coerceIn(0L, 100L),
            "evidenceSummary" to ai.evidenceSummary.take(2000),
            "utilitySummary" to ai.utilitySummary.take(2000),
            "worstCaseSummary" to ai.worstCaseSummary.take(2000),
            "userConclusion" to ai.userConclusion.take(2000),
            "finalEmotion" to ai.finalEmotion.take(200),
            "finalIntensity" to ai.finalIntensity.toLong().coerceIn(0L, 100L),
            "concreteAction" to ai.concreteAction.take(1500)
        )
        val packedManipulations = TherapySession.packSocraticManipulations(ai.detectedManipulations)
        if (packedManipulations.isNotEmpty() || session.detectedPatterns.isNotEmpty()) {
            updates["detectedPatterns"] = packedManipulations
        }
        repository.updateSessionFields(session.id, updates).getOrThrow()
    }

    private suspend fun handleFreudTurn(
        session: TherapySession,
        history: List<ChatMessage>,
        userText: String,
        nextSeqBase: Long
    ) {
        val ai = aiEngine.generateFreudTurn(session, history, userText)
        val completed = ai.isCompleted || ai.nextStage == SessionStage.COMPLETED.name
        val statusStr = if (completed) SessionStatus.COMPLETED.name else SessionStatus.IN_PROGRESS.name
        val stageStr = if (completed) SessionStage.COMPLETED.name else ai.nextStage
        var seqCursor = nextSeqBase + 1L

        val handoverHappened = ai.handoverNow || session.handoverTriggered

        if (ai.handoverNow && ai.freudFarewellMessage.isNotBlank()) {
            repository.appendMessage(
                sessionId = session.id,
                sender = MessageSender.ASSISTANT,
                author = TherapistActor.FREUD.displayName,
                content = ai.freudFarewellMessage,
                stageTag = SessionStage.FREUD_EXPLORE.name,
                seqOrder = seqCursor
            ).getOrThrow()
            seqCursor++

            repository.appendMessage(
                sessionId = session.id,
                sender = MessageSender.SYSTEM,
                author = "Relevo clínico",
                content = "Sigmund Freud cede la consulta con calma a la Dra. Elena (TCC · autocontrol, límites asertivos y regulación de impulsos).",
                stageTag = SessionStage.TCC_IMPULSE_ASSESS.name,
                seqOrder = seqCursor
            ).getOrThrow()
            seqCursor++
        }

        val speakingActor = TherapistActor.fromRaw(ai.activeActor)
        repository.appendMessage(
            sessionId = session.id,
            sender = MessageSender.ASSISTANT,
            author = speakingActor.displayName,
            content = ai.assistantMessage,
            stageTag = stageStr,
            seqOrder = seqCursor
        ).getOrThrow()

        val packedObservations = TherapySession.packFreudObservations(
            patterns = ai.detectedPatterns,
            defenses = ai.defenseMechanisms,
            resistances = ai.resistances,
            manipulations = ai.detectedManipulations
        )

        val formattedRegulation = buildString {
            val base = ai.regulationTechnique.trim()
            if (base.isNotEmpty()) append(base)
            val cleanTools = ai.practicalTools
                .map { it.trim() }
                .filter { it.isNotEmpty() && !base.contains(it, ignoreCase = true) }
            if (cleanTools.isNotEmpty()) {
                if (isNotEmpty()) append("\n")
                append("Herramientas: ")
                append(cleanTools.joinToString(" · "))
            }
        }.take(1000)

        val suggestedCategory = ToolCategory.fromRaw(ai.recommendedToolCategory)
            ?: when {
                ai.detectedManipulations.isNotEmpty() -> ToolCategory.MANIPULATION
                speakingActor == TherapistActor.ELENA_TCC && ai.impulseType != "NONE" -> ToolCategory.IMPULSE
                else -> null
            }
        if (suggestedCategory != null) {
            _recommendedToolCategory.value = suggestedCategory
        }

        val updates = mapOf<String, Any>(
            "title" to ai.sessionTitle.take(120),
            "status" to statusStr,
            "stage" to stageStr,
            "activeActor" to speakingActor.name,
            "detectedPatterns" to packedObservations,
            "overanalysisCount" to ai.overanalysisCount.toLong().coerceIn(0L, 10L),
            "impulseType" to ai.impulseType,
            "handoverTriggered" to handoverHappened,
            "regulationTechnique" to formattedRegulation,
            "concreteAction" to ai.concreteAction.take(1500)
        )
        repository.updateSessionFields(session.id, updates).getOrThrow()
    }

    fun retryFailedMessage() {
        val errorState = _chatSendState.value as? ChatSendState.Error ?: return
        sendMessage(errorState.failedUserText, alreadyPersistedUserMsg = true)
    }

    fun toggleActionDone(sessionId: String, done: Boolean) {
        viewModelScope.launch {
            val res = repository.toggleActionDone(sessionId, done)
            if (res.isFailure) {
                _transientBanner.value = res.exceptionOrNull()?.localizedMessage
                    ?: "No se pudo actualizar el compromiso."
            }
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            val res = repository.deleteSession(sessionId)
            res.onSuccess {
                if (_activeSessionId.value == sessionId) {
                    closeChat()
                }
            }.onFailure { err ->
                _transientBanner.value = err.localizedMessage ?: "No se pudo eliminar la sesión."
            }
        }
    }
}
