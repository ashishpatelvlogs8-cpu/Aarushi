package com.example

import android.speech.SpeechRecognizer
import com.example.voice.WakeWordFallbackPolicy
import com.example.voice.WakeWordMatchResult
import com.example.voice.WakeWordOfflineMode
import com.example.voice.WakeWordRecognizerMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeWordFallbackPolicyTest {

    @Test
    fun autoFallbackSwitchesToOnDeviceWhenOfflineOrNetworkErrorsOccur() {
        assertEquals(
            WakeWordRecognizerMode.ONLINE_SERVICE,
            WakeWordFallbackPolicy.resolveRecognizerMode(
                modePreference = WakeWordOfflineMode.AUTO_FALLBACK,
                isNetworkConnected = true,
                onDeviceAvailable = true,
                systemServiceAvailable = true,
                consecutiveNetworkErrors = 0,
            ),
        )

        // Lost internet -> falls back to on-device model
        assertEquals(
            WakeWordRecognizerMode.ON_DEVICE_OFFLINE,
            WakeWordFallbackPolicy.resolveRecognizerMode(
                modePreference = WakeWordOfflineMode.AUTO_FALLBACK,
                isNetworkConnected = false,
                onDeviceAvailable = true,
                systemServiceAvailable = true,
                consecutiveNetworkErrors = 0,
            ),
        )

        // Flaky connected Wi-Fi with network timeout -> fails over to on-device model
        assertEquals(
            WakeWordRecognizerMode.ON_DEVICE_OFFLINE,
            WakeWordFallbackPolicy.resolveRecognizerMode(
                modePreference = WakeWordOfflineMode.AUTO_FALLBACK,
                isNetworkConnected = true,
                onDeviceAvailable = true,
                systemServiceAvailable = true,
                consecutiveNetworkErrors = 1,
            ),
        )

        // No dedicated on-device recognizer -> sets EXTRA_PREFER_OFFLINE on system service
        assertEquals(
            WakeWordRecognizerMode.PREFER_OFFLINE_SERVICE,
            WakeWordFallbackPolicy.resolveRecognizerMode(
                modePreference = WakeWordOfflineMode.AUTO_FALLBACK,
                isNetworkConnected = false,
                onDeviceAvailable = false,
                systemServiceAvailable = true,
                consecutiveNetworkErrors = 0,
            ),
        )
    }

    @Test
    fun alwaysOnDevicePrefersLocalRecognizerEvenOnline() {
        assertEquals(
            WakeWordRecognizerMode.ON_DEVICE_OFFLINE,
            WakeWordFallbackPolicy.resolveRecognizerMode(
                modePreference = WakeWordOfflineMode.ALWAYS_ON_DEVICE,
                isNetworkConnected = true,
                onDeviceAvailable = true,
                systemServiceAvailable = true,
                consecutiveNetworkErrors = 0,
            ),
        )

        assertEquals(
            WakeWordRecognizerMode.UNAVAILABLE,
            WakeWordFallbackPolicy.resolveRecognizerMode(
                modePreference = WakeWordOfflineMode.ALWAYS_ON_DEVICE,
                isNetworkConnected = false,
                onDeviceAvailable = false,
                systemServiceAvailable = false,
            ),
        )
    }

    @Test
    fun partialSnippetFallbackRescuesOfflineWakeMatches() {
        val fromCandidates = WakeWordFallbackPolicy.evaluateMatchWithSnippetFallback(
            candidates = listOf("hey arushi toggle flashlight"),
            partialSnippet = "",
            configuredWakePhrase = "Hey Arushi",
        )
        assertEquals(
            WakeWordMatchResult.WakeWithCommand("Hey Arushi", "toggle flashlight"),
            fromCandidates,
        )

        val rescuedFromPartial = WakeWordFallbackPolicy.evaluateMatchWithSnippetFallback(
            candidates = emptyList(),
            partialSnippet = "हे अरुशी",
            configuredWakePhrase = "Hey Arushi",
        )
        assertEquals(
            WakeWordMatchResult.WakeOnly("Hey Arushi"),
            rescuedFromPartial,
        )
    }

    @Test
    fun identifiesNetworkErrorCodesAndFastFailoverDelay() {
        assertTrue(WakeWordFallbackPolicy.isNetworkFailureCode(SpeechRecognizer.ERROR_NETWORK))
        assertTrue(WakeWordFallbackPolicy.isNetworkFailureCode(SpeechRecognizer.ERROR_NETWORK_TIMEOUT))
        assertTrue(WakeWordFallbackPolicy.isNetworkFailureCode(SpeechRecognizer.ERROR_SERVER))
        assertFalse(WakeWordFallbackPolicy.isNetworkFailureCode(SpeechRecognizer.ERROR_NO_MATCH))

        assertEquals(
            260L,
            WakeWordFallbackPolicy.backoffDelayMs(
                SpeechRecognizer.ERROR_NO_MATCH,
                WakeWordRecognizerMode.ON_DEVICE_OFFLINE,
            ),
        )
        assertEquals(
            450L,
            WakeWordFallbackPolicy.backoffDelayMs(
                SpeechRecognizer.ERROR_NETWORK,
                WakeWordRecognizerMode.ONLINE_SERVICE,
            ),
        )
    }

    @Test
    fun backgroundDirectCommandFallbackMatchesCallsAndAppsWhileRejectingSingleWords() {
        assertEquals(
            "राहुल को कॉल लगाओ",
            WakeWordFallbackPolicy.evaluateBackgroundDirectCommandFallback(
                candidates = listOf("राहुल को कॉल लगाओ"),
                partialSnippet = "",
            ),
        )

        assertEquals(
            "YouTube चालू करो",
            WakeWordFallbackPolicy.evaluateBackgroundDirectCommandFallback(
                candidates = emptyList(),
                partialSnippet = "YouTube चालू करो",
            ),
        )

        assertEquals(
            null,
            WakeWordFallbackPolicy.evaluateBackgroundDirectCommandFallback(
                candidates = listOf("YouTube", "camera"),
                partialSnippet = "",
            ),
        )
    }
}
