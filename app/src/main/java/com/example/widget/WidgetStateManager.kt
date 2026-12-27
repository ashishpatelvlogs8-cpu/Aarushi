package com.example.widget

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import androidx.glance.appwidget.updateAll
import com.example.MainActivity
import com.example.R
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.ReactorColorTheme
import com.example.data.preferences.VoiceBiometricRepository
import com.example.data.preferences.VoicePreferencesRepository
import com.example.voice.WakeWordServiceCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

object WidgetIntentContract {
    const val ACTION_VOICE_ACTIVATE = "com.example.action.WIDGET_VOICE_ACTIVATE"
    const val ACTION_WAKE_TOGGLE = "com.example.action.WIDGET_WAKE_TOGGLE"
    const val ACTION_OPEN_SYSTEMS = "com.example.action.WIDGET_OPEN_SYSTEMS"
    const val ACTION_PIN_SUCCESS = "com.example.action.WIDGET_PIN_SUCCESS"
    const val EXTRA_WIDGET_ACTION = "extra_widget_action"

    fun buildMainActivityIntent(
        context: Context,
        action: String,
        uriSuffix: String,
    ): Intent {
        return Intent(context, MainActivity::class.java).apply {
            this.action = action
            data = Uri.parse("arushi://widget/$uriSuffix")
            putExtra(EXTRA_WIDGET_ACTION, action)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
    }

    fun buildWifiPanelIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildBluetoothSettingsIntent(): Intent {
        return Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}

enum class WidgetSizeTier {
    COMPACT,
    STANDARD,
    EXPANDED,
}

data class WidgetControlSnapshot(
    val appLanguage: AppLanguage = AppLanguage.HINDI,
    val reactorTheme: ReactorColorTheme = ReactorColorTheme.NEON_BLUE,
    val darkHud: Boolean = true,
    val wakeWordPhrase: String = "Hey Arushi",
    val wakeWordRunning: Boolean = false,
    val isOffline: Boolean = false,
    val networkLabel: String = "Wi-Fi",
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val flashlightAvailable: Boolean = false,
    val isFlashlightOn: Boolean = false,
    val wifiEnabled: Boolean? = null,
    val mediaVolumePercent: Int = 50,
    val isMediaMuted: Boolean = false,
    val isBiometricLocked: Boolean = false,
    val lastFeedback: String? = null,
)

object WidgetOfflineLogic {
    fun resolveWidgetTier(widthDp: Float, heightDp: Float): WidgetSizeTier {
        return when {
            widthDp < 215f || heightDp < 130f -> WidgetSizeTier.COMPACT
            heightDp >= 205f && widthDp >= 245f -> WidgetSizeTier.EXPANDED
            else -> WidgetSizeTier.STANDARD
        }
    }

    fun computeMuteToggleResult(
        currentVolume: Int,
        minVolume: Int,
        maxVolume: Int,
        savedRestoreVolume: Int,
    ): Pair<Int, Int> {
        val safeMax = maxVolume.coerceAtLeast(1)
        val safeMin = minVolume.coerceIn(0, safeMax)
        return if (currentVolume > safeMin) {
            // Muting: return (targetVolume = min, newSavedRestoreVolume = currentVolume)
            safeMin to currentVolume
        } else {
            // Unmuting: restore saved level, or ~50% fallback if no sensible prior level saved
            val fallback = ((safeMax - safeMin) * 0.5f).roundToInt() + safeMin
            val restored = if (savedRestoreVolume > safeMin) {
                savedRestoreVolume.coerceIn(safeMin + 1, safeMax)
            } else {
                fallback.coerceIn(safeMin + 1, safeMax)
            }
            restored to restored
        }
    }

    fun computeVolumeStepUp(
        currentVolume: Int,
        minVolume: Int,
        maxVolume: Int,
    ): Int {
        val safeMax = maxVolume.coerceAtLeast(1)
        val safeMin = minVolume.coerceIn(0, safeMax)
        val step = ((safeMax - safeMin) / 6f).roundToInt().coerceAtLeast(1)
        return (currentVolume + step).coerceIn(safeMin, safeMax)
    }

    fun isDirectToggleBlockedByBiometrics(
        isSecurityArmed: Boolean,
        unlockedUntilMs: Long,
        nowMs: Long,
    ): Boolean {
        return isSecurityArmed && unlockedUntilMs <= nowMs
    }

    fun formatTelemetryPill(
        isOffline: Boolean,
        networkLabel: String,
        batteryPercent: Int,
        language: AppLanguage,
    ): String {
        val netText = if (isOffline) {
            if (language == AppLanguage.HINDI) "ऑफ़लाइन तैयार" else "OFFLINE READY"
        } else {
            networkLabel.uppercase()
        }
        return "$netText · $batteryPercent%"
    }
}

object WidgetStateStore {
    private const val PREFS_NAME = "arushi_widget_state"
    private const val KEY_TORCH_ON = "torch_on"
    private const val KEY_SAVED_VOLUME_INDEX = "saved_volume_index"
    private const val KEY_LAST_FEEDBACK = "last_feedback"
    private const val KEY_LAST_FEEDBACK_TS = "last_feedback_ts"
    private const val KEY_BIOMETRIC_UNLOCKED_UNTIL = "biometric_unlocked_until"
    private const val FEEDBACK_TTL_MS = 180_000L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isTorchOn(context: Context): Boolean = prefs(context).getBoolean(KEY_TORCH_ON, false)

    fun setTorchOn(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_TORCH_ON, enabled).apply()
    }

    fun getSavedVolumeIndex(context: Context, fallback: Int): Int =
        prefs(context).getInt(KEY_SAVED_VOLUME_INDEX, fallback)

    fun setSavedVolumeIndex(context: Context, index: Int) {
        prefs(context).edit().putInt(KEY_SAVED_VOLUME_INDEX, index).apply()
    }

    fun setLastFeedback(context: Context, message: String) {
        prefs(context).edit()
            .putString(KEY_LAST_FEEDBACK, message)
            .putLong(KEY_LAST_FEEDBACK_TS, System.currentTimeMillis())
            .apply()
    }

    fun getRecentFeedback(context: Context): String? {
        val p = prefs(context)
        val ts = p.getLong(KEY_LAST_FEEDBACK_TS, 0L)
        if (System.currentTimeMillis() - ts > FEEDBACK_TTL_MS) return null
        return p.getString(KEY_LAST_FEEDBACK, null)?.takeIf { it.isNotBlank() }
    }

    fun setBiometricUnlockedUntil(context: Context, unlockedUntilMs: Long) {
        prefs(context).edit().putLong(KEY_BIOMETRIC_UNLOCKED_UNTIL, unlockedUntilMs).apply()
    }

    fun getBiometricUnlockedUntil(context: Context): Long =
        prefs(context).getLong(KEY_BIOMETRIC_UNLOCKED_UNTIL, 0L)
}

object ArushiWidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun requestUpdate(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            runCatching { ArushiAppWidget().updateAll(appContext) }
        }
    }

    suspend fun updateImmediately(context: Context) {
        val appContext = context.applicationContext
        runCatching { ArushiAppWidget().updateAll(appContext) }
    }
}

