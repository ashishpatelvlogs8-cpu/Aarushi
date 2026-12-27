package com.example.data.preferences

import android.content.Context
import androidx.annotation.StringRes
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import com.example.voice.CallAnnouncementTiming
import com.example.voice.VoiceSynthesisConfig
import com.example.voice.WakeWordOfflineMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.voiceDataStore: DataStore<Preferences> by preferencesDataStore(name = "arushi_prefs")

enum class AppLanguage(
    val languageCode: String,
    val recognitionTag: String,
    val nativeLabel: String,
    val shortBadge: String,
) {
    ENGLISH("en", "en-IN", "English", "EN"),
    HINDI("hi", "hi-IN", "हिन्दी", "हिं"),
}

enum class PersonaStyle(val label: String, val tagline: String) {
    JARVIS_CONCISE("JARVIS Tactical", "Crisp, precise, mission-ready briefings"),
    FRIENDLY_COMPANION("Warm Companion", "Conversational, upbeat personal assistant"),
    BILINGUAL_HINGLISH("Bilingual Hinglish", "Natural mix of English & Hindi"),
}

enum class ReactorColorTheme(@StringRes val labelRes: Int) {
    NEON_BLUE(R.string.reactor_theme_neon_blue),
    IRON_MAN_GOLD(R.string.reactor_theme_iron_man_gold),
    CYBERPUNK_PURPLE(R.string.reactor_theme_cyberpunk_purple),
    EMERALD_PULSE(R.string.reactor_theme_emerald_pulse),
    CRIMSON_OVERDRIVE(R.string.reactor_theme_crimson_overdrive),
}

enum class HudColorTheme(
    @StringRes val labelRes: Int,
    @StringRes val subtitleRes: Int,
    val matchingReactorTheme: ReactorColorTheme,
) {
    CYBERPUNK_CYAN(
        labelRes = R.string.hud_theme_cyberpunk_cyan,
        subtitleRes = R.string.hud_theme_cyberpunk_cyan_sub,
        matchingReactorTheme = ReactorColorTheme.NEON_BLUE,
    ),
    IRON_MAN_GOLD_RED(
        labelRes = R.string.hud_theme_iron_man,
        subtitleRes = R.string.hud_theme_iron_man_sub,
        matchingReactorTheme = ReactorColorTheme.IRON_MAN_GOLD,
    ),
    MATRIX_GREEN(
        labelRes = R.string.hud_theme_matrix_green,
        subtitleRes = R.string.hud_theme_matrix_green_sub,
        matchingReactorTheme = ReactorColorTheme.EMERALD_PULSE,
    ),
    NEON_AMETHYST(
        labelRes = R.string.hud_theme_neon_amethyst,
        subtitleRes = R.string.hud_theme_neon_amethyst_sub,
        matchingReactorTheme = ReactorColorTheme.CYBERPUNK_PURPLE,
    ),
    CRIMSON_OVERDRIVE(
        labelRes = R.string.hud_theme_crimson_tactical,
        subtitleRes = R.string.hud_theme_crimson_tactical_sub,
        matchingReactorTheme = ReactorColorTheme.CRIMSON_OVERDRIVE,
    ),
}

enum class VoiceAssistantMode {
    OLD_ASSISTANT,
    NEW_FEMALE_ASSISTANT,
}

