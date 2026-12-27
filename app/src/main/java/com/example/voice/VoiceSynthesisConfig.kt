package com.example.voice

import java.util.Locale
import kotlin.math.roundToInt

enum class CallAnnouncementTiming {
    WITH_RINGTONE,
    BEFORE_RINGTONE,
}

object VoiceSynthesisConfig {
    const val MIN_SPEECH_RATE = 0.50f
    const val MAX_SPEECH_RATE = 2.00f
    const val DEFAULT_SPEECH_RATE = 1.05f

    const val MIN_VOICE_PITCH = 0.50f
    const val MAX_VOICE_PITCH = 1.50f
    const val DEFAULT_VOICE_PITCH = 1.00f

    const val MIN_VOICE_VOLUME = 0.20f
    const val MAX_VOICE_VOLUME = 1.00f
    const val DEFAULT_VOICE_VOLUME = 0.90f

    const val SLIDER_STEP = 0.05f

    fun clampSpeechRate(rate: Float): Float =
        roundToTwoDecimals(rate.coerceIn(MIN_SPEECH_RATE, MAX_SPEECH_RATE))

    fun clampVoicePitch(pitch: Float): Float =
        roundToTwoDecimals(pitch.coerceIn(MIN_VOICE_PITCH, MAX_VOICE_PITCH))

    fun clampVoiceVolume(volume: Float): Float =
        roundToTwoDecimals(volume.coerceIn(MIN_VOICE_VOLUME, MAX_VOICE_VOLUME))

    fun stepSpeechRate(current: Float, deltaSteps: Int): Float =
        clampSpeechRate(current + deltaSteps * SLIDER_STEP)

    fun stepVoicePitch(current: Float, deltaSteps: Int): Float =
        clampVoicePitch(current + deltaSteps * SLIDER_STEP)

    fun stepVoiceVolume(current: Float, deltaSteps: Int): Float =
        clampVoiceVolume(current + deltaSteps * SLIDER_STEP)

    fun formatMultiplier(value: Float): String =
        String.format(Locale.US, "%.2fx", roundToTwoDecimals(value))

    fun formatVolumePercent(volume: Float): String =
        "${(clampVoiceVolume(volume) * 100f).roundToInt()}%"

    private fun roundToTwoDecimals(value: Float): Float =
        (value * 100f).roundToInt() / 100f
}
