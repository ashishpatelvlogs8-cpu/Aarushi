package com.example.ui

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.ArushiAiRepository
import com.example.data.ai.FirebaseArushiAiRepository
import com.example.data.local.ArushiDatabase
import com.example.data.local.ArushiLocalRepository
import com.example.data.local.ChatMessageEntity
import com.example.data.local.DailyReminderEntity
import com.example.data.local.HistoryFilterType
import com.example.data.local.HistorySearchCriteria
import com.example.data.local.HistoryTimeRange
import com.example.data.local.MemoryNoteEntity
import com.example.data.local.MessageRole
import com.example.data.local.QuickShortcutEntity
import com.example.data.local.ResponseSource
import com.example.data.local.VoiceRoutineEntity
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.HudColorTheme
import com.example.data.preferences.PersonaStyle
import com.example.data.preferences.ReactorColorTheme
import com.example.data.preferences.VoiceAssistantMode
import com.example.data.preferences.VoiceBiometricProfile
import com.example.data.preferences.VoiceBiometricRepository
import com.example.data.preferences.VoicePreferences
import com.example.data.preferences.VoicePreferencesRepository
import com.example.device.CommandHandlingResult
import com.example.device.DailyReminderScheduler
import com.example.device.DeviceCommandEngine
import com.example.device.DeviceTelemetry
import com.example.device.EntertainmentAssistant
import com.example.device.EntertainmentIntent
import com.example.device.EntertainmentKind
import com.example.device.RoutineEngineLogic
import com.example.device.RoutineExecutionProgress
import com.example.device.RoutineStep
import com.example.device.RoutineStepType
import com.example.entertainment.CreativeCategory
import com.example.entertainment.CreativeEntertainmentCatalog
import com.example.entertainment.CreativeEntry
import com.example.security.AudioCaptureResult
import com.example.security.BiometricSensitivity
import com.example.security.DeviceLockController
import com.example.security.OwnerGuardPolicy
import com.example.security.PinSecurityHasher
import com.example.security.SecurityTimeoutOption
import com.example.security.SecurityUtilityCommand
import com.example.security.SensitiveCommandCategory
import com.example.security.SensitiveCommandClassifier
import com.example.security.VoiceAudioRecorder
import com.example.security.VoiceBiometricMatcher
import com.example.security.VoicePrintVector
import com.example.security.VoiceSampleExtraction
import com.example.security.VoiceSampleIssue
import com.example.ui.components.BiometricCaptureStage
import com.example.ui.components.BiometricEnrollmentUiState
import com.example.ui.components.BiometricVerificationUiState
import com.example.ui.components.PinSetupUiState
import com.example.voice.CallAnnouncementTiming
import com.example.voice.ContinuousConversationPolicy
import com.example.voice.VoiceAnnouncementFormatter
import com.example.voice.VoiceEngineManager
import com.example.voice.VoiceEngineState
import com.example.voice.VoiceSynthesisConfig
import com.example.voice.WakeWordEvent
import com.example.voice.WakeWordMatchResult
import com.example.voice.WakeWordMatcher
import com.example.voice.WakeWordOfflineMode
import com.example.voice.WakeWordServiceCoordinator
import com.example.voice.WakeWordServiceState
import com.example.BuildConfig
import com.example.R
import com.example.update.PlayInAppUpdateChecker
import com.example.update.PlayUpdateProbeResult
import com.example.update.UpdateCheckScheduler
import com.example.update.UpdateEvaluationPolicy
import com.example.update.UpdateNotificationManager
import com.example.update.UpdateNotificationType
import com.example.update.UpdateReleaseItem
import com.example.update.UpdateRepository
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.install.model.AppUpdateType
import android.net.Uri
import android.widget.Toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "ArushiViewModel"

enum class CorePhase {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
}

data class UpdateUiSnapshot(
    val announcements: List<UpdateReleaseItem> = emptyList(),
    val activeVersionUpdate: UpdateReleaseItem? = null,
    val activeSecurityBanner: UpdateReleaseItem? = null,
    val activeNewFeatureBanner: UpdateReleaseItem? = null,
    val isCheckingUpdates: Boolean = false,
    val updateStatusMessage: String? = null,
    val adminActionMessage: String? = null,
    val playUpdateAvailableInfo: AppUpdateInfo? = null,
    val playUpdatePreferredType: Int = AppUpdateType.FLEXIBLE,
    val playInProgressInfo: AppUpdateInfo? = null,
    val isPlayUpdateDownloaded: Boolean = false,
    val isPlayAutoCheckAvailable: Boolean = false,
    val hasRemoteFeedConfigured: Boolean = false,
)

private data class UpdateTransientState(
    val isChecking: Boolean = false,
    val statusMessage: String? = null,
    val adminActionMessage: String? = null,
    val playProbe: PlayUpdateProbeResult = PlayUpdateProbeResult.UpToDate,
)

data class ArushiHudUiState(
    val corePhase: CorePhase = CorePhase.IDLE,
    val voiceState: VoiceEngineState = VoiceEngineState(),
    val wakeWordState: WakeWordServiceState = WakeWordServiceState(),
    val preferences: VoicePreferences = VoicePreferences(),
    val telemetry: DeviceTelemetry,
    val messages: List<ChatMessageEntity> = emptyList(),
    val filteredMessages: List<ChatMessageEntity> = emptyList(),
    val historyCriteria: HistorySearchCriteria = HistorySearchCriteria(),
    val notes: List<MemoryNoteEntity> = emptyList(),
    val shortcuts: List<QuickShortcutEntity> = emptyList(),
    val routines: List<VoiceRoutineEntity> = emptyList(),
    val reminders: List<DailyReminderEntity> = emptyList(),
    val routineExecutionProgress: RoutineExecutionProgress? = null,
    val streamingReplyText: String? = null,
    val aiErrorMessage: String? = null,
    val isProcessing: Boolean = false,
    val biometricProfile: VoiceBiometricProfile = VoiceBiometricProfile(),
    val isBiometricSessionUnlocked: Boolean = false,
    val biometricUnlockRemainingLabel: String? = null,
    val enrollUiState: BiometricEnrollmentUiState = BiometricEnrollmentUiState(),
    val verifyUiState: BiometricVerificationUiState = BiometricVerificationUiState(),
    val pinSetupUiState: PinSetupUiState = PinSetupUiState(),
    val unauthorizedStrikes: Int = 0,
    val isScreenLockdownActive: Boolean = false,
    val lockdownMessage: String? = null,
    val isDeviceAdminActive: Boolean = false,
    val isMicMuted: Boolean = false,
    val updateSnapshot: UpdateUiSnapshot = UpdateUiSnapshot(),
)

data class CreativeStudioUiState(
    val selectedKind: EntertainmentKind = EntertainmentKind.SHAYARI,
    val selectedCategory: CreativeCategory = CreativeCategory.SHAYARI_LOVE,
    val contentLanguage: AppLanguage = AppLanguage.HINDI,
    val customTopic: String = "",
    val activeEntry: CreativeEntry? = CreativeEntertainmentCatalog.pickNextEntry(
        kind = EntertainmentKind.SHAYARI,
        category = CreativeCategory.SHAYARI_LOVE,
        language = AppLanguage.HINDI,
        currentEntryId = null,
    ),
    val streamingText: String? = null,
    val isGenerating: Boolean = false,
    val statusNotice: String? = null,
    val autoSpeakGenerated: Boolean = false,
)

private data class OwnerGuardSnapshot(
    val unauthorizedStrikes: Int = 0,
    val isScreenLockdownActive: Boolean = false,
    val lockdownMessage: String? = null,
    val isDeviceAdminActive: Boolean = false,
    val pinSetupUiState: PinSetupUiState = PinSetupUiState(),
)

private sealed interface PendingProtectedAction {
    data class VoiceOrTextCommand(val rawText: String, val isVoiceInput: Boolean) : PendingProtectedAction
    data class ExecuteRoutine(val routineId: Long, val isVoiceInput: Boolean) : PendingProtectedAction
    data object ToggleFlashlightQuick : PendingProtectedAction
    data object ClearHistory : PendingProtectedAction
    data object DisableBiometricLock : PendingProtectedAction
    data object DisableOwnerOnlyMode : PendingProtectedAction
    data object OpenPinSetup : PendingProtectedAction
    data object ClearFallbackPin : PendingProtectedAction
    data object DeleteVoiceprint : PendingProtectedAction
    data class UpdateMatchThreshold(val threshold: Float) : PendingProtectedAction
    data class UpdateSensitivity(val sensitivity: BiometricSensitivity) : PendingProtectedAction
    data class UpdateUnlockTimeout(val timeout: SecurityTimeoutOption) : PendingProtectedAction
    data class UpdateStrangerWarningLimit(val limit: Int) : PendingProtectedAction
    data class UpdateAllowPinOnVoiceFail(val allowed: Boolean) : PendingProtectedAction
    data class UpdateAllowPinWhenOffline(val allowed: Boolean) : PendingProtectedAction
    data object ResetUnauthorizedStrikes : PendingProtectedAction
    data class VerifiedExternalUpdate(val targetUrl: String) : PendingProtectedAction
    data object TestOnly : PendingProtectedAction
}

class ArushiViewModel(application: Application) : AndroidViewModel(application) {
    private val database = ArushiDatabase.getInstance(application)
    private val localRepository = ArushiLocalRepository(
        chatMessageDao = database.chatMessageDao(),
        memoryNoteDao = database.memoryNoteDao(),
        quickShortcutDao = database.quickShortcutDao(),
        voiceRoutineDao = database.voiceRoutineDao(),
        dailyReminderDao = database.dailyReminderDao(),
    )
    private val preferencesRepository = VoicePreferencesRepository(application)
    private val biometricRepository = VoiceBiometricRepository(application)
    private val voiceAudioRecorder = VoiceAudioRecorder()
    private val deviceLockController = DeviceLockController(application)
    private val aiRepository: ArushiAiRepository = FirebaseArushiAiRepository()
    private val commandEngine = DeviceCommandEngine(application, localRepository)
    private val updateRepository = UpdateRepository(
        appContext = application,
        dao = database.updateAnnouncementDao(),
        prefsRepo = preferencesRepository,
    )

    private val isCheckingUpdatesFlow = MutableStateFlow(false)
    private val updateStatusMessageFlow = MutableStateFlow<String?>(null)
    private val adminActionMessageFlow = MutableStateFlow<String?>(null)
    private val playProbeResultFlow = MutableStateFlow<PlayUpdateProbeResult>(PlayUpdateProbeResult.UpToDate)
    private val updateTransientFlow: Flow<UpdateTransientState> = combine(
        isCheckingUpdatesFlow,
        updateStatusMessageFlow,
        adminActionMessageFlow,
        playProbeResultFlow,
        ::UpdateTransientState,
    )

    private val voiceEngine = VoiceEngineManager(application) { spokenText ->
        submitCommand(spokenText, isVoiceInput = true)
    }

    private val isProcessing = MutableStateFlow(false)
    private val telemetryFlow = MutableStateFlow(commandEngine.readTelemetry())
    private val streamingReplyText = MutableStateFlow<String?>(null)
    private val aiErrorMessage = MutableStateFlow<String?>(null)
    private val routineExecutionProgressFlow = MutableStateFlow<RoutineExecutionProgress?>(null)
    @Volatile
    private var routineCancelRequested: Boolean = false
    private val isInForegroundFlow = MutableStateFlow(true)
    private val hasMicPermissionFlow = MutableStateFlow(false)
    private val historyCriteriaFlow = MutableStateFlow(HistorySearchCriteria())

    private val unlockedUntilMsFlow = MutableStateFlow(0L)
    private val biometricTickerNowMsFlow = MutableStateFlow(System.currentTimeMillis())
    private val enrollUiStateFlow = MutableStateFlow(BiometricEnrollmentUiState())
    private val verifyUiStateFlow = MutableStateFlow(BiometricVerificationUiState())
    private val unauthorizedStrikeCountFlow = MutableStateFlow(0)
    private val isScreenLockdownActiveFlow = MutableStateFlow(false)
    private val lockdownBannerMessageFlow = MutableStateFlow<String?>(null)
    private val isDeviceAdminActiveFlow = MutableStateFlow(deviceLockController.isDeviceAdminActive())
    private val pinSetupUiStateFlow = MutableStateFlow(PinSetupUiState())
    private val ownerGuardSnapshotFlow: Flow<OwnerGuardSnapshot> = combine(
        unauthorizedStrikeCountFlow,
        isScreenLockdownActiveFlow,
        lockdownBannerMessageFlow,
        isDeviceAdminActiveFlow,
        pinSetupUiStateFlow,
        ::OwnerGuardSnapshot,
    )
    private val enrolledSamplesBuffer = mutableListOf<VoicePrintVector>()
    private var pendingProtectedAction: PendingProtectedAction? = null
    private var pendingCommandAfterContactsGrant: Pair<String, Boolean>? = null
    private val _contactsPermissionRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
    val contactsPermissionRequests: SharedFlow<Unit> = _contactsPermissionRequests.asSharedFlow()
    private val _creativeUiState = MutableStateFlow(CreativeStudioUiState())
    val creativeUiState: StateFlow<CreativeStudioUiState> = _creativeUiState
    private var creativeGenerationJob: Job? = null
    private var biometricJob: Job? = null
    private var unlockCountdownJob: Job? = null

    @Volatile
    private var latestSpeechRate: Float = VoiceSynthesisConfig.DEFAULT_SPEECH_RATE

    @Volatile
    private var latestVoicePitch: Float = VoiceSynthesisConfig.DEFAULT_VOICE_PITCH

    @Volatile
    private var latestVoiceVolume: Float = VoiceSynthesisConfig.DEFAULT_VOICE_VOLUME

    @OptIn(ExperimentalCoroutinesApi::class)
    private val filteredHistoryFlow: Flow<List<ChatMessageEntity>> = historyCriteriaFlow
        .flatMapLatest { criteria -> localRepository.queryHistory(criteria) }

    private val updateSnapshotFlow: Flow<UpdateUiSnapshot> = combine(
        updateRepository.announcements,
        preferencesRepository.preferences,
        updateTransientFlow,
    ) { announcements, prefs, transient ->
        val evaluation = UpdateEvaluationPolicy.evaluate(
            releases = announcements,
            installedVersionCode = BuildConfig.VERSION_CODE,
            prefs = prefs,
        )
        val effectiveFeed = UpdateEvaluationPolicy.resolveEffectiveFeedUrl(
            savedFeedUrl = prefs.updateFeedUrl,
            buildDefaultFeedUrl = BuildConfig.DEFAULT_UPDATE_FEED_URL,
        )
        val playAvailable = transient.playProbe as? PlayUpdateProbeResult.UpdateAvailable
        val playInProgress = transient.playProbe as? PlayUpdateProbeResult.UpdateInProgress
        val preferredPlayType = when {
            playAvailable != null && playAvailable.updatePriority >= 4 && playAvailable.isImmediateAllowed ->
                AppUpdateType.IMMEDIATE
            playAvailable != null && playAvailable.isFlexibleAllowed -> AppUpdateType.FLEXIBLE
            else -> AppUpdateType.IMMEDIATE
        }
        UpdateUiSnapshot(
            announcements = announcements,
            activeVersionUpdate = evaluation.activeVersionUpdate,
            activeSecurityBanner = evaluation.activeSecurityBanner,
            activeNewFeatureBanner = evaluation.activeNewFeatureBanner,
            isCheckingUpdates = transient.isChecking,
            updateStatusMessage = transient.statusMessage,
            adminActionMessage = transient.adminActionMessage,
            playUpdateAvailableInfo = playAvailable?.appUpdateInfo,
            playUpdatePreferredType = preferredPlayType,
            playInProgressInfo = playInProgress?.appUpdateInfo,
            isPlayUpdateDownloaded = transient.playProbe is PlayUpdateProbeResult.UpdateDownloadedReadyToInstall,
            isPlayAutoCheckAvailable = transient.playProbe !is PlayUpdateProbeResult.Unavailable,
            hasRemoteFeedConfigured = effectiveFeed.isNotEmpty(),
        )
    }

