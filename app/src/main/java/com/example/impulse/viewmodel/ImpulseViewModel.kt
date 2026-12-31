package com.example.impulse.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.impulse.ai.ImpulseAiAdvisor
import com.example.impulse.ai.ImpulseAiCycleReflection
import com.example.impulse.ai.ImpulseAiRestructuring
import com.example.impulse.data.ImpulsePrivacyManager
import com.example.impulse.data.LocalImpulseStore
import com.example.impulse.model.AutomaticThoughtCycleLog
import com.example.impulse.model.ImpulseCbtCatalog
import com.example.impulse.model.ImpulseDateUtils
import com.example.impulse.model.ImpulseModuleData
import com.example.impulse.model.ImpulseRestructuringEntry
import com.example.impulse.model.ImpulseSection
import com.example.impulse.model.SobrietyDayStatus
import com.example.impulse.model.ThoughtPatternSummary
import com.example.impulse.model.TokenEconomyStats
import com.example.impulse.model.UnderlyingDriver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ImpulseAiUiState<out T> {
    data object Idle : ImpulseAiUiState<Nothing>
    data object Loading : ImpulseAiUiState<Nothing>
    data class Success<T>(val data: T) : ImpulseAiUiState<T>
    data class Error(val message: String, val needsConfig: Boolean = false) : ImpulseAiUiState<Nothing>
}

