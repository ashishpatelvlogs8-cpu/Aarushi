package com.example.device

import java.util.Locale

enum class VolumeAction {
    RAISE,
    LOWER,
    MUTE,
    UNMUTE,
    SET_PERCENT,
    OPEN_PANEL,
}

enum class VolumeStream {
    MEDIA,
    ALARM,
    RING,
    CALL,
}

enum class MusicAppPreference {
    YOUTUBE,
    YOUTUBE_MUSIC,
    SPOTIFY,
    JIOSAAVN,
    GAANA,
    WYNK,
    AMAZON_MUSIC,
    APPLE_MUSIC,
    DEFAULT_MUSIC_PLAYER,
}

enum class MessageChannel {
    WHATSAPP,
    SMS,
    TELEGRAM,
    INSTAGRAM,
    GENERIC,
}

enum class LaunchAppTarget {
    YOUTUBE,
    YOUTUBE_MUSIC,
    CHROME,
    CAMERA,
    MAPS,
    WHATSAPP,
    INSTAGRAM,
    FACEBOOK,
    TELEGRAM,
    GMAIL,
    PLAY_STORE,
    MESSAGES,
    CONTACTS,
    GALLERY,
    SPOTIFY,
    JIOSAAVN,
    GAANA,
    WYNK,
    AMAZON_MUSIC,
    APPLE_MUSIC,
    SNAPCHAT,
    X_TWITTER,
    LINKEDIN,
    PHONEPE,
    GPAY,
    PAYTM,
    AMAZON,
    FLIPKART,
    NETFLIX,
    HOTSTAR,
    PRIME_VIDEO,
    SWIGGY,
    ZOMATO,
    UBER,
    OLA,
    FILES,
    PHONE_DIALER,
    CLOCK,
    CALCULATOR,
    CALENDAR,
    SETTINGS,
    DISPLAY_SETTINGS,
    LOCATION_SETTINGS,
    CHATGPT,
    GROQ,
    ELEVENLABS,
    MANUS_AI,
}

sealed interface OfflineCommand {
    data class Flashlight(val explicitState: Boolean?) : OfflineCommand
    data class Wifi(val desiredState: Boolean?) : OfflineCommand
    data class Volume(
        val action: VolumeAction,
        val stream: VolumeStream = VolumeStream.MEDIA,
        val percent: Int? = null,
    ) : OfflineCommand
    data object Bluetooth : OfflineCommand
    data object OfflineHelp : OfflineCommand
    data object FullCapabilities : OfflineCommand
    data class PlayMusic(
        val appPreference: MusicAppPreference,
        val songQuery: String? = null,
        val inBackground: Boolean = false,
    ) : OfflineCommand
    data class SendMessage(
        val channel: MessageChannel,
        val recipient: String? = null,
        val messageBody: String? = null,
    ) : OfflineCommand
    data class MakeCall(
        val target: String?,
    ) : OfflineCommand
    data class LaunchApp(
        val target: LaunchAppTarget,
        val searchQuery: String? = null,
    ) : OfflineCommand
    data class LaunchDynamicApp(
        val appName: String,
    ) : OfflineCommand
}

object OfflineCommandParser {

