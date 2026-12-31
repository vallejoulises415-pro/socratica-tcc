package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.SessionStartPreset
import com.example.model.SessionStatus
import com.example.model.TherapistActor
import com.example.model.TherapySession
import com.example.ui.components.PersonaAvatar
import com.example.ui.theme.LocalPersonaColors

@Composable
fun HomeScreen(
    userDisplayName: String?,
    sessions: List<TherapySession>,
    isCreating: Boolean,
    errorMessage: String?,
    onStartPreset: (SessionStartPreset) -> Unit,
    onResumeSession: (String) -> Unit,
    onToggleActionDone: (String, Boolean) -> Unit,
    onOpenActionsTab: () -> Unit,
    onOpenAppCheckSettings: () -> Unit = {},
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    isAiReadyLocally: Boolean = true,
    isUsingDirectGemini: Boolean = isAiReadyLocally,
    impulseStreakDays: Int = 0,
    impulseDiscreetMode: Boolean = false,
    onOpenImpulseModule: () -> Unit = {}
) {
    val personaColors = LocalPersonaColors.current
    val firstName = userDisplayName?.trim()?.substringBefore(" ")?.takeIf { it.isNotBlank() }
    val activeSessions = sessions.filter { it.parsedStatus == SessionStatus.IN_PROGRESS }
    val pendingActions = sessions.filter { it.concreteAction.isNotBlank() && !it.actionDone }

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
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (firstName != null) "Hola, $firstName" else "Tu espacio reflexivo",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "¿Qué te gustaría examinar hoy?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenAppCheckSettings,
                            modifier = Modifier.testTag("app_check_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VpnKey,
                                contentDescription = stringResource(R.string.app_check_settings_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Logout,
                                contentDescription = stringResource(R.string.sign_out),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Optional error banner
            if (!errorMessage.isNullOrBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            // Setup or upgrade banner to encourage Direct Gemini API over legacy Firebase AI
            if (!isUsingDirectGemini) {
                item {
                    val isUpgrade = isAiReadyLocally
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(if (isUpgrade) "upgrade_direct_gemini_card" else "local_ai_setup_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(15.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.VpnKey,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isUpgrade) {
                                        "Usando Firebase AI · Cambia a Gemini directo"
                                    } else {
                                        "Activa Gemini para uso local (1 min)"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Text(
                                text = if (isUpgrade) {
                                    "Para evitar errores inesperados de Firebase en uso local, conecta tu API key gratuita de Google AI Studio (1 min)."
                                } else {
                                    "Conecta tu API key gratuita de Google AI Studio para chatear desde este APK sin bloqueos de Firebase App Check."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Button(
                                onClick = onOpenAppCheckSettings,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isUpgrade) "Activar Gemini directo" else "Configurar clave de Gemini",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            // Private Local Impulse Recovery Module Card
            item {
                ImpulseModuleLaunchCard(
                    streakDays = impulseStreakDays,
                    discreetMode = impulseDiscreetMode,
                    onClick = onOpenImpulseModule
                )
            }

            // Mode 1: Socratic CBT Restructuring Card
            item {
                SessionModeLaunchCard(
                    actor = TherapistActor.SOCRATIC_CBT,
                    badge = "TCC · 4 DEBATES PROFUNDOS",
                    title = stringResource(R.string.mode_cbt_title),
                    description = stringResource(R.string.mode_cbt_subtitle),
                    chips = listOf("Evidencia", "Costo oculto", "Peor caso", "Acción"),
                    gradientStart = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    gradientEnd = MaterialTheme.colorScheme.surface,
                    accentColor = MaterialTheme.colorScheme.primary,
                    buttonLabel = "Nueva reestructuración",
                    isLoading = isCreating,
                    testTag = "start_socratic_button",
                    onClick = { onStartPreset(SessionStartPreset.SOCRATIC_CBT) }
                )
            }

            // Mode 2: Sigmund Freud -> Calm Handover to Dra. Elena (TCC)
            item {
                SessionModeLaunchCard(
                    actor = TherapistActor.FREUD,
                    secondaryActor = TherapistActor.ELENA_TCC,
                    badge = "PSICOANÁLISIS ACTIVO → RELEVO TCC",
                    title = stringResource(R.string.mode_freud_title),
                    description = stringResource(R.string.mode_freud_subtitle),
                    chips = listOf("Defensas", "Resistencias", "Lapsus", "Relevo TCC"),
                    gradientStart = personaColors.freudContainer.copy(alpha = 0.88f),
                    gradientEnd = MaterialTheme.colorScheme.surface,
                    accentColor = personaColors.freudAccent,
                    buttonLabel = "Entrar al diván",
                    isLoading = isCreating,
                    testTag = "start_freud_button",
                    onClick = { onStartPreset(SessionStartPreset.FREUD_DIVAN) }
                )
            }

            // Mode 3: Direct Dra. Elena (Boundaries & Impulse Tools)
            item {
                SessionModeLaunchCard(
                    actor = TherapistActor.ELENA_TCC,
                    badge = "TCC PRÁCTICA · LÍMITES E IMPULSOS",
                    title = stringResource(R.string.mode_elena_title),
                    description = stringResource(R.string.mode_elena_subtitle),
                    chips = listOf("Límites", "DEAR MAN", "STOP 90s", "Impulsos"),
                    gradientStart = personaColors.elenaContainer.copy(alpha = 0.88f),
                    gradientEnd = MaterialTheme.colorScheme.surface,
                    accentColor = personaColors.elenaAccent,
                    buttonLabel = "Trabajar límites o impulsos",
                    isLoading = isCreating,
                    testTag = "start_elena_button",
                    onClick = { onStartPreset(SessionStartPreset.ELENA_LIMITS_IMPULSES) }
                )
            }

            // Mode 4: Manipulation Radar (Psychoanalysis + CBT)
            item {
                SessionModeLaunchCard(
                    actor = TherapistActor.FREUD,
                    secondaryActor = TherapistActor.ELENA_TCC,
                    badge = "RADAR DE MANIPULACIÓN · PSICOANÁLISIS + TCC",
                    title = stringResource(R.string.mode_manipulation_title),
                    description = stringResource(R.string.mode_manipulation_subtitle),
                    chips = listOf("Gaslighting", "DARVO", "Culpa/FOG", "Defensa TCC"),
                    gradientStart = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.88f),
                    gradientEnd = MaterialTheme.colorScheme.surface,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    buttonLabel = "Analizar posible manipulación",
                    isLoading = isCreating,
                    testTag = "start_manipulation_button",
                    onClick = { onStartPreset(SessionStartPreset.MANIPULATION_RADAR) }
                )
            }

            // Resume active session if present
            if (activeSessions.isNotEmpty()) {
                item {
                    val latest = activeSessions.first()
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Retomar sesión en curso",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onResumeSession(latest.id) }
                            .testTag("resume_session_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PersonaAvatar(actor = latest.parsedActor, size = 40.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = latest.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${latest.parsedActor.displayName} · ${latest.parsedStage.labelEs}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                    contentDescription = stringResource(R.string.resume_session),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            LinearProgressIndicator(
                                progress = { latest.progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = if (latest.parsedActor == TherapistActor.FREUD) {
                                    personaColors.freudAccent
                                } else if (latest.parsedActor == TherapistActor.ELENA_TCC) {
                                    personaColors.elenaAccent
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        }
                    }
                }
            }

            // Pending behavioral action seal
            if (pendingActions.isNotEmpty()) {
                item {
                    val seal = pendingActions.first()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tu próximo sello conductual",
                            style = MaterialTheme.typography.titleMedium
                        )
                        TextButton(onClick = onOpenActionsTab) {
                            Text("Ver todas (${pendingActions.size})")
                        }
                    }
                    Surface(
                        color = personaColors.sealGreenContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, personaColors.sealGreen.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onToggleActionDone(seal.id, !seal.actionDone) },
                                modifier = Modifier.testTag("home_seal_toggle")
                            ) {
                                Icon(
                                    imageVector = if (seal.actionDone) Icons.Outlined.CheckCircle
                                    else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = "Marcar acción cumplida",
                                    tint = personaColors.sealGreen,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = seal.concreteAction,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = seal.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Grounding shortcut tip
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onOpenActionsTab() }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(personaColors.elenaContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Spa,
                                contentDescription = null,
                                tint = personaColors.elenaAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "¿Cuesta poner un límite, frenar un impulso o detectar manipulación?",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Abre la caja de herramientas TCC y Psicoanálisis (y el temporizador STOP de 90 s) en Acciones.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SessionModeLaunchCard(
    actor: TherapistActor,
    secondaryActor: TherapistActor? = null,
    badge: String,
    title: String,
    description: String,
    chips: List<String>,
    gradientStart: Color,
    gradientEnd: Color,
    accentColor: Color,
    buttonLabel: String,
    isLoading: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.22f)),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .background(Brush.linearGradient(listOf(gradientStart, gradientEnd)))
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = accentColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                if (secondaryActor != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
                        PersonaAvatar(actor = actor, size = 46.dp)
                        PersonaAvatar(actor = secondaryActor, size = 46.dp)
                    }
                } else {
                    PersonaAvatar(actor = actor, size = 50.dp)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                chips.forEach { label ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.18f))
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onClick,
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag(testTag)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(buttonLabel, style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImpulseModuleLaunchCard(
    streakDays: Int,
    discreetMode: Boolean,
    onClick: () -> Unit
) {
    val personaColors = LocalPersonaColors.current
    val accent = personaColors.sealGreen
    val badge = if (discreetMode) "AUTOCONTROL · 100 % PRIVADO" else "MÓDULO PRIVADO TCC · 100 % LOCAL"
    val title = stringResource(
        if (discreetMode) R.string.mode_impulse_discreet_title else R.string.mode_impulse_title
    )
    val description = stringResource(
        if (discreetMode) R.string.mode_impulse_discreet_subtitle else R.string.mode_impulse_subtitle
    )
    val chips = if (discreetMode) {
        listOf("Hábitos", "Respiración", "Fichas", "Registro")
    } else {
        listOf("Sustitución", "Grounding", "Sublimación", "Fichas")
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            personaColors.sealGreenContainer.copy(alpha = 0.9f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = accent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (streakDays > 0) {
                        Surface(
                            color = accent,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "$streakDays días",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                chips.forEach { label ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.2f))
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onClick,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("start_impulse_module_button")
            ) {
                Text(
                    text = if (discreetMode) "Abrir espacio privado" else "Abrir módulo de autocontrol",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
