package com.example.auth

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.util.Locale

enum class AuthProviderMode {
    GOOGLE,
    NICKNAME
}

data class AppUser(
    val uid: String,
    val displayName: String,
    val authMode: AuthProviderMode
)

data class LocalProfile(
    val uid: String,
    val nickname: String
)

class LocalAuthManager(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _activeProfile = MutableStateFlow(readActiveProfile())
    val activeProfile: StateFlow<LocalProfile?> = _activeProfile.asStateFlow()

    private fun readActiveProfile(): LocalProfile? {
        val uid = prefs.getString(KEY_ACTIVE_UID, null)?.trim()
        val nickname = prefs.getString(KEY_ACTIVE_NICKNAME, null)?.trim()
        if (uid.isNullOrBlank() || nickname.isNullOrBlank()) return null
        return LocalProfile(uid = uid, nickname = nickname)
    }

    fun lastNickname(): String =
        prefs.getString(KEY_LAST_NICKNAME, "").orEmpty()

    fun normalizeNickname(raw: String): String =
        raw.trim().replace(WHITESPACE_REGEX, " ")

    fun validateNickname(raw: String): String? {
        val normalized = normalizeNickname(raw)
        return when {
            normalized.isEmpty() -> "Escribe un nickname para continuar."
            normalized.length < MIN_NICKNAME_LENGTH -> "El nickname debe tener al menos $MIN_NICKNAME_LENGTH caracteres."
            normalized.length > MAX_NICKNAME_LENGTH -> "El nickname no puede superar $MAX_NICKNAME_LENGTH caracteres."
            else -> null
        }
    }

    fun buildLocalUid(nickname: String): String {
        val normalized = normalizeNickname(nickname).lowercase(Locale.ROOT)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { byte -> "%02x".format(byte) }
        return "local_${hex.take(16)}"
    }

    fun signInWithNickname(rawNickname: String): Result<LocalProfile> {
        val validationError = validateNickname(rawNickname)
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        val normalized = normalizeNickname(rawNickname)
        val uid = buildLocalUid(normalized)
        val profile = LocalProfile(uid = uid, nickname = normalized)
        prefs.edit()
            .putString(KEY_ACTIVE_UID, profile.uid)
            .putString(KEY_ACTIVE_NICKNAME, profile.nickname)
            .putString(KEY_LAST_NICKNAME, profile.nickname)
            .commit()
        _activeProfile.value = profile
        return Result.success(profile)
    }

    fun signOut() {
        prefs.edit()
            .remove(KEY_ACTIVE_UID)
            .remove(KEY_ACTIVE_NICKNAME)
            .commit()
        _activeProfile.value = null
    }

    companion object {
        private const val PREFS_NAME = "socratica_local_auth"
        private const val KEY_ACTIVE_UID = "active_uid"
        private const val KEY_ACTIVE_NICKNAME = "active_nickname"
        private const val KEY_LAST_NICKNAME = "last_nickname"
        private const val MIN_NICKNAME_LENGTH = 2
        private const val MAX_NICKNAME_LENGTH = 30
        private val WHITESPACE_REGEX = Regex("\\s+")
    }
}
