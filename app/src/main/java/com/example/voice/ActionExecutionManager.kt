package com.example.voice

import android.content.Intent
import android.util.Log
import com.example.data.preferences.AppLanguage
import com.example.device.CommandHandlingResult
import com.example.device.DeviceCommandEngine
import com.example.device.OfflineCommand
import com.example.device.OfflineCommandParser
import java.util.Locale

private const val ACTION_MGR_TAG = "ActionExecutionManager"

/**
 * Prevents the same voice utterance from executing multiple times during
 * SpeechRecognizer duplicate callbacks or foreground/background handoff.
 */
class CommandDeduplicator(
    private val windowMs: Long = DEFAULT_WINDOW_MS,
) {
    private val lock = Any()
    private var lastNormalized: String = ""
    private var lastTimestampMs: Long = 0L

    fun shouldAccept(
        rawCommand: String,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        val normalized = normalize(rawCommand)
        if (normalized.isBlank()) return false
        synchronized(lock) {
            val isDuplicate = normalized == lastNormalized && (nowMs - lastTimestampMs) in 0L until windowMs
            if (isDuplicate) {
                runCatching {
                    Log.w(ACTION_MGR_TAG, "Duplicate command suppressed within ${nowMs - lastTimestampMs}ms: '$normalized'")
                }
                return false
            }
            lastNormalized = normalized
            lastTimestampMs = nowMs
            return true
        }
    }

    fun reset() {
        synchronized(lock) {
            lastNormalized = ""
            lastTimestampMs = 0L
        }
    }

    private fun normalize(raw: String): String {
        return raw.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("[.,!?।\"'`~:;]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    companion object {
        const val DEFAULT_WINDOW_MS = 2_200L
    }
}

sealed interface ActionPipelineOutcome {
    data object DuplicateSuppressed : ActionPipelineOutcome

    data class Executed(
        val command: String,
        val result: CommandHandlingResult.Handled,
        val verifiedSpokenReply: String,
        val launchedApp: Boolean,
        val shouldKeepConversationOpen: Boolean,
        val durationMs: Long,
    ) : ActionPipelineOutcome

    data class NotDeviceAction(
        val command: String,
    ) : ActionPipelineOutcome
}

/**
 * Centralized 6-stage Action Execution Manager shared by foreground and background voice pipelines:
 * 1. Deduplicate and normalize recognized speech.
 * 2. Understand command intent (Hindi & English).
 * 3. Select the native Android action handler.
 * 4. Execute the real action FIRST (never speak "opened" prematurely).
 * 5. Verify the actual execution outcome & log structured diagnostics.
 * 6. Produce a truthful verified spoken reply (or real error reason).
 */
class ActionExecutionManager(
    private val commandEngine: DeviceCommandEngine,
    private val deduplicator: CommandDeduplicator = CommandDeduplicator(),
) {
    /**
     * Picks the best actionable transcript from SpeechRecognizer's ranked alternatives.
     * Helpful when Hindi/English mixed commands yield slightly distorted top-1 text.
     */
    fun selectBestTranscriptCandidate(candidates: List<String>): String {
        val cleaned = candidates.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleaned.isEmpty()) return ""
        if (cleaned.size == 1) return cleaned.first()

        for (candidate in cleaned) {
            if (OfflineCommandParser.parseControlCommand(candidate) != null) {
                Log.d(ACTION_MGR_TAG, "Selected actionable candidate '$candidate' from $cleaned")
                return candidate
            }
        }
        return cleaned.first()
    }

    suspend fun executeVerified(
        rawCommand: String,
        language: AppLanguage,
        allowDuplicate: Boolean = false,
        onActivityLaunchAttempt: ((Intent) -> Unit)? = null,
    ): ActionPipelineOutcome {
        val cleaned = rawCommand.trim()
        if (cleaned.isBlank()) return ActionPipelineOutcome.NotDeviceAction("")

        if (!allowDuplicate && !deduplicator.shouldAccept(cleaned)) {
            return ActionPipelineOutcome.DuplicateSuppressed
        }

        val startedAtMs = System.currentTimeMillis()
        val parsedPreview = OfflineCommandParser.parseControlCommand(cleaned)
        Log.d(ACTION_MGR_TAG, "Executing cmd='$cleaned' lang=${language.languageCode} parsed=${parsedPreview?.javaClass?.simpleName ?: "Dynamic/Other"}")

        val deviceResult = commandEngine.tryExecuteCommand(
            rawInput = cleaned,
            language = language,
            onActivityLaunchAttempt = onActivityLaunchAttempt,
        )
        val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)

        return when (deviceResult) {
            CommandHandlingResult.NotDeviceCommand -> {
                Log.d(ACTION_MGR_TAG, "Not a device action; routing to AI fallback: '$cleaned'")
                ActionPipelineOutcome.NotDeviceAction(cleaned)
            }

            is CommandHandlingResult.Handled -> {
                val verifiedSpeech = buildVerifiedSpokenReply(
                    result = deviceResult,
                    language = language,
                )
                val launchedApp = deviceResult.targetAppLabel != null && deviceResult.appLaunchSucceeded == true
                val keepOpen = deviceResult.targetAppLabel == null &&
                    deviceResult.actionTag != "PHONE CALL" &&
                    !launchedApp

                Log.i(
                    ACTION_MGR_TAG,
                    "Verified outcome tag=${deviceResult.actionTag} target=${deviceResult.targetAppLabel} " +
                        "launchOk=${deviceResult.appLaunchSucceeded} missingPerm=${deviceResult.missingPermission} " +
                        "elapsed=${elapsedMs}ms reply='${deviceResult.replyText}'",
                )
                ActionPipelineOutcome.Executed(
                    command = cleaned,
                    result = deviceResult,
                    verifiedSpokenReply = verifiedSpeech,
                    launchedApp = launchedApp,
                    shouldKeepConversationOpen = keepOpen,
                    durationMs = elapsedMs,
                )
            }
        }
    }

    companion object {
        /**
         * Builds the spoken confirmation ONLY after real execution has completed.
         * Never hides error reasons behind a generic or false success message.
         */
        fun buildVerifiedSpokenReply(
            result: CommandHandlingResult.Handled,
            language: AppLanguage,
        ): String {
            // If an app launch failed or permission is missing, speak the exact real reason.
            if (result.missingPermission != null || result.appLaunchSucceeded == false) {
                return result.replyText
            }
            if (result.targetAppLabel != null && result.appLaunchSucceeded == true) {
                // If the reply already clearly distinguishes web vs native, preserve it.
                val lowerReply = result.replyText.lowercase(Locale.ROOT)
                if (lowerReply.contains("वेबसाइट") || lowerReply.contains("ब्राउज़र") ||
                    lowerReply.contains("browser") || lowerReply.contains("website")
                ) {
                    return result.replyText
                }
                return VoiceAnnouncementFormatter.formatAppAfterLaunch(
                    appName = result.targetAppLabel,
                    succeeded = true,
                    language = language,
                )
            }
            return result.replyText
        }

        fun isAppLaunchCommand(rawCommand: String): Boolean {
            return when (OfflineCommandParser.parseControlCommand(rawCommand)) {
                is OfflineCommand.LaunchApp,
                is OfflineCommand.LaunchDynamicApp -> true
                else -> false
            }
        }
    }
}