data class VoicePreferences(
    val appLanguage: AppLanguage = AppLanguage.HINDI,
    val autoSpeak: Boolean = true,
    val incomingCallAnnouncementEnabled: Boolean = true,
    val callAnnouncementTiming: CallAnnouncementTiming = CallAnnouncementTiming.WITH_RINGTONE,
    val appLaunchAnnouncementEnabled: Boolean = true,
    val preferFemaleVoice: Boolean = true,
    val voiceVolume: Float = VoiceSynthesisConfig.DEFAULT_VOICE_VOLUME,
    val handsFreeMode: Boolean = false,
    val continuousConversationMode: Boolean = true,
    val wakeWordEnabled: Boolean = true,
    val wakeWordPhrase: String = "Hey Arushi",
    val wakeWordOfflineMode: WakeWordOfflineMode = WakeWordOfflineMode.AUTO_FALLBACK,
    val beepSoundEnabled: Boolean = false,
    val shayariModeEnabled: Boolean = true,
    val storyModeEnabled: Boolean = true,
    val jokeModeEnabled: Boolean = true,
    val speechRate: Float = VoiceSynthesisConfig.DEFAULT_SPEECH_RATE,
    val voicePitch: Float = VoiceSynthesisConfig.DEFAULT_VOICE_PITCH,
    val preferredVoiceName: String? = null,
    val assistantName: String = VoicePreferencesRepository.DEFAULT_ASSISTANT_NAME,
    val personalityPrompt: String = "",
    val personaStyle: PersonaStyle = PersonaStyle.JARVIS_CONCISE,
    val reactorTheme: ReactorColorTheme = ReactorColorTheme.NEON_BLUE,
    val hudTheme: HudColorTheme = HudColorTheme.CYBERPUNK_CYAN,
    val syncReactorWithHudTheme: Boolean = true,
    val hapticFeedback: Boolean = true,
    val darkHudTheme: Boolean = true,
    val newFeatureNotificationsEnabled: Boolean = true,
    val appUpdateNotificationsEnabled: Boolean = true,
    val importantAnnouncementsEnabled: Boolean = true,
    val updateCheckIntervalHours: Int = 12,
    val updateFeedUrl: String = "",
    val lastUpdateCheckedAtMs: Long = 0L,
    val lastNotifiedUpdateId: String = "",
    val lastNotifiedVersionCode: Int = 0,
    val dismissedBannerReleaseId: String = "",
    val deferredUpdateVersionCode: Int = 0,
    val deferredUntilTimestampMs: Long = 0L,
    val voiceAssistantMode: VoiceAssistantMode = VoiceAssistantMode.OLD_ASSISTANT,
) {
    val isNewFemaleAssistant: Boolean
        get() = voiceAssistantMode == VoiceAssistantMode.NEW_FEMALE_ASSISTANT

    val effectivePreferFemaleVoice: Boolean
        get() = if (isNewFemaleAssistant) true else preferFemaleVoice

    val effectiveAutoSpeak: Boolean
        get() = if (isNewFemaleAssistant) true else autoSpeak

    val effectiveContinuousConversation: Boolean
        get() = if (isNewFemaleAssistant) true else continuousConversationMode

    val effectiveBeepSoundEnabled: Boolean
        get() = if (isNewFemaleAssistant) false else beepSoundEnabled
}

