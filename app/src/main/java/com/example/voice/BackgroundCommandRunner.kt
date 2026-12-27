package com.example.voice

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ai.ArushiAiRepository
import com.example.data.ai.FirebaseArushiAiRepository
import com.example.data.local.ArushiDatabase
import com.example.data.local.ArushiLocalRepository
import com.example.data.local.MessageRole
import com.example.data.local.ResponseSource
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.VoiceBiometricRepository
import com.example.data.preferences.VoicePreferences
import com.example.data.preferences.VoicePreferencesRepository
import com.example.device.CommandHandlingResult
import com.example.device.DeviceCommandEngine
import com.example.device.EntertainmentAssistant
import com.example.device.EntertainmentIntent
import com.example.device.OfflineCommand
import com.example.device.OfflineCommandParser
import com.example.security.OwnerGuardPolicy
import com.example.security.SensitiveCommandClassifier
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID

data class BackgroundExecutionOutcome(
    val replyText: String,
    val actionTag: String,
    val shouldKeepConversationOpen: Boolean = false,
)

class BackgroundCommandRunner(context: Context) {
    private val appContext = context.applicationContext
    private val database by lazy { ArushiDatabase.getInstance(appContext) }
    private val localRepository by lazy {
        ArushiLocalRepository(
            chatMessageDao = database.chatMessageDao(),
            memoryNoteDao = database.memoryNoteDao(),
            quickShortcutDao = database.quickShortcutDao(),
            voiceRoutineDao = database.voiceRoutineDao(),
        )
    }
    private val preferencesRepository by lazy { VoicePreferencesRepository(appContext) }
    private val biometricRepository by lazy { VoiceBiometricRepository(appContext) }
    private val commandEngine by lazy { DeviceCommandEngine(appContext, localRepository) }
    private val aiRepository: ArushiAiRepository by lazy { FirebaseArushiAiRepository() }

    @Volatile
    private var tts: TextToSpeech? = null
    @Volatile
    private var isTtsInitialized: Boolean = false
    @Volatile
    private var ttsReadyDeferred: CompletableDeferred<Boolean>? = null
    @Volatile
    private var beforeSpeakCallback: (() -> Unit)? = null
    private val ttsInitLock = Any()

    fun setOnBeforeSpeakListener(listener: (() -> Unit)?) {
        beforeSpeakCallback = listener
    }

    private suspend fun ensureTtsReady(
        language: AppLanguage,
        preferFemaleVoice: Boolean = true,
        preferredVoiceName: String? = null,
        textHint: String? = null,
    ): Boolean {
        val current = tts
        if (current != null && isTtsInitialized) {
            applyVoiceAndLanguage(current, language, preferFemaleVoice, preferredVoiceName, textHint)
            return true
        }

        val deferred = synchronized(ttsInitLock) {
            ttsReadyDeferred ?: CompletableDeferred<Boolean>().also { created ->
                ttsReadyDeferred = created
                runCatching {
                    lateinit var engine: TextToSpeech
                    engine = TextToSpeech(appContext) { status ->
                        if (status == TextToSpeech.SUCCESS) {
                            val attrs = AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                            runCatching { engine.setAudioAttributes(attrs) }
                            tts = engine
                            isTtsInitialized = true
                            created.complete(true)
                        } else {
                            isTtsInitialized = false
                            created.complete(false)
                        }
                    }
                }.onFailure {
                    isTtsInitialized = false
                    created.complete(false)
                }
            }
        }

        val ready = withTimeoutOrNull(2_000L) { deferred.await() } ?: false
        if (ready) {
            tts?.let { applyVoiceAndLanguage(it, language, preferFemaleVoice, preferredVoiceName, textHint) }
        }
        return ready
    }

    private fun applyVoiceAndLanguage(
        engine: TextToSpeech,
        language: AppLanguage,
        preferFemaleVoice: Boolean,
        preferredVoiceName: String?,
        textHint: String? = null,
    ) {
        val targetLangCode = if (!textHint.isNullOrBlank()) {
            VoiceAnnouncementFormatter.detectUtteranceLanguageCode(textHint, language)
        } else {
            language.languageCode
        }
        val tag = if (targetLangCode == AppLanguage.HINDI.languageCode) {
            AppLanguage.HINDI.recognitionTag
        } else {
            AppLanguage.ENGLISH.recognitionTag
        }
        val locale = Locale.forLanguageTag(tag)
        runCatching { engine.setLanguage(locale) }
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        if (!preferredVoiceName.isNullOrBlank()) {
            val match = voices.firstOrNull { it.name == preferredVoiceName }
            if (match != null) {
                runCatching { engine.voice = match }
                return
            }
        }
        val bestVoice = voices.maxByOrNull { v ->
            VoiceAnnouncementFormatter.scoreTtsVoice(
                name = v.name,
                localeLanguage = v.locale.language,
                localeCountry = v.locale.country,
                isNetworkRequired = v.isNetworkConnectionRequired,
                quality = v.quality,
                targetLanguageCode = targetLangCode,
                preferFemale = preferFemaleVoice,
            )
        }
        if (bestVoice != null) {
            runCatching { engine.voice = bestVoice }
        }
    }