class ImpulseViewModel(
    private val store: LocalImpulseStore,
    private val privacyManager: ImpulsePrivacyManager,
    private val aiAdvisor: ImpulseAiAdvisor,
    private val todayProvider: () -> String = { ImpulseDateUtils.todayDateKey() }
) : ViewModel() {

    val data: StateFlow<ImpulseModuleData> = store.observeData()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = ImpulseModuleData()
        )

    val stats: StateFlow<TokenEconomyStats> = data
        .map { moduleData -> TokenEconomyStats.compute(moduleData, todayProvider()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = TokenEconomyStats.compute(ImpulseModuleData(), todayProvider())
        )

    val patternSummary: StateFlow<ThoughtPatternSummary?> = data
        .map { moduleData -> ImpulseCbtCatalog.analyzeThoughtPatterns(moduleData.thoughtLogs) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    private val _selectedSection = MutableStateFlow(ImpulseSection.LOOP_CBT)
    val selectedSection: StateFlow<ImpulseSection> = _selectedSection.asStateFlow()

    private val _isPinEnabled = MutableStateFlow(privacyManager.isPinEnabled())
    val isPinEnabled: StateFlow<Boolean> = _isPinEnabled.asStateFlow()

    private val _isLocked = MutableStateFlow(privacyManager.isPinEnabled())
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _discreetMode = MutableStateFlow(privacyManager.isDiscreetModeEnabled())
    val discreetMode: StateFlow<Boolean> = _discreetMode.asStateFlow()

    private val _aiRestructuringState =
        MutableStateFlow<ImpulseAiUiState<ImpulseAiRestructuring>>(ImpulseAiUiState.Idle)
    val aiRestructuringState: StateFlow<ImpulseAiUiState<ImpulseAiRestructuring>> =
        _aiRestructuringState.asStateFlow()

    private val _aiCycleState =
        MutableStateFlow<ImpulseAiUiState<ImpulseAiCycleReflection>>(ImpulseAiUiState.Idle)
    val aiCycleState: StateFlow<ImpulseAiUiState<ImpulseAiCycleReflection>> =
        _aiCycleState.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _prefillThoughtLogFromRelapse = MutableStateFlow(false)
    val prefillThoughtLogFromRelapse: StateFlow<Boolean> = _prefillThoughtLogFromRelapse.asStateFlow()

    fun currentTodayKey(): String = todayProvider()

    fun selectSection(section: ImpulseSection) {
        _selectedSection.value = section
    }

    fun dismissBanner() {
        _bannerMessage.value = null
    }

    fun openThoughtLogFromRelapse() {
        _prefillThoughtLogFromRelapse.value = true
        _selectedSection.value = ImpulseSection.THOUGHTS
    }

    fun consumeRelapsePrefill() {
        _prefillThoughtLogFromRelapse.value = false
    }

    fun unlockWithPin(rawPin: String): Boolean {
        val ok = privacyManager.verifyPin(rawPin)
        if (ok) {
            _isLocked.value = false
        }
        return ok
    }

    fun lockNowIfPinEnabled() {
        if (_isPinEnabled.value) {
            _isLocked.value = true
        }
    }

    fun setPin(rawPin: String): Result<Unit> {
        val res = privacyManager.setPin(rawPin)
        if (res.isSuccess) {
            _isPinEnabled.value = true
            _isLocked.value = false
            _bannerMessage.value = "PIN de privacidad activado en este dispositivo."
        }
        return res
    }

    fun verifyCurrentPin(rawPin: String): Boolean = privacyManager.verifyPin(rawPin)

    fun clearPin() {
        privacyManager.clearPin()
        _isPinEnabled.value = false
        _isLocked.value = false
        _bannerMessage.value = "PIN desactivado."
    }

    fun setDiscreetMode(enabled: Boolean) {
        privacyManager.setDiscreetMode(enabled)
        _discreetMode.value = enabled
        _bannerMessage.value = if (enabled) {
            "Modo discreto activado."
        } else {
            "Modo discreto desactivado."
        }
    }

    fun updateTargetBehavior(behavior: String) {
        viewModelScope.launch {
            val res = store.updateTargetBehavior(behavior)
            res.onSuccess {
                _bannerMessage.value = "Conducta objetivo guardada en local."
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "No se pudo guardar la conducta."
            }
        }
    }

    fun updateDesiredSublimation(activity: String) {
        viewModelScope.launch {
            val res = store.updateDesiredSublimation(activity)
            res.onSuccess {
                _bannerMessage.value = "Tu meta de sublimación quedó guardada."
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "No se pudo guardar la sublimación."
            }
        }
    }

    fun addCustomSubstitution(idea: String) {
        viewModelScope.launch {
            store.addCustomSubstitution(idea).onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "No se pudo agregar la sustitución."
            }
        }
    }

    fun removeCustomSubstitution(idea: String) {
        viewModelScope.launch {
            store.removeCustomSubstitution(idea)
        }
    }

    fun saveRestructuringEntry(
        entry: ImpulseRestructuringEntry,
        onSaved: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            val res = store.saveRestructuringEntry(entry, awardBonusDateKey = todayProvider())
            res.onSuccess { awardedBonus ->
                _bannerMessage.value = if (awardedBonus) {
                    "Intervención TCC guardada. ¡Ganaste +1 ficha bonus hoy!"
                } else {
                    "Intervención TCC guardada en tu historial local."
                }
                onSaved?.invoke()
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "No se pudo guardar la intervención."
            }
        }
    }

    fun deleteRestructuringEntry(entryId: String) {
        viewModelScope.launch {
            store.deleteRestructuringEntry(entryId)
        }
    }

    fun setDayStatus(dateKey: String, status: SobrietyDayStatus?) {
        viewModelScope.launch {
            val today = todayProvider()
            val res = store.setDayStatus(dateKey = dateKey, status = status, todayKey = today)
            res.onSuccess { newlyUnlockedMilestones ->
                _bannerMessage.value = when {
                    newlyUnlockedMilestones.isNotEmpty() -> {
                        val best = newlyUnlockedMilestones.max()
                        val bonus = TokenEconomyStats.milestoneBonusFor(best)
                        "¡Hito de $best días alcanzado! Ganaste +$bonus fichas extra."
                    }
                    status == SobrietyDayStatus.SOBER && dateKey == today ->
                        "Día sobrio registrado (+1 ficha). Sigue un día a la vez."
                    status == SobrietyDayStatus.RELAPSE ->
                        "Tropiezo registrado sin culpa. Tus fichas ganadas siguen intactas."
                    status == null ->
                        "Marca del día eliminada."
                    else ->
                        "Calendario actualizado."
                }
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "No se pudo actualizar el día."
            }
        }
    }

    fun addReward(title: String, description: String, costTokens: Int, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val res = store.addReward(title, description, costTokens)
            res.onSuccess {
                _bannerMessage.value = "Recompensa añadida a tu economía de fichas."
                onSuccess()
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "No se pudo añadir la recompensa."
            }
        }
    }

    fun deleteReward(rewardId: String) {
        viewModelScope.launch {
            store.deleteReward(rewardId)
        }
    }

    fun redeemReward(rewardId: String) {
        viewModelScope.launch {
            val res = store.redeemReward(rewardId, todayKey = todayProvider())
            res.onSuccess { redemption ->
                _bannerMessage.value = "Canjeaste «${redemption.rewardTitle}» por ${redemption.costTokens} fichas."
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "No se pudo canjear la recompensa."
            }
        }
    }

    fun saveThoughtLog(log: AutomaticThoughtCycleLog, onSaved: (() -> Unit)? = null) {
        viewModelScope.launch {
            val res = store.saveThoughtLog(log)
            res.onSuccess {
                _bannerMessage.value = "Registro de pensamientos automáticos guardado en local."
                onSaved?.invoke()
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "No se pudo guardar el registro."
            }
        }
    }

    fun deleteThoughtLog(logId: String) {
        viewModelScope.launch {
            store.deleteThoughtLog(logId)
        }
    }

    fun clearAiRestructuringState() {
        _aiRestructuringState.value = ImpulseAiUiState.Idle
    }

    fun clearAiCycleState() {
        _aiCycleState.value = ImpulseAiUiState.Idle
    }

    fun requestAiRestructuring(
        behavior: String,
        drivers: List<UnderlyingDriver>,
        releaseMethods: List<String>,
        contextNote: String,
        permissionThought: String,
        desiredSublimation: String
    ) {
        if (!aiAdvisor.isDirectGeminiConfigured()) {
            _aiRestructuringState.value = ImpulseAiUiState.Error(
                message = "El modo local sigue activo sin internet. Si deseas personalización con IA, configura tu API key gratuita de Gemini.",
                needsConfig = true
            )
            return
        }
        viewModelScope.launch {
            _aiRestructuringState.value = ImpulseAiUiState.Loading
            val res = aiAdvisor.generatePersonalizedRestructuring(
                behavior = behavior,
                drivers = drivers,
                releaseMethods = releaseMethods,
                contextNote = contextNote,
                permissionThought = permissionThought,
                desiredSublimation = desiredSublimation
            )
            _aiRestructuringState.value = res.fold(
                onSuccess = { ImpulseAiUiState.Success(it) },
                onFailure = {
                    ImpulseAiUiState.Error(
                        message = it.localizedMessage ?: "No se pudo generar la sugerencia con Gemini.",
                        needsConfig = false
                    )
                }
            )
        }
    }

    fun requestAiCycleReflection(log: AutomaticThoughtCycleLog) {
        if (!aiAdvisor.isDirectGeminiConfigured()) {
            _aiCycleState.value = ImpulseAiUiState.Error(
                message = "Activa tu API key opcional de Gemini si deseas un análisis automático del registro.",
                needsConfig = true
            )
            return
        }
        viewModelScope.launch {
            _aiCycleState.value = ImpulseAiUiState.Loading
            val res = aiAdvisor.generateThoughtCycleReflection(log)
            res.onSuccess { reflection ->
                val formatted = buildString {
                    if (reflection.patternInsight.isNotBlank()) {
                        appendLine("Patrón: ${reflection.patternInsight}")
                    }
                    if (reflection.cognitiveDistortionHint.isNotBlank()) {
                        appendLine("Sesgo probable: ${reflection.cognitiveDistortionHint}")
                    }
                    if (reflection.compassionateClosingPhrase.isNotBlank()) {
                        appendLine("Cierre compasivo: «${reflection.compassionateClosingPhrase}»")
                    }
                    if (reflection.nextTimePlan.isNotBlank()) {
                        append("Plan próximo: ${reflection.nextTimePlan}")
                    }
                }.trim()
                store.saveThoughtLog(log.copy(aiReflection = formatted))
                _aiCycleState.value = ImpulseAiUiState.Success(reflection)
            }.onFailure { err ->
                _aiCycleState.value = ImpulseAiUiState.Error(
                    message = err.localizedMessage ?: "No se pudo analizar el ciclo con Gemini.",
                    needsConfig = false
                )
            }
        }
    }
}