object WidgetHardwareController {

    suspend fun readSnapshot(context: Context): WidgetControlSnapshot {
        val appContext = context.applicationContext
        val prefs = VoicePreferencesRepository(appContext).preferences.first()
        val bioProfile = VoiceBiometricRepository(appContext).profile.first()

        val batteryIntent = runCatching {
            appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPercent = if (level >= 0 && scale > 0) (level * 100) / scale else 100
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val networkLabel = resolveNetworkLabel(appContext)
        val isOffline = networkLabel == "Offline"

        val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        val hasFlash = appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH) &&
            findFlashCameraId(cameraManager) != null

        val wifiManager = appContext.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val wifiEnabled = runCatching { wifiManager?.isWifiEnabled }.getOrNull()

        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val (mediaVolumePercent, isMediaMuted) = readMediaVolumeState(audioManager)

        val wakeWordRunning = WakeWordServiceCoordinator.serviceState.value.isServiceRunning
        val isBiometricLocked = WidgetOfflineLogic.isDirectToggleBlockedByBiometrics(
            isSecurityArmed = bioProfile.isSecurityArmed,
            unlockedUntilMs = WidgetStateStore.getBiometricUnlockedUntil(appContext),
            nowMs = System.currentTimeMillis(),
        )

        return WidgetControlSnapshot(
            appLanguage = prefs.appLanguage,
            reactorTheme = prefs.reactorTheme,
            darkHud = prefs.darkHudTheme,
            wakeWordPhrase = prefs.wakeWordPhrase,
            wakeWordRunning = wakeWordRunning,
            isOffline = isOffline,
            networkLabel = networkLabel,
            batteryPercent = batteryPercent,
            isCharging = isCharging,
            flashlightAvailable = hasFlash,
            isFlashlightOn = WidgetStateStore.isTorchOn(appContext),
            wifiEnabled = wifiEnabled,
            mediaVolumePercent = mediaVolumePercent,
            isMediaMuted = isMediaMuted,
            isBiometricLocked = isBiometricLocked,
            lastFeedback = WidgetStateStore.getRecentFeedback(appContext),
        )
    }

