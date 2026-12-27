package com.example.voice

import com.example.data.preferences.AppLanguage

object ContinuousConversationPolicy {
    const val MAX_CONSECUTIVE_FOLLOWUP_TURNS = 8
    const val FOLLOWUP_REARM_DELAY_MS = 380L
    const val FOLLOWUP_SILENCE_COMPLETE_MS = 2400L
    const val FOLLOWUP_SILENCE_POSSIBLE_MS = 1800L
    const val STANDARD_SILENCE_COMPLETE_MS = 1400L
    const val STANDARD_SILENCE_POSSIBLE_MS = 1100L

    private val explicitStopPhrases = setOf(
        "end conversation",
        "stop conversation",
        "exit conversation",
        "finish conversation",
        "close conversation",
        "stop follow up",
        "stop followup",
        "वार्तालाप बंद करो",
        "बातचीत बंद करो",
        "बात बंद करो",
        "बंद करो",
        "बात खत्म",
    )

    private val conversationalClosingPhrases = setOf(
        "thank you",
        "thank you arushi",
        "thanks",
        "thanks arushi",
        "thank you so much",
        "thanks a lot",
        "that's all",
        "thats all",
        "that is all",
        "that's it",
        "thats it",
        "that is it",
        "all done",
        "i'm done",
        "im done",
        "i am done",
        "done",
        "stop",
        "nothing else",
        "no more questions",
        "goodbye",
        "good bye",
        "bye",
        "bye arushi",
        "never mind",
        "nevermind",
        "thank u",
        "thx",
        "धन्यवाद",
        "धन्यवाद अरुशी",
        "शुक्रिया",
        "शुक्रिया अरुशी",
        "बस",
        "बस इतना ही",
        "हो गया",
        "अलविदा",
        "बाय",
        "बाय अरुशी",
        "थैंक यू",
        "थैंक्स",
        "कुछ नहीं",
        "और कुछ नहीं",
    )

    fun shouldOpenFollowUpWindow(
        continuousModeEnabled: Boolean,
        initiatedByVoice: Boolean,
        endConversationRequested: Boolean,
        inForeground: Boolean,
        hasMicPermission: Boolean,
        followUpTurnCount: Int,
    ): Boolean {
        if (!continuousModeEnabled || !initiatedByVoice || endConversationRequested) return false
        if (!inForeground || !hasMicPermission) return false
        return followUpTurnCount in 0 until MAX_CONSECUTIVE_FOLLOWUP_TURNS
    }

    fun isExplicitEndConversationPhrase(utterance: String): Boolean {
        val normalized = normalizeUtterance(utterance)
        return normalized in explicitStopPhrases
    }

    fun isConversationEndPhrase(utterance: String): Boolean {
        val normalized = normalizeUtterance(utterance)
        if (normalized.isEmpty()) return false
        return normalized in explicitStopPhrases || normalized in conversationalClosingPhrases
    }

    fun closingReplyFor(language: AppLanguage): String {
        return when (language) {
            AppLanguage.HINDI -> "ठीक है, आवश्यकता होने पर मैं यहीं हूँ।"
            AppLanguage.ENGLISH -> "Standing by whenever you need me."
        }
    }

    internal fun normalizeUtterance(utterance: String): String {
        return utterance
            .trim()
            .lowercase()
            .replace(Regex("['’]"), "")
            .replace(Regex("[.,!?।\"`~:;]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
