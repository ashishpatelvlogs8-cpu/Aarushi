package com.example.voice

import android.content.Context
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.VoiceAssistantMode

data class KeepAliveConfig(
    val enabled: Boolean,
    val wakePhrase: String,
    val languageTag: String,
    val offlineMode: WakeWordOfflineMode,
    val autoSpeak: Boolean,
    val continuousConversationMode: Boolean,
    val beepSoundEnabled: Boolean,
    val shayariModeEnabled: Boolean,
    val storyModeEnabled: Boolean,
    val jokeModeEnabled: Boolean,
    val incomingCallAnnouncementEnabled: Boolean,
    val callAnnouncementTiming: CallAnnouncementTiming,
    val appLaunchAnnouncementEnabled: Boolean,
    val preferFemaleVoice: Boolean,
    val voiceVolume: Float,
    val speechRate: Float,
    val voicePitch: Float,
    val preferredVoiceName: String?,
    val voiceAssistantMode: VoiceAssistantMode = VoiceAssistantMode.OLD_ASSISTANT,
) {
    val resolvedLanguage: AppLanguage
        get() = if (languageTag.startsWith("hi", ignoreCase = true)) {
            AppLanguage.HINDI
        } else {
            AppLanguage.ENGLISH
        }

    val isNewFemaleAssistant: Boolean
        get() = voiceAssistantMode == VoiceAssistantMode.NEW_FEMALE_ASSISTANT

    val effectiveAutoSpeak: Boolean
        get() = if (isNewFemaleAssistant) true else autoSpeak

    val effectiveContinuousConversation: Boolean
        get() = if (isNewFemaleAssistant) true else continuousConversationMode

    val effectiveBeepSoundEnabled: Boolean
        get() = if (isNewFemaleAssistant) false else beepSoundEnabled

    val effectivePreferFemaleVoice: Boolean
        get() = if (isNewFemaleAssistant) true else preferFemaleVoice
}

