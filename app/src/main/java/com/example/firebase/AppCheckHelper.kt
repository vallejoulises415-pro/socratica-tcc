package com.example.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.util.UUID

private const val TAG = "AppCheckInit"
private const val APP_CHECK_PREFS_NAME = "socratica_appcheck_prefs"
private const val SAVED_DEBUG_TOKEN_KEY = "custom_debug_token"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"
private const val DEFAULT_PROJECT_ID = "gen-lang-client-0856548220"
private const val DEFAULT_APP_ID = "1:94113548801:android:6c75a376c1968ced994e00"
private const val VERIFY_TIMEOUT_MS = 15_000L

private val UUID_REGEX = Regex(
    "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
)

enum class AppCheckProviderMode {
    DEBUG_TOKEN,
    RECAPTCHA,
    UNCONFIGURED
}

data class AppCheckStatus(
    val mode: AppCheckProviderMode,
    val savedDebugToken: String?,
    val debugSupported: Boolean,
    val projectId: String,
    val appId: String,
    val packageName: String,
    val consoleUrl: String
)

sealed interface AppCheckApplyResult {
    data object AppliedLive : AppCheckApplyResult
    data object SavedNeedsRestart : AppCheckApplyResult
    data class InvalidInput(val message: String) : AppCheckApplyResult
    data class Failed(val message: String) : AppCheckApplyResult
}

sealed interface AppCheckTestResult {
    data class Success(val expiresInMinutes: Long) : AppCheckTestResult
    data class Failure(val userMessage: String, val technicalDetail: String) : AppCheckTestResult
}

fun configureAppCheck(context: Context, intent: Intent?) {
    AppCheckManager.configure(context, intent)
}

object AppCheckManager {

    @Volatile
    private var activeMode: AppCheckProviderMode = AppCheckProviderMode.UNCONFIGURED

    @Volatile
    private var initializedDebugTokenInProcess: String? = null

    fun sanitizeTokenInput(raw: String?): String {
        if (raw == null) return ""
        return raw.replace(Regex("\\s+"), "").trim('"', '\'')
    }

    fun isValidDebugTokenUuid(token: String): Boolean {
        return UUID_REGEX.matches(token)
    }

    fun generateDebugTokenUuid(): String {
        return UUID.randomUUID().toString()
    }

    fun isAppCheckErrorMessage(message: String?): Boolean {
        if (message.isNullOrBlank()) return false
        val lower = message.lowercase()
        return "app check" in lower ||
            "appcheck" in lower ||
            "x-firebase-appcheck" in lower ||
            "app attestation" in lower ||
            "recaptcha" in lower ||
            "play integrity" in lower
    }

    fun isAppCheckException(throwable: Throwable?): Boolean {
        if (throwable == null) return false
        return generateSequence(throwable) { it.cause }
            .any { isAppCheckErrorMessage(it.message) }
    }

