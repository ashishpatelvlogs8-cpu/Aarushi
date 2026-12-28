package com.example.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.preferences.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import java.util.UUID

data class TtsVoiceOption(
    val name: String,
    val label: String,
    val localeTag: String,
    val isLocal: Boolean,
)

data class VoiceEngineState(
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val ttsReady: Boolean = false,
    val activeVoiceName: String? = null,
    val availableVoices: List<TtsVoiceOption> = emptyList(),
    val activeSpeakingText: String? = null,
    val recognitionAvailable: Boolean = false,
    val onDeviceRecognitionAvailable: Boolean = false,
    val handsFreeLoopArmed: Boolean = false,
    val isFollowUpWindowActive: Boolean = false,
    val isFollowUpPending: Boolean = false,
    val followUpTurnCount: Int = 0,
    val partialTranscript: String = "",
    val rmsDb: Float = 0f,
    val speakingEnergy: Float = 0f,
    val voiceError: String? = null,
)

class VoiceEngineManager(
    context: Context,
    private val onSpeechResult: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val beepSuppressor = SpeechBeepSuppressor(appContext)

    private val _state = MutableStateFlow(
        VoiceEngineState(
            recognitionAvailable = isAnyRecognitionAvailable(),
            onDeviceRecognitionAvailable = checkOnDeviceRecognition(),
        )
    )
    val state: StateFlow<VoiceEngineState> = _state.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var instantiatedOffline: Boolean? = null
    private var onDeviceLanguageErrorFallback: Boolean = false
    private var textToSpeech: TextToSpeech? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    @Volatile
    private var allowActiveSpeechUntilMs: Long = 0L

    @Volatile
    private var handsFreeEnabled: Boolean = false

    @Volatile
    private var beepSoundEnabled: Boolean = false

    @Volatile
    private var forceListenOnceAfterSpeech: Boolean = false

    @Volatile
    private var continuousConversationEnabled: Boolean = true

    @Volatile
    private var conversationSessionActive: Boolean = false

    @Volatile
    private var currentListeningIsFollowUp: Boolean = false

    @Volatile
    private var followUpTurnCount: Int = 0

    @Volatile
    private var isInForeground: Boolean = true

    @Volatile
    private var hasAudioPermission: Boolean = false

    @Volatile
    private var consecutiveSilentFailures: Int = 0

    @Volatile
    private var preferredVoiceName: String? = null

    @Volatile
    private var preferFemaleVoice: Boolean = true

    @Volatile
    private var voiceVolume: Float = VoiceSynthesisConfig.DEFAULT_VOICE_VOLUME

    @Volatile
    private var appLanguage: AppLanguage = AppLanguage.HINDI

    @Volatile
    private var activeFinalUtteranceId: String? = null

    @Volatile
    private var pendingUtteranceWaiter: Pair<String, kotlinx.coroutines.CompletableDeferred<Unit>>? = null

    private val speakingPulseDecayRunnable = Runnable {
        _state.update { current ->
            if (current.isSpeaking) {
                current.copy(speakingEnergy = 0.42f)
            } else {
                current.copy(speakingEnergy = 0f)
            }
        }
    }

    private val pendingRearmRunnable = Runnable {
        if (!isInForeground || !hasAudioPermission || _state.value.isSpeaking || _state.value.isListening) {
            if (!handsFreeEnabled && !conversationSessionActive) {
                _state.update { it.copy(isFollowUpPending = false) }
            }
            return@Runnable
        }
        val promptCapture = forceListenOnceAfterSpeech
        forceListenOnceAfterSpeech = false
        when {
            promptCapture -> {
                currentListeningIsFollowUp = false
                startListeningInternal(isFollowUp = false)
            }

            handsFreeEnabled -> {
                currentListeningIsFollowUp = false
                startListeningInternal(isFollowUp = false)
            }

            shouldContinueFollowUpSession() -> {
                followUpTurnCount += 1
                currentListeningIsFollowUp = true
                _state.update {
                    it.copy(
                        isFollowUpPending = false,
                        isFollowUpWindowActive = true,
                        followUpTurnCount = followUpTurnCount,
                    )
                }
                startListeningInternal(isFollowUp = true)
            }

            else -> {
                endConversationSessionInternal()
            }
        }
    }

    init {
        initTts()
    }

    private fun checkOnDeviceRecognition(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext) }
                .getOrDefault(false)
        } else {
            false
        }
    }

    private fun isDeviceOffline(): Boolean {
        return runCatching {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return@runCatching true
            val active = cm.activeNetwork ?: return@runCatching true
            val caps = cm.getNetworkCapabilities(active) ?: return@runCatching true
            !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    private fun isAnyRecognitionAvailable(): Boolean {
        val standard = runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)
        return standard || checkOnDeviceRecognition()
    }

    private fun initTts() {
        runCatching {
            textToSpeech = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    runCatching {
                        val engine = textToSpeech ?: return@runCatching
                        val attributes = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                        runCatching { engine.setAudioAttributes(attributes) }

                        val targetLocale = Locale.forLanguageTag(appLanguage.recognitionTag)
                        val localeResult = runCatching { engine.setLanguage(targetLocale) }
                            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                        if (localeResult == TextToSpeech.LANG_MISSING_DATA ||
                            localeResult == TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            val defaultResult = runCatching { engine.setLanguage(Locale.getDefault()) }
                                .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                            if (defaultResult == TextToSpeech.LANG_MISSING_DATA ||
                                defaultResult == TextToSpeech.LANG_NOT_SUPPORTED
                            ) {
                                runCatching { engine.setLanguage(Locale.US) }
                            }
                        }

                        val discoveredVoices = discoverVoices(engine)
                        applyPreferredVoiceInternal(engine, preferredVoiceName)

                        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                mainHandler.removeCallbacks(pendingRearmRunnable)
                                mainHandler.removeCallbacks(speakingPulseDecayRunnable)
                                _state.update { it.copy(isSpeaking = true, speakingEnergy = 0.74f) }
                                mainHandler.postDelayed(speakingPulseDecayRunnable, 180L)
                            }

                            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                                val wordSpan = (end - start).coerceIn(1, 14)
                                val cadence = ((start + frame) % 3) * 0.08f
                                val energy = (0.48f + (wordSpan / 14f) * 0.36f + cadence).coerceIn(0.48f, 1.0f)
                                mainHandler.removeCallbacks(speakingPulseDecayRunnable)
                                _state.update { it.copy(speakingEnergy = energy) }
                                mainHandler.postDelayed(speakingPulseDecayRunnable, 175L)
                            }

                            override fun onDone(utteranceId: String?) {
                                val waiter = pendingUtteranceWaiter
                                if (waiter != null && (utteranceId == null || utteranceId == waiter.first) && !waiter.second.isCompleted) {
                                    waiter.second.complete(Unit)
                                    pendingUtteranceWaiter = null
                                }
                                if (utteranceId == null || utteranceId == activeFinalUtteranceId) {
                                    activeFinalUtteranceId = null
                                    mainHandler.removeCallbacks(speakingPulseDecayRunnable)
                                    abandonAssistantAudioFocus()
                                    _state.update { it.copy(isSpeaking = false, speakingEnergy = 0f, activeSpeakingText = null) }
                                    scheduleRearmIfReady(delayMs = ContinuousConversationPolicy.FOLLOWUP_REARM_DELAY_MS)
                                }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                val waiter = pendingUtteranceWaiter
                                if (waiter != null && !waiter.second.isCompleted) {
                                    waiter.second.complete(Unit)
                                    pendingUtteranceWaiter = null
                                }
                                activeFinalUtteranceId = null
                                mainHandler.removeCallbacks(speakingPulseDecayRunnable)
                                abandonAssistantAudioFocus()
                                _state.update { it.copy(isSpeaking = false, speakingEnergy = 0f, activeSpeakingText = null) }
                                scheduleRearmIfReady(delayMs = 450L)
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                val waiter = pendingUtteranceWaiter
                                if (waiter != null && !waiter.second.isCompleted) {
                                    waiter.second.complete(Unit)
                                    pendingUtteranceWaiter = null
                                }
                                activeFinalUtteranceId = null
                                mainHandler.removeCallbacks(speakingPulseDecayRunnable)
                                abandonAssistantAudioFocus()
                                _state.update { it.copy(isSpeaking = false, speakingEnergy = 0f, activeSpeakingText = null) }
                                scheduleRearmIfReady(delayMs = 450L)
                            }
                        })

                        val activeVoice = runCatching { engine.voice?.name }.getOrNull()
                        _state.update {
                            it.copy(
                                ttsReady = true,
                                availableVoices = discoveredVoices,
                                activeVoiceName = activeVoice,
                            )
                        }
                    }.onFailure {
                        _state.update { it.copy(ttsReady = false) }
                    }
                } else {
                    _state.update { it.copy(ttsReady = false) }
                }
            }
        }.onFailure {
            textToSpeech = null
            _state.update { it.copy(ttsReady = false) }
        }
    }

    private fun discoverVoices(engine: TextToSpeech): List<TtsVoiceOption> {
        val rawVoices = runCatching { engine.voices }.getOrNull().orEmpty()
        val targetLang = appLanguage.languageCode
        val sortedVoices = rawVoices
            .sortedWith(
                compareByDescending<Voice> {
                    VoiceAnnouncementFormatter.scoreTtsVoice(
                        name = it.name,
                        localeLanguage = it.locale.language,
                        localeCountry = it.locale.country,
                        isNetworkRequired = it.isNetworkConnectionRequired,
                        quality = it.quality,
                        targetLanguageCode = targetLang,
                        preferFemale = preferFemaleVoice,
                    )
                }.thenBy { it.locale.toLanguageTag() }
                    .thenBy { it.name }
            )
            .distinctBy { it.name }
            .take(24)

        val localeCounters = mutableMapOf<String, Int>()
        return sortedVoices.map { voice ->
            val localeTag = voice.locale.toLanguageTag()
            val count = (localeCounters[localeTag] ?: 0) + 1
            localeCounters[localeTag] = count
            val langName = voice.locale.displayLanguage.ifBlank { voice.locale.language.uppercase() }
            val region = voice.locale.country.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            val modeTag = if (voice.isNetworkConnectionRequired) "Net" else "Local"
            val qualityTag = if (voice.quality >= Voice.QUALITY_HIGH) " · HD" else ""
            TtsVoiceOption(
                name = voice.name,
                label = "$langName$region #$count · $modeTag$qualityTag",
                localeTag = localeTag,
                isLocal = !voice.isNetworkConnectionRequired,
            )
        }
    }

    fun refreshAvailableVoices() {
        mainHandler.post {
            val engine = textToSpeech ?: return@post
            if (_state.value.ttsReady) {
                val discovered = discoverVoices(engine)
                _state.update {
                    it.copy(
                        availableVoices = discovered,
                        activeVoiceName = engine.voice?.name,
                    )
                }
            }
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        if (appLanguage == language) return
        appLanguage = language
        mainHandler.post {
            val engine = textToSpeech ?: return@post
            if (_state.value.ttsReady) {
                val targetLocale = Locale.forLanguageTag(language.recognitionTag)
                val res = engine.setLanguage(targetLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.forLanguageTag(language.languageCode))
                }
                applyPreferredVoiceInternal(engine, preferredVoiceName)
                val discovered = discoverVoices(engine)
                _state.update {
                    it.copy(
                        availableVoices = discovered,
                        activeVoiceName = engine.voice?.name,
                    )
                }
            }
        }
    }

    fun setSynthesisParams(
        rate: Float,
        pitch: Float,
        volume: Float = voiceVolume,
    ) {
        val clampedRate = VoiceSynthesisConfig.clampSpeechRate(rate)
        val clampedPitch = VoiceSynthesisConfig.clampVoicePitch(pitch)
        voiceVolume = VoiceSynthesisConfig.clampVoiceVolume(volume)
        mainHandler.post {
            val engine = textToSpeech ?: return@post
            if (_state.value.ttsReady) {
                engine.setSpeechRate(clampedRate)
                engine.setPitch(clampedPitch)
            }
        }
    }

    fun setPreferFemaleVoice(enabled: Boolean) {
        if (preferFemaleVoice == enabled) return
        preferFemaleVoice = enabled
        mainHandler.post {
            val engine = textToSpeech ?: return@post
            if (_state.value.ttsReady) {
                if (preferredVoiceName.isNullOrBlank()) {
                    applyPreferredVoiceInternal(engine, null)
                }
                val discovered = discoverVoices(engine)
                _state.update {
                    it.copy(
                        availableVoices = discovered,
                        activeVoiceName = engine.voice?.name,
                    )
                }
            }
        }
    }

    fun setPreferredVoice(voiceName: String?) {
        preferredVoiceName = voiceName
        mainHandler.post {
            val engine = textToSpeech ?: return@post
            if (_state.value.ttsReady) {
                applyPreferredVoiceInternal(engine, voiceName)
                _state.update { it.copy(activeVoiceName = engine.voice?.name) }
            }
        }
    }

    private fun applyPreferredVoiceInternal(engine: TextToSpeech, voiceName: String?) {
        if (voiceName.isNullOrBlank()) {
            val targetLocale = Locale.forLanguageTag(appLanguage.recognitionTag)
            val langVoice = runCatching { engine.voices }.getOrNull()
                ?.filter { it.locale.language == appLanguage.languageCode }
                ?.maxByOrNull {
                    VoiceAnnouncementFormatter.scoreTtsVoice(
                        name = it.name,
                        localeLanguage = it.locale.language,
                        localeCountry = it.locale.country,
                        isNetworkRequired = it.isNetworkConnectionRequired,
                        quality = it.quality,
                        targetLanguageCode = appLanguage.languageCode,
                        preferFemale = preferFemaleVoice,
                    )
                }
            if (langVoice != null) {
                engine.voice = langVoice
            } else {
                engine.setLanguage(targetLocale)
                runCatching { engine.defaultVoice }
                    .getOrNull()
                    ?.let { engine.voice = it }
            }
            return
        }
        val match = runCatching { engine.voices }.getOrNull()
            ?.firstOrNull {
                it.name == voiceName &&
                    it.locale.language.equals(appLanguage.languageCode, ignoreCase = true)
            }
        if (match != null) {
            engine.voice = match
        } else {
            applyPreferredVoiceInternal(engine, null)
        }
    }

    private fun applyUtteranceVoiceForText(engine: TextToSpeech, text: String) {
        val detectedLangCode = VoiceAnnouncementFormatter.detectUtteranceLanguageCode(
            text = text,
            fallbackLanguage = appLanguage,
        )
        val currentVoice = runCatching { engine.voice }.getOrNull()
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        val bestVoice = voices.maxByOrNull {
            VoiceAnnouncementFormatter.scoreTtsVoice(
                name = it.name,
                localeLanguage = it.locale.language,
                localeCountry = it.locale.country,
                isNetworkRequired = it.isNetworkConnectionRequired,
                quality = it.quality,
                targetLanguageCode = detectedLangCode,
                preferFemale = preferFemaleVoice,
            )
        }
        if (bestVoice != null && bestVoice.name != currentVoice?.name) {
            engine.voice = bestVoice
        } else if (bestVoice == null) {
            val tag = if (detectedLangCode == AppLanguage.HINDI.languageCode) {
                AppLanguage.HINDI.recognitionTag
            } else {
                AppLanguage.ENGLISH.recognitionTag
            }
            engine.setLanguage(Locale.forLanguageTag(tag))
        }
    }

    fun updateEnvironment(
        inForeground: Boolean,
        micPermissionGranted: Boolean,
    ) {
        val prevForeground = isInForeground
        isInForeground = inForeground
        hasAudioPermission = micPermissionGranted

        _state.update {
            it.copy(
                recognitionAvailable = isAnyRecognitionAvailable(),
                onDeviceRecognitionAvailable = checkOnDeviceRecognition(),
            )
        }

        if (!inForeground) {
            mainHandler.removeCallbacks(pendingRearmRunnable)
            endConversationSessionInternal()
            stopListening()
            // Keep verified app-launch confirmation TTS speaking instead of cutting it off onPause.
            if (System.currentTimeMillis() > allowActiveSpeechUntilMs) {
                stopSpeaking()
            }
        } else if (!prevForeground && handsFreeEnabled && micPermissionGranted && !_state.value.isSpeaking) {
            scheduleRearmIfReady(delayMs = 300L)
        }
    }

    /**
     * Allows an active verified confirmation utterance (e.g. "YouTube is now open.")
     * to finish speaking smoothly right after startActivity() triggers MainActivity.onPause().
     */
    fun preserveSpeechDuringAppLaunch(durationMs: Long = 4_500L) {
        allowActiveSpeechUntilMs = System.currentTimeMillis() + durationMs
    }

    fun setHandsFreeMode(enabled: Boolean) {
        handsFreeEnabled = enabled
        consecutiveSilentFailures = 0
        mainHandler.removeCallbacks(pendingRearmRunnable)
        _state.update { it.copy(handsFreeLoopArmed = enabled) }
        if (!enabled && _state.value.isListening && !currentListeningIsFollowUp) {
            stopListening()
        }
    }

    fun setBeepSoundEnabled(enabled: Boolean) {
        beepSoundEnabled = enabled
        if (enabled) {
            beepSuppressor.restoreNow()
        }
    }

    fun setContinuousConversationMode(enabled: Boolean) {
        continuousConversationEnabled = enabled
        if (!enabled) {
            val wasInFollowUpListen = currentListeningIsFollowUp && _state.value.isListening
            endConversationSessionInternal()
            if (wasInFollowUpListen && !handsFreeEnabled) {
                stopListening()
            }
        }
    }

    fun isConversationSessionOrFollowUpActive(): Boolean {
        return conversationSessionActive ||
            _state.value.isFollowUpWindowActive ||
            _state.value.isFollowUpPending
    }

    fun armFollowUpForCurrentReply() {
        if (!continuousConversationEnabled || !isInForeground || !hasAudioPermission) return
        conversationSessionActive = true
        if (shouldContinueFollowUpSession()) {
            _state.update { it.copy(isFollowUpPending = true) }
        }
    }

    fun endConversationSession() {
        mainHandler.post {
            mainHandler.removeCallbacks(pendingRearmRunnable)
            val wasFollowUpListening = currentListeningIsFollowUp && _state.value.isListening
            endConversationSessionInternal()
            if (wasFollowUpListening && !handsFreeEnabled) {
                runCatching { speechRecognizer?.stopListening() }
                _state.update { it.copy(isListening = false, rmsDb = 0f, partialTranscript = "") }
            }
        }
    }

    private fun shouldContinueFollowUpSession(): Boolean {
        return ContinuousConversationPolicy.shouldOpenFollowUpWindow(
            continuousModeEnabled = continuousConversationEnabled,
            initiatedByVoice = conversationSessionActive,
            endConversationRequested = false,
            inForeground = isInForeground,
            hasMicPermission = hasAudioPermission,
            followUpTurnCount = followUpTurnCount,
        )
    }

    private fun endConversationSessionInternal() {
        conversationSessionActive = false
        currentListeningIsFollowUp = false
        followUpTurnCount = 0
        _state.update {
            it.copy(
                isFollowUpWindowActive = false,
                isFollowUpPending = false,
                followUpTurnCount = 0,
            )
        }
    }

    fun rearmHandsFreeAfterCommandIfNotSpeaking() {
        if (!_state.value.isSpeaking) {
            scheduleRearmIfReady(delayMs = ContinuousConversationPolicy.FOLLOWUP_REARM_DELAY_MS)
        }
    }

    private fun scheduleRearmIfReady(delayMs: Long) {
        if (!isInForeground || !hasAudioPermission) {
            forceListenOnceAfterSpeech = false
            endConversationSessionInternal()
            return
        }
        val canRearmHandsFree = handsFreeEnabled
        val canRearmFollowUp = shouldContinueFollowUpSession()
        val canRearmPrompt = forceListenOnceAfterSpeech
        if (!canRearmHandsFree && !canRearmFollowUp && !canRearmPrompt) {
            endConversationSessionInternal()
            return
        }
        if (canRearmFollowUp && !canRearmHandsFree) {
            _state.update { it.copy(isFollowUpPending = true) }
        }
        mainHandler.removeCallbacks(pendingRearmRunnable)
        mainHandler.postDelayed(pendingRearmRunnable, if (canRearmPrompt) 180L else delayMs)
    }

    fun speakWakePromptAndListen(
        promptText: String,
        rate: Float = VoiceSynthesisConfig.DEFAULT_SPEECH_RATE,
        pitch: Float = VoiceSynthesisConfig.DEFAULT_VOICE_PITCH,
        volume: Float = voiceVolume,
        openConversationSession: Boolean = true,
    ) {
        consecutiveSilentFailures = 0
        followUpTurnCount = 0
        currentListeningIsFollowUp = false
        conversationSessionActive = openConversationSession && continuousConversationEnabled
        val normalized = normalizeForSpeech(promptText)
        if (normalized.isBlank() || !_state.value.ttsReady) {
            forceListenOnceAfterSpeech = false
            startListening(openConversationSession = openConversationSession)
            return
        }
        forceListenOnceAfterSpeech = true
        mainHandler.post {
            speakInternalOnMain(
                rawText = promptText,
                normalized = normalized,
                rate = rate,
                pitch = pitch,
                volume = volume,
                waiter = null,
            )
        }
    }

    @JvmOverloads
    fun startListening(openConversationSession: Boolean = true) {
        consecutiveSilentFailures = 0
        followUpTurnCount = 0
        currentListeningIsFollowUp = false
        forceListenOnceAfterSpeech = false
        conversationSessionActive = openConversationSession && continuousConversationEnabled
        _state.update {
            it.copy(
                isFollowUpWindowActive = false,
                isFollowUpPending = false,
                followUpTurnCount = 0,
            )
        }
        mainHandler.post {
            startListeningInternal(isFollowUp = false)
        }
    }

    private fun startListeningInternal(isFollowUp: Boolean = false) {
        mainHandler.removeCallbacks(pendingRearmRunnable)

        if (!isInForeground) {
            endConversationSessionInternal()
            return
        }

        val onDeviceReady = checkOnDeviceRecognition()
        val systemReady = SpeechRecognizer.isRecognitionAvailable(appContext)
        if (!systemReady && !onDeviceReady) {
            endConversationSessionInternal()
            _state.update {
                it.copy(
                    recognitionAvailable = false,
                    onDeviceRecognitionAvailable = false,
                    voiceError = "Speech recognition service is not available on this device.",
                )
            }
            return
        }

        // Synchronously release background wake-word mic before starting foreground capture.
        WakeWordServiceCoordinator.pauseForAppCaptureImmediately(appContext)
        stopSpeakingInternal()

        val offline = isDeviceOffline() && !onDeviceLanguageErrorFallback
        if (speechRecognizer == null || instantiatedOffline != offline) {
            recreateRecognizerQuietly(systemReady, onDeviceReady, offline)
        }

        val completeSilenceMs = if (isFollowUp) {
            ContinuousConversationPolicy.FOLLOWUP_SILENCE_COMPLETE_MS
        } else {
            ContinuousConversationPolicy.STANDARD_SILENCE_COMPLETE_MS
        }
        val possibleSilenceMs = if (isFollowUp) {
            ContinuousConversationPolicy.FOLLOWUP_SILENCE_POSSIBLE_MS
        } else {
            ContinuousConversationPolicy.STANDARD_SILENCE_POSSIBLE_MS
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, appLanguage.recognitionTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, appLanguage.recognitionTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, offline)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, completeSilenceMs)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, possibleSilenceMs)
        }

        currentListeningIsFollowUp = isFollowUp
        _state.update {
            it.copy(
                isListening = true,
                isFollowUpWindowActive = isFollowUp,
                isFollowUpPending = false,
                recognitionAvailable = true,
                onDeviceRecognitionAvailable = onDeviceReady,
                partialTranscript = "",
                rmsDb = 0f,
                voiceError = null,
            )
        }

        if (!beepSoundEnabled) {
            beepSuppressor.suppressForTransition(800L)
        }
        runCatching {
            speechRecognizer?.startListening(intent)
        }.onFailure { err ->
            beepSuppressor.restoreNow()
            destroyRecognizerQuietly()
            endConversationSessionInternal()
            _state.update {
                it.copy(
                    isListening = false,
                    voiceError = err.localizedMessage ?: "Unable to start microphone.",
                )
            }
        }
    }

    private fun recreateRecognizerQuietly(
        systemReady: Boolean,
        onDeviceReady: Boolean,
        offline: Boolean,
    ) {
        destroyRecognizerQuietly()
        speechRecognizer = createRecognizerInstance(systemReady, onDeviceReady, offline).apply {
            setRecognitionListener(createRecognitionListener())
        }
        instantiatedOffline = offline
    }

    private fun destroyRecognizerQuietly() {
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
        instantiatedOffline = null
    }

    private fun createRecognizerInstance(
        systemReady: Boolean,
        onDeviceReady: Boolean,
        offline: Boolean,
    ): SpeechRecognizer {
        return if (onDeviceReady && (!systemReady || offline) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
        } else {
            SpeechRecognizer.createSpeechRecognizer(appContext)
        }
    }

    fun stopListening() {
        mainHandler.post {
            mainHandler.removeCallbacks(pendingRearmRunnable)
            forceListenOnceAfterSpeech = false
            endConversationSessionInternal()
            runCatching { speechRecognizer?.stopListening() }
            beepSuppressor.restoreNow()
            _state.update { it.copy(isListening = false, rmsDb = 0f) }
        }
    }

    fun clearError() {
        _state.update { it.copy(voiceError = null) }
    }

    fun speak(
        rawText: String,
        rate: Float = VoiceSynthesisConfig.DEFAULT_SPEECH_RATE,
        pitch: Float = VoiceSynthesisConfig.DEFAULT_VOICE_PITCH,
        volume: Float = voiceVolume,
        followUpPromptText: String? = null,
    ) {
        val baseNormalized = normalizeForSpeech(rawText)
        val appendFollowUp = !followUpPromptText.isNullOrBlank() && shouldContinueFollowUpSession()
        val combined = if (appendFollowUp && baseNormalized.isNotBlank()) {
            "$baseNormalized ${normalizeForSpeech(followUpPromptText)}".trim()
        } else {
            baseNormalized
        }
        if (combined.isBlank()) {
            rearmHandsFreeAfterCommandIfNotSpeaking()
            return
        }

        mainHandler.post {
            speakInternalOnMain(
                rawText = rawText,
                normalized = combined,
                rate = rate,
                pitch = pitch,
                volume = volume,
                waiter = null,
            )
        }
    }

    suspend fun speakAndAwait(
        rawText: String,
        rate: Float = VoiceSynthesisConfig.DEFAULT_SPEECH_RATE,
        pitch: Float = VoiceSynthesisConfig.DEFAULT_VOICE_PITCH,
        volume: Float = voiceVolume,
        timeoutMs: Long = 3_500L,
    ) {
        val normalized = normalizeForSpeech(rawText)
        if (normalized.isBlank()) return
        val deferred = kotlinx.coroutines.CompletableDeferred<Unit>()
        mainHandler.post {
            speakInternalOnMain(
                rawText = rawText,
                normalized = normalized,
                rate = rate,
                pitch = pitch,
                volume = volume,
                waiter = deferred,
            )
        }
        kotlinx.coroutines.withTimeoutOrNull(timeoutMs) { deferred.await() }
    }

    private fun speakInternalOnMain(
        rawText: String,
        normalized: String,
        rate: Float,
        pitch: Float,
        volume: Float,
        waiter: kotlinx.coroutines.CompletableDeferred<Unit>?,
    ) {
        mainHandler.removeCallbacks(pendingRearmRunnable)
        beepSuppressor.restoreNow()
        val engine = textToSpeech
        if (engine == null || !_state.value.ttsReady) {
            waiter?.complete(Unit)
            if (waiter == null) rearmHandsFreeAfterCommandIfNotSpeaking()
            return
        }

        requestAssistantAudioFocus()
        if (preferredVoiceName.isNullOrBlank()) {
            applyUtteranceVoiceForText(engine, normalized)
        }
        engine.setSpeechRate(VoiceSynthesisConfig.clampSpeechRate(rate))
        engine.setPitch(VoiceSynthesisConfig.clampVoicePitch(pitch))

        val maxLen = TextToSpeech.getMaxSpeechInputLength().coerceAtMost(3500)
        val chunks = chunkTextForTts(normalized, maxLen)
        if (chunks.isEmpty()) {
            abandonAssistantAudioFocus()
            waiter?.complete(Unit)
            if (waiter == null) rearmHandsFreeAfterCommandIfNotSpeaking()
            return
        }

        val utteranceIds = chunks.map { UUID.randomUUID().toString() }
        val finalId = utteranceIds.last()
        activeFinalUtteranceId = finalId
        pendingUtteranceWaiter = waiter?.let { finalId to it }

        _state.update {
            it.copy(
                isSpeaking = true,
                speakingEnergy = 0.65f,
                activeSpeakingText = rawText,
            )
        }

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, VoiceSynthesisConfig.clampVoiceVolume(volume))
        }

        var spokeAny = false
        chunks.forEachIndexed { index, chunk ->
            val queueMode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val result = engine.speak(chunk, queueMode, params, utteranceIds[index])
            if (result == TextToSpeech.SUCCESS) {
                spokeAny = true
            }
        }

        if (!spokeAny) {
            pendingUtteranceWaiter = null
            waiter?.complete(Unit)
            activeFinalUtteranceId = null
            mainHandler.removeCallbacks(speakingPulseDecayRunnable)
            abandonAssistantAudioFocus()
            _state.update { it.copy(isSpeaking = false, speakingEnergy = 0f, activeSpeakingText = null) }
            if (waiter == null) rearmHandsFreeAfterCommandIfNotSpeaking()
        }
    }

    private fun normalizeForSpeech(rawText: String): String {
        return rawText
            .replace("[Sample Mode]", "")
            .replace(Regex("```[\\s\\S]*?```"), " Code block omitted. ")
            .replace(Regex("`([^`]*)`"), "$1")
            .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
            .replace(Regex("__([^_]+)__"), "$1")
            .replace(Regex("(?m)^#{1,6}\\s+"), "")
            .replace(Regex("(?m)^[\\-*•]\\s+"), "")
            .replace(Regex("https?://\\S+"), "link")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun chunkTextForTts(text: String, maxChunkLength: Int): List<String> {
        if (text.length <= maxChunkLength) return listOf(text)

        val chunks = mutableListOf<String>()
        val sentences = text.split(Regex("(?<=[.!?।])\\s+"))
        val current = StringBuilder()

        for (sentence in sentences) {
            if (sentence.length > maxChunkLength) {
                if (current.isNotEmpty()) {
                    chunks.add(current.toString().trim())
                    current.clear()
                }
                sentence.chunked(maxChunkLength).forEach { part ->
                    if (part.isNotBlank()) chunks.add(part.trim())
                }
            } else if (current.length + sentence.length + 1 > maxChunkLength) {
                if (current.isNotEmpty()) {
                    chunks.add(current.toString().trim())
                    current.clear()
                }
                current.append(sentence)
            } else {
                if (current.isNotEmpty()) current.append(' ')
                current.append(sentence)
            }
        }
        if (current.isNotEmpty()) {
            chunks.add(current.toString().trim())
        }
        return chunks
    }

    private fun requestAssistantAudioFocus() {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs)
                .setAcceptsDelayedFocusGain(false)
                .build()
            audioFocusRequest = req
            runCatching { manager.requestAudioFocus(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                manager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
                )
            }
        }
    }

    private fun abandonAssistantAudioFocus() {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { req ->
                runCatching { manager.abandonAudioFocusRequest(req) }
            }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            runCatching { manager.abandonAudioFocus(null) }
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            stopSpeakingInternal()
        }
    }

    private fun stopSpeakingInternal() {
        val waiter = pendingUtteranceWaiter
        if (waiter != null && !waiter.second.isCompleted) {
            waiter.second.complete(Unit)
        }
        pendingUtteranceWaiter = null
        activeFinalUtteranceId = null
        mainHandler.removeCallbacks(speakingPulseDecayRunnable)
        runCatching { textToSpeech?.stop() }
        abandonAssistantAudioFocus()
        _state.update { it.copy(isSpeaking = false, speakingEnergy = 0f, activeSpeakingText = null) }
    }

    private fun createRecognitionListener(): RecognitionListener {
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (!beepSoundEnabled) {
                    beepSuppressor.scheduleRestoreAfterReady(160L)
                }
                _state.update { it.copy(isListening = true, voiceError = null) }
            }

            override fun onBeginningOfSpeech() {
                consecutiveSilentFailures = 0
            }

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _state.update { it.copy(rmsDb = normalized) }
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _state.update { it.copy(isListening = false, rmsDb = 0f) }
            }

            override fun onError(error: Int) {
                beepSuppressor.restoreNow()
                val isSilentTimeout = error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                val wasFollowUpTurn = currentListeningIsFollowUp

                if (handsFreeEnabled && isSilentTimeout && isInForeground && hasAudioPermission) {
                    consecutiveSilentFailures += 1
                    if (consecutiveSilentFailures < 3) {
                        _state.update {
                            it.copy(
                                isListening = false,
                                rmsDb = 0f,
                                partialTranscript = "",
                                voiceError = null,
                            )
                        }
                        scheduleRearmIfReady(delayMs = 420L)
                        return
                    }
                }

                // Graceful silence timeout during a follow-up window: close conversation quietly & restore wake standby
                if (wasFollowUpTurn && !handsFreeEnabled && isSilentTimeout) {
                    endConversationSessionInternal()
                    _state.update {
                        it.copy(
                            isListening = false,
                            rmsDb = 0f,
                            partialTranscript = "",
                            voiceError = null,
                        )
                    }
                    return
                }

                // Recover cleanly from stuck / busy / language-unavailable recognizers
                if ((error == 12 || error == 13) && instantiatedOffline == true &&
                    SpeechRecognizer.isRecognitionAvailable(appContext)
                ) {
                    onDeviceLanguageErrorFallback = true
                    destroyRecognizerQuietly()
                    if (isInForeground && hasAudioPermission) {
                        _state.update { it.copy(isListening = false, rmsDb = 0f, voiceError = null) }
                        scheduleRearmIfReady(delayMs = 260L)
                        return
                    }
                } else if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                    error == SpeechRecognizer.ERROR_AUDIO ||
                    error == SpeechRecognizer.ERROR_CLIENT
                ) {
                    destroyRecognizerQuietly()
                }

                endConversationSessionInternal()

                val message = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Audio capture error."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech service network timeout."
                    SpeechRecognizer.ERROR_NO_MATCH -> if (handsFreeEnabled) {
                        "Hands-free standby: no voice detected. Tap Core to resume."
                    } else {
                        "No speech detected. Try speaking clearly or type below."
                    }
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> if (handsFreeEnabled) {
                        "Hands-free standby after silence. Tap Core to resume."
                    } else {
                        "Listening timed out. Tap the Voice Core to try again."
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice recognizer was busy. Please tap Core again."
                    12 -> "Selected speech language is not supported on this device."
                    13 -> "Offline speech pack unavailable for this language."
                    else -> "Voice input stopped (code $error)."
                }
                _state.update {
                    it.copy(
                        isListening = false,
                        rmsDb = 0f,
                        voiceError = message,
                    )
                }
            }

            override fun onResults(results: Bundle?) {
                beepSuppressor.restoreNow()
                consecutiveSilentFailures = 0
                val wasFollowUp = currentListeningIsFollowUp
                currentListeningIsFollowUp = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val spokenText = matches
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .firstOrNull { com.example.device.OfflineCommandParser.parseControlCommand(it) != null }
                    ?: matches.firstOrNull()?.trim().orEmpty()
                _state.update {
                    it.copy(
                        isListening = false,
                        isFollowUpWindowActive = false,
                        rmsDb = 0f,
                        partialTranscript = "",
                    )
                }
                if (spokenText.isNotBlank()) {
                    onSpeechResult(spokenText)
                } else if (handsFreeEnabled) {
                    scheduleRearmIfReady(delayMs = 350L)
                } else if (wasFollowUp) {
                    endConversationSessionInternal()
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    _state.update { it.copy(partialTranscript = partial) }
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
    }

    fun release() {
        mainHandler.post {
            mainHandler.removeCallbacks(pendingRearmRunnable)
            mainHandler.removeCallbacks(speakingPulseDecayRunnable)
            forceListenOnceAfterSpeech = false
            activeFinalUtteranceId = null
            abandonAssistantAudioFocus()
            beepSuppressor.release()
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
            runCatching {
                textToSpeech?.stop()
                textToSpeech?.shutdown()
            }
            textToSpeech = null
        }
    }
}
