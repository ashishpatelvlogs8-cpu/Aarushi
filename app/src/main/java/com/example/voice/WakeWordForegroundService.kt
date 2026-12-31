package com.example.voice

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.preferences.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

data class WakeWordServiceState(
    val isServiceRunning: Boolean = false,
    val isHotwordListening: Boolean = false,
    val isPausedForAppCapture: Boolean = false,
    val isMutedByUser: Boolean = false,
    val activeWakePhrase: String = "Hey Arushi",
    val lastHeardSnippet: String = "",
    val lastWakeTimestamp: Long = 0L,
    val serviceError: String? = null,
    val activeRecognizerMode: WakeWordRecognizerMode = WakeWordRecognizerMode.ONLINE_SERVICE,
    val offlineModePreference: WakeWordOfflineMode = WakeWordOfflineMode.AUTO_FALLBACK,
    val isNetworkConnected: Boolean = true,
    val onDeviceModelAvailable: Boolean = false,
    val offlineModelStatus: OfflineSpeechModelStatus = OfflineSpeechModelStatus.UNKNOWN,
    val offlineSwitchCount: Int = 0,
) {
    val isUsingOfflineRecognizer: Boolean
        get() = activeRecognizerMode == WakeWordRecognizerMode.ON_DEVICE_OFFLINE ||
            activeRecognizerMode == WakeWordRecognizerMode.PREFER_OFFLINE_SERVICE
}

sealed interface WakeWordEvent {
    data class WakeOnly(val phrase: String) : WakeWordEvent
    data class WakeWithCommand(val phrase: String, val command: String) : WakeWordEvent
    data object StoppedFromNotification : WakeWordEvent
}

object WakeWordServiceCoordinator {
    private val _serviceState = MutableStateFlow(WakeWordServiceState())
    val serviceState: StateFlow<WakeWordServiceState> = _serviceState.asStateFlow()

    private val _events = MutableSharedFlow<WakeWordEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<WakeWordEvent> = _events.asSharedFlow()

    private val uiObserverActive = AtomicBoolean(false)
    @Volatile
    private var immediatePauseCallback: (() -> Unit)? = null

    fun setUiObserverActive(active: Boolean) {
        uiObserverActive.set(active)
    }

    fun isUiObserverActive(): Boolean = uiObserverActive.get()

    internal fun registerImmediatePauseCallback(callback: (() -> Unit)?) {
        immediatePauseCallback = callback
    }

    internal fun updateState(transform: (WakeWordServiceState) -> WakeWordServiceState) {
        _serviceState.update(transform)
    }

    internal fun emitEvent(event: WakeWordEvent) {
        _events.tryEmit(event)
    }

    fun start(
        context: Context,
        wakePhrase: String,
        languageTag: String = "hi-IN",
        offlineMode: WakeWordOfflineMode = WakeWordOfflineMode.AUTO_FALLBACK,
    ) {
        val intent = Intent(context, WakeWordForegroundService::class.java).apply {
            action = WakeWordForegroundService.ACTION_START
            putExtra(WakeWordForegroundService.EXTRA_WAKE_PHRASE, wakePhrase)
            putExtra(WakeWordForegroundService.EXTRA_LANGUAGE_TAG, languageTag)
            putExtra(WakeWordForegroundService.EXTRA_OFFLINE_MODE, offlineMode.name)
        }
        runCatching {
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }.onFailure { err ->
            _serviceState.update {
                it.copy(
                    isServiceRunning = false,
                    isHotwordListening = false,
                    serviceError = err.localizedMessage ?: "Unable to start background wake-word service.",
                )
            }
        }
    }

    fun stop(context: Context) {
        if (!_serviceState.value.isServiceRunning) return
        val intent = Intent(context, WakeWordForegroundService::class.java).apply {
            action = WakeWordForegroundService.ACTION_STOP
        }
        runCatching { context.applicationContext.startService(intent) }
    }

    fun pauseForAppCapture(context: Context) {
        if (!_serviceState.value.isServiceRunning || _serviceState.value.isPausedForAppCapture) return
        immediatePauseCallback?.invoke()
        val intent = Intent(context, WakeWordForegroundService::class.java).apply {
            action = WakeWordForegroundService.ACTION_PAUSE
        }
        runCatching { context.applicationContext.startService(intent) }
    }

    /**
     * Synchronously releases background AudioRecord/SpeechRecognizer right before foreground
     * voice capture starts, avoiding ERROR_AUDIO / ERROR_RECOGNIZER_BUSY mic contention.
     */
    fun pauseForAppCaptureImmediately(context: Context) {
        if (!_serviceState.value.isServiceRunning) return
        immediatePauseCallback?.invoke()
        _serviceState.update {
            it.copy(
                isHotwordListening = false,
                isPausedForAppCapture = true,
            )
        }
        val intent = Intent(context, WakeWordForegroundService::class.java).apply {
            action = WakeWordForegroundService.ACTION_PAUSE
        }
        runCatching { context.applicationContext.startService(intent) }
    }

    fun resumeAfterAppCapture(context: Context) {
        if (!_serviceState.value.isServiceRunning) return
        val intent = Intent(context, WakeWordForegroundService::class.java).apply {
            action = WakeWordForegroundService.ACTION_RESUME
        }
        val appCtx = context.applicationContext
        runCatching { appCtx.startService(intent) }.onFailure {
            runCatching { ContextCompat.startForegroundService(appCtx, intent) }
        }
    }

    fun setMuted(context: Context, muted: Boolean) {
        _serviceState.update { it.copy(isMutedByUser = muted) }
        if (!_serviceState.value.isServiceRunning) return
        val intent = Intent(context, WakeWordForegroundService::class.java).apply {
            action = if (muted) WakeWordForegroundService.ACTION_MUTE else WakeWordForegroundService.ACTION_UNMUTE
        }
        val appCtx = context.applicationContext
        runCatching { appCtx.startService(intent) }.onFailure {
            runCatching { ContextCompat.startForegroundService(appCtx, intent) }
        }
    }

    fun pauseForCall(context: Context) {
        if (!_serviceState.value.isServiceRunning) return
        val intent = Intent(context, WakeWordForegroundService::class.java).apply {
            action = WakeWordForegroundService.ACTION_PAUSE_CALL
        }
        runCatching { context.applicationContext.startService(intent) }
    }

    fun resumeAfterCall(context: Context) {
        if (!_serviceState.value.isServiceRunning) return
        val intent = Intent(context, WakeWordForegroundService::class.java).apply {
            action = WakeWordForegroundService.ACTION_RESUME_CALL
        }
        val appCtx = context.applicationContext
        runCatching { appCtx.startService(intent) }.onFailure {
            runCatching { ContextCompat.startForegroundService(appCtx, intent) }
        }
    }

