package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.SessionMode
import com.example.model.TherapySession
import com.example.ui.theme.LocalPersonaColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordBottomSheet(
    session: TherapySession,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val personaColors = LocalPersonaColors.current
    val accent = actorAccentColor(session.parsedActor)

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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.record_sheet_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${session.parsedMode.shortLabelEs} · ${session.parsedStage.labelEs}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${(session.progressFraction * 100).toInt()}%",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )
            }

            LinearProgressIndicator(
                progress = { session.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = accent,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )

            Spacer(modifier = Modifier.height(4.dp))

            if (session.parsedMode == SessionMode.SOCRATIC_CBT) {
                RecordFieldCard("1. Evento desencadenante (A)", session.triggerEvent)
                RecordFieldCard("2. Pensamiento automático / Creencia (B)", session.automaticThought)
                RecordFieldCard(
                    "3. Emoción principal inicial (C)",
                    if (session.primaryEmotion.isNotBlank()) {
                        "${session.primaryEmotion} (${session.initialIntensity}%)"
                    } else ""
                )
                RecordFieldCard("Debate 1 · Evidencia objetiva", session.evidenceSummary)
                RecordFieldCard("Debate 2 · Utilidad de la creencia", session.utilitySummary)
                RecordFieldCard("Debate 3 · Lo peor que podría pasar", session.worstCaseSummary)
                RecordFieldCard(
                    "Debate 4 · Conclusión y ánimo final",
                    buildString {
                        if (session.userConclusion.isNotBlank()) append(session.userConclusion)
                        if (session.finalEmotion.isNotBlank() || session.finalIntensity > 0L) {
                            if (isNotEmpty()) append("\n")
                            append("Ánimo: ${session.finalEmotion.ifBlank { "Evaluado" }} (${session.finalIntensity}%)")
                        }
                    }
                )
                if (session.detectedManipulations.isNotEmpty() || session.isManipulationFocusSession) {
                    RecordFieldCard(
                        label = "Tácticas de manipulación detectadas",
                        value = session.detectedManipulations.joinToString("\n") { "• $it" },
                        highlighted = session.detectedManipulations.isNotEmpty(),
                        highlightColor = MaterialTheme.colorScheme.tertiaryContainer,
                        highlightAccent = MaterialTheme.colorScheme.tertiary
                    )
                }
                RecordFieldCard(
                    label = "Sello conductual · Acción concreta",
                    value = session.concreteAction,
                    highlighted = true,
                    highlightColor = personaColors.sealGreenContainer,
                    highlightAccent = personaColors.sealGreen
                )
            } else {
                RecordFieldCard("Terapeuta activo", session.parsedActor.displayName)
                if (!session.isDirectElenaSession) {
                    RecordFieldCard(
                        "Nivel de sobreanálisis",
                        if (session.handoverTriggered) {
                            "Relevo calmado activado hacia Dra. Elena (TCC)"
                        } else {
                            "${session.overanalysisCount} señal(es) detectada(s)"
                        }
                    )
                    RecordFieldCard(
                        label = "Mecanismos de defensa del yo",
                        value = session.defenseMechanisms.joinToString("\n") { "• $it" },
                        highlighted = session.defenseMechanisms.isNotEmpty(),
                        highlightColor = personaColors.freudContainer,
                        highlightAccent = personaColors.freudAccent
                    )
                    RecordFieldCard(
                        label = "Resistencias señaladas",
                        value = session.detectedResistances.joinToString("\n") { "• $it" },
                        highlighted = session.detectedResistances.isNotEmpty(),
                        highlightColor = personaColors.freudContainer,
                        highlightAccent = personaColors.freudAccent
                    )
                    RecordFieldCard(
                        "Sueños / Lapsus / Patrones detectados",
                        session.unconsciousPatterns.joinToString(" · ")
                    )
                }
                if (session.detectedManipulations.isNotEmpty() || session.isManipulationFocusSession) {
                    RecordFieldCard(
                        label = "Tácticas de manipulación detectadas",
                        value = session.detectedManipulations.joinToString("\n") { "• $it" },
                        highlighted = session.detectedManipulations.isNotEmpty(),
                        highlightColor = MaterialTheme.colorScheme.tertiaryContainer,
                        highlightAccent = MaterialTheme.colorScheme.tertiary
                    )
                }
                RecordFieldCard("Perfil de impulso", session.parsedImpulseType.labelEs)
                RecordFieldCard("Técnica y herramientas prácticas TCC", session.regulationTechnique)
                RecordFieldCard(
                    label = "Acción / Protocolo comprometido",
                    value = session.concreteAction,
                    highlighted = true,
                    highlightColor = personaColors.elenaContainer,
                    highlightAccent = personaColors.elenaAccent
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Ficha: ${session.title}")
                        putExtra(Intent.EXTRA_TEXT, session.formatForExport())
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Compartir ficha"))
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("export_record_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.export_record))
            }
        }
    }
}

@Composable
private fun RecordFieldCard(
    label: String,
    value: String,
    highlighted: Boolean = false,
    highlightColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surface,
    highlightAccent: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary
) {
    Surface(
        color = if (highlighted) highlightColor.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            if (highlighted) highlightAccent.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (highlighted && value.isNotBlank()) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = highlightAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                }
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (highlighted) highlightAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value.ifBlank { "Pendiente de explorar en el diálogo…" },
                style = MaterialTheme.typography.bodyMedium,
                color = if (value.isBlank()) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}
