package com.example.impulse.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.impulse.model.ImpulseSection
import com.example.impulse.viewmodel.ImpulseViewModel
import com.example.ui.theme.LocalPersonaColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImpulseModuleScreen(
    vm: ImpulseViewModel,
    isDirectGeminiActive: Boolean,
    onOpenAiSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLocked by vm.isLocked.collectAsStateWithLifecycle()
    val isPinEnabled by vm.isPinEnabled.collectAsStateWithLifecycle()
    val discreetMode by vm.discreetMode.collectAsStateWithLifecycle()
    val selectedSection by vm.selectedSection.collectAsStateWithLifecycle()
    val data by vm.data.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val patternSummary by vm.patternSummary.collectAsStateWithLifecycle()
    val aiRestructuringState by vm.aiRestructuringState.collectAsStateWithLifecycle()
    val aiCycleState by vm.aiCycleState.collectAsStateWithLifecycle()
    val bannerMessage by vm.bannerMessage.collectAsStateWithLifecycle()
    val prefillFromRelapse by vm.prefillThoughtLogFromRelapse.collectAsStateWithLifecycle()

    var showPrivacySheet by remember { mutableStateOf(false) }
    var showSosSheet by remember { mutableStateOf(false) }
    val personaColors = LocalPersonaColors.current

    if (isLocked) {
        ImpulsePinLockScreen(
            onVerifyPin = { vm.unlockWithPin(it) },
            modifier = modifier
        )
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 16.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (discreetMode) "Autocontrol" else "Salir del impulso",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (discreetMode) "Regulación y hábitos" else "TCC · Grounding · Fichas",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = personaColors.sealGreenContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "100 % local",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = personaColors.sealGreen,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showSosSheet = true },
                        modifier = Modifier.testTag("impulse_sos_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Spa,
                            contentDescription = "Pausa SOS: respiración y grounding",
                            tint = personaColors.elenaAccent
                        )
                    }
                    IconButton(
                        onClick = { vm.setDiscreetMode(!discreetMode) },
                        modifier = Modifier.testTag("impulse_discreet_toggle")
                    ) {
                        Icon(
                            imageVector = if (discreetMode) Icons.Outlined.VisibilityOff
                            else Icons.Outlined.Visibility,
                            contentDescription = if (discreetMode) "Desactivar modo discreto" else "Activar modo discreto",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { showPrivacySheet = true },
                        modifier = Modifier.testTag("impulse_privacy_button")
                    ) {
                        Icon(
                            imageVector = if (isPinEnabled) Icons.Outlined.Lock else Icons.Outlined.Shield,
                            contentDescription = "Privacidad y bloqueo con PIN",
                            tint = if (isPinEnabled) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!bannerMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = bannerMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { vm.dismissBanner() }, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Cerrar aviso",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Internal 3-section selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ImpulseSection.entries.forEach { section ->
                    val active = selectedSection == section
                    Surface(
                        color = if (active) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        tonalElevation = if (active) 1.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { vm.selectSection(section) }
                            .testTag("impulse_tab_${section.name.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp)
                        ) {
                            Text(
                                text = section.labelEs,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                when (selectedSection) {
                    ImpulseSection.LOOP_CBT -> {
                        ImpulseLoopCbtTab(
                            data = data,
                            discreetMode = discreetMode,
                            isDirectGeminiActive = isDirectGeminiActive,
                            aiState = aiRestructuringState,
                            onUpdateTargetBehavior = { vm.updateTargetBehavior(it) },
                            onUpdateDesiredSublimation = { vm.updateDesiredSublimation(it) },
                            onAddCustomSubstitution = { vm.addCustomSubstitution(it) },
                            onRemoveCustomSubstitution = { vm.removeCustomSubstitution(it) },
                            onSaveEntry = { entry, onSaved -> vm.saveRestructuringEntry(entry, onSaved) },
                            onDeleteEntry = { vm.deleteRestructuringEntry(it) },
                            onRequestAiRestructuring = { behavior, drivers, methods, ctx, perm, sub ->
                                vm.requestAiRestructuring(behavior, drivers, methods, ctx, perm, sub)
                            },
                            onClearAiState = { vm.clearAiRestructuringState() },
                            onOpenAiSettings = onOpenAiSettings
                        )
                    }

                    ImpulseSection.TOKENS -> {
                        TokenEconomyTab(
                            data = data,
                            stats = stats,
                            todayKey = vm.currentTodayKey(),
                            discreetMode = discreetMode,
                            onSetDayStatus = { dateKey, status -> vm.setDayStatus(dateKey, status) },
                            onUpdateTargetBehavior = { vm.updateTargetBehavior(it) },
                            onAddReward = { title, desc, cost, onOk -> vm.addReward(title, desc, cost, onOk) },
                            onDeleteReward = { vm.deleteReward(it) },
                            onRedeemReward = { vm.redeemReward(it) },
                            onOpenThoughtLogFromRelapse = { vm.openThoughtLogFromRelapse() }
                        )
                    }

                    ImpulseSection.THOUGHTS -> {
                        AutomaticThoughtsTab(
                            defaultBehavior = data.targetBehavior,
                            logs = data.thoughtLogs,
                            patternSummary = patternSummary,
                            discreetMode = discreetMode,
                            isDirectGeminiActive = isDirectGeminiActive,
                            aiCycleState = aiCycleState,
                            prefillFromRelapse = prefillFromRelapse,
                            onConsumeRelapsePrefill = { vm.consumeRelapsePrefill() },
                            onSaveLog = { log, onSaved -> vm.saveThoughtLog(log, onSaved) },
                            onDeleteLog = { vm.deleteThoughtLog(it) },
                            onRequestAiReflection = { vm.requestAiCycleReflection(it) },
                            onClearAiCycleState = { vm.clearAiCycleState() },
                            onOpenAiSettings = onOpenAiSettings
                        )
                    }
                }
            }
        }
    }

    if (showPrivacySheet) {
        ImpulsePrivacySheet(
            isPinEnabled = isPinEnabled,
            discreetMode = discreetMode,
            onToggleDiscreetMode = { vm.setDiscreetMode(it) },
            onSetPin = { vm.setPin(it) },
            onClearPin = { vm.clearPin() },
            onVerifyCurrentPin = { vm.verifyCurrentPin(it) },
            onLockNow = { vm.lockNowIfPinEnabled() },
            onDismiss = { showPrivacySheet = false }
        )
    }

    if (showSosSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSosSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Pausa SOS",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Baja la intensidad del impulso ahora con respiración, postergación y grounding.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                GuidedBreathingCard()
                PostponementDelayTimerCard(initialMinutes = 10)
                InteractiveGroundingCard()
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}