    fun updateWakeConfig(
        context: Context,
        wakePhrase: String,
        languageTag: String = "hi-IN",
        offlineMode: WakeWordOfflineMode = _serviceState.value.offlineModePreference,
    ) {
        _serviceState.update {
            it.copy(
                activeWakePhrase = wakePhrase,
                offlineModePreference = offlineMode,
            )
        }
        if (!_serviceState.value.isServiceRunning) return
        val intent = Intent(context, WakeWordForegroundService::class.java).apply {
            action = WakeWordForegroundService.ACTION_UPDATE_PHRASE
            putExtra(WakeWordForegroundService.EXTRA_WAKE_PHRASE, wakePhrase)
            putExtra(WakeWordForegroundService.EXTRA_LANGUAGE_TAG, languageTag)
            putExtra(WakeWordForegroundService.EXTRA_OFFLINE_MODE, offlineMode.name)
        }
        runCatching { context.applicationContext.startService(intent) }
    }

    fun probeOfflineSpeechSupport(context: Context, languageTag: String) {
        val appContext = context.applicationContext
        val online = isNetworkConnectedNow(appContext)
        val onDeviceReady = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext) }.getOrDefault(false)
        } else {
            false
        }

        _serviceState.update {
            it.copy(
                isNetworkConnected = online,
                onDeviceModelAvailable = onDeviceReady,
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && onDeviceReady) {
            runCatching {
                val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
                val probeIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                }
                recognizer.checkRecognitionSupport(
                    probeIntent,
                    ContextCompat.getMainExecutor(appContext),
                    object : RecognitionSupportCallback {
                        override fun onSupportResult(support: RecognitionSupport) {
                            val status = classifyRecognitionSupport(support, languageTag)
                            _serviceState.update { it.copy(offlineModelStatus = status) }
                            runCatching { recognizer.destroy() }
                        }

                        override fun onError(error: Int) {
                            _serviceState.update {
                                val fallbackStatus = if (onDeviceReady) {
                                    OfflineSpeechModelStatus.INSTALLED
                                } else {
                                    OfflineSpeechModelStatus.UNSUPPORTED
                                }
                                it.copy(offlineModelStatus = fallbackStatus)
                            }
                            runCatching { recognizer.destroy() }
                        }
                    },
                )
            }.onFailure {
                _serviceState.update {
                    it.copy(
                        offlineModelStatus = if (onDeviceReady) {
                            OfflineSpeechModelStatus.INSTALLED
                        } else {
                            OfflineSpeechModelStatus.UNSUPPORTED
                        },
                    )
                }
            }
        } else {
            _serviceState.update {
                it.copy(
                    offlineModelStatus = if (onDeviceReady) {
                        OfflineSpeechModelStatus.INSTALLED
                    } else {
                        OfflineSpeechModelStatus.UNSUPPORTED
                    },
                )
            }
        }
    }

    fun triggerOfflineModelDownload(context: Context, languageTag: String) {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val onDeviceReady = runCatching {
            SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)
        }.getOrDefault(false)
        if (!onDeviceReady) return

        _serviceState.update { it.copy(offlineModelStatus = OfflineSpeechModelStatus.DOWNLOADING) }
        runCatching {
            val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            }
            recognizer.triggerModelDownload(intent)
            Handler(Looper.getMainLooper()).postDelayed({
                runCatching { recognizer.destroy() }
                probeOfflineSpeechSupport(appContext, languageTag)
            }, 3_000L)
        }.onFailure {
            probeOfflineSpeechSupport(appContext, languageTag)
        }
    }

    internal fun isNetworkConnectedNow(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun classifyRecognitionSupport(
        support: RecognitionSupport,
        languageTag: String,
    ): OfflineSpeechModelStatus {
        val targetLower = languageTag.lowercase(Locale.ROOT)
        val baseLang = targetLower.substringBefore('-')

        fun List<String>.matchesLanguage(): Boolean = any { tag ->
            val lower = tag.lowercase(Locale.ROOT)
            lower == targetLower || lower.substringBefore('-') == baseLang
        }

        return when {
            support.installedOnDeviceLanguages.matchesLanguage() -> OfflineSpeechModelStatus.INSTALLED
            support.pendingOnDeviceLanguages.matchesLanguage() -> OfflineSpeechModelStatus.DOWNLOADING
            support.supportedOnDeviceLanguages.matchesLanguage() -> OfflineSpeechModelStatus.DOWNLOADABLE
            else -> OfflineSpeechModelStatus.UNSUPPORTED
        }
    }
}

