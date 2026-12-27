package com.example

import com.example.ui.CorePhase
import com.example.ui.components.HudVisualizerMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HudVisualizerMathTest {

    @Test
    fun `visualizer is active only when listening or speaking and not muted`() {
        assertTrue(HudVisualizerMath.isVisualizerActive(CorePhase.LISTENING, isMuted = false))
        assertTrue(HudVisualizerMath.isVisualizerActive(CorePhase.SPEAKING, isMuted = false))
        assertFalse(HudVisualizerMath.isVisualizerActive(CorePhase.IDLE, isMuted = false))
        assertFalse(HudVisualizerMath.isVisualizerActive(CorePhase.THINKING, isMuted = false))
        assertFalse(HudVisualizerMath.isVisualizerActive(CorePhase.LISTENING, isMuted = true))
        assertFalse(HudVisualizerMath.isVisualizerActive(CorePhase.SPEAKING, isMuted = true))
    }

    @Test
    fun `computes bounded energy for listening speaking and muted phases`() {
        assertEquals(0f, HudVisualizerMath.computeVisualizerEnergy(CorePhase.LISTENING, 0.9f, 0.9f, isMuted = true), 0.001f)
        assertEquals(0f, HudVisualizerMath.computeVisualizerEnergy(CorePhase.IDLE, 0.8f, 0.8f, isMuted = false), 0.001f)

        val listenLow = HudVisualizerMath.computeVisualizerEnergy(CorePhase.LISTENING, 0f, 0f, isMuted = false)
        val listenHigh = HudVisualizerMath.computeVisualizerEnergy(CorePhase.LISTENING, 1.5f, 0f, isMuted = false)
        assertTrue(listenHigh > listenLow)
        assertEquals(1f, listenHigh, 0.001f)

        val speakLow = HudVisualizerMath.computeVisualizerEnergy(CorePhase.SPEAKING, 0f, 0f, isMuted = false)
        val speakHigh = HudVisualizerMath.computeVisualizerEnergy(CorePhase.SPEAKING, 0f, 1.2f, isMuted = false)
        assertTrue(speakHigh > speakLow)
        assertEquals(1f, speakHigh, 0.001f)
    }

    @Test
    fun `radial and linear bar amplitudes stay cleanly normalized across all indices`() {
        for (i in 0 until 56) {
            val amp = HudVisualizerMath.radialBarAmplitude(i, 56, wavePhase = 1.7f, energy = 0.85f)
            assertTrue("Radial amplitude $amp out of range", amp in 0.08f..1.0f)
        }
        for (i in 0 until 29) {
            val amp = HudVisualizerMath.linearBarAmplitude(i, 29, wavePhase = 2.3f, energy = 0.75f)
            assertTrue("Linear amplitude $amp out of range", amp in 0.10f..1.0f)
        }
    }
}