    suspend fun toggleFlashlightOffline(context: Context): String {
        val appContext = context.applicationContext
        val prefs = VoicePreferencesRepository(appContext).preferences.first()
        val isHindi = prefs.appLanguage == AppLanguage.HINDI
        val bio = VoiceBiometricRepository(appContext).profile.first()

        if (WidgetOfflineLogic.isDirectToggleBlockedByBiometrics(
                isSecurityArmed = bio.isSecurityArmed,
                unlockedUntilMs = WidgetStateStore.getBiometricUnlockedUntil(appContext),
                nowMs = System.currentTimeMillis(),
            )
        ) {
            val msg = appContext.getString(R.string.widget_feedback_locked)
            WidgetStateStore.setLastFeedback(appContext, msg)
            return msg
        }

        val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        val cameraId = findFlashCameraId(cameraManager)
        if (cameraManager == null || cameraId == null) {
            val msg = if (isHindi) "फ्लैशलाइट उपलब्ध नहीं है।" else "Flashlight unavailable."
            WidgetStateStore.setLastFeedback(appContext, msg)
            return msg
        }

        val nextState = !WidgetStateStore.isTorchOn(appContext)
        return runCatching {
            cameraManager.setTorchMode(cameraId, nextState)
            WidgetStateStore.setTorchOn(appContext, nextState)
            val msg = when {
                isHindi && nextState -> "फ्लैशलाइट चालू है।"
                isHindi && !nextState -> "फ्लैशलाइट बंद है।"
                nextState -> "Flashlight turned on."
                else -> "Flashlight turned off."
            }
            WidgetStateStore.setLastFeedback(appContext, msg)
            msg
        }.getOrElse {
            val msg = if (isHindi) "फ्लैशलाइट नियंत्रित नहीं हो सकी।" else "Unable to toggle flashlight."
            WidgetStateStore.setLastFeedback(appContext, msg)
            msg
        }
    }

    suspend fun toggleMuteOffline(context: Context): String {
        val appContext = context.applicationContext
        val prefs = VoicePreferencesRepository(appContext).preferences.first()
        val isHindi = prefs.appLanguage == AppLanguage.HINDI
        val bio = VoiceBiometricRepository(appContext).profile.first()

        if (WidgetOfflineLogic.isDirectToggleBlockedByBiometrics(
                isSecurityArmed = bio.isSecurityArmed,
                unlockedUntilMs = WidgetStateStore.getBiometricUnlockedUntil(appContext),
                nowMs = System.currentTimeMillis(),
            )
        ) {
            val msg = appContext.getString(R.string.widget_feedback_locked)
            WidgetStateStore.setLastFeedback(appContext, msg)
            return msg
        }

        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return if (isHindi) "ऑडियो सेवा उपलब्ध नहीं।" else "Audio unavailable."

        val stream = AudioManager.STREAM_MUSIC
        val max = audioManager.getStreamMaxVolume(stream).coerceAtLeast(1)
        val min = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            audioManager.getStreamMinVolume(stream)
        } else {
            0
        }
        val current = audioManager.getStreamVolume(stream)
        val saved = WidgetStateStore.getSavedVolumeIndex(appContext, ((max - min) * 0.5f).roundToInt() + min)