    suspend fun speakAndAwaitCompletion(
        rawText: String,
        language: AppLanguage,
        rate: Float,
        pitch: Float,
        volume: Float = VoiceSynthesisConfig.DEFAULT_VOICE_VOLUME,
        preferFemaleVoice: Boolean = true,
        preferredVoiceName: String? = null,
    ) {
        val clean = cleanForSpeech(rawText)
        if (clean.isBlank()) return
        beforeSpeakCallback?.invoke()
        if (!ensureTtsReady(language, preferFemaleVoice, preferredVoiceName, textHint = clean)) return
        val engine = tts ?: return

        val completion = CompletableDeferred<Unit>()
        val utteranceId = UUID.randomUUID().toString()
        val speechTimeoutMs = (clean.length * 110L).coerceIn(18_000L, 45_000L)

        withContext(Dispatchers.Main.immediate) {
            engine.setOnUtteranceProgressListener(
                object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) {
                        if (id == utteranceId && !completion.isCompleted) {
                            completion.complete(Unit)
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {
                        if (id == utteranceId && !completion.isCompleted) {
                            completion.complete(Unit)
                        }
                    }

                    override fun onError(id: String?, errorCode: Int) {
                        if (id == utteranceId && !completion.isCompleted) {
                            completion.complete(Unit)
                        }
                    }
                },
            )
            runCatching {
                engine.setSpeechRate(VoiceSynthesisConfig.clampSpeechRate(rate))
                engine.setPitch(VoiceSynthesisConfig.clampVoicePitch(pitch))
                val maxLen = TextToSpeech.getMaxSpeechInputLength().coerceAtMost(3500)
                val truncated = if (clean.length > maxLen) clean.take(maxLen) else clean
                val params = Bundle().apply {
                    putFloat(
                        TextToSpeech.Engine.KEY_PARAM_VOLUME,
                        VoiceSynthesisConfig.clampVoiceVolume(volume),
                    )
                }
                val res = engine.speak(truncated, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
                if (res != TextToSpeech.SUCCESS) {
                    completion.complete(Unit)
                }
            }.onFailure {
                completion.complete(Unit)
            }
        }

        withTimeoutOrNull(speechTimeoutMs) { completion.await() }
    }

    suspend fun speakNotUnderstood(config: KeepAliveConfig) {
        if (!config.effectiveAutoSpeak) return
        val prompt = VoiceAnnouncementFormatter.formatNotUnderstood(config.resolvedLanguage)
        speakAndAwaitCompletion(
            rawText = prompt,
            language = config.resolvedLanguage,
            rate = config.speechRate,
            pitch = config.voicePitch,
            volume = config.voiceVolume,
            preferFemaleVoice = config.effectivePreferFemaleVoice,
            preferredVoiceName = config.preferredVoiceName,
        )
    }

    suspend fun executeCommand(rawCommand: String): BackgroundExecutionOutcome {
        val cleaned = rawCommand.trim()
        val prefs = preferencesRepository.preferences.first()
        val isHindi = prefs.appLanguage == AppLanguage.HINDI
        if (cleaned.isBlank()) {
            val prompt = VoiceAnnouncementFormatter.formatNotUnderstood(prefs.appLanguage)
            if (prefs.effectiveAutoSpeak) {
                speakAndAwaitCompletion(
                    rawText = prompt,
                    language = prefs.appLanguage,
                    rate = prefs.speechRate,
                    pitch = prefs.voicePitch,
                    volume = prefs.voiceVolume,
                    preferFemaleVoice = prefs.effectivePreferFemaleVoice,
                    preferredVoiceName = prefs.preferredVoiceName,
                )
            }
            return BackgroundExecutionOutcome(
                replyText = prompt,
                actionTag = "BACKGROUND",
            )
        }

        val bioProfile = biometricRepository.profile.first()
        val securityUtility = SensitiveCommandClassifier.parseSecurityUtilityCommand(cleaned)
        val sensitiveMatch = SensitiveCommandClassifier.classify(cleaned)

        val shouldGate = OwnerGuardPolicy.shouldGateCommand(
            isSecurityArmed = bioProfile.isSecurityArmed,
            ownerOnlyModeEnabled = bioProfile.ownerOnlyModeEnabled,
            isSessionUnlocked = false,
            bypassBiometricGate = false,
            isSensitiveCommand = sensitiveMatch != null,
            isSecurityUtilityCommand = securityUtility != null,
        )

        if (shouldGate) {
            val gateReply = if (isHindi) {
                "सुरक्षा लॉक सक्रिय है। कृपया अरुशी खोलकर अपनी आवाज़ या 4-अंकीय पिन से अनलॉक करें।"
            } else {
                "Security vault is armed. Open Arushi to verify owner voice or PIN before running this command."
            }
            val openAppIntent = Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            postBackgroundActionNotification(
                title = appContext.getString(R.string.bg_action_unlock_title),
                body = gateReply,
                targetIntent = openAppIntent,
            )
            if (prefs.effectiveAutoSpeak) {
                speakAndAwaitCompletion(
                    rawText = gateReply,
                    language = prefs.appLanguage,
                    rate = prefs.speechRate,
                    pitch = prefs.voicePitch,
                    volume = prefs.voiceVolume,
                    preferFemaleVoice = prefs.effectivePreferFemaleVoice,
                    preferredVoiceName = prefs.preferredVoiceName,
                )
            }
            return BackgroundExecutionOutcome(gateReply, "SECURITY LOCKED")
        }

        localRepository.logMessage(
            role = MessageRole.USER,
            text = cleaned,
            source = ResponseSource.USER_INPUT,
        )

        val entertainment = EntertainmentAssistant.detect(cleaned, prefs.appLanguage)
        if (entertainment != null) {
            val entOutcome = executeEntertainmentInBackground(entertainment, prefs)
            if (prefs.effectiveAutoSpeak) {
                speakAndAwaitCompletion(
                    rawText = entOutcome.replyText,
                    language = prefs.appLanguage,
                    rate = prefs.speechRate,
                    pitch = prefs.voicePitch,
                    volume = prefs.voiceVolume,
                    preferFemaleVoice = prefs.effectivePreferFemaleVoice,
                    preferredVoiceName = prefs.preferredVoiceName,
                )
            }
            return entOutcome
        }

        // Pre-execution announcement: speak before launching apps or executing device controls
        val preAppLabel = commandEngine.resolveAppLaunchTargetLabel(cleaned, prefs.appLanguage)
        val parsedControl = OfflineCommandParser.parseControlCommand(cleaned)
        val isPreAcknowledgedDeviceAction = preAppLabel == null && (
            parsedControl is OfflineCommand.Volume ||
                parsedControl is OfflineCommand.Flashlight ||
                parsedControl is OfflineCommand.Wifi ||
                parsedControl == OfflineCommand.Bluetooth ||
                parsedControl is OfflineCommand.PlayMusic ||
                parsedControl is OfflineCommand.SendMessage
            )

        if (prefs.effectiveAutoSpeak) {
            when {
                preAppLabel != null && prefs.appLaunchAnnouncementEnabled -> {
                    val preMsg = VoiceAnnouncementFormatter.formatAppBeforeLaunch(preAppLabel, prefs.appLanguage)
                    speakAndAwaitCompletion(
                        rawText = preMsg,
                        language = prefs.appLanguage,
                        rate = prefs.speechRate,
                        pitch = prefs.voicePitch,
                        volume = prefs.voiceVolume,
                        preferFemaleVoice = prefs.effectivePreferFemaleVoice,
                        preferredVoiceName = prefs.preferredVoiceName,
                    )
                }

                isPreAcknowledgedDeviceAction -> {
                    val ackMsg = VoiceAnnouncementFormatter.formatWorkAcknowledge(prefs.appLanguage, cleaned)
                    speakAndAwaitCompletion(
                        rawText = ackMsg,
                        language = prefs.appLanguage,
                        rate = prefs.speechRate,
                        pitch = prefs.voicePitch,
                        volume = prefs.voiceVolume,
                        preferFemaleVoice = prefs.effectivePreferFemaleVoice,
                        preferredVoiceName = prefs.preferredVoiceName,
                    )
                }
            }
        }

        var pendingLaunchIntent: Intent? = null
        val deviceResult = commandEngine.tryExecuteCommand(
            rawInput = cleaned,
            language = prefs.appLanguage,
            onActivityLaunchAttempt = { intent -> pendingLaunchIntent = intent },
        )

        var spokenResponseOverride: String? = null
        val outcome = when (deviceResult) {
            is CommandHandlingResult.Handled -> {
                localRepository.logMessage(
                    role = MessageRole.ARUSHI,
                    text = deviceResult.replyText,
                    source = ResponseSource.DEVICE_ACTION,
                    actionTag = deviceResult.actionTag,
                )
                if (deviceResult.missingPermission != null) {
                    val openAppIntent = Intent(appContext, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    postBackgroundActionNotification(
                        title = appContext.getString(R.string.bg_action_perm_title),
                        body = deviceResult.replyText,
                        targetIntent = openAppIntent,
                    )
                } else if (deviceResult.appLaunchSucceeded == false) {
                    pendingLaunchIntent?.let { launchIntent ->
                        postBackgroundActionNotification(
                            title = appContext.getString(R.string.bg_action_ready_title),
                            body = deviceResult.replyText,
                            targetIntent = launchIntent,
                        )
                    }
                }
                if (deviceResult.targetAppLabel != null && prefs.appLaunchAnnouncementEnabled) {
                    spokenResponseOverride = VoiceAnnouncementFormatter.formatAppAfterLaunch(
                        appName = deviceResult.targetAppLabel,
                        succeeded = deviceResult.appLaunchSucceeded == true,
                        language = prefs.appLanguage,
                    )
                } else if (isPreAcknowledgedDeviceAction) {
                    spokenResponseOverride = VoiceAnnouncementFormatter.formatWorkCompleted(
                        language = prefs.appLanguage,
                        resultText = deviceResult.replyText,
                    )
                }
                val keepOpen = deviceResult.targetAppLabel == null && deviceResult.actionTag != "PHONE CALL"
                BackgroundExecutionOutcome(
                    replyText = deviceResult.replyText,
                    actionTag = deviceResult.actionTag,
                    shouldKeepConversationOpen = keepOpen,
                )
            }

            CommandHandlingResult.NotDeviceCommand -> {
                executeAiFallbackInBackground(cleaned, prefs)
            }
        }

        val shouldSkipTtsForActiveCall = outcome.actionTag == "PHONE CALL" &&
            !outcome.replyText.contains("नहीं") &&
            !outcome.replyText.contains("अनुमति") &&
            !outcome.replyText.contains("couldn't", ignoreCase = true) &&
            !outcome.replyText.contains("permission", ignoreCase = true) &&
            !outcome.replyText.contains("No dialer", ignoreCase = true)

        if (prefs.effectiveAutoSpeak && !shouldSkipTtsForActiveCall) {
            speakAndAwaitCompletion(
                rawText = spokenResponseOverride ?: outcome.replyText,
                language = prefs.appLanguage,
                rate = prefs.speechRate,
                pitch = prefs.voicePitch,
                volume = prefs.voiceVolume,
                preferFemaleVoice = prefs.effectivePreferFemaleVoice,
                preferredVoiceName = prefs.preferredVoiceName,
            )
        }
        return outcome
    }

    private suspend fun executeEntertainmentInBackground(
        intent: EntertainmentIntent,
        prefs: VoicePreferences,
    ): BackgroundExecutionOutcome {
        val actionTag = EntertainmentAssistant.actionTagFor(intent.kind)
        if (!EntertainmentAssistant.isModeEnabled(intent.kind, prefs)) {
            val disabledText = EntertainmentAssistant.disabledModeReply(intent.kind, prefs.appLanguage)
            localRepository.logMessage(
                role = MessageRole.ARUSHI,
                text = disabledText,
                source = ResponseSource.DEVICE_ACTION,
                actionTag = actionTag,
            )
            return BackgroundExecutionOutcome(
                replyText = disabledText,
                actionTag = actionTag,
                shouldKeepConversationOpen = true,
            )
        }

        val online = WakeWordServiceCoordinator.isNetworkConnectedNow(appContext)
        if (online) {
            val notes = localRepository.getRecentNotes(3).map { "${it.title}: ${it.content}" }
            val telemetry = commandEngine.readTelemetry().shortSummary()
            val aiResult = runCatching {
                aiRepository.streamReply(
                    prompt = EntertainmentAssistant.buildCreativePrompt(intent),
                    persona = prefs.personaStyle,
                    appLanguage = prefs.appLanguage,
                    telemetrySummary = telemetry,
                    recentNotes = notes,
                    recentHistory = emptyList(),
                    onPartialText = {},
                    femaleAssistantMode = prefs.isNewFemaleAssistant,
                    assistantName = prefs.assistantName,
                    personalityPrompt = prefs.personalityPrompt,
                )
            }
            val aiReply = aiResult.getOrNull()
            if (aiReply != null && aiReply.text.isNotBlank()) {
                localRepository.logMessage(
                    role = MessageRole.ARUSHI,
                    text = aiReply.text,
                    source = ResponseSource.GEMINI_AI,
                    actionTag = actionTag,
                )
                return BackgroundExecutionOutcome(
                    replyText = aiReply.text,
                    actionTag = actionTag,
                    shouldKeepConversationOpen = true,
                )
            }
        }

        val curated = EntertainmentAssistant.pickCuratedReply(intent)
        localRepository.logMessage(
            role = MessageRole.ARUSHI,
            text = curated,
            source = ResponseSource.DEVICE_ACTION,
            actionTag = actionTag,
        )
        return BackgroundExecutionOutcome(
            replyText = curated,
            actionTag = actionTag,
            shouldKeepConversationOpen = true,
        )
    }

    private suspend fun executeAiFallbackInBackground(
        cleaned: String,
        prefs: VoicePreferences,
    ): BackgroundExecutionOutcome {
        val online = WakeWordServiceCoordinator.isNetworkConnectedNow(appContext)
        if (!online) {
            val offlineReply = commandEngine.buildOfflineFallbackReply(prefs.appLanguage)
            localRepository.logMessage(
                role = MessageRole.ARUSHI,
                text = offlineReply,
                source = ResponseSource.SYSTEM_NOTICE,
                actionTag = "OFFLINE FALLBACK",
            )
            return BackgroundExecutionOutcome(offlineReply, "OFFLINE FALLBACK", shouldKeepConversationOpen = true)
        }

        val notes = localRepository.getRecentNotes(5).map { "${it.title}: ${it.content}" }
        val telemetry = commandEngine.readTelemetry().shortSummary()
        val aiResult = runCatching {
            aiRepository.streamReply(
                prompt = cleaned,
                persona = prefs.personaStyle,
                appLanguage = prefs.appLanguage,
                telemetrySummary = telemetry,
                recentNotes = notes,
                recentHistory = emptyList(),
                onPartialText = {},
                femaleAssistantMode = prefs.isNewFemaleAssistant,
                assistantName = prefs.assistantName,
                personalityPrompt = prefs.personalityPrompt,
            )
        }

        return aiResult.fold(
            onSuccess = { reply ->
                localRepository.logMessage(
                    role = MessageRole.ARUSHI,
                    text = reply.text,
                    source = ResponseSource.GEMINI_AI,
                    actionTag = reply.tag,
                )
                BackgroundExecutionOutcome(reply.text, reply.tag, shouldKeepConversationOpen = true)
            },
            onFailure = {
                val offlineReply = commandEngine.buildOfflineFallbackReply(prefs.appLanguage)
                localRepository.logMessage(
                    role = MessageRole.ARUSHI,
                    text = offlineReply,
                    source = ResponseSource.SYSTEM_NOTICE,
                    actionTag = "OFFLINE FALLBACK",
                )
                BackgroundExecutionOutcome(offlineReply, "OFFLINE FALLBACK", shouldKeepConversationOpen = true)
            },
        )
    }

    private fun postBackgroundActionNotification(
        title: String,
        body: String,
        targetIntent: Intent,
    ) {
        val nm = appContext.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                ACTION_CHANNEL_ID,
                appContext.getString(R.string.bg_action_channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = appContext.getString(R.string.bg_action_channel_desc)
            }
            nm.createNotificationChannel(channel)
        }

        val requestCode = (System.currentTimeMillis() and 0x7FFF).toInt()
        val pendingIntent = runCatching {
            PendingIntent.getActivity(
                appContext,
                requestCode,
                targetIntent.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }.getOrNull() ?: return

        val notification = NotificationCompat.Builder(appContext, ACTION_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setTimeoutAfter(20_000L)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setContentIntent(pendingIntent)
            .addAction(0, appContext.getString(R.string.bg_action_open_now), pendingIntent)
            .build()

        runCatching { nm.notify(ACTION_NOTIFICATION_ID, notification) }
    }

    private fun cleanForSpeech(rawText: String): String {
        return rawText
            .replace("[Sample Mode]", "")
            .replace(Regex("```[\\s\\S]*?```"), " ")
            .replace(Regex("`([^`]*)`"), "$1")
            .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun release() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isTtsInitialized = false
        ttsReadyDeferred = null
    }

    companion object {
        private const val ACTION_CHANNEL_ID = "arushi_bg_action_channel"
        private const val ACTION_NOTIFICATION_ID = 4104
    }
}