    fun parseControlCommand(rawInput: String): OfflineCommand? {
        val trimmed = rawInput.trim()
        val lower = trimmed.lowercase(Locale.ROOT)
        if (lower.isBlank()) return null

        // 0. Offline capabilities summary (must precede general capability check)
        if (lower.containsAny(
                "offline commands",
                "offline help",
                "what can you do offline",
                "work offline",
                "ऑफलाइन कमांड",
                "ऑफ़लाइन कमांड",
                "बिना इंटरनेट",
            )
        ) {
            return OfflineCommand.OfflineHelp
        }

        // 0b. "What can you do?" / "तुम क्या-क्या कर सकते हो?"
        if (isCapabilitiesQuery(lower)) {
            return OfflineCommand.FullCapabilities
        }

        // 1. Flashlight / Torch
        if (lower.containsAny("flashlight", "torch", "flash light", "टॉर्च", "फ्लैशलाइट", "बत्ती")) {
            val explicitState = when {
                lower.containsAny(" off", "off ", "disable", "stop", "close", "shut", "बंद", "बुझा") -> false
                lower.containsAny(" on", "on ", "enable", "start", "open", "चालू", "ऑन", "जला") -> true
                else -> null
            }
            return OfflineCommand.Flashlight(explicitState = explicitState)
        }

        // 2. Wi-Fi quick toggle / settings panel (defer "network status" / "diagnostics" to Diagnostics)
        val mentionsWifi = lower.containsAny("wifi", "wi-fi", "wi fi", "वाईफाई", "वाई-फ़ाई", "वाई फ़ाई", "वाइफाई")
        val isDiagnosticsQuery = lower.containsAny("network status", "wifi status", "wi-fi status", "diagnostics", "system status")
        if (mentionsWifi && !isDiagnosticsQuery) {
            val desiredState = when {
                lower.containsAny(" off", "disable", "disconnect", "बंद", "ऑफ") -> false
                lower.containsAny(" on", "enable", "connect", "चालू", "ऑन") -> true
                else -> null
            }
            return OfflineCommand.Wifi(desiredState = desiredState)
        }

        // 3. Volume & Mute controls (including natural Hindi/Hinglish/English phrasing)
        val mentionsVolume = lower.containsAny(
            "volume", "वॉल्यूम", "वोल्यूम", "वाल्यूम",
            "mute", "unmute", "म्यूट", "अनम्यूट",
            "louder", "quieter", "softer",
            "आवाज़", "आवाज", "साउंड", "awaz", "aawaz", "sound",
        )
        val hasVolumeDirection = lower.containsAny(
            "up", "down", "increase", "decrease", "raise", "lower", "higher", "boost",
            "reduce", "less", "mute", "unmute", "max", "full", "half", "min", "settings", "panel",
            "बढ़ा", "कम", "तेज़", "तेज", "धीम", "ऊपर", "नीचे", "ज्यादा", "ज़्यादा",
            "बंद", "खोल", "फुल", "आधा", "सेटिंग",
            "badha", "kam", "tez", "tej", "dhima", "zyada", "jyada",
        ) || Regex("\\b\\d{1,3}\\s*(?:%|percent|प्रतिशत)?").containsMatchIn(lower)

        val isPureAudioWord = lower.containsAny(
            "volume", "वॉल्यूम", "वोल्यूम", "वाल्यूम",
            "mute", "unmute", "म्यूट", "अनम्यूट",
            "louder", "quieter", "softer",
            "sound up", "sound down", "increase sound", "decrease sound",
            "turn up sound", "turn down sound", "turn up audio", "turn down audio", "sound settings",
        )
        if (mentionsVolume && (isPureAudioWord || hasVolumeDirection)) {
            val stream = when {
                lower.containsAny("alarm", "अलार्म") -> VolumeStream.ALARM
                lower.containsAny("ringtone", "ringer", "ring", "रिंग") -> VolumeStream.RING
                lower.containsAny("call volume", "in call", "कॉल") -> VolumeStream.CALL
                else -> VolumeStream.MEDIA
            }

            val percentMatch = Regex("(?:to\\s+|at\\s+|volume\\s+|वॉल्यूम\\s+|वोल्यूम\\s+|वाल्यूम\\s+|आवाज़\\s+|आवाज\\s+)?(\\d{1,3})\\s*(?:%|percent|per cent|प्रतिशत)?")
                .findAll(lower)
                .firstOrNull { match ->
                    val raw = match.value
                    val hasNumberContext = raw.contains("%") ||
                        raw.contains("percent") ||
                        raw.contains("प्रतिशत") ||
                        raw.startsWith("to ") ||
                        raw.startsWith("at ") ||
                        raw.contains("volume") ||
                        raw.contains("वॉल्यूम") ||
                        raw.contains("वोल्यूम") ||
                        raw.contains("वाल्यूम") ||
                        raw.contains("आवाज़") ||
                        raw.contains("आवाज")
                    hasNumberContext && match.groupValues[1].toIntOrNull() != null
                }

            val explicitPercent = percentMatch?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(0, 100)
                ?: when {
                    lower.containsAny("max volume", "full volume", "maximum volume", "फुल वॉल्यूम", "अधिकतम वॉल्यूम", "फुल आवाज", "फुल आवाज़") -> 100
                    lower.containsAny("half volume", "mid volume", "50 percent", "आधा वॉल्यूम", "आधी आवाज", "आधी आवाज़") -> 50
                    lower.containsAny("min volume", "minimum volume", "lowest volume", "न्यूनतम वॉल्यूम") -> 10
                    else -> null
                }

            val action = when {
                lower.containsAny("unmute", "अनम्यूट", "आवाज़ खोल", "आवाज खोल") -> VolumeAction.UNMUTE
                lower.containsAny("mute", "silence", "silent", "म्यूट", "आवाज़ बंद", "आवाज बंद") -> VolumeAction.MUTE
                explicitPercent != null -> VolumeAction.SET_PERCENT
                lower.containsAny("up", "increase", "raise", "higher", "louder", "boost", "बढ़ा", "तेज़", "तेज", "ऊपर", "ज्यादा", "ज़्यादा", "badha", "tez", "tej", "zyada", "jyada") ->
                    VolumeAction.RAISE
                lower.containsAny("down", "decrease", "lower", "quieter", "softer", "reduce", "less", "कम", "धीम", "नीचे", "kam", "dhima") ->
                    VolumeAction.LOWER
                else -> VolumeAction.OPEN_PANEL
            }

            return OfflineCommand.Volume(
                action = action,
                stream = stream,
                percent = explicitPercent,
            )
        }

        // 4. Bluetooth quick settings
        if (lower.containsAny("bluetooth", "ब्लूटूथ")) {
            return OfflineCommand.Bluetooth
        }

        // 5. WhatsApp / SMS / Social Messaging
        parseSendMessageCommand(trimmed, lower)?.let { return it }

        // 5b. Calling by spoken contact name or phone number
        parseMakeCallCommand(trimmed, lower)?.let { return it }

        // 6. Song & Music playback (YouTube, Spotify, YouTube Music, JioSaavn, background/playground, etc.)
        parsePlayMusicCommand(trimmed, lower)?.let { return it }

        // 7. Launch apps (YouTube, Chrome, Instagram, WhatsApp, Facebook, Camera, + any installed app)
        parseLaunchAppCommand(trimmed, lower)?.let { return it }

        return null
    }

