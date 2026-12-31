package com.example.impulse.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.impulse.model.BreathingPattern
import com.example.impulse.model.ImpulseCbtCatalog
import com.example.ui.theme.LocalPersonaColors
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostponementDelayTimerCard(
    modifier: Modifier = Modifier,
    initialMinutes: Int = 10
) {
    val personaColors = LocalPersonaColors.current
    val options = remember { listOf(5, 10, 15, 20) }
    var selectedMinutes by remember { mutableIntStateOf(if (initialMinutes in options) initialMinutes else 10) }
    var remainingSeconds by remember(selectedMinutes) { mutableIntStateOf(selectedMinutes * 60) }
    var running by remember { mutableStateOf(false) }

    val totalSeconds = selectedMinutes * 60
    LaunchedEffect(running, remainingSeconds) {
        if (running && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
            if (remainingSeconds == 0) {
                running = false
            }
        }
    }

    val progressTarget = if (totalSeconds > 0) remainingSeconds.toFloat() / totalSeconds.toFloat() else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(durationMillis = 350),
        label = "postpone_timer_progress"
    )
    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val formatted = String.format(Locale.US, "%02d:%02d", mins, secs)

    Surface(
        color = personaColors.elenaContainer.copy(alpha = 0.58f),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, personaColors.elenaAccent.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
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
                    imageVector = Icons.Outlined.HourglassTop,
                    contentDescription = null,
                    tint = personaColors.elenaAccent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Temporizador de postergación",
                    style = MaterialTheme.typography.titleMedium,
                    color = personaColors.onElenaContainer
                )
            }
            Text(
                text = "No prohíbes para siempre: pospones la decisión mientras el pico fisiológico sube y baja por sí solo.",
                style = MaterialTheme.typography.bodySmall,
                color = personaColors.onElenaContainer.copy(alpha = 0.88f)
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { m ->
                    FilterChip(
                        selected = selectedMinutes == m,
                        onClick = {
                            running = false
                            selectedMinutes = m
                            remainingSeconds = m * 60
                        },
                        label = { Text("$m min") }
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                val arcColor = personaColors.elenaAccent
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(98.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 9.dp.toPx()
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
                        text = formatted,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = personaColors.onElenaContainer
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = when {
                            remainingSeconds == 0 -> "¡Pausa completada! Reevalúa ahora desde la calma."
                            running -> "Respira y realiza el grounding mientras corre el tiempo."
                            else -> "Elige una duración y activa la pausa antes de decidir."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = personaColors.onElenaContainer
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (remainingSeconds == 0) remainingSeconds = totalSeconds
                                running = !running
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = personaColors.elenaAccent),
                            modifier = Modifier.testTag("postpone_timer_toggle")
                        ) {
                            Icon(
                                imageVector = if (running) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (running) "Pausar" else "Iniciar")
                        }
                        OutlinedButton(
                            onClick = {
                                running = false
                                remainingSeconds = totalSeconds
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Reiniciar temporizador",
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
fun GuidedBreathingCard(
    modifier: Modifier = Modifier
) {
    val personaColors = LocalPersonaColors.current
    var pattern by remember { mutableStateOf(BreathingPattern.PHYSIOLOGICAL_SIGH) }
    var running by remember { mutableStateOf(false) }
    var phaseIndex by remember(pattern) { mutableIntStateOf(0) }
    var phaseRemaining by remember(pattern) { mutableIntStateOf(pattern.phases.first().seconds) }
    var cyclesCompleted by remember(pattern) { mutableIntStateOf(0) }

    val currentPhase = pattern.phases.getOrElse(phaseIndex) { pattern.phases.first() }

    LaunchedEffect(running, pattern, phaseIndex, phaseRemaining) {
        if (!running) return@LaunchedEffect
        delay(1000L)
        if (phaseRemaining > 1) {
            phaseRemaining -= 1
        } else {
            val nextIdx = (phaseIndex + 1) % pattern.phases.size
            if (nextIdx == 0) cyclesCompleted += 1
            phaseIndex = nextIdx
            phaseRemaining = pattern.phases[nextIdx].seconds
        }
    }

    val circleScale by animateFloatAsState(
        targetValue = if (running) currentPhase.targetScale else 0.52f,
        animationSpec = tween(durationMillis = (currentPhase.seconds * 800).coerceAtLeast(450)),
        label = "breathing_circle_scale"
    )

    val outerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    val innerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
    val ringColor = personaColors.elenaAccent.copy(alpha = 0.4f)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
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
                    imageVector = Icons.Outlined.Air,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Control de la respiración",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BreathingPattern.entries.forEach { item ->
                    FilterChip(
                        selected = pattern == item,
                        onClick = {
                            running = false
                            pattern = item
                            phaseIndex = 0
                            phaseRemaining = item.phases.first().seconds
                            cyclesCompleted = 0
                        },
                        label = { Text(item.labelEs) }
                    )
                }
            }

            Text(
                text = pattern.descriptionEs,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
            ) {
                Canvas(modifier = Modifier.size(156.dp)) {
                    val maxRadius = size.minDimension / 2f
                    drawCircle(
                        color = outerColor,
                        radius = maxRadius
                    )
                    drawCircle(
                        color = ringColor,
                        radius = maxRadius * circleScale,
                        style = Stroke(width = 3.dp.toPx())
                    )
                    drawCircle(
                        color = innerColor,
                        radius = (maxRadius * 0.86f) * circleScale
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (running) "${phaseRemaining}s" else "Listo",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Text(
                        text = if (running) currentPhase.labelEs else "Toca Iniciar",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (cyclesCompleted > 0) "Ciclos completados: $cyclesCompleted" else "Acompaña el círculo con tu aire",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { running = !running },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("breathing_toggle")
                    ) {
                        Icon(
                            imageVector = if (running) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (running) "Pausar" else "Iniciar")
                    }
                    if (cyclesCompleted > 0 || phaseIndex > 0) {
                        OutlinedButton(
                            onClick = {
                                running = false
                                phaseIndex = 0
                                phaseRemaining = pattern.phases.first().seconds
                                cyclesCompleted = 0
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Reiniciar respiración",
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
fun InteractiveGroundingCard(
    modifier: Modifier = Modifier
) {
    val personaColors = LocalPersonaColors.current
    var checkedIds by remember { mutableStateOf(emptySet<String>()) }
    val steps = ImpulseCbtCatalog.grounding54321Steps
    val progress = checkedIds.size.toFloat() / steps.size.toFloat()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Spa,
                        contentDescription = null,
                        tint = personaColors.sealGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Grounding 5–4–3–2–1",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "${checkedIds.size} / ${steps.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = personaColors.sealGreen
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = personaColors.sealGreen,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )

            steps.forEach { step ->
                val done = step.id in checkedIds
                Surface(
                    color = if (done) {
                        personaColors.sealGreenContainer.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (done) personaColors.sealGreen.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            checkedIds = if (done) checkedIds - step.id else checkedIds + step.id
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(
                                    if (done) personaColors.sealGreen
                                    else MaterialTheme.colorScheme.primaryContainer
                                )
                        ) {
                            Text(
                                text = step.countLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (done) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = step.senseTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = step.prompt,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (done) Icons.Outlined.CheckCircle
                            else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = if (done) "Completado" else "Marcar sentido",
                            tint = if (done) personaColors.sealGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (checkedIds.size == steps.size) {
                Text(
                    text = "Anclaje completo. Vuelve a notar la intensidad de tu impulso en el cuerpo.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = personaColors.sealGreen
                )
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Anclajes somáticos rápidos",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            ImpulseCbtCatalog.quickSomaticResets.forEach { tip ->
                Text(
                    text = "• $tip",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
