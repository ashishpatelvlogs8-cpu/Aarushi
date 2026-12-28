package com.example

import com.example.data.preferences.AppLanguage
import com.example.ui.screens.PrivacyPolicyContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyPolicyContentTest {

    @Test
    fun `hindi policy document includes all 16 numbered sections and required details`() {
        val doc = PrivacyPolicyContent.forLanguage(AppLanguage.HINDI)
        assertEquals(16, doc.sections.size)
        assertEquals((1..16).toList(), doc.sections.map { it.number })
        assertTrue(doc.lastUpdatedLabel.contains("27 दिसंबर 2026"))
        assertTrue(doc.developerNameLabel.contains("आशिष पटेल"))
        assertTrue(doc.developerNameLabel.contains("Ashish Patel"))
        assertEquals("ashishpatelvnd@gmail.com", doc.developerEmail)
        assertEquals(
            "https://chat.whatsapp.com/FXaxl5Bw0FS7KOUVfAQIdz",
            doc.whatsAppSupportUrl,
        )
        assertTrue(doc.sections[1].bullets.any { it.contains("Voice Command") })
        assertTrue(doc.sections[6].paragraphs.any { it.contains("कॉन्टैक्ट्स") })
        assertTrue(doc.sections[9].paragraphs.any { it.contains("Voice Rooms") })
        assertTrue(doc.sections[11].bullets.any { it.contains("WhatsApp") })
        assertTrue(doc.sections[14].paragraphs.any { it.contains("Settings") })
    }

    @Test
    fun `english policy document includes all 16 sections and contact info`() {
        val doc = PrivacyPolicyContent.forLanguage(AppLanguage.ENGLISH)
        assertEquals(16, doc.sections.size)
        assertEquals((1..16).toList(), doc.sections.map { it.number })
        assertTrue(doc.lastUpdatedLabel.contains("December 27, 2026"))
        assertTrue(doc.developerNameLabel.contains("Ashish Patel"))
        assertEquals("ashishpatelvnd@gmail.com", doc.developerEmail)
        assertTrue(doc.sections[6].paragraphs.any { it.contains("contacts") })
        assertTrue(doc.sections[9].paragraphs.any { it.contains("Voice Rooms") })
        assertTrue(doc.sections[11].paragraphs.any { it.contains("Help Me") })
    }
}
