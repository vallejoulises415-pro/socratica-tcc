package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.dp
import com.example.model.ManipulationDetector
import com.example.model.PracticalTool
import com.example.model.PracticalToolsCatalog
import com.example.model.ToolCategory
import com.example.ui.theme.LocalPersonaColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticalToolsBottomSheet(
    initialCategory: ToolCategory = ToolCategory.BOUNDARIES,
    onDismiss: () -> Unit,
    onUseInChat: ((String) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val personaColors = LocalPersonaColors.current
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var expandedToolId by remember(selectedCategory) {
        mutableStateOf(PracticalToolsCatalog.forCategory(selectedCategory).firstOrNull()?.id)
    }

    val activeAccent = if (selectedCategory == ToolCategory.MANIPULATION) {
        MaterialTheme.colorScheme.tertiary
    } else {
        personaColors.elenaAccent
    }
    val activeContainer = if (selectedCategory == ToolCategory.MANIPULATION) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        personaColors.elenaContainer
    }
    val activeOnContainer = if (selectedCategory == ToolCategory.MANIPULATION) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        personaColors.onElenaContainer
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Herramientas prácticas · TCC y Psicoanálisis",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Guiones y protocolos breves para sostener límites con calma, frenar impulsos y detectar o desarmar manipulación.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolCategory.entries.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category.shortLabelEs) },
                        modifier = Modifier.testTag("tool_tab_${category.name.lowercase()}")
                    )
                }
            }

            if (selectedCategory == ToolCategory.IMPULSE) {
                CompactStopTimerCard()
            }

            if (selectedCategory == ToolCategory.MANIPULATION) {
                ManipulationSignalsGuideCard(onUseInChat = onUseInChat)
            }

            val tools = remember(selectedCategory) {
                PracticalToolsCatalog.forCategory(selectedCategory)
            }
            tools.forEach { tool ->
                PracticalToolCard(
                    tool = tool,
                    expanded = expandedToolId == tool.id,
                    accentColor = activeAccent,
                    containerColor = activeContainer,
                    onContainerColor = activeOnContainer,
                    onToggleExpand = {
                        expandedToolId = if (expandedToolId == tool.id) null else tool.id
                    },
                    onUseInChat = onUseInChat
                )
            }
        }
    }
}

@Composable
private fun ManipulationSignalsGuideCard(
    onUseInChat: ((String) -> Unit)?
) {
    var expanded by remember { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.tertiary
    val container = MaterialTheme.colorScheme.tertiaryContainer
    val onContainer = MaterialTheme.colorScheme.onTertiaryContainer

    Surface(
        color = container.copy(alpha = 0.65f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { expanded = !expanded }
            .testTag("manipulation_guide_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Guía rápida: 10 señales de manipulación",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = onContainer
                    )
                    Text(
                        text = "Cómo suena, clave psicoanalítica y contra-movimiento TCC.",
                        style = MaterialTheme.typography.bodySmall,
                        color = onContainer.copy(alpha = 0.85f)
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Contraer guía" else "Expandir guía",
                    tint = accent
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ManipulationDetector.tacticsCatalog.forEach { tactic ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.2f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = tactic.name,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = accent
                                )
                                Text(
                                    text = "Suena así: ${tactic.howItSounds}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Psicoanálisis: ${tactic.psychoanalyticKey}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "TCC: ${tactic.cbtCounterMove}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    if (onUseInChat != null) {
                        Button(
                            onClick = {
                                onUseInChat(
                                    "Quiero contarte una situación con citas literales para evaluar si hay manipulación y recibir herramientas de Psicoanálisis y TCC."
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("analyze_manipulation_in_chat_button")
                        ) {
                            Text("Analizar una situación en el chat")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactStopTimerCard() {
    val personaColors = LocalPersonaColors.current
    val totalSeconds = 90
    var remaining by remember { mutableIntStateOf(totalSeconds) }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(running, remaining) {
        if (running && remaining > 0) {
            delay(1000L)
            remaining -= 1
            if (remaining == 0) running = false
        }
    }

    val phaseText = when {
        remaining > 70 -> "S · Detente: no respondas ni actúes aún."
        remaining > 45 -> "T · Toma aire: inhala 4 s, exhala 6–8 s."
        remaining > 20 -> "O · Observa la ola física sin obedecerla."
        else -> "P · Procede según tus valores."
    }

    Surface(
        color = personaColors.elenaContainer.copy(alpha = 0.7f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, personaColors.elenaAccent.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pausa rápida STOP · 90 s",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = personaColors.onElenaContainer
                    )
                    Text(
                        text = phaseText,
                        style = MaterialTheme.typography.bodySmall,
                        color = personaColors.onElenaContainer
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "${remaining}s",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = personaColors.elenaAccent
                )
            }

            LinearProgressIndicator(
                progress = { remaining.toFloat() / totalSeconds.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = personaColors.elenaAccent,
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (remaining == 0) remaining = totalSeconds
                        running = !running
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = personaColors.elenaAccent),
                    modifier = Modifier.height(40.dp)
                ) {
                    Icon(
                        imageVector = if (running) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (running) "Pausar" else "Iniciar")
                }
                OutlinedButton(
                    onClick = {
                        running = false
                        remaining = totalSeconds
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Reiniciar temporizador",
                        tint = personaColors.elenaAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PracticalToolCard(
    tool: PracticalTool,
    expanded: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    containerColor: androidx.compose.ui.graphics.Color,
    onContainerColor: androidx.compose.ui.graphics.Color,
    onToggleExpand: () -> Unit,
    onUseInChat: ((String) -> Unit)?
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800L)
            copied = false
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            1.dp,
            if (expanded) accentColor.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onToggleExpand)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tool.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tool.whenToUse,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Contraer" else "Expandir",
                    tint = accentColor
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tool.steps.forEachIndexed { index, step ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "${index + 1}.",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = accentColor
                            )
                            Text(
                                text = step,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Surface(
                        color = containerColor.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "GUION / PLANTILLA LISTA",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = accentColor
                                )
                                TextButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(
                                            ClipData.newPlainText(tool.title, tool.scriptExample)
                                        )
                                        copied = true
                                    },
                                    modifier = Modifier.testTag("copy_tool_${tool.id}")
                                ) {
                                    Icon(
                                        imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (copied) "Copiado" else "Copiar",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accentColor
                                    )
                                }
                            }
                            Text(
                                text = "«${tool.scriptExample}»",
                                style = MaterialTheme.typography.bodySmall,
                                color = onContainerColor
                            )
                        }
                    }

                    if (onUseInChat != null) {
                        Button(
                            onClick = { onUseInChat(tool.chatPracticePrompt) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("practice_tool_${tool.id}")
                        ) {
                            Text("Practicar con la terapeuta")
                        }
                    }
                }
            }
        }
    }
}
