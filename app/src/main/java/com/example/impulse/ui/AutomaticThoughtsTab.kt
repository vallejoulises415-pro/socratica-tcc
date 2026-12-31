package com.example.impulse.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.impulse.ai.ImpulseAiCycleReflection
import com.example.impulse.model.AutomaticThoughtCycleLog
import com.example.impulse.model.ImpulseCbtCatalog
import com.example.impulse.model.ImpulseDateUtils
import com.example.impulse.model.ThoughtPatternSummary
import com.example.impulse.viewmodel.ImpulseAiUiState
import com.example.ui.theme.LocalPersonaColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutomaticThoughtsTab(
    defaultBehavior: String,
    logs: List<AutomaticThoughtCycleLog>,
    patternSummary: ThoughtPatternSummary?,
    discreetMode: Boolean,
    isDirectGeminiActive: Boolean,
    aiCycleState: ImpulseAiUiState<ImpulseAiCycleReflection>,
    prefillFromRelapse: Boolean,
    onConsumeRelapsePrefill: () -> Unit,
    onSaveLog: (AutomaticThoughtCycleLog, () -> Unit) -> Unit,
    onDeleteLog: (String) -> Unit,
    onRequestAiReflection: (AutomaticThoughtCycleLog) -> Unit,
    onClearAiCycleState: () -> Unit,
    onOpenAiSettings: () -> Unit
) {
    val context = LocalContext.current
    val personaColors = LocalPersonaColors.current

    var showForm by remember { mutableStateOf(logs.isEmpty() || prefillFromRelapse) }
    var copiedMessage by remember { mutableStateOf<String?>(null) }
    var logToDelete by remember { mutableStateOf<AutomaticThoughtCycleLog?>(null) }

    // Form fields (10 requested fields + stoppedImpulse)
    var behavior by remember { mutableStateOf(defaultBehavior) }
    var momentLabel by remember { mutableStateOf(ImpulseDateUtils.formatCurrentMomentEs()) }
    var place by remember { mutableStateOf(ImpulseCbtCatalog.commonPlaces.first()) }
    var triggerSituation by remember { mutableStateOf("") }
    var phrasesDuring by remember { mutableStateOf("") }
    var selectedEmotions by remember { mutableStateOf(emptySet<String>()) }
    var otherEmotion by remember { mutableStateOf("") }
    var emotionIntensity by remember { mutableIntStateOf(65) }
    var selectedSensations by remember { mutableStateOf(emptySet<String>()) }
    var otherSensation by remember { mutableStateOf("") }
    var selectedTools by remember { mutableStateOf(emptySet<String>()) }
    var otherTool by remember { mutableStateOf("") }
    var whatHappenedAfter by remember { mutableStateOf("") }
    var closingSelfTalk by remember { mutableStateOf("") }
    var stoppedImpulse by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(prefillFromRelapse) {
        if (prefillFromRelapse) {
            showForm = true
            stoppedImpulse = false
            momentLabel = ImpulseDateUtils.formatCurrentMomentEs()
            if (behavior.isBlank()) behavior = defaultBehavior
            onConsumeRelapsePrefill()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Pattern radar
        if (patternSummary != null) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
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
                                imageVector = Icons.Outlined.Insights,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Radar de patrones (${patternSummary.totalLogs} registros)",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PatternChip("Frenados: ${patternSummary.stoppedCount}/${patternSummary.totalLogs}")
                            patternSummary.topPlace?.let { PatternChip("Lugar: $it") }
                            patternSummary.topEmotion?.let { PatternChip("Emoción: $it") }
                            patternSummary.topBodySensation?.let { PatternChip("Cuerpo: $it") }
                            patternSummary.topTool?.let { PatternChip("Herramienta: $it") }
                        }
                    }
                }
            }
        }

        // Toggle new log button
        item {
            Button(
                onClick = {
                    showForm = !showForm
                    if (showForm) {
                        momentLabel = ImpulseDateUtils.formatCurrentMomentEs()
                        if (behavior.isBlank()) behavior = defaultBehavior
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("thoughts_toggle_form_button")
            ) {
                Icon(
                    imageVector = if (showForm) Icons.Outlined.ExpandLess else Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (showForm) "Ocultar formulario" else "Nuevo registro del ciclo")
            }
        }

        if (!copiedMessage.isNullOrBlank()) {
            item {
                Surface(
                    color = personaColors.sealGreenContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = copiedMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = personaColors.sealGreen,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        // Full 10-field form
        if (showForm) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Psychology,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Registro de pensamientos automáticos",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        // 1. Conducta sexual impulsiva
                        OutlinedTextField(
                            value = behavior,
                            onValueChange = {
                                behavior = it
                                validationError = null
                            },
                            label = { Text("1. Conducta sexual impulsiva") },
                            visualTransformation = if (discreetMode) {
                                PasswordVisualTransformation()
                            } else {
                                VisualTransformation.None
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("thoughts_behavior_input"),
                            maxLines = 2
                        )

                        // 2. Momento
                        OutlinedTextField(
                            value = momentLabel,
                            onValueChange = { momentLabel = it },
                            label = { Text("2. Momento (fecha y hora)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // 3. Lugar
                        Text("3. Lugar", style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ImpulseCbtCatalog.commonPlaces.forEach { p ->
                                FilterChip(
                                    selected = place == p,
                                    onClick = { place = p },
                                    label = { Text(p) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = place,
                            onValueChange = { place = it },
                            label = { Text("Especifica el lugar") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // 4. Situación
                        OutlinedTextField(
                            value = triggerSituation,
                            onValueChange = { triggerSituation = it },
                            label = { Text("4. Situación en que comenzó la conducta") },
                            placeholder = { Text("¿Qué estaba pasando justo antes?") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 3
                        )

                        // 5. Frases que se dice mientras la realiza
                        Text("5. Frases que me digo mientras la realizo", style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ImpulseCbtCatalog.commonDuringPhrases.forEach { phrase ->
                                FilterChip(
                                    selected = phrasesDuring.contains(phrase),
                                    onClick = {
                                        phrasesDuring = if (phrasesDuring.isBlank()) phrase
                                        else if (phrasesDuring.contains(phrase)) phrasesDuring
                                        else "$phrasesDuring; $phrase"
                                    },
                                    label = { Text(phrase, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = phrasesDuring,
                            onValueChange = { phrasesDuring = it },
                            label = { Text("Escribe las frases literales") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 3
                        )

                        // 6. Emociones que siente
                        Text("6. Emociones que siento", style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ImpulseCbtCatalog.commonEmotions.forEach { em ->
                                FilterChip(
                                    selected = em in selectedEmotions,
                                    onClick = {
                                        selectedEmotions = if (em in selectedEmotions) selectedEmotions - em
                                        else selectedEmotions + em
                                    },
                                    label = { Text(em) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = otherEmotion,
                            onValueChange = { otherEmotion = it },
                            label = { Text("Otra emoción (opcional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Intensidad emocional", style = MaterialTheme.typography.labelLarge)
                            Text("$emotionIntensity / 100", style = MaterialTheme.typography.labelLarge, color = personaColors.freudAccent)
                        }
                        Slider(
                            value = emotionIntensity.toFloat(),
                            onValueChange = { emotionIntensity = it.roundToInt() },
                            valueRange = 0f..100f
                        )

                        // 7. Sensaciones corporales
                        Text("7. Sensaciones corporales", style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ImpulseCbtCatalog.commonBodySensations.forEach { sen ->
                                FilterChip(
                                    selected = sen in selectedSensations,
                                    onClick = {
                                        selectedSensations = if (sen in selectedSensations) selectedSensations - sen
                                        else selectedSensations + sen
                                    },
                                    label = { Text(sen) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = otherSensation,
                            onValueChange = { otherSensation = it },
                            label = { Text("Otra sensación corporal (opcional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // 8. Herramientas para cortar la situación
                        Text("8. Herramientas que uso para cortar la situación", style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ImpulseCbtCatalog.commonInterruptionTools.forEach { tool ->
                                FilterChip(
                                    selected = tool in selectedTools,
                                    onClick = {
                                        selectedTools = if (tool in selectedTools) selectedTools - tool
                                        else selectedTools + tool
                                    },
                                    label = { Text(tool, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = otherTool,
                            onValueChange = { otherTool = it },
                            label = { Text("Otra herramienta usada (opcional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // 9. Qué pasa después
                        OutlinedTextField(
                            value = whatHappenedAfter,
                            onValueChange = { whatHappenedAfter = it },
                            label = { Text("9. ¿Qué pasa después?") },
                            placeholder = { Text("¿Cómo cambió tu ánimo, cuerpo o entorno?") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 3
                        )

                        // 10. Qué se dice al final del ciclo
                        Text("10. ¿Qué me digo al final de todo el ciclo?", style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ImpulseCbtCatalog.commonClosingPhrases.forEach { phrase ->
                                FilterChip(
                                    selected = closingSelfTalk == phrase,
                                    onClick = { closingSelfTalk = phrase },
                                    label = { Text(phrase, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = closingSelfTalk,
                            onValueChange = { closingSelfTalk = it },
                            label = { Text("Frase de cierre del ciclo") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 3
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "¿Logré cortar la conducta?",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = if (stoppedImpulse) "Sí, detuve el impulso a tiempo." else "No esta vez — registro para aprender.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = stoppedImpulse,
                                onCheckedChange = { stoppedImpulse = it }
                            )
                        }

                        if (!validationError.isNullOrBlank()) {
                            Text(
                                text = validationError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Button(
                            onClick = {
                                if (behavior.isBlank() && triggerSituation.isBlank()) {
                                    validationError = "Indica al menos la conducta impulsiva o la situación desencadenante."
                                    return@Button
                                }
                                validationError = null
                                val log = AutomaticThoughtCycleLog(
                                    impulsiveBehavior = behavior.trim().ifBlank { "Conducta impulsiva" },
                                    momentLabel = momentLabel.trim().ifBlank { ImpulseDateUtils.formatCurrentMomentEs() },
                                    place = place.trim(),
                                    triggerSituation = triggerSituation.trim(),
                                    phrasesDuringBehavior = phrasesDuring.trim(),
                                    emotions = selectedEmotions.toList(),
                                    otherEmotion = otherEmotion.trim(),
                                    emotionIntensity = emotionIntensity,
                                    bodySensations = selectedSensations.toList(),
                                    otherSensation = otherSensation.trim(),
                                    interruptionTools = selectedTools.toList(),
                                    otherTool = otherTool.trim(),
                                    whatHappenedAfter = whatHappenedAfter.trim(),
                                    closingSelfTalk = closingSelfTalk.trim(),
                                    stoppedImpulse = stoppedImpulse
                                )
                                onSaveLog(log) {
                                    triggerSituation = ""
                                    phrasesDuring = ""
                                    selectedEmotions = emptySet()
                                    otherEmotion = ""
                                    selectedSensations = emptySet()
                                    otherSensation = ""
                                    selectedTools = emptySet()
                                    otherTool = ""
                                    whatHappenedAfter = ""
                                    closingSelfTalk = ""
                                    stoppedImpulse = false
                                    showForm = false
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = personaColors.sealGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("thoughts_save_button")
                        ) {
                            Text("Guardar registro privado")
                        }
                    }
                }
            }
        }

        if (aiCycleState is ImpulseAiUiState.Loading) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("Generando reflexión TCC con Gemini…", style = MaterialTheme.typography.bodySmall)
                }
            }
        } else if (aiCycleState is ImpulseAiUiState.Error) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = aiCycleState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (aiCycleState.needsConfig) {
                                TextButton(onClick = onOpenAiSettings) { Text("Configurar IA") }
                            }
                            TextButton(onClick = onClearAiCycleState) { Text("Cerrar") }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Historial de registros (${logs.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (logs.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Aún no tienes registros. Completa el formulario de arriba para identificar tus disparadores, frases internas y herramientas más útiles.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(logs, key = { it.id }) { log ->
                ThoughtLogHistoryCard(
                    log = log,
                    discreetMode = discreetMode,
                    isDirectGeminiActive = isDirectGeminiActive,
                    onCopy = {
                        val text = ImpulseCbtCatalog.formatThoughtLogForExport(log)
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Registro TCC", text))
                        copiedMessage = "Ficha copiada al portapapeles."
                    },
                    onRequestAi = { onRequestAiReflection(log) },
                    onDelete = { logToDelete = log }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    logToDelete?.let { pending ->
        AlertDialog(
            onDismissRequest = { logToDelete = null },
            title = { Text("¿Eliminar registro?") },
            text = { Text("Se borrará únicamente de este dispositivo.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteLog(pending.id)
                        logToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { logToDelete = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun PatternChip(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ThoughtLogHistoryCard(
    log: AutomaticThoughtCycleLog,
    discreetMode: Boolean,
    isDirectGeminiActive: Boolean,
    onCopy: () -> Unit,
    onRequestAi: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val personaColors = LocalPersonaColors.current

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            1.dp,
            if (log.stoppedImpulse) personaColors.sealGreen.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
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
                        text = if (discreetMode) "Registro del ciclo" else log.impulsiveBehavior,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${log.momentLabel} · ${log.place.ifBlank { "Lugar sin especificar" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null
                )
            }
            Surface(
                color = if (log.stoppedImpulse) personaColors.sealGreenContainer else MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = if (log.stoppedImpulse) "Detenido a tiempo" else "Analizado para aprender",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (log.stoppedImpulse) personaColors.sealGreen else MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    LabeledField("Situación", log.triggerSituation)
                    LabeledField("Frases durante", log.phrasesDuringBehavior)
                    val emotions = (log.emotions + listOfNotNull(log.otherEmotion.takeIf { it.isNotBlank() }))
                        .joinToString(", ")
                    LabeledField("Emociones (${log.emotionIntensity}/100)", emotions)
                    val sensations = (log.bodySensations + listOfNotNull(log.otherSensation.takeIf { it.isNotBlank() }))
                        .joinToString(", ")
                    LabeledField("Sensaciones corporales", sensations)
                    val tools = (log.interruptionTools + listOfNotNull(log.otherTool.takeIf { it.isNotBlank() }))
                        .joinToString(", ")
                    LabeledField("Herramientas para cortar", tools)
                    LabeledField("Qué pasa después", log.whatHappenedAfter)
                    LabeledField("Cierre del ciclo", log.closingSelfTalk)
                    if (log.aiReflection.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = log.aiReflection,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = onCopy, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copiar", style = MaterialTheme.typography.labelMedium)
                        }
                        if (isDirectGeminiActive) {
                            OutlinedButton(onClick = onRequestAi, shape = RoundedCornerShape(10.dp)) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reflexión IA", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Eliminar registro",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LabeledField(label: String, value: String) {
    if (value.isBlank()) return
    Text(
        text = "$label: $value",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface
    )
}
