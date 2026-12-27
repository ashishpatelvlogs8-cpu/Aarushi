package com.example

import com.example.voice.VoiceActivityPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceActivityPolicyTest {

    @Test
    fun `ignores ambient quiet noise and single transient click`() {
        val tracker = VoiceActivityPolicy.Tracker()
        val quietFrame = ShortArray(VoiceActivityPolicy.FRAME_SAMPLES) { 80 }
        val clickFrame = ShortArray(VoiceActivityPolicy.FRAME_SAMPLES) { 2500 }

        repeat(6) {
            assertFalse(tracker.processFrame(quietFrame, quietFrame.size))
        }

        // Single brief impulse/click should NOT trigger speech
        assertFalse(tracker.processFrame(clickFrame, clickFrame.size))
        assertFalse(tracker.processFrame(quietFrame, quietFrame.size))
    }

    @Test
    fun `triggers only after sustained human speech frames`() {
        val tracker = VoiceActivityPolicy.Tracker()
        val quietFrame = ShortArray(VoiceActivityPolicy.FRAME_SAMPLES) { 90 }
        val speechFrame = ShortArray(VoiceActivityPolicy.FRAME_SAMPLES) { 1800 }

        repeat(VoiceActivityPolicy.WARMUP_FRAMES + 2) {
            assertFalse(tracker.processFrame(quietFrame, quietFrame.size))
        }

        var triggered = false
        for (i in 1..VoiceActivityPolicy.REQUIRED_CONSECUTIVE_SPEECH_FRAMES) {
            val result = tracker.processFrame(speechFrame, speechFrame.size)
            if (i < VoiceActivityPolicy.REQUIRED_CONSECUTIVE_SPEECH_FRAMES) {
                assertFalse("Should wait for sustained speech before frame $i", result)
            } else {
                triggered = result
            }
        }
        assertTrue(triggered)
    }
}
