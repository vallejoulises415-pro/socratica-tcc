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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiBackendMode
import com.example.ai.DirectGeminiClient
import com.example.ai.GeminiApiKeyManager
import com.example.ai.GeminiApiKeySaveResult
import com.example.ai.GeminiKeyTestResult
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

    var selectedTab by remember { mutableIntStateOf(0) }

    // Direct Gemini (local) state
    var aiStatus by remember { mutableStateOf(GeminiApiKeyManager.getStatus(context)) }
    var apiKeyInput by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }
    var isTestingGemini by remember { mutableStateOf(false) }
    var geminiInputError by remember { mutableStateOf<String?>(null) }
    var geminiTestResult by remember { mutableStateOf<GeminiKeyTestResult?>(null) }

    // Firebase App Check state
    var status by remember { mutableStateOf(AppCheckManager.getStatus(context)) }
    var tokenInput by remember { mutableStateOf(status.savedDebugToken.orEmpty()) }
    var copiedFeedback by remember { mutableStateOf(false) }
    var isTestingAppCheck by remember { mutableStateOf(false) }
    var needsRestart by remember { mutableStateOf(false) }
    var appCheckInputError by remember { mutableStateOf<String?>(null) }
    var appCheckTestResult by remember { mutableStateOf<AppCheckTestResult?>(null) }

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
                    text = "Conexión de IA (Local / Firebase)",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Mode selector tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModeTabButton(
                    label = "Gemini directo (Local)",
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    testTag = "ai_tab_direct_gemini",
                    modifier = Modifier.weight(1f)
                )
                ModeTabButton(
                    label = "Firebase App Check",
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    testTag = "ai_tab_firebase_appcheck",
                    modifier = Modifier.weight(1f)
                )
            }

            if (selectedTab == 0) {
                DirectGeminiTabContent(
                    context = context,
                    aiStatus = aiStatus,
                    apiKeyInput = apiKeyInput,
                    showApiKey = showApiKey,
                    isTesting = isTestingGemini,
                    inputError = geminiInputError,
                    testResult = geminiTestResult,
                    sealGreen = personaColors.sealGreen,
                    sealGreenContainer = personaColors.sealGreenContainer,
                    onApiKeyChange = {
                        apiKeyInput = it
                        geminiInputError = null
                        geminiTestResult = null
                    },
                    onToggleVisibility = { showApiKey = !showApiKey },
                    onOpenAiStudio = {
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(GeminiApiKeyManager.AI_STUDIO_API_KEY_URL))
                            context.startActivity(intent)
                        }
                    },
                    onSaveAndTest = {
                        geminiInputError = null
                        geminiTestResult = null
                        when (val saveRes = GeminiApiKeyManager.saveApiKey(context, apiKeyInput)) {
                            is GeminiApiKeySaveResult.Saved -> {
                                val savedKey = GeminiApiKeyManager.getSavedApiKey(context).orEmpty()
                                aiStatus = GeminiApiKeyManager.getStatus(context)
                                apiKeyInput = ""
                                isTestingGemini = true
                                scope.launch {
                                    val result = DirectGeminiClient().verifyApiKeyLive(savedKey)
                                    geminiTestResult = result
                                    aiStatus = GeminiApiKeyManager.getStatus(context)
                                    isTestingGemini = false
                                }
                            }
                            is GeminiApiKeySaveResult.InvalidInput -> {
                                geminiInputError = saveRes.message
                            }
                        }
                    },
                    onTestExisting = {
                        val savedKey = GeminiApiKeyManager.getSavedApiKey(context) ?: return@DirectGeminiTabContent
                        GeminiApiKeyManager.setBackendMode(context, AiBackendMode.DIRECT_GEMINI)
                        aiStatus = GeminiApiKeyManager.getStatus(context)
                        geminiInputError = null
                        geminiTestResult = null
                        isTestingGemini = true
                        scope.launch {
                            val result = DirectGeminiClient().verifyApiKeyLive(savedKey)
                            geminiTestResult = result
                            aiStatus = GeminiApiKeyManager.getStatus(context)
                            isTestingGemini = false
                        }
                    },
                    onClearKey = {
                        GeminiApiKeyManager.clearApiKey(context)
                        apiKeyInput = ""
                        geminiInputError = null
                        geminiTestResult = null
                        aiStatus = GeminiApiKeyManager.getStatus(context)
                    },
                    onVerifiedAndReady = onVerifiedAndReady
                )
            } else {
                FirebaseAppCheckTabContent(
                    context = context,
                    status = status,
                    tokenInput = tokenInput,
                    copiedFeedback = copiedFeedback,
                    isTesting = isTestingAppCheck,
                    needsRestart = needsRestart,
                    inputError = appCheckInputError,
                    testResult = appCheckTestResult,
                    sealGreen = personaColors.sealGreen,
                    sealGreenContainer = personaColors.sealGreenContainer,
                    onTokenChange = {
                        tokenInput = it
                        copiedFeedback = false
                        appCheckInputError = null
                        appCheckTestResult = null
                        needsRestart = false
                    },
                    onGenerateAndCopy = {
                        val newUuid = AppCheckManager.generateDebugTokenUuid()
                        tokenInput = newUuid
                        appCheckInputError = null
                        appCheckTestResult = null
                        needsRestart = false
                        copyToClipboard(newUuid)
                    },
                    onCopyCurrent = {
                        val cleaned = AppCheckManager.sanitizeTokenInput(tokenInput)
                        if (cleaned.isNotEmpty()) {
                            copyToClipboard(cleaned)
                        }
                    },
                    onOpenConsole = {
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(status.consoleUrl))
                            context.startActivity(intent)
                        }
                    },
                    onSaveAndTest = {
                        appCheckInputError = null
                        appCheckTestResult = null
                        needsRestart = false
                        when (val applyRes = AppCheckManager.saveAndApplyDebugToken(context, tokenInput)) {
                            is AppCheckApplyResult.AppliedLive -> {
                                GeminiApiKeyManager.setBackendMode(context, AiBackendMode.FIREBASE_AI)
                                aiStatus = GeminiApiKeyManager.getStatus(context)
                                status = AppCheckManager.getStatus(context)
                                tokenInput = status.savedDebugToken.orEmpty()
                                isTestingAppCheck = true
                                scope.launch {
                                    val result = AppCheckManager.verifyTokenLive(context)
                                    appCheckTestResult = result
                                    status = AppCheckManager.getStatus(context)
                                    isTestingAppCheck = false
                                }
                            }
                            is AppCheckApplyResult.SavedNeedsRestart -> {
                                GeminiApiKeyManager.setBackendMode(context, AiBackendMode.FIREBASE_AI)
                                aiStatus = GeminiApiKeyManager.getStatus(context)
                                status = AppCheckManager.getStatus(context)
                                tokenInput = status.savedDebugToken.orEmpty()
                                needsRestart = true
                            }
                            is AppCheckApplyResult.InvalidInput -> {
                                appCheckInputError = applyRes.message
                            }
                            is AppCheckApplyResult.Failed -> {
                                appCheckInputError = applyRes.message
                            }
                        }
                    },
                    onTestOnly = {
                        GeminiApiKeyManager.setBackendMode(context, AiBackendMode.FIREBASE_AI)
                        aiStatus = GeminiApiKeyManager.getStatus(context)
                        appCheckInputError = null
                        appCheckTestResult = null
                        needsRestart = false
                        isTestingAppCheck = true
                        scope.launch {
                            val result = AppCheckManager.verifyTokenLive(context)
                            appCheckTestResult = result
                            status = AppCheckManager.getStatus(context)
                            isTestingAppCheck = false
                        }
                    },
                    onClearDebugToken = {
                        AppCheckManager.clearCustomDebugToken(context)
                        tokenInput = ""
                        copiedFeedback = false
                        appCheckInputError = null
                        appCheckTestResult = null
                        needsRestart = false
                        status = AppCheckManager.getStatus(context)
                    },
                    onVerifiedAndReady = onVerifiedAndReady
                )
            }
        }
    }
}

