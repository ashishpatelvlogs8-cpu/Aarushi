package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.security.BiometricSensitivity
import com.example.security.OwnerGuardPolicy
import com.example.security.PinSecurityHasher
import com.example.security.SecurityTimeoutOption
import com.example.security.VoiceBiometricMatcher
import com.example.security.VoicePrintVector
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.biometricDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "arushi_voiceprint",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

data class VoiceBiometricProfile(
    val biometricLockEnabled: Boolean = false,
    val ownerOnlyModeEnabled: Boolean = true,
    val hasFallbackPin: Boolean = false,
    val enrolledVector: VoicePrintVector? = null,
    val passphrase: String = DEFAULT_EN_PASSPHRASE,
    val sensitivity: BiometricSensitivity = BiometricSensitivity.BALANCED,
    val matchThreshold: Float = sensitivity.thresholdScore,
    val unlockTimeout: SecurityTimeoutOption = SecurityTimeoutOption.FIVE_MINUTES,
    val strangerWarningLimit: Int = OwnerGuardPolicy.DEFAULT_WARNING_LIMIT,
    val allowPinOnVoiceFail: Boolean = true,
    val allowPinWhenOffline: Boolean = true,
    val enrolledAtMs: Long = 0L,
    val sampleCount: Int = 0,
) {
    val isEnrolled: Boolean
        get() = enrolledVector != null

    val isSecurityArmed: Boolean
        get() = biometricLockEnabled && enrolledVector != null

    companion object {
        const val DEFAULT_EN_PASSPHRASE = "My voice is my key, unlock Arushi"
        const val DEFAULT_HI_PASSPHRASE = "मेरी आवाज़ ही मेरी पहचान है, अरुशी अनलॉक करो"

        fun defaultPassphraseFor(language: AppLanguage): String =
            if (language == AppLanguage.HINDI) DEFAULT_HI_PASSPHRASE else DEFAULT_EN_PASSPHRASE
    }
}

class VoiceBiometricRepository(private val context: Context) {
    private object Keys {
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val OWNER_ONLY_MODE_ENABLED = booleanPreferencesKey("owner_only_mode_enabled")
        val ENROLLED_VECTOR = stringPreferencesKey("enrolled_vector")
        val PASSPHRASE = stringPreferencesKey("biometric_passphrase")
        val SENSITIVITY = stringPreferencesKey("biometric_sensitivity")
        val MATCH_THRESHOLD = floatPreferencesKey("biometric_match_threshold")
        val UNLOCK_TIMEOUT = stringPreferencesKey("biometric_unlock_timeout")
        val STRANGER_WARNING_LIMIT = intPreferencesKey("stranger_warning_limit")
        val ALLOW_PIN_ON_VOICE_FAIL = booleanPreferencesKey("allow_pin_on_voice_fail")
        val ALLOW_PIN_WHEN_OFFLINE = booleanPreferencesKey("allow_pin_when_offline")
        val ENROLLED_AT_MS = longPreferencesKey("biometric_enrolled_at_ms")
        val SAMPLE_COUNT = intPreferencesKey("biometric_sample_count")
        val PIN_HASH_HEX = stringPreferencesKey("fallback_pin_hash_hex")
        val PIN_SALT_HEX = stringPreferencesKey("fallback_pin_salt_hex")
    }

    val profile: Flow<VoiceBiometricProfile> = context.biometricDataStore.data.map { prefs ->
        val vector = VoicePrintVector.fromSerializedString(prefs[Keys.ENROLLED_VECTOR])
        val hasPin = !prefs[Keys.PIN_HASH_HEX].isNullOrBlank() && !prefs[Keys.PIN_SALT_HEX].isNullOrBlank()
        val sensitivity = runCatching {
            BiometricSensitivity.valueOf(prefs[Keys.SENSITIVITY] ?: BiometricSensitivity.BALANCED.name)
        }.getOrDefault(BiometricSensitivity.BALANCED)
        val timeout = runCatching {
            SecurityTimeoutOption.valueOf(prefs[Keys.UNLOCK_TIMEOUT] ?: SecurityTimeoutOption.FIVE_MINUTES.name)
        }.getOrDefault(SecurityTimeoutOption.FIVE_MINUTES)
        val threshold = VoiceBiometricMatcher.clampThreshold(
            prefs[Keys.MATCH_THRESHOLD] ?: sensitivity.thresholdScore,
        )
        val warningLimit = OwnerGuardPolicy.clampWarningLimit(
            prefs[Keys.STRANGER_WARNING_LIMIT] ?: OwnerGuardPolicy.DEFAULT_WARNING_LIMIT,
        )

        VoiceBiometricProfile(
            biometricLockEnabled = (prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false) && vector != null,
            ownerOnlyModeEnabled = prefs[Keys.OWNER_ONLY_MODE_ENABLED] ?: true,
            hasFallbackPin = hasPin,
            enrolledVector = vector,
            passphrase = prefs[Keys.PASSPHRASE]?.takeIf { it.isNotBlank() }
                ?: VoiceBiometricProfile.DEFAULT_EN_PASSPHRASE,
            sensitivity = sensitivity,
            matchThreshold = threshold,
            unlockTimeout = timeout,
            strangerWarningLimit = warningLimit,
            allowPinOnVoiceFail = prefs[Keys.ALLOW_PIN_ON_VOICE_FAIL] ?: true,
            allowPinWhenOffline = prefs[Keys.ALLOW_PIN_WHEN_OFFLINE] ?: true,
            enrolledAtMs = prefs[Keys.ENROLLED_AT_MS] ?: 0L,
            sampleCount = prefs[Keys.SAMPLE_COUNT] ?: 0,
        )
    }

