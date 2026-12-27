package com.example.voice

import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.preferences.AppLanguage
import com.example.device.ContactLookupHelper
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID

object IncomingCallVoicePlayer {

    private const val DEDUP_WINDOW_MS = 6_500L
    private const val SCREENING_WAIT_MS = 500L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val stateLock = Any()

    private var tts: TextToSpeech? = null
    private var isTtsReady: Boolean = false
    private var ttsDeferred: CompletableDeferred<Boolean>? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    private var activeAnnouncementJob: Job? = null
    private var lastAnnouncementAtMs: Long = 0L
    private var lastAnnouncementHadCallerInfo: Boolean = false
    private var isCallActiveOrRinging: Boolean = false

    fun hasCallScreeningRole(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val roleManager = context.getSystemService(RoleManager::class.java) ?: return false
        return runCatching {
            roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
                roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
        }.getOrDefault(false)
    }

    fun onIncomingCallScreening(
        context: Context,
        phoneNumber: String?,
        fallbackCallerName: String? = null,
    ) {
        val appContext = context.applicationContext
        val config = WakeWordKeepAliveStore.loadConfig(appContext)
        if (!config.incomingCallAnnouncementEnabled) return

        val now = System.currentTimeMillis()
        val hasNumberOrName = !phoneNumber.isNullOrBlank() || !fallbackCallerName.isNullOrBlank()

        synchronized(stateLock) {
            isCallActiveOrRinging = true
            val withinWindow = now - lastAnnouncementAtMs < DEDUP_WINDOW_MS
            if (withinWindow && (lastAnnouncementHadCallerInfo || !hasNumberOrName)) {
                return
            }
            lastAnnouncementAtMs = now
            lastAnnouncementHadCallerInfo = hasNumberOrName
            activeAnnouncementJob?.cancel()
        }

        WakeWordServiceCoordinator.pauseForCall(appContext)

        val job = scope.launch {
            val resolvedName = withContext(Dispatchers.IO) {
                ContactLookupHelper.lookupDisplayNameByPhoneNumber(appContext, phoneNumber)
                    ?: fallbackCallerName?.trim()?.takeIf { it.isNotBlank() }
            }
            announceResolvedCall(appContext, resolvedName, config)
        }
        synchronized(stateLock) {
            activeAnnouncementJob = job
        }
    }

    fun onPhoneStateRinging(
        context: Context,
        phoneNumber: String?,
        pendingResult: BroadcastReceiver.PendingResult?,
    ) {
        val appContext = context.applicationContext
        val config = WakeWordKeepAliveStore.loadConfig(appContext)
        if (!config.incomingCallAnnouncementEnabled) {
            runCatching { pendingResult?.finish() }
            return
        }

        val now = System.currentTimeMillis()
        val hasNumber = !phoneNumber.isNullOrBlank()
        val waitForScreening = !hasNumber && hasCallScreeningRole(appContext)

        synchronized(stateLock) {
            isCallActiveOrRinging = true
            val withinWindow = now - lastAnnouncementAtMs < DEDUP_WINDOW_MS
            if (withinWindow) {
                runCatching { pendingResult?.finish() }
                return
            }
            if (!waitForScreening) {
                lastAnnouncementAtMs = now
                lastAnnouncementHadCallerInfo = hasNumber
            }
            activeAnnouncementJob?.cancel()
        }

        WakeWordServiceCoordinator.pauseForCall(appContext)

        val job = scope.launch {
            try {
                if (waitForScreening) {
                    delay(SCREENING_WAIT_MS)
                    val handledByScreening = synchronized(stateLock) {
                        !isCallActiveOrRinging ||
                            (System.currentTimeMillis() - lastAnnouncementAtMs < DEDUP_WINDOW_MS && lastAnnouncementHadCallerInfo)
                    }
                    if (handledByScreening) return@launch

                    synchronized(stateLock) {
                        lastAnnouncementAtMs = System.currentTimeMillis()
                        lastAnnouncementHadCallerInfo = false
                    }
                }

                val stillRinging = synchronized(stateLock) { isCallActiveOrRinging }
                if (!stillRinging) return@launch

                val resolvedName = if (hasNumber) {
                    withContext(Dispatchers.IO) {
                        ContactLookupHelper.lookupDisplayNameByPhoneNumber(appContext, phoneNumber)
                    }
                } else {
                    null
                }
                announceResolvedCall(appContext, resolvedName, config)
            } finally {
                runCatching { pendingResult?.finish() }
            }
        }
        synchronized(stateLock) {
            activeAnnouncementJob = job
        }
    }