class VoicePreferencesRepository(private val context: Context) {
    private object Keys {
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val INCOMING_CALL_ANNOUNCEMENT = booleanPreferencesKey("incoming_call_announcement")
        val CALL_ANNOUNCEMENT_TIMING = stringPreferencesKey("call_announcement_timing")
        val APP_LAUNCH_ANNOUNCEMENT = booleanPreferencesKey("app_launch_announcement")
        val PREFER_FEMALE_VOICE = booleanPreferencesKey("prefer_female_voice")
        val VOICE_VOLUME = floatPreferencesKey("voice_volume")
        val HANDS_FREE_MODE = booleanPreferencesKey("hands_free_mode")
        val CONTINUOUS_CONVERSATION_MODE = booleanPreferencesKey("continuous_conversation_mode")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val WAKE_WORD_PHRASE = stringPreferencesKey("wake_word_phrase")
        val WAKE_WORD_OFFLINE_MODE = stringPreferencesKey("wake_word_offline_mode")
        val BEEP_SOUND_ENABLED = booleanPreferencesKey("beep_sound_enabled")
        val SHAYARI_MODE_ENABLED = booleanPreferencesKey("shayari_mode_enabled")
        val STORY_MODE_ENABLED = booleanPreferencesKey("story_mode_enabled")
        val JOKE_MODE_ENABLED = booleanPreferencesKey("joke_mode_enabled")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val PREFERRED_VOICE_NAME = stringPreferencesKey("preferred_voice_name")
        val ASSISTANT_NAME = stringPreferencesKey("assistant_name")
        val PERSONALITY_PROMPT = stringPreferencesKey("personality_prompt")
        val PERSONA_STYLE = stringPreferencesKey("persona_style")
        val REACTOR_THEME = stringPreferencesKey("reactor_theme")
        val HUD_COLOR_THEME = stringPreferencesKey("hud_color_theme")
        val SYNC_REACTOR_WITH_HUD = booleanPreferencesKey("sync_reactor_with_hud")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val DARK_HUD_THEME = booleanPreferencesKey("dark_hud_theme")
        val NOTIF_NEW_FEATURES = booleanPreferencesKey("notif_new_features")
        val NOTIF_APP_UPDATES = booleanPreferencesKey("notif_app_updates")
        val NOTIF_IMPORTANT_ANNOUNCEMENTS = booleanPreferencesKey("notif_important_announcements")
        val UPDATE_CHECK_INTERVAL_HOURS = intPreferencesKey("update_check_interval_hours")
        val UPDATE_FEED_URL = stringPreferencesKey("update_feed_url")
        val LAST_UPDATE_CHECKED_AT_MS = longPreferencesKey("last_update_checked_at_ms")
        val LAST_NOTIFIED_UPDATE_ID = stringPreferencesKey("last_notified_update_id")
        val LAST_NOTIFIED_VERSION_CODE = intPreferencesKey("last_notified_version_code")
        val DISMISSED_BANNER_RELEASE_ID = stringPreferencesKey("dismissed_banner_release_id")
        val DEFERRED_UPDATE_VERSION_CODE = intPreferencesKey("deferred_update_version_code")
        val DEFERRED_UNTIL_TIMESTAMP_MS = longPreferencesKey("deferred_until_timestamp_ms")
        val VOICE_ASSISTANT_MODE = stringPreferencesKey("voice_assistant_mode")
    }

