package com.example

import com.example.data.preferences.AppLanguage
import com.example.voice.ContinuousConversationPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContinuousConversationPolicyTest {

    @Test
    fun shouldOpenFollowUpWindow_requiresVoiceOriginEnabledAndPermittedUnderCap() {
        assertTrue(
            ContinuousConversationPolicy.shouldOpenFollowUpWindow(
                continuousModeEnabled = true,
                initiatedByVoice = true,
                endConversationRequested = false,
                inForeground = true,
                hasMicPermission = true,
                followUpTurnCount = 0,
            )
        )
        assertTrue(
            ContinuousConversationPolicy.shouldOpenFollowUpWindow(
                continuousModeEnabled = true,
                initiatedByVoice = true,
                endConversationRequested = false,
                inForeground = true,
                hasMicPermission = true,
                followUpTurnCount = ContinuousConversationPolicy.MAX_CONSECUTIVE_FOLLOWUP_TURNS - 1,
            )
        )
        assertFalse(
            ContinuousConversationPolicy.shouldOpenFollowUpWindow(
                continuousModeEnabled = true,
                initiatedByVoice = true,
                endConversationRequested = false,
                inForeground = true,
                hasMicPermission = true,
                followUpTurnCount = ContinuousConversationPolicy.MAX_CONSECUTIVE_FOLLOWUP_TURNS,
            )
        )
    }

    @Test
    fun shouldOpenFollowUpWindow_rejectsTextOriginDisabledOrBackground() {
        assertFalse(
            ContinuousConversationPolicy.shouldOpenFollowUpWindow(
                continuousModeEnabled = false,
                initiatedByVoice = true,
                endConversationRequested = false,
                inForeground = true,
                hasMicPermission = true,
                followUpTurnCount = 0,
            )
        )
        assertFalse(
            ContinuousConversationPolicy.shouldOpenFollowUpWindow(
                continuousModeEnabled = true,
                initiatedByVoice = false,
                endConversationRequested = false,
                inForeground = true,
                hasMicPermission = true,
                followUpTurnCount = 0,
            )
        )
        assertFalse(
            ContinuousConversationPolicy.shouldOpenFollowUpWindow(
                continuousModeEnabled = true,
                initiatedByVoice = true,
                endConversationRequested = true,
                inForeground = true,
                hasMicPermission = true,
                followUpTurnCount = 0,
            )
        )
        assertFalse(
            ContinuousConversationPolicy.shouldOpenFollowUpWindow(
                continuousModeEnabled = true,
                initiatedByVoice = true,
                endConversationRequested = false,
                inForeground = false,
                hasMicPermission = true,
                followUpTurnCount = 0,
            )
        )
        assertFalse(
            ContinuousConversationPolicy.shouldOpenFollowUpWindow(
                continuousModeEnabled = true,
                initiatedByVoice = true,
                endConversationRequested = false,
                inForeground = true,
                hasMicPermission = false,
                followUpTurnCount = 0,
            )
        )
    }

    @Test
    fun isConversationEndPhrase_matchesEnglishAndHindiClosingsWithPunctuation() {
        assertTrue(ContinuousConversationPolicy.isConversationEndPhrase("Thank you!"))
        assertTrue(ContinuousConversationPolicy.isConversationEndPhrase("  thanks Arushi. "))
        assertTrue(ContinuousConversationPolicy.isConversationEndPhrase("That's all"))
        assertTrue(ContinuousConversationPolicy.isConversationEndPhrase("End conversation"))
        assertTrue(ContinuousConversationPolicy.isConversationEndPhrase("धन्यवाद।"))
        assertTrue(ContinuousConversationPolicy.isConversationEndPhrase("बस इतना ही"))

        assertFalse(ContinuousConversationPolicy.isConversationEndPhrase("What is the weather tomorrow?"))
        assertFalse(ContinuousConversationPolicy.isConversationEndPhrase("Thank you, now set a 5 minute timer"))
        assertFalse(ContinuousConversationPolicy.isConversationEndPhrase(""))
    }

    @Test
    fun isExplicitEndConversationPhrase_onlyMatchesExplicitStopCommands() {
        assertTrue(ContinuousConversationPolicy.isExplicitEndConversationPhrase("Stop conversation!"))
        assertTrue(ContinuousConversationPolicy.isExplicitEndConversationPhrase("वार्तालाप बंद करो"))
        assertFalse(ContinuousConversationPolicy.isExplicitEndConversationPhrase("Thank you"))
    }

    @Test
    fun closingReplyFor_returnsLocalizedBilingualResponses() {
        assertTrue(ContinuousConversationPolicy.closingReplyFor(AppLanguage.ENGLISH).isNotBlank())
        assertEquals(
            "ठीक है, आवश्यकता होने पर मैं यहीं हूँ।",
            ContinuousConversationPolicy.closingReplyFor(AppLanguage.HINDI),
        )
    }
}