    fun getSavedDebugToken(context: Context): String? {
        val appContext = context.applicationContext ?: context
        val prefs = appContext.getSharedPreferences(APP_CHECK_PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(SAVED_DEBUG_TOKEN_KEY, null) ?: return null
        val clean = sanitizeTokenInput(raw)
        return clean.takeIf { isValidDebugTokenUuid(it) }
    }

    internal fun persistCustomDebugToken(context: Context, token: String) {
        val appContext = context.applicationContext ?: context
        val prefs = appContext.getSharedPreferences(APP_CHECK_PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(SAVED_DEBUG_TOKEN_KEY, token).commit()
    }

    internal fun removePersistedCustomDebugToken(context: Context) {
        val appContext = context.applicationContext ?: context
        val prefs = appContext.getSharedPreferences(APP_CHECK_PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(SAVED_DEBUG_TOKEN_KEY).commit()
    }

    private fun writeDebugSecretToFirebaseStore(context: Context, token: String) {
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val prefs = context.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        // Must use commit() synchronously so DebugAppCheckProviderFactory reads it reliably.
        prefs.edit()
            .putString(DEBUG_SECRET_KEY, token)
            .commit()
    }

    private fun readRecaptchaSiteKey(context: Context): String {
        val resId = context.resources.getIdentifier(
            RECAPTCHA_SITE_KEY_RES,
            "string",
            context.packageName
        )
        return if (resId != 0) context.getString(resId) else ""
    }

    private fun ensureFirebaseInitialized(context: Context) {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
    }

    fun configure(context: Context, intent: Intent?) {
        val appContext = context.applicationContext ?: context
        try {
            ensureFirebaseInitialized(appContext)

            val intentToken = sanitizeTokenInput(intent?.getStringExtra(DEBUG_TOKEN_EXTRA))
                .takeIf { it.isNotEmpty() }
            val savedToken = getSavedDebugToken(appContext)
            val effectiveDebugToken = if (BuildConfig.DEBUG) (intentToken ?: savedToken) else null

            if (effectiveDebugToken != null) {
                writeDebugSecretToFirebaseStore(appContext, effectiveDebugToken)
                Log.d(TAG, "App Check debug secret configured successfully.")

                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                initializedDebugTokenInProcess = effectiveDebugToken
                activeMode = AppCheckProviderMode.DEBUG_TOKEN
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            } else {
                val siteKey = readRecaptchaSiteKey(appContext)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    activeMode = AppCheckProviderMode.RECAPTCHA
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else if (BuildConfig.DEBUG) {
                    Log.w(
                        TAG,
                        "recaptcha_site_key unavailable in debug build; falling back to DebugAppCheckProviderFactory."
                    )
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                    activeMode = AppCheckProviderMode.DEBUG_TOKEN
                } else {
                    activeMode = AppCheckProviderMode.UNCONFIGURED
                    Log.e(TAG, "recaptcha_site_key string resource is missing or blank.")
                }
            }
        } catch (e: Exception) {
            activeMode = AppCheckProviderMode.UNCONFIGURED
            Log.e(TAG, "Failed to initialize Firebase App Check", e)
        }
    }

    fun saveAndApplyDebugToken(context: Context, rawToken: String): AppCheckApplyResult {
        if (!BuildConfig.DEBUG) {
            return AppCheckApplyResult.Failed(
                "Los tokens de depuración solo están disponibles en compilaciones de prueba."
            )
        }
        val clean = sanitizeTokenInput(rawToken)
        if (!isValidDebugTokenUuid(clean)) {
            return AppCheckApplyResult.InvalidInput(
                "El token debe tener formato UUID (ejemplo: 123a4567-b89c-12d3-e456-789012345678)."
            )
        }

        val appContext = context.applicationContext ?: context
        persistCustomDebugToken(appContext, clean)

        return try {
            ensureFirebaseInitialized(appContext)
            writeDebugSecretToFirebaseStore(appContext, clean)

            val previousToken = initializedDebugTokenInProcess
            if (previousToken == null || previousToken.equals(clean, ignoreCase = true)) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                initializedDebugTokenInProcess = clean
                activeMode = AppCheckProviderMode.DEBUG_TOKEN
                AppCheckApplyResult.AppliedLive
            } else {
                AppCheckApplyResult.SavedNeedsRestart
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to apply custom debug token", e)
            AppCheckApplyResult.Failed(
                e.localizedMessage ?: "No se pudo aplicar el token de depuración."
            )
        }
    }

    fun clearCustomDebugToken(context: Context): Boolean {
        val appContext = context.applicationContext ?: context
        removePersistedCustomDebugToken(appContext)
        return try {
            val siteKey = readRecaptchaSiteKey(appContext)
            if (siteKey.isNotBlank() && FirebaseApp.getApps(appContext).isNotEmpty()) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                activeMode = AppCheckProviderMode.RECAPTCHA
                true
            } else {
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to reinstall RecaptchaAppCheckProviderFactory", e)
            false
        }
    }

    fun getStatus(context: Context): AppCheckStatus {
        val appContext = context.applicationContext ?: context
        val options = try {
            FirebaseApp.getApps(appContext).firstOrNull()?.options
        } catch (_: Exception) {
            null
        }
        val projectId = options?.projectId?.takeIf { it.isNotBlank() } ?: DEFAULT_PROJECT_ID
        val appId = options?.applicationId?.takeIf { it.isNotBlank() } ?: DEFAULT_APP_ID
        val consoleUrl =
            "https://console.firebase.google.com/project/$projectId/appcheck/apps?selectedAppId=$appId"

        return AppCheckStatus(
            mode = activeMode,
            savedDebugToken = getSavedDebugToken(appContext),
            debugSupported = BuildConfig.DEBUG,
            projectId = projectId,
            appId = appId,
            packageName = appContext.packageName,
            consoleUrl = consoleUrl
        )
    }

    suspend fun verifyTokenLive(context: Context): AppCheckTestResult {
        val appContext = context.applicationContext ?: context
        return try {
            ensureFirebaseInitialized(appContext)
            val token = withTimeout(VERIFY_TIMEOUT_MS) {
                FirebaseAppCheck.getInstance().getAppCheckToken(true).await()
            }
            val expiresInMinutes =
                ((token.expireTimeMillis - System.currentTimeMillis()) / 60_000L).coerceAtLeast(1L)
            AppCheckTestResult.Success(expiresInMinutes = expiresInMinutes)
        } catch (e: TimeoutCancellationException) {
            AppCheckTestResult.Failure(
                userMessage = "La verificación con Firebase tardó demasiado. Revisa tu conexión a internet e intenta de nuevo.",
                technicalDetail = "Timeout tras 15 s"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
            val lower = detail.lowercase()
            val userMessage = when (activeMode) {
                AppCheckProviderMode.DEBUG_TOKEN -> {
                    if ("403" in lower || "rejected" in lower || "invalid" in lower || "attestation" in lower) {
                        "Firebase rechazó este token de depuración. Verifica que esté registrado exactamente igual en Firebase Console → App Check → Administrar tokens de depuración."
                    } else {
                        "No se pudo validar el token de depuración con Firebase. Revisa tu conexión e inténtalo de nuevo."
                    }
                }
                AppCheckProviderMode.RECAPTCHA -> {
                    "reCAPTCHA Enterprise no pudo verificar esta instalación fuera de Google Play Store. Configura y registra un token de depuración aquí abajo para activar la IA."
                }
                AppCheckProviderMode.UNCONFIGURED -> {
                    "Firebase App Check no está configurado todavía. Registra un token de depuración para habilitar la comunicación con la IA."
                }
            }
            AppCheckTestResult.Failure(
                userMessage = userMessage,
                technicalDetail = detail
            )
        }
    }

    internal fun resetForTesting() {
        activeMode = AppCheckProviderMode.UNCONFIGURED
        initializedDebugTokenInProcess = null
    }
}
