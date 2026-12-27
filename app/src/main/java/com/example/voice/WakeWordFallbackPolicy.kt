package com.example.voice

import android.speech.SpeechRecognizer
import androidx.annotation.StringRes
import com.example.R
import com.example.data.preferences.AppLanguage
import com.example.device.EntertainmentAssistant
import com.example.device.OfflineCommand
import com.example.device.OfflineCommandParser

enum class WakeWordOfflineMode(@StringRes val labelRes: Int) {
    AUTO_FALLBACK(R.string.wake_offline_mode_auto),
    ALWAYS_ON_DEVICE(R.string.wake_offline_mode_always),
}

enum class WakeWordRecognizerMode {
    ONLINE_SERVICE,
    ON_DEVICE_OFFLINE,
    PREFER_OFFLINE_SERVICE,
    UNAVAILABLE,
}

enum class OfflineSpeechModelStatus {
    UNKNOWN,
    INSTALLED,
    DOWNLOADABLE,
    DOWNLOADING,
    UNSUPPORTED,
}

object WakeWordFallbackPolicy {

    fun resolveRecognizerMode(
        modePreference: WakeWordOfflineMode,
        isNetworkConnected: Boolean,
        onDeviceAvailable: Boolean,
        systemServiceAvailable: Boolean,
        consecutiveNetworkErrors: Int = 0,
    ): WakeWordRecognizerMode {
        if (!onDeviceAvailable && !systemServiceAvailable) {
            return WakeWordRecognizerMode.UNAVAILABLE
        }

        val shouldUseOffline = modePreference == WakeWordOfflineMode.ALWAYS_ON_DEVICE ||
            !isNetworkConnected ||
            consecutiveNetworkErrors > 0

        return if (shouldUseOffline) {
            when {
                onDeviceAvailable -> WakeWordRecognizerMode.ON_DEVICE_OFFLINE
                systemServiceAvailable -> WakeWordRecognizerMode.PREFER_OFFLINE_SERVICE
                else -> WakeWordRecognizerMode.UNAVAILABLE
            }
        } else {
            when {
                systemServiceAvailable -> WakeWordRecognizerMode.ONLINE_SERVICE
                onDeviceAvailable -> WakeWordRecognizerMode.ON_DEVICE_OFFLINE
                else -> WakeWordRecognizerMode.UNAVAILABLE
            }
        }
    }

    fun evaluateMatchWithSnippetFallback(
        candidates: List<String>,
        partialSnippet: String,
        configuredWakePhrase: String,
    ): WakeWordMatchResult {
        for (candidate in candidates) {
            val match = WakeWordMatcher.match(candidate, configuredWakePhrase)
            if (match != WakeWordMatchResult.NoMatch) {
                return match
            }
        }
        if (partialSnippet.isNotBlank()) {
            val partialMatch = WakeWordMatcher.match(partialSnippet, configuredWakePhrase)
            if (partialMatch != WakeWordMatchResult.NoMatch) {
                return partialMatch
            }
        }
        return WakeWordMatchResult.NoMatch
    }

    fun evaluateBackgroundDirectCommandFallback(
        candidates: List<String>,
        partialSnippet: String,
    ): String? {
        val pool = buildList {
            candidates.forEach { if (it.isNotBlank()) add(it.trim()) }
            if (partialSnippet.isNotBlank()) add(partialSnippet.trim())
        }.distinct()

        for (utterance in pool) {
            if (isActionableDirectBackgroundCommand(utterance)) {
                return utterance
            }
        }
        return null
    }

    private fun isActionableDirectBackgroundCommand(utterance: String): Boolean {
        val trimmed = utterance.trim()
        if (trimmed.length < 3) return false
        if (OfflineCommandParser.isCreatorQuery(trimmed)) return true
        val wordCount = trimmed.split(Regex("\\s+")).count { it.isNotBlank() }
        // Require at least 2 words for direct hands-free execution without wake phrase to avoid accidental single-word chatter triggers
        if (wordCount < 2) return false
        if (EntertainmentAssistant.detect(trimmed, AppLanguage.ENGLISH) != null) return true
        val parsed = OfflineCommandParser.parseControlCommand(trimmed) ?: return false
        return when (parsed) {
            is OfflineCommand.MakeCall,
            is OfflineCommand.LaunchApp,
            is OfflineCommand.LaunchDynamicApp,
            is OfflineCommand.PlayMusic,
            is OfflineCommand.SendMessage,
            is OfflineCommand.Volume,
            is OfflineCommand.Flashlight,
            is OfflineCommand.Wifi,
            OfflineCommand.Bluetooth,
            OfflineCommand.FullCapabilities,
            OfflineCommand.OfflineHelp -> true
        }
    }

    fun isNetworkFailureCode(errorCode: Int): Boolean {
        return errorCode == SpeechRecognizer.ERROR_NETWORK ||
            errorCode == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ||
            errorCode == SpeechRecognizer.ERROR_SERVER
    }

    fun backoffDelayMs(
        errorCode: Int,
        activeMode: WakeWordRecognizerMode,
    ): Long {
        return when (errorCode) {
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                if (activeMode == WakeWordRecognizerMode.ON_DEVICE_OFFLINE) 260L else 300L
            }
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
            SpeechRecognizer.ERROR_SERVER -> {
                // Fast failover when on-device / offline mode takes over
                450L
            }
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 950L
            else -> 1200L
        }
    }
}
