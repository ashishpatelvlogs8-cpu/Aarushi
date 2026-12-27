package com.example

import com.example.data.preferences.AppLanguage
import com.example.voice.VoiceAnnouncementFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceAnnouncementFormatterTest {

    @Test
    fun `formats pre and post app launch announcements in Hindi and English`() {
        assertEquals(
            "जी, मैं YouTube खोल रही हूँ।",
            VoiceAnnouncementFormatter.formatAppBeforeLaunch("YouTube", AppLanguage.HINDI),
        )
        assertEquals(
            "YouTube चालू हो गया है।",
            VoiceAnnouncementFormatter.formatAppAfterLaunch("YouTube", succeeded = true, AppLanguage.HINDI),
        )
        assertEquals(
            "WhatsApp नहीं खुल पाया।",
            VoiceAnnouncementFormatter.formatAppAfterLaunch("WhatsApp", succeeded = false, AppLanguage.HINDI),
        )

        assertEquals(
            "Yes, opening Instagram.",
            VoiceAnnouncementFormatter.formatAppBeforeLaunch("Instagram", AppLanguage.ENGLISH),
        )
        assertEquals(
            "Instagram is now open.",
            VoiceAnnouncementFormatter.formatAppAfterLaunch("Instagram", succeeded = true, AppLanguage.ENGLISH),
        )
        assertEquals(
            "Unable to open Instagram.",
            VoiceAnnouncementFormatter.formatAppAfterLaunch("Instagram", succeeded = false, AppLanguage.ENGLISH),
        )
    }

    @Test
    fun `formats wake greeting and follow up conversation prompts in Hindi and English`() {
        assertEquals(
            "जी, बताइए क्या पूछना है आपको?",
            VoiceAnnouncementFormatter.formatConversationWakeGreeting(AppLanguage.HINDI),
        )
        assertEquals(
            "Yes, please tell me what you would like to ask?",
            VoiceAnnouncementFormatter.formatConversationWakeGreeting(AppLanguage.ENGLISH),
        )
        assertEquals(
            "और बताइए, आपको क्या पूछना है?",
            VoiceAnnouncementFormatter.formatConversationFollowUpPrompt(AppLanguage.HINDI),
        )
        assertEquals(
            "Tell me more, what else would you like to ask?",
            VoiceAnnouncementFormatter.formatConversationFollowUpPrompt(AppLanguage.ENGLISH),
        )
    }

    @Test
    fun `formats incoming call announcements for saved contact and unknown caller`() {
        assertEquals(
            "राहुल का फोन आ रहा है।",
            VoiceAnnouncementFormatter.formatIncomingCall("राहुल", AppLanguage.HINDI),
        )
        assertEquals(
            "पापा का फोन आ रहा है।",
            VoiceAnnouncementFormatter.formatIncomingCall("पापा", AppLanguage.HINDI),
        )
        assertEquals(
            "अज्ञात नंबर से फोन आ रहा है।",
            VoiceAnnouncementFormatter.formatIncomingCall(null, AppLanguage.HINDI),
        )
        assertEquals(
            "अज्ञात नंबर से फोन आ रहा है।",
            VoiceAnnouncementFormatter.formatIncomingCall("   ", AppLanguage.HINDI),
        )

        assertEquals(
            "Incoming call from Rahul.",
            VoiceAnnouncementFormatter.formatIncomingCall("Rahul", AppLanguage.ENGLISH),
        )
        assertEquals(
            "Incoming call from an unknown number.",
            VoiceAnnouncementFormatter.formatIncomingCall("", AppLanguage.ENGLISH),
        )
    }

    @Test
    fun `formats pre work acknowledgement completion and retry prompt`() {
        assertEquals(
            "जी, वॉल्यूम कम कर रही हूँ।",
            VoiceAnnouncementFormatter.formatWorkAcknowledge(AppLanguage.HINDI, "वॉल्यूम कम करो"),
        )
        assertEquals(
            "जी, टॉर्च चालू कर रही हूँ।",
            VoiceAnnouncementFormatter.formatWorkAcknowledge(AppLanguage.HINDI, "टॉर्च चालू करो"),
        )
        assertEquals(
            "Yes, lowering the volume.",
            VoiceAnnouncementFormatter.formatWorkAcknowledge(AppLanguage.ENGLISH, "volume down"),
        )

        assertEquals(
            "काम पूरा हो गया है। टॉर्च चालू कर दी गई है।",
            VoiceAnnouncementFormatter.formatWorkCompleted(AppLanguage.HINDI, "टॉर्च चालू कर दी गई है।"),
        )
        assertEquals(
            "कॉन्टैक्ट अनुमति आवश्यक है।",
            VoiceAnnouncementFormatter.formatWorkCompleted(AppLanguage.HINDI, "कॉन्टैक्ट अनुमति आवश्यक है।"),
        )

        assertEquals(
            "माफ़ कीजिए, समझ नहीं आया। कृपया दोबारा बताइए।",
            VoiceAnnouncementFormatter.formatNotUnderstood(AppLanguage.HINDI),
        )
        assertEquals(
            "Sorry, I didn't catch that. Please say that again.",
            VoiceAnnouncementFormatter.formatNotUnderstood(AppLanguage.ENGLISH),
        )
    }

    @Test
    fun `prioritizes natural female Indian Hindi voice over male voice when enabled`() {
        val femaleHindiScore = VoiceAnnouncementFormatter.scoreTtsVoice(
            name = "hi-in-x-hia-local",
            localeLanguage = "hi",
            localeCountry = "IN",
            isNetworkRequired = false,
            quality = 400,
            targetLanguageCode = "hi",
            preferFemale = true,
        )
        val maleHindiScore = VoiceAnnouncementFormatter.scoreTtsVoice(
            name = "hi-in-x-hid-local",
            localeLanguage = "hi",
            localeCountry = "IN",
            isNetworkRequired = false,
            quality = 400,
            targetLanguageCode = "hi",
            preferFemale = true,
        )
        val usEnglishScore = VoiceAnnouncementFormatter.scoreTtsVoice(
            name = "en-us-x-sfg-local",
            localeLanguage = "en",
            localeCountry = "US",
            isNetworkRequired = false,
            quality = 400,
            targetLanguageCode = "hi",
            preferFemale = true,
        )

        assertTrue(femaleHindiScore > maleHindiScore)
        assertTrue(maleHindiScore > usEnglishScore)
    }
}
