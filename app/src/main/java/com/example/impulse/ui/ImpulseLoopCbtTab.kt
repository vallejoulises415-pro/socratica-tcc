package com.example.impulse.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.impulse.ai.ImpulseAiRestructuring
import com.example.impulse.model.AdaptivePathway
import com.example.impulse.model.ImpulseCbtCatalog
import com.example.impulse.model.ImpulseDateUtils
import com.example.impulse.model.ImpulseModuleData
import com.example.impulse.model.ImpulseRestructuringEntry
import com.example.impulse.model.UnderlyingDriver
import com.example.impulse.viewmodel.ImpulseAiUiState
import com.example.ui.theme.LocalPersonaColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImpulseLoopCbtTab(
    data: ImpulseModuleData,
    discreetMode: Boolean,
    isDirectGeminiActive: Boolean,
    aiState: ImpulseAiUiState<ImpulseAiRestructuring>,
    onUpdateTargetBehavior: (String) -> Unit,
    onUpdateDesiredSublimation: (String) -> Unit,
    onAddCustomSubstitution: (String) -> Unit,
    onRemoveCustomSubstitution: (String) -> Unit,
    onSaveEntry: (ImpulseRestructuringEntry, () -> Unit) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onRequestAiRestructuring: (
        behavior: String,
        drivers: List<UnderlyingDriver>,
        releaseMethods: List<String>,
        contextNote: String,
        permissionThought: String,
        desiredSublimation: String
    ) -> Unit,
    onClearAiState: () -> Unit,
    onOpenAiSettings: () -> Unit
) {
    val personaColors = LocalPersonaColors.current

    var currentStep by rememberSaveable { mutableIntStateOf(1) }
    var behaviorText by rememberSaveable { mutableStateOf(data.targetBehavior) }
    var revealBehaviorInDiscreet by remember { mutableStateOf(false) }
    var selectedDrivers by remember { mutableStateOf(setOf(UnderlyingDriver.TENSION)) }
    var selectedMethods by remember { mutableStateOf(emptySet<String>()) }
    var customMethodInput by remember { mutableStateOf("") }
    var contextNote by remember { mutableStateOf("") }
    var initialIntensity by remember { mutableIntStateOf(65) }

    var permissionThought by remember { mutableStateOf("") }
    var cbtReflection by remember { mutableStateOf("") }
    var alternativeThought by remember { mutableStateOf("") }

    var chosenPathway by remember { mutableStateOf(AdaptivePathway.SUBSTITUTION) }
    var chosenActionDetail by remember { mutableStateOf("") }
    var customSubInput by remember { mutableStateOf("") }
    var desiredSublimationInput by rememberSaveable { mutableStateOf(data.desiredSublimationActivity) }
    var showDesireFilter by remember { mutableStateOf(false) }
    var finalIntensity by remember { mutableIntStateOf(35) }
    var validationMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(data.targetBehavior) {
        if (behaviorText.isBlank() && data.targetBehavior.isNotBlank()) {
            behaviorText = data.targetBehavior
        }
    }
    LaunchedEffect(data.desiredSublimationActivity) {
        if (desiredSublimationInput.isBlank() && data.desiredSublimationActivity.isNotBlank()) {
            desiredSublimationInput = data.desiredSublimationActivity
        }
    }

    val offlineGuidance = remember(behaviorText, selectedDrivers, selectedMethods, permissionThought) {
        ImpulseCbtCatalog.buildOfflineRestructuringGuidance(
            behavior = behaviorText,
            drivers = selectedDrivers.toList(),
            releaseMethods = selectedMethods.toList(),
            permissionThought = permissionThought
        )
    }

    val substitutionSuggestions = remember(selectedDrivers, initialIntensity) {
        ImpulseCbtCatalog.substitutionSuggestionsFor(
            drivers = selectedDrivers.toList(),
            intensity = initialIntensity
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Stepper indicator
        item {
            StepIndicatorRow(
                currentStep = currentStep,
                onSelectStep = { currentStep = it }
            )
        }

        if (!validationMessage.isNullOrBlank()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        when (currentStep) {
            1 -> {
                item {
                    StepOneCard(
                        behaviorText = behaviorText,
                        onBehaviorChange = {
                            behaviorText = it
                            validationMessage = null
                        },
                        discreetMode = discreetMode,
                        revealBehavior = revealBehaviorInDiscreet,
                        onToggleReveal = { revealBehaviorInDiscreet = !revealBehaviorInDiscreet },
                        onSaveTargetBehavior = {
                            if (behaviorText.isNotBlank()) {
                                onUpdateTargetBehavior(behaviorText)
                            }
                        },
                        selectedDrivers = selectedDrivers,
                        onToggleDriver = { driver ->
                            selectedDrivers = if (driver in selectedDrivers && selectedDrivers.size > 1) {
                                selectedDrivers - driver
                            } else {
                                selectedDrivers + driver
                            }
                        },
                        selectedMethods = selectedMethods,
                        onToggleMethod = { method ->
                            selectedMethods = if (method in selectedMethods) {
                                selectedMethods - method
                            } else {
                                selectedMethods + method
                            }
                        },
                        customMethodInput = customMethodInput,
                        onCustomMethodChange = { customMethodInput = it },
                        onAddCustomMethod = {
                            val clean = customMethodInput.trim()
                            if (clean.isNotEmpty()) {
                                selectedMethods = selectedMethods + clean
                                customMethodInput = ""
                            }
                        },
                        contextNote = contextNote,
                        onContextNoteChange = { contextNote = it },
                        initialIntensity = initialIntensity,
                        onInitialIntensityChange = { initialIntensity = it },
                        onNext = {
                            if (behaviorText.isBlank()) {
                                validationMessage = "Expresa primero la conducta sexual impulsiva que estás trabajando."
                            } else {
                                validationMessage = null
                                currentStep = 2
                            }
                        }
                    )
                }
            }

            2 -> {
                item {
                    StepTwoCbtCard(
                        behaviorText = behaviorText,
                        discreetMode = discreetMode,
                        selectedDrivers = selectedDrivers.toList(),
                        selectedMethods = selectedMethods.toList(),
                        offlineGuidanceLoop = offlineGuidance.loopSummary,
                        offlineQuestions = offlineGuidance.socraticQuestions,
                        offlineAlternatives = offlineGuidance.alternativeThoughts,
                        permissionThought = permissionThought,
                        onPermissionThoughtChange = { permissionThought = it },
                        cbtReflection = cbtReflection,
                        onCbtReflectionChange = { cbtReflection = it },
                        alternativeThought = alternativeThought,
                        onAlternativeThoughtChange = { alternativeThought = it },
                        isDirectGeminiActive = isDirectGeminiActive,
                        aiState = aiState,
                        onRequestAi = {
                            onRequestAiRestructuring(
                                behaviorText,
                                selectedDrivers.toList(),
                                selectedMethods.toList(),
                                contextNote,
                                permissionThought,
                                desiredSublimationInput
                            )
                        },
                        onClearAi = onClearAiState,
                        onOpenAiSettings = onOpenAiSettings,
                        onBack = { currentStep = 1 },
                        onNext = {
                            if (alternativeThought.isBlank()) {
                                alternativeThought = offlineGuidance.alternativeThoughts.first()
                            }
                            currentStep = 3
                        }
                    )
                }
            }

            3 -> {
                item {
                    StepThreePathwaysCard(
                        behaviorText = behaviorText,
                        discreetMode = discreetMode,
                        chosenPathway = chosenPathway,
                        onSelectPathway = { chosenPathway = it },
                        chosenActionDetail = chosenActionDetail,
                        onActionDetailChange = { chosenActionDetail = it },
                        substitutionSuggestions = substitutionSuggestions,
                        customSubstitutions = data.customSubstitutions,
                        customSubInput = customSubInput,
                        onCustomSubInputChange = { customSubInput = it },
                        onAddCustomSub = {
                            val clean = customSubInput.trim()
                            if (clean.isNotEmpty()) {
                                onAddCustomSubstitution(clean)
                                chosenActionDetail = clean
                                customSubInput = ""
                            }
                        },
                        onRemoveCustomSub = onRemoveCustomSubstitution,
                        desiredSublimationInput = desiredSublimationInput,
                        onDesiredSublimationChange = { desiredSublimationInput = it },
                        onSaveDesiredSublimation = {
                            if (desiredSublimationInput.isNotBlank()) {
                                onUpdateDesiredSublimation(desiredSublimationInput)
                            }
                        },
                        showDesireFilter = showDesireFilter,
                        onToggleDesireFilter = { showDesireFilter = !showDesireFilter },
                        aiData = (aiState as? ImpulseAiUiState.Success)?.data,
                        finalIntensity = finalIntensity,
                        onFinalIntensityChange = { finalIntensity = it },
                        onBack = { currentStep = 2 },
                        onSave = {
                            val aiSuccess = (aiState as? ImpulseAiUiState.Success)?.data
                            val fallbackAction = when (chosenPathway) {
                                AdaptivePathway.SUBSTITUTION -> substitutionSuggestions.firstOrNull()?.title.orEmpty()
                                AdaptivePathway.POSTPONEMENT -> "Pausa de postergación con grounding y respiración"
                                AdaptivePathway.SUBLIMATION -> desiredSublimationInput
                                    .ifBlank { ImpulseCbtCatalog.sublimationOptions.first().title }
                            }
                            val entry = ImpulseRestructuringEntry(
                                impulsiveBehavior = behaviorText.trim().ifBlank { "Conducta impulsiva" },
                                drivers = selectedDrivers.toList(),
                                releaseMethods = selectedMethods.toList(),
                                contextNote = contextNote.trim(),
                                initialIntensity = initialIntensity,
                                permissionThought = permissionThought.trim(),
                                cbtReflectionAnswer = cbtReflection.trim(),
                                alternativeThought = alternativeThought.trim()
                                    .ifBlank { offlineGuidance.alternativeThoughts.first() },
                                chosenPathway = chosenPathway,
                                chosenActionDetail = chosenActionDetail.trim().ifBlank { fallbackAction },
                                finalIntensity = finalIntensity,
                                aiAssisted = aiSuccess != null,
                                aiSummary = aiSuccess?.loopInsight.orEmpty()
                            )
                            onSaveEntry(entry) {
                                currentStep = 1
                                contextNote = ""
                                cbtReflection = ""
                                chosenActionDetail = ""
                                onClearAiState()
                            }
                        }
                    )
                }
            }
        }

        if (data.restructuringEntries.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Intervenciones guardadas (${data.restructuringEntries.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(data.restructuringEntries.take(8), key = { it.id }) { entry ->
                RestructuringHistoryCard(
                    entry = entry,
                    discreetMode = discreetMode,
                    onDelete = { onDeleteEntry(entry.id) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun StepIndicatorRow(
    currentStep: Int,
    onSelectStep: (Int) -> Unit
) {
    val steps = listOf(
        1 to "1. Bucle",
        2 to "2. TCC",
        3 to "3. Vías"
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        steps.forEach { (stepNum, label) ->
            val active = currentStep == stepNum
            val completed = currentStep > stepNum
            Surface(
                color = when {
                    active -> MaterialTheme.colorScheme.primary
                    completed -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainer
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectStep(stepNum) }
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (completed) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = when {
                            active -> MaterialTheme.colorScheme.onPrimary
                            completed -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepOneCard(
    behaviorText: String,
    onBehaviorChange: (String) -> Unit,
    discreetMode: Boolean,
    revealBehavior: Boolean,
    onToggleReveal: () -> Unit,
    onSaveTargetBehavior: () -> Unit,
    selectedDrivers: Set<UnderlyingDriver>,
    onToggleDriver: (UnderlyingDriver) -> Unit,
    selectedMethods: Set<String>,
    onToggleMethod: (String) -> Unit,
    customMethodInput: String,
    onCustomMethodChange: (String) -> Unit,
    onAddCustomMethod: () -> Unit,
    contextNote: String,
    onContextNoteChange: (String) -> Unit,
    initialIntensity: Int,
    onInitialIntensityChange: (Int) -> Unit,
    onNext: () -> Unit
) {
    val personaColors = LocalPersonaColors.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Conducta sexual impulsiva
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Conducta sexual impulsiva",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (discreetMode) {
                        IconButton(onClick = onToggleReveal) {
                            Icon(
                                imageVector = if (revealBehavior) Icons.Outlined.VisibilityOff
                                else Icons.Outlined.Visibility,
                                contentDescription = if (revealBehavior) "Ocultar" else "Mostrar temporalmente"
                            )
                        }
                    }
                }
                Text(
                    text = "Nombrar con honestidad qué conducta estás llevando a cabo permite observarla sin que te controle.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = behaviorText,
                    onValueChange = onBehaviorChange,
                    label = { Text("¿Qué conducta impulsiva quieres trabajar?") },
                    placeholder = { Text("Ej. Consumo compulsivo de pornografía por estrés") },
                    visualTransformation = if (discreetMode && !revealBehavior) {
                        PasswordVisualTransformation()
                    } else {
                        VisualTransformation.None
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("impulse_behavior_input"),
                    maxLines = 2
                )
                if (!discreetMode || revealBehavior) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ImpulseCbtCatalog.commonImpulsiveBehaviors.forEach { preset ->
                            FilterChip(
                                selected = behaviorText.equals(preset, ignoreCase = true),
                                onClick = { onBehaviorChange(preset) },
                                label = { Text(preset, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
                TextButton(
                    onClick = onSaveTargetBehavior,
                    enabled = behaviorText.isNotBlank()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BookmarkAdded,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Guardar como conducta objetivo")
                }
            }
        }

        // Raíces: tensión, presión, necesidad no expresada, preocupación
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "¿Qué buscas liberar ahora?",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Selecciona una o más raíces que sientes debajo del impulso.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                UnderlyingDriver.entries.forEach { driver ->
                    val selected = driver in selectedDrivers
                    Surface(
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onToggleDriver(driver) }
                            .testTag("impulse_driver_${driver.name.lowercase()}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = driver.labelEs,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = driver.subtitleEs,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }

        // Métodos actuales para liberar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Métodos que estás usando para liberar",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Identifica los mecanismos automáticos con los que intentas descargar esa tensión.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val allChips = (ImpulseCbtCatalog.commonReleaseMethods + selectedMethods).distinct()
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allChips.forEach { method ->
                        FilterChip(
                            selected = method in selectedMethods,
                            onClick = { onToggleMethod(method) },
                            label = { Text(method, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customMethodInput,
                        onValueChange = onCustomMethodChange,
                        label = { Text("Otro método actual") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onAddCustomMethod,
                        shape = RoundedCornerShape(12.dp),
                        enabled = customMethodInput.isNotBlank()
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Añadir método")
                    }
                }
                OutlinedTextField(
                    value = contextNote,
                    onValueChange = onContextNoteChange,
                    label = { Text("Nota breve del momento (opcional)") },
                    placeholder = { Text("Ej. Llegué cansado después de una discusión") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Intensidad del impulso ahora",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "$initialIntensity / 100",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = personaColors.freudAccent
                    )
                }
                Slider(
                    value = initialIntensity.toFloat(),
                    onValueChange = { onInitialIntensityChange(it.roundToInt()) },
                    valueRange = 0f..100f
                )
            }
        }

        Button(
            onClick = onNext,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("impulse_step1_next")
        ) {
            Text("Observar bucle e ir a reestructuración TCC")
            Spacer(modifier = Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepTwoCbtCard(
    behaviorText: String,
    discreetMode: Boolean,
    selectedDrivers: List<UnderlyingDriver>,
    selectedMethods: List<String>,
    offlineGuidanceLoop: String,
    offlineQuestions: List<String>,
    offlineAlternatives: List<String>,
    permissionThought: String,
    onPermissionThoughtChange: (String) -> Unit,
    cbtReflection: String,
    onCbtReflectionChange: (String) -> Unit,
    alternativeThought: String,
    onAlternativeThoughtChange: (String) -> Unit,
    isDirectGeminiActive: Boolean,
    aiState: ImpulseAiUiState<ImpulseAiRestructuring>,
    onRequestAi: () -> Unit,
    onClearAi: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit
) {
    val personaColors = LocalPersonaColors.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Bucle observado
        Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Psychology,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = "Tu bucle observado",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LoopStepPill(
                        label = selectedDrivers.joinToString(" · ") { it.labelEs }.ifBlank { "Tensión" }
                    )
                    LoopStepPill(
                        label = "→ ${selectedMethods.firstOrNull() ?: "Escape rápido"}"
                    )
                    LoopStepPill(
                        label = if (discreetMode) "→ Conducta objetivo" else "→ ${behaviorText.take(28)}"
                    )
                    LoopStepPill(label = "→ Alivio breve + retorno")
                }
                Text(
                    text = if (discreetMode) {
                        offlineGuidanceLoop.replace(behaviorText, "la conducta objetivo")
                    } else {
                        offlineGuidanceLoop
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }

        // Reestructuración TCC offline
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Reestructuración cognitivo-conductual",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "¿Qué pensamiento puente te empuja a ceder ahora?",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ImpulseCbtCatalog.permissionThoughts.forEach { phrase ->
                        FilterChip(
                            selected = permissionThought == phrase,
                            onClick = { onPermissionThoughtChange(phrase) },
                            label = { Text(phrase, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
                OutlinedTextField(
                    value = permissionThought,
                    onValueChange = onPermissionThoughtChange,
                    label = { Text("Frase o permiso automático") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 2
                )

                Text(
                    text = "Preguntas guía para salir del piloto automático",
                    style = MaterialTheme.typography.titleSmall
                )
                offlineQuestions.forEachIndexed { idx, q ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${idx + 1}. $q",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = cbtReflection,
                    onValueChange = onCbtReflectionChange,
                    label = { Text("Tu respuesta breve (opcional)") },
                    placeholder = { Text("¿Qué notas al mirar la raíz de frente?") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )

                Text(
                    text = "Elige o escribe un pensamiento alternativo realista",
                    style = MaterialTheme.typography.titleSmall
                )
                offlineAlternatives.forEach { alt ->
                    Surface(
                        color = if (alternativeThought == alt) {
                            personaColors.sealGreenContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (alternativeThought == alt) personaColors.sealGreen
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onAlternativeThoughtChange(alt) }
                    ) {
                        Text(
                            text = alt,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = alternativeThought,
                    onValueChange = onAlternativeThoughtChange,
                    label = { Text("Pensamiento alternativo elegido") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
            }
        }

        // Profundización opcional con Gemini
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isDirectGeminiActive) {
                            "Personalizar con IA (Gemini opcional)"
                        } else {
                            "Modo local activo (100 % offline)"
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                }

                when (aiState) {
                    is ImpulseAiUiState.Idle -> {
                        if (isDirectGeminiActive) {
                            Text(
                                text = "Puedes pedir una reestructuración hecha a la medida de tus raíces y contexto.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            OutlinedButton(
                                onClick = onRequestAi,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Profundizar con Gemini")
                            }
                        } else {
                            Text(
                                text = "La guía TCC de arriba funciona completa sin conexión. Si deseas análisis personalizado, puedes conectar tu API key gratuita.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            TextButton(onClick = onOpenAiSettings) {
                                Text("Activar Gemini opcional")
                            }
                        }
                    }

                    is ImpulseAiUiState.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Analizando tu bucle con tacto…", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    is ImpulseAiUiState.Error -> {
                        Text(
                            text = aiState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (aiState.needsConfig) {
                                TextButton(onClick = onOpenAiSettings) { Text("Configurar IA") }
                            } else {
                                TextButton(onClick = onRequestAi) { Text("Reintentar") }
                            }
                            TextButton(onClick = onClearAi) { Text("Cerrar") }
                        }
                    }

                    is ImpulseAiUiState.Success -> {
                        val res = aiState.data
                        Text(
                            text = res.loopInsight,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        res.cbtChallengeQuestions.forEach { q ->
                            Text(
                                text = "• $q",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (res.alternativeThought.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "Sugerencia alternativa:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = res.alternativeThought,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    TextButton(
                                        onClick = { onAlternativeThoughtChange(res.alternativeThought) }
                                    ) {
                                        Text("Usar este pensamiento")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onBack,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(0.38f)
                    .height(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Atrás")
            }
            Button(
                onClick = onNext,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(0.62f)
                    .height(48.dp)
                    .testTag("impulse_step2_next")
            ) {
                Text("Elegir vía adaptativa")
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun LoopStepPill(label: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepThreePathwaysCard(
    behaviorText: String,
    discreetMode: Boolean,
    chosenPathway: AdaptivePathway,
    onSelectPathway: (AdaptivePathway) -> Unit,
    chosenActionDetail: String,
    onActionDetailChange: (String) -> Unit,
    substitutionSuggestions: List<com.example.impulse.model.SubstitutionIdea>,
    customSubstitutions: List<String>,
    customSubInput: String,
    onCustomSubInputChange: (String) -> Unit,
    onAddCustomSub: () -> Unit,
    onRemoveCustomSub: (String) -> Unit,
    desiredSublimationInput: String,
    onDesiredSublimationChange: (String) -> Unit,
    onSaveDesiredSublimation: () -> Unit,
    showDesireFilter: Boolean,
    onToggleDesireFilter: () -> Unit,
    aiData: ImpulseAiRestructuring?,
    finalIntensity: Int,
    onFinalIntensityChange: (Int) -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit
) {
    val personaColors = LocalPersonaColors.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Route,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Canaliza hacia una vía adaptativa",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                AdaptivePathway.entries.forEach { pathway ->
                    val selected = chosenPathway == pathway
                    Surface(
                        color = if (selected) {
                            personaColors.elenaContainer.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selected) personaColors.elenaAccent
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectPathway(pathway) }
                            .testTag("impulse_pathway_${pathway.name.lowercase()}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = pathway.labelEs,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) personaColors.onElenaContainer
                                else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = pathway.shortSubtitleEs,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) personaColors.onElenaContainer.copy(alpha = 0.85f)
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        when (chosenPathway) {
            AdaptivePathway.SUBSTITUTION -> {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Sugerencias de cambio de impulso",
                            style = MaterialTheme.typography.titleMedium
                        )
                        substitutionSuggestions.forEach { idea ->
                            val selected = chosenActionDetail == idea.title
                            Surface(
                                color = if (selected) {
                                    personaColors.sealGreenContainer.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) personaColors.sealGreen
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onActionDetailChange(idea.title) }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = idea.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = idea.durationLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = personaColors.sealGreen
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = idea.whyItHelps,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        val subIdeas = aiData?.substitutionIdeas.orEmpty()
                        if (subIdeas.isNotEmpty()) {
                            Text(
                                text = "Ideas adicionales de Gemini",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            subIdeas.forEach { idea ->
                                FilterChip(
                                    selected = chosenActionDetail == idea,
                                    onClick = { onActionDetailChange(idea) },
                                    label = { Text(idea, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }

                        Text(
                            text = "Mis sustituciones personales",
                            style = MaterialTheme.typography.titleSmall
                        )
                        if (customSubstitutions.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                customSubstitutions.forEach { custom ->
                                    FilterChip(
                                        selected = chosenActionDetail == custom,
                                        onClick = { onActionDetailChange(custom) },
                                        label = { Text(custom, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = "Quitar",
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clickable { onRemoveCustomSub(custom) }
                                            )
                                        }
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = customSubInput,
                                onValueChange = onCustomSubInputChange,
                                label = { Text("Agregar acción propia") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = onAddCustomSub,
                                enabled = customSubInput.isNotBlank(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = "Añadir sustitución")
                            }
                        }
                    }
                }
            }

            AdaptivePathway.POSTPONEMENT -> {
                val cue = aiData?.postponementCue
                if (!cue.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Guía personalizada: $cue",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                PostponementDelayTimerCard()
                GuidedBreathingCard()
                InteractiveGroundingCard()
            }

            AdaptivePathway.SUBLIMATION -> {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Cambio hacia una actividad sexual deseada o vital",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Surface(
                            color = personaColors.freudContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "De: ${if (discreetMode) "Conducta no deseada" else behaviorText.ifBlank { "Conducta sexual impulsiva" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = personaColors.onFreudContainer
                                )
                                Text(
                                    text = "Hacia: ${desiredSublimationInput.ifBlank { "Elige o escribe tu canalización deseada abajo" }}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = personaColors.onFreudContainer
                                )
                            }
                        }

                        ImpulseCbtCatalog.sublimationOptions.forEach { option ->
                            val selected = desiredSublimationInput == option.title || chosenActionDetail == option.title
                            Surface(
                                color = if (selected) {
                                    personaColors.sealGreenContainer.copy(alpha = 0.58f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) personaColors.sealGreen
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onDesiredSublimationChange(option.title)
                                        onActionDetailChange(option.title)
                                    }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = option.categoryLabel.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = personaColors.sealGreen
                                    )
                                    Text(
                                        text = option.title,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = option.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        val subIdea = aiData?.sublimationIdea
                        if (!subIdea.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onDesiredSublimationChange(subIdea)
                                        onActionDetailChange(subIdea)
                                    }
                            ) {
                                Text(
                                    text = "Sugerencia Gemini: $subIdea",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = desiredSublimationInput,
                            onValueChange = {
                                onDesiredSublimationChange(it)
                                onActionDetailChange(it)
                            },
                            label = { Text("Actividad deseada o canalización elegida") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 2
                        )
                        TextButton(
                            onClick = onSaveDesiredSublimation,
                            enabled = desiredSublimationInput.isNotBlank()
                        ) {
                            Text("Guardar como mi plan habitual de sublimación")
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onToggleDesireFilter)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Filtro rápido: ¿deseo real o impulso?",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Icon(
                                        imageVector = if (showDesireFilter) Icons.Outlined.ExpandLess
                                        else Icons.Outlined.ExpandMore,
                                        contentDescription = null
                                    )
                                }
                                AnimatedVisibility(visible = showDesireFilter) {
                                    Column(
                                        modifier = Modifier.padding(top = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        ImpulseCbtCatalog.realDesireVsImpulseFilter.forEach { q ->
                                            Text(
                                                text = "• $q",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Cierre e intensidad final
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = chosenActionDetail,
                    onValueChange = onActionDetailChange,
                    label = { Text("Acción concreta que eliges aplicar hoy") },
                    placeholder = { Text("Describe tu paso de ${chosenPathway.labelEs.lowercase()}") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 2
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Intensidad después de la pausa",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "$finalIntensity / 100",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = personaColors.sealGreen
                    )
                }
                Slider(
                    value = finalIntensity.toFloat(),
                    onValueChange = { onFinalIntensityChange(it.roundToInt()) },
                    valueRange = 0f..100f
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onBack,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(0.32f)
                    .height(50.dp)
            ) {
                Text("Atrás")
            }
            Button(
                onClick = onSave,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = personaColors.sealGreen),
                modifier = Modifier
                    .weight(0.68f)
                    .height(50.dp)
                    .testTag("impulse_save_restructuring")
            ) {
                Text("Guardar (+1 ficha hoy)")
            }
        }
    }
}

@Composable
private fun RestructuringHistoryCard(
    entry: ImpulseRestructuringEntry,
    discreetMode: Boolean,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val personaColors = LocalPersonaColors.current

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { expanded = !expanded }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (discreetMode) "Intervención registrada" else entry.impulsiveBehavior,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${ImpulseDateUtils.formatCurrentMomentEs(entry.createdAtMillis)} · ${entry.chosenPathway.labelEs} · ${entry.initialIntensity}→${entry.finalIntensity}",
                        style = MaterialTheme.typography.bodySmall,
                        color = personaColors.sealGreen
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Eliminar intervención",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (entry.drivers.isNotEmpty()) {
                        Text(
                            text = "Raíces: ${entry.drivers.joinToString(", ") { it.labelEs }}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (entry.releaseMethods.isNotEmpty()) {
                        Text(
                            text = "Métodos previos: ${entry.releaseMethods.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (entry.alternativeThought.isNotBlank()) {
                        Text(
                            text = "Pensamiento alternativo: ${entry.alternativeThought}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (entry.chosenActionDetail.isNotBlank()) {
                        Text(
                            text = "Acción (${entry.chosenPathway.labelEs}): ${entry.chosenActionDetail}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}
