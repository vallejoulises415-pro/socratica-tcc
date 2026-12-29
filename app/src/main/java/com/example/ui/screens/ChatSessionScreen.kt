package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.SessionMode
import com.example.model.SessionStage
import com.example.model.SessionStatus
import com.example.model.TherapistActor
import com.example.model.TherapySession
import com.example.model.ToolCategory
import com.example.ui.components.AppCheckConfigSheet
import com.example.ui.components.PersonaAvatar
import com.example.ui.components.PracticalToolsBottomSheet
import com.example.ui.components.RecordBottomSheet
import com.example.ui.components.actorAccentColor
import com.example.ui.components.actorContainerColor
import com.example.ui.theme.LocalPersonaColors
import com.example.viewmodel.ChatSendState
import kotlin.math.roundToInt

@Composable
fun ChatSessionScreen(
    session: TherapySession?,
    messages: List<ChatMessage>,
    sendState: ChatSendState,
    recommendedToolCategory: ToolCategory? = null,
    onSendMessage: (String) -> Unit,
    onRetryFailed: () -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var inputText by rememberSaveable { mutableStateOf("") }
    var showRecordSheet by remember { mutableStateOf(false) }
    var showToolsSheet by remember { mutableStateOf(false) }
    var showAppCheckSheet by remember { mutableStateOf(false) }
    var toolsInitialCategory by remember { mutableStateOf(ToolCategory.BOUNDARIES) }
    var intensitySliderValue by remember { mutableFloatStateOf(70f) }

    val listState = rememberLazyListState()
    val personaColors = LocalPersonaColors.current

    LaunchedEffect(messages.size, sendState) {
        val target = messages.size + (if (sendState is ChatSendState.Thinking) 1 else 0)
        if (target > 0) {
            listState.animateScrollToItem((target - 1).coerceAtLeast(0))
        }
    }

    if (session == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    val actor = session.parsedActor
    val accentTarget = actorAccentColor(actor)
    val bannerTarget = actorContainerColor(actor)
    val accentColor by animateColorAsState(accentTarget, label = "persona_accent")
    val bannerColor by animateColorAsState(bannerTarget, label = "persona_banner")
    val isCompleted = session.parsedStatus == SessionStatus.COMPLETED
    val isThinking = sendState is ChatSendState.Thinking

    val showIntensityHelper = !isCompleted && (
        session.parsedStage == SessionStage.INTAKE_EMOTION ||
            session.parsedStage == SessionStage.DEBATE_CONCLUSION
        )

    val quickChips = remember(session.parsedMode, session.parsedStage, actor, messages.size, session.isManipulationFocusSession) {
        when {
            isCompleted -> emptyList()
            session.isManipulationFocusSession && messages.size <= 2 -> listOf(
                "Me dice que estoy exagerando y que eso nunca pasó",
                "Cuando pongo un límite se enoja y termino pidiendo perdón yo",
                "Me aplica la ley del hielo cuando no hago lo que quiere",
                "Alterna cariño extremo y frialdad sin explicación"
            )
            session.parsedMode == SessionMode.SOCRATIC_CBT -> when (session.parsedStage) {
                SessionStage.INTAKE_EVENT -> listOf(
                    "Mi jefe no respondió mi mensaje importante",
                    "Discutí con alguien cercano hace poco"
                )
                SessionStage.INTAKE_THOUGHT -> listOf(
                    "Pensé que todo va a salir mal y es mi culpa",
                    "Creí que no soy suficientemente capaz"
                )
                SessionStage.INTAKE_EMOTION -> listOf(
                    "Ansiedad al 80%",
                    "Frustración y tristeza al 75%"
                )
                SessionStage.DEBATE_EVIDENCE,
                SessionStage.DEBATE_UTILITY,
                SessionStage.DEBATE_WORST_CASE,
                SessionStage.DEBATE_CONCLUSION -> listOf(
                    "Profundicemos más en esta pregunta"
                )
                SessionStage.ACTION_SEAL -> listOf(
                    "Escribiré para aclarar sin disculparme de más",
                    "Haré un primer paso de 10 min sin postergarlo"
                )
                else -> emptyList()
            }
            actor == TherapistActor.FREUD && messages.size <= 2 -> listOf(
                "Soñé que llegaba tarde y no podía hablar",
                "Tuve un lapsus incómodo y sigo dándole vueltas",
                "Siempre repito lo mismo y no entiendo por qué no actúo"
            )
            actor == TherapistActor.ELENA_TCC && session.parsedStage == SessionStage.TCC_IMPULSE_ASSESS -> listOf(
                "Me cuesta poner un límite sin culpa",
                "Siento un impulso fuerte y no quiero ceder",
                "Me paralizo y evito actuar (impulso inhibido)",
                "Siento rabia y reacciono sin filtro (impulso explosivo)"
            )
            else -> emptyList()
        }
    }

    val openToolsSheet: (ToolCategory) -> Unit = { category ->
        toolsInitialCategory = category
        showToolsSheet = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        // Dynamic Persona Top Header
        Surface(
            color = bannerColor.copy(alpha = 0.72f),
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd),
                            tint = accentColor
                        )
                    }
                    PersonaAvatar(actor = actor, size = 42.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = actor.displayName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (session.parsedMode == SessionMode.FREUD_DIVAN && actor == TherapistActor.FREUD) {
                                "${actor.roleSubtitle} · Sobreanálisis ${session.overanalysisCount}/2"
                            } else {
                                session.parsedStage.labelEs
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            val defaultCat = recommendedToolCategory ?: if (
                                session.isManipulationFocusSession || session.detectedManipulations.isNotEmpty()
                            ) {
                                ToolCategory.MANIPULATION
                            } else {
                                ToolCategory.BOUNDARIES
                            }
                            openToolsSheet(defaultCat)
                        },
                        modifier = Modifier.testTag("open_tools_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SelfImprovement,
                            contentDescription = stringResource(R.string.open_tools_cd),
                            tint = accentColor
                        )
                    }
                    IconButton(
                        onClick = { showRecordSheet = true },
                        modifier = Modifier.testTag("open_record_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Assignment,
                            contentDescription = stringResource(R.string.open_record_cd),
                            tint = accentColor
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { session.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = accentColor,
                    trackColor = accentColor.copy(alpha = 0.14f)
                )

                val showFreudPills = session.parsedMode == SessionMode.FREUD_DIVAN &&
                    actor == TherapistActor.FREUD &&
                    (session.defenseMechanisms.isNotEmpty() || session.detectedResistances.isNotEmpty())
                val showManipulationPills = session.detectedManipulations.isNotEmpty()

                if (showFreudPills || showManipulationPills) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showRecordSheet = true }
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        session.detectedManipulations.take(3).forEach { tactic ->
                            val shortLabel = tactic.substringBefore(":").trim().take(28)
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = "Manipulación: $shortLabel",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (showFreudPills) {
                            session.defenseMechanisms.take(3).forEach { defense ->
                                val shortLabel = defense.substringBefore(":").trim().take(28)
                                Surface(
                                    color = personaColors.freudAccent.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "Defensa: $shortLabel",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = personaColors.freudAccent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            session.detectedResistances.take(2).forEach { resistance ->
                                val shortLabel = resistance.substringBefore(":").trim().take(28)
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, personaColors.freudAccent.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = "Resistencia: $shortLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = personaColors.onFreudContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Messages List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                ChatBubble(
                    message = msg,
                    userBubbleColor = accentColor
                )
            }

            if (isThinking) {
                item(key = "thinking_bubble") {
                    ThinkingBubble(
                        actor = actor,
                        accentColor = accentColor
                    )
                }
            }

            if (isCompleted) {
                item(key = "completed_seal_card") {
                    Surface(
                        color = personaColors.sealGreenContainer,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, personaColors.sealGreen.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = personaColors.sealGreen,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Reestructuración sellada",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = personaColors.sealGreen
                            )
                            if (session.concreteAction.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "“${session.concreteAction}”",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { showRecordSheet = true },
                                colors = ButtonDefaults.buttonColors(containerColor = personaColors.sealGreen),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("view_final_record_button")
                            ) {
                                Text("Ver y compartir ficha")
                            }
                        }
                    }
                }
            }
        }

        // Real error banner with retry (no silent mock fallbacks)
        AnimatedVisibility(
            visible = sendState is ChatSendState.Error,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val err = sendState as? ChatSendState.Error
            if (err != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = err.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (err.isAppCheckError || err.needsAiConfig) {
                                Button(
                                    onClick = { showAppCheckSheet = true },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("open_app_check_from_error_button")
                                ) {
                                    Text("Configurar IA", style = MaterialTheme.typography.labelMedium)
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            TextButton(
                                onClick = onRetryFailed,
                                modifier = Modifier.testTag("retry_send_button")
                            ) {
                                Text(stringResource(R.string.retry))
                            }
                            TextButton(onClick = onDismissError) {
                                Text("OK")
                            }
                        }
                    }
                }
            }
        }

        // Optional inline intensity helper slider
        if (showIntensityHelper && !isThinking) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Intensidad: ${intensitySliderValue.roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = accentColor,
                        modifier = Modifier.width(108.dp)
                    )
                    Slider(
                        value = intensitySliderValue,
                        onValueChange = { intensitySliderValue = it },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = accentColor,
                            activeTrackColor = accentColor
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            val pct = intensitySliderValue.roundToInt()
                            inputText = if (inputText.isBlank()) "$pct%" else "$inputText ($pct%)"
                        },
                        modifier = Modifier.testTag("insert_intensity_button")
                    ) {
                        Text("Insertar")
                    }
                }
            }
        }

        // Quick practical tools bar for Dra. Elena, manipulation radar, or AI-recommended tools
        if (!isCompleted && (
                actor == TherapistActor.ELENA_TCC ||
                    recommendedToolCategory != null ||
                    session.isManipulationFocusSession ||
                    session.detectedManipulations.isNotEmpty()
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { openToolsSheet(ToolCategory.BOUNDARIES) },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, personaColors.elenaAccent.copy(alpha = 0.4f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .testTag("chat_tools_boundaries_button")
                ) {
                    Text(
                        text = "Límites",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = personaColors.elenaAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = { openToolsSheet(ToolCategory.IMPULSE) },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, personaColors.elenaAccent.copy(alpha = 0.4f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .testTag("chat_tools_impulse_button")
                ) {
                    Text(
                        text = "Impulsos",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = personaColors.elenaAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = { openToolsSheet(ToolCategory.MANIPULATION) },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .testTag("chat_tools_manipulation_button")
                ) {
                    Text(
                        text = "Manipulación",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Quick-prompt chips
        if (quickChips.isNotEmpty() && !isThinking) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickChips.forEach { hint ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { inputText = hint }
                    ) {
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // Bottom Input Bar
        if (!isCompleted) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                text = stringResource(
                                    if (session.isManipulationFocusSession) {
                                        R.string.chat_placeholder_manipulation
                                    } else {
                                        R.string.chat_placeholder
                                    }
                                ),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        maxLines = 6,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.background,
                            unfocusedContainerColor = MaterialTheme.colorScheme.background
                        ),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Send
                        ),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (inputText.isNotBlank() && !isThinking) {
                                    val toSend = inputText
                                    inputText = ""
                                    onSendMessage(toSend)
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_input_field")
                    )

                    Surface(
                        color = if (inputText.isNotBlank() && !isThinking) accentColor
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = inputText.isNotBlank() && !isThinking) {
                                val toSend = inputText
                                inputText = ""
                                onSendMessage(toSend)
                            }
                            .testTag("send_message_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Send,
                                contentDescription = stringResource(R.string.send_cd),
                                tint = if (inputText.isNotBlank() && !isThinking) Color.White
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRecordSheet) {
        RecordBottomSheet(
            session = session,
            onDismiss = { showRecordSheet = false }
        )
    }

    if (showToolsSheet) {
        PracticalToolsBottomSheet(
            initialCategory = toolsInitialCategory,
            onDismiss = { showToolsSheet = false },
            onUseInChat = { prompt ->
                showToolsSheet = false
                onSendMessage(prompt)
            }
        )
    }

    if (showAppCheckSheet) {
        AppCheckConfigSheet(
            onDismiss = { showAppCheckSheet = false },
            onVerifiedAndReady = {
                showAppCheckSheet = false
                onRetryFailed()
            }
        )
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    userBubbleColor: Color
) {
    val personaColors = LocalPersonaColors.current

    when (message.parsedSender) {
        MessageSender.SYSTEM -> {
            Surface(
                color = personaColors.elenaContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, personaColors.elenaAccent.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SwapHoriz,
                        contentDescription = null,
                        tint = personaColors.elenaAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = personaColors.onElenaContainer
                    )
                }
            }
        }

        MessageSender.USER -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    color = userBubbleColor,
                    shape = RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = 20.dp,
                        bottomEnd = 6.dp
                    ),
                    modifier = Modifier.widthIn(max = 310.dp)
                ) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp)
                    )
                }
            }
        }

        MessageSender.ASSISTANT -> {
            val bubbleActor = when {
                message.author.contains("Freud", ignoreCase = true) -> TherapistActor.FREUD
                message.author.contains("Elena", ignoreCase = true) -> TherapistActor.ELENA_TCC
                else -> TherapistActor.SOCRATIC_CBT
            }
            val authorColor = actorAccentColor(bubbleActor)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.Bottom
            ) {
                PersonaAvatar(actor = bubbleActor, size = 30.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = 6.dp,
                        bottomEnd = 20.dp
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.widthIn(max = 310.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp)) {
                        Text(
                            text = message.author.ifBlank { bubbleActor.displayName },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = authorColor
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThinkingBubble(
    actor: TherapistActor,
    accentColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PersonaAvatar(actor = actor, size = 30.dp)
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = accentColor,
                    strokeWidth = 2.dp
                )
                Text(
                    text = "${actor.displayName} está reflexionando…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