object WakeWordKeepAliveStore {
    private const val PREFS_NAME = "arushi_wake_keepalive"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_PHRASE = "wake_phrase"
    private const val KEY_LANGUAGE_TAG = "language_tag"
    private const val KEY_OFFLINE_MODE = "offline_mode"
    private const val KEY_AUTO_SPEAK = "auto_speak"
    private const val KEY_CONTINUOUS_CONVERSATION = "continuous_conversation"
    private const val KEY_BEEP_SOUND = "beep_sound"
    private const val KEY_SHAYARI_MODE = "shayari_mode"
    private const val KEY_STORY_MODE = "story_mode"
    private const val KEY_JOKE_MODE = "joke_mode"
    private const val KEY_INCOMING_CALL_ANNOUNCEMENT = "incoming_call_announcement"
    private const val KEY_CALL_ANNOUNCEMENT_TIMING = "call_announcement_timing"
    private const val KEY_APP_LAUNCH_ANNOUNCEMENT = "app_launch_announcement"
    private const val KEY_PREFER_FEMALE_VOICE = "prefer_female_voice"
    private const val KEY_VOICE_VOLUME = "voice_volume"
    private const val KEY_SPEECH_RATE = "speech_rate"
    private const val KEY_VOICE_PITCH = "voice_pitch"
    private const val KEY_PREFERRED_VOICE_NAME = "preferred_voice_name"
    private const val KEY_VOICE_ASSISTANT_MODE = "voice_assistant_mode"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveConfig(
        context: Context,
        enabled: Boolean? = null,
        wakePhrase: String? = null,
        languageTag: String? = null,
        offlineMode: WakeWordOfflineMode? = null,
        autoSpeak: Boolean? = null,
        continuousConversationMode: Boolean? = null,
        beepSoundEnabled: Boolean? = null,
        shayariModeEnabled: Boolean? = null,
        storyModeEnabled: Boolean? = null,
        jokeModeEnabled: Boolean? = null,
        incomingCallAnnouncementEnabled: Boolean? = null,
        callAnnouncementTiming: CallAnnouncementTiming? = null,
        appLaunchAnnouncementEnabled: Boolean? = null,
        preferFemaleVoice: Boolean? = null,
        voiceVolume: Float? = null,
        speechRate: Float? = null,
        voicePitch: Float? = null,
        preferredVoiceName: String? = null,
        clearPreferredVoiceName: Boolean = false,
        voiceAssistantMode: VoiceAssistantMode? = null,
    ) {
        prefs(context).edit().apply {
            if (enabled != null) putBoolean(KEY_ENABLED, enabled)
            if (!wakePhrase.isNullOrBlank()) putString(KEY_PHRASE, wakePhrase)
            if (!languageTag.isNullOrBlank()) putString(KEY_LANGUAGE_TAG, languageTag)
            if (offlineMode != null) putString(KEY_OFFLINE_MODE, offlineMode.name)
            if (autoSpeak != null) putBoolean(KEY_AUTO_SPEAK, autoSpeak)
            if (continuousConversationMode != null) {
                putBoolean(KEY_CONTINUOUS_CONVERSATION, continuousConversationMode)
            }
            if (beepSoundEnabled != null) putBoolean(KEY_BEEP_SOUND, beepSoundEnabled)
            if (shayariModeEnabled != null) putBoolean(KEY_SHAYARI_MODE, shayariModeEnabled)
            if (storyModeEnabled != null) putBoolean(KEY_STORY_MODE, storyModeEnabled)
            if (jokeModeEnabled != null) putBoolean(KEY_JOKE_MODE, jokeModeEnabled)
            if (incomingCallAnnouncementEnabled != null) {
                putBoolean(KEY_INCOMING_CALL_ANNOUNCEMENT, incomingCallAnnouncementEnabled)
            }
            if (callAnnouncementTiming != null) {
                putString(KEY_CALL_ANNOUNCEMENT_TIMING, callAnnouncementTiming.name)
            }
            if (appLaunchAnnouncementEnabled != null) {
                putBoolean(KEY_APP_LAUNCH_ANNOUNCEMENT, appLaunchAnnouncementEnabled)
            }
            if (preferFemaleVoice != null) putBoolean(KEY_PREFER_FEMALE_VOICE, preferFemaleVoice)
            if (voiceVolume != null) {
                putFloat(KEY_VOICE_VOLUME, VoiceSynthesisConfig.clampVoiceVolume(voiceVolume))
            }
            if (speechRate != null) putFloat(KEY_SPEECH_RATE, speechRate)
            if (voicePitch != null) putFloat(KEY_VOICE_PITCH, voicePitch)
            if (clearPreferredVoiceName) {
                remove(KEY_PREFERRED_VOICE_NAME)
            } else if (!preferredVoiceName.isNullOrBlank()) {
                putString(KEY_PREFERRED_VOICE_NAME, preferredVoiceName)
            }
            if (voiceAssistantMode != null) {
                putString(KEY_VOICE_ASSISTANT_MODE, voiceAssistantMode.name)
            }
            apply()
        }
    }

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, true)

    fun loadConfig(context: Context): KeepAliveConfig {
        val p = prefs(context)
        val offlineRaw = p.getString(KEY_OFFLINE_MODE, WakeWordOfflineMode.AUTO_FALLBACK.name)
            ?: WakeWordOfflineMode.AUTO_FALLBACK.name
        val offlineMode = runCatching { WakeWordOfflineMode.valueOf(offlineRaw) }
            .getOrDefault(WakeWordOfflineMode.AUTO_FALLBACK)

        val timingRaw = p.getString(KEY_CALL_ANNOUNCEMENT_TIMING, CallAnnouncementTiming.WITH_RINGTONE.name)
            ?: CallAnnouncementTiming.WITH_RINGTONE.name
        val timing = runCatching { CallAnnouncementTiming.valueOf(timingRaw) }
            .getOrDefault(CallAnnouncementTiming.WITH_RINGTONE)

        val assistantModeRaw = p.getString(KEY_VOICE_ASSISTANT_MODE, VoiceAssistantMode.OLD_ASSISTANT.name)
            ?: VoiceAssistantMode.OLD_ASSISTANT.name
        val assistantMode = runCatching { VoiceAssistantMode.valueOf(assistantModeRaw) }
            .getOrDefault(VoiceAssistantMode.OLD_ASSISTANT)

        return KeepAliveConfig(
            enabled = p.getBoolean(KEY_ENABLED, true),
            wakePhrase = p.getString(KEY_PHRASE, "Hey Arushi")?.takeIf { it.isNotBlank() } ?: "Hey Arushi",
            languageTag = p.getString(KEY_LANGUAGE_TAG, AppLanguage.HINDI.recognitionTag)
                ?.takeIf { it.isNotBlank() } ?: AppLanguage.HINDI.recognitionTag,
            offlineMode = offlineMode,
            autoSpeak = p.getBoolean(KEY_AUTO_SPEAK, true),
            continuousConversationMode = p.getBoolean(KEY_CONTINUOUS_CONVERSATION, true),
            beepSoundEnabled = p.getBoolean(KEY_BEEP_SOUND, false),
            shayariModeEnabled = p.getBoolean(KEY_SHAYARI_MODE, true),
            storyModeEnabled = p.getBoolean(KEY_STORY_MODE, true),
            jokeModeEnabled = p.getBoolean(KEY_JOKE_MODE, true),
            incomingCallAnnouncementEnabled = p.getBoolean(KEY_INCOMING_CALL_ANNOUNCEMENT, true),
            callAnnouncementTiming = timing,
            appLaunchAnnouncementEnabled = p.getBoolean(KEY_APP_LAUNCH_ANNOUNCEMENT, true),
            preferFemaleVoice = p.getBoolean(KEY_PREFER_FEMALE_VOICE, true),
            voiceVolume = VoiceSynthesisConfig.clampVoiceVolume(
                p.getFloat(KEY_VOICE_VOLUME, VoiceSynthesisConfig.DEFAULT_VOICE_VOLUME),
            ),
            speechRate = p.getFloat(KEY_SPEECH_RATE, VoiceSynthesisConfig.DEFAULT_SPEECH_RATE),
            voicePitch = p.getFloat(KEY_VOICE_PITCH, VoiceSynthesisConfig.DEFAULT_VOICE_PITCH),
            preferredVoiceName = p.getString(KEY_PREFERRED_VOICE_NAME, null)?.takeIf { it.isNotBlank() },
            voiceAssistantMode = assistantMode,
        )
    }
}