@Composable
private fun ModeTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    if (selected) {
        Button(
            onClick = onClick,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            modifier = modifier
                .height(40.dp)
                .testTag(testTag)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            modifier = modifier
                .height(40.dp)
                .testTag(testTag)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DirectGeminiTabContent(
    context: Context,
    aiStatus: com.example.ai.AiConnectionStatus,
    apiKeyInput: String,
    showApiKey: Boolean,
    isTesting: Boolean,
    inputError: String?,
    testResult: GeminiKeyTestResult?,
    sealGreen: androidx.compose.ui.graphics.Color,
    sealGreenContainer: androidx.compose.ui.graphics.Color,
    onApiKeyChange: (String) -> Unit,
    onToggleVisibility: () -> Unit,
    onOpenAiStudio: () -> Unit,
    onSaveAndTest: () -> Unit,
    onTestExisting: () -> Unit,
    onClearKey: () -> Unit,
    onVerifiedAndReady: (() -> Unit)?
) {
    Text(
        text = "Conecta directamente con la API gratuita de Gemini (Google AI Studio) sin depender de Firebase App Check. Tu clave se guarda únicamente en este dispositivo.",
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
            val isDirect = aiStatus.mode == AiBackendMode.DIRECT_GEMINI && aiStatus.hasSavedApiKey
            val modeLabel = if (isDirect) {
                "Modo directo Gemini activo (sin App Check)"
            } else {
                "Aún sin clave directa (usando Firebase AI)"
            }
            Text(
                text = "Estado: $modeLabel",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (isDirect) sealGreen else MaterialTheme.colorScheme.onSurface
            )
            if (aiStatus.maskedApiKey != null) {
                Text(
                    text = "Clave guardada: ${aiStatus.maskedApiKey}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Modelos: ${aiStatus.primaryModel} → ${aiStatus.fallbackModel}",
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
                text = "Cómo activarlo en 1 minuto (gratis)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "1. Toca \"Obtener API key gratis en AI Studio\" y crea una clave gratuita con tu cuenta de Google.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "2. Copia la clave completa (suele empezar con AIza…) y pégala abajo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "3. Toca \"Guardar y probar conexión\". Queda guardada solo en este teléfono.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    OutlinedButton(
        onClick = onOpenAiStudio,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = Icons.Outlined.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("Obtener API key gratis en AI Studio")
    }

    OutlinedTextField(
        value = apiKeyInput,
        onValueChange = onApiKeyChange,
        label = { Text("API key de Gemini (Google AI Studio)") },
        placeholder = { Text("AIzaSy…") },
        singleLine = true,
        isError = inputError != null,
        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = onToggleVisibility) {
                Icon(
                    imageVector = if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (showApiKey) "Ocultar clave" else "Mostrar clave"
                )
            }
        },
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gemini_api_key_input")
    )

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
                    text = "Verificando clave con Google AI Studio…",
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
                    text = inputError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }

    when (val res = testResult) {
        is GeminiKeyTestResult.Success -> {
            Surface(
                color = sealGreenContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, sealGreen.copy(alpha = 0.35f)),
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
                            tint = sealGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "¡Conexión verificada! Gemini respondió correctamente con ${res.modelUsed} sin usar Firebase App Check.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (onVerifiedAndReady != null) {
                        Button(
                            onClick = onVerifiedAndReady,
                            colors = ButtonDefaults.buttonColors(containerColor = sealGreen),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Reintentar mensaje ahora")
                        }
                    }
                }
            }
        }
        is GeminiKeyTestResult.Failure -> {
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

    Button(
        onClick = onSaveAndTest,
        enabled = apiKeyInput.isNotBlank() && !isTesting,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("gemini_api_key_save_test_button")
    ) {
        Text("Guardar y probar conexión")
    }

    if (aiStatus.hasSavedApiKey) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onTestExisting,
                enabled = !isTesting,
                modifier = Modifier.testTag("gemini_api_key_test_only_button")
            ) {
                Text("Probar conexión actual")
            }
            TextButton(
                onClick = onClearKey,
                enabled = !isTesting,
                modifier = Modifier.testTag("gemini_api_key_clear_button")
            ) {
                Text("Quitar clave")
            }
        }
    }
}

