package com.example.security

import com.example.device.OfflineCommand
import com.example.device.OfflineCommandParser
import com.example.device.VolumeAction
import java.util.Locale

enum class SensitiveCommandCategory {
    CONNECTIVITY,
    HARDWARE_CONTROL,
    CALL_DIALER,
    DATA_DESTRUCTIVE,
    SECURITY_CONTROL,
}

data class SensitiveCommandMatch(
    val category: SensitiveCommandCategory,
    val labelEn: String,
    val labelHi: String,
)

enum class SecurityUtilityCommand {
    LOCK_NOW,
    VERIFY_NOW,
    ENROLL_VOICE,
}

object SensitiveCommandClassifier {

    fun parseSecurityUtilityCommand(rawInput: String): SecurityControlUtility? {
        val lower = rawInput.trim().lowercase(Locale.ROOT)
        if (lower.isBlank()) return null
        return when {
            lower in setOf(
                "lock security", "lock voice security", "lock vault", "lock arushi",
                "सुरक्षा लॉक करो", "वॉल्ट लॉक करो", "लॉक करो",
            ) -> SecurityControlUtility(SecurityUtilityCommand.LOCK_NOW)

            lower in setOf(
                "verify voice", "verify my voice", "unlock security", "voice unlock",
                "unlock vault", "आवाज़ सत्यापित करो", "सुरक्षा अनलॉक करो", "वॉइस अनलॉक",
            ) -> SecurityControlUtility(SecurityUtilityCommand.VERIFY_NOW)

            lower in setOf(
                "enroll voice", "enroll my voice", "setup voice security", "register voiceprint",
                "आवाज़ दर्ज करो", "वॉइसप्रिंट सेट करो",
            ) -> SecurityControlUtility(SecurityUtilityCommand.ENROLL_VOICE)

            else -> null
        }
    }

    fun classify(rawInput: String): SensitiveCommandMatch? {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return null
        val lower = trimmed.lowercase(Locale.ROOT)

        // 1. Offline hardware / connectivity controls
        when (val control = OfflineCommandParser.parseControlCommand(trimmed)) {
            is OfflineCommand.Wifi -> return SensitiveCommandMatch(
                category = SensitiveCommandCategory.CONNECTIVITY,
                labelEn = "Wi-Fi Network Control",
                labelHi = "वाई-फ़ाई नेटवर्क नियंत्रण",
            )
            OfflineCommand.Bluetooth -> return SensitiveCommandMatch(
                category = SensitiveCommandCategory.CONNECTIVITY,
                labelEn = "Bluetooth Settings Access",
                labelHi = "ब्लूटूथ सेटिंग्स एक्सेस",
            )
            is OfflineCommand.Flashlight -> return SensitiveCommandMatch(
                category = SensitiveCommandCategory.HARDWARE_CONTROL,
                labelEn = "Flashlight Hardware Control",
                labelHi = "फ्लैशलाइट हार्डवेयर नियंत्रण",
            )
            is OfflineCommand.Volume -> if (control.action != VolumeAction.OPEN_PANEL) {
                return SensitiveCommandMatch(
                    category = SensitiveCommandCategory.HARDWARE_CONTROL,
                    labelEn = "System Volume Override",
                    labelHi = "सिस्टम वॉल्यूम परिवर्तन",
                )
            }
            is OfflineCommand.MakeCall -> return SensitiveCommandMatch(
                category = SensitiveCommandCategory.CALL_DIALER,
                labelEn = "Outbound Phone Dialer",
                labelHi = "आउटबाउंड फ़ोन कॉल",
            )
            OfflineCommand.OfflineHelp,
            OfflineCommand.FullCapabilities,
            is OfflineCommand.PlayMusic,
            is OfflineCommand.SendMessage,
            is OfflineCommand.LaunchApp,
            is OfflineCommand.LaunchDynamicApp,
            null -> Unit
        }

        // 2. Outbound phone call / dialer fallback
        if (lower.startsWith("call ") || lower.startsWith("dial ") ||
            lower.startsWith("कॉल करो ") || lower.startsWith("फ़ोन करो ")
        ) {
            return SensitiveCommandMatch(
                category = SensitiveCommandCategory.CALL_DIALER,
                labelEn = "Outbound Phone Dialer",
                labelHi = "आउटबाउंड फ़ोन कॉल",
            )
        }

        // 3. Destructive local data / log purge phrases
        if (lower.containsAny(
                "clear history", "wipe history", "delete all logs", "erase logs",
                "delete all notes", "clear notes", "wipe memory", "reset all data",
                "इतिहास साफ़ करो", "सारे लॉग हटाओ", "सभी नोट्स हटाओ", "मेमोरी साफ़ करो",
            )
        ) {
            return SensitiveCommandMatch(
                category = SensitiveCommandCategory.DATA_DESTRUCTIVE,
                labelEn = "Erase Conversation / Memory Logs",
                labelHi = "इतिहास व मेमोरी हटाना",
            )
        }

        // 4. Security disabling / voiceprint modification phrases
        if (lower.containsAny(
                "disable voice security", "turn off voice security", "disable biometric",
                "delete voiceprint", "reset voiceprint", "disable security lock",
                "बायोमेट्रिक बंद करो", "वॉइस सुरक्षा बंद करो", "वॉइसप्रिंट हटाओ",
            )
        ) {
            return SensitiveCommandMatch(
                category = SensitiveCommandCategory.SECURITY_CONTROL,
                labelEn = "Security & Voiceprint Settings",
                labelHi = "सुरक्षा व वॉइसप्रिंट सेटिंग्स",
            )
        }

        return null
    }

    private fun String.containsAny(vararg needles: String): Boolean =
        needles.any { this.contains(it) }
}

data class SecurityControlUtility(val command: SecurityUtilityCommand)