        val (target, nextSaved) = WidgetOfflineLogic.computeMuteToggleResult(
            currentVolume = current,
            minVolume = min,
            maxVolume = max,
            savedRestoreVolume = saved,
        )
        WidgetStateStore.setSavedVolumeIndex(appContext, nextSaved)
        runCatching {
            audioManager.setStreamVolume(stream, target, AudioManager.FLAG_SHOW_UI)
        }

        val (updatedPercent, mutedNow) = readMediaVolumeState(audioManager)
        val msg = when {
            mutedNow && isHindi -> "मीडिया ऑडियो म्यूट किया गया।"
            mutedNow -> "Media audio muted."
            isHindi -> "ऑडियो अनम्यूट ($updatedPercent%)।"
            else -> "Media audio restored ($updatedPercent%)."
        }
        WidgetStateStore.setLastFeedback(appContext, msg)
        return msg
    }

    suspend fun stepVolumeUpOffline(context: Context): String {
        val appContext = context.applicationContext
        val prefs = VoicePreferencesRepository(appContext).preferences.first()
        val isHindi = prefs.appLanguage == AppLanguage.HINDI
        val bio = VoiceBiometricRepository(appContext).profile.first()

        if (WidgetOfflineLogic.isDirectToggleBlockedByBiometrics(
                isSecurityArmed = bio.isSecurityArmed,
                unlockedUntilMs = WidgetStateStore.getBiometricUnlockedUntil(appContext),
                nowMs = System.currentTimeMillis(),
            )
        ) {
            val msg = appContext.getString(R.string.widget_feedback_locked)
            WidgetStateStore.setLastFeedback(appContext, msg)
            return msg
        }

        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return if (isHindi) "ऑडियो सेवा उपलब्ध नहीं।" else "Audio unavailable."

        val stream = AudioManager.STREAM_MUSIC
        val max = audioManager.getStreamMaxVolume(stream).coerceAtLeast(1)
        val min = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            audioManager.getStreamMinVolume(stream)
        } else {
            0
        }
        val current = audioManager.getStreamVolume(stream)
        val next = WidgetOfflineLogic.computeVolumeStepUp(current, min, max)
        WidgetStateStore.setSavedVolumeIndex(appContext, next)
        runCatching {
            audioManager.setStreamVolume(stream, next, AudioManager.FLAG_SHOW_UI)
        }
        val (updatedPercent, _) = readMediaVolumeState(audioManager)
        val msg = if (isHindi) {
            "वॉल्यूम बढ़ाकर $updatedPercent% किया गया।"
        } else {
            "Media volume raised to $updatedPercent%."
        }
        WidgetStateStore.setLastFeedback(appContext, msg)
        return msg
    }

    suspend fun refreshStatusSnapshot(context: Context): String {
        val appContext = context.applicationContext
        val snap = readSnapshot(appContext)
        val msg = if (snap.appLanguage == AppLanguage.HINDI) {
            "बैटरी ${snap.batteryPercent}% · नेटवर्क ${snap.networkLabel} · वॉल्यूम ${snap.mediaVolumePercent}%"
        } else {
            "Battery ${snap.batteryPercent}% · ${snap.networkLabel} · Vol ${snap.mediaVolumePercent}%"
        }
        WidgetStateStore.setLastFeedback(appContext, msg)
        return msg
    }

    private fun findFlashCameraId(manager: CameraManager?): String? {
        manager ?: return null
        return runCatching {
            manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    private fun readMediaVolumeState(audioManager: AudioManager?): Pair<Int, Boolean> {
        val manager = audioManager ?: return 50 to false
        return runCatching {
            val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val min = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                manager.getStreamMinVolume(AudioManager.STREAM_MUSIC)
            } else {
                0
            }
            val current = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val percent = if (max > min) {
                (((current - min).toFloat() / (max - min)) * 100f).roundToInt().coerceIn(0, 100)
            } else {
                0
            }
            val muted = current <= min || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && manager.isStreamMute(AudioManager.STREAM_MUSIC))
            percent to muted
        }.getOrDefault(50 to false)
    }

    private fun resolveNetworkLabel(context: Context): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return "Offline"
        val active = cm.activeNetwork ?: return "Offline"
        val caps = cm.getNetworkCapabilities(active) ?: return "Offline"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }
    }
}
