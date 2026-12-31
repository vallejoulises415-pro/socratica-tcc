package com.example.impulse.data

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom

class ImpulsePrivacyManager(
    context: Context,
    userId: String
) {
    private val safeUid = userId.replace(UNSAFE_ID_REGEX, "_").ifBlank { "default" }
    private val prefs = (context.applicationContext ?: context)
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val pinHashKey = "pin_hash_$safeUid"
    private val pinSaltKey = "pin_salt_$safeUid"
    private val discreetKey = "discreet_mode_$safeUid"

    fun isPinEnabled(): Boolean {
        val hash = prefs.getString(pinHashKey, null)
        val salt = prefs.getString(pinSaltKey, null)
        return !hash.isNullOrBlank() && !salt.isNullOrBlank()
    }

    fun setPin(rawPin: String): Result<Unit> {
        val clean = rawPin.trim()
        if (!PIN_REGEX.matches(clean)) {
            return Result.failure(
                IllegalArgumentException("El PIN debe contener entre 4 y 6 dígitos numéricos.")
            )
        }
        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltHex = bytesToHex(saltBytes)
        val hashHex = hashPin(clean, saltBytes)
        prefs.edit()
            .putString(pinSaltKey, saltHex)
            .putString(pinHashKey, hashHex)
            .commit()
        return Result.success(Unit)
    }

    fun verifyPin(rawPin: String): Boolean {
        val storedHashHex = prefs.getString(pinHashKey, null) ?: return false
        val storedSaltHex = prefs.getString(pinSaltKey, null) ?: return false
        val saltBytes = hexToBytes(storedSaltHex) ?: return false
        val storedHashBytes = hexToBytes(storedHashHex) ?: return false
        val candidateHashBytes = hashPinBytes(rawPin.trim(), saltBytes)
        return MessageDigest.isEqual(storedHashBytes, candidateHashBytes)
    }

    fun clearPin() {
        prefs.edit()
            .remove(pinHashKey)
            .remove(pinSaltKey)
            .commit()
    }

    fun isDiscreetModeEnabled(): Boolean = prefs.getBoolean(discreetKey, false)

    fun setDiscreetMode(enabled: Boolean) {
        prefs.edit().putBoolean(discreetKey, enabled).commit()
    }

    private fun hashPin(pin: String, salt: ByteArray): String =
        bytesToHex(hashPinBytes(pin, salt))

    private fun hashPinBytes(pin: String, salt: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        digest.update(pin.toByteArray(Charsets.UTF_8))
        return digest.digest()
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val chars = CharArray(bytes.size * 2)
        val hexChars = "0123456789abcdef"
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            chars[i * 2] = hexChars[v ushr 4]
            chars[i * 2 + 1] = hexChars[v and 0x0F]
        }
        return String(chars)
    }

    private fun hexToBytes(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        return try {
            ByteArray(hex.length / 2) { i ->
                hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        } catch (_: NumberFormatException) {
            null
        }
    }

    companion object {
        const val PREFS_NAME = "socratica_impulse_privacy_prefs"
        private val UNSAFE_ID_REGEX = Regex("[^a-zA-Z0-9_-]")
        private val PIN_REGEX = Regex("^\\d{4,6}$")
    }
}
