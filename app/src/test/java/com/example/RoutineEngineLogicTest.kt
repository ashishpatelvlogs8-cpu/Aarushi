package com.example

import com.example.data.local.VoiceRoutineEntity
import com.example.data.preferences.AppLanguage
import com.example.device.RoutineEngineLogic
import com.example.device.RoutineStep
import com.example.device.RoutineStepType
import com.example.security.SensitiveCommandCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutineEngineLogicTest {

    @Test
    fun `encodeSteps and decodeSteps round-trip complex commands and Hindi text`() {
        val original = listOf(
            RoutineStep(
                id = "s1",
                type = RoutineStepType.DEVICE_COMMAND,
                commandText = "Set volume to 50%",
                delayAfterMs = 1000L,
            ),
            RoutineStep(
                id = "s2",
                type = RoutineStepType.AI_QUERY,
                commandText = "Summarize \"top priorities\"\nand say नमस्ते!",
                delayAfterMs = 2000L,
            ),
            RoutineStep(
                id = "s3",
                type = RoutineStepType.DEVICE_COMMAND,
                commandText = "Path C:\\temp\\notes",
                delayAfterMs = 99_999L,
            ),
        )

        val encoded = RoutineEngineLogic.encodeSteps(original)
        val decoded = RoutineEngineLogic.decodeSteps(encoded)

        assertEquals(3, decoded.size)
        assertEquals("s1", decoded[0].id)
        assertEquals(RoutineStepType.DEVICE_COMMAND, decoded[0].type)
        assertEquals("Set volume to 50%", decoded[0].commandText)
        assertEquals(1000L, decoded[0].delayAfterMs)

        assertEquals(RoutineStepType.AI_QUERY, decoded[1].type)
        assertEquals("Summarize \"top priorities\"\nand say नमस्ते!", decoded[1].commandText)
        assertEquals(2000L, decoded[1].delayAfterMs)

        assertEquals("Path C:\\temp\\notes", decoded[2].commandText)
        assertEquals(10_000L, decoded[2].delayAfterMs)
    }

    @Test
    fun `decodeSteps handles blank or malformed input gracefully`() {
        assertTrue(RoutineEngineLogic.decodeSteps("").isEmpty())
        assertTrue(RoutineEngineLogic.decodeSteps("not-json").isEmpty())
        assertTrue(RoutineEngineLogic.decodeSteps("[]").isEmpty())
    }

    @Test
    fun `normalizeTrigger strips invocation prefixes and punctuation`() {
        assertEquals("good morning", RoutineEngineLogic.normalizeTrigger("Run routine Good morning!"))
        assertEquals("focus mode", RoutineEngineLogic.normalizeTrigger("Activate Focus mode routine."))
        assertEquals("सुप्रभात", RoutineEngineLogic.normalizeTrigger("रूटीन चलाओ सुप्रभात।"))
    }

    @Test
    fun `findMatchingRoutine matches enabled routines and skips disabled ones`() {
        val routines = listOf(
            VoiceRoutineEntity(
                id = 1L,
                name = "Morning Briefing",
                triggerPhrase = "Good morning",
                stepsJson = "[]",
                isEnabled = true,
            ),
            VoiceRoutineEntity(
                id = 2L,
                name = "Focus",
                triggerPhrase = "Deep focus",
                stepsJson = "[]",
                isEnabled = false,
            ),
        )

        val exact = RoutineEngineLogic.findMatchingRoutine("good morning!", routines)
        assertNotNull(exact)
        assertEquals(1L, exact?.id)

        val prefixed = RoutineEngineLogic.findMatchingRoutine("Please run routine good morning", routines)
        assertNotNull(prefixed)
        assertEquals(1L, prefixed?.id)

        val disabled = RoutineEngineLogic.findMatchingRoutine("Deep focus", routines)
        assertNull(disabled)

        val unrelated = RoutineEngineLogic.findMatchingRoutine("What is the weather in Delhi?", routines)
        assertNull(unrelated)
    }

    @Test
    fun `hasTriggerConflict ignores current routine id and normalizes phrases`() {
        val existing = listOf(
            VoiceRoutineEntity(id = 10L, name = "A", triggerPhrase = "Good morning", stepsJson = "[]"),
            VoiceRoutineEntity(id = 20L, name = "B", triggerPhrase = "Night mode", stepsJson = "[]"),
        )

        assertTrue(RoutineEngineLogic.hasTriggerConflict("run routine good morning!", existing, excludeRoutineId = null))
        assertFalse(RoutineEngineLogic.hasTriggerConflict("Good morning", existing, excludeRoutineId = 10L))
        assertFalse(RoutineEngineLogic.hasTriggerConflict("Study time", existing, excludeRoutineId = null))
    }

    @Test
    fun `findSensitiveMatches inspects device commands and ignores AI steps`() {
        val steps = listOf(
            RoutineStep(type = RoutineStepType.DEVICE_COMMAND, commandText = "Turn on flashlight"),
            RoutineStep(type = RoutineStepType.AI_QUERY, commandText = "Turn on Wi-Fi advice"),
            RoutineStep(type = RoutineStepType.DEVICE_COMMAND, commandText = "Set volume to 50%"),
        )

        val sensitive = RoutineEngineLogic.findSensitiveMatches(steps)
        assertEquals(1, sensitive.size)
        assertEquals(SensitiveCommandCategory.HARDWARE_CONTROL, sensitive.first().category)
    }

    @Test
    fun `defaultRoutines and presetSteps provide valid bilingual data`() {
        val enDefaults = RoutineEngineLogic.defaultRoutines(AppLanguage.ENGLISH)
        val hiDefaults = RoutineEngineLogic.defaultRoutines(AppLanguage.HINDI)
        assertEquals(3, enDefaults.size)
        assertEquals(3, hiDefaults.size)
        assertTrue(enDefaults.all { it.steps.isNotEmpty() && it.triggerPhrase.isNotBlank() })
        assertTrue(hiDefaults.all { it.steps.isNotEmpty() && it.triggerPhrase.isNotBlank() })

        val enPresets = RoutineEngineLogic.presetSteps(AppLanguage.ENGLISH)
        val hiPresets = RoutineEngineLogic.presetSteps(AppLanguage.HINDI)
        assertTrue(enPresets.any { it.type == RoutineStepType.DEVICE_COMMAND })
        assertTrue(enPresets.any { it.type == RoutineStepType.AI_QUERY })
        assertTrue(hiPresets.any { it.type == RoutineStepType.DEVICE_COMMAND })
        assertTrue(hiPresets.any { it.type == RoutineStepType.AI_QUERY })
    }
}
