package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.FirebaseArushiAiRepository
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.PersonaStyle
import com.example.data.preferences.VoicePreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AssistantSettingsTest {

    @Test
    fun sanitizeAssistantNameAndPersonalityPromptEnforceBounds() {
        assertEquals(
            VoicePreferencesRepository.DEFAULT_ASSISTANT_NAME,
            VoicePreferencesRepository.sanitizeAssistantName("   \n\t  "),
        )
        assertEquals(
            "Captain Nova",
            VoicePreferencesRepository.sanitizeAssistantName("  Captain\n  Nova\t "),
        )
        val longName = "A".repeat(60)
        assertEquals(
            VoicePreferencesRepository.MAX_ASSISTANT_NAME_LENGTH,
            VoicePreferencesRepository.sanitizeAssistantName(longName).length,
        )

        assertEquals(
            "Line one\nLine two",
            VoicePreferencesRepository.sanitizePersonalityPrompt("  Line one\r\nLine two\u0000  "),
        )
        val longPrompt = "x".repeat(800)
        assertEquals(
            VoicePreferencesRepository.MAX_PERSONALITY_PROMPT_LENGTH,
            VoicePreferencesRepository.sanitizePersonalityPrompt(longPrompt).length,
        )
    }

    @Test
    fun preferencesPersistAndResetAssistantProfile() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = VoicePreferencesRepository(context)
        repo.resetAssistantProfileDefaults()

        val initial = repo.preferences.first()
        assertEquals("Arushi", initial.assistantName)
        assertEquals("", initial.personalityPrompt)
        assertEquals(PersonaStyle.JARVIS_CONCISE, initial.personaStyle)

        repo.setAssistantName("  Nova   Prime ")
        repo.setPersonaStyle(PersonaStyle.FRIENDLY_COMPANION)
        repo.setPersonalityPrompt("  Speak like a calm mission guide.  ")

        val updated = repo.preferences.first()
        assertEquals("Nova Prime", updated.assistantName)
        assertEquals(PersonaStyle.FRIENDLY_COMPANION, updated.personaStyle)
        assertEquals("Speak like a calm mission guide.", updated.personalityPrompt)

        repo.setAssistantName("   ")
        assertEquals("Arushi", repo.preferences.first().assistantName)

        repo.setPersonalityPrompt("   ")
        assertEquals("", repo.preferences.first().personalityPrompt)

        repo.setAssistantName("Jarvis")
        repo.setPersonalityPrompt("Crisp responses only.")
        repo.resetAssistantProfileDefaults()

        val reset = repo.preferences.first()
        assertEquals("Arushi", reset.assistantName)
        assertEquals("", reset.personalityPrompt)
        assertEquals(PersonaStyle.JARVIS_CONCISE, reset.personaStyle)
    }

    @Test
    fun promptDirectivesIncludeCustomNameAndPersonalitySafely() {
        val defaultDirectives = FirebaseArushiAiRepository.buildPromptDirectives(
            persona = PersonaStyle.JARVIS_CONCISE,
            appLanguage = AppLanguage.ENGLISH,
            telemetrySummary = "Battery 85%",
            recentNotes = emptyList(),
        )
        assertTrue(defaultDirectives.contains("Assistant Name: Arushi."))
        assertFalse(defaultDirectives.contains("Custom Personality Prompt:"))

        val customDirectives = FirebaseArushiAiRepository.buildPromptDirectives(
            persona = PersonaStyle.BILINGUAL_HINGLISH,
            appLanguage = AppLanguage.HINDI,
            telemetrySummary = "Battery 62%",
            recentNotes = listOf("Exam tomorrow"),
            assistantName = "Nova]",
            personalityPrompt = "Be witty [and concise]\nUse analogies.",
        )
        assertTrue(customDirectives.contains("Assistant Name: Nova)"))
        assertTrue(customDirectives.contains("Custom Personality Prompt: Be witty (and concise) Use analogies."))
        assertFalse(customDirectives.substring(1, customDirectives.length - 1).contains(']'))
    }

    @Test
    fun assistantSettingsStringsExistInEnglishAndHindi() {
        val enContext = ApplicationProvider.getApplicationContext<Context>()
        val hiConfig = Configuration(enContext.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("hi-IN"))
        }
        val hiContext = enContext.createConfigurationContext(hiConfig)

        val stringIds = listOf(
            R.string.assistant_settings_title,
            R.string.assistant_settings_open_btn,
            R.string.assistant_settings_name_section_title,
            R.string.assistant_voice_section_title,
            R.string.assistant_personality_title,
            R.string.assistant_personality_save_btn,
            R.string.assistant_personality_clear_btn,
            R.string.assistant_tpl_tactical_title,
            R.string.assistant_tpl_tactical_prompt,
            R.string.assistant_tpl_warm_title,
            R.string.assistant_tpl_warm_prompt,
            R.string.assistant_tpl_tutor_title,
            R.string.assistant_tpl_tutor_prompt,
            R.string.assistant_tpl_witty_title,
            R.string.assistant_tpl_witty_prompt,
            R.string.assistant_tpl_coder_title,
            R.string.assistant_tpl_coder_prompt,
        )

        stringIds.forEach { resId ->
            assertTrue(enContext.getString(resId).isNotBlank())
            assertTrue(hiContext.getString(resId).isNotBlank())
        }
        assertTrue(enContext.getString(R.string.assistant_settings_test_phrase_fmt, "Nova").contains("Nova"))
        assertTrue(hiContext.getString(R.string.assistant_settings_test_phrase_fmt, "Nova").contains("Nova"))
    }
}
