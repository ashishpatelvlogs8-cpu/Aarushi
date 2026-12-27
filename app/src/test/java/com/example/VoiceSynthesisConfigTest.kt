package com.example

import com.example.voice.VoiceSynthesisConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceSynthesisConfigTest {

    @Test
    fun `clamps speech rate and voice pitch within valid bounds and rounds cleanly`() {
        assertEquals(0.50f, VoiceSynthesisConfig.clampSpeechRate(0.10f), 0.001f)
        assertEquals(2.00f, VoiceSynthesisConfig.clampSpeechRate(3.40f), 0.001f)
        assertEquals(1.27f, VoiceSynthesisConfig.clampSpeechRate(1.268f), 0.001f)

        assertEquals(0.50f, VoiceSynthesisConfig.clampVoicePitch(0.20f), 0.001f)
        assertEquals(1.50f, VoiceSynthesisConfig.clampVoicePitch(2.10f), 0.001f)
        assertEquals(0.95f, VoiceSynthesisConfig.clampVoicePitch(0.952f), 0.001f)
    }

    @Test
    fun `steps rate and pitch by 0_05 increments and formats multiplier consistently`() {
        assertEquals(1.10f, VoiceSynthesisConfig.stepSpeechRate(1.05f, +1), 0.001f)
        assertEquals(1.00f, VoiceSynthesisConfig.stepSpeechRate(1.05f, -1), 0.001f)
        assertEquals(0.50f, VoiceSynthesisConfig.stepSpeechRate(0.50f, -1), 0.001f)

        assertEquals(1.05f, VoiceSynthesisConfig.stepVoicePitch(1.00f, +1), 0.001f)
        assertEquals(0.95f, VoiceSynthesisConfig.stepVoicePitch(1.00f, -1), 0.001f)
        assertEquals(1.50f, VoiceSynthesisConfig.stepVoicePitch(1.50f, +1), 0.001f)

        assertEquals("1.05x", VoiceSynthesisConfig.formatMultiplier(1.05f))
        assertEquals("1.00x", VoiceSynthesisConfig.formatMultiplier(1.0f))
        assertEquals("1.30x", VoiceSynthesisConfig.formatMultiplier(1.3f))
    }

    @Test
    fun `clamps steps and formats voice volume cleanly`() {
        assertEquals(0.20f, VoiceSynthesisConfig.clampVoiceVolume(0.05f), 0.001f)
        assertEquals(1.00f, VoiceSynthesisConfig.clampVoiceVolume(1.50f), 0.001f)
        assertEquals(0.85f, VoiceSynthesisConfig.clampVoiceVolume(0.853f), 0.001f)

        assertEquals(0.95f, VoiceSynthesisConfig.stepVoiceVolume(0.90f, +1), 0.001f)
        assertEquals(0.85f, VoiceSynthesisConfig.stepVoiceVolume(0.90f, -1), 0.001f)
        assertEquals(0.20f, VoiceSynthesisConfig.stepVoiceVolume(0.20f, -1), 0.001f)

        assertEquals("90%", VoiceSynthesisConfig.formatVolumePercent(0.90f))
        assertEquals("20%", VoiceSynthesisConfig.formatVolumePercent(0.10f))
        assertEquals("100%", VoiceSynthesisConfig.formatVolumePercent(1.20f))
    }
}

