package com.example

import com.example.data.preferences.AppLanguage
import com.example.data.preferences.VoicePreferences
import com.example.device.EntertainmentAssistant
import com.example.device.EntertainmentKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EntertainmentAssistantTest {

    @Test
    fun `detects shayari story and joke requests in Hindi and English`() {
        val shayari = EntertainmentAssistant.detect("एक अच्छी शायरी सुनाओ", AppLanguage.HINDI)
        assertNotNull(shayari)
        assertEquals(EntertainmentKind.SHAYARI, shayari?.kind)
        assertTrue(shayari?.preferHindi == true)

        val story = EntertainmentAssistant.detect("मुझे एक कहानी सुनाओ", AppLanguage.HINDI)
        assertNotNull(story)
        assertEquals(EntertainmentKind.STORY, story?.kind)

        val joke = EntertainmentAssistant.detect("Tell me a funny joke", AppLanguage.ENGLISH)
        assertNotNull(joke)
        assertEquals(EntertainmentKind.JOKE, joke?.kind)
        assertFalse(joke?.preferHindi == true)

        assertNull(EntertainmentAssistant.detect("YouTube खोलो", AppLanguage.HINDI))
        assertNull(EntertainmentAssistant.detect("भारत की राजधानी क्या है?", AppLanguage.HINDI))
    }

    @Test
    fun `respects per-mode preference toggles and rotates curated replies`() {
        val disabledShayari = VoicePreferences(shayariModeEnabled = false)
        assertFalse(EntertainmentAssistant.isModeEnabled(EntertainmentKind.SHAYARI, disabledShayari))
        assertTrue(EntertainmentAssistant.isModeEnabled(EntertainmentKind.STORY, disabledShayari))
        assertTrue(EntertainmentAssistant.isModeEnabled(EntertainmentKind.JOKE, disabledShayari))

        val intent = EntertainmentAssistant.detect("एक मज़ेदार जोक सुनाओ", AppLanguage.HINDI)!!
        val first = EntertainmentAssistant.pickCuratedReply(intent)
        val second = EntertainmentAssistant.pickCuratedReply(intent)
        assertTrue(first.isNotBlank())
        assertTrue(second.isNotBlank())
        assertNotEquals(first, second)
    }
}
