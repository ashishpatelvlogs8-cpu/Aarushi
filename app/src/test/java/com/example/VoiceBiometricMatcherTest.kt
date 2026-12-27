package com.example

import com.example.security.BiometricSensitivity
import com.example.security.SecurityUtilityCommand
import com.example.security.SensitiveCommandCategory
import com.example.security.SensitiveCommandClassifier
import com.example.security.VoiceBiometricMatcher
import com.example.security.VoicePrintVector
import com.example.security.VoiceSampleExtraction
import com.example.security.VoiceSampleIssue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class VoiceBiometricMatcherTest {

    private fun synthesizeVoice(
        fundamentalHz: Double,
        formantPeakHz: Double,
        durationSeconds: Double = 1.6,
        amplitude: Double = 0.42,
    ): ShortArray {
        val sr = VoiceBiometricMatcher.SAMPLE_RATE_HZ
        val count = (sr * durationSeconds).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sr
            var sample = 0.0
            for (h in 1..14) {
                val freq = fundamentalHz * h
                if (freq >= sr * 0.45) break
                val formantDist = (freq - formantPeakHz) / 550.0
                val harmonicWeight = (1.0 / h) * (0.4 + 0.9 * exp(-formantDist * formantDist))
                sample += harmonicWeight * sin(2.0 * PI * freq * t)
            }
            val env = sin(PI * (i.toDouble() / count))
            val scaled = (sample * amplitude * env * 12000.0).toInt().coerceIn(-32767, 32767)
            out[i] = scaled.toShort()
        }
        return out
    }

    @Test
    fun sameSpeakerMatchesAndDifferentSpeakerIsRejected() {
        val speakerASample1 = synthesizeVoice(fundamentalHz = 132.0, formantPeakHz = 950.0, amplitude = 0.45)
        val speakerASample2 = synthesizeVoice(fundamentalHz = 136.0, formantPeakHz = 980.0, amplitude = 0.36)
        val speakerASample3 = synthesizeVoice(fundamentalHz = 129.0, formantPeakHz = 940.0, amplitude = 0.48)

        val vec1 = (VoiceBiometricMatcher.extractVoicePrint(speakerASample1) as VoiceSampleExtraction.Success).vector
        val vec2 = (VoiceBiometricMatcher.extractVoicePrint(speakerASample2) as VoiceSampleExtraction.Success).vector
        val vec3 = (VoiceBiometricMatcher.extractVoicePrint(speakerASample3) as VoiceSampleExtraction.Success).vector

        val enrolled = VoiceBiometricMatcher.mergeEnrollmentSamples(listOf(vec1, vec2, vec3))
        assertNotNull(enrolled)

        val sameSpeakerVerify = synthesizeVoice(fundamentalHz = 134.0, formantPeakHz = 965.0, amplitude = 0.30)
        val candidateSame = (VoiceBiometricMatcher.extractVoicePrint(sameSpeakerVerify) as VoiceSampleExtraction.Success).vector
        val sameResult = VoiceBiometricMatcher.verifySample(enrolled, candidateSame, BiometricSensitivity.BALANCED)
        assertTrue("Expected same speaker match, got ${sameResult.confidencePercent}%", sameResult.matched)

        val intruderVoice = synthesizeVoice(fundamentalHz = 248.0, formantPeakHz = 2350.0, amplitude = 0.45)
        val candidateIntruder = (VoiceBiometricMatcher.extractVoicePrint(intruderVoice) as VoiceSampleExtraction.Success).vector
        val intruderResult = VoiceBiometricMatcher.verifySample(enrolled, candidateIntruder, BiometricSensitivity.BALANCED)
        assertFalse("Expected intruder rejection, got ${intruderResult.confidencePercent}%", intruderResult.matched)
    }

    @Test
    fun rejectsSilentAndTooShortInputs() {
        val silence = ShortArray(VoiceBiometricMatcher.SAMPLE_RATE_HZ * 2) { 0 }
        assertEquals(
            VoiceSampleExtraction.Rejected(VoiceSampleIssue.TOO_QUIET),
            VoiceBiometricMatcher.extractVoicePrint(silence),
        )

        val tiny = ShortArray(400) { 1000 }
        assertEquals(
            VoiceSampleExtraction.Rejected(VoiceSampleIssue.TOO_SHORT),
            VoiceBiometricMatcher.extractVoicePrint(tiny),
        )
    }

    @Test
    fun serializesAndDeserializesVoicePrintVector() {
        val sample = synthesizeVoice(fundamentalHz = 145.0, formantPeakHz = 1100.0)
        val vector = (VoiceBiometricMatcher.extractVoicePrint(sample) as VoiceSampleExtraction.Success).vector
        val encoded = vector.toSerializedString()
        val decoded = VoicePrintVector.fromSerializedString(encoded)
        assertNotNull(decoded)
        assertEquals(VoicePrintVector.FEATURE_COUNT, decoded!!.features.size)
        assertEquals(vector.medianPitchHz, decoded.medianPitchHz, 0.05f)
        assertEquals(vector.voicedFrameCount, decoded.voicedFrameCount)
    }

    @Test
    fun classifiesSensitiveVsNonSensitiveCommandsInEnglishAndHindi() {
        assertEquals(
            SensitiveCommandCategory.CONNECTIVITY,
            SensitiveCommandClassifier.classify("Toggle Wi-Fi")?.category,
        )
        assertEquals(
            SensitiveCommandCategory.HARDWARE_CONTROL,
            SensitiveCommandClassifier.classify("फ्लैशलाइट चालू करो")?.category,
        )
        assertEquals(
            SensitiveCommandCategory.HARDWARE_CONTROL,
            SensitiveCommandClassifier.classify("Mute volume")?.category,
        )
        assertEquals(
            SensitiveCommandCategory.CALL_DIALER,
            SensitiveCommandClassifier.classify("कॉल करो 9876543210")?.category,
        )
        assertEquals(
            SensitiveCommandCategory.DATA_DESTRUCTIVE,
            SensitiveCommandClassifier.classify("Clear history")?.category,
        )
        assertEquals(
            SensitiveCommandCategory.SECURITY_CONTROL,
            SensitiveCommandClassifier.classify("Disable voice security")?.category,
        )

        // Non-sensitive queries must pass straight through without gating
        assertNull(SensitiveCommandClassifier.classify("What time is it?"))
        assertNull(SensitiveCommandClassifier.classify("System status"))
        assertNull(SensitiveCommandClassifier.classify("What is the weather today?"))
        assertNull(SensitiveCommandClassifier.classify("Open sound settings"))

        assertEquals(
            SecurityUtilityCommand.LOCK_NOW,
            SensitiveCommandClassifier.parseSecurityUtilityCommand("Lock security")?.command,
        )
        assertEquals(
            SecurityUtilityCommand.VERIFY_NOW,
            SensitiveCommandClassifier.parseSecurityUtilityCommand("आवाज़ सत्यापित करो")?.command,
        )
    }

    @Test
    fun verifySampleHonorsCustomThresholdAndClampsBounds() {
        val sample = synthesizeVoice(fundamentalHz = 132.0, formantPeakHz = 950.0, amplitude = 0.45)
        val shifted = synthesizeVoice(fundamentalHz = 158.0, formantPeakHz = 1220.0, amplitude = 0.42)
        val enrolled = (VoiceBiometricMatcher.extractVoicePrint(sample) as VoiceSampleExtraction.Success).vector
        val candidate = (VoiceBiometricMatcher.extractVoicePrint(shifted) as VoiceSampleExtraction.Success).vector

        val relaxedCustom = VoiceBiometricMatcher.verifySample(
            enrolled = enrolled,
            candidate = candidate,
            sensitivity = BiometricSensitivity.BALANCED,
            customThreshold = 0.60f,
        )
        assertEquals(60, relaxedCustom.thresholdPercent)

        val strictCustom = VoiceBiometricMatcher.verifySample(
            enrolled = enrolled,
            candidate = candidate,
            sensitivity = BiometricSensitivity.BALANCED,
            customThreshold = 0.95f,
        )
        assertEquals(95, strictCustom.thresholdPercent)
        assertTrue(relaxedCustom.confidencePercent == strictCustom.confidencePercent)
        assertTrue(relaxedCustom.matched || !strictCustom.matched)

        assertEquals(VoiceBiometricMatcher.MIN_MATCH_THRESHOLD, VoiceBiometricMatcher.clampThreshold(0.25f), 0.0001f)
        assertEquals(VoiceBiometricMatcher.MAX_MATCH_THRESHOLD, VoiceBiometricMatcher.clampThreshold(0.99f), 0.0001f)
    }
}