    val preferences: Flow<VoicePreferences> = context.voiceDataStore.data.map { prefs ->
        val languageName = prefs[Keys.APP_LANGUAGE] ?: AppLanguage.HINDI.name
        val appLanguage = runCatching { AppLanguage.valueOf(languageName) }
            .getOrDefault(AppLanguage.HINDI)

        val personaName = prefs[Keys.PERSONA_STYLE] ?: PersonaStyle.JARVIS_CONCISE.name
        val persona = runCatching { PersonaStyle.valueOf(personaName) }
            .getOrDefault(PersonaStyle.JARVIS_CONCISE)

        val reactorThemeName = prefs[Keys.REACTOR_THEME] ?: ReactorColorTheme.NEON_BLUE.name
        val reactorTheme = runCatching { ReactorColorTheme.valueOf(reactorThemeName) }
            .getOrDefault(ReactorColorTheme.NEON_BLUE)

        val hudThemeName = prefs[Keys.HUD_COLOR_THEME] ?: HudColorTheme.CYBERPUNK_CYAN.name
        val hudTheme = runCatching { HudColorTheme.valueOf(hudThemeName) }
            .getOrDefault(HudColorTheme.CYBERPUNK_CYAN)

        val offlineModeName = prefs[Keys.WAKE_WORD_OFFLINE_MODE] ?: WakeWordOfflineMode.AUTO_FALLBACK.name
        val offlineMode = runCatching { WakeWordOfflineMode.valueOf(offlineModeName) }
            .getOrDefault(WakeWordOfflineMode.AUTO_FALLBACK)

        val timingName = prefs[Keys.CALL_ANNOUNCEMENT_TIMING] ?: CallAnnouncementTiming.WITH_RINGTONE.name
        val callTiming = runCatching { CallAnnouncementTiming.valueOf(timingName) }
            .getOrDefault(CallAnnouncementTiming.WITH_RINGTONE)

        val assistantModeName = prefs[Keys.VOICE_ASSISTANT_MODE] ?: VoiceAssistantMode.OLD_ASSISTANT.name
        val assistantMode = runCatching { VoiceAssistantMode.valueOf(assistantModeName) }
            .getOrDefault(VoiceAssistantMode.OLD_ASSISTANT)

        VoicePreferences(
            appLanguage = appLanguage,
            autoSpeak = prefs[Keys.AUTO_SPEAK] ?: true,
            incomingCallAnnouncementEnabled = prefs[Keys.INCOMING_CALL_ANNOUNCEMENT] ?: true,
            callAnnouncementTiming = callTiming,
            appLaunchAnnouncementEnabled = prefs[Keys.APP_LAUNCH_ANNOUNCEMENT] ?: true,
            preferFemaleVoice = prefs[Keys.PREFER_FEMALE_VOICE] ?: true,
            voiceVolume = VoiceSynthesisConfig.clampVoiceVolume(
                prefs[Keys.VOICE_VOLUME] ?: VoiceSynthesisConfig.DEFAULT_VOICE_VOLUME,
            ),
            handsFreeMode = prefs[Keys.HANDS_FREE_MODE] ?: false,
            continuousConversationMode = prefs[Keys.CONTINUOUS_CONVERSATION_MODE] ?: true,
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: true,
            wakeWordPhrase = prefs[Keys.WAKE_WORD_PHRASE] ?: "Hey Arushi",
            wakeWordOfflineMode = offlineMode,
            beepSoundEnabled = prefs[Keys.BEEP_SOUND_ENABLED] ?: false,
            shayariModeEnabled = prefs[Keys.SHAYARI_MODE_ENABLED] ?: true,
            storyModeEnabled = prefs[Keys.STORY_MODE_ENABLED] ?: true,
            jokeModeEnabled = prefs[Keys.JOKE_MODE_ENABLED] ?: true,
            speechRate = VoiceSynthesisConfig.clampSpeechRate(
                prefs[Keys.SPEECH_RATE] ?: VoiceSynthesisConfig.DEFAULT_SPEECH_RATE
            ),
            voicePitch = VoiceSynthesisConfig.clampVoicePitch(
                prefs[Keys.VOICE_PITCH] ?: VoiceSynthesisConfig.DEFAULT_VOICE_PITCH
            ),
            preferredVoiceName = prefs[Keys.PREFERRED_VOICE_NAME],
            assistantName = sanitizeAssistantName(prefs[Keys.ASSISTANT_NAME] ?: DEFAULT_ASSISTANT_NAME),
            personalityPrompt = sanitizePersonalityPrompt(prefs[Keys.PERSONALITY_PROMPT] ?: ""),
            personaStyle = persona,
            reactorTheme = reactorTheme,
            hudTheme = hudTheme,
            syncReactorWithHudTheme = prefs[Keys.SYNC_REACTOR_WITH_HUD] ?: true,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            darkHudTheme = prefs[Keys.DARK_HUD_THEME] ?: true,
            newFeatureNotificationsEnabled = prefs[Keys.NOTIF_NEW_FEATURES] ?: true,
            appUpdateNotificationsEnabled = prefs[Keys.NOTIF_APP_UPDATES] ?: true,
            importantAnnouncementsEnabled = prefs[Keys.NOTIF_IMPORTANT_ANNOUNCEMENTS] ?: true,
            updateCheckIntervalHours = (prefs[Keys.UPDATE_CHECK_INTERVAL_HOURS] ?: 12).coerceIn(1, 72),
            updateFeedUrl = prefs[Keys.UPDATE_FEED_URL] ?: "",
            lastUpdateCheckedAtMs = prefs[Keys.LAST_UPDATE_CHECKED_AT_MS] ?: 0L,
            lastNotifiedUpdateId = prefs[Keys.LAST_NOTIFIED_UPDATE_ID] ?: "",
            lastNotifiedVersionCode = prefs[Keys.LAST_NOTIFIED_VERSION_CODE] ?: 0,
            dismissedBannerReleaseId = prefs[Keys.DISMISSED_BANNER_RELEASE_ID] ?: "",
            deferredUpdateVersionCode = prefs[Keys.DEFERRED_UPDATE_VERSION_CODE] ?: 0,
            deferredUntilTimestampMs = prefs[Keys.DEFERRED_UNTIL_TIMESTAMP_MS] ?: 0L,
            voiceAssistantMode = assistantMode,
        )
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.voiceDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.voiceDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setIncomingCallAnnouncementEnabled(enabled: Boolean) {
        context.voiceDataStore.edit { it[Keys.INCOMING_CALL_ANNOUNCEMENT] = enabled }
    }

    suspend fun setCallAnnouncementTiming(timing: CallAnnouncementTiming) {
        context.voiceDataStore.edit { it[Keys.CALL_ANNOUNCEMENT_TIMING] = timing.name }
    }

    suspend fun setAppLaunchAnnouncementEnabled(enabled: Boolean) {
        context.voiceDataStore.edit { it[Keys.APP_LAUNCH_ANNOUNCEMENT] = enabled }
    }

    suspend fun setPreferFemaleVoice(enabled: Boolean) {
        context.voiceDataStore.edit { it[Keys.PREFER_FEMALE_VOICE] = enabled }
    }

    suspend fun setVoiceVolume(volume: Float) {
        context.voiceDataStore.edit {
            it[Keys.VOICE_VOLUME] = VoiceSynthesisConfig.clampVoiceVolume(volume)
        }
    }

    suspend fun setHandsFreeMode(enabled: Boolean) {
        context.voiceDataStore.edit { it[Keys.HANDS_FREE_MODE] = enabled }
    }

    suspend fun setContinuousConversationMode(enabled: Boolean) {
        context.voiceDataStore.edit { it[Keys.CONTINUOUS_CONVERSATION_MODE] = enabled }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.voiceDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setWakeWordPhrase(phrase: String) {
        val clean = com.example.voice.WakeWordMatcher.sanitizePhrase(phrase).ifBlank { "Hey Arushi" }
        context.voiceDataStore.edit { it[Keys.WAKE_WORD_PHRASE] = clean }
    }

    suspend fun setWakeWordOfflineMode(mode: WakeWordOfflineMode) {
        context.voiceDataStore.edit { it[Keys.WAKE_WORD_OFFLINE_MODE] = mode.name }
    }

    suspend fun setBeepSoundEnabled(enabled: Boolean) {
        context.voiceDataStore.edit { it[Keys.BEEP_SOUND_ENABLED] = enabled }
    }

    suspend fun setShayariModeEnabled(enabled: Boolean) {
        context.voiceDataStore.edit { it[Keys.SHAYARI_MODE_ENABLED] = enabled }
    }

    suspend fun setStoryModeEnabled(enabled: Boolean) {
        context.voiceDataStore.edit { it[Keys.STORY_MODE_ENABLED] = enabled }
    }

    suspend fun setJokeModeEnabled(enabled: Boolean) {
        context.voiceDataStore.edit { it[Keys.JOKE_MODE_ENABLED] = enabled }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.voiceDataStore.edit {
            it[Keys.SPEECH_RATE] = VoiceSynthesisConfig.clampSpeechRate(rate)
        }
    }

    suspend fun setVoicePitch(pitch: Float) {
        context.voiceDataStore.edit {
            it[Keys.VOICE_PITCH] = VoiceSynthesisConfig.clampVoicePitch(pitch)
        }
    }

    suspend fun setPreferredVoiceName(voiceName: String?) {
        context.voiceDataStore.edit {
            if (voiceName.isNullOrBlank()) {
                it.remove(Keys.PREFERRED_VOICE_NAME)
            } else {
                it[Keys.PREFERRED_VOICE_NAME] = voiceName
            }
        }
    }

    suspend fun setAssistantName(name: String) {
        val clean = sanitizeAssistantName(name)
        context.voiceDataStore.edit { it[Keys.ASSISTANT_NAME] = clean }
    }

    suspend fun setPersonalityPrompt(prompt: String) {
        val clean = sanitizePersonalityPrompt(prompt)
        context.voiceDataStore.edit {
            if (clean.isBlank()) {
                it.remove(Keys.PERSONALITY_PROMPT)
            } else {
                it[Keys.PERSONALITY_PROMPT] = clean
            }
        }
    }

    suspend fun resetAssistantProfileDefaults() {
        context.voiceDataStore.edit {
            it[Keys.ASSISTANT_NAME] = DEFAULT_ASSISTANT_NAME
            it[Keys.PERSONA_STYLE] = PersonaStyle.JARVIS_CONCISE.name
            it.remove(Keys.PERSONALITY_PROMPT)
        }
    }

    suspend fun setPersonaStyle(style: PersonaStyle) {
        context.voiceDataStore.edit { it[Keys.PERSONA_STYLE] = style.name }
    }

    suspend fun setReactorTheme(theme: ReactorColorTheme) {
        context.voiceDataStore.edit { it[Keys.REACTOR_THEME] = theme.name }
    }

    suspend fun setHudTheme(theme: HudColorTheme) {
        context.voiceDataStore.edit { prefs ->
            prefs[Keys.HUD_COLOR_THEME] = theme.name
            val sync = prefs[Keys.SYNC_REACTOR_WITH_HUD] ?: true
            if (sync) {
                prefs[Keys.REACTOR_THEME] = theme.matchingReactorTheme.name
            }
        }
    }

    suspend fun setSyncReactorWithHudTheme(sync: Boolean) {
        context.voiceDataStore.edit { prefs ->
            prefs[Keys.SYNC_REACTOR_WITH_HUD] = sync
            if (sync) {
                val hudThemeName = prefs[Keys.HUD_COLOR_THEME] ?: HudColorTheme.CYBERPUNK_CYAN.name
                val hudTheme = runCatching { HudColorTheme.valueOf(hudThemeName) }
                    .getOrDefault(HudColorTheme.CYBERPUNK_CYAN)
                prefs[Keys.REACTOR_THEME] = hudTheme.matchingReactorTheme.name
            }
        }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.voiceDataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun setDarkHudTheme(enabled: Boolean) {
        context.voiceDataStore.edit { it[Keys.DARK_HUD_THEME] = enabled }
    }

    suspend fun resetVoiceSynthesisDefaults() {
        context.voiceDataStore.edit {
            it[Keys.SPEECH_RATE] = VoiceSynthesisConfig.DEFAULT_SPEECH_RATE
            it[Keys.VOICE_PITCH] = VoiceSynthesisConfig.DEFAULT_VOICE_PITCH
            it[Keys.VOICE_VOLUME] = VoiceSynthesisConfig.DEFAULT_VOICE_VOLUME
            it[Keys.PREFER_FEMALE_VOICE] = true
            it.remove(Keys.PREFERRED_VOICE_NAME)
        }
    }

    suspend fun setNewFeatureNotificationsEnabled(enabled: Boolean) {
        context.voiceDataStore.edit { it[Keys.NOTIF_NEW_FEATURES] = enabled }
    }

    suspend fun setAppUpdateNotificationsEnabled(enabled: Boolean) {
        context.voiceDataStore.edit { it[Keys.NOTIF_APP_UPDATES] = enabled }
    }

    suspend fun setImportantAnnouncementsEnabled(enabled: Boolean) {
        context.voiceDataStore.edit { it[Keys.NOTIF_IMPORTANT_ANNOUNCEMENTS] = enabled }
    }

    suspend fun setUpdateFeedUrl(url: String) {
        context.voiceDataStore.edit { it[Keys.UPDATE_FEED_URL] = url.trim() }
    }

    suspend fun setUpdateCheckIntervalHours(hours: Int) {
        context.voiceDataStore.edit { it[Keys.UPDATE_CHECK_INTERVAL_HOURS] = hours.coerceIn(1, 72) }
    }

    suspend fun recordUpdateChecked(timestampMs: Long) {
        context.voiceDataStore.edit { it[Keys.LAST_UPDATE_CHECKED_AT_MS] = timestampMs }
    }

    suspend fun markUpdateNotified(releaseId: String, versionCode: Int) {
        context.voiceDataStore.edit {
            it[Keys.LAST_NOTIFIED_UPDATE_ID] = releaseId
            if (versionCode > (it[Keys.LAST_NOTIFIED_VERSION_CODE] ?: 0)) {
                it[Keys.LAST_NOTIFIED_VERSION_CODE] = versionCode
            }
        }
    }

    suspend fun snoozeUpdateVersion(versionCode: Int, releaseId: String, untilMs: Long) {
        context.voiceDataStore.edit {
            it[Keys.DEFERRED_UPDATE_VERSION_CODE] = versionCode
            it[Keys.DEFERRED_UNTIL_TIMESTAMP_MS] = untilMs
            it[Keys.DISMISSED_BANNER_RELEASE_ID] = releaseId
        }
    }

    suspend fun dismissUpdateBanner(releaseId: String) {
        context.voiceDataStore.edit { it[Keys.DISMISSED_BANNER_RELEASE_ID] = releaseId }
    }

    suspend fun clearUpdateSnoozeAndDismissal() {
        context.voiceDataStore.edit {
            it.remove(Keys.DISMISSED_BANNER_RELEASE_ID)
            it.remove(Keys.DEFERRED_UPDATE_VERSION_CODE)
            it.remove(Keys.DEFERRED_UNTIL_TIMESTAMP_MS)
        }
    }

    suspend fun setVoiceAssistantMode(mode: VoiceAssistantMode) {
        context.voiceDataStore.edit { prefs ->
            prefs[Keys.VOICE_ASSISTANT_MODE] = mode.name
            if (mode == VoiceAssistantMode.NEW_FEMALE_ASSISTANT) {
                prefs[Keys.PREFER_FEMALE_VOICE] = true
                prefs[Keys.AUTO_SPEAK] = true
                prefs[Keys.CONTINUOUS_CONVERSATION_MODE] = true
                prefs[Keys.BEEP_SOUND_ENABLED] = false
                prefs.remove(Keys.PREFERRED_VOICE_NAME)
            }
        }
    }

    companion object {
        const val DEFAULT_ASSISTANT_NAME = "Arushi"
        const val MAX_ASSISTANT_NAME_LENGTH = 32
        const val MAX_PERSONALITY_PROMPT_LENGTH = 500
        private val INLINE_CONTROL_REGEX = Regex("[\\r\\n\\t\\p{Cntrl}]")
        private val MULTI_SPACE_REGEX = Regex("\\s+")
        private val PROMPT_CONTROL_REGEX = Regex("[\\p{Cntrl}&&[^\\n]]")

        fun sanitizeAssistantName(raw: String): String {
            val cleaned = raw
                .replace(INLINE_CONTROL_REGEX, " ")
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()
                .take(MAX_ASSISTANT_NAME_LENGTH)
                .trim()
            return cleaned.ifBlank { DEFAULT_ASSISTANT_NAME }
        }

        fun sanitizePersonalityPrompt(raw: String): String {
            return raw
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replace(PROMPT_CONTROL_REGEX, "")
                .trim()
                .take(MAX_PERSONALITY_PROMPT_LENGTH)
                .trim()
        }
    }
}
