package com.example.voice

import com.example.data.preferences.AppLanguage
import com.example.device.OfflineCommand
import com.example.device.OfflineCommandParser
import com.example.device.VolumeAction
import java.util.Locale

object VoiceAnnouncementFormatter {

    fun formatAppBeforeLaunch(
        appName: String,
        language: AppLanguage,
    ): String {
        val cleanName = appName.trim().ifBlank {
            if (language == AppLanguage.HINDI) "ऐप" else "the app"
        }
        return if (language == AppLanguage.HINDI) {
            "जी, मैं $cleanName खोल रही हूँ।"
        } else {
            "Yes, opening $cleanName."
        }
    }

    fun formatAppAfterLaunch(
        appName: String,
        succeeded: Boolean,
        language: AppLanguage,
    ): String {
        val cleanName = appName.trim().ifBlank {
            if (language == AppLanguage.HINDI) "ऐप" else "App"
        }
        return if (language == AppLanguage.HINDI) {
            if (succeeded) {
                "$cleanName चालू हो गया है।"
            } else {
                "$cleanName नहीं खुल पाया।"
            }
        } else {
            if (succeeded) {
                "$cleanName is now open."
            } else {
                "Unable to open $cleanName."
            }
        }
    }

    fun formatConversationWakeGreeting(language: AppLanguage): String {
        return if (language == AppLanguage.HINDI) {
            "जी, बताइए क्या पूछना है आपको?"
        } else {
            "Yes, please tell me what you would like to ask?"
        }
    }

    fun formatConversationFollowUpPrompt(language: AppLanguage): String {
        return if (language == AppLanguage.HINDI) {
            "और बताइए, आपको क्या पूछना है?"
        } else {
            "Tell me more, what else would you like to ask?"
        }
    }

    fun formatWorkAcknowledge(
        language: AppLanguage,
        rawCommand: String,
    ): String {
        val isHindi = language == AppLanguage.HINDI
        return when (val cmd = OfflineCommandParser.parseControlCommand(rawCommand)) {
            is OfflineCommand.Volume -> when (cmd.action) {
                VolumeAction.RAISE -> if (isHindi) "जी, वॉल्यूम बढ़ा रही हूँ।" else "Yes, raising the volume."
                VolumeAction.LOWER -> if (isHindi) "जी, वॉल्यूम कम कर रही हूँ।" else "Yes, lowering the volume."
                VolumeAction.MUTE -> if (isHindi) "जी, आवाज़ म्यूट कर रही हूँ।" else "Yes, muting audio."
                VolumeAction.UNMUTE -> if (isHindi) "जी, आवाज़ अनम्यूट कर रही हूँ।" else "Yes, unmuting audio."
                VolumeAction.SET_PERCENT -> if (isHindi) {
                    "जी, वॉल्यूम ${cmd.percent ?: 50}% कर रही हूँ।"
                } else {
                    "Yes, setting volume to ${cmd.percent ?: 50}%."
                }
                VolumeAction.OPEN_PANEL -> if (isHindi) "जी, वॉल्यूम पैनल खोल रही हूँ।" else "Yes, opening volume panel."
            }

            is OfflineCommand.Flashlight -> if (isHindi) {
                when (cmd.explicitState) {
                    true -> "जी, टॉर्च चालू कर रही हूँ।"
                    false -> "जी, टॉर्च बंद कर रही हूँ।"
                    null -> "जी, टॉर्च बदल रही हूँ।"
                }
            } else {
                when (cmd.explicitState) {
                    true -> "Yes, turning on flashlight."
                    false -> "Yes, turning off flashlight."
                    null -> "Yes, toggling flashlight."
                }
            }

            is OfflineCommand.Wifi -> if (isHindi) "जी, वाई-फ़ाई सेटिंग्स खोल रही हूँ।" else "Yes, opening Wi-Fi controls."
            OfflineCommand.Bluetooth -> if (isHindi) "जी, ब्लूटूथ सेटिंग्स खोल रही हूँ।" else "Yes, opening Bluetooth settings."
            is OfflineCommand.MakeCall -> if (isHindi) "जी, कॉल मिला रही हूँ।" else "Yes, placing your call."
            is OfflineCommand.SendMessage -> if (isHindi) "जी, मैसेज तैयार कर रही हूँ।" else "Yes, preparing your message."
            is OfflineCommand.PlayMusic -> if (isHindi) "जी, गाना चालू कर रही हूँ।" else "Yes, playing music for you."
            else -> if (isHindi) "जी, आपका काम कर रही हूँ।" else "Yes, working on your request."
        }
    }

