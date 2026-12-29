package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ImpulseType
import com.example.model.TherapySession
import com.example.model.ToolCategory
import com.example.ui.components.PracticalToolsBottomSheet
import com.example.ui.theme.LocalPersonaColors
import kotlinx.coroutines.delay

@Composable
fun ActionsScreen(
    sessions: List<TherapySession>,
    onToggleActionDone: (String, Boolean) -> Unit,
    onOpenSession: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val personaColors = LocalPersonaColors.current
    var showToolsSheet by remember { mutableStateOf(false) }
    var toolsInitialCategory by remember { mutableStateOf(ToolCategory.BOUNDARIES) }

    val committed = remember(sessions) {
        sessions.filter { it.concreteAction.isNotBlank() || it.regulationTechnique.isNotBlank() }
    }
    val completedCount = committed.count { it.actionDone }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Sellos conductuales",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Cada acción ejecutada debilita la vieja creencia y fortalece tu autocontrol.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Interactive 90-second STOP Protocol timer
            item {
                StopNinetySecondTimerCard()
            }

            // Practical CBT Toolbox Card (Boundaries & Impulse Control)
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, personaColors.elenaAccent.copy(alpha = 0.25f)),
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
                                imageVector = Icons.Outlined.SelfImprovement,
                                contentDescription = null,
                                tint = personaColors.elenaAccent,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Caja de herramientas · TCC y Psicoanálisis",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Guiones copiables, protocolos paso a paso y guía para detectar y afrontar manipulación.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    toolsInitialCategory = ToolCategory.BOUNDARIES
                                    showToolsSheet = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = personaColors.elenaAccent),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("actions_tools_boundaries_button")
                            ) {
                                Text("Límites asertivos", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = {
                                    toolsInitialCategory = ToolCategory.IMPULSE
                                    showToolsSheet = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("actions_tools_impulse_button")
                            ) {
                                Text("Control de impulsos", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                toolsInitialCategory = ToolCategory.MANIPULATION
                                showToolsSheet = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("actions_tools_manipulation_button")
                        ) {
                            Text(
                                text = "Ante manipulación (Psicoanálisis + TCC)",
                                color = MaterialTheme.colorScheme.tertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Compromisos registrados",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (committed.isNotEmpty()) {
                        Surface(
                            color = personaColors.sealGreenContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "$completedCount / ${committed.size} cumplidas",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = personaColors.sealGreen,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (committed.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.TaskAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Todavía no hay acciones selladas",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Al cerrar un diálogo socrático o una sesión con la Dra. Elena, tu acción concreta aparecerá aquí.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(committed, key = { it.id }) { session ->
                    BehavioralSealCard(
                        session = session,
                        onToggle = { onToggleActionDone(session.id, !session.actionDone) },
                        onOpenSession = { onOpenSession(session.id) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showToolsSheet) {
        PracticalToolsBottomSheet(
            initialCategory = toolsInitialCategory,
            onDismiss = { showToolsSheet = false },
            onUseInChat = null
        )
    }
}

@Composable
private fun StopNinetySecondTimerCard() {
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

    val progressTarget = remaining.toFloat() / totalSeconds.toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(durationMillis = 450),
        label = "stop_timer_progress"
    )

    val phaseIndex = when {
        remaining > 70 -> 0 // S
        remaining > 45 -> 1 // T
        remaining > 20 -> 2 // O
        else -> 3 // P
    }

    val phaseLabels = listOf(
        "S · Detente" to "Frena el cuerpo y no respondas ni actúes aún.",
        "T · Toma aire" to "Inhala 4 s y exhala despacio durante 6–8 s.",
        "O · Observa" to "Nota la ola física del impulso sin pelear con ella.",
        "P · Procede" to "Elige la respuesta alineada con tus valores."
    )
    val trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
    val arcColor = personaColors.elenaAccent

    Surface(
        color = personaColors.elenaContainer.copy(alpha = 0.65f),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, personaColors.elenaAccent.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.timer_stop_title),
                style = MaterialTheme.typography.titleMedium,
                color = personaColors.onElenaContainer
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(108.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 10.dp.toPx()
                        val diameter = size.minDimension - strokeWidth
                        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = Size(diameter, diameter),
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = arcColor,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            topLeft = topLeft,
                            size = Size(diameter, diameter),
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "${remaining}s",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = personaColors.onElenaContainer
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = phaseLabels[phaseIndex].first,
                        style = MaterialTheme.typography.titleMedium,
                        color = personaColors.elenaAccent
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = phaseLabels[phaseIndex].second,
                        style = MaterialTheme.typography.bodySmall,
                        color = personaColors.onElenaContainer
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (remaining == 0) remaining = totalSeconds
                                running = !running
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = personaColors.elenaAccent),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("stop_timer_toggle")
                        ) {
                            Icon(
                                imageVector = if (running) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (running) "Pausar" else stringResource(R.string.timer_start))
                        }
                        OutlinedButton(
                            onClick = {
                                running = false
                                remaining = totalSeconds
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("stop_timer_reset")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.timer_reset),
                                tint = personaColors.elenaAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BehavioralSealCard(
    session: TherapySession,
    onToggle: () -> Unit,
    onOpenSession: () -> Unit
) {
    val personaColors = LocalPersonaColors.current
    val done = session.actionDone

    Surface(
        color = if (done) personaColors.sealGreenContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            1.dp,
            if (done) personaColors.sealGreen.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenSession)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            IconButton(
                onClick = onToggle,
                modifier = Modifier.testTag("action_toggle_${session.id}")
            ) {
                Icon(
                    imageVector = if (done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = if (done) "Marcar como pendiente" else "Marcar como cumplida",
                    tint = if (done) personaColors.sealGreen else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.concreteAction.ifBlank { session.regulationTechnique },
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium,
                        textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (session.parsedImpulseType != ImpulseType.NONE) {
                        Surface(
                            color = personaColors.elenaContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = session.parsedImpulseType.labelEs,
                                style = MaterialTheme.typography.labelSmall,
                                color = personaColors.elenaAccent,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
