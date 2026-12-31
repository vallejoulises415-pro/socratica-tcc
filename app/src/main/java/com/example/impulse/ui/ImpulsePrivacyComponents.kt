package com.example.impulse.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalPersonaColors

@Composable
fun ImpulsePinLockScreen(
    onVerifyPin: (String) -> Boolean,
    modifier: Modifier = Modifier
) {
    var entered by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val trySubmit = { candidate: String ->
        if (onVerifyPin(candidate)) {
            errorMsg = null
            entered = ""
        } else {
            errorMsg = "PIN incorrecto. Intenta de nuevo."
            entered = ""
        }
    }

    val onDigit: (String) -> Unit = { d ->
        if (entered.length < 6) {
            errorMsg = null
            entered += d
            if (entered.length == 4 && onVerifyPin(entered)) {
                errorMsg = null
                entered = ""
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp)
            .testTag("impulse_pin_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Espacio privado",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Ingresa tu PIN local para abrir tus registros.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val dotsCount = maxOf(4, entered.length)
                repeat(dotsCount) { idx ->
                    val filled = idx < entered.length
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(
                                if (filled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                }
            }

            if (!errorMsg.isNullOrBlank()) {
                Text(
                    text = errorMsg!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("impulse_pin_error")
                )
            } else {
                Spacer(modifier = Modifier.height(16.dp))
            }

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("OK", "0", "DEL")
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { key ->
                            when (key) {
                                "OK" -> OutlinedButton(
                                    onClick = {
                                        if (entered.length >= 4) trySubmit(entered)
                                        else errorMsg = "Ingresa al menos 4 dígitos."
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .testTag("impulse_pin_submit")
                                ) {
                                    Text("OK", style = MaterialTheme.typography.labelLarge)
                                }
                                "DEL" -> FilledTonalButton(
                                    onClick = {
                                        if (entered.isNotEmpty()) {
                                            entered = entered.dropLast(1)
                                            errorMsg = null
                                        }
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .testTag("impulse_pin_delete")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Backspace,
                                        contentDescription = "Borrar dígito"
                                    )
                                }
                                else -> FilledTonalButton(
                                    onClick = { onDigit(key) },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .testTag("impulse_pin_digit_$key")
                                ) {
                                    Text(
                                        text = key,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImpulsePrivacySheet(
    isPinEnabled: Boolean,
    discreetMode: Boolean,
    onToggleDiscreetMode: (Boolean) -> Unit,
    onSetPin: (String) -> Result<Unit>,
    onClearPin: () -> Unit,
    onVerifyCurrentPin: (String) -> Boolean,
    onLockNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val personaColors = LocalPersonaColors.current

    var showPinEditor by remember { mutableStateOf(false) }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var currentPinInput by remember { mutableStateOf("") }
    var feedbackError by remember { mutableStateOf<String?>(null) }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Privacidad y bloqueo local",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Surface(
                color = personaColors.sealGreenContainer.copy(alpha = 0.6f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, personaColors.sealGreen.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "100 % local en este dispositivo. Tus conductas, fichas y registros de pensamientos automáticos nunca se suben a la nube ni a Firebase, aunque uses cuenta de Google en otras secciones.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(14.dp)
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VisibilityOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Modo discreto",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Oculta etiquetas explícitas en Inicio y enmascara la conducta objetivo.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = discreetMode,
                        onCheckedChange = onToggleDiscreetMode,
                        modifier = Modifier.testTag("impulse_discreet_switch")
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (isPinEnabled) "PIN de bloqueo activo" else "PIN de bloqueo opcional",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Text(
                        text = "Protege esta sección con un PIN numérico de 4 a 6 dígitos (guardado con hash y salt en tu dispositivo).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!showPinEditor) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    feedbackError = null
                                    showPinEditor = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (isPinEnabled) "Cambiar PIN" else "Activar PIN")
                            }
                            if (isPinEnabled) {
                                OutlinedButton(
                                    onClick = {
                                        onLockNow()
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Bloquear ahora")
                                }
                            }
                        }
                        if (isPinEnabled) {
                            TextButton(
                                onClick = {
                                    onClearPin()
                                    onDismiss()
                                }
                            ) {
                                Text(
                                    text = "Desactivar PIN",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    } else {
                        if (isPinEnabled) {
                            OutlinedTextField(
                                value = currentPinInput,
                                onValueChange = { currentPinInput = it.filter(Char::isDigit).take(6) },
                                label = { Text("PIN actual") },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        OutlinedTextField(
                            value = newPin,
                            onValueChange = { newPin = it.filter(Char::isDigit).take(6) },
                            label = { Text("Nuevo PIN (4 a 6 dígitos)") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = confirmPin,
                            onValueChange = { confirmPin = it.filter(Char::isDigit).take(6) },
                            label = { Text("Confirmar nuevo PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (!feedbackError.isNullOrBlank()) {
                            Text(
                                text = feedbackError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    showPinEditor = false
                                    newPin = ""
                                    confirmPin = ""
                                    currentPinInput = ""
                                    feedbackError = null
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancelar")
                            }
                            Button(
                                onClick = {
                                    when {
                                        isPinEnabled && !onVerifyCurrentPin(currentPinInput) ->
                                            feedbackError = "El PIN actual no coincide."
                                        newPin.length !in 4..6 ->
                                            feedbackError = "Usa entre 4 y 6 dígitos."
                                        newPin != confirmPin ->
                                            feedbackError = "Los PIN no coinciden."
                                        else -> {
                                            val res = onSetPin(newPin)
                                            if (res.isSuccess) {
                                                showPinEditor = false
                                                newPin = ""
                                                confirmPin = ""
                                                currentPinInput = ""
                                                feedbackError = null
                                                onDismiss()
                                            } else {
                                                feedbackError = res.exceptionOrNull()?.message
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Guardar PIN")
                            }
                        }
                    }
                }
            }
        }
    }
}