    fun formatWorkCompleted(
        language: AppLanguage,
        resultText: String,
    ): String {
        val clean = resultText.trim()
        if (clean.isBlank()) {
            return if (language == AppLanguage.HINDI) "काम पूरा हो गया है।" else "Done."
        }
        val lower = clean.lowercase(Locale.ROOT)
        val isErrorOrMissing = lower.contains("नहीं") ||
            lower.contains("अनुमति") ||
            lower.contains("उपलब्ध नहीं") ||
            lower.contains("किसको") ||
            lower.contains("कृपया") ||
            lower.contains("unavailable") ||
            lower.contains("couldn't") ||
            lower.contains("could not") ||
            lower.contains("unable") ||
            lower.contains("permission") ||
            lower.contains("no ") ||
            lower.contains("who would you like")
        if (isErrorOrMissing) {
            return clean
        }
        return if (language == AppLanguage.HINDI) {
            "काम पूरा हो गया है। $clean"
        } else {
            "Done. $clean"
        }
    }

    fun formatNotUnderstood(language: AppLanguage): String {
        return if (language == AppLanguage.HINDI) {
            "माफ़ कीजिए, समझ नहीं आया। कृपया दोबारा बताइए।"
        } else {
            "Sorry, I didn't catch that. Please say that again."
        }
    }

    fun formatIncomingCall(
        callerName: String?,
        language: AppLanguage,
    ): String {
        val cleanName = callerName?.trim()?.takeIf { it.isNotBlank() }
        return if (language == AppLanguage.HINDI) {
            if (cleanName != null) {
                "$cleanName का फोन आ रहा है।"
            } else {
                "अज्ञात नंबर से फोन आ रहा है।"
            }
        } else {
            if (cleanName != null) {
                "Incoming call from $cleanName."
            } else {
                "Incoming call from an unknown number."
            }
        }
    }

    fun scoreTtsVoice(
        name: String,
        localeLanguage: String,
        localeCountry: String,
        isNetworkRequired: Boolean,
        quality: Int,
        targetLanguageCode: String,
        preferFemale: Boolean,
    ): Int {
        var score = 0
        val normLang = localeLanguage.lowercase(Locale.ROOT)
        val normCountry = localeCountry.uppercase(Locale.ROOT)
        val targetLang = targetLanguageCode.lowercase(Locale.ROOT)
        val lowerName = name.lowercase(Locale.ROOT)

        if (normLang == targetLang) {
            score += 1000
        } else if (normLang == "hi" || normLang == "en") {
            score += 200
        }

        if (normCountry == "IN") {
            score += 250
        }

        if (!isNetworkRequired) {
            score += 120
        }

        score += (quality.coerceIn(0, 600) / 10)

        if (preferFemale) {
            val isExplicitFemale = FEMALE_MARKERS.any { lowerName.contains(it) }
            val isExplicitMale = MALE_MARKERS.any { lowerName.contains(it) }
            if (isExplicitFemale) {
                score += 400
            } else if (isExplicitMale) {
                score -= 350
            }
        }

        return score
    }

    fun detectUtteranceLanguageCode(
        text: String,
        fallbackLanguage: AppLanguage,
    ): String {
        var devanagariCount = 0
        var latinCount = 0
        for (ch in text) {
            when {
                ch in '\u0900'..'\u097F' -> devanagariCount++
                ch in 'A'..'Z' || ch in 'a'..'z' -> latinCount++
            }
        }
        return when {
            devanagariCount >= 2 -> AppLanguage.HINDI.languageCode
            latinCount >= 3 && devanagariCount == 0 -> AppLanguage.ENGLISH.languageCode
            else -> fallbackLanguage.languageCode
        }
    }

    private val FEMALE_MARKERS = listOf(
        "female",
        "woman",
        "girl",
        "-f-",
        "_f_",
        "#female",
        "x-hia",
        "x-hie",
        "x-hin-local",
        "x-ena",
        "x-enc",
        "x-ene",
        "kalpana",
        "lekha",
        "heera",
        "swara",
        "aditi",
        "raveena",
        "kajal",
        "neerja",
        "samantha",
        "karen",
    )

    private val MALE_MARKERS = listOf(
        "male",
        "-m-",
        "_m_",
        "#male",
        "x-hid",
        "x-hic",
        "x-end",
        "rishi",
        "prabhat",
        "hemant",
        "madhur",
        "arjun",
        "karan",
    )
}
