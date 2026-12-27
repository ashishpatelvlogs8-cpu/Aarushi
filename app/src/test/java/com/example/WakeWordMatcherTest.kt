package com.example

import com.example.voice.WakeWordMatchResult
import com.example.voice.WakeWordMatcher
import com.example.voice.WakeWordServiceCoordinator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeWordMatcherTest {

    @Test
    fun `matches exact wake phrase as WakeOnly`() {
        val result = WakeWordMatcher.match("Hey Arushi", "Hey Arushi")
        assertTrue(result is WakeWordMatchResult.WakeOnly)
    }

    @Test
    fun `matches wake phrase with inline command and phonetic alias`() {
        val result = WakeWordMatcher.match(
            transcript = "Hey Aarushi set a timer for 5 minutes",
            configuredWakeWord = "Hey Arushi",
        )
        assertTrue(result is WakeWordMatchResult.WakeWithCommand)
        val cmd = (result as WakeWordMatchResult.WakeWithCommand).command
        assertEquals("set a timer for 5 minutes", cmd)
    }

    @Test
    fun `matches ok arushi variant when configured`() {
        val result = WakeWordMatcher.match(
            transcript = "okay arushi what time is it",
            configuredWakeWord = "OK Arushi",
        )
        assertTrue(result is WakeWordMatchResult.WakeWithCommand)
        val cmd = (result as WakeWordMatchResult.WakeWithCommand).command
        assertEquals("what time is it", cmd)
    }

    @Test
    fun `ignores unrelated speech without wake phrase`() {
        val result = WakeWordMatcher.match(
            transcript = "turn on the kitchen lights",
            configuredWakeWord = "Hey Arushi",
        )
        assertEquals(WakeWordMatchResult.NoMatch, result)
    }

    @Test
    fun `matches Hindi Devanagari wake word with inline command`() {
        val result = WakeWordMatcher.match(
            transcript = "हे अरुशी अभी समय क्या है",
            configuredWakeWord = "Hey Arushi",
        )
        assertTrue(result is WakeWordMatchResult.WakeWithCommand)
        val cmd = (result as WakeWordMatchResult.WakeWithCommand).command
        assertEquals("अभी समय क्या है", cmd)
    }

    @Test
    fun `matches exact Hindi Devanagari wake word as WakeOnly`() {
        val result = WakeWordMatcher.match(
            transcript = "सुनो अरुशी",
            configuredWakeWord = "Hey Arushi",
        )
        assertTrue(result is WakeWordMatchResult.WakeOnly)
    }

    @Test
    fun `matches custom single-word phrase and ignores old Hey Arushi trigger`() {
        val customMatch = WakeWordMatcher.match(
            transcript = "Computer what is the battery level",
            configuredWakeWord = "Computer",
        )
        assertTrue(customMatch is WakeWordMatchResult.WakeWithCommand)
        assertEquals("what is the battery level", (customMatch as WakeWordMatchResult.WakeWithCommand).command)

        val oldDefault = WakeWordMatcher.match(
            transcript = "Hey Arushi what is the battery level",
            configuredWakeWord = "Computer",
        )
        assertEquals(WakeWordMatchResult.NoMatch, oldDefault)
    }

    @Test
    fun `matches custom multi-word phrase and Hindi custom phrase`() {
        val jarvisMatch = WakeWordMatcher.match(
            transcript = "okay jarvis turn on flashlight",
            configuredWakeWord = "OK Jarvis",
        )
        assertTrue(jarvisMatch is WakeWordMatchResult.WakeWithCommand)
        assertEquals("turn on flashlight", (jarvisMatch as WakeWordMatchResult.WakeWithCommand).command)

        val hindiCustom = WakeWordMatcher.match(
            transcript = "हे सखा अभी समय क्या है",
            configuredWakeWord = "हे सखा",
        )
        assertTrue(hindiCustom is WakeWordMatchResult.WakeWithCommand)
        assertEquals("अभी समय क्या है", (hindiCustom as WakeWordMatchResult.WakeWithCommand).command)
    }

    @Test
    fun `sanitizePhrase trims spaces and rejects too-short strings`() {
        assertEquals("Hey Jarvis", WakeWordMatcher.sanitizePhrase("  Hey   Jarvis  "))
        assertEquals("", WakeWordMatcher.sanitizePhrase(" ! "))
        assertEquals("", WakeWordMatcher.sanitizePhrase("A"))
        assertEquals("हे सखा", WakeWordMatcher.sanitizePhrase(" हे  सखा "))
    }

    @Test
    fun `matches Hindi background inline music and WhatsApp commands`() {
        val musicMatch = WakeWordMatcher.match(
            transcript = "हे अरुशी गाना चालू करो",
            configuredWakeWord = "Hey Arushi",
        )
        assertTrue(musicMatch is WakeWordMatchResult.WakeWithCommand)
        assertEquals("गाना चालू करो", (musicMatch as WakeWordMatchResult.WakeWithCommand).command)

        val msgMatch = WakeWordMatcher.match(
            transcript = "हे अरुशी WhatsApp पे मैसेज करो",
            configuredWakeWord = "Hey Arushi",
        )
        assertTrue(msgMatch is WakeWordMatchResult.WakeWithCommand)
        assertEquals("whatsapp पे मैसेज करो", (msgMatch as WakeWordMatchResult.WakeWithCommand).command)
    }

    @Test
    fun `coordinator tracks ui observer lifecycle for autonomous background execution`() {
        val original = WakeWordServiceCoordinator.isUiObserverActive()
        try {
            WakeWordServiceCoordinator.setUiObserverActive(true)
            assertTrue(WakeWordServiceCoordinator.isUiObserverActive())

            WakeWordServiceCoordinator.setUiObserverActive(false)
            assertFalse(WakeWordServiceCoordinator.isUiObserverActive())
        } finally {
            WakeWordServiceCoordinator.setUiObserverActive(original)
        }
    }

    @Test
    fun `matches Arushi Hindi spelling variants and keeps creator question intact`() {
        val youtubeMatch = WakeWordMatcher.match(
            transcript = "आरुसी यूट्यूब चालू करो",
            configuredWakeWord = "Hey Arushi",
        )
        assertTrue(youtubeMatch is WakeWordMatchResult.WakeWithCommand)
        assertEquals("यूट्यूब चालू करो", (youtubeMatch as WakeWordMatchResult.WakeWithCommand).command)

        val callMatch = WakeWordMatcher.match(
            transcript = "आरुसी राहुल को कॉल लगाओ",
            configuredWakeWord = "Hey Arushi",
        )
        assertTrue(callMatch is WakeWordMatchResult.WakeWithCommand)
        assertEquals("राहुल को कॉल लगाओ", (callMatch as WakeWordMatchResult.WakeWithCommand).command)

        val creatorMatch = WakeWordMatcher.match(
            transcript = "अरुशी को किसने बनाया",
            configuredWakeWord = "Hey Arushi",
        )
        assertTrue(creatorMatch is WakeWordMatchResult.WakeWithCommand)
        assertEquals("अरुशी को किसने बनाया", (creatorMatch as WakeWordMatchResult.WakeWithCommand).command)
    }

    @Test
    fun `extractForegroundVoiceCommand strips leading custom wake word without breaking mid-sentence mentions`() {
        val wakeOnly = WakeWordMatcher.extractForegroundVoiceCommand(
            transcript = "Hey Nova",
            configuredWakeWord = "Nova",
        )
        assertEquals(WakeWordMatchResult.WakeOnly("Nova"), wakeOnly)

        val prefixedCmd = WakeWordMatcher.extractForegroundVoiceCommand(
            transcript = "OK Nova open YouTube",
            configuredWakeWord = "Nova",
        )
        assertEquals(WakeWordMatchResult.WakeWithCommand("Nova", "open youtube"), prefixedCmd)

        val directCustomCmd = WakeWordMatcher.extractForegroundVoiceCommand(
            transcript = "Jarvis turn on flashlight",
            configuredWakeWord = "Hey Jarvis",
        )
        assertEquals(WakeWordMatchResult.WakeWithCommand("Hey Jarvis", "turn on flashlight"), directCustomCmd)

        val midSentence = WakeWordMatcher.extractForegroundVoiceCommand(
            transcript = "tell me a story about nova",
            configuredWakeWord = "Nova",
        )
        assertEquals(WakeWordMatchResult.NoMatch, midSentence)
    }

    @Test
    fun `sanitizePhrase bounds custom wake word length to MAX_PHRASE_LENGTH`() {
        val longInput = "A".repeat(60)
        val sanitized = WakeWordMatcher.sanitizePhrase(longInput)
        assertEquals(WakeWordMatcher.MAX_PHRASE_LENGTH, sanitized.length)
    }
}
