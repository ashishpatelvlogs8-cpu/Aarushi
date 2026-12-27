package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.VoiceAssistantMode
import com.example.data.preferences.VoicePreferences
import com.example.data.preferences.VoicePreferencesRepository
import com.example.voice.CallAnnouncementTiming
import com.example.voice.VoiceAnnouncementFormatter
import com.example.voice.WakeWordKeepAliveStore
import com.example.voice.WakeWordOfflineMode
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DualVoiceAssistantPolicyTest {

    @Test
    fun `effective voice preferences enforce female defaults only in new female mode`() {
        val oldWithCustomToggles = VoicePreferences(
            voiceAssistantMode = VoiceAssistantMode.OLD_ASSISTANT,
            preferFemaleVoice = false,
            autoSpeak = false,
            continuousConversationMode = false,
            beepSoundEnabled = true,
        )
        assertFalse(oldWithCustomToggles.isNewFemaleAssistant)
        assertFalse(oldWithCustomToggles.effectivePreferFemaleVoice)
        assertFalse(oldWithCustomToggles.effectiveAutoSpeak)
        assertFalse(oldWithCustomToggles.effectiveContinuousConversation)
        assertTrue(oldWithCustomToggles.effectiveBeepSoundEnabled)

        val femaleWithSameBaseToggles = oldWithCustomToggles.copy(
            voiceAssistantMode = VoiceAssistantMode.NEW_FEMALE_ASSISTANT,
        )
        assertTrue(femaleWithSameBaseToggles.isNewFemaleAssistant)
        assertTrue(femaleWithSameBaseToggles.effectivePreferFemaleVoice)
        assertTrue(femaleWithSameBaseToggles.effectiveAutoSpeak)
        assertTrue(femaleWithSameBaseToggles.effectiveContinuousConversation)
        assertFalse(femaleWithSameBaseToggles.effectiveBeepSoundEnabled)
    }

    @Test
    fun `keep alive store persists voice assistant mode and computes effective flags`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        WakeWordKeepAliveStore.saveConfig(
            context = context,
            enabled = true,
            wakePhrase = "Hey Arushi",
            languageTag = AppLanguage.HINDI.recognitionTag,
            offlineMode = WakeWordOfflineMode.AUTO_FALLBACK,
            autoSpeak = false,
            continuousConversationMode = false,
            beepSoundEnabled = true,
            incomingCallAnnouncementEnabled = true,
            callAnnouncementTiming = CallAnnouncementTiming.WITH_RINGTONE,
            appLaunchAnnouncementEnabled = true,
            preferFemaleVoice = false,
            voiceAssistantMode = VoiceAssistantMode.NEW_FEMALE_ASSISTANT,
        )

        val femaleConfig = WakeWordKeepAliveStore.loadConfig(context)
        assertEquals(VoiceAssistantMode.NEW_FEMALE_ASSISTANT, femaleConfig.voiceAssistantMode)
        assertTrue(femaleConfig.isNewFemaleAssistant)
        assertTrue(femaleConfig.effectiveAutoSpeak)
        assertTrue(femaleConfig.effectiveContinuousConversation)
        assertTrue(femaleConfig.effectivePreferFemaleVoice)
        assertFalse(femaleConfig.effectiveBeepSoundEnabled)

        WakeWordKeepAliveStore.saveConfig(
            context = context,
            voiceAssistantMode = VoiceAssistantMode.OLD_ASSISTANT,
        )

        val oldConfig = WakeWordKeepAliveStore.loadConfig(context)
        assertEquals(VoiceAssistantMode.OLD_ASSISTANT, oldConfig.voiceAssistantMode)
        assertFalse(oldConfig.isNewFemaleAssistant)
        assertFalse(oldConfig.effectiveAutoSpeak)
        assertFalse(oldConfig.effectiveContinuousConversation)
        assertFalse(oldConfig.effectivePreferFemaleVoice)
        assertTrue(oldConfig.effectiveBeepSoundEnabled)
    }

    @Test
    fun `preferences repository persists switching between female and old assistant`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = VoicePreferencesRepository(context)

        val initial = repo.preferences.first()
        assertEquals(VoiceAssistantMode.OLD_ASSISTANT, initial.voiceAssistantMode)

        repo.setVoiceAssistantMode(VoiceAssistantMode.NEW_FEMALE_ASSISTANT)
        val afterFemale = repo.preferences.first()
        assertEquals(VoiceAssistantMode.NEW_FEMALE_ASSISTANT, afterFemale.voiceAssistantMode)
        assertTrue(afterFemale.isNewFemaleAssistant)
        assertTrue(afterFemale.effectivePreferFemaleVoice)
        assertTrue(afterFemale.effectiveAutoSpeak)
        assertTrue(afterFemale.effectiveContinuousConversation)
        assertFalse(afterFemale.effectiveBeepSoundEnabled)

        repo.setVoiceAssistantMode(VoiceAssistantMode.OLD_ASSISTANT)
        val afterOld = repo.preferences.first()
        assertEquals(VoiceAssistantMode.OLD_ASSISTANT, afterOld.voiceAssistantMode)
        assertFalse(afterOld.isNewFemaleAssistant)
    }

    @Test
    fun `utterance language detection distinguishes hindi devanagari and english scripts`() {
        assertEquals(
            "hi",
            VoiceAnnouncementFormatter.detectUtteranceLanguageCode(
                text = "जी, मैं आपकी क्या मदद कर सकती हूँ?",
                fallbackLanguage = AppLanguage.ENGLISH,
            ),
        )
        assertEquals(
            "en",
            VoiceAnnouncementFormatter.detectUtteranceLanguageCode(
                text = "Sure, I am opening YouTube for you right now.",
                fallbackLanguage = AppLanguage.HINDI,
            ),
        )
        assertEquals(
            "hi",
            VoiceAnnouncementFormatter.detectUtteranceLanguageCode(
                text = "12345",
                fallbackLanguage = AppLanguage.HINDI,
            ),
        )
    }

    @Test
    fun `dual assistant strings and female portrait drawable resolve in default and hindi locales`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(context.getString(R.string.voice_assistant_selection_title).isNotBlank())
        assertTrue(context.getString(R.string.voice_assistant_option_1_title).isNotBlank())
        assertTrue(context.getString(R.string.voice_assistant_option_2_title).isNotBlank())
        assertNotNull(context.getDrawable(R.drawable.arushi_female_avatar))

        val hiConfig = Configuration(context.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("hi-IN"))
        }
        val hiContext = context.createConfigurationContext(hiConfig)
        assertTrue(hiContext.getString(R.string.voice_assistant_selection_title).isNotBlank())
        assertTrue(hiContext.getString(R.string.voice_assistant_option_1_title).isNotBlank())
        assertTrue(hiContext.getString(R.string.voice_assistant_option_2_title).isNotBlank())
    }
}