    fun onCallStateEndedOrAnswered(context: Context, isIdle: Boolean) {
        val appContext = context.applicationContext
        synchronized(stateLock) {
            isCallActiveOrRinging = false
            activeAnnouncementJob?.cancel()
            activeAnnouncementJob = null
            if (isIdle) {
                lastAnnouncementAtMs = 0L
                lastAnnouncementHadCallerInfo = false
            }
        }
        stopTtsAndFocus(appContext)
        if (isIdle) {
            WakeWordServiceCoordinator.resumeAfterCall(appContext)
        }
    }

    private suspend fun announceResolvedCall(
        appContext: Context,
        callerName: String?,
        config: KeepAliveConfig,
    ) {
        val language = config.resolvedLanguage
        val text = VoiceAnnouncementFormatter.formatIncomingCall(
            callerName = callerName,
            language = language,
        )
        speakCallAnnouncement(
            appContext = appContext,
            text = text,
            language = language,
            config = config,
        )
    }

    private suspend fun speakCallAnnouncement(
        appContext: Context,
        text: String,
        language: AppLanguage,
        config: KeepAliveConfig,
    ) {
        if (!ensureTtsReady(appContext, language, config.effectivePreferFemaleVoice, config.preferredVoiceName)) {
            return
        }
        val engine = tts ?: return
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

        requestCallAudioFocus(audioManager, config.callAnnouncementTiming)

        val utteranceId = UUID.randomUUID().toString()
        val completion = CompletableDeferred<Unit>()

        try {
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

                val params = Bundle().apply {
                    putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, config.voiceVolume)
                }
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()

                runCatching {
                    engine.setAudioAttributes(attrs)
                    engine.setSpeechRate(VoiceSynthesisConfig.clampSpeechRate(config.speechRate))
                    engine.setPitch(VoiceSynthesisConfig.clampVoicePitch(config.voicePitch))
                    val res = engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
                    if (res != TextToSpeech.SUCCESS) {
                        completion.complete(Unit)
                    }
                }.onFailure {
                    completion.complete(Unit)
                }
            }

            withTimeoutOrNull(6_000L) { completion.await() }
        } finally {
            abandonCallAudioFocus(audioManager)
        }
    }

    private fun stopTtsAndFocus(appContext: Context) {
        runCatching { tts?.stop() }
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        abandonCallAudioFocus(audioManager)
    }

    private suspend fun ensureTtsReady(
        appContext: Context,
        language: AppLanguage,
        preferFemale: Boolean,
        preferredVoiceName: String?,
    ): Boolean {
        val current = tts
        if (current != null && isTtsReady) {
            applyVoiceSelection(current, language, preferFemale, preferredVoiceName)
            return true
        }

        val deferred = synchronized(stateLock) {
            ttsDeferred ?: CompletableDeferred<Boolean>().also { created ->
                ttsDeferred = created
                runCatching {
                    lateinit var engine: TextToSpeech
                    engine = TextToSpeech(appContext) { status ->
                        if (status == TextToSpeech.SUCCESS) {
                            tts = engine
                            isTtsReady = true
                            created.complete(true)
                        } else {
                            isTtsReady = false
                            created.complete(false)
                        }
                    }
                }.onFailure {
                    isTtsReady = false
                    created.complete(false)
                }
            }
        }

        val ready = withTimeoutOrNull(2_000L) { deferred.await() } ?: false
        if (ready) {
            tts?.let { applyVoiceSelection(it, language, preferFemale, preferredVoiceName) }
        }
        return ready
    }

    private fun applyVoiceSelection(
        engine: TextToSpeech,
        language: AppLanguage,
        preferFemale: Boolean,
        preferredVoiceName: String?,
    ) {
        val locale = Locale.forLanguageTag(language.recognitionTag)
        runCatching { engine.setLanguage(locale) }
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        if (!preferredVoiceName.isNullOrBlank()) {
            val chosen = voices.firstOrNull { it.name == preferredVoiceName }
            if (chosen != null) {
                runCatching { engine.voice = chosen }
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
                targetLanguageCode = language.languageCode,
                preferFemale = preferFemale,
            )
        }
        if (bestVoice != null) {
            runCatching { engine.voice = bestVoice }
        }
    }

    private fun requestCallAudioFocus(
        audioManager: AudioManager?,
        timing: CallAnnouncementTiming,
    ) {
        audioManager ?: return
        val focusGain = if (timing == CallAnnouncementTiming.BEFORE_RINGTONE) {
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE
        } else {
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val req = AudioFocusRequest.Builder(focusGain)
                .setAudioAttributes(attrs)
                .setAcceptsDelayedFocusGain(false)
                .build()
            audioFocusRequest = req
            runCatching { audioManager.requestAudioFocus(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, focusGain)
            }
        }
    }

    private fun abandonCallAudioFocus(audioManager: AudioManager?) {
        audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { req ->
                runCatching { audioManager.abandonAudioFocusRequest(req) }
            }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            runCatching { audioManager.abandonAudioFocus(null) }
        }
    }
}