@Composable
private fun FirebaseAppCheckTabContent(
    context: Context,
    status: com.example.firebase.AppCheckStatus,
    tokenInput: String,
    copiedFeedback: Boolean,
    isTesting: Boolean,
    needsRestart: Boolean,
    inputError: String?,
    testResult: AppCheckTestResult?,
    sealGreen: androidx.compose.ui.graphics.Color,
    sealGreenContainer: androidx.compose.ui.graphics.Color,
    onTokenChange: (String) -> Unit,
    onGenerateAndCopy: () -> Unit,
    onCopyCurrent: () -> Unit,
    onOpenConsole: () -> Unit,
    onSaveAndTest: () -> Unit,
    onTestOnly: () -> Unit,
    onClearDebugToken: () -> Unit,
    onVerifiedAndReady: (() -> Unit)?
) {
    Text(
        text = "Alternativa opcional: si prefieres usar Firebase AI Logic, registra un token de depuración en tu proyecto de Firebase Console para permitir consultas a Gemini desde este APK.",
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
        onValueChange = onTokenChange,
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
            color = sealGreen
        )
    }

    // Helper buttons row
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = onGenerateAndCopy,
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
            onClick = onCopyCurrent,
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
        onClick = onOpenConsole,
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
                    text = inputError,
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
                color = sealGreenContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, sealGreen.copy(alpha = 0.35f)),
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
                            tint = sealGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "¡Conexión verificada! Firebase emitió un token App Check válido (expira en ~${res.expiresInMinutes} min). Ya puedes usar la IA (modo Firebase AI seleccionado).",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (onVerifiedAndReady != null) {
                        Button(
                            onClick = onVerifiedAndReady,
                            colors = ButtonDefaults.buttonColors(containerColor = sealGreen),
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

    Button(
        onClick = onSaveAndTest,
        enabled = tokenInput.isNotBlank() && !isTesting,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("app_check_save_test_button")
    ) {
        Text("Guardar y probar conexión")
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(
            onClick = onTestOnly,
            enabled = !isTesting,
            modifier = Modifier.testTag("app_check_test_only_button")
        ) {
            Text("Probar conexión actual")
        }

        if (status.savedDebugToken != null) {
            TextButton(
                onClick = onClearDebugToken,
                enabled = !isTesting,
                modifier = Modifier.testTag("app_check_clear_button")
            ) {
                Text("Usar reCAPTCHA")
            }
        }
    }
}