    suspend fun saveEnrollment(
        vector: VoicePrintVector,
        passphrase: String,
        sampleCount: Int,
        enableLock: Boolean = true,
    ) {
        context.biometricDataStore.edit { prefs ->
            prefs[Keys.ENROLLED_VECTOR] = vector.toSerializedString()
            prefs[Keys.PASSPHRASE] = passphrase.trim().ifBlank { VoiceBiometricProfile.DEFAULT_EN_PASSPHRASE }
            prefs[Keys.ENROLLED_AT_MS] = System.currentTimeMillis()
            prefs[Keys.SAMPLE_COUNT] = sampleCount
            prefs[Keys.BIOMETRIC_LOCK_ENABLED] = enableLock
        }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.biometricDataStore.edit { prefs ->
            val hasVector = !prefs[Keys.ENROLLED_VECTOR].isNullOrBlank()
            prefs[Keys.BIOMETRIC_LOCK_ENABLED] = enabled && hasVector
        }
    }

    suspend fun setOwnerOnlyModeEnabled(enabled: Boolean) {
        context.biometricDataStore.edit { prefs ->
            prefs[Keys.OWNER_ONLY_MODE_ENABLED] = enabled
        }
    }

    suspend fun setSensitivity(sensitivity: BiometricSensitivity) {
        context.biometricDataStore.edit { prefs ->
            prefs[Keys.SENSITIVITY] = sensitivity.name
            prefs[Keys.MATCH_THRESHOLD] = sensitivity.thresholdScore
        }
    }

    suspend fun setMatchThreshold(threshold: Float) {
        val clamped = VoiceBiometricMatcher.clampThreshold(threshold)
        val nearestPreset = BiometricSensitivity.entries.minByOrNull {
            kotlin.math.abs(it.thresholdScore - clamped)
        } ?: BiometricSensitivity.BALANCED
        context.biometricDataStore.edit { prefs ->
            prefs[Keys.MATCH_THRESHOLD] = clamped
            prefs[Keys.SENSITIVITY] = nearestPreset.name
        }
    }

    suspend fun setUnlockTimeout(timeout: SecurityTimeoutOption) {
        context.biometricDataStore.edit { it[Keys.UNLOCK_TIMEOUT] = timeout.name }
    }

    suspend fun setStrangerWarningLimit(limit: Int) {
        val clamped = OwnerGuardPolicy.clampWarningLimit(limit)
        context.biometricDataStore.edit { it[Keys.STRANGER_WARNING_LIMIT] = clamped }
    }

    suspend fun setAllowPinOnVoiceFail(allowed: Boolean) {
        context.biometricDataStore.edit { it[Keys.ALLOW_PIN_ON_VOICE_FAIL] = allowed }
    }

    suspend fun setAllowPinWhenOffline(allowed: Boolean) {
        context.biometricDataStore.edit { it[Keys.ALLOW_PIN_WHEN_OFFLINE] = allowed }
    }

    suspend fun saveFallbackPin(pin: String): Boolean {
        val hashed = PinSecurityHasher.hashPin(pin) ?: return false
        context.biometricDataStore.edit { prefs ->
            prefs[Keys.PIN_HASH_HEX] = hashed.hashHex
            prefs[Keys.PIN_SALT_HEX] = hashed.saltHex
        }
        return true
    }

    suspend fun verifyFallbackPin(candidatePin: String): Boolean {
        val prefs = context.biometricDataStore.data.first()
        return PinSecurityHasher.verifyPin(
            candidatePin = candidatePin,
            storedHashHex = prefs[Keys.PIN_HASH_HEX],
            storedSaltHex = prefs[Keys.PIN_SALT_HEX],
        )
    }

    suspend fun clearFallbackPin() {
        context.biometricDataStore.edit { prefs ->
            prefs.remove(Keys.PIN_HASH_HEX)
            prefs.remove(Keys.PIN_SALT_HEX)
        }
    }

    suspend fun clearVoiceprint() {
        context.biometricDataStore.edit { prefs ->
            prefs.remove(Keys.ENROLLED_VECTOR)
            prefs.remove(Keys.ENROLLED_AT_MS)
            prefs.remove(Keys.SAMPLE_COUNT)
            prefs[Keys.BIOMETRIC_LOCK_ENABLED] = false
        }
    }
}