    init {
        WakeWordServiceCoordinator.setUiObserverActive(true)
        UpdateNotificationManager.ensureChannels(application)
        viewModelScope.launch {
            val initialPrefs = preferencesRepository.preferences.first()
            val initialLang = initialPrefs.appLanguage
            _creativeUiState.update { current ->
                current.copy(
                    contentLanguage = initialLang,
                    activeEntry = CreativeEntertainmentCatalog.pickNextEntry(
                        kind = current.selectedKind,
                        category = current.selectedCategory,
                        language = initialLang,
                        currentEntryId = null,
                    ),
                )
            }
            localRepository.ensureDefaultShortcutsSeeded(initialLang)
            val appFlags = getApplication<Application>().getSharedPreferences("arushi_app_flags", Context.MODE_PRIVATE)
            if (!appFlags.getBoolean("ai_app_shortcuts_v1_seeded", false)) {
                localRepository.ensureAiAppShortcutsSeeded()
                appFlags.edit().putBoolean("ai_app_shortcuts_v1_seeded", true).apply()
            }
            localRepository.ensureDefaultRoutinesSeeded(initialLang)
            localRepository.ensureDefaultRemindersSeeded(initialLang)
            localRepository.getAllRemindersOnce().forEach { reminder ->
                if (reminder.isReminderEnabled) {
                    DailyReminderScheduler.schedule(getApplication(), reminder)
                }
            }
            WakeWordServiceCoordinator.probeOfflineSpeechSupport(
                getApplication(),
                initialLang.recognitionTag,
            )
            UpdateCheckScheduler.schedulePeriodicChecks(
                getApplication(),
                initialPrefs.updateCheckIntervalHours,
            )
            runCatching {
                val summary = updateRepository.checkForUpdates()
                playProbeResultFlow.value = summary.playProbeResult
            }
        }
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                latestSpeechRate = prefs.speechRate
                latestVoicePitch = prefs.voicePitch
                latestVoiceVolume = prefs.voiceVolume
                voiceEngine.setAppLanguage(prefs.appLanguage)
                voiceEngine.setHandsFreeMode(prefs.handsFreeMode)
                voiceEngine.setBeepSoundEnabled(prefs.effectiveBeepSoundEnabled)
                voiceEngine.setContinuousConversationMode(prefs.effectiveContinuousConversation)
                voiceEngine.setPreferFemaleVoice(prefs.effectivePreferFemaleVoice)
                voiceEngine.setPreferredVoice(
                    if (prefs.isNewFemaleAssistant) null else prefs.preferredVoiceName
                )
                voiceEngine.setSynthesisParams(prefs.speechRate, prefs.voicePitch, prefs.voiceVolume)
                com.example.voice.WakeWordKeepAliveStore.saveConfig(
                    context = getApplication(),
                    enabled = prefs.wakeWordEnabled,
                    wakePhrase = prefs.wakeWordPhrase,
                    languageTag = prefs.appLanguage.recognitionTag,
                    offlineMode = prefs.wakeWordOfflineMode,
                    autoSpeak = prefs.effectiveAutoSpeak,
                    incomingCallAnnouncementEnabled = prefs.incomingCallAnnouncementEnabled,
                    callAnnouncementTiming = prefs.callAnnouncementTiming,
                    appLaunchAnnouncementEnabled = prefs.appLaunchAnnouncementEnabled,
                    preferFemaleVoice = prefs.effectivePreferFemaleVoice,
                    voiceVolume = prefs.voiceVolume,
                    speechRate = prefs.speechRate,
                    voicePitch = prefs.voicePitch,
                    preferredVoiceName = if (prefs.isNewFemaleAssistant) null else prefs.preferredVoiceName,
                    clearPreferredVoiceName = prefs.isNewFemaleAssistant || prefs.preferredVoiceName == null,
                    continuousConversationMode = prefs.effectiveContinuousConversation,
                    beepSoundEnabled = prefs.effectiveBeepSoundEnabled,
                    shayariModeEnabled = prefs.shayariModeEnabled,
                    storyModeEnabled = prefs.storyModeEnabled,
                    jokeModeEnabled = prefs.jokeModeEnabled,
                    voiceAssistantMode = prefs.voiceAssistantMode,
                )
                WakeWordServiceCoordinator.updateWakeConfig(
                    context = getApplication(),
                    wakePhrase = prefs.wakeWordPhrase,
                    languageTag = prefs.appLanguage.recognitionTag,
                    offlineMode = prefs.wakeWordOfflineMode,
                )
                com.example.widget.ArushiWidgetUpdater.requestUpdate(getApplication())
            }
        }

        viewModelScope.launch {
            combine(
                preferencesRepository.preferences,
                voiceEngine.state,
                isProcessing,
                isInForegroundFlow,
                hasMicPermissionFlow,
                enrollUiStateFlow,
                verifyUiStateFlow,
                WakeWordServiceCoordinator.serviceState.map { it.isMutedByUser }.distinctUntilChanged(),
            ) { values ->
                val prefs = values[0] as VoicePreferences
                val voice = values[1] as VoiceEngineState
                val processing = values[2] as Boolean
                val inForeground = values[3] as Boolean
                val hasMic = values[4] as Boolean
                val enrollState = values[5] as BiometricEnrollmentUiState
                val verifyState = values[6] as BiometricVerificationUiState
                val isMuted = values[7] as Boolean
                val isBiometricMicBusy = enrollState.isCapturing ||
                    verifyState.stage == BiometricCaptureStage.CAPTURING

                val app = getApplication<Application>()
                val serviceRunning = WakeWordServiceCoordinator.serviceState.value.isServiceRunning
                if (prefs.wakeWordEnabled && hasMic) {
                    if (!serviceRunning) {
                        if (inForeground) {
                            WakeWordServiceCoordinator.start(
                                context = app,
                                wakePhrase = prefs.wakeWordPhrase,
                                languageTag = prefs.appLanguage.recognitionTag,
                                offlineMode = prefs.wakeWordOfflineMode,
                            )
                        }
                    } else if (isMuted) {
                        WakeWordServiceCoordinator.setMuted(app, true)
                    } else if (!inForeground) {
                        if (isBiometricMicBusy) {
                            WakeWordServiceCoordinator.pauseForAppCapture(app)
                        } else {
                            WakeWordServiceCoordinator.resumeAfterAppCapture(app)
                        }
                    } else if (voice.isListening || voice.isSpeaking || processing || isBiometricMicBusy ||
                        voice.isFollowUpPending || voice.isFollowUpWindowActive
                    ) {
                        WakeWordServiceCoordinator.pauseForAppCapture(app)
                    } else {
                        WakeWordServiceCoordinator.resumeAfterAppCapture(app)
                    }
                } else if (serviceRunning) {
                    WakeWordServiceCoordinator.stop(app)
                }
            }.collect { }
        }

        viewModelScope.launch {
            WakeWordServiceCoordinator.events.collect { event ->
                val app = getApplication<Application>()
                when (event) {
                    is WakeWordEvent.WakeOnly -> {
                        val prefs = preferencesRepository.preferences.first()
                        if (isInForegroundFlow.value) {
                            if (prefs.effectiveAutoSpeak) {
                                val greeting = VoiceAnnouncementFormatter.formatConversationWakeGreeting(
                                    prefs.appLanguage,
                                )
                                voiceEngine.speakWakePromptAndListen(
                                    promptText = greeting,
                                    rate = prefs.speechRate,
                                    pitch = prefs.voicePitch,
                                    volume = prefs.voiceVolume,
                                    openConversationSession = true,
                                )
                            } else {
                                voiceEngine.startListening(openConversationSession = true)
                            }
                        } else {
                            if (prefs.effectiveAutoSpeak) {
                                val wakeReply = VoiceAnnouncementFormatter.formatConversationWakeGreeting(
                                    prefs.appLanguage,
                                )
                                voiceEngine.speak(
                                    rawText = wakeReply,
                                    rate = prefs.speechRate,
                                    pitch = prefs.voicePitch,
                                )
                            } else {
                                WakeWordServiceCoordinator.resumeAfterAppCapture(app)
                            }
                        }
                    }

                    is WakeWordEvent.WakeWithCommand -> {
                        submitCommand(event.command, isVoiceInput = true)
                    }

                    WakeWordEvent.StoppedFromNotification -> {
                        preferencesRepository.setWakeWordEnabled(false)
                    }
                }
            }
        }
    }

    val uiState: StateFlow<ArushiHudUiState> = combine(
        voiceEngine.state,
        WakeWordServiceCoordinator.serviceState,
        preferencesRepository.preferences,
        telemetryFlow,
        localRepository.messages,
        filteredHistoryFlow,
        historyCriteriaFlow,
        localRepository.notes,
        localRepository.shortcuts,
        localRepository.routines,
        routineExecutionProgressFlow,
        isProcessing,
        streamingReplyText,
        aiErrorMessage,
        biometricRepository.profile,
        unlockedUntilMsFlow,
        biometricTickerNowMsFlow,
        enrollUiStateFlow,
        verifyUiStateFlow,
        ownerGuardSnapshotFlow,
        updateSnapshotFlow,
        localRepository.reminders,
    ) { values ->
        val voice = values[0] as VoiceEngineState
        val wakeWord = values[1] as WakeWordServiceState
        val prefs = values[2] as VoicePreferences
        val telemetry = values[3] as DeviceTelemetry
        @Suppress("UNCHECKED_CAST")
        val messages = values[4] as List<ChatMessageEntity>
        @Suppress("UNCHECKED_CAST")
        val filteredMessages = values[5] as List<ChatMessageEntity>
        val criteria = values[6] as HistorySearchCriteria
        @Suppress("UNCHECKED_CAST")
        val notes = values[7] as List<MemoryNoteEntity>
        @Suppress("UNCHECKED_CAST")
        val shortcuts = values[8] as List<QuickShortcutEntity>
        @Suppress("UNCHECKED_CAST")
        val routines = values[9] as List<VoiceRoutineEntity>
        val routineProgress = values[10] as RoutineExecutionProgress?
        val processing = values[11] as Boolean
        val streaming = values[12] as String?
        val aiError = values[13] as String?
        val biometricProfile = values[14] as VoiceBiometricProfile
        val unlockedUntilMs = values[15] as Long
        val nowMs = values[16] as Long
        val enrollUi = values[17] as BiometricEnrollmentUiState
        val verifyUi = values[18] as BiometricVerificationUiState
        val guardSnapshot = values[19] as OwnerGuardSnapshot
        val updateSnapshot = values[20] as UpdateUiSnapshot
        @Suppress("UNCHECKED_CAST")
        val reminders = values[21] as List<DailyReminderEntity>

        val isSessionUnlocked = biometricProfile.isSecurityArmed && unlockedUntilMs > nowMs
        val remainingLabel = if (isSessionUnlocked && unlockedUntilMs < Long.MAX_VALUE / 2L) {
            val remainingSec = ((unlockedUntilMs - nowMs) / 1000L).coerceAtLeast(1L)
            val mins = remainingSec / 60L
            val secs = remainingSec % 60L
            "%d:%02d".format(mins, secs)
        } else {
            null
        }

        val phase = when {
            voice.isListening -> CorePhase.LISTENING
            processing -> CorePhase.THINKING
            voice.isSpeaking -> CorePhase.SPEAKING
            else -> CorePhase.IDLE
        }

        ArushiHudUiState(
            corePhase = phase,
            voiceState = voice,
            wakeWordState = wakeWord,
            preferences = prefs,
            telemetry = telemetry,
            messages = messages,
            filteredMessages = filteredMessages,
            historyCriteria = criteria,
            notes = notes,
            shortcuts = shortcuts,
            routines = routines,
            reminders = reminders,
            routineExecutionProgress = routineProgress,
            streamingReplyText = streaming,
            aiErrorMessage = aiError,
            isProcessing = processing,
            biometricProfile = biometricProfile,
            isBiometricSessionUnlocked = isSessionUnlocked,
            biometricUnlockRemainingLabel = remainingLabel,
            enrollUiState = enrollUi,
            verifyUiState = verifyUi,
            pinSetupUiState = guardSnapshot.pinSetupUiState,
            unauthorizedStrikes = guardSnapshot.unauthorizedStrikes,
            isScreenLockdownActive = guardSnapshot.isScreenLockdownActive,
            lockdownMessage = guardSnapshot.lockdownMessage,
            isDeviceAdminActive = guardSnapshot.isDeviceAdminActive,
            isMicMuted = wakeWord.isMutedByUser,
            updateSnapshot = updateSnapshot,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ArushiHudUiState(
            telemetry = commandEngine.readTelemetry(),
        ),
    )

    fun updateVoiceEnvironment(inForeground: Boolean, hasMicPermission: Boolean) {
        WakeWordServiceCoordinator.setUiObserverActive(inForeground)
        isInForegroundFlow.value = inForeground
        hasMicPermissionFlow.value = hasMicPermission
        voiceEngine.updateEnvironment(inForeground, hasMicPermission)
        val app = getApplication<Application>()
        if (inForeground) {
            refreshTelemetry()
            refreshDeviceAdminStatus()
        } else {
            val snapshot = uiState.value
            if (snapshot.preferences.wakeWordEnabled && hasMicPermission && !snapshot.isMicMuted) {
                if (WakeWordServiceCoordinator.serviceState.value.isServiceRunning) {
                    WakeWordServiceCoordinator.resumeAfterAppCapture(app)
                } else {
                    WakeWordServiceCoordinator.start(
                        context = app,
                        wakePhrase = snapshot.preferences.wakeWordPhrase,
                        languageTag = snapshot.preferences.appLanguage.recognitionTag,
                        offlineMode = snapshot.preferences.wakeWordOfflineMode,
                    )
                }
            }
        }
    }

    fun refreshDeviceAdminStatus() {
        isDeviceAdminActiveFlow.value = deviceLockController.isDeviceAdminActive()
    }

    fun buildEnableDeviceAdminIntent(): Intent {
        val explanation = getApplication<Application>().getString(R.string.bio_admin_receiver_desc)
        return deviceLockController.buildActivateAdminIntent(explanation)
    }

    fun onCoreTapped(hasMicPermission: Boolean, requestMicPermission: () -> Unit) {
        val current = uiState.value
        val app = getApplication<Application>()
        if (current.isMicMuted) {
            WakeWordServiceCoordinator.setMuted(app, false)
        }
        when (current.corePhase) {
            CorePhase.SPEAKING -> voiceEngine.stopSpeaking()
            CorePhase.LISTENING -> voiceEngine.stopListening()
            CorePhase.THINKING -> Unit
            CorePhase.IDLE -> {
                if (!hasMicPermission) {
                    requestMicPermission()
                } else {
                    voiceEngine.startListening()
                }
            }
        }
    }

    fun toggleMuteListening(
        hasMicPermission: Boolean,
        requestWakeWordPermissions: () -> Unit,
    ) {
        val app = getApplication<Application>()
        val nextMuted = !uiState.value.isMicMuted
        if (!nextMuted && !hasMicPermission) {
            requestWakeWordPermissions()
            return
        }
        WakeWordServiceCoordinator.setMuted(app, nextMuted)
        if (nextMuted) {
            voiceEngine.stopListening()
            voiceEngine.stopSpeaking()
        } else if (uiState.value.preferences.handsFreeMode && isInForegroundFlow.value) {
            voiceEngine.startListening()
        }
    }

    fun endOrStartVoiceSession(
        hasMicPermission: Boolean,
        requestWakeWordPermissions: () -> Unit,
    ) {
        val snapshot = uiState.value
        val app = getApplication<Application>()
        val isSessionActive = snapshot.corePhase != CorePhase.IDLE ||
            snapshot.preferences.wakeWordEnabled ||
            snapshot.wakeWordState.isServiceRunning ||
            snapshot.preferences.handsFreeMode
        viewModelScope.launch {
            if (isSessionActive) {
                voiceEngine.endConversationSession()
                voiceEngine.stopListening()
                voiceEngine.stopSpeaking()
                WakeWordServiceCoordinator.setMuted(app, false)
                preferencesRepository.setHandsFreeMode(false)
                preferencesRepository.setWakeWordEnabled(false)
                com.example.voice.WakeWordKeepAliveStore.saveConfig(context = app, enabled = false)
                WakeWordServiceCoordinator.stop(app)
            } else {
                if (!hasMicPermission) {
                    requestWakeWordPermissions()
                    return@launch
                }
                WakeWordServiceCoordinator.setMuted(app, false)
                preferencesRepository.setWakeWordEnabled(true)
                com.example.voice.WakeWordKeepAliveStore.saveConfig(context = app, enabled = true)
                WakeWordServiceCoordinator.start(
                    context = app,
                    wakePhrase = snapshot.preferences.wakeWordPhrase,
                    languageTag = snapshot.preferences.appLanguage.recognitionTag,
                    offlineMode = snapshot.preferences.wakeWordOfflineMode,
                )
                voiceEngine.startListening()
            }
        }
    }

    fun ensureBackgroundArmedBeforeMinimize(
        hasMicPermission: Boolean,
        requestWakeWordPermissions: () -> Unit,
        onReadyToMinimize: () -> Unit,
    ) {
        if (!hasMicPermission) {
            requestWakeWordPermissions()
            return
        }
        val snapshot = uiState.value
        val app = getApplication<Application>()
        viewModelScope.launch {
            WakeWordServiceCoordinator.setMuted(app, false)
            if (!snapshot.preferences.wakeWordEnabled) {
                preferencesRepository.setWakeWordEnabled(true)
                com.example.voice.WakeWordKeepAliveStore.saveConfig(context = app, enabled = true)
            }
            voiceEngine.stopListening()
            WakeWordServiceCoordinator.setUiObserverActive(false)
            if (WakeWordServiceCoordinator.serviceState.value.isServiceRunning) {
                WakeWordServiceCoordinator.resumeAfterAppCapture(app)
            } else {
                WakeWordServiceCoordinator.start(
                    context = app,
                    wakePhrase = snapshot.preferences.wakeWordPhrase,
                    languageTag = snapshot.preferences.appLanguage.recognitionTag,
                    offlineMode = snapshot.preferences.wakeWordOfflineMode,
                )
            }
            onReadyToMinimize()
        }
    }

    fun toggleHandsFreeMode(hasMicPermission: Boolean, requestMicPermission: () -> Unit) {
        viewModelScope.launch {
            val next = !uiState.value.preferences.handsFreeMode
            preferencesRepository.setHandsFreeMode(next)
            voiceEngine.setHandsFreeMode(next)
            if (next) {
                if (!hasMicPermission) {
                    requestMicPermission()
                } else if (uiState.value.corePhase == CorePhase.IDLE) {
                    voiceEngine.startListening()
                }
            }
        }
    }

    fun setHandsFreeMode(enabled: Boolean, hasMicPermission: Boolean, requestMicPermission: () -> Unit) {
        viewModelScope.launch {
            preferencesRepository.setHandsFreeMode(enabled)
            voiceEngine.setHandsFreeMode(enabled)
            if (enabled) {
                if (!hasMicPermission) {
                    requestMicPermission()
                } else if (uiState.value.corePhase == CorePhase.IDLE) {
                    voiceEngine.startListening()
                }
            }
        }
    }

    fun toggleContinuousConversationMode() {
        setContinuousConversationMode(!uiState.value.preferences.continuousConversationMode)
    }

    fun setContinuousConversationMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setContinuousConversationMode(enabled)
            voiceEngine.setContinuousConversationMode(enabled)
        }
    }

    fun endFollowUpConversation() {
        voiceEngine.endConversationSession()
    }

    fun toggleWakeWordMode(hasMicPermission: Boolean, requestWakeWordPermissions: () -> Unit) {
        setWakeWordEnabled(
            enabled = !uiState.value.preferences.wakeWordEnabled,
            hasMicPermission = hasMicPermission,
            requestWakeWordPermissions = requestWakeWordPermissions,
        )
    }

    fun setWakeWordEnabled(
        enabled: Boolean,
        hasMicPermission: Boolean,
        requestWakeWordPermissions: () -> Unit,
    ) {
        viewModelScope.launch {
            if (enabled && !hasMicPermission) {
                requestWakeWordPermissions()
                return@launch
            }
            preferencesRepository.setWakeWordEnabled(enabled)
            val app = getApplication<Application>()
            com.example.voice.WakeWordKeepAliveStore.saveConfig(context = app, enabled = enabled)
            if (enabled) {
                WakeWordServiceCoordinator.start(
                    context = app,
                    wakePhrase = uiState.value.preferences.wakeWordPhrase,
                    languageTag = uiState.value.preferences.appLanguage.recognitionTag,
                    offlineMode = uiState.value.preferences.wakeWordOfflineMode,
                )
            } else {
                WakeWordServiceCoordinator.stop(app)
            }
        }
    }

    fun setWakeWordPhrase(phrase: String) {
        val clean = com.example.voice.WakeWordMatcher.sanitizePhrase(phrase)
        if (clean.isBlank()) return
        viewModelScope.launch {
            preferencesRepository.setWakeWordPhrase(clean)
            WakeWordServiceCoordinator.updateWakeConfig(
                context = getApplication(),
                wakePhrase = clean,
                languageTag = uiState.value.preferences.appLanguage.recognitionTag,
                offlineMode = uiState.value.preferences.wakeWordOfflineMode,
            )
        }
    }

    fun setWakeWordOfflineMode(mode: WakeWordOfflineMode) {
        viewModelScope.launch {
            preferencesRepository.setWakeWordOfflineMode(mode)
            val prefs = uiState.value.preferences
            WakeWordServiceCoordinator.updateWakeConfig(
                context = getApplication(),
                wakePhrase = prefs.wakeWordPhrase,
                languageTag = prefs.appLanguage.recognitionTag,
                offlineMode = mode,
            )
        }
    }

    fun refreshOfflineWakeSupport() {
        WakeWordServiceCoordinator.probeOfflineSpeechSupport(
            getApplication(),
            uiState.value.preferences.appLanguage.recognitionTag,
        )
    }

    fun downloadOfflineWakeModel() {
        WakeWordServiceCoordinator.triggerOfflineModelDownload(
            getApplication(),
            uiState.value.preferences.appLanguage.recognitionTag,
        )
    }

    fun startListeningIfPermitted() {
        voiceEngine.startListening()
    }

    fun activateVoiceFromWidget(hasMicPermission: Boolean, requestMicPermission: () -> Unit) {
        if (!hasMicPermission) {
            requestMicPermission()
            return
        }
        val current = uiState.value
        if (current.corePhase == CorePhase.SPEAKING) {
            voiceEngine.stopSpeaking()
        }
        if (current.corePhase != CorePhase.LISTENING && current.corePhase != CorePhase.THINKING) {
            voiceEngine.startListening()
        }
    }

    fun dismissVoiceError() {
        voiceEngine.clearError()
        aiErrorMessage.value = null
    }

    fun onContactsPermissionResult(granted: Boolean) {
        val pending = pendingCommandAfterContactsGrant
        pendingCommandAfterContactsGrant = null
        if (granted && pending != null) {
            submitCommandInternal(
                rawText = pending.first,
                isVoiceInput = pending.second,
                bypassBiometricGate = true,
                skipUserLog = true,
            )
        }
    }

    fun submitCommand(rawText: String, isVoiceInput: Boolean = false) {
        submitCommandInternal(
            rawText = rawText,
            isVoiceInput = isVoiceInput,
            bypassBiometricGate = false,
            skipUserLog = false,
        )
    }

    private fun submitCommandInternal(
        rawText: String,
        isVoiceInput: Boolean,
        bypassBiometricGate: Boolean,
        skipUserLog: Boolean,
    ) {
        val rawCleaned = rawText.trim()
        if (rawCleaned.isBlank() || isProcessing.value) return

        voiceEngine.clearError()
        aiErrorMessage.value = null
        streamingReplyText.value = null

        isProcessing.value = true
        viewModelScope.launch {
            val commandStartedAtMs = System.currentTimeMillis()
            try {
                val recentHistorySnapshot = localRepository.messages.first()
                val prefs = preferencesRepository.preferences.first()
                val profile = biometricRepository.profile.first()

                val cleaned = if (isVoiceInput && !skipUserLog) {
                    when (
                        val wakeMatch = WakeWordMatcher.extractForegroundVoiceCommand(
                            transcript = rawCleaned,
                            configuredWakeWord = prefs.wakeWordPhrase,
                        )
                    ) {
                        is WakeWordMatchResult.WakeOnly -> {
                            if (prefs.effectiveAutoSpeak) {
                                val greeting = VoiceAnnouncementFormatter.formatConversationWakeGreeting(
                                    prefs.appLanguage,
                                )
                                voiceEngine.speakWakePromptAndListen(
                                    promptText = greeting,
                                    rate = prefs.speechRate,
                                    pitch = prefs.voicePitch,
                                    volume = prefs.voiceVolume,
                                    openConversationSession = true,
                                )
                            } else {
                                voiceEngine.startListening(openConversationSession = true)
                            }
                            return@launch
                        }

                        is WakeWordMatchResult.WakeWithCommand -> wakeMatch.command
                        WakeWordMatchResult.NoMatch -> rawCleaned
                    }
                } else {
                    rawCleaned
                }

                if (!skipUserLog) {
                    localRepository.logMessage(
                        role = MessageRole.USER,
                        text = cleaned,
                        source = ResponseSource.USER_INPUT,
                        actionTag = if (isVoiceInput) "VOICE" else "TEXT",
                    )
                }

                val endConversationRequested = isVoiceInput && (
                    ContinuousConversationPolicy.isExplicitEndConversationPhrase(cleaned) ||
                        (prefs.effectiveContinuousConversation &&
                            ContinuousConversationPolicy.isConversationEndPhrase(cleaned))
                    )
                if (endConversationRequested) {
                    voiceEngine.endConversationSession()
                    val closingReply = ContinuousConversationPolicy.closingReplyFor(prefs.appLanguage)
                    val elapsedMs = (System.currentTimeMillis() - commandStartedAtMs).coerceAtLeast(1L)
                    localRepository.logMessage(
                        role = MessageRole.ARUSHI,
                        text = closingReply,
                        source = ResponseSource.DEVICE_ACTION,
                        actionTag = "FOLLOW-UP END",
                        responseTimeMs = elapsedMs,
                    )
                    if (prefs.effectiveAutoSpeak) {
                        voiceEngine.speak(closingReply, prefs.speechRate, prefs.voicePitch)
                    } else if (prefs.handsFreeMode) {
                        voiceEngine.rearmHandsFreeAfterCommandIfNotSpeaking()
                    }
                    return@launch
                }

                if (isVoiceInput && prefs.effectiveContinuousConversation && !prefs.handsFreeMode) {
                    voiceEngine.armFollowUpForCurrentReply()
                } else if (!isVoiceInput) {
                    voiceEngine.endConversationSession()
                }

                val isHindi = prefs.appLanguage == AppLanguage.HINDI
                val securityUtility = SensitiveCommandClassifier.parseSecurityUtilityCommand(cleaned)
                if (securityUtility != null) {
                    val reply = when (securityUtility.command) {
                        SecurityUtilityCommand.LOCK_NOW -> {
                            lockBiometricSession()
                            if (isHindi) {
                                if (profile.isSecurityArmed) {
                                    "वॉइस सुरक्षा वॉल्ट लॉक कर दिया गया है।"
                                } else {
                                    "वॉइस बायोमेट्रिक सुरक्षा अभी सक्रिय नहीं है।"
                                }
                            } else {
                                if (profile.isSecurityArmed) {
                                    "Voice biometric vault locked."
                                } else {
                                    "Voice biometric security is not currently armed."
                                }
                            }
                        }

                        SecurityUtilityCommand.VERIFY_NOW -> {
                            if (profile.isEnrolled) {
                                openVerifyChallenge(
                                    action = PendingProtectedAction.TestOnly,
                                    label = getApplication<Application>().getString(R.string.bio_test_verify_btn),
                                    preview = cleaned,
                                    profile = profile,
                                    warningStrike = unauthorizedStrikeCountFlow.value,
                                )
                                if (isHindi) {
                                    "सत्यापन स्कैन तैयार है। कृपया स्क्रीन पर 'आवाज़ स्कैन करें' टैप करें।"
                                } else {
                                    "Voice biometric scanner ready. Tap Scan Voiceprint to verify."
                                }
                            } else {
                                openBiometricEnrollment()
                                if (isHindi) {
                                    "कोई वॉइसप्रिंट दर्ज नहीं है। पंजीकरण पैनल खोला जा रहा है।"
                                } else {
                                    "No voiceprint enrolled yet. Opening enrollment panel."
                                }
                            }
                        }

                        SecurityUtilityCommand.ENROLL_VOICE -> {
                            openBiometricEnrollment()
                            if (isHindi) {
                                "वॉइसप्रिंट पंजीकरण खोला जा रहा है।"
                            } else {
                                "Opening voiceprint enrollment."
                            }
                        }
                    }
                    val elapsedMs = (System.currentTimeMillis() - commandStartedAtMs).coerceAtLeast(1L)
                    localRepository.logMessage(
                        role = MessageRole.ARUSHI,
                        text = reply,
                        source = ResponseSource.DEVICE_ACTION,
                        actionTag = "BIOMETRIC",
                        responseTimeMs = elapsedMs,
                    )
                    if (prefs.effectiveAutoSpeak) {
                        voiceEngine.speak(reply, prefs.speechRate, prefs.voicePitch)
                    } else {
                        voiceEngine.rearmHandsFreeAfterCommandIfNotSpeaking()
                    }
                    return@launch
                }

                // Voice-triggered chained routine check (or strict Owner-Only Guard gate for ANY command)
                val routinesSnapshot = localRepository.getAllRoutinesOnce()
                val matchedRoutine = RoutineEngineLogic.findMatchingRoutine(
                    utterance = cleaned,
                    routines = routinesSnapshot,
                )
                val sensitiveMatch = SensitiveCommandClassifier.classify(cleaned)
                val routineHasSensitive = matchedRoutine != null &&
                    RoutineEngineLogic.findSensitiveMatches(RoutineEngineLogic.decodeSteps(matchedRoutine.stepsJson)).isNotEmpty()
                val isSessionUnlocked = isSessionUnlockedNow(profile)

                val shouldGate = OwnerGuardPolicy.shouldGateCommand(
                    isSecurityArmed = profile.isSecurityArmed,
                    ownerOnlyModeEnabled = profile.ownerOnlyModeEnabled,
                    isSessionUnlocked = isSessionUnlocked,
                    bypassBiometricGate = bypassBiometricGate,
                    isSensitiveCommand = sensitiveMatch != null || routineHasSensitive,
                    isSecurityUtilityCommand = false,
                )

                if (shouldGate) {
                    val actionToQueue = if (matchedRoutine != null) {
                        PendingProtectedAction.ExecuteRoutine(matchedRoutine.id, isVoiceInput)
                    } else {
                        PendingProtectedAction.VoiceOrTextCommand(cleaned, isVoiceInput)
                    }
                    val challengeLabel = when {
                        matchedRoutine != null -> matchedRoutine.name
                        sensitiveMatch != null -> if (isHindi) sensitiveMatch.labelHi else sensitiveMatch.labelEn
                        isHindi -> "मोबाइल ओनर अनुमति आवश्यक"
                        else -> "Owner Authorization Required"
                    }
                    handleUnauthorizedCommandAttempt(
                        action = actionToQueue,
                        label = challengeLabel,
                        preview = cleaned,
                        profile = profile,
                        prefs = prefs,
                        startedAtMs = commandStartedAtMs,
                    )
                    return@launch
                }

                if (matchedRoutine != null) {
                    executeRoutineInternal(
                        routine = matchedRoutine,
                        isVoiceInput = isVoiceInput,
                        bypassBiometricGate = bypassBiometricGate,
                        recentHistorySnapshot = recentHistorySnapshot,
                        commandStartedAtMs = commandStartedAtMs,
                    )
                    return@launch
                }

                // Execute sensitive destructive / security-disabling commands once authorized
                if (sensitiveMatch?.category == SensitiveCommandCategory.DATA_DESTRUCTIVE) {
                    val lower = cleaned.lowercase()
                    val isNotes = lower.contains("note") || lower.contains("memory") ||
                        lower.contains("नोट") || lower.contains("मेमोरी")
                    if (!isNotes) {
                        localRepository.clearHistory()
                    }
                    val clearedReply = if (prefs.appLanguage == AppLanguage.HINDI) {
                        if (isNotes) "इतिहास की सफ़ाई लॉग में उपलब्ध है।" else "वार्तालाप इतिहास हटा दिया गया है।"
                    } else {
                        if (isNotes) "Open Logs > Memory Notes to manage individual saved notes." else "Conversation history cleared."
                    }
                    val elapsedMs = (System.currentTimeMillis() - commandStartedAtMs).coerceAtLeast(1L)
                    localRepository.logMessage(
                        role = MessageRole.ARUSHI,
                        text = clearedReply,
                        source = ResponseSource.DEVICE_ACTION,
                        actionTag = "BIOMETRIC",
                        responseTimeMs = elapsedMs,
                    )
                    if (prefs.effectiveAutoSpeak) {
                        voiceEngine.speak(clearedReply, prefs.speechRate, prefs.voicePitch)
                    } else {
                        voiceEngine.rearmHandsFreeAfterCommandIfNotSpeaking()
                    }
                    return@launch
                }

                if (sensitiveMatch?.category == SensitiveCommandCategory.SECURITY_CONTROL) {
                    val lower = cleaned.lowercase()
                    val deletePrint = lower.contains("delete") || lower.contains("reset") || lower.contains("हटा")
                    if (deletePrint) {
                        biometricRepository.clearVoiceprint()
                    } else {
                        biometricRepository.setBiometricLockEnabled(false)
                    }
                    lockBiometricSession()
                    val secReply = if (prefs.appLanguage == AppLanguage.HINDI) {
                        if (deletePrint) "वॉइसप्रिंट हटा दिया गया है।" else "वॉइस बायोमेट्रिक सुरक्षा बंद कर दी गई है।"
                    } else {
                        if (deletePrint) "Saved voiceprint deleted." else "Voice biometric security disabled."
                    }
                    val elapsedMs = (System.currentTimeMillis() - commandStartedAtMs).coerceAtLeast(1L)
                    localRepository.logMessage(
                        role = MessageRole.ARUSHI,
                        text = secReply,
                        source = ResponseSource.DEVICE_ACTION,
                        actionTag = "BIOMETRIC",
                        responseTimeMs = elapsedMs,
                    )
                    if (prefs.effectiveAutoSpeak) {
                        voiceEngine.speak(secReply, prefs.speechRate, prefs.voicePitch)
                    } else {
                        voiceEngine.rearmHandsFreeAfterCommandIfNotSpeaking()
                    }
                    return@launch
                }

                val normalized = cleaned.lowercase()
                if (normalized in setOf(
                        "stop listening", "exit hands free", "disable hands free", "go to sleep",
                        "सुनना बंद करो", "चुप हो जाओ", "हैंड्स फ्री बंद करो",
                    )
                ) {
                    preferencesRepository.setHandsFreeMode(false)
                    voiceEngine.setHandsFreeMode(false)
                    voiceEngine.stopListening()
                    val sleepReply = if (prefs.appLanguage == AppLanguage.HINDI) {
                        "हैंड्स-फ़्री सुनना रोक दिया गया है। ज़रूरत होने पर वॉइस कोर टैप करें।"
                    } else {
                        "Hands-free capture paused. Tap the Voice Core whenever you need me."
                    }
                    val elapsedMs = (System.currentTimeMillis() - commandStartedAtMs).coerceAtLeast(1L)
                    localRepository.logMessage(
                        role = MessageRole.ARUSHI,
                        text = sleepReply,
                        source = ResponseSource.DEVICE_ACTION,
                        actionTag = "VOICE CONTROL",
                        responseTimeMs = elapsedMs,
                    )
                    if (prefs.effectiveAutoSpeak) {
                        voiceEngine.speak(sleepReply, prefs.speechRate, prefs.voicePitch)
                    }
                    return@launch
                }

                val telemetry = commandEngine.readTelemetry()
                telemetryFlow.value = telemetry

                val followUpPrompt = if (isVoiceInput && prefs.effectiveContinuousConversation && !prefs.handsFreeMode) {
                    VoiceAnnouncementFormatter.formatConversationFollowUpPrompt(prefs.appLanguage)
                } else {
                    null
                }

                val entertainment = EntertainmentAssistant.detect(cleaned, prefs.appLanguage)
                if (entertainment != null) {
                    handleEntertainmentForeground(
                        intent = entertainment,
                        prefs = prefs,
                        telemetrySummary = telemetry.shortSummary(),
                        isOffline = telemetry.isOffline,
                        recentHistorySnapshot = recentHistorySnapshot,
                        commandStartedAtMs = commandStartedAtMs,
                        followUpPrompt = followUpPrompt,
                    )
                    return@launch
                }

                val preAppLabel = if (prefs.effectiveAutoSpeak && prefs.appLaunchAnnouncementEnabled) {
                    commandEngine.resolveAppLaunchTargetLabel(cleaned, prefs.appLanguage)
                } else {
                    null
                }
                if (preAppLabel != null) {
                    voiceEngine.speakAndAwait(
                        rawText = VoiceAnnouncementFormatter.formatAppBeforeLaunch(preAppLabel, prefs.appLanguage),
                        rate = prefs.speechRate,
                        pitch = prefs.voicePitch,
                        volume = prefs.voiceVolume,
                    )
                }

                when (val deviceResult = commandEngine.tryExecuteCommand(cleaned, prefs.appLanguage)) {
                    is CommandHandlingResult.Handled -> {
                        telemetryFlow.value = commandEngine.readTelemetry()
                        val elapsedMs = (System.currentTimeMillis() - commandStartedAtMs).coerceAtLeast(1L)
                        localRepository.logMessage(
                            role = MessageRole.ARUSHI,
                            text = deviceResult.replyText,
                            source = ResponseSource.DEVICE_ACTION,
                            actionTag = deviceResult.actionTag,
                            responseTimeMs = elapsedMs,
                        )
                        if (deviceResult.missingPermission == Manifest.permission.READ_CONTACTS) {
                            pendingCommandAfterContactsGrant = cleaned to isVoiceInput
                            _contactsPermissionRequests.tryEmit(Unit)
                        }
                        if (deviceResult.targetAppLabel != null || deviceResult.actionTag == "PHONE CALL") {
                            voiceEngine.endConversationSession()
                        }
                        if (prefs.effectiveAutoSpeak) {
                            val spokenReply = if (deviceResult.targetAppLabel != null && prefs.appLaunchAnnouncementEnabled) {
                                VoiceAnnouncementFormatter.formatAppAfterLaunch(
                                    appName = deviceResult.targetAppLabel,
                                    succeeded = deviceResult.appLaunchSucceeded == true,
                                    language = prefs.appLanguage,
                                )
                            } else {
                                deviceResult.replyText
                            }
                            val promptForDevice = if (deviceResult.actionTag == "CAPABILITIES" || deviceResult.actionTag == "CREATOR") {
                                followUpPrompt
                            } else {
                                null
                            }
                            voiceEngine.speak(
                                rawText = spokenReply,
                                rate = prefs.speechRate,
                                pitch = prefs.voicePitch,
                                volume = prefs.voiceVolume,
                                followUpPromptText = promptForDevice,
                            )
                        } else {
                            voiceEngine.rearmHandsFreeAfterCommandIfNotSpeaking()
                        }
                    }

                    CommandHandlingResult.NotDeviceCommand -> {
                        if (telemetry.isOffline) {
                            val elapsedMs = (System.currentTimeMillis() - commandStartedAtMs).coerceAtLeast(1L)
                            val offlineReply = commandEngine.buildOfflineFallbackReply(
                                language = prefs.appLanguage,
                                includeHeader = true,
                            )
                            localRepository.logMessage(
                                role = MessageRole.ARUSHI,
                                text = offlineReply,
                                source = ResponseSource.DEVICE_ACTION,
                                actionTag = "OFFLINE FALLBACK",
                                responseTimeMs = elapsedMs,
                            )
                            if (prefs.effectiveAutoSpeak) {
                                voiceEngine.speak(
                                    rawText = offlineReply,
                                    rate = prefs.speechRate,
                                    pitch = prefs.voicePitch,
                                    volume = prefs.voiceVolume,
                                    followUpPromptText = followUpPrompt,
                                )
                            } else {
                                voiceEngine.rearmHandsFreeAfterCommandIfNotSpeaking()
                            }
                        } else {
                            val recentNotes = localRepository.getRecentNotes(4).map { it.content }
                            val aiReply = aiRepository.streamReply(
                                prompt = cleaned,
                                persona = prefs.personaStyle,
                                appLanguage = prefs.appLanguage,
                                telemetrySummary = telemetry.shortSummary(),
                                recentNotes = recentNotes,
                                recentHistory = recentHistorySnapshot,
                                onPartialText = { partial ->
                                    streamingReplyText.value = partial
                                },
                                femaleAssistantMode = prefs.isNewFemaleAssistant,
                                assistantName = prefs.assistantName,
                                personalityPrompt = prefs.personalityPrompt,
                            )
                            streamingReplyText.value = null
                            val elapsedMs = (System.currentTimeMillis() - commandStartedAtMs).coerceAtLeast(1L)
                            localRepository.logMessage(
                                role = MessageRole.ARUSHI,
                                text = aiReply.text,
                                source = ResponseSource.GEMINI_AI,
                                actionTag = aiReply.tag,
                                responseTimeMs = elapsedMs,
                            )
                            if (prefs.effectiveAutoSpeak) {
                                voiceEngine.speak(
                                    rawText = aiReply.text,
                                    rate = prefs.speechRate,
                                    pitch = prefs.voicePitch,
                                    volume = prefs.voiceVolume,
                                    followUpPromptText = followUpPrompt,
                                )
                            } else {
                                voiceEngine.rearmHandsFreeAfterCommandIfNotSpeaking()
                            }
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini response timed out after failover", e)
                streamingReplyText.value = null
                val latestTelemetry = commandEngine.readTelemetry()
                telemetryFlow.value = latestTelemetry
                if (latestTelemetry.isOffline) {
                    val prefs = preferencesRepository.preferences.first()
                    val offlineReply = commandEngine.buildOfflineFallbackReply(prefs.appLanguage, includeHeader = true)
                    localRepository.logMessage(
                        role = MessageRole.ARUSHI,
                        text = offlineReply,
                        source = ResponseSource.DEVICE_ACTION,
                        actionTag = "OFFLINE FALLBACK",
                    )
                    if (prefs.effectiveAutoSpeak) {
                        voiceEngine.speak(offlineReply, latestSpeechRate, latestVoicePitch)
                    }
                } else {
                    aiErrorMessage.value = if (uiState.value.preferences.appLanguage == AppLanguage.HINDI) {
                        "Gemini से उत्तर मिलने में समय समाप्त हो गया। कृपया नेटवर्क जांचें और पुनः प्रयास करें।"
                    } else {
                        "Gemini request timed out. Please check your connection and try again."
                    }
                    if (!uiState.value.preferences.handsFreeMode) {
                        voiceEngine.endConversationSession()
                    } else {
                        voiceEngine.rearmHandsFreeAfterCommandIfNotSpeaking()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini inference failed", e)
                streamingReplyText.value = null
                val latestTelemetry = commandEngine.readTelemetry()
                telemetryFlow.value = latestTelemetry
                if (latestTelemetry.isOffline) {
                    val prefs = preferencesRepository.preferences.first()
                    val offlineReply = commandEngine.buildOfflineFallbackReply(prefs.appLanguage, includeHeader = true)
                    localRepository.logMessage(
                        role = MessageRole.ARUSHI,
                        text = offlineReply,
                        source = ResponseSource.DEVICE_ACTION,
                        actionTag = "OFFLINE FALLBACK",
                    )
                    if (prefs.effectiveAutoSpeak) {
                        voiceEngine.speak(offlineReply, latestSpeechRate, latestVoicePitch)
                    } else {
                        voiceEngine.rearmHandsFreeAfterCommandIfNotSpeaking()
                    }
                } else {
                    aiErrorMessage.value = e.localizedMessage ?: "Failed to reach Gemini AI."
                    if (!uiState.value.preferences.handsFreeMode) {
                        voiceEngine.endConversationSession()
                    } else {
                        voiceEngine.rearmHandsFreeAfterCommandIfNotSpeaking()
                    }
                }
            } finally {
                streamingReplyText.value = null
                isProcessing.value = false
            }
        }
    }

    private suspend fun handleEntertainmentForeground(
        intent: EntertainmentIntent,
        prefs: VoicePreferences,
        telemetrySummary: String,
        isOffline: Boolean,
        recentHistorySnapshot: List<ChatMessageEntity>,
        commandStartedAtMs: Long,
        followUpPrompt: String?,
    ) {
        val actionTag = EntertainmentAssistant.actionTagFor(intent.kind)
        if (!EntertainmentAssistant.isModeEnabled(intent.kind, prefs)) {
            val disabledText = EntertainmentAssistant.disabledModeReply(intent.kind, prefs.appLanguage)
            val elapsedMs = (System.currentTimeMillis() - commandStartedAtMs).coerceAtLeast(1L)
            localRepository.logMessage(
                role = MessageRole.ARUSHI,
                text = disabledText,
                source = ResponseSource.DEVICE_ACTION,
                actionTag = actionTag,
                responseTimeMs = elapsedMs,
            )
            if (prefs.effectiveAutoSpeak) {
                voiceEngine.speak(
                    rawText = disabledText,
                    rate = prefs.speechRate,
                    pitch = prefs.voicePitch,
                    volume = prefs.voiceVolume,
                    followUpPromptText = followUpPrompt,
                )
            } else {
                voiceEngine.rearmHandsFreeAfterCommandIfNotSpeaking()
            }
            return
        }

        if (!isOffline) {
            val notes = localRepository.getRecentNotes(3).map { it.content }
            val aiAttempt = try {
                aiRepository.streamReply(
                    prompt = EntertainmentAssistant.buildCreativePrompt(intent),
                    persona = prefs.personaStyle,
                    appLanguage = prefs.appLanguage,
                    telemetrySummary = telemetrySummary,
                    recentNotes = notes,
                    recentHistory = recentHistorySnapshot,
                    onPartialText = { partial -> streamingReplyText.value = partial },
                    femaleAssistantMode = prefs.isNewFemaleAssistant,
                    assistantName = prefs.assistantName,
                    personalityPrompt = prefs.personalityPrompt,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Entertainment Gemini generation failed, using curated fallback", e)
                null
            } finally {
                streamingReplyText.value = null
            }

            if (aiAttempt != null && aiAttempt.text.isNotBlank()) {
                val elapsedMs = (System.currentTimeMillis() - commandStartedAtMs).coerceAtLeast(1L)
                localRepository.logMessage(
                    role = MessageRole.ARUSHI,
                    text = aiAttempt.text,
                    source = ResponseSource.GEMINI_AI,
                    actionTag = actionTag,
                    responseTimeMs = elapsedMs,
                )
                if (prefs.effectiveAutoSpeak) {
                    voiceEngine.speak(
                        rawText = aiAttempt.text,
                        rate = prefs.speechRate,
                        pitch = prefs.voicePitch,
                        volume = prefs.voiceVolume,
                        followUpPromptText = followUpPrompt,
                    )
                } else {
                    voiceEngine.rearmHandsFreeAfterCommandIfNotSpeaking()
                }
                return
            }
        }

        val curated = EntertainmentAssistant.pickCuratedReply(intent)
        val elapsedMs = (System.currentTimeMillis() - commandStartedAtMs).coerceAtLeast(1L)
        localRepository.logMessage(
            role = MessageRole.ARUSHI,
            text = curated,
            source = ResponseSource.DEVICE_ACTION,
            actionTag = actionTag,
            responseTimeMs = elapsedMs,
        )
        if (prefs.effectiveAutoSpeak) {
            voiceEngine.speak(
                rawText = curated,
                rate = prefs.speechRate,
                pitch = prefs.voicePitch,
                volume = prefs.voiceVolume,
                followUpPromptText = followUpPrompt,
            )
        } else {
            voiceEngine.rearmHandsFreeAfterCommandIfNotSpeaking()
        }
    }

    fun toggleFlashlightQuick() {
        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            val prefs = preferencesRepository.preferences.first()
            val shouldGate = OwnerGuardPolicy.shouldGateCommand(
                isSecurityArmed = profile.isSecurityArmed,
                ownerOnlyModeEnabled = profile.ownerOnlyModeEnabled,
                isSessionUnlocked = isSessionUnlockedNow(profile),
                bypassBiometricGate = false,
                isSensitiveCommand = true,
                isSecurityUtilityCommand = false,
            )
            if (shouldGate) {
                val label = if (prefs.appLanguage == AppLanguage.HINDI) {
                    "फ्लैशलाइट हार्डवेयर नियंत्रण"
                } else {
                    "Flashlight Hardware Control"
                }
                handleUnauthorizedCommandAttempt(
                    action = PendingProtectedAction.ToggleFlashlightQuick,
                    label = label,
                    preview = label,
                    profile = profile,
                    prefs = prefs,
                    startedAtMs = System.currentTimeMillis(),
                )
                return@launch
            }
            executeToggleFlashlightQuickInternal()
        }
    }

    private suspend fun executeToggleFlashlightQuickInternal() {
        val startedAtMs = System.currentTimeMillis()
        val prefs = preferencesRepository.preferences.first()
        val result = commandEngine.toggleFlashlight(language = prefs.appLanguage)
        val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)
        telemetryFlow.value = commandEngine.readTelemetry()
        localRepository.logMessage(
            role = MessageRole.ARUSHI,
            text = result.replyText,
            source = ResponseSource.DEVICE_ACTION,
            actionTag = result.actionTag,
            responseTimeMs = elapsedMs,
        )
        if (prefs.autoSpeak) {
            voiceEngine.speak(result.replyText, prefs.speechRate, prefs.voicePitch)
        }
    }

    fun speakMessage(text: String) {
        val currentVoice = uiState.value.voiceState
        if (currentVoice.isSpeaking && currentVoice.activeSpeakingText == text) {
            voiceEngine.stopSpeaking()
            return
        }
        voiceEngine.speak(text, latestSpeechRate, latestVoicePitch)
    }

    fun stopSpeaking() {
        voiceEngine.stopSpeaking()
    }

    fun testVoice(phrase: String) {
        val currentVoice = uiState.value.voiceState
        if (currentVoice.isSpeaking && currentVoice.activeSpeakingText == phrase) {
            voiceEngine.stopSpeaking()
            return
        }
        voiceEngine.speak(phrase, latestSpeechRate, latestVoicePitch)
    }

    fun refreshAvailableVoices() {
        voiceEngine.refreshAvailableVoices()
    }

    fun resetVoiceSettings() {
        latestSpeechRate = VoiceSynthesisConfig.DEFAULT_SPEECH_RATE
        latestVoicePitch = VoiceSynthesisConfig.DEFAULT_VOICE_PITCH
        latestVoiceVolume = VoiceSynthesisConfig.DEFAULT_VOICE_VOLUME
        voiceEngine.setSynthesisParams(latestSpeechRate, latestVoicePitch, latestVoiceVolume)
        voiceEngine.setPreferFemaleVoice(true)
        viewModelScope.launch {
            preferencesRepository.resetVoiceSynthesisDefaults()
            voiceEngine.setPreferredVoice(null)
        }
    }

    fun refreshTelemetry() {
        telemetryFlow.value = commandEngine.readTelemetry()
    }

    fun toggleAutoSpeak() {
        viewModelScope.launch {
            val next = !uiState.value.preferences.autoSpeak
            preferencesRepository.setAutoSpeak(next)
            if (!next) voiceEngine.stopSpeaking()
        }
    }

    fun setIncomingCallAnnouncementEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setIncomingCallAnnouncementEnabled(enabled)
        }
    }

    fun setCallAnnouncementTiming(timing: CallAnnouncementTiming) {
        viewModelScope.launch {
            preferencesRepository.setCallAnnouncementTiming(timing)
        }
    }

    fun setAppLaunchAnnouncementEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAppLaunchAnnouncementEnabled(enabled)
        }
    }

    fun setBeepSoundEnabled(enabled: Boolean) {
        voiceEngine.setBeepSoundEnabled(enabled)
        viewModelScope.launch {
            preferencesRepository.setBeepSoundEnabled(enabled)
        }
    }

    fun setShayariModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShayariModeEnabled(enabled)
        }
    }

    fun setStoryModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setStoryModeEnabled(enabled)
        }
    }

    fun setJokeModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setJokeModeEnabled(enabled)
        }
    }

    fun setPreferFemaleVoice(enabled: Boolean) {
        voiceEngine.setPreferFemaleVoice(enabled)
        viewModelScope.launch {
            preferencesRepository.setPreferFemaleVoice(enabled)
        }
    }

    fun setVoiceAssistantMode(mode: VoiceAssistantMode) {
        viewModelScope.launch {
            preferencesRepository.setVoiceAssistantMode(mode)
            if (mode == VoiceAssistantMode.NEW_FEMALE_ASSISTANT) {
                voiceEngine.setPreferFemaleVoice(true)
                voiceEngine.setBeepSoundEnabled(false)
                voiceEngine.setContinuousConversationMode(true)
                voiceEngine.setPreferredVoice(null)
                voiceEngine.refreshAvailableVoices()
            }
            com.example.voice.WakeWordKeepAliveStore.saveConfig(
                context = getApplication(),
                voiceAssistantMode = mode,
                preferFemaleVoice = if (mode == VoiceAssistantMode.NEW_FEMALE_ASSISTANT) true else null,
                autoSpeak = if (mode == VoiceAssistantMode.NEW_FEMALE_ASSISTANT) true else null,
                continuousConversationMode = if (mode == VoiceAssistantMode.NEW_FEMALE_ASSISTANT) true else null,
                beepSoundEnabled = if (mode == VoiceAssistantMode.NEW_FEMALE_ASSISTANT) false else null,
                clearPreferredVoiceName = mode == VoiceAssistantMode.NEW_FEMALE_ASSISTANT,
            )
        }
    }

    fun setVoiceVolume(volume: Float) {
        val clamped = VoiceSynthesisConfig.clampVoiceVolume(volume)
        latestVoiceVolume = clamped
        voiceEngine.setSynthesisParams(latestSpeechRate, latestVoicePitch, clamped)
        viewModelScope.launch { preferencesRepository.setVoiceVolume(clamped) }
    }

    fun setPreferredVoice(voiceName: String?) {
        viewModelScope.launch {
            preferencesRepository.setPreferredVoiceName(voiceName)
            voiceEngine.setPreferredVoice(voiceName)
            com.example.voice.WakeWordKeepAliveStore.saveConfig(
                context = getApplication(),
                preferredVoiceName = voiceName,
                clearPreferredVoiceName = voiceName.isNullOrBlank(),
            )
        }
    }

    fun setSpeechRate(rate: Float) {
        val clamped = VoiceSynthesisConfig.clampSpeechRate(rate)
        latestSpeechRate = clamped
        voiceEngine.setSynthesisParams(clamped, latestVoicePitch, latestVoiceVolume)
        viewModelScope.launch { preferencesRepository.setSpeechRate(clamped) }
    }

    fun setVoicePitch(pitch: Float) {
        val clamped = VoiceSynthesisConfig.clampVoicePitch(pitch)
        latestVoicePitch = clamped
        voiceEngine.setSynthesisParams(latestSpeechRate, clamped, latestVoiceVolume)
        viewModelScope.launch { preferencesRepository.setVoicePitch(clamped) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            val currentPreferredName = uiState.value.preferences.preferredVoiceName
            if (!currentPreferredName.isNullOrBlank()) {
                val matchedOption = uiState.value.voiceState.availableVoices.firstOrNull {
                    it.name == currentPreferredName
                }
                val isMismatch = matchedOption != null &&
                    !matchedOption.localeTag.startsWith(language.languageCode, ignoreCase = true)
                if (isMismatch) {
                    preferencesRepository.setPreferredVoiceName(null)
                    voiceEngine.setPreferredVoice(null)
                }
            }
            preferencesRepository.setAppLanguage(language)
            voiceEngine.setAppLanguage(language)
            WakeWordServiceCoordinator.updateWakeConfig(
                context = getApplication(),
                wakePhrase = uiState.value.preferences.wakeWordPhrase,
                languageTag = language.recognitionTag,
                offlineMode = uiState.value.preferences.wakeWordOfflineMode,
            )
            WakeWordServiceCoordinator.probeOfflineSpeechSupport(
                getApplication(),
                language.recognitionTag,
            )
        }
    }

    fun toggleAppLanguage() {
        val next = if (uiState.value.preferences.appLanguage == AppLanguage.HINDI) {
            AppLanguage.ENGLISH
        } else {
            AppLanguage.HINDI
        }
        setAppLanguage(next)
    }

    fun setAssistantName(name: String) {
        viewModelScope.launch { preferencesRepository.setAssistantName(name) }
    }

    fun setPersonalityPrompt(prompt: String) {
        viewModelScope.launch { preferencesRepository.setPersonalityPrompt(prompt) }
    }

    fun resetAssistantProfileDefaults() {
        viewModelScope.launch { preferencesRepository.resetAssistantProfileDefaults() }
    }

    fun setPersonaStyle(style: PersonaStyle) {
        viewModelScope.launch { preferencesRepository.setPersonaStyle(style) }
    }

    fun setReactorTheme(theme: ReactorColorTheme) {
        viewModelScope.launch { preferencesRepository.setReactorTheme(theme) }
    }

    fun setHudTheme(theme: HudColorTheme) {
        viewModelScope.launch { preferencesRepository.setHudTheme(theme) }
    }

    fun setSyncReactorWithHudTheme(sync: Boolean) {
        viewModelScope.launch { preferencesRepository.setSyncReactorWithHudTheme(sync) }
    }

    fun setHapticFeedback(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHapticFeedback(enabled) }
    }

    fun setDarkHudTheme(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDarkHudTheme(enabled) }
    }

    fun saveManualNote(title: String, content: String) {
        if (content.isBlank()) return
        viewModelScope.launch {
            localRepository.saveNote(title = title.trim(), content = content.trim(), category = "Manual Note")
        }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch { localRepository.deleteNote(id) }
    }

    fun deleteMessage(id: Long) {
        viewModelScope.launch { localRepository.deleteMessage(id) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            val prefs = preferencesRepository.preferences.first()
            val shouldGate = OwnerGuardPolicy.shouldGateCommand(
                isSecurityArmed = profile.isSecurityArmed,
                ownerOnlyModeEnabled = profile.ownerOnlyModeEnabled,
                isSessionUnlocked = isSessionUnlockedNow(profile),
                bypassBiometricGate = false,
                isSensitiveCommand = true,
                isSecurityUtilityCommand = false,
            )
            if (shouldGate) {
                val label = if (prefs.appLanguage == AppLanguage.HINDI) {
                    "वार्तालाप इतिहास हटाना"
                } else {
                    "Clear Conversation History"
                }
                handleUnauthorizedCommandAttempt(
                    action = PendingProtectedAction.ClearHistory,
                    label = label,
                    preview = label,
                    profile = profile,
                    prefs = prefs,
                    startedAtMs = System.currentTimeMillis(),
                )
                return@launch
            }
            localRepository.clearHistory()
        }
    }

    // --- Voice Biometric Security API ---

    private fun isSessionUnlockedNow(profile: VoiceBiometricProfile): Boolean {
        return profile.isSecurityArmed && unlockedUntilMsFlow.value > System.currentTimeMillis()
    }

    fun openBiometricEnrollment() {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            val profile = biometricRepository.profile.first()
            enrolledSamplesBuffer.clear()
            val initialPhrase = if (profile.isEnrolled) {
                profile.passphrase
            } else {
                VoiceBiometricProfile.defaultPassphraseFor(prefs.appLanguage)
            }
            enrollUiStateFlow.value = BiometricEnrollmentUiState(
                isVisible = true,
                passphrase = initialPhrase,
            )
        }
    }

    fun updateBiometricPassphrase(phrase: String) {
        enrollUiStateFlow.update { it.copy(passphrase = phrase) }
    }

    fun updateBiometricOptionalPin(pin: String) {
        val clean = pin.filter(Char::isDigit).take(PinSecurityHasher.PIN_LENGTH)
        enrollUiStateFlow.update { it.copy(optionalPin = clean, errorMessage = null) }
    }

    fun dismissBiometricEnrollment() {
        biometricJob?.cancel()
        biometricJob = null
        enrolledSamplesBuffer.clear()
        enrollUiStateFlow.value = BiometricEnrollmentUiState()
    }

    fun captureBiometricEnrollSample(
        hasMicPermission: Boolean,
        requestMicPermission: () -> Unit,
    ) {
        if (!hasMicPermission) {
            requestMicPermission()
            enrollUiStateFlow.update {
                it.copy(errorMessage = getApplication<Application>().getString(R.string.bio_error_mic_permission))
            }
            return
        }
        val optionalPin = enrollUiStateFlow.value.optionalPin
        if (optionalPin.isNotEmpty() && !PinSecurityHasher.isValidPin(optionalPin)) {
            enrollUiStateFlow.update {
                it.copy(errorMessage = getApplication<Application>().getString(R.string.pin_setup_err_length))
            }
            return
        }
        if (enrollUiStateFlow.value.isCapturing || enrollUiStateFlow.value.completed) return

        biometricJob?.cancel()
        biometricJob = viewModelScope.launch {
            voiceEngine.stopListening()
            voiceEngine.stopSpeaking()
            delay(150L)

            enrollUiStateFlow.update {
                it.copy(
                    isCapturing = true,
                    captureProgress = 0f,
                    liveMicLevel = 0f,
                    errorMessage = null,
                )
            }

            val captureResult = voiceAudioRecorder.recordVoiceSample(
                durationMs = 2_400L,
                onLevelUpdate = { rms, progress ->
                    enrollUiStateFlow.update {
                        it.copy(liveMicLevel = rms, captureProgress = progress)
                    }
                },
            )

            val app = getApplication<Application>()
            when (captureResult) {
                AudioCaptureResult.PermissionMissing -> {
                    enrollUiStateFlow.update {
                        it.copy(
                            isCapturing = false,
                            errorMessage = app.getString(R.string.bio_error_mic_permission),
                        )
                    }
                }
                AudioCaptureResult.HardwareUnavailable -> {
                    enrollUiStateFlow.update {
                        it.copy(
                            isCapturing = false,
                            errorMessage = app.getString(R.string.bio_error_hardware),
                        )
                    }
                }
                is AudioCaptureResult.Captured -> {
                    val extraction = kotlinx.coroutines.withContext(Dispatchers.Default) {
                        VoiceBiometricMatcher.extractVoicePrint(captureResult.samples)
                    }
                    when (extraction) {
                        is VoiceSampleExtraction.Rejected -> {
                            val errMsg = when (extraction.issue) {
                                VoiceSampleIssue.TOO_QUIET -> app.getString(R.string.bio_error_too_quiet)
                                VoiceSampleIssue.TOO_SHORT,
                                VoiceSampleIssue.INVALID_PROFILE -> app.getString(R.string.bio_error_too_short)
                            }
                            enrollUiStateFlow.update {
                                it.copy(isCapturing = false, liveMicLevel = 0f, errorMessage = errMsg)
                            }
                        }
                        is VoiceSampleExtraction.Success -> {
                            enrolledSamplesBuffer.add(extraction.vector)
                            val count = enrolledSamplesBuffer.size
                            if (count >= VoiceBiometricMatcher.REQUIRED_ENROLL_SAMPLES) {
                                val merged = VoiceBiometricMatcher.mergeEnrollmentSamples(enrolledSamplesBuffer)
                                if (merged != null) {
                                    val prefs = preferencesRepository.preferences.first()
                                    val phraseToSave = enrollUiStateFlow.value.passphrase
                                        .trim()
                                        .ifBlank { VoiceBiometricProfile.defaultPassphraseFor(prefs.appLanguage) }
                                    biometricRepository.saveEnrollment(
                                        vector = merged,
                                        passphrase = phraseToSave,
                                        sampleCount = count,
                                        enableLock = true,
                                    )
                                    val backupPin = enrollUiStateFlow.value.optionalPin
                                    if (PinSecurityHasher.isValidPin(backupPin)) {
                                        biometricRepository.saveFallbackPin(backupPin)
                                    }
                                    unauthorizedStrikeCountFlow.value = 0
                                    isScreenLockdownActiveFlow.value = false
                                    lockdownBannerMessageFlow.value = null
                                    val profile = biometricRepository.profile.first()
                                    grantBiometricUnlockWindow(profile.unlockTimeout)
                                    enrollUiStateFlow.update {
                                        it.copy(
                                            isCapturing = false,
                                            capturedSamples = count,
                                            completed = true,
                                            captureProgress = 1f,
                                            liveMicLevel = 0f,
                                            errorMessage = null,
                                        )
                                    }
                                    enrolledSamplesBuffer.clear()
                                } else {
                                    enrolledSamplesBuffer.clear()
                                    enrollUiStateFlow.update {
                                        it.copy(
                                            isCapturing = false,
                                            capturedSamples = 0,
                                            errorMessage = app.getString(R.string.bio_error_too_short),
                                        )
                                    }
                                }
                            } else {
                                enrollUiStateFlow.update {
                                    it.copy(
                                        isCapturing = false,
                                        capturedSamples = count,
                                        captureProgress = 0f,
                                        liveMicLevel = 0f,
                                        errorMessage = null,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun openBiometricVerifyForTest() {
        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            if (!profile.isEnrolled) {
                openBiometricEnrollment()
                return@launch
            }
            val app = getApplication<Application>()
            openVerifyChallenge(
                action = PendingProtectedAction.TestOnly,
                label = app.getString(R.string.bio_test_verify_btn),
                preview = profile.passphrase,
                profile = profile,
                warningStrike = unauthorizedStrikeCountFlow.value,
            )
        }
    }

    fun openVerifySheetFromLockdown(startInPinMode: Boolean = false) {
        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            if (!profile.isEnrolled) {
                isScreenLockdownActiveFlow.value = false
                lockdownBannerMessageFlow.value = null
                unauthorizedStrikeCountFlow.value = 0
                openBiometricEnrollment()
                return@launch
            }
            val app = getApplication<Application>()
            openVerifyChallenge(
                action = PendingProtectedAction.TestOnly,
                label = app.getString(
                    if (startInPinMode) R.string.lockdown_use_pin_btn else R.string.lockdown_verify_btn,
                ),
                preview = profile.passphrase,
                profile = profile,
                warningStrike = unauthorizedStrikeCountFlow.value,
                warningText = lockdownBannerMessageFlow.value,
                startInPinMode = startInPinMode && profile.hasFallbackPin,
            )
        }
    }

    fun onHudSecurityBadgeTapped() {
        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            if (!profile.isEnrolled) {
                openBiometricEnrollment()
                return@launch
            }
            if (!profile.biometricLockEnabled) {
                biometricRepository.setBiometricLockEnabled(true)
                return@launch
            }
            if (isSessionUnlockedNow(profile)) {
                lockBiometricSession()
            } else {
                val app = getApplication<Application>()
                openVerifyChallenge(
                    action = PendingProtectedAction.TestOnly,
                    label = app.getString(R.string.bio_verify_sheet_title),
                    preview = profile.passphrase,
                    profile = profile,
                    warningStrike = unauthorizedStrikeCountFlow.value,
                )
            }
        }
    }

    private suspend fun handleUnauthorizedCommandAttempt(
        action: PendingProtectedAction,
        label: String,
        preview: String,
        profile: VoiceBiometricProfile,
        prefs: VoicePreferences,
        startedAtMs: Long,
    ) {
        val isHindi = prefs.appLanguage == AppLanguage.HINDI
        val decision = OwnerGuardPolicy.recordUnauthorizedAttempt(
            currentStrikes = unauthorizedStrikeCountFlow.value,
            maxWarnings = profile.strangerWarningLimit,
        )
        unauthorizedStrikeCountFlow.value = decision.strikeCount
        val warningMsg = OwnerGuardPolicy.buildWarningMessage(decision = decision, isHindi = isHindi)
        val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)

        localRepository.logMessage(
            role = MessageRole.ARUSHI,
            text = warningMsg,
            source = ResponseSource.DEVICE_ACTION,
            actionTag = if (decision.shouldLockScreen) "SCREEN LOCK" else "OWNER WARNING ${decision.strikeCount}/${decision.maxWarnings}",
            responseTimeMs = elapsedMs,
        )

        voiceEngine.endConversationSession()
        if (prefs.autoSpeak) {
            voiceEngine.speak(warningMsg, prefs.speechRate, prefs.voicePitch)
        }

        if (decision.shouldLockScreen) {
            engageScreenLockdown(warningMsg)
        } else {
            openVerifyChallenge(
                action = action,
                label = label,
                preview = preview,
                profile = profile,
                warningStrike = decision.strikeCount,
                warningText = warningMsg,
            )
        }
    }

    private suspend fun engageScreenLockdown(warningMsg: String) {
        pendingProtectedAction = null
        verifyUiStateFlow.value = BiometricVerificationUiState()
        isScreenLockdownActiveFlow.value = true
        lockdownBannerMessageFlow.value = warningMsg
        delay(1_800L)
        deviceLockController.lockDeviceScreen()
    }

    private fun openVerifyChallenge(
        action: PendingProtectedAction,
        label: String,
        preview: String,
        profile: VoiceBiometricProfile,
        warningStrike: Int = 0,
        warningText: String? = null,
        startInPinMode: Boolean = false,
        allowPinFallback: Boolean = true,
    ) {
        val telemetry = commandEngine.readTelemetry()
        telemetryFlow.value = telemetry
        pendingProtectedAction = action
        verifyUiStateFlow.value = BiometricVerificationUiState(
            isVisible = true,
            pendingLabel = label,
            pendingCommandPreview = preview,
            passphraseHint = profile.passphrase,
            stage = BiometricCaptureStage.READY,
            warningStrike = warningStrike,
            warningMaxStrikes = profile.strangerWarningLimit,
            warningText = warningText,
            hasFallbackPin = profile.hasFallbackPin,
            isOffline = telemetry.isOffline,
            allowPinOnVoiceFail = profile.allowPinOnVoiceFail,
            allowPinWhenOffline = profile.allowPinWhenOffline,
            allowPinFallback = allowPinFallback,
            isPinEntryMode = startInPinMode && profile.hasFallbackPin && allowPinFallback,
        )
    }

    fun setVerifyPinEntryMode(enabled: Boolean) {
        if (enabled) {
            biometricJob?.cancel()
            biometricJob = null
        }
        verifyUiStateFlow.update { state ->
            state.copy(
                isPinEntryMode = enabled && state.hasFallbackPin && state.allowPinFallback,
                pinDigits = "",
                pinErrorMessage = null,
                stage = if (enabled && state.stage == BiometricCaptureStage.CAPTURING) {
                    BiometricCaptureStage.READY
                } else {
                    state.stage
                },
            )
        }
    }

    fun onVerifyPinDigitPressed(digit: Char) {
        if (digit !in '0'..'9') return
        val current = verifyUiStateFlow.value
        if (!current.isVisible || current.stage == BiometricCaptureStage.MATCHED) return
        if (current.pinDigits.length >= PinSecurityHasher.PIN_LENGTH) return
        val nextDigits = current.pinDigits + digit
        verifyUiStateFlow.update {
            it.copy(
                pinDigits = nextDigits,
                pinErrorMessage = null,
            )
        }
        if (nextDigits.length == PinSecurityHasher.PIN_LENGTH) {
            submitVerifyPin()
        }
    }

    fun onVerifyPinBackspace() {
        verifyUiStateFlow.update { state ->
            state.copy(
                pinDigits = state.pinDigits.dropLast(1),
                pinErrorMessage = null,
            )
        }
    }

    fun onVerifyPinClear() {
        verifyUiStateFlow.update { state ->
            state.copy(
                pinDigits = "",
                pinErrorMessage = null,
            )
        }
    }

    fun submitVerifyPin() {
        val current = verifyUiStateFlow.value
        if (!current.isVisible || !current.hasFallbackPin) return
        if (!PinSecurityHasher.isValidPin(current.pinDigits)) return
        if (current.stage == BiometricCaptureStage.MATCHED) return

        biometricJob?.cancel()
        biometricJob = viewModelScope.launch {
            val matched = kotlinx.coroutines.withContext(Dispatchers.Default) {
                biometricRepository.verifyFallbackPin(current.pinDigits)
            }
            val profile = biometricRepository.profile.first()
            val prefs = preferencesRepository.preferences.first()
            val isHindi = prefs.appLanguage == AppLanguage.HINDI
            val app = getApplication<Application>()

            if (matched) {
                unauthorizedStrikeCountFlow.value = 0
                isScreenLockdownActiveFlow.value = false
                lockdownBannerMessageFlow.value = null
                verifyUiStateFlow.update {
                    it.copy(
                        stage = BiometricCaptureStage.MATCHED,
                        pinErrorMessage = null,
                        warningStrike = 0,
                        warningText = null,
                    )
                }
                grantBiometricUnlockWindow(profile.unlockTimeout)
                val ownerWelcome = OwnerGuardPolicy.buildOwnerUnlockedMessage(isHindi)
                val logLabel = if (isHindi) "$ownerWelcome (4-अंकीय PIN फ़ॉलबैक)" else "$ownerWelcome (4-Digit PIN Fallback)"
                localRepository.logMessage(
                    role = MessageRole.ARUSHI,
                    text = logLabel,
                    source = ResponseSource.DEVICE_ACTION,
                    actionTag = "PIN VERIFIED",
                )
                val queuedAction = pendingProtectedAction
                if ((queuedAction == null || queuedAction is PendingProtectedAction.TestOnly) && prefs.autoSpeak) {
                    voiceEngine.speak(ownerWelcome, prefs.speechRate, prefs.voicePitch)
                }

                delay(450L)
                pendingProtectedAction = null
                verifyUiStateFlow.value = BiometricVerificationUiState()
                executePendingProtectedAction(queuedAction)
            } else {
                val decision = OwnerGuardPolicy.recordUnauthorizedAttempt(
                    currentStrikes = unauthorizedStrikeCountFlow.value,
                    maxWarnings = profile.strangerWarningLimit,
                )
                unauthorizedStrikeCountFlow.value = decision.strikeCount
                val warningMsg = OwnerGuardPolicy.buildWarningMessage(decision = decision, isHindi = isHindi)
                val wrongPinText = app.getString(R.string.pin_verify_wrong_msg)
                localRepository.logMessage(
                    role = MessageRole.ARUSHI,
                    text = "$wrongPinText · $warningMsg",
                    source = ResponseSource.DEVICE_ACTION,
                    actionTag = if (decision.shouldLockScreen) "SCREEN LOCK" else "PIN DENIED",
                )
                if (prefs.autoSpeak) {
                    voiceEngine.speak(warningMsg, prefs.speechRate, prefs.voicePitch)
                }
                if (decision.shouldLockScreen) {
                    engageScreenLockdown(warningMsg)
                } else {
                    verifyUiStateFlow.update {
                        it.copy(
                            stage = BiometricCaptureStage.DENIED,
                            pinDigits = "",
                            pinErrorMessage = wrongPinText,
                            warningStrike = decision.strikeCount,
                            warningText = warningMsg,
                        )
                    }
                }
            }
        }
    }

    fun dismissBiometricVerify() {
        biometricJob?.cancel()
        biometricJob = null
        pendingProtectedAction = null
        verifyUiStateFlow.value = BiometricVerificationUiState()
    }

    fun scanVoiceForVerification(
        hasMicPermission: Boolean,
        requestMicPermission: () -> Unit,
    ) {
        if (!hasMicPermission) {
            requestMicPermission()
            verifyUiStateFlow.update {
                it.copy(
                    stage = BiometricCaptureStage.ERROR,
                    errorMessage = getApplication<Application>().getString(R.string.bio_error_mic_permission),
                )
            }
            return
        }
        val stage = verifyUiStateFlow.value.stage
        if (stage == BiometricCaptureStage.CAPTURING || stage == BiometricCaptureStage.MATCHED) return

        biometricJob?.cancel()
        biometricJob = viewModelScope.launch {
            voiceEngine.stopListening()
            voiceEngine.stopSpeaking()
            delay(150L)

            verifyUiStateFlow.update {
                it.copy(
                    stage = BiometricCaptureStage.CAPTURING,
                    captureProgress = 0f,
                    liveMicLevel = 0f,
                    lastResult = null,
                    errorMessage = null,
                )
            }

            val captureResult = voiceAudioRecorder.recordVoiceSample(
                durationMs = 2_400L,
                onLevelUpdate = { rms, progress ->
                    verifyUiStateFlow.update {
                        it.copy(liveMicLevel = rms, captureProgress = progress)
                    }
                },
            )

            val app = getApplication<Application>()
            when (captureResult) {
                AudioCaptureResult.PermissionMissing -> {
                    verifyUiStateFlow.update {
                        it.copy(
                            stage = BiometricCaptureStage.ERROR,
                            errorMessage = app.getString(R.string.bio_error_mic_permission),
                        )
                    }
                }
                AudioCaptureResult.HardwareUnavailable -> {
                    verifyUiStateFlow.update {
                        it.copy(
                            stage = BiometricCaptureStage.ERROR,
                            errorMessage = app.getString(R.string.bio_error_hardware),
                        )
                    }
                }
                is AudioCaptureResult.Captured -> {
                    val profile = biometricRepository.profile.first()
                    val extraction = kotlinx.coroutines.withContext(Dispatchers.Default) {
                        VoiceBiometricMatcher.extractVoicePrint(captureResult.samples)
                    }
                    when (extraction) {
                        is VoiceSampleExtraction.Rejected -> {
                            val errMsg = when (extraction.issue) {
                                VoiceSampleIssue.TOO_QUIET -> app.getString(R.string.bio_error_too_quiet)
                                VoiceSampleIssue.TOO_SHORT,
                                VoiceSampleIssue.INVALID_PROFILE -> app.getString(R.string.bio_error_too_short)
                            }
                            verifyUiStateFlow.update {
                                it.copy(
                                    stage = BiometricCaptureStage.ERROR,
                                    liveMicLevel = 0f,
                                    errorMessage = errMsg,
                                )
                            }
                        }
                        is VoiceSampleExtraction.Success -> {
                            val result = VoiceBiometricMatcher.verifySample(
                                enrolled = profile.enrolledVector,
                                candidate = extraction.vector,
                                sensitivity = profile.sensitivity,
                                customThreshold = profile.matchThreshold,
                            )
                            val prefs = preferencesRepository.preferences.first()
                            val isHindi = prefs.appLanguage == AppLanguage.HINDI
                            if (result.matched) {
                                unauthorizedStrikeCountFlow.value = 0
                                isScreenLockdownActiveFlow.value = false
                                lockdownBannerMessageFlow.value = null
                                verifyUiStateFlow.update {
                                    it.copy(
                                        stage = BiometricCaptureStage.MATCHED,
                                        captureProgress = 1f,
                                        liveMicLevel = 0f,
                                        lastResult = result,
                                        errorMessage = null,
                                        warningStrike = 0,
                                        warningText = null,
                                    )
                                }
                                grantBiometricUnlockWindow(profile.unlockTimeout)
                                val ownerWelcome = OwnerGuardPolicy.buildOwnerUnlockedMessage(isHindi)
                                localRepository.logMessage(
                                    role = MessageRole.ARUSHI,
                                    text = "$ownerWelcome (${result.confidencePercent}%)",
                                    source = ResponseSource.DEVICE_ACTION,
                                    actionTag = "BIOMETRIC VERIFIED",
                                )

                                val queuedAction = pendingProtectedAction
                                if ((queuedAction == null || queuedAction is PendingProtectedAction.TestOnly) && prefs.autoSpeak) {
                                    voiceEngine.speak(ownerWelcome, prefs.speechRate, prefs.voicePitch)
                                }

                                delay(650L)
                                pendingProtectedAction = null
                                verifyUiStateFlow.value = BiometricVerificationUiState()
                                executePendingProtectedAction(queuedAction)
                            } else {
                                val decision = OwnerGuardPolicy.recordUnauthorizedAttempt(
                                    currentStrikes = unauthorizedStrikeCountFlow.value,
                                    maxWarnings = profile.strangerWarningLimit,
                                )
                                unauthorizedStrikeCountFlow.value = decision.strikeCount
                                val warningMsg = OwnerGuardPolicy.buildWarningMessage(decision = decision, isHindi = isHindi)
                                val deniedLog = if (isHindi) {
                                    "वॉइसप्रिंट अस्वीकृत (${result.confidencePercent}% < ${result.thresholdPercent}% आवश्यक) · $warningMsg"
                                } else {
                                    "Voiceprint denied (${result.confidencePercent}% < ${result.thresholdPercent}% required) · $warningMsg"
                                }
                                localRepository.logMessage(
                                    role = MessageRole.ARUSHI,
                                    text = deniedLog,
                                    source = ResponseSource.DEVICE_ACTION,
                                    actionTag = if (decision.shouldLockScreen) "SCREEN LOCK" else "BIOMETRIC DENIED",
                                )
                                if (prefs.autoSpeak) {
                                    voiceEngine.speak(warningMsg, prefs.speechRate, prefs.voicePitch)
                                }

                                if (decision.shouldLockScreen) {
                                    engageScreenLockdown(warningMsg)
                                } else {
                                    verifyUiStateFlow.update {
                                        it.copy(
                                            stage = BiometricCaptureStage.DENIED,
                                            captureProgress = 0f,
                                            liveMicLevel = 0f,
                                            lastResult = result,
                                            errorMessage = null,
                                            warningStrike = decision.strikeCount,
                                            warningText = warningMsg,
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

    private suspend fun executePendingProtectedAction(action: PendingProtectedAction?) {
        when (action) {
            is PendingProtectedAction.VoiceOrTextCommand -> {
                submitCommandInternal(
                    rawText = action.rawText,
                    isVoiceInput = action.isVoiceInput,
                    bypassBiometricGate = true,
                    skipUserLog = true,
                )
            }
            is PendingProtectedAction.ExecuteRoutine -> {
                runRoutineInternal(
                    routineId = action.routineId,
                    isVoiceInput = action.isVoiceInput,
                    bypassBiometricGate = true,
                    logUserTrigger = false,
                )
            }
            PendingProtectedAction.ToggleFlashlightQuick -> executeToggleFlashlightQuickInternal()
            PendingProtectedAction.ClearHistory -> localRepository.clearHistory()
            PendingProtectedAction.DisableBiometricLock -> {
                biometricRepository.setBiometricLockEnabled(false)
                lockBiometricSession()
            }
            PendingProtectedAction.DisableOwnerOnlyMode -> {
                biometricRepository.setOwnerOnlyModeEnabled(false)
            }
            PendingProtectedAction.OpenPinSetup -> {
                val profile = biometricRepository.profile.first()
                pinSetupUiStateFlow.value = PinSetupUiState(
                    isVisible = true,
                    hasExistingPin = profile.hasFallbackPin,
                )
            }
            PendingProtectedAction.ClearFallbackPin -> {
                biometricRepository.clearFallbackPin()
                pinSetupUiStateFlow.value = PinSetupUiState()
            }
            PendingProtectedAction.DeleteVoiceprint -> {
                biometricRepository.clearVoiceprint()
                lockBiometricSession()
            }
            is PendingProtectedAction.UpdateMatchThreshold -> {
                biometricRepository.setMatchThreshold(action.threshold)
            }
            is PendingProtectedAction.UpdateSensitivity -> {
                biometricRepository.setSensitivity(action.sensitivity)
            }
            is PendingProtectedAction.UpdateUnlockTimeout -> {
                biometricRepository.setUnlockTimeout(action.timeout)
                if (action.timeout == SecurityTimeoutOption.EVERY_COMMAND) {
                    lockBiometricSession()
                }
            }
            is PendingProtectedAction.UpdateStrangerWarningLimit -> {
                biometricRepository.setStrangerWarningLimit(action.limit)
            }
            is PendingProtectedAction.UpdateAllowPinOnVoiceFail -> {
                biometricRepository.setAllowPinOnVoiceFail(action.allowed)
            }
            is PendingProtectedAction.UpdateAllowPinWhenOffline -> {
                biometricRepository.setAllowPinWhenOffline(action.allowed)
            }
            PendingProtectedAction.ResetUnauthorizedStrikes -> {
                unauthorizedStrikeCountFlow.value = 0
            }
            is PendingProtectedAction.VerifiedExternalUpdate -> {
                launchExternalUpdateChooser(action.targetUrl)
            }
            PendingProtectedAction.TestOnly,
            null -> Unit
        }
    }

    private fun grantBiometricUnlockWindow(timeout: SecurityTimeoutOption) {
        unlockCountdownJob?.cancel()
        if (timeout == SecurityTimeoutOption.EVERY_COMMAND) {
            unlockedUntilMsFlow.value = 0L
            com.example.widget.WidgetStateStore.setBiometricUnlockedUntil(getApplication(), 0L)
            com.example.widget.ArushiWidgetUpdater.requestUpdate(getApplication())
            return
        }
        if (timeout == SecurityTimeoutOption.UNTIL_LOCKED) {
            unlockedUntilMsFlow.value = Long.MAX_VALUE
            com.example.widget.WidgetStateStore.setBiometricUnlockedUntil(getApplication(), Long.MAX_VALUE)
            com.example.widget.ArushiWidgetUpdater.requestUpdate(getApplication())
            return
        }
        val expiry = System.currentTimeMillis() + timeout.durationMs
        unlockedUntilMsFlow.value = expiry
        com.example.widget.WidgetStateStore.setBiometricUnlockedUntil(getApplication(), expiry)
        com.example.widget.ArushiWidgetUpdater.requestUpdate(getApplication())
        biometricTickerNowMsFlow.value = System.currentTimeMillis()
        unlockCountdownJob = viewModelScope.launch {
            while (System.currentTimeMillis() < unlockedUntilMsFlow.value) {
                biometricTickerNowMsFlow.value = System.currentTimeMillis()
                delay(1_000L)
            }
            biometricTickerNowMsFlow.value = System.currentTimeMillis()
            unlockedUntilMsFlow.value = 0L
            com.example.widget.WidgetStateStore.setBiometricUnlockedUntil(getApplication(), 0L)
            com.example.widget.ArushiWidgetUpdater.requestUpdate(getApplication())
        }
    }

    fun lockBiometricSession() {
        unlockCountdownJob?.cancel()
        unlockCountdownJob = null
        unlockedUntilMsFlow.value = 0L
        unauthorizedStrikeCountFlow.value = 0
        com.example.widget.WidgetStateStore.setBiometricUnlockedUntil(getApplication(), 0L)
        com.example.widget.ArushiWidgetUpdater.requestUpdate(getApplication())
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            if (!enabled && profile.isSecurityArmed && !isSessionUnlockedNow(profile)) {
                val app = getApplication<Application>()
                openVerifyChallenge(
                    action = PendingProtectedAction.DisableBiometricLock,
                    label = app.getString(R.string.bio_toggle_title),
                    preview = app.getString(R.string.bio_toggle_title),
                    profile = profile,
                    warningStrike = unauthorizedStrikeCountFlow.value,
                )
                return@launch
            }
            if (enabled && !profile.isEnrolled) {
                openBiometricEnrollment()
                return@launch
            }
            biometricRepository.setBiometricLockEnabled(enabled)
            if (!enabled) {
                lockBiometricSession()
            } else {
                com.example.widget.ArushiWidgetUpdater.requestUpdate(getApplication())
            }
        }
    }

    fun setOwnerOnlyModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            if (!enabled && profile.isSecurityArmed && !isSessionUnlockedNow(profile)) {
                val app = getApplication<Application>()
                openVerifyChallenge(
                    action = PendingProtectedAction.DisableOwnerOnlyMode,
                    label = app.getString(R.string.bio_owner_only_title),
                    preview = app.getString(R.string.bio_owner_only_title),
                    profile = profile,
                    warningStrike = unauthorizedStrikeCountFlow.value,
                )
                return@launch
            }
            biometricRepository.setOwnerOnlyModeEnabled(enabled)
        }
    }

    fun openPinSetupSheet() {
        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            if (profile.isSecurityArmed && !isSessionUnlockedNow(profile)) {
                val app = getApplication<Application>()
                openVerifyChallenge(
                    action = PendingProtectedAction.OpenPinSetup,
                    label = app.getString(R.string.pin_section_title),
                    preview = app.getString(R.string.pin_setup_sheet_title),
                    profile = profile,
                    warningStrike = unauthorizedStrikeCountFlow.value,
                )
                return@launch
            }
            pinSetupUiStateFlow.value = PinSetupUiState(
                isVisible = true,
                hasExistingPin = profile.hasFallbackPin,
            )
        }
    }

    fun recoverPinViaVoiceprint() {
        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            if (!profile.isEnrolled) {
                openBiometricEnrollment()
                return@launch
            }
            if (profile.isSecurityArmed && !isSessionUnlockedNow(profile)) {
                val app = getApplication<Application>()
                openVerifyChallenge(
                    action = PendingProtectedAction.OpenPinSetup,
                    label = app.getString(R.string.security_pin_recover_voice_btn),
                    preview = app.getString(R.string.pin_setup_sheet_title),
                    profile = profile,
                    warningStrike = unauthorizedStrikeCountFlow.value,
                    startInPinMode = false,
                    allowPinFallback = false,
                )
                return@launch
            }
            pinSetupUiStateFlow.value = PinSetupUiState(
                isVisible = true,
                hasExistingPin = profile.hasFallbackPin,
            )
        }
    }

    fun updatePinSetupInput(pin: String) {
        val clean = pin.filter(Char::isDigit).take(PinSecurityHasher.PIN_LENGTH)
        pinSetupUiStateFlow.update { it.copy(pinInput = clean, errorMessage = null) }
    }

    fun updatePinSetupConfirm(confirm: String) {
        val clean = confirm.filter(Char::isDigit).take(PinSecurityHasher.PIN_LENGTH)
        pinSetupUiStateFlow.update { it.copy(confirmInput = clean, errorMessage = null) }
    }

    fun dismissPinSetupSheet() {
        pinSetupUiStateFlow.value = PinSetupUiState()
    }

    fun saveFallbackPinFromSheet() {
        val current = pinSetupUiStateFlow.value
        val app = getApplication<Application>()
        if (!PinSecurityHasher.isValidPin(current.pinInput)) {
            pinSetupUiStateFlow.update {
                it.copy(errorMessage = app.getString(R.string.pin_setup_err_length))
            }
            return
        }
        if (current.pinInput != current.confirmInput) {
            pinSetupUiStateFlow.update {
                it.copy(errorMessage = app.getString(R.string.pin_setup_err_mismatch))
            }
            return
        }
        viewModelScope.launch {
            biometricRepository.saveFallbackPin(current.pinInput)
            pinSetupUiStateFlow.value = PinSetupUiState()
        }
    }

    fun removeFallbackPin() {
        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            if (profile.isSecurityArmed && !isSessionUnlockedNow(profile)) {
                val app = getApplication<Application>()
                openVerifyChallenge(
                    action = PendingProtectedAction.ClearFallbackPin,
                    label = app.getString(R.string.pin_remove_btn),
                    preview = app.getString(R.string.pin_section_title),
                    profile = profile,
                    warningStrike = unauthorizedStrikeCountFlow.value,
                )
                return@launch
            }
            biometricRepository.clearFallbackPin()
            pinSetupUiStateFlow.value = PinSetupUiState()
        }
    }

    fun deleteVoiceprint() {
        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            if (profile.isSecurityArmed && !isSessionUnlockedNow(profile)) {
                val app = getApplication<Application>()
                openVerifyChallenge(
                    action = PendingProtectedAction.DeleteVoiceprint,
                    label = app.getString(R.string.bio_delete_btn),
                    preview = app.getString(R.string.bio_delete_btn),
                    profile = profile,
                    warningStrike = unauthorizedStrikeCountFlow.value,
                )
                return@launch
            }
            biometricRepository.clearVoiceprint()
            lockBiometricSession()
        }
    }

    fun setBiometricSensitivity(sensitivity: BiometricSensitivity) {
        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            if (profile.isSecurityArmed &&
                !isSessionUnlockedNow(profile) &&
                sensitivity.thresholdScore < profile.matchThreshold
            ) {
                val app = getApplication<Application>()
                openVerifyChallenge(
                    action = PendingProtectedAction.UpdateSensitivity(sensitivity),
                    label = app.getString(R.string.security_threshold_title),
                    preview = app.getString(sensitivity.labelRes),
                    profile = profile,
                    warningStrike = unauthorizedStrikeCountFlow.value,
                )
                return@launch
            }
            biometricRepository.setSensitivity(sensitivity)
        }
    }

    fun setBiometricMatchThreshold(threshold: Float) {
        val clamped = VoiceBiometricMatcher.clampThreshold(threshold)
        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            if (profile.isSecurityArmed &&
                !isSessionUnlockedNow(profile) &&
                clamped < profile.matchThreshold - 0.005f
            ) {
                val app = getApplication<Application>()
                val pct = kotlin.math.round(clamped * 100f).toInt()
                openVerifyChallenge(
                    action = PendingProtectedAction.UpdateMatchThreshold(clamped),
                    label = app.getString(R.string.security_threshold_title),
                    preview = app.getString(R.string.security_threshold_pct, pct),
                    profile = profile,
                    warningStrike = unauthorizedStrikeCountFlow.value,
                )
                return@launch
            }
            biometricRepository.setMatchThreshold(clamped)
        }
    }

    fun setBiometricTimeout(timeout: SecurityTimeoutOption) {
        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            val timeoutRank = when (timeout) {
                SecurityTimeoutOption.EVERY_COMMAND -> 0
                SecurityTimeoutOption.TWO_MINUTES -> 1
                SecurityTimeoutOption.FIVE_MINUTES -> 2
                SecurityTimeoutOption.UNTIL_LOCKED -> 3
            }
            val currentRank = when (profile.unlockTimeout) {
                SecurityTimeoutOption.EVERY_COMMAND -> 0
                SecurityTimeoutOption.TWO_MINUTES -> 1
                SecurityTimeoutOption.FIVE_MINUTES -> 2
                SecurityTimeoutOption.UNTIL_LOCKED -> 3
            }
            if (profile.isSecurityArmed &&
                !isSessionUnlockedNow(profile) &&
                timeoutRank > currentRank
            ) {
                val app = getApplication<Application>()
                openVerifyChallenge(
                    action = PendingProtectedAction.UpdateUnlockTimeout(timeout),
                    label = app.getString(R.string.bio_timeout_label),
                    preview = app.getString(timeout.labelRes),
                    profile = profile,
                    warningStrike = unauthorizedStrikeCountFlow.value,
                )
                return@launch
            }
            biometricRepository.setUnlockTimeout(timeout)
            if (timeout == SecurityTimeoutOption.EVERY_COMMAND) {
                lockBiometricSession()
            }
        }
    }

    fun setStrangerWarningLimit(limit: Int) {
        val clamped = OwnerGuardPolicy.clampWarningLimit(limit)
        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            if (profile.isSecurityArmed &&
                !isSessionUnlockedNow(profile) &&
                clamped > profile.strangerWarningLimit
            ) {
                val app = getApplication<Application>()
                openVerifyChallenge(
                    action = PendingProtectedAction.UpdateStrangerWarningLimit(clamped),
                    label = app.getString(R.string.security_warning_limit_title),
                    preview = app.getString(R.string.security_warning_limit_badge, clamped),
                    profile = profile,
                    warningStrike = unauthorizedStrikeCountFlow.value,
                )
                return@launch
            }
            biometricRepository.setStrangerWarningLimit(clamped)
        }
    }

    fun setAllowPinOnVoiceFail(allowed: Boolean) {
        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            if (profile.isSecurityArmed && !isSessionUnlockedNow(profile) && allowed != profile.allowPinOnVoiceFail) {
                val app = getApplication<Application>()
                openVerifyChallenge(
                    action = PendingProtectedAction.UpdateAllowPinOnVoiceFail(allowed),
                    label = app.getString(R.string.security_pin_on_fail_title),
                    preview = app.getString(R.string.security_pin_on_fail_title),
                    profile = profile,
                    warningStrike = unauthorizedStrikeCountFlow.value,
                )
                return@launch
            }
            biometricRepository.setAllowPinOnVoiceFail(allowed)
        }
    }

    fun setAllowPinWhenOffline(allowed: Boolean) {
        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            if (profile.isSecurityArmed && !isSessionUnlockedNow(profile) && allowed != profile.allowPinWhenOffline) {
                val app = getApplication<Application>()
                openVerifyChallenge(
                    action = PendingProtectedAction.UpdateAllowPinWhenOffline(allowed),
                    label = app.getString(R.string.security_pin_offline_title),
                    preview = app.getString(R.string.security_pin_offline_title),
                    profile = profile,
                    warningStrike = unauthorizedStrikeCountFlow.value,
                )
                return@launch
            }
            biometricRepository.setAllowPinWhenOffline(allowed)
        }
    }

    fun resetUnauthorizedStrikes() {
        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            if (profile.isSecurityArmed && !isSessionUnlockedNow(profile)) {
                val app = getApplication<Application>()
                openVerifyChallenge(
                    action = PendingProtectedAction.ResetUnauthorizedStrikes,
                    label = app.getString(R.string.security_reset_strikes_btn),
                    preview = app.getString(R.string.security_warning_limit_title),
                    profile = profile,
                    warningStrike = unauthorizedStrikeCountFlow.value,
                )
                return@launch
            }
            unauthorizedStrikeCountFlow.value = 0
        }
    }

    fun setHistorySearchQuery(query: String) {
        historyCriteriaFlow.update { it.copy(query = query) }
    }

    fun setHistoryFilterType(filterType: HistoryFilterType) {
        historyCriteriaFlow.update { it.copy(filterType = filterType) }
    }

    fun setHistoryTimeRange(timeRange: HistoryTimeRange) {
        historyCriteriaFlow.update { it.copy(timeRange = timeRange) }
    }

    fun toggleHistorySortOrder() {
        historyCriteriaFlow.update { it.copy(oldestFirst = !it.oldestFirst) }
    }

    fun resetHistoryFilters() {
        historyCriteriaFlow.value = HistorySearchCriteria()
    }

    fun addShortcut(label: String, command: String, iconKey: String) {
        viewModelScope.launch { localRepository.addShortcut(label, command, iconKey) }
    }

    fun updateShortcut(shortcut: QuickShortcutEntity) {
        viewModelScope.launch { localRepository.updateShortcut(shortcut) }
    }

    fun deleteShortcut(id: Long) {
        viewModelScope.launch { localRepository.deleteShortcut(id) }
    }

    fun moveShortcut(id: Long, direction: Int) {
        viewModelScope.launch { localRepository.moveShortcut(id, direction) }
    }

    fun resetDefaultShortcuts() {
        viewModelScope.launch {
            localRepository.resetDefaultShortcuts(uiState.value.preferences.appLanguage)
        }
    }

    // --- Chained Voice Routine Builder & Execution ---

    fun saveRoutine(
        existingId: Long? = null,
        name: String,
        triggerPhrase: String,
        iconKey: String,
        steps: List<RoutineStep>,
    ) {
        viewModelScope.launch {
            localRepository.saveRoutine(
                existingId = existingId,
                name = name,
                triggerPhrase = triggerPhrase,
                iconKey = iconKey,
                steps = steps,
            )
        }
    }

    fun toggleRoutineEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            localRepository.setRoutineEnabled(id, enabled)
        }
    }

    fun deleteRoutine(id: Long) {
        viewModelScope.launch {
            localRepository.deleteRoutine(id)
        }
    }

    fun resetDefaultRoutines() {
        viewModelScope.launch {
            localRepository.resetDefaultRoutines(uiState.value.preferences.appLanguage)
        }
    }

    // --- Daily Plan & Reminders ---

    fun saveReminder(
        existingId: Long? = null,
        title: String,
        timeHour: Int,
        timeMinute: Int,
        repeatDaily: Boolean = true,
        isReminderEnabled: Boolean = true,
        category: String = "Routine",
    ) {
        viewModelScope.launch {
            val saved = localRepository.saveReminder(
                existingId = existingId,
                title = title,
                timeHour = timeHour,
                timeMinute = timeMinute,
                repeatDaily = repeatDaily,
                isReminderEnabled = isReminderEnabled,
                category = category,
            )
            if (saved != null) {
                if (saved.isReminderEnabled && (!saved.isCompleted || saved.repeatDaily)) {
                    DailyReminderScheduler.schedule(getApplication(), saved)
                } else {
                    DailyReminderScheduler.cancel(getApplication(), saved.id)
                }
            }
        }
    }

    fun toggleReminderCompleted(id: Long, completed: Boolean) {
        viewModelScope.launch {
            localRepository.setReminderCompleted(id, completed)
            val updated = localRepository.getReminderById(id)
            if (updated != null) {
                if (updated.isReminderEnabled && (!updated.isCompleted || updated.repeatDaily)) {
                    DailyReminderScheduler.schedule(getApplication(), updated)
                } else {
                    DailyReminderScheduler.cancel(getApplication(), id)
                }
            }
        }
    }

    fun toggleReminderEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            localRepository.setReminderEnabled(id, enabled)
            val updated = localRepository.getReminderById(id)
            if (updated != null) {
                if (enabled) {
                    DailyReminderScheduler.schedule(getApplication(), updated)
                } else {
                    DailyReminderScheduler.cancel(getApplication(), id)
                }
            }
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch {
            DailyReminderScheduler.cancel(getApplication(), id)
            localRepository.deleteReminder(id)
        }
    }

    fun resetDailyPlanDay() {
        viewModelScope.launch {
            localRepository.resetDailyPlanCompletion()
            localRepository.getAllRemindersOnce().forEach { reminder ->
                if (reminder.isReminderEnabled) {
                    DailyReminderScheduler.schedule(getApplication(), reminder)
                }
            }
        }
    }

    fun cancelRunningRoutine() {
        routineCancelRequested = true
    }

    fun runRoutine(routineId: Long) {
        if (isProcessing.value) return
        viewModelScope.launch {
            runRoutineInternal(
                routineId = routineId,
                isVoiceInput = false,
                bypassBiometricGate = false,
                logUserTrigger = true,
            )
        }
    }

    private suspend fun runRoutineInternal(
        routineId: Long,
        isVoiceInput: Boolean,
        bypassBiometricGate: Boolean,
        logUserTrigger: Boolean,
    ) {
        val routine = localRepository.getRoutineById(routineId) ?: return
        if (isProcessing.value) return
        voiceEngine.clearError()
        aiErrorMessage.value = null
        streamingReplyText.value = null
        isProcessing.value = true
        val startedAtMs = System.currentTimeMillis()
        try {
            val recentHistorySnapshot = localRepository.messages.first()
            if (logUserTrigger) {
                localRepository.logMessage(
                    role = MessageRole.USER,
                    text = routine.triggerPhrase,
                    source = ResponseSource.USER_INPUT,
                    actionTag = "ROUTINE",
                )
            }
            executeRoutineInternal(
                routine = routine,
                isVoiceInput = isVoiceInput,
                bypassBiometricGate = bypassBiometricGate,
                recentHistorySnapshot = recentHistorySnapshot,
                commandStartedAtMs = startedAtMs,
            )
        } finally {
            streamingReplyText.value = null
            isProcessing.value = false
        }
    }

    private suspend fun executeRoutineInternal(
        routine: VoiceRoutineEntity,
        isVoiceInput: Boolean,
        bypassBiometricGate: Boolean,
        recentHistorySnapshot: List<ChatMessageEntity>,
        commandStartedAtMs: Long,
    ) {
        val prefs = preferencesRepository.preferences.first()
        val profile = biometricRepository.profile.first()
        val isHindi = prefs.appLanguage == AppLanguage.HINDI
        val steps = RoutineEngineLogic.decodeSteps(routine.stepsJson)

        if (steps.isEmpty()) {
            val emptyReply = if (isHindi) {
                "रूटीन \"${routine.name}\" में कोई चरण नहीं है।"
            } else {
                "Routine \"${routine.name}\" has no steps configured."
            }
            localRepository.logMessage(
                role = MessageRole.ARUSHI,
                text = emptyReply,
                source = ResponseSource.DEVICE_ACTION,
                actionTag = "ROUTINE",
            )
            if (prefs.autoSpeak) {
                voiceEngine.speak(emptyReply, prefs.speechRate, prefs.voicePitch)
            } else {
                voiceEngine.rearmHandsFreeAfterCommandIfNotSpeaking()
            }
            return
        }

        val sensitiveMatches = RoutineEngineLogic.findSensitiveMatches(steps)
        val shouldGateRoutine = OwnerGuardPolicy.shouldGateCommand(
            isSecurityArmed = profile.isSecurityArmed,
            ownerOnlyModeEnabled = profile.ownerOnlyModeEnabled,
            isSessionUnlocked = isSessionUnlockedNow(profile),
            bypassBiometricGate = bypassBiometricGate,
            isSensitiveCommand = sensitiveMatches.isNotEmpty(),
            isSecurityUtilityCommand = false,
        )
        if (shouldGateRoutine) {
            val firstSensitive = sensitiveMatches.firstOrNull()
            val challengeLabel = if (firstSensitive != null) {
                val label = if (isHindi) firstSensitive.labelHi else firstSensitive.labelEn
                "${routine.name} · $label"
            } else {
                routine.name
            }
            handleUnauthorizedCommandAttempt(
                action = PendingProtectedAction.ExecuteRoutine(routine.id, isVoiceInput),
                label = challengeLabel,
                preview = steps.joinToString(" -> ") { it.commandText },
                profile = profile,
                prefs = prefs,
                startedAtMs = commandStartedAtMs,
            )
            return
        }

        routineCancelRequested = false
        val stepSummaries = mutableListOf<String>()
        var ranAiStepOnline = false

        try {
            for ((index, step) in steps.withIndex()) {
                if (routineCancelRequested) {
                    stepSummaries.add(
                        if (isHindi) {
                            "${index + 1}. रद्द किया गया"
                        } else {
                            "${index + 1}. Cancelled by user"
                        }
                    )
                    break
                }

                routineExecutionProgressFlow.value = RoutineExecutionProgress(
                    routineId = routine.id,
                    routineName = routine.name,
                    currentStepIndex = index,
                    totalSteps = steps.size,
                    currentStepCommand = step.commandText,
                    currentStepType = step.type,
                )

                val stepReply = when (step.type) {
                    RoutineStepType.DEVICE_COMMAND -> {
                        when (val deviceRes = commandEngine.tryExecuteCommand(step.commandText, prefs.appLanguage)) {
                            is CommandHandlingResult.Handled -> {
                                telemetryFlow.value = commandEngine.readTelemetry()
                                deviceRes.replyText
                            }
                            CommandHandlingResult.NotDeviceCommand -> {
                                if (isHindi) {
                                    "डिवाइस कमांड पहचाना नहीं गया: \"${step.commandText}\""
                                } else {
                                    "Unrecognized offline device command: \"${step.commandText}\""
                                }
                            }
                        }
                    }

                    RoutineStepType.AI_QUERY -> {
                        val liveTelemetry = commandEngine.readTelemetry()
                        telemetryFlow.value = liveTelemetry
                        if (liveTelemetry.isOffline) {
                            if (isHindi) {
                                "ऑफ़लाइन: AI प्रश्न छोड़ा गया (${step.commandText})।"
                            } else {
                                "Offline: skipped AI query (\"${step.commandText}\")."
                            }
                        } else {
                            try {
                                val recentNotes = localRepository.getRecentNotes(4).map { it.content }
                                val aiReply = aiRepository.streamReply(
                                    prompt = step.commandText,
                                    persona = prefs.personaStyle,
                                    appLanguage = prefs.appLanguage,
                                    telemetrySummary = liveTelemetry.shortSummary(),
                                    recentNotes = recentNotes,
                                    recentHistory = recentHistorySnapshot,
                                    onPartialText = { partial ->
                                        streamingReplyText.value = "[${routine.name} · ${index + 1}/${steps.size}] $partial"
                                    },
                                    femaleAssistantMode = prefs.isNewFemaleAssistant,
                                    assistantName = prefs.assistantName,
                                    personalityPrompt = prefs.personalityPrompt,
                                )
                                streamingReplyText.value = null
                                ranAiStepOnline = true
                                aiReply.text
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                streamingReplyText.value = null
                                Log.e(TAG, "AI step failed in routine ${routine.name}", e)
                                if (isHindi) {
                                    "AI चरण त्रुटि: ${e.localizedMessage ?: "नेटवर्क त्रुटि"}"
                                } else {
                                    "AI step failed: ${e.localizedMessage ?: "network error"}"
                                }
                            }
                        }
                    }
                }

                val stepTag = when (step.type) {
                    RoutineStepType.DEVICE_COMMAND -> if (isHindi) "डिवाइस" else "Device"
                    RoutineStepType.AI_QUERY -> "AI"
                }
                stepSummaries.add("${index + 1}. [$stepTag] $stepReply")

                if (index < steps.lastIndex && step.delayAfterMs > 0L && !routineCancelRequested) {
                    delay(step.delayAfterMs.coerceIn(0L, 10_000L))
                }
            }

            localRepository.markRoutineRan(routine.id)
            val elapsedMs = (System.currentTimeMillis() - commandStartedAtMs).coerceAtLeast(1L)

            val header = if (isHindi) {
                if (routineCancelRequested) {
                    "रूटीन \"${routine.name}\" आंशिक रूप से रोका गया:"
                } else {
                    "रूटीन \"${routine.name}\" पूर्ण (${steps.size} चरण):"
                }
            } else {
                if (routineCancelRequested) {
                    "Routine \"${routine.name}\" stopped early:"
                } else {
                    "Routine \"${routine.name}\" complete (${steps.size} steps):"
                }
            }

            val fullReport = "$header\n${stepSummaries.joinToString("\n")}"
            localRepository.logMessage(
                role = MessageRole.ARUSHI,
                text = fullReport,
                source = if (ranAiStepOnline) ResponseSource.GEMINI_AI else ResponseSource.DEVICE_ACTION,
                actionTag = "ROUTINE · ${routine.name.uppercase()}",
                responseTimeMs = elapsedMs,
            )

            if (prefs.effectiveAutoSpeak) {
                voiceEngine.speak(
                    rawText = fullReport,
                    rate = prefs.speechRate,
                    pitch = prefs.voicePitch,
                )
            } else {
                voiceEngine.rearmHandsFreeAfterCommandIfNotSpeaking()
            }
        } finally {
            routineExecutionProgressFlow.value = null
            routineCancelRequested = false
            streamingReplyText.value = null
        }
    }

    fun setNewFeatureNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNewFeatureNotificationsEnabled(enabled) }
    }

    fun setAppUpdateNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAppUpdateNotificationsEnabled(enabled) }
    }

    fun setImportantAnnouncementsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setImportantAnnouncementsEnabled(enabled) }
    }

    fun saveUpdateFeedConfig(feedUrl: String, intervalHours: Int) {
        viewModelScope.launch {
            val cleanUrl = UpdateEvaluationPolicy.normalizeHttpsFeedUrl(feedUrl)
            if (cleanUrl.isNotEmpty() && !UpdateEvaluationPolicy.isValidRemoteFeedUrl(cleanUrl)) {
                adminActionMessageFlow.value = getApplication<Application>().getString(R.string.admin_feed_https_invalid)
                return@launch
            }
            preferencesRepository.setUpdateFeedUrl(cleanUrl)
            preferencesRepository.setUpdateCheckIntervalHours(intervalHours)
            UpdateCheckScheduler.schedulePeriodicChecks(getApplication(), intervalHours)
            adminActionMessageFlow.value = if (cleanUrl.isNotEmpty()) {
                getApplication<Application>().getString(
                    R.string.update_status_feed_saved,
                    intervalHours,
                )
            } else {
                getApplication<Application>().getString(R.string.update_status_feed_cleared)
            }
            checkForUpdatesNow()
        }
    }

    fun refreshPlayUpdateState() {
        viewModelScope.launch {
            playProbeResultFlow.value = PlayInAppUpdateChecker.probePlayStore(getApplication())
        }
    }

    fun checkForUpdatesIfStale() {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            if (UpdateEvaluationPolicy.shouldAutoCheckOnResume(prefs.lastUpdateCheckedAtMs)) {
                checkForUpdatesNow(silent = true)
            } else {
                refreshPlayUpdateState()
            }
        }
    }

    fun checkForUpdatesNow(silent: Boolean = false) {
        if (isCheckingUpdatesFlow.value) return
        viewModelScope.launch {
            isCheckingUpdatesFlow.value = true
            if (!silent) {
                updateStatusMessageFlow.value = null
            }
            try {
                val summary = updateRepository.checkForUpdates()
                playProbeResultFlow.value = summary.playProbeResult
                if (!silent) {
                    val app = getApplication<Application>()
                    val activeCandidate = summary.evaluation.activeVersionUpdate
                        ?: summary.evaluation.activeSecurityBanner
                        ?: summary.evaluation.activeNewFeatureBanner
                    updateStatusMessageFlow.value = when {
                        !summary.remoteError.isNullOrBlank() -> summary.remoteError
                        activeCandidate != null -> app.getString(R.string.update_status_found, activeCandidate.title)
                        !summary.hasRemoteFeedConfigured &&
                            summary.playProbeResult is PlayUpdateProbeResult.Unavailable ->
                            app.getString(R.string.update_status_up_to_date_no_feed, BuildConfig.VERSION_NAME)
                        else -> app.getString(R.string.update_status_up_to_date, BuildConfig.VERSION_NAME)
                    }
                }
            } finally {
                isCheckingUpdatesFlow.value = false
            }
        }
    }

    fun snoozeUpdatePrompt(item: UpdateReleaseItem) {
        viewModelScope.launch { updateRepository.snoozeUpdate(item) }
    }

    fun dismissUpdateBanner(item: UpdateReleaseItem) {
        viewModelScope.launch { updateRepository.dismissBanner(item) }
    }

    fun openUpdateUrl(item: UpdateReleaseItem) {
        val app = getApplication<Application>()
        val externalUrl = UpdateEvaluationPolicy.resolveExternalUpdateUrl(item, app.packageName)
        launchVerifiedExternalUpdate(item = item, customUrl = externalUrl)
    }

    fun launchVerifiedExternalUpdate(item: UpdateReleaseItem, customUrl: String) {
        val app = getApplication<Application>()
        val candidate = customUrl.trim().ifBlank {
            UpdateEvaluationPolicy.resolveExternalUpdateUrl(item, app.packageName)
        }
        val normalizedUrl = UpdateEvaluationPolicy.normalizeHttpsFeedUrl(candidate)
        if (!UpdateEvaluationPolicy.isValidRemoteFeedUrl(normalizedUrl)) {
            Toast.makeText(
                app,
                app.getString(R.string.update_verify_need_https_err),
                Toast.LENGTH_SHORT,
            ).show()
            return
        }
        val report = UpdateEvaluationPolicy.verifyUpdateRelease(
            item = item,
            installedVersionCode = BuildConfig.VERSION_CODE,
            targetUrl = normalizedUrl,
            requiresOwnerVerification = false,
            isOwnerVerified = true,
        )
        if (!report.canProceed) {
            Toast.makeText(
                app,
                app.getString(R.string.update_verify_downgrade_err),
                Toast.LENGTH_SHORT,
            ).show()
            return
        }

        viewModelScope.launch {
            val profile = biometricRepository.profile.first()
            val needsOwnerChallenge = (profile.isEnrolled || profile.hasFallbackPin) &&
                !isSessionUnlockedNow(profile)
            if (needsOwnerChallenge) {
                val hostLabel = runCatching { Uri.parse(normalizedUrl).host }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: normalizedUrl
                openVerifyChallenge(
                    action = PendingProtectedAction.VerifiedExternalUpdate(normalizedUrl),
                    label = app.getString(R.string.update_verify_challenge_label),
                    preview = hostLabel,
                    profile = profile,
                    warningStrike = 0,
                )
            } else {
                launchExternalUpdateChooser(normalizedUrl)
            }
        }
    }

    private fun launchExternalUpdateChooser(httpsUrl: String) {
        if (!UpdateEvaluationPolicy.isValidRemoteFeedUrl(httpsUrl)) return
        val app = getApplication<Application>()
        val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(httpsUrl))
        val chooserIntent = Intent.createChooser(
            viewIntent,
            app.getString(R.string.update_chooser_title),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { app.startActivity(chooserIntent) }.onFailure {
            Toast.makeText(
                app,
                app.getString(R.string.update_link_open_error),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun publishAdminUpdate(
        type: UpdateNotificationType,
        title: String,
        description: String,
        versionCode: Int,
        versionName: String,
        downloadUrl: String,
        isImportantSecurity: Boolean,
    ) {
        viewModelScope.launch {
            val result = updateRepository.publishAnnouncement(
                type = type,
                title = title,
                description = description,
                versionCode = versionCode,
                versionName = versionName,
                downloadUrl = downloadUrl,
                isImportantSecurity = isImportantSecurity,
            )
            result.onSuccess { saved ->
                adminActionMessageFlow.value = getApplication<Application>().getString(
                    R.string.update_status_published,
                    saved.title,
                )
            }.onFailure { err ->
                adminActionMessageFlow.value = err.localizedMessage
            }
        }
    }

    fun notifyAnnouncementAgain(item: UpdateReleaseItem) {
        viewModelScope.launch {
            val posted = updateRepository.notifyAgain(item)
            val app = getApplication<Application>()
            adminActionMessageFlow.value = if (posted) {
                app.getString(R.string.update_status_published, item.title)
            } else {
                app.getString(R.string.update_perm_missing_note)
            }
        }
    }

    fun deleteAnnouncement(id: Long) {
        viewModelScope.launch { updateRepository.deleteAnnouncement(id) }
    }

    suspend fun exportUpdateManifestJson(): String = updateRepository.exportManifestJson()

    fun selectCreativeKind(kind: EntertainmentKind) {
        val defaultCat = CreativeEntertainmentCatalog.defaultCategoryFor(kind)
        _creativeUiState.update { current ->
            val nextEntry = CreativeEntertainmentCatalog.pickNextEntry(
                kind = kind,
                category = defaultCat,
                language = current.contentLanguage,
                currentEntryId = null,
            )
            current.copy(
                selectedKind = kind,
                selectedCategory = defaultCat,
                activeEntry = nextEntry,
                statusNotice = null,
            )
        }
    }

    fun selectCreativeCategory(category: CreativeCategory) {
        _creativeUiState.update { current ->
            val nextEntry = CreativeEntertainmentCatalog.pickNextEntry(
                kind = category.kind,
                category = category,
                language = current.contentLanguage,
                currentEntryId = null,
            )
            current.copy(
                selectedKind = category.kind,
                selectedCategory = category,
                activeEntry = nextEntry,
                statusNotice = null,
            )
        }
    }

    fun setCreativeLanguage(language: AppLanguage) {
        _creativeUiState.update { current ->
            val nextEntry = CreativeEntertainmentCatalog.pickNextEntry(
                kind = current.selectedKind,
                category = current.selectedCategory,
                language = language,
                currentEntryId = null,
            )
            current.copy(
                contentLanguage = language,
                activeEntry = nextEntry,
                statusNotice = null,
            )
        }
    }

    fun updateCreativeCustomTopic(topic: String) {
        _creativeUiState.update { it.copy(customTopic = topic) }
    }

    fun toggleCreativeAutoSpeak() {
        _creativeUiState.update { it.copy(autoSpeakGenerated = !it.autoSpeakGenerated) }
    }

    fun dismissCreativeNotice() {
        _creativeUiState.update { it.copy(statusNotice = null) }
    }

    fun selectPreloadedCreativeEntry(entry: CreativeEntry) {
        _creativeUiState.update {
            it.copy(
                selectedKind = entry.kind,
                selectedCategory = entry.category,
                contentLanguage = entry.language,
                activeEntry = entry,
                statusNotice = null,
            )
        }
    }

    fun nextPreloadedCreativeEntry() {
        _creativeUiState.update { current ->
            val nextEntry = CreativeEntertainmentCatalog.pickNextEntry(
                kind = current.selectedKind,
                category = current.selectedCategory,
                language = current.contentLanguage,
                currentEntryId = current.activeEntry?.id,
            )
            current.copy(
                activeEntry = nextEntry ?: current.activeEntry,
                statusNotice = null,
            )
        }
    }

    fun saveCreativeEntryToNotes(entry: CreativeEntry) {
        viewModelScope.launch {
            val categoryLabel = entry.category.labelFor(entry.language)
            localRepository.saveNote(
                title = entry.title,
                content = entry.content,
                category = "${entry.kind.name} · $categoryLabel",
            )
            val app = getApplication<Application>()
            val notice = app.getString(R.string.creative_saved_to_notes_msg)
            _creativeUiState.update { it.copy(statusNotice = notice) }
        }
    }

    fun generateCreativeWithAi() {
        val snapshot = _creativeUiState.value
        if (snapshot.isGenerating) return

        creativeGenerationJob?.cancel()
        creativeGenerationJob = viewModelScope.launch {
            val app = getApplication<Application>()
            val prefs = preferencesRepository.preferences.first()
            val telemetry = commandEngine.readTelemetry()
            telemetryFlow.value = telemetry

            if (telemetry.isOffline) {
                val fallback = CreativeEntertainmentCatalog.pickNextEntry(
                    kind = snapshot.selectedKind,
                    category = snapshot.selectedCategory,
                    language = snapshot.contentLanguage,
                    currentEntryId = snapshot.activeEntry?.id,
                )
                _creativeUiState.update {
                    it.copy(
                        activeEntry = fallback ?: it.activeEntry,
                        isGenerating = false,
                        streamingText = null,
                        statusNotice = app.getString(R.string.creative_offline_fallback_msg),
                    )
                }
                return@launch
            }

            _creativeUiState.update {
                it.copy(
                    isGenerating = true,
                    streamingText = "",
                    statusNotice = null,
                )
            }

            val prompt = CreativeEntertainmentCatalog.buildGenerationPrompt(
                kind = snapshot.selectedKind,
                category = snapshot.selectedCategory,
                language = snapshot.contentLanguage,
                customTopic = snapshot.customTopic,
            )

            val startedAtMs = System.currentTimeMillis()
            val aiResult = try {
                val notes = localRepository.getRecentNotes(3).map { it.content }
                aiRepository.streamReply(
                    prompt = prompt,
                    persona = prefs.personaStyle,
                    appLanguage = snapshot.contentLanguage,
                    telemetrySummary = telemetry.shortSummary(),
                    recentNotes = notes,
                    recentHistory = emptyList(),
                    onPartialText = { partial ->
                        _creativeUiState.update { it.copy(streamingText = partial) }
                    },
                    femaleAssistantMode = prefs.isNewFemaleAssistant,
                    assistantName = prefs.assistantName,
                    personalityPrompt = prefs.personalityPrompt,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Creative AI generation failed, falling back to pre-loaded entry", e)
                null
            }

            if (aiResult != null && aiResult.text.isNotBlank()) {
                val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)
                val cleanTitle = snapshot.customTopic.trim().ifEmpty {
                    snapshot.selectedCategory.labelFor(snapshot.contentLanguage)
                }
                val generated = CreativeEntry(
                    id = "ai_${System.currentTimeMillis()}",
                    kind = snapshot.selectedKind,
                    category = snapshot.selectedCategory,
                    language = snapshot.contentLanguage,
                    title = cleanTitle,
                    content = aiResult.text.trim(),
                    isAiGenerated = true,
                )
                localRepository.logMessage(
                    role = MessageRole.ARUSHI,
                    text = generated.content,
                    source = ResponseSource.GEMINI_AI,
                    actionTag = EntertainmentAssistant.actionTagFor(snapshot.selectedKind),
                    responseTimeMs = elapsedMs,
                )
                _creativeUiState.update {
                    it.copy(
                        activeEntry = generated,
                        isGenerating = false,
                        streamingText = null,
                    )
                }
                if (_creativeUiState.value.autoSpeakGenerated) {
                    voiceEngine.speak(
                        rawText = generated.content,
                        rate = prefs.speechRate,
                        pitch = prefs.voicePitch,
                        volume = prefs.voiceVolume,
                    )
                }
            } else {
                val fallback = CreativeEntertainmentCatalog.pickNextEntry(
                    kind = snapshot.selectedKind,
                    category = snapshot.selectedCategory,
                    language = snapshot.contentLanguage,
                    currentEntryId = snapshot.activeEntry?.id,
                )
                _creativeUiState.update {
                    it.copy(
                        activeEntry = fallback ?: it.activeEntry,
                        isGenerating = false,
                        streamingText = null,
                        statusNotice = app.getString(R.string.creative_ai_fallback_msg),
                    )
                }
            }
        }
    }

    override fun onCleared() {
        WakeWordServiceCoordinator.setUiObserverActive(false)
        super.onCleared()
        creativeGenerationJob?.cancel()
        biometricJob?.cancel()
        unlockCountdownJob?.cancel()
        voiceEngine.release()
    }
}