class WakeWordForegroundService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val backgroundRunner by lazy { BackgroundCommandRunner(this) }
    private val beepSuppressor by lazy { SpeechBeepSuppressor(this) }
    private val vadMonitor by lazy { AudioRecordVadMonitor(this) }
    private var speechRecognizer: SpeechRecognizer? = null
    private var instantiatedMode: WakeWordRecognizerMode? = null
    private var configuredWakePhrase: String = "Hey Arushi"
    private var configuredLanguageTag: String = "hi-IN"
    private var configuredOfflineMode: WakeWordOfflineMode = WakeWordOfflineMode.AUTO_FALLBACK
    private var isPausedForCapture: Boolean = false
    private var isPausedForCall: Boolean = false
    private var isMutedByUser: Boolean = false
    private var isCapturingDirectCommand: Boolean = false
    private var isBackgroundConversationActive: Boolean = false
    private var backgroundConversationTurns: Int = 0
    private var useContinuousRecognizerFallback: Boolean = false
    private var isDestroyed: Boolean = false
    private var explicitStopRequested: Boolean = false
    private var lastWakeTriggeredAtMs: Long = 0L
    private var consecutiveNetworkErrors: Int = 0
    private var onDeviceLanguageErrorFallback: Boolean = false
    private var isBackgroundSpeaking: Boolean = false
    private var backgroundSpeechFinishedAtMs: Long = 0L
    private var currentUtterancePartial: String = ""
    private var connectivityCallback: ConnectivityManager.NetworkCallback? = null

    private val restartLoopRunnable = Runnable {
        if (!isDestroyed && !isPausedForCapture && !isPausedForCall && !isMutedByUser && hasMicPermission()) {
            if (!useContinuousRecognizerFallback && !isCapturingDirectCommand) {
                startVadStandbyInternal()
            } else {
                startHotwordRecognitionInternal()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val persisted = WakeWordKeepAliveStore.loadConfig(this)
        configuredWakePhrase = persisted.wakePhrase
        configuredLanguageTag = persisted.languageTag
        configuredOfflineMode = persisted.offlineMode
        backgroundRunner.setOnBeforeSpeakListener { beepSuppressor.restoreNow() }
        WakeWordServiceCoordinator.registerImmediatePauseCallback {
            mainHandler.post {
                if (!isDestroyed) {
                    isPausedForCapture = true
                    isCapturingDirectCommand = false
                    stopStandbyListeners()
                }
            }
            vadMonitor.stop()
        }
        cancelWatchdogReviveAlarm()
        createNotificationChannel()
        registerConnectivityMonitor()
        WakeWordServiceCoordinator.probeOfflineSpeechSupport(this, configuredLanguageTag)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val persisted = WakeWordKeepAliveStore.loadConfig(this)
        if (intent == null && !persisted.enabled) {
            stopServiceCleanly(fromNotification = false)
            return START_NOT_STICKY
        }

        val action = intent?.action ?: ACTION_START
        val incomingPhrase = intent?.getStringExtra(EXTRA_WAKE_PHRASE)
        configuredWakePhrase = when {
            !incomingPhrase.isNullOrBlank() -> incomingPhrase
            else -> persisted.wakePhrase
        }
        val incomingLang = intent?.getStringExtra(EXTRA_LANGUAGE_TAG)
        val resolvedLang = when {
            !incomingLang.isNullOrBlank() -> incomingLang
            else -> persisted.languageTag
        }
        val languageChanged = resolvedLang != configuredLanguageTag
        configuredLanguageTag = resolvedLang

        val incomingModeRaw = intent?.getStringExtra(EXTRA_OFFLINE_MODE)
        val parsedMode = incomingModeRaw?.let { raw ->
            runCatching { WakeWordOfflineMode.valueOf(raw) }.getOrNull()
        }
        val resolvedMode = parsedMode ?: persisted.offlineMode
        val offlineModeChanged = resolvedMode != configuredOfflineMode
        configuredOfflineMode = resolvedMode

        when (action) {
            ACTION_STOP -> {
                val fromNotification = intent?.getBooleanExtra(EXTRA_FROM_NOTIFICATION, false) == true
                stopServiceCleanly(fromNotification = fromNotification)
                return START_NOT_STICKY
            }

            ACTION_PAUSE -> {
                isPausedForCapture = true
                isCapturingDirectCommand = false
                isBackgroundConversationActive = false
                backgroundConversationTurns = 0
                stopStandbyListeners()
                WakeWordServiceCoordinator.updateState {
                    it.copy(
                        isHotwordListening = false,
                        isPausedForAppCapture = true,
                    )
                }
                updateNotification(subtitle = getString(R.string.wake_notif_paused))
                return START_STICKY
            }

            ACTION_RESUME -> {
                ensureForegroundPromoted()
                isPausedForCapture = false
                isCapturingDirectCommand = false
                isBackgroundConversationActive = false
                backgroundConversationTurns = 0
                WakeWordServiceCoordinator.updateState {
                    it.copy(isPausedForAppCapture = false)
                }
                updateNotification(subtitle = buildListeningNotificationSubtitle())
                if (!isMutedByUser) {
                    scheduleNextRecognitionCycle(delayMs = 200L)
                }
                return START_STICKY
            }

            ACTION_MUTE -> {
                ensureForegroundPromoted()
                isMutedByUser = true
                isCapturingDirectCommand = false
                isBackgroundConversationActive = false
                backgroundConversationTurns = 0
                stopStandbyListeners()
                WakeWordServiceCoordinator.updateState {
                    it.copy(
                        isHotwordListening = false,
                        isMutedByUser = true,
                    )
                }
                updateNotification(subtitle = getString(R.string.wake_notif_muted))
                return START_STICKY
            }

            ACTION_UNMUTE -> {
                ensureForegroundPromoted()
                isMutedByUser = false
                isPausedForCapture = false
                isCapturingDirectCommand = false
                isBackgroundConversationActive = false
                backgroundConversationTurns = 0
                WakeWordServiceCoordinator.updateState {
                    it.copy(
                        isMutedByUser = false,
                        isPausedForAppCapture = false,
                    )
                }
                updateNotification(subtitle = buildListeningNotificationSubtitle())
                if (!isPausedForCall) {
                    scheduleNextRecognitionCycle(delayMs = 200L)
                }
                return START_STICKY
            }

            ACTION_PAUSE_CALL -> {
                isPausedForCall = true
                isCapturingDirectCommand = false
                isBackgroundConversationActive = false
                backgroundConversationTurns = 0
                stopStandbyListeners()
                WakeWordServiceCoordinator.updateState {
                    it.copy(isHotwordListening = false)
                }
                updateNotification(subtitle = getString(R.string.wake_notif_paused_call))
                return START_STICKY
            }

            ACTION_RESUME_CALL -> {
                ensureForegroundPromoted()
                isPausedForCall = false
                updateNotification(subtitle = buildListeningNotificationSubtitle())
                if (!isPausedForCapture && !isMutedByUser) {
                    scheduleNextRecognitionCycle(delayMs = 350L)
                }
                return START_STICKY
            }

            ACTION_UPDATE_PHRASE -> {
                WakeWordKeepAliveStore.saveConfig(
                    context = this,
                    wakePhrase = configuredWakePhrase,
                    languageTag = configuredLanguageTag,
                    offlineMode = configuredOfflineMode,
                )
                if (languageChanged || offlineModeChanged) {
                    onDeviceLanguageErrorFallback = false
                }
                if (languageChanged) {
                    WakeWordServiceCoordinator.probeOfflineSpeechSupport(this, configuredLanguageTag)
                }
                WakeWordServiceCoordinator.updateState {
                    it.copy(
                        activeWakePhrase = configuredWakePhrase,
                        offlineModePreference = configuredOfflineMode,
                    )
                }
                if (offlineModeChanged && !isPausedForCapture && !isMutedByUser) {
                    stopRecognizerQuietly()
                    scheduleNextRecognitionCycle(delayMs = 150L)
                }
                updateNotification(
                    subtitle = when {
                        isMutedByUser -> getString(R.string.wake_notif_muted)
                        isPausedForCapture -> getString(R.string.wake_notif_paused)
                        else -> buildListeningNotificationSubtitle()
                    },
                )
                return START_STICKY
            }

            else -> {
                explicitStopRequested = false
                if (!hasMicPermission()) {
                    WakeWordServiceCoordinator.updateState {
                        it.copy(
                            isServiceRunning = false,
                            isHotwordListening = false,
                            serviceError = "Microphone permission is required to listen for \"$configuredWakePhrase\".",
                        )
                    }
                    stopSelf()
                    return START_NOT_STICKY
                }

                WakeWordKeepAliveStore.saveConfig(
                    context = this,
                    enabled = true,
                    wakePhrase = configuredWakePhrase,
                    languageTag = configuredLanguageTag,
                    offlineMode = configuredOfflineMode,
                )
                cancelWatchdogReviveAlarm()
                WakeWordServiceCoordinator.probeOfflineSpeechSupport(this, configuredLanguageTag)

                val notification = buildNotification(subtitle = buildListeningNotificationSubtitle())
                val started = runCatching {
                    val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    } else {
                        0
                    }
                    ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
                }.isSuccess

                if (!started) {
                    WakeWordServiceCoordinator.updateState {
                        it.copy(
                            isServiceRunning = false,
                            isHotwordListening = false,
                            serviceError = "Android blocked microphone foreground start.",
                        )
                    }
                    stopSelf()
                    return START_NOT_STICKY
                }

                isPausedForCapture = false
                isCapturingDirectCommand = false
                consecutiveNetworkErrors = 0
                WakeWordServiceCoordinator.updateState {
                    it.copy(
                        isServiceRunning = true,
                        isPausedForAppCapture = false,
                        activeWakePhrase = configuredWakePhrase,
                        offlineModePreference = configuredOfflineMode,
                        serviceError = null,
                    )
                }
                com.example.widget.ArushiWidgetUpdater.requestUpdate(this)
                scheduleNextRecognitionCycle(delayMs = 150L)
                return START_STICKY
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val shouldKeepAlive = !explicitStopRequested &&
            !isDestroyed &&
            WakeWordKeepAliveStore.isEnabled(this) &&
            hasMicPermission()
        if (shouldKeepAlive) {
            runCatching {
                val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    0
                }
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    buildNotification(subtitle = buildListeningNotificationSubtitle()),
                    fgsType,
                )
            }
            scheduleWatchdogReviveAlarm(delayMs = 1_500L)
            if (!isPausedForCapture) {
                scheduleNextRecognitionCycle(delayMs = 350L)
            }
        }
    }

    private fun registerConnectivityMonitor() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                mainHandler.post { handleConnectivityChange(connected = true) }
            }

            override fun onLost(network: Network) {
                mainHandler.post {
                    val stillOnline = WakeWordServiceCoordinator.isNetworkConnectedNow(this@WakeWordForegroundService)
                    handleConnectivityChange(connected = stillOnline)
                }
            }
        }
        connectivityCallback = callback
        runCatching { cm.registerDefaultNetworkCallback(callback) }
    }

    private fun handleConnectivityChange(connected: Boolean) {
        if (isDestroyed) return
        if (connected) {
            consecutiveNetworkErrors = 0
        }
        val prevMode = WakeWordServiceCoordinator.serviceState.value.activeRecognizerMode
        val onDeviceReady = isOnDeviceAvailable()
        val systemReady = SpeechRecognizer.isRecognitionAvailable(this)
        val nextMode = WakeWordFallbackPolicy.resolveRecognizerMode(
            modePreference = configuredOfflineMode,
            isNetworkConnected = connected,
            onDeviceAvailable = onDeviceReady,
            systemServiceAvailable = systemReady,
            consecutiveNetworkErrors = consecutiveNetworkErrors,
        )

        val switchedOfflineNow = nextMode != prevMode &&
            (nextMode == WakeWordRecognizerMode.ON_DEVICE_OFFLINE ||
                nextMode == WakeWordRecognizerMode.PREFER_OFFLINE_SERVICE)

        WakeWordServiceCoordinator.updateState {
            it.copy(
                isNetworkConnected = connected,
                onDeviceModelAvailable = onDeviceReady,
                activeRecognizerMode = nextMode,
                offlineSwitchCount = if (switchedOfflineNow) it.offlineSwitchCount + 1 else it.offlineSwitchCount,
            )
        }

        if (nextMode != instantiatedMode && !isPausedForCapture) {
            stopRecognizerQuietly()
            scheduleNextRecognitionCycle(delayMs = 200L)
        }
        if (nextMode != prevMode) {
            com.example.widget.ArushiWidgetUpdater.requestUpdate(this)
        }
        if (!isPausedForCapture && WakeWordServiceCoordinator.serviceState.value.isServiceRunning) {
            updateNotification(subtitle = buildListeningNotificationSubtitle())
        }
    }

    private fun isOnDeviceAvailable(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(this) }.getOrDefault(false)
        } else {
            false
        }
    }

    private fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun ensureForegroundPromoted() {
        if (!hasMicPermission()) return
        runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(subtitle = buildListeningNotificationSubtitle()),
                fgsType,
            )
        }
    }

    private fun scheduleNextRecognitionCycle(delayMs: Long) {
        if (isDestroyed || isPausedForCapture || isPausedForCall || isMutedByUser) return
        mainHandler.removeCallbacks(restartLoopRunnable)
        vadMonitor.stop()
        mainHandler.postDelayed(restartLoopRunnable, delayMs)
    }

    private fun stopStandbyListeners() {
        mainHandler.removeCallbacks(restartLoopRunnable)
        vadMonitor.stop()
        stopRecognizerQuietly()
        beepSuppressor.restoreNow()
    }

    private fun isBeepSoundEnabled(): Boolean {
        return WakeWordKeepAliveStore.loadConfig(this).effectiveBeepSoundEnabled
    }

    private fun startVadStandbyInternal() {
        if (isDestroyed || isPausedForCapture || isPausedForCall || isMutedByUser || !hasMicPermission()) return
        stopRecognizerQuietly()
        beepSuppressor.restoreNow()

        val onDeviceReady = isOnDeviceAvailable()
        val systemReady = SpeechRecognizer.isRecognitionAvailable(this)
        val isOnline = WakeWordServiceCoordinator.isNetworkConnectedNow(this)
        val targetMode = resolveEffectiveRecognizerMode(
            isOnline = isOnline,
            onDeviceReady = onDeviceReady,
            systemReady = systemReady,
        )
        if (targetMode == WakeWordRecognizerMode.UNAVAILABLE) {
            WakeWordServiceCoordinator.updateState {
                it.copy(
                    isHotwordListening = false,
                    isNetworkConnected = isOnline,
                    onDeviceModelAvailable = onDeviceReady,
                    activeRecognizerMode = WakeWordRecognizerMode.UNAVAILABLE,
                    serviceError = getString(R.string.wake_offline_unavailable_err),
                )
            }
            return
        }

        WakeWordServiceCoordinator.updateState {
            it.copy(
                isHotwordListening = true,
                isNetworkConnected = isOnline,
                onDeviceModelAvailable = onDeviceReady,
                activeRecognizerMode = targetMode,
                offlineModePreference = configuredOfflineMode,
                serviceError = null,
            )
        }
        updateNotification(subtitle = buildListeningNotificationSubtitle())

        vadMonitor.start(
            onSpeechDetected = {
                if (!isDestroyed && !isPausedForCapture && !isPausedForCall &&
                    !isMutedByUser && !isCapturingDirectCommand && hasMicPermission()
                ) {
                    mainHandler.postDelayed({
                        if (!isDestroyed && !isPausedForCapture && !isPausedForCall &&
                            !isMutedByUser && !isCapturingDirectCommand && hasMicPermission()
                        ) {
                            startHotwordRecognitionInternal()
                        }
                    }, 45L)
                }
            },
            onFallbackToContinuous = {
                useContinuousRecognizerFallback = true
                if (!isDestroyed && !isPausedForCapture && !isPausedForCall &&
                    !isMutedByUser && !isCapturingDirectCommand && hasMicPermission()
                ) {
                    startHotwordRecognitionInternal()
                }
            },
        )
    }

    private fun resolveEffectiveRecognizerMode(
        isOnline: Boolean,
        onDeviceReady: Boolean,
        systemReady: Boolean,
    ): WakeWordRecognizerMode {
        val baseMode = WakeWordFallbackPolicy.resolveRecognizerMode(
            modePreference = configuredOfflineMode,
            isNetworkConnected = isOnline,
            onDeviceAvailable = onDeviceReady,
            systemServiceAvailable = systemReady,
            consecutiveNetworkErrors = consecutiveNetworkErrors,
        )
        return if (baseMode == WakeWordRecognizerMode.ON_DEVICE_OFFLINE &&
            onDeviceLanguageErrorFallback &&
            isOnline &&
            systemReady
        ) {
            WakeWordRecognizerMode.ONLINE_SERVICE
        } else {
            baseMode
        }
    }

    private fun startHotwordRecognitionInternal() {
        if (isDestroyed || isPausedForCapture || isPausedForCall || isMutedByUser || !hasMicPermission()) return

        val onDeviceReady = isOnDeviceAvailable()
        val systemReady = SpeechRecognizer.isRecognitionAvailable(this)
        val isOnline = WakeWordServiceCoordinator.isNetworkConnectedNow(this)
        val targetMode = resolveEffectiveRecognizerMode(
            isOnline = isOnline,
            onDeviceReady = onDeviceReady,
            systemReady = systemReady,
        )

        if (targetMode == WakeWordRecognizerMode.UNAVAILABLE) {
            WakeWordServiceCoordinator.updateState {
                it.copy(
                    isHotwordListening = false,
                    isNetworkConnected = isOnline,
                    onDeviceModelAvailable = onDeviceReady,
                    activeRecognizerMode = WakeWordRecognizerMode.UNAVAILABLE,
                    serviceError = getString(R.string.wake_offline_unavailable_err),
                )
            }
            return
        }

        val previousMode = WakeWordServiceCoordinator.serviceState.value.activeRecognizerMode
        val modeSwitchedToOffline = previousMode != targetMode &&
            (targetMode == WakeWordRecognizerMode.ON_DEVICE_OFFLINE ||
                targetMode == WakeWordRecognizerMode.PREFER_OFFLINE_SERVICE)

        // Recreate recognizer cleanly when toggling between On-Device and System recognizers
        if (speechRecognizer == null || instantiatedMode != targetMode) {
            stopRecognizerQuietly()
            speechRecognizer = createRecognizerForMode(targetMode).apply {
                setRecognitionListener(createHotwordListener())
            }
            instantiatedMode = targetMode
        }

        currentUtterancePartial = ""
        val useOfflineExtras = targetMode == WakeWordRecognizerMode.ON_DEVICE_OFFLINE ||
            targetMode == WakeWordRecognizerMode.PREFER_OFFLINE_SERVICE

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, configuredLanguageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, configuredLanguageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 2)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, useOfflineExtras)
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                if (useOfflineExtras) 750L else 1200L,
            )
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                if (useOfflineExtras) 550L else 950L,
            )
        }

        if (!isBeepSoundEnabled()) {
            beepSuppressor.suppressForTransition(800L)
        }
        runCatching {
            speechRecognizer?.startListening(intent)
            WakeWordServiceCoordinator.updateState {
                it.copy(
                    isHotwordListening = true,
                    isNetworkConnected = isOnline,
                    onDeviceModelAvailable = onDeviceReady,
                    activeRecognizerMode = targetMode,
                    offlineModePreference = configuredOfflineMode,
                    offlineSwitchCount = if (modeSwitchedToOffline) it.offlineSwitchCount + 1 else it.offlineSwitchCount,
                    serviceError = null,
                )
            }
            updateNotification(subtitle = buildListeningNotificationSubtitle())
        }.onFailure { err ->
            beepSuppressor.restoreNow()
            stopRecognizerQuietly()
            WakeWordServiceCoordinator.updateState {
                it.copy(
                    isHotwordListening = false,
                    serviceError = err.localizedMessage,
                )
            }
            scheduleNextRecognitionCycle(delayMs = 1500L)
        }
    }

    private fun createRecognizerForMode(mode: WakeWordRecognizerMode): SpeechRecognizer {
        return if (mode == WakeWordRecognizerMode.ON_DEVICE_OFFLINE &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        ) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
        } else {
            SpeechRecognizer.createSpeechRecognizer(this)
        }
    }

    private fun stopRecognizerQuietly() {
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
        instantiatedMode = null
    }

    private fun createHotwordListener(): RecognitionListener {
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (!isBeepSoundEnabled()) {
                    beepSuppressor.scheduleRestoreAfterReady(160L)
                }
                WakeWordServiceCoordinator.updateState {
                    it.copy(isHotwordListening = !isPausedForCapture)
                }
            }

            override fun onBeginningOfSpeech() {
                currentUtterancePartial = ""
            }

            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                beepSuppressor.restoreNow()
                WakeWordServiceCoordinator.updateState {
                    it.copy(isHotwordListening = false)
                }
                if (isDestroyed) return
                if (isCapturingDirectCommand) {
                    isCapturingDirectCommand = false
                    val partial = currentUtterancePartial.trim()
                    currentUtterancePartial = ""
                    if (partial.isNotBlank() &&
                        (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                    ) {
                        executeAutonomousCommandInBackground(partial)
                    } else if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                        if (isBackgroundConversationActive) {
                            isBackgroundConversationActive = false
                            backgroundConversationTurns = 0
                            resumeHotwordLoopFromBackgroundTask()
                        } else {
                            announceNotUnderstoodAndResume()
                        }
                    } else {
                        isBackgroundConversationActive = false
                        backgroundConversationTurns = 0
                        resumeHotwordLoopFromBackgroundTask()
                    }
                    return
                }
                if (isPausedForCapture || isPausedForCall || isMutedByUser) return

                val echoWindowClear = !isBackgroundSpeaking &&
                    (System.currentTimeMillis() - backgroundSpeechFinishedAtMs > 1_200L)

                // Lightweight offline recognizers can emit a valid wake or direct command partial right before timing out
                if ((error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) &&
                    currentUtterancePartial.isNotBlank() &&
                    echoWindowClear
                ) {
                    val partialWake = WakeWordMatcher.match(currentUtterancePartial, configuredWakePhrase)
                    val matched = if (partialWake != WakeWordMatchResult.NoMatch) {
                        partialWake
                    } else if (!WakeWordServiceCoordinator.isUiObserverActive()) {
                        WakeWordFallbackPolicy.evaluateBackgroundDirectCommandFallback(
                            candidates = emptyList(),
                            partialSnippet = currentUtterancePartial,
                        )?.let { directCmd ->
                            WakeWordMatchResult.WakeWithCommand("Direct Voice", directCmd)
                        } ?: WakeWordMatchResult.NoMatch
                    } else {
                        WakeWordMatchResult.NoMatch
                    }
                    val now = System.currentTimeMillis()
                    if (matched != WakeWordMatchResult.NoMatch && now - lastWakeTriggeredAtMs > 1200L) {
                        currentUtterancePartial = ""
                        lastWakeTriggeredAtMs = now
                        handleWakeWordTriggered(matched)
                        return
                    }
                }
                currentUtterancePartial = ""

                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    stopServiceCleanly(fromNotification = false)
                    return
                }

                // Error 12 (ERROR_LANGUAGE_NOT_SUPPORTED) or 13 (ERROR_LANGUAGE_UNAVAILABLE) on-device: fail over to online recognizer when connected
                if (instantiatedMode == WakeWordRecognizerMode.ON_DEVICE_OFFLINE &&
                    (error == 12 || error == 13 || error == SpeechRecognizer.ERROR_CLIENT) &&
                    WakeWordServiceCoordinator.isNetworkConnectedNow(this@WakeWordForegroundService) &&
                    SpeechRecognizer.isRecognitionAvailable(this@WakeWordForegroundService)
                ) {
                    onDeviceLanguageErrorFallback = true
                    stopRecognizerQuietly()
                    scheduleNextRecognitionCycle(delayMs = 300L)
                    return
                }

                if (WakeWordFallbackPolicy.isNetworkFailureCode(error)) {
                    consecutiveNetworkErrors += 1
                    stopRecognizerQuietly()
                } else if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                    error == SpeechRecognizer.ERROR_AUDIO ||
                    error == SpeechRecognizer.ERROR_CLIENT
                ) {
                    stopRecognizerQuietly()
                }

                val currentMode = instantiatedMode ?: WakeWordServiceCoordinator.serviceState.value.activeRecognizerMode
                val delayMs = WakeWordFallbackPolicy.backoffDelayMs(error, currentMode)
                scheduleNextRecognitionCycle(delayMs = delayMs)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    currentUtterancePartial = partial
                    WakeWordServiceCoordinator.updateState {
                        it.copy(lastHeardSnippet = partial)
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                beepSuppressor.restoreNow()
                WakeWordServiceCoordinator.updateState {
                    it.copy(isHotwordListening = false)
                }
                val candidates = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                val primary = candidates.firstOrNull()?.trim().orEmpty()
                if (primary.isNotBlank()) {
                    WakeWordServiceCoordinator.updateState {
                        it.copy(lastHeardSnippet = primary)
                    }
                }

                if (isCapturingDirectCommand) {
                    isCapturingDirectCommand = false
                    val spokenCommand = primary.ifBlank { currentUtterancePartial.trim() }
                    currentUtterancePartial = ""
                    if (spokenCommand.isNotBlank()) {
                        executeAutonomousCommandInBackground(spokenCommand)
                    } else if (isBackgroundConversationActive) {
                        isBackgroundConversationActive = false
                        backgroundConversationTurns = 0
                        resumeHotwordLoopFromBackgroundTask()
                    } else {
                        announceNotUnderstoodAndResume()
                    }
                    return
                }

                if (isPausedForCapture || isPausedForCall || isMutedByUser) {
                    currentUtterancePartial = ""
                    return
                }

                val echoWindowClear = !isBackgroundSpeaking &&
                    (System.currentTimeMillis() - backgroundSpeechFinishedAtMs > 1_200L)
                if (!echoWindowClear) {
                    currentUtterancePartial = ""
                    scheduleNextRecognitionCycle(delayMs = 400L)
                    return
                }

                val wakeResult = WakeWordFallbackPolicy.evaluateMatchWithSnippetFallback(
                    candidates = candidates,
                    partialSnippet = currentUtterancePartial,
                    configuredWakePhrase = configuredWakePhrase,
                )
                val detectedResult = if (wakeResult != WakeWordMatchResult.NoMatch) {
                    wakeResult
                } else if (!WakeWordServiceCoordinator.isUiObserverActive()) {
                    WakeWordFallbackPolicy.evaluateBackgroundDirectCommandFallback(
                        candidates = candidates,
                        partialSnippet = currentUtterancePartial,
                    )?.let { directCmd ->
                        WakeWordMatchResult.WakeWithCommand("Direct Voice", directCmd)
                    } ?: WakeWordMatchResult.NoMatch
                } else {
                    WakeWordMatchResult.NoMatch
                }
                currentUtterancePartial = ""

                val now = System.currentTimeMillis()
                if (detectedResult != WakeWordMatchResult.NoMatch && now - lastWakeTriggeredAtMs > 1200L) {
                    lastWakeTriggeredAtMs = now
                    handleWakeWordTriggered(detectedResult)
                } else {
                    val delay = if (instantiatedMode == WakeWordRecognizerMode.ON_DEVICE_OFFLINE) 220L else 260L
                    scheduleNextRecognitionCycle(delayMs = delay)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
    }

    private fun handleWakeWordTriggered(match: WakeWordMatchResult) {
        playWakeConfirmationChime()
        vadMonitor.stop()
        stopRecognizerQuietly()
        isPausedForCapture = true

        WakeWordServiceCoordinator.updateState {
            it.copy(
                isHotwordListening = false,
                isPausedForAppCapture = true,
                lastWakeTimestamp = System.currentTimeMillis(),
            )
        }

        if (WakeWordServiceCoordinator.isUiObserverActive()) {
            when (match) {
                is WakeWordMatchResult.WakeOnly -> {
                    WakeWordServiceCoordinator.emitEvent(WakeWordEvent.WakeOnly(match.matchedPhrase))
                    updateNotification(subtitle = getString(R.string.wake_notif_triggered, match.matchedPhrase))
                }
                is WakeWordMatchResult.WakeWithCommand -> {
                    WakeWordServiceCoordinator.emitEvent(
                        WakeWordEvent.WakeWithCommand(
                            phrase = match.matchedPhrase,
                            command = match.command,
                        ),
                    )
                    updateNotification(subtitle = getString(R.string.wake_notif_triggered, match.command))
                }
                WakeWordMatchResult.NoMatch -> Unit
            }
            return
        }

        // App UI was minimized or swiped away from Recents: handle everything autonomously in background!
        when (match) {
            is WakeWordMatchResult.WakeWithCommand -> {
                backgroundConversationTurns = 0
                isBackgroundConversationActive = false
                updateNotification(subtitle = getString(R.string.wake_notif_triggered, match.command))
                executeAutonomousCommandInBackground(match.command)
            }

            is WakeWordMatchResult.WakeOnly -> {
                updateNotification(subtitle = getString(R.string.wake_notif_triggered, match.matchedPhrase))
                serviceScope.launch {
                    val persisted = WakeWordKeepAliveStore.loadConfig(this@WakeWordForegroundService)
                    val language = persisted.resolvedLanguage
                    isBackgroundConversationActive = persisted.effectiveContinuousConversation
                    backgroundConversationTurns = 0
                    if (persisted.effectiveAutoSpeak) {
                        isBackgroundSpeaking = true
                        try {
                            val prompt = VoiceAnnouncementFormatter.formatConversationWakeGreeting(language)
                            backgroundRunner.speakAndAwaitCompletion(
                                rawText = prompt,
                                language = language,
                                rate = persisted.speechRate,
                                pitch = persisted.voicePitch,
                                volume = persisted.voiceVolume,
                                preferFemaleVoice = persisted.effectivePreferFemaleVoice,
                                preferredVoiceName = persisted.preferredVoiceName,
                            )
                        } finally {
                            isBackgroundSpeaking = false
                            backgroundSpeechFinishedAtMs = System.currentTimeMillis()
                        }
                    }
                    startDirectCommandCaptureInternal()
                }
            }

            WakeWordMatchResult.NoMatch -> resumeHotwordLoopFromBackgroundTask()
        }
    }

    private fun executeAutonomousCommandInBackground(commandText: String) {
        serviceScope.launch {
            var handedOff = false
            try {
                val persisted = WakeWordKeepAliveStore.loadConfig(this@WakeWordForegroundService)
                val language = persisted.resolvedLanguage

                val endRequested = ContinuousConversationPolicy.isExplicitEndConversationPhrase(commandText) ||
                    (persisted.effectiveContinuousConversation && ContinuousConversationPolicy.isConversationEndPhrase(commandText))
                if (endRequested) {
                    isBackgroundConversationActive = false
                    backgroundConversationTurns = 0
                    if (persisted.effectiveAutoSpeak) {
                        isBackgroundSpeaking = true
                        try {
                            backgroundRunner.speakAndAwaitCompletion(
                                rawText = ContinuousConversationPolicy.closingReplyFor(language),
                                language = language,
                                rate = persisted.speechRate,
                                pitch = persisted.voicePitch,
                                volume = persisted.voiceVolume,
                                preferFemaleVoice = persisted.effectivePreferFemaleVoice,
                                preferredVoiceName = persisted.preferredVoiceName,
                            )
                        } finally {
                            isBackgroundSpeaking = false
                            backgroundSpeechFinishedAtMs = System.currentTimeMillis()
                        }
                    }
                    handedOff = true
                    resumeHotwordLoopFromBackgroundTask()
                    return@launch
                }

                isBackgroundSpeaking = true
                var outcome: BackgroundExecutionOutcome? = null
                try {
                    runCatching {
                        val execOutcome = backgroundRunner.executeCommand(commandText)
                        outcome = execOutcome
                        val shortSnippet = execOutcome.replyText.lineSequence().firstOrNull()?.take(72).orEmpty()
                        if (shortSnippet.isNotBlank() && !isDestroyed) {
                            updateNotification(subtitle = shortSnippet)
                        }
                    }
                } finally {
                    isBackgroundSpeaking = false
                    backgroundSpeechFinishedAtMs = System.currentTimeMillis()
                }

                val latestConfig = WakeWordKeepAliveStore.loadConfig(this@WakeWordForegroundService)
                val canContinueFollowUp = !isDestroyed &&
                    !isMutedByUser &&
                    !isPausedForCall &&
                    !WakeWordServiceCoordinator.isUiObserverActive() &&
                    latestConfig.effectiveContinuousConversation &&
                    (outcome?.shouldKeepConversationOpen == true) &&
                    backgroundConversationTurns < ContinuousConversationPolicy.MAX_CONSECUTIVE_FOLLOWUP_TURNS

                if (canContinueFollowUp) {
                    isBackgroundConversationActive = true
                    backgroundConversationTurns += 1
                    if (latestConfig.effectiveAutoSpeak) {
                        isBackgroundSpeaking = true
                        try {
                            val followUpPrompt = VoiceAnnouncementFormatter.formatConversationFollowUpPrompt(
                                latestConfig.resolvedLanguage,
                            )
                            backgroundRunner.speakAndAwaitCompletion(
                                rawText = followUpPrompt,
                                language = latestConfig.resolvedLanguage,
                                rate = latestConfig.speechRate,
                                pitch = latestConfig.voicePitch,
                                volume = latestConfig.voiceVolume,
                                preferFemaleVoice = latestConfig.effectivePreferFemaleVoice,
                                preferredVoiceName = latestConfig.preferredVoiceName,
                            )
                        } finally {
                            isBackgroundSpeaking = false
                            backgroundSpeechFinishedAtMs = System.currentTimeMillis()
                        }
                    }
                    handedOff = true
                    startDirectCommandCaptureInternal()
                } else {
                    isBackgroundConversationActive = false
                    backgroundConversationTurns = 0
                    handedOff = true
                    resumeHotwordLoopFromBackgroundTask()
                }
            } finally {
                if (!handedOff && !isDestroyed) {
                    isBackgroundSpeaking = false
                    isCapturingDirectCommand = false
                    isPausedForCapture = false
                    resumeHotwordLoopFromBackgroundTask()
                }
            }
        }
    }

    private fun announceNotUnderstoodAndResume() {
        val persisted = WakeWordKeepAliveStore.loadConfig(this)
        if (!persisted.effectiveAutoSpeak) {
            resumeHotwordLoopFromBackgroundTask()
            return
        }
        serviceScope.launch {
            isBackgroundSpeaking = true
            try {
                runCatching {
                    backgroundRunner.speakNotUnderstood(persisted)
                }
            } finally {
                isBackgroundSpeaking = false
                backgroundSpeechFinishedAtMs = System.currentTimeMillis()
            }
            resumeHotwordLoopFromBackgroundTask()
        }
    }

    private fun startDirectCommandCaptureInternal() {
        if (isDestroyed || isMutedByUser || isPausedForCall || !hasMicPermission()) {
            resumeHotwordLoopFromBackgroundTask()
            return
        }
        val onDeviceReady = isOnDeviceAvailable()
        val systemReady = SpeechRecognizer.isRecognitionAvailable(this)
        val isOnline = WakeWordServiceCoordinator.isNetworkConnectedNow(this)
        val targetMode = resolveEffectiveRecognizerMode(
            isOnline = isOnline,
            onDeviceReady = onDeviceReady,
            systemReady = systemReady,
        )
        if (targetMode == WakeWordRecognizerMode.UNAVAILABLE) {
            resumeHotwordLoopFromBackgroundTask()
            return
        }

        vadMonitor.stop()
        stopRecognizerQuietly()
        speechRecognizer = createRecognizerForMode(targetMode).apply {
            setRecognitionListener(createHotwordListener())
        }
        instantiatedMode = targetMode
        isCapturingDirectCommand = true
        currentUtterancePartial = ""

        val useOfflineExtras = targetMode == WakeWordRecognizerMode.ON_DEVICE_OFFLINE ||
            targetMode == WakeWordRecognizerMode.PREFER_OFFLINE_SERVICE
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, configuredLanguageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, configuredLanguageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 2)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, useOfflineExtras)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
        }

        if (!isBeepSoundEnabled()) {
            beepSuppressor.suppressForTransition(800L)
        }
        runCatching {
            speechRecognizer?.startListening(intent)
        }.onFailure {
            beepSuppressor.restoreNow()
            isCapturingDirectCommand = false
            isBackgroundConversationActive = false
            backgroundConversationTurns = 0
            resumeHotwordLoopFromBackgroundTask()
        }
    }

    private fun resumeHotwordLoopFromBackgroundTask() {
        if (isDestroyed) return
        isPausedForCapture = false
        isCapturingDirectCommand = false
        WakeWordServiceCoordinator.updateState {
            it.copy(isPausedForAppCapture = false)
        }
        if (isMutedByUser) {
            updateNotification(subtitle = getString(R.string.wake_notif_muted))
            return
        }
        updateNotification(subtitle = buildListeningNotificationSubtitle())
        scheduleNextRecognitionCycle(delayMs = 450L)
    }

    private fun buildListeningNotificationSubtitle(): String {
        if (isMutedByUser) {
            return getString(R.string.wake_notif_muted)
        }
        if (isPausedForCall) {
            return getString(R.string.wake_notif_paused_call)
        }
        val state = WakeWordServiceCoordinator.serviceState.value
        return if (state.isUsingOfflineRecognizer) {
            getString(R.string.wake_notif_listening_offline, configuredWakePhrase)
        } else {
            getString(R.string.wake_notif_listening, configuredWakePhrase)
        }
    }

    private fun playWakeConfirmationChime() {
        if (!isBeepSoundEnabled()) return
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
            mainHandler.postDelayed({ runCatching { tone.release() } }, 220L)
        }
    }

    private fun stopServiceCleanly(fromNotification: Boolean) {
        explicitStopRequested = true
        isDestroyed = true
        isCapturingDirectCommand = false
        isBackgroundConversationActive = false
        backgroundConversationTurns = 0
        cancelWatchdogReviveAlarm()
        if (fromNotification) {
            WakeWordKeepAliveStore.saveConfig(this, enabled = false)
        }
        stopStandbyListeners()
        beepSuppressor.release()
        WakeWordServiceCoordinator.updateState { prev ->
            WakeWordServiceState(
                activeWakePhrase = configuredWakePhrase,
                offlineModePreference = configuredOfflineMode,
                isNetworkConnected = prev.isNetworkConnected,
                onDeviceModelAvailable = prev.onDeviceModelAvailable,
                offlineModelStatus = prev.offlineModelStatus,
            )
        }
        if (fromNotification) {
            WakeWordServiceCoordinator.emitEvent(WakeWordEvent.StoppedFromNotification)
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun watchdogPendingIntent(): PendingIntent {
        val intent = Intent(this, WakeWordKeepAliveReceiver::class.java).apply {
            action = WakeWordKeepAliveReceiver.ACTION_KEEPALIVE_REVIVE
        }
        return PendingIntent.getBroadcast(
            this,
            WATCHDOG_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun scheduleWatchdogReviveAlarm(delayMs: Long) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching {
            alarmManager.set(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + delayMs,
                watchdogPendingIntent(),
            )
        }
    }

    private fun cancelWatchdogReviveAlarm() {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { alarmManager.cancel(watchdogPendingIntent()) }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.wake_notif_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = getString(R.string.wake_notif_channel_desc)
                    setShowBadge(false)
                }
                val manager = getSystemService(NotificationManager::class.java)
                manager?.createNotificationChannel(channel)
            }
        }
    }

    private fun updateNotification(subtitle: String) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification(subtitle))
    }

    private fun buildNotification(subtitle: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, WakeWordForegroundService::class.java).apply {
            action = ACTION_STOP
            putExtra(EXTRA_FROM_NOTIFICATION, true)
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.wake_notif_title))
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPendingIntent)
            .addAction(
                0,
                getString(R.string.wake_notif_stop_action),
                stopPendingIntent,
            )
            .build()
    }

    override fun onDestroy() {
        val unexpectedKill = !explicitStopRequested && WakeWordKeepAliveStore.isEnabled(this) && hasMicPermission()
        isDestroyed = true
        isCapturingDirectCommand = false
        isBackgroundConversationActive = false
        backgroundConversationTurns = 0
        WakeWordServiceCoordinator.registerImmediatePauseCallback(null)
        connectivityCallback?.let { cb ->
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            runCatching { cm?.unregisterNetworkCallback(cb) }
        }
        connectivityCallback = null
        stopStandbyListeners()
        beepSuppressor.release()
        backgroundRunner.release()
        serviceScope.cancel()
        WakeWordServiceCoordinator.updateState { prev ->
            WakeWordServiceState(
                activeWakePhrase = configuredWakePhrase,
                offlineModePreference = configuredOfflineMode,
                isNetworkConnected = prev.isNetworkConnected,
                onDeviceModelAvailable = prev.onDeviceModelAvailable,
                offlineModelStatus = prev.offlineModelStatus,
            )
        }
        com.example.widget.ArushiWidgetUpdater.requestUpdate(this)
        if (unexpectedKill) {
            scheduleWatchdogReviveAlarm(delayMs = 1_500L)
        }
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.voice.action.WAKE_START"
        const val ACTION_STOP = "com.example.voice.action.WAKE_STOP"
        const val ACTION_PAUSE = "com.example.voice.action.WAKE_PAUSE"
        const val ACTION_RESUME = "com.example.voice.action.WAKE_RESUME"
        const val ACTION_MUTE = "com.example.voice.action.WAKE_MUTE"
        const val ACTION_UNMUTE = "com.example.voice.action.WAKE_UNMUTE"
        const val ACTION_PAUSE_CALL = "com.example.voice.action.WAKE_PAUSE_CALL"
        const val ACTION_RESUME_CALL = "com.example.voice.action.WAKE_RESUME_CALL"
        const val ACTION_UPDATE_PHRASE = "com.example.voice.action.WAKE_UPDATE_PHRASE"

        const val EXTRA_WAKE_PHRASE = "extra_wake_phrase"
        const val EXTRA_LANGUAGE_TAG = "extra_language_tag"
        const val EXTRA_OFFLINE_MODE = "extra_offline_mode"
        private const val EXTRA_FROM_NOTIFICATION = "extra_from_notification"

        private const val CHANNEL_ID = "arushi_wake_word_channel"
        private const val NOTIFICATION_ID = 4102
        private const val WATCHDOG_REQUEST_CODE = 4199
    }
}