    fun isCapabilitiesQuery(rawLower: String): Boolean {
        val cleaned = rawLower
            .replace(Regex("[.,!?।\"'`~:;]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isBlank()) return false

        if (cleaned.containsAny(
                "क्या-क्या कर सक",
                "क्या क्या कर सक",
                "क्या-क्या कर पाए",
                "क्या क्या कर पाए",
                "क्या कर सकती हो",
                "क्या कर सकते हो",
                "क्या कर सकते हैं",
                "क्या कर सकती हैं",
                "क्या क्या फीचर",
                "क्या-क्या फीचर",
                "kya kya kar sak",
                "kya kar sakti ho",
                "kya kar sakte ho",
                "what can you do",
                "what all can you do",
                "what things can you do",
                "your capabilities",
                "what are your features",
                "how can you help me",
            )
        ) {
            return true
        }
        return false
    }

    fun buildCapabilitiesReply(isHindiLocale: Boolean, rawInput: String = ""): String {
        val useHindi = isHindiLocale || rawInput.any { it in '\u0900'..'\u097F' } ||
            rawInput.lowercase(Locale.ROOT).containsAny("kya", "sakti", "sakte", "kar")
        return if (useHindi) {
            "मैं सब कुछ कर सकती हूँ! बोलने पर मैं YouTube पर या किसी भी म्यूज़िक ऐप व बैकग्राउंड में गाने चला सकती हूँ; WhatsApp, Telegram या SMS से मैसेज भेज सकती हूँ; YouTube, Chrome, Instagram, Facebook, WhatsApp, कैमरा, मैप्स, सेटिंग्स व कोई भी ऐप खोल सकती हूँ; वॉल्यूम कम-तेज़ या म्यूट कर सकती हूँ; फ्लैशलाइट, वाई-फ़ाई, ब्लूटूथ, अलार्म, टाइमर, वेब खोज, कॉल, नोट्स व सुरक्षा लॉक भी संभाल सकती हूँ।"
        } else {
            "I can do everything you ask! By voice I can play songs on YouTube, Spotify, YouTube Music, or in the background; send WhatsApp, Telegram, and SMS messages; open YouTube, Chrome, Instagram, Facebook, WhatsApp, Camera, Maps, Settings, and any installed app; adjust or mute volume; control flashlight, Wi-Fi, Bluetooth, timers, alarms, web search, calls, memory notes, routines, and owner biometric security."
        }
    }

    private fun parseSendMessageCommand(trimmed: String, lower: String): OfflineCommand.SendMessage? {
        val isJustOpeningMessagesApp = lower in setOf(
            "messages", "open messages", "launch messages", "messages ऐप", "संदेश ऐप",
        ) || (lower.containsAny("messages", "संदेश ऐप", "मैसेज ऐप") &&
            lower.containsAny("ओपन", "खोल", "open", "launch") &&
            !lower.containsAny("भेज", "send", "को", "कि", "saying", "message to"))
        if (isJustOpeningMessagesApp) return null

        val mentionsMessagingChannel = lower.containsAny(
            "whatsapp", "whats app", "व्हाट्सएप", "व्हाट्सऐप", "वाट्सएप", "वॉट्सएप",
            "telegram", "टेलीग्राम", "sms", "एसएमएस",
        )
        val hasSendVerb = lower.containsAny("भेज", "लिख", "send", "bhej", "likh")

        val isMessageIntent = lower.containsAny(
            "मैसेज कर", "मैसेज भेज", "मैसेज लिख", "मैसेज डाल", "पे मैसेज", "पर मैसेज", "को मैसेज",
            "संदेश भेज", "संदेश लिख", "व्हाट्सएप मैसेज", "वॉट्सएप मैसेज", "whatsapp मैसेज",
            "message kar", "message bhej", "msg kar", "msg bhej", "sms kar", "sms bhej",
            "send message", "send a message", "send whatsapp", "whatsapp message", "whatsapp msg",
            "send sms", "send text", "text message", "message to ",
        ) || (mentionsMessagingChannel && hasSendVerb) ||
            (lower.contains(" को ") && lower.containsAny("भेजो", "भेज दो", "bhejo")) ||
            lower.startsWith("message ") || lower.startsWith("msg ") || lower.startsWith("sms ")

        if (!isMessageIntent) return null

        val channel = when {
            lower.containsAny("whatsapp", "whats app", "व्हाट्सएप", "व्हाट्सऐप", "वाट्सएप", "वॉट्सएप") ->
                MessageChannel.WHATSAPP
            lower.containsAny("telegram", "टेलीग्राम") ->
                MessageChannel.TELEGRAM
            lower.containsAny("instagram", "insta", "इंस्टाग्राम", "इंस्टा") ->
                MessageChannel.INSTAGRAM
            lower.containsAny("sms", "text", "एसएमएस") ->
                MessageChannel.SMS
            else -> MessageChannel.SMS
        }

        // Extract explicit phone number if spoken
        val phoneMatch = Regex("(\\+?\\d[\\d\\s-]{6,14}\\d)").find(trimmed)
        var phoneRecipient = phoneMatch?.value?.filter { it.isDigit() || it == '+' }

        var working = trimmed
        if (phoneMatch != null) {
            working = working.removeRange(phoneMatch.range).trim()
        }

        // Remove leading channel/action phrases
        val leadPatterns = listOf(
            Regex("^(?:send\\s+(?:a\\s+)?)?(?:whatsapp|whats app|telegram|instagram|sms|text)\\s+(?:पर|पे|में|से|on|via)\\s*", RegexOption.IGNORE_CASE),
            Regex("^(?:send\\s+(?:a\\s+)?)?(?:whatsapp|whats app|telegram|instagram|sms|text)\\s+(?:message|msg|text)\\s*", RegexOption.IGNORE_CASE),
            Regex("^(?:whatsapp|whats app|व्हाट्सएप|व्हाट्सऐप|वाट्सएप|वॉट्सएप|telegram|टेलीग्राम|instagram|इंस्टाग्राम|sms|एसएमएस)\\s*(?:पर|पे|में|से|on|via)?\\s*", RegexOption.IGNORE_CASE),
            Regex("^(?:send\\s+(?:a\\s+)?message|send\\s+sms|message|msg|sms|मैसेज\\s*(?:करो|करें|भेजो|भेजें|लिखो)?|संदेश\\s*(?:भेजो|लिखो)?)\\s*", RegexOption.IGNORE_CASE),
        )
        var changed: Boolean
        do {
            changed = false
            for (pattern in leadPatterns) {
                val replaced = working.replaceFirst(pattern, "").trim()
                if (replaced != working) {
                    working = replaced
                    changed = true
                }
            }
        } while (changed)

        // Strip trailing command verbs cleanly
        val tailPattern = Regex(
            "(?:\\s+(?:मैसेज|संदेश|message|msg))?\\s*(?:करो|करें|कर|कीजिए|भेजो|भेजें|भेज\\s*दो|लिखो|डालो|दो|karo|karen|bhejo|send)$",
            RegexOption.IGNORE_CASE,
        )
        working = working.replace(tailPattern, "").trim()

        var namedRecipient: String? = null
        var body: String? = null

        val kiMatch = Regex("^कि\\s+(.+)$").find(working)
        if (kiMatch != null) {
            body = kiMatch.groupValues[1].trim()
        } else {
            val koMatch = Regex("^(.+?)\\s+(?:को|to)\\s+(.+)$", RegexOption.IGNORE_CASE).find(working)
            val koOnlyMatch = Regex("^(.+?)\\s+(?:को)$").find(working)
            val enToSayingMatch = Regex("^to\\s+(.+?)\\s+(?:saying|that|:)\\s+(.+)$", RegexOption.IGNORE_CASE).find(working)
            val enToMatch = Regex("^to\\s+([\\p{L}0-9_]+)\\s+(.+)$", RegexOption.IGNORE_CASE).find(working)
            val enOnlyToMatch = Regex("^to\\s+(.+)$", RegexOption.IGNORE_CASE).find(working)

            when {
                enToSayingMatch != null -> {
                    namedRecipient = enToSayingMatch.groupValues[1].trim()
                    body = enToSayingMatch.groupValues[2].trim()
                }
                koMatch != null -> {
                    val left = koMatch.groupValues[1].trim()
                    val right = koMatch.groupValues[2].trim().replace(Regex("^कि\\s+"), "").trim()
                    if (phoneRecipient == null) namedRecipient = left
                    body = right
                }
                koOnlyMatch != null -> {
                    if (phoneRecipient == null) namedRecipient = koOnlyMatch.groupValues[1].trim()
                }
                enToMatch != null -> {
                    if (phoneRecipient == null) namedRecipient = enToMatch.groupValues[1].trim()
                    body = enToMatch.groupValues[2].trim()
                }
                enOnlyToMatch != null -> {
                    if (phoneRecipient == null) namedRecipient = enOnlyToMatch.groupValues[1].trim()
                }
                working.isNotBlank() -> {
                    body = working.trim()
                }
            }
        }

        // Clean leftover "को" from phone-extracted phrases (e.g. "को मैं आ रहा हूँ")
        body = body?.replace(Regex("^को\\s+"), "")?.trim()?.takeIf { it.isNotBlank() }
        namedRecipient = namedRecipient?.takeIf {
            it.isNotBlank() && it.lowercase(Locale.ROOT) !in setOf("whatsapp", "sms", "मैसेज", "message")
        }

        return OfflineCommand.SendMessage(
            channel = channel,
            recipient = phoneRecipient ?: namedRecipient,
            messageBody = body,
        )
    }

    private fun parseMakeCallCommand(trimmed: String, lower: String): OfflineCommand.MakeCall? {
        if (lower.containsAny("phonepe", "phone pe", "फ़ोनपे", "फोनपे", "call volume", "फ़ोन ऐप", "phone app")) {
            return null
        }

        val isEnglishCallLead = lower.startsWith("call ") ||
            lower.startsWith("dial ") ||
            lower.startsWith("ring ") ||
            lower.startsWith("phone ") ||
            lower.startsWith("make a call") ||
            lower.startsWith("place a call")

        val hasHindiCallPhrase = lower.containsAny(
            "कॉल लगा", "कॉल कर", "कॉल मिला", "कॉल कीजि",
            "फोन लगा", "फोन कर", "फोन मिला", "फोन कीजि",
            "फ़ोन लगा", "फ़ोन कर", "फ़ोन मिला", "फ़ोन कीजि",
            "रिंग कर", "बात करा", "का नंबर लगा",
            "call lagao", "call lagaiye", "call karo", "call karen", "call milao", "call kijiye",
            "phone lagao", "phone karo", "phone karen", "phone milao", "phone kijiye",
            "ko call", "ko phone",
        )

        if (!isEnglishCallLead && !hasHindiCallPhrase) {
            return null
        }

        // Extract explicit phone number first if present
        val phoneMatch = Regex("(\\+?\\d[\\d\\s-]{4,14}\\d)").find(trimmed)
        val explicitPhone = phoneMatch?.value?.filter { it.isDigit() || it == '+' }

        var working = trimmed
        // Strip leading polite / assistant prefixes if passed directly
        working = working
            .replace(
                Regex(
                    "^(?:please|plz|kindly|कृपया|ज़रा|जरा|अरे|भाई)\\s+",
                    RegexOption.IGNORE_CASE,
                ),
                "",
            )
            .trim()

        // Strip English call prefixes
        working = working
            .replace(
                Regex(
                    "^(?:please\\s+)?(?:make\\s+a\\s+call\\s+(?:to\\s+)?|place\\s+a\\s+call\\s+(?:to\\s+)?|call\\s+(?:to\\s+|karo\\s+|karen\\s+|lagao\\s+|milao\\s+|on\\s+)?|dial\\s+|ring\\s+|phone\\s+(?:karo\\s+|lagao\\s+|milao\\s+|to\\s+)?)",
                    RegexOption.IGNORE_CASE,
                ),
                "",
            )
            .trim()

        // Strip Hindi/Hinglish leading call verbs (e.g., "कॉल लगाओ राहुल को", "फ़ोन करो मम्मी")
        working = working
            .replace(
                Regex(
                    "^(?:कॉल|फोन|फ़ोन|रिंग)\\s*(?:लगाओ|लगाएं|लगाइए|लगा\\s*दो|लगा|करो|करें|करिए|कीजिए|कर\\s*दो|कर|मिलाओ|मिलाएं|मिलाइए|मिला)\\s*(?:से|को|to|ko|se)?\\s*",
                    RegexOption.IGNORE_CASE,
                ),
                "",
            )
            .trim()

        // Strip trailing Hindi/Hinglish call verbs and postpositions (e.g., "राहुल को कॉल लगाओ", "Rahul ko call lagao", "अमित का नंबर लगाओ")
        working = working
            .replace(
                Regex(
                    "\\s*(?:(?:का|ka)\\s+(?:नंबर|number)\\s+(?:लगा(?:ओ|एं|इए|दो)?|lagao|dial)|(?:को|से|ko|se)\\s+(?:कॉल|फोन|फ़ोन|रिंग|call|phone|ring)\\s*(?:लगाओ|लगाएं|लगाइए|लगा\\s*दो|लगा|करो|करें|करिए|कीजिए|कर\\s*दो|कर\\s*दें|कर|मिलाओ|मिलाएं|मिलाइए|मिला|लगा\\s*दें|karo|karen|lagao|lagaiye|milao|kijiye)?|(?:से|se)\\s+(?:बात|baat)\\s+(?:करा(?:ओ|एं|इए|दो)?|karao))$",
                    RegexOption.IGNORE_CASE,
                ),
                "",
            )
            .trim()

        // Clean remaining standalone trailing/leading connector tokens
        working = working
            .replace(Regex("(?:\\s+(?:को|से|ko|se|please|करो|करें|लगाओ|लगाएं|मिलाओ|karo|karen|lagao|lagaiye|milao|kijiye|now|जी|ji))$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("(?:\\s+(?:को|से|ko|se))$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("^(?:को|to|ko)\\s+", RegexOption.IGNORE_CASE), "")
            .trim(',', '.', '!', '?', '।', ' ')

        val target = when {
            explicitPhone != null -> explicitPhone
            working.length >= 2 && working.lowercase(Locale.ROOT) !in setOf(
                "कॉल", "फोन", "फ़ोन", "call", "phone", "dial", "करो", "लगाओ", "मिलाओ", "नंबर",
            ) -> working
            else -> null
        }

        return OfflineCommand.MakeCall(target = target)
    }

    private fun parsePlayMusicCommand(trimmed: String, lower: String): OfflineCommand.PlayMusic? {
        val hasSongNoun = lower.containsAny(
            "गाना", "गाने", "गीत", "सॉन्ग", "म्यूज़िक", "म्यूजिक",
            "song", "songs", "music", "track", "gaana", "gana", "geet",
        )
        val hasPlayAction = lower.containsAny(
            "चालू", "चला", "बजा", "सुन", "सुना", "लगा",
            "play", "listen", "start", "run", "stream", "chalu", "chalao", "bajao", "sunao",
        )
        val inBackground = lower.containsAny(
            "background", "playground", "बैकग्राउंड", "प्लेग्राउंड", "बैक ग्राउंड",
        )

        if (!hasSongNoun && !(inBackground && hasPlayAction)) {
            return null
        }

        // If user just asked "YouTube Music ओपन करें" without asking to play a song, let LaunchApp open it cleanly
        val asksOpenMusicAppOnly = lower.containsAny("ओपन", "खोल", "open", "launch") &&
            !lower.containsAny("गाना", "गाने", "गीत", "सॉन्ग", "song", "songs", "play", "बजा", "चला")
        if (asksOpenMusicAppOnly) return null

        val appPreference = when {
            lower.containsAny("youtube music", "यूट्यूब म्यूजिक", "यूट्यूब म्यूज़िक", "yt music") ->
                MusicAppPreference.YOUTUBE_MUSIC
            lower.containsAny("spotify", "स्पॉटिफ़ाई", "स्पॉटिफाई") ->
                MusicAppPreference.SPOTIFY
            lower.containsAny("jiosaavn", "jio saavn", "saavn", "जियोसावन", "जियो सावन", "सावन") ->
                MusicAppPreference.JIOSAAVN
            lower.containsAny("gaana app", "गाना ऐप", "गाना एप्प") ->
                MusicAppPreference.GAANA
            lower.containsAny("wynk", "विंक") ->
                MusicAppPreference.WYNK
            lower.containsAny("amazon music", "अमेज़न म्यूजिक", "अमेजन म्यूजिक") ->
                MusicAppPreference.AMAZON_MUSIC
            lower.containsAny("apple music", "एप्पल म्यूजिक", "एपल म्यूजिक") ->
                MusicAppPreference.APPLE_MUSIC
            lower.containsAny("youtube", "यूट्यूब", "यू ट्यूब", "यूटूब") ->
                MusicAppPreference.YOUTUBE
            lower.containsAny("किसी भी ऐप", "किसी पर", "kisi bhi app", "any app") ->
                MusicAppPreference.DEFAULT_MUSIC_PLAYER
            inBackground ->
                MusicAppPreference.DEFAULT_MUSIC_PLAYER
            else ->
                MusicAppPreference.YOUTUBE
        }

        val songNoiseTokens = setOf(
            "play", "listen", "start", "run", "open", "launch", "stream", "song", "songs", "music", "track",
            "a", "the", "my", "on", "in", "to", "for", "background", "playground", "any", "app", "please",
            "youtube", "yt", "spotify", "jiosaavn", "saavn", "wynk", "amazon", "apple",
            "गाना", "गाने", "गीत", "सॉन्ग", "म्यूज़िक", "म्यूजिक", "चालू", "चलाओ", "चला", "चलाएं", "चलाइए",
            "बजाओ", "बजा", "सुनाओ", "सुना", "सुनना", "लगाओ", "करो", "करें", "कीजिए", "दो", "दीजिए",
            "पर", "पे", "में", "से", "का", "की", "के", "को", "जाकर", "कोई", "भी", "एक", "किसी", "ऐप", "एप्प",
            "यूट्यूब", "स्पॉटिफ़ाई", "स्पॉटिफाई", "जियोसावन", "सावन", "विंक", "बैकग्राउंड", "प्लेग्राउंड", "कृपया",
            "gaana", "gana", "geet", "chalu", "chalao", "bajao", "karo", "karen", "par", "pe", "me", "kisi", "bhi",
        )

        val cleanedWords = trimmed
            .replace(Regex("(?:youtube music|amazon music|apple music|jio saavn)", RegexOption.IGNORE_CASE), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { token ->
                val cleanToken = token.lowercase(Locale.ROOT).trim(',', '.', '!', '?', '।')
                cleanToken.isNotBlank() && cleanToken !in songNoiseTokens
            }

        val songQuery = cleanedWords.joinToString(" ").trim().takeIf { it.length >= 2 }

        return OfflineCommand.PlayMusic(
            appPreference = appPreference,
            songQuery = songQuery,
            inBackground = inBackground,
        )
    }

    private fun parseLaunchAppCommand(trimmed: String, lower: String): OfflineCommand? {
        val hasLaunchAction = lower.containsAny(
            "open", "launch", "start", "run", "play",
            "ओपन", "खोल", "चालू", "शुरू", "चला", "ऑन", "स्टार्ट",
            "khol", "kholo", "kholna", "kholiye", "khol do", "chalu", "chalao", "chala do",
            "start karo", "on karo", "open karo", "open kar do",
        )

        if (lower.containsAny("youtube music", "यूट्यूब म्यूजिक", "यूट्यूब म्यूज़िक", "yt music")) {
            return OfflineCommand.LaunchApp(LaunchAppTarget.YOUTUBE_MUSIC)
        }

        if (lower.containsAny("youtube", "यूट्यूब", "यू ट्यूब", "यूटूब")) {
            val ytQuery = extractSearchAfterApp(trimmed, listOf("youtube", "यूट्यूब", "यू ट्यूब", "यूटूब"))
            if (hasLaunchAction || ytQuery != null || lower == "youtube" || lower == "यूट्यूब") {
                return OfflineCommand.LaunchApp(LaunchAppTarget.YOUTUBE, ytQuery)
            }
        }

        if (lower.containsAny("chrome", "क्रोम", "ब्राउज़र", "browser")) {
            val chromeQuery = extractSearchAfterApp(trimmed, listOf("chrome", "क्रोम", "browser", "ब्राउज़र"))
            if (hasLaunchAction || chromeQuery != null || lower in setOf("chrome", "क्रोम", "browser", "ब्राउज़र")) {
                return OfflineCommand.LaunchApp(LaunchAppTarget.CHROME, chromeQuery)
            }
        }

        val targetMappings: List<Pair<LaunchAppTarget, List<String>>> = listOf(
            LaunchAppTarget.CAMERA to listOf("camera", "कैमरा"),
            LaunchAppTarget.MAPS to listOf("google maps", "maps", "मैप्स", "गूगल मैप", "नक्शा"),
            LaunchAppTarget.WHATSAPP to listOf("whatsapp", "whats app", "व्हाट्सएप", "व्हाट्सऐप", "वाट्सएप", "वॉट्सएप"),
            LaunchAppTarget.INSTAGRAM to listOf("instagram", "insta", "इंस्टाग्राम", "इंस्टा"),
            LaunchAppTarget.FACEBOOK to listOf("facebook", "फ़ेसबुक", "फेसबुक"),
            LaunchAppTarget.TELEGRAM to listOf("telegram", "टेलीग्राम"),
            LaunchAppTarget.GMAIL to listOf("gmail", "जीमेल"),
            LaunchAppTarget.PLAY_STORE to listOf("play store", "playstore", "प्ले स्टोर"),
            LaunchAppTarget.MESSAGES to listOf("messages", "संदेश ऐप", "मैसेज ऐप"),
            LaunchAppTarget.CONTACTS to listOf("contacts", "कॉन्टैक्ट्स", "संपर्क"),
            LaunchAppTarget.GALLERY to listOf("gallery", "google photos", "photos", "गैलरी", "फ़ोटो"),
            LaunchAppTarget.SPOTIFY to listOf("spotify", "स्पॉटिफ़ाई", "स्पॉटिफाई"),
            LaunchAppTarget.JIOSAAVN to listOf("jiosaavn", "jio saavn", "saavn", "जियोसावन", "जियो सावन"),
            LaunchAppTarget.GAANA to listOf("gaana app", "गाना ऐप", "गाना एप्प"),
            LaunchAppTarget.WYNK to listOf("wynk", "विंक"),
            LaunchAppTarget.AMAZON_MUSIC to listOf("amazon music", "अमेज़न म्यूजिक", "अमेजन म्यूजिक"),
            LaunchAppTarget.APPLE_MUSIC to listOf("apple music", "एप्पल म्यूजिक", "एपल म्यूजिक"),
            LaunchAppTarget.SNAPCHAT to listOf("snapchat", "स्नैपचैट"),
            LaunchAppTarget.X_TWITTER to listOf("twitter", "x app", "ट्विटर"),
            LaunchAppTarget.LINKEDIN to listOf("linkedin", "लिंक्डइन"),
            LaunchAppTarget.PHONEPE to listOf("phonepe", "phone pe", "फ़ोनपे", "फोनपे"),
            LaunchAppTarget.GPAY to listOf("google pay", "gpay", "g pay", "गूगल पे", "जीपे"),
            LaunchAppTarget.PAYTM to listOf("paytm", "पेटीएम"),
            LaunchAppTarget.AMAZON to listOf("amazon", "अमेज़न", "अमेजन"),
            LaunchAppTarget.FLIPKART to listOf("flipkart", "फ्लिपकार्ट"),
            LaunchAppTarget.NETFLIX to listOf("netflix", "नेटफ्लिक्स"),
            LaunchAppTarget.HOTSTAR to listOf("hotstar", "jiohotstar", "हॉटस्टार"),
            LaunchAppTarget.PRIME_VIDEO to listOf("prime video", "प्राइम वीडियो"),
            LaunchAppTarget.SWIGGY to listOf("swiggy", "स्विगी"),
            LaunchAppTarget.ZOMATO to listOf("zomato", "ज़ोमैटो", "जोमैटो"),
            LaunchAppTarget.UBER to listOf("uber", "उबर"),
            LaunchAppTarget.OLA to listOf("ola", "ओला"),
            LaunchAppTarget.FILES to listOf("files", "file manager", "फ़ाइल", "फाइल मैनेजर"),
            LaunchAppTarget.PHONE_DIALER to listOf("phone app", "dialer", "डायलर"),
            LaunchAppTarget.CLOCK to listOf("clock app", "open clock", "घड़ी खोलो", "घड़ी"),
            LaunchAppTarget.CALCULATOR to listOf("calculator", "कैलकुलेटर"),
            LaunchAppTarget.CALENDAR to listOf("calendar", "कैलेंडर"),
            LaunchAppTarget.DISPLAY_SETTINGS to listOf("display settings", "brightness settings", "डिस्प्ले सेटिंग", "ब्राइटनेस सेटिंग"),
            LaunchAppTarget.LOCATION_SETTINGS to listOf("location settings", "gps settings", "लोकेशन सेटिंग"),
            LaunchAppTarget.SETTINGS to listOf(
                "android settings", "device settings", "phone settings", "mobile settings",
                "system settings", "open settings", "settings", "setting",
                "मोबाइल सेटिंग", "फोन सेटिंग", "फ़ोन सेटिंग", "सेटिंग्स", "सेटिंग",
            ),
            LaunchAppTarget.CHATGPT to listOf("chatgpt", "chat gpt", "चैटजीपीटी", "चैट जीपीटी"),
            LaunchAppTarget.GROQ to listOf("groq", "ग्रॉक", "ग्रोक"),
            LaunchAppTarget.ELEVENLABS to listOf("elevenlabs", "eleven labs", "इलेवनलैब्स", "इलेवन लैब्स"),
            LaunchAppTarget.MANUS_AI to listOf("manus ai", "manus", "मैनस एआई", "मैनस"),
        )

        for ((target, keywords) in targetMappings) {
            if (keywords.any { lower.containsWordOrPhrase(it) }) {
                val exactMatch = keywords.any { lower == it }
                if (hasLaunchAction || exactMatch) {
                    val query = if (target == LaunchAppTarget.MAPS) {
                        extractSearchAfterApp(trimmed, keywords)
                    } else {
                        null
                    }
                    return OfflineCommand.LaunchApp(target = target, searchQuery = query)
                }
            }
        }

        // Common Hindi ASR typo: "कमरा" for "कैमरा", only when paired with an explicit launch verb
        if (hasLaunchAction && lower.containsWordOrPhrase("कमरा")) {
            return OfflineCommand.LaunchApp(target = LaunchAppTarget.CAMERA)
        }

        // Dynamic fallback for ANY other app name explicitly asked to launch (e.g., "Truecaller ओपन करें", "Open Zoom")
        val nonAppCommandTerms = lower.containsAny(
            "timer", "टाइमर", "alarm", "अलार्म", "call ", "dial ", "कॉल ", "फ़ोन ",
            "search ", "google ", "सर्च ", "खोजो", "remember ", "याद रख", "note ", "नोट",
            "system status", "diagnostics", "battery", "बैटरी", "सिस्टम स्टेटस", "time", "समय",
            "सारा ऐप", "सभी ऐप", "all apps", "सब कुछ",
        )
        if (hasLaunchAction && !nonAppCommandTerms) {
            val dynamicCandidate = extractDynamicAppName(trimmed)
            if (dynamicCandidate != null) {
                return OfflineCommand.LaunchDynamicApp(dynamicCandidate)
            }
        }

        return null
    }

    private fun extractDynamicAppName(trimmed: String): String? {
        val launchNoiseTokens = setOf(
            "open", "launch", "start", "run", "app", "the", "my", "please",
            "ओपन", "खोलो", "खोलें", "खोलिए", "खोल", "चालू", "करो", "करें", "कीजिए",
            "शुरू", "चलाओ", "चला", "ऑन", "दो", "दीजिए", "कृपया", "ऐप", "एप्प", "को",
            "kholo", "kholiye", "chalu", "chalao", "karo", "karen", "kijiye",
        )
        val words = trimmed.split(Regex("\\s+")).filter { token ->
            val w = token.lowercase(Locale.ROOT).trim(',', '.', '!', '?', '।')
            w.isNotBlank() && w !in launchNoiseTokens
        }
        val candidate = words.joinToString(" ").trim()
        return candidate.takeIf { it.length in 2..36 && words.size <= 3 }
    }

    private fun extractSearchAfterApp(trimmed: String, appKeywords: List<String>): String? {
        val noiseTokens = setOf(
            "open", "launch", "start", "run", "play", "search", "for", "on", "in", "and", "please", "app", "the", "my",
            "ओपन", "खोलो", "खोलें", "खोलिए", "खोल", "चालू", "करो", "करें", "कीजिए", "शुरू", "चलाओ", "चलाइए", "चला",
            "पर", "में", "सर्च", "खोजो", "कृपया", "दो", "दीजिए", "ऐप", "एप्प", "को",
            "kholo", "kholiye", "chalu", "karo", "karen", "kijiye", "par", "pe", "me", "ko",
        )
        var working = trimmed
        for (kw in appKeywords) {
            working = working.replace(Regex(Regex.escape(kw), RegexOption.IGNORE_CASE), " ")
        }
        val words = working.trim().split(Regex("\\s+")).filter { word ->
            val w = word.lowercase(Locale.ROOT).trim(',', '.', '!', '?', '।')
            w.isNotBlank() && w !in noiseTokens
        }
        val joined = words.joinToString(" ").trim()
        return joined.takeIf { it.length >= 2 }
    }

    fun isCreatorQuery(rawInput: String): Boolean {
        val normalized = rawInput.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("[.,!?।\"'`~:;]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (normalized.isBlank()) return false

        val hasDevanagariCreatorVerb = normalized.containsAny(
            "कौन बनाया",
            "कौन बनाय",
            "किसने बनाया",
            "किस ने बनाया",
            "किसने बनाय",
            "किसने तैयार किया",
            "किसने निर्मित किया",
            "किसने डेवलप किया",
            "किसने विकसित किया",
            "निर्माता कौन",
            "क्रिएटर कौन",
            "डेवलपर कौन",
        )
        val hasHinglishCreatorVerb = normalized.containsAny(
            "kisne banaya",
            "kisne bnaya",
            "kis ne banaya",
            "kaun banaya",
            "kon banaya",
            "kisne develop kiya",
            "kisne taiyar kiya",
        )
        val hasSelfReference = normalized.containsAny(
            "तुम्हें", "तुमको", "तुझे", "आपको", "तुम", "तुम्हारा", "तुम्हारे", "तुम्हारी",
            "अरुशी", "आरुषी", "आरसी", "आर्शी", "असिस्टेंट",
            "arushi", "aarsi", "arusi", "you", "your", "assistant",
            "tumhe", "tumko", "tujhe", "tmhe", "aapko", "tumhara", "tumhare", "tumhari",
        )

        if ((hasDevanagariCreatorVerb || hasHinglishCreatorVerb) && hasSelfReference) {
            return true
        }

        val strippedLead = normalized
            .replace(Regex("^(हे |ओके |अरे |hey |ok |okay |hi |hello )+"), "")
            .replace(Regex("^(अरुशी|आरुषी|आरसी|आर्शी|arushi|aarsi|arusi|rc)\\s*"), "")
            .trim()
        if (strippedLead.matches(
                Regex("^(तुम्हें |तुमको |तुझे |आपको )?(कौन बनाया|किसने बनाया|किस ने बनाया|kisne banaya|kisne bnaya|kaun banaya|kon banaya)(\\s+(है|हैं|था|हो|hai|h))?$")
            )
        ) {
            return true
        }

        if (normalized.containsAny(
                "who made you",
                "who created you",
                "who built you",
                "who developed you",
                "who designed you",
                "who invented you",
                "who programmed you",
                "who coded you",
                "who is your creator",
                "who's your creator",
                "whos your creator",
                "who is your maker",
                "who's your maker",
                "whos your maker",
                "who is your developer",
                "who's your developer",
                "who made arushi",
                "who created arushi",
                "who built arushi",
                "who made aarsi",
                "who created aarsi",
            )
        ) {
            return true
        }

        val englishPattern = Regex(
            "\\bwho\\s+(really\\s+|actually\\s+)?(made|created|built|developed|designed|invented|programmed)\\s+(you|arushi|aarsi|arusi|this\\s+assistant)\\b"
        )
        return englishPattern.containsMatchIn(normalized)
    }

    fun buildCreatorReply(rawInput: String, isHindiLocale: Boolean): String {
        val lower = rawInput.trim().lowercase(Locale.ROOT)
        val hasDevanagari = rawInput.any { it in '\u0900'..'\u097F' }
        val isHinglish = lower.containsAny(
            "kisne", "kaun", "kon", "banaya", "bnaya", "tumhe", "tumko", "tujhe", "tumhara", "tumhare",
        )
        return if (hasDevanagari || isHinglish || isHindiLocale) {
            "मुझे बनाया है आशीष पटेल जी ने।"
        } else {
            "I was created by Ashish Patel ji."
        }
    }

    private fun String.containsAny(vararg needles: String): Boolean =
        needles.any { this.contains(it) }

    private fun String.containsWordOrPhrase(phrase: String): Boolean {
        val escaped = Regex.escape(phrase)
        // Use Unicode letter/mark/digit boundaries so Devanagari matras and English words match accurately.
        val regex = Regex("(?<![\\p{L}\\p{M}\\p{N}])$escaped(?![\\p{L}\\p{M}\\p{N}])")
        return regex.containsMatchIn(this)
    }
}
