package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Process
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
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.auth.findActivity
import com.example.firebase.AppCheckApplyResult
import com.example.firebase.AppCheckManager
import com.example.firebase.AppCheckProviderMode
import com.example.firebase.AppCheckTestResult
import com.example.ui.theme.LocalPersonaColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppCheckConfigSheet(
    onDismiss: () -> Unit,
    onVerifiedAndReady: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val personaColors = LocalPersonaColors.current

    var status by remember { mutableStateOf(AppCheckManager.getStatus(context)) }
    var tokenInput by remember { mutableStateOf(status.savedDebugToken.orEmpty()) }
    var copiedFeedback by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    var needsRestart by remember { mutableStateOf(false) }
    var inputError by remember { mutableStateOf<String?>(null) }
    var testResult by remember { mutableStateOf<AppCheckTestResult?>(null) }

    val copyToClipboard: (String) -> Unit = { value ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Firebase App Check Debug Token", value))
        copiedFeedback = true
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.VpnKey,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Conexión Firebase (App Check)",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Text(
                text = "Al instalarse fuera de Google Play Store, Firebase exige un token de depuración registrado en tu proyecto para permitir las consultas a Gemini.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Current status card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val modeLabel = when (status.mode) {
                        AppCheckProviderMode.DEBUG_TOKEN -> "Token de depuración activo"
                        AppCheckProviderMode.RECAPTCHA -> "reCAPTCHA Enterprise (automático)"
                        AppCheckProviderMode.UNCONFIGURED -> "Sin configurar"
                    }
                    Text(
                        text = "Estado actual: $modeLabel",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Proyecto: ${status.projectId}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Paquete: ${status.packageName}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 3-step guide
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Cómo activarlo en 1 minuto",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "1. Toca \"Generar y copiar\" (o usa un UUID creado en Firebase Console).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "2. Toca \"Abrir Firebase Console\", en ${status.packageName} abre el menú ⋮ → Administrar tokens de depuración → Agregar token de depuración, pega el token y guarda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "3. Regresa aquí y toca \"Guardar y probar conexión\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Token input field
            OutlinedTextField(
                value = tokenInput,
                onValueChange = {
                    tokenInput = it
                    copiedFeedback = false
                    inputError = null
                    testResult = null
                    needsRestart = false
                },
                label = { Text("Token de depuración (UUID)") },
                placeholder = { Text("123a4567-b89c-12d3-e456-789012345678") },
                singleLine = true,
                isError = inputError != null,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_check_token_input")
            )

            if (copiedFeedback) {
                Text(
                    text = "Token copiado al portapapeles. Pégalo en Firebase Console.",
                    style = MaterialTheme.typography.labelSmall,
                    color = personaColors.sealGreen
                )
            }

            // Helper buttons row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val newUuid = AppCheckManager.generateDebugTokenUuid()
                        tokenInput = newUuid
                        inputError = null
                        testResult = null
                        needsRestart = false
                        copyToClipboard(newUuid)
                    },
                    enabled = status.debugSupported && !isTesting,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoFixHigh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Generar y copiar", maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        val cleaned = AppCheckManager.sanitizeTokenInput(tokenInput)
                        if (cleaned.isNotEmpty()) {
                            copyToClipboard(cleaned)
                        }
                    },
                    enabled = tokenInput.isNotBlank(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copiar")
                }
            }

            OutlinedButton(
                onClick = {
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(status.consoleUrl))
                        context.startActivity(intent)
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Outlined.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Abrir Firebase Console (App Check)")
            }

            // Live status / feedback card
            if (isTesting) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Verificando token con Firebase…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (inputError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = inputError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (needsRestart) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.RestartAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Nuevo token guardado. Cierra y vuelve a abrir Socrática TCC para activarlo.",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Button(
                            onClick = {
                                context.findActivity()?.finishAffinity()
                                Process.killProcess(Process.myPid())
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Cerrar app ahora")
                        }
                    }
                }
            }

            when (val res = testResult) {
                is AppCheckTestResult.Success -> {
                    Surface(
                        color = personaColors.sealGreenContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, personaColors.sealGreen.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = personaColors.sealGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "¡Conexión verificada! Firebase emitió un token App Check válido (expira en ~${res.expiresInMinutes} min). Ya puedes usar la IA.",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (onVerifiedAndReady != null) {
                                Button(
                                    onClick = onVerifiedAndReady,
                                    colors = ButtonDefaults.buttonColors(containerColor = personaColors.sealGreen),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Reintentar mensaje ahora")
                                }
                            }
                        }
                    }
                }
                is AppCheckTestResult.Failure -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = res.userMessage,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Text(
                                text = "Detalle: ${res.technicalDetail}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
                null -> Unit
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Primary action
            Button(
                onClick = {
                    inputError = null
                    testResult = null
                    needsRestart = false
                    when (val applyRes = AppCheckManager.saveAndApplyDebugToken(context, tokenInput)) {
                        is AppCheckApplyResult.AppliedLive -> {
                            status = AppCheckManager.getStatus(context)
                            tokenInput = status.savedDebugToken.orEmpty()
                            isTesting = true
                            scope.launch {
                                val result = AppCheckManager.verifyTokenLive(context)
                                testResult = result
                                status = AppCheckManager.getStatus(context)
                                isTesting = false
                            }
                        }
                        is AppCheckApplyResult.SavedNeedsRestart -> {
                            status = AppCheckManager.getStatus(context)
                            tokenInput = status.savedDebugToken.orEmpty()
                            needsRestart = true
                        }
                        is AppCheckApplyResult.InvalidInput -> {
                            inputError = applyRes.message
                        }
                        is AppCheckApplyResult.Failed -> {
                            inputError = applyRes.message
                        }
                    }
                },
                enabled = tokenInput.isNotBlank() && !isTesting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("app_check_save_test_button")
            ) {
                Text("Guardar y probar conexión")
            }

            // Secondary row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        inputError = null
                        testResult = null
                        needsRestart = false
                        isTesting = true
                        scope.launch {
                            val result = AppCheckManager.verifyTokenLive(context)
                            testResult = result
                            status = AppCheckManager.getStatus(context)
                            isTesting = false
                        }
                    },
                    enabled = !isTesting,
                    modifier = Modifier.testTag("app_check_test_only_button")
                ) {
                    Text("Probar conexión actual")
                }

                if (status.savedDebugToken != null) {
                    TextButton(
                        onClick = {
                            AppCheckManager.clearCustomDebugToken(context)
                            tokenInput = ""
                            copiedFeedback = false
                            inputError = null
                            testResult = null
                            needsRestart = false
                            status = AppCheckManager.getStatus(context)
                        },
                        enabled = !isTesting,
                        modifier = Modifier.testTag("app_check_clear_button")
                    ) {
                        Text("Usar reCAPTCHA")
                    }
                }
            }
        }
    }
}
