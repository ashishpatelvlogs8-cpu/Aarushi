package com.example.device

import com.example.data.preferences.AppLanguage
import com.example.data.preferences.VoicePreferences
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

enum class EntertainmentKind {
    SHAYARI,
    STORY,
    JOKE,
}

data class EntertainmentIntent(
    val kind: EntertainmentKind,
    val rawQuery: String,
    val preferHindi: Boolean,
)

object EntertainmentAssistant {

    private val shayariIndex = AtomicInteger(0)
    private val storyIndex = AtomicInteger(0)
    private val jokeIndex = AtomicInteger(0)

    fun detect(rawInput: String, defaultLanguage: AppLanguage): EntertainmentIntent? {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return null
        val lower = trimmed.lowercase(Locale.ROOT)
        val hasDevanagari = trimmed.any { it in '\u0900'..'\u097F' }
        val preferHindi = hasDevanagari ||
            defaultLanguage == AppLanguage.HINDI ||
            lower.containsAny("sunao", "suna", "batao", "achhi", "acchi", "majedar", "mazedar", "chutkula", "kahani", "shayari")

        val isShayari = lower.containsAny(
            "shayari", "shayri", "shairi", "shayar", "sher ", " sher", "ghazal", "gazal",
            "शायरी", "शायरि", "शेर ", " शेर", "ग़ज़ल", "गजल", "कविता",
        ) || (lower.containsAny("poetry", "poem") && lower.containsAny("sunao", "tell", "recite", "write", "सुना"))

        if (isShayari) {
            return EntertainmentIntent(
                kind = EntertainmentKind.SHAYARI,
                rawQuery = trimmed,
                preferHindi = preferHindi,
            )
        }

        val isJoke = lower.containsAny(
            "joke", "jokes", "chutkula", "chutkule", "funny story", "make me laugh",
            "जोक", "जोक्स", "चुटकुला", "चुटकुले", "हंसाओ", "हँसाओ", "मज़ाक", "मजाक", "कॉमेडी",
        )
        if (isJoke) {
            return EntertainmentIntent(
                kind = EntertainmentKind.JOKE,
                rawQuery = trimmed,
                preferHindi = preferHindi,
            )
        }

        val isStory = lower.containsAny(
            "kahani", "kahaani", "katha", "story", "stories", "bedtime story", "moral story",
            "कहानी", "कहानियाँ", "कथा", "किस्सा", "किस्से",
        )
        if (isStory) {
            return EntertainmentIntent(
                kind = EntertainmentKind.STORY,
                rawQuery = trimmed,
                preferHindi = preferHindi,
            )
        }

        return null
    }

    fun isModeEnabled(kind: EntertainmentKind, prefs: VoicePreferences): Boolean {
        return when (kind) {
            EntertainmentKind.SHAYARI -> prefs.shayariModeEnabled
            EntertainmentKind.STORY -> prefs.storyModeEnabled
            EntertainmentKind.JOKE -> prefs.jokeModeEnabled
        }
    }

    fun disabledModeReply(kind: EntertainmentKind, language: AppLanguage): String {
        val isHindi = language == AppLanguage.HINDI
        return when (kind) {
            EntertainmentKind.SHAYARI -> if (isHindi) {
                "शायरी मोड अभी बंद है। आप इसे सेटिंग्स में जाकर चालू कर सकते हैं।"
            } else {
                "Shayari Mode is currently turned off. You can enable it in Voice Settings."
            }
            EntertainmentKind.STORY -> if (isHindi) {
                "कहानी मोड अभी बंद है। आप इसे सेटिंग्स में जाकर चालू कर सकते हैं।"
            } else {
                "Story Mode is currently turned off. You can enable it in Voice Settings."
            }
            EntertainmentKind.JOKE -> if (isHindi) {
                "जोक मोड अभी बंद है। आप इसे सेटिंग्स में जाकर चालू कर सकते हैं।"
            } else {
                "Joke Mode is currently turned off. You can enable it in Voice Settings."
            }
        }
    }

    fun buildCreativePrompt(intent: EntertainmentIntent): String {
        return when (intent.kind) {
            EntertainmentKind.SHAYARI -> if (intent.preferHindi) {
                "यूज़र का अनुरोध: \"${intent.rawQuery}\"\nकृपया इस अनुरोध के अनुसार एक बेहद खूबसूरत, दिल छू लेने वाली और साफ-सुथरी हिन्दी शायरी सुनाएं (4 से 6 पंक्तियाँ), ताकि सुनने में बहुत अच्छी लगे। बिना किसी markdown चिन्ह के सीधे बोलने योग्य रूप में लिखें।"
            } else {
                "User request: \"${intent.rawQuery}\"\nShare one soulful, expressive, clean poetic couplet or short Shayari (4 to 6 lines) in natural spoken style without markdown symbols."
            }
            EntertainmentKind.STORY -> if (intent.preferHindi) {
                "यूज़र का अनुरोध: \"${intent.rawQuery}\"\nकृपया एक रोचक, सकारात्मक और शिक्षाप्रद छोटी कहानी (लगभग 6 से 9 छोटे वाक्य) सहज बोलचाल की हिन्दी में सुनाएं, जिसे टेक्स्ट-टू-स्पीच से सुनना आनंददायक हो। बिना markdown चिन्ह के लिखें।"
            } else {
                "User request: \"${intent.rawQuery}\"\nTell an engaging, warm short story with a clear takeaway (about 6 to 8 concise spoken sentences) without markdown symbols."
            }
            EntertainmentKind.JOKE -> if (intent.preferHindi) {
                "यूज़र का अनुरोध: \"${intent.rawQuery}\"\nकृपया एक साफ-सुथरा, मज़ेदार और हल्का-फुल्का हिन्दी चुटकुला सुनाएं जो तुरंत चेहरे पर मुस्कान ला दे। बिना markdown चिन्ह के लिखें।"
            } else {
                "User request: \"${intent.rawQuery}\"\nTell one clean, witty, family-friendly joke in natural spoken style without markdown symbols."
            }
        }
    }

    fun actionTagFor(kind: EntertainmentKind): String = when (kind) {
        EntertainmentKind.SHAYARI -> "SHAYARI"
        EntertainmentKind.STORY -> "STORY"
        EntertainmentKind.JOKE -> "JOKE"
    }

    fun pickCuratedReply(intent: EntertainmentIntent): String {
        return when (intent.kind) {
            EntertainmentKind.SHAYARI -> {
                val list = if (intent.preferHindi) HINDI_SHAYARIS else ENGLISH_SHAYARIS
                val idx = (shayariIndex.getAndIncrement() and Int.MAX_VALUE) % list.size
                list[idx]
            }
            EntertainmentKind.STORY -> {
                val list = if (intent.preferHindi) HINDI_STORIES else ENGLISH_STORIES
                val idx = (storyIndex.getAndIncrement() and Int.MAX_VALUE) % list.size
                list[idx]
            }
            EntertainmentKind.JOKE -> {
                val list = if (intent.preferHindi) HINDI_JOKES else ENGLISH_JOKES
                val idx = (jokeIndex.getAndIncrement() and Int.MAX_VALUE) % list.size
                list[idx]
            }
        }
    }

    private fun String.containsAny(vararg needles: String): Boolean =
        needles.any { this.contains(it) }

    private val HINDI_SHAYARIS = listOf(
        "सुनिए एक प्यारी सी शायरी: मंजिलें उन्हीं को मिलती हैं, जिनके सपनों में जान होती है। पंखों से कुछ नहीं होता, हौसलों से उड़ान होती है।",
        "दिल से निकली एक शायरी पेश है: वक़्त बदलता है ज़िंदगी के साथ, ज़िंदगी बदलती है वक़्त के साथ। वक़्त नहीं बदलता अपनों के साथ, बस अपने बदल जाते हैं वक़्त के साथ।",
        "आपके लिए एक खूबसूरत शायरी: चमक सूरज की नहीं मेरे किरदार की है, खबर ये आसमान के अख़बार की है। मैं चलूँ तो मेरे संग कारवाँ चले, बात ग़ुरूर की नहीं ऐतबार की है।",
        "मुस्कुराहट पर एक शायरी सुनिए: हर ख़ुशी को ख़ुशी मत समझो, हर ग़म को ग़म मत समझो। इस दुनिया में जीना है तो, खुद को किसी से कम मत समझो।",
        "दोस्ती पर एक शायरी: दोस्ती कोई खोज नहीं होती, हर किसी से ये रोज़ नहीं होती। अपनी ज़िंदगी में हमारी मौजूदगी को बेवजह मत समझना, क्योंकि पलकें आँखों पर कभी बोझ नहीं होतीं।",
    )

    private val ENGLISH_SHAYARIS = listOf(
        "Here is a heartfelt poetic verse for you: Stars only shine when the night grows deep, and dreams stay alive when promises keep. Keep walking forward with courage and grace, every new dawn finds its own bright space.",
        "Listen to this verse: Words may fade like footprints in sand, yet kindness stays warm when we lend a hand. No storm lasts forever beneath the sky, those who keep trying learn how to fly.",
        "Here is an inspiring verse: A quiet heart holds the brightest flame, patience and effort carve out your name. Even small steps across stone and tide, carry you closer to the other side.",
    )

    private val HINDI_STORIES = listOf(
        "सुनिए एक छोटी सी प्रेरणादायक कहानी। एक बार एक गाँव में दो घड़े थे, एक बिल्कुल सही और दूसरे में हल्की सी दरार थी। रोज़ नदी से पानी लाते समय दरार वाला घड़ा आधा पानी रास्ते में गिरा देता और खुद को बेकार समझकर उदास रहता। एक दिन उसने मालिक से माफ़ी मांगी। मालिक मुस्कुराया और बोला, ज़रा रास्ते के किनारे देखो। उस घड़े ने देखा कि उसकी तरफ़ के पूरे रास्ते पर रंग-बिरंगे सुंदर फूल खिले थे। मालिक ने कहा, मैंने तुम्हारी कमी को जाना और रास्ते में फूलों के बीज बो दिए थे, जिन्हें तुम रोज़ सींचते रहे। इस कहानी से सीख मिलती है कि हमारी कमियाँ भी सही दिशा में किसी के जीवन को सुंदर बना सकती हैं।",
        "अकबर और बीरबल की एक रोचक कहानी सुनिए। एक दिन बादशाह अकबर ने दरबार में कागज़ पर एक लंबी लकीर खींची और कहा, बिना इसे छुए या मिटाए इस लकीर को छोटा करके दिखाओ। सारे दरबारी सोच में पड़ गए। तब बीरबल आगे आए और उन्होंने उस लकीर के ठीक पास उससे भी एक बड़ी लकीर खींच दी। पहली लकीर बिना छुए ही छोटी हो गई। सीख यह है कि दूसरों को नीचे खींचे बिना भी, अपनी मेहनत से बड़ी लकीर खींचकर आगे बढ़ा जा सकता है।",
        "एक सुंदर कहानी सुनिए। एक किसान का गधा गहरे सूखे कुएँ में गिर गया। निकालना मुश्किल देख किसान ने मिट्टी डालकर उसे बंद करने का सोचा। जब ऊपर से मिट्टी गिरी तो गधे ने हार नहीं मानी। वह हर बार पीठ से मिट्टी झटककर नीचे गिराता और उस पर चढ़ता गया। धीरे-धीरे मिट्टी ऊपर आती गई और आखिरकार गधा कुएँ से बाहर निकल आया। सीख यह है कि मुसीबतों को झाड़कर उन पर कदम रखते हुए ऊपर उठना ही सफलता की राह है।",
    )

    private val ENGLISH_STORIES = listOf(
        "Here is a short inspiring story. A young potter once carried two water pots from the river every morning. One pot was flawless, while the other had a tiny crack and arrived half empty. Feeling ashamed, the cracked pot apologized to the potter. The potter smiled and pointed to the path. Beautiful wildflowers bloomed all along the cracked pot's side of the trail. I planted flower seeds there, said the potter, and you watered them every single day. Even our imperfections can bloom into something wonderful.",
        "Here is a story of wisdom. Emperor Akbar drew a line on the royal floor and asked his court to make it shorter without touching or erasing it. Every minister was puzzled until Birbal stepped forward and simply drew a much longer line right next to it. Immediately, the first line looked shorter. The lesson is simple: you never need to pull others down to rise higher.",
    )

    private val HINDI_JOKES = listOf(
        "सुनिए एक मज़ेदार चुटकुला। टीचर ने पप्पू से पूछा, बताओ दुनिया का सबसे तेज़ जानवर कौन है? पप्पू बोला, सर हमारे घर की मम्मी। टीचर ने हैरान होकर पूछा, वो कैसे? पप्पू बोला, कल पापा ने कहा कि जरा दो मिनट शांत बैठो, मम्मी तुरंत शॉपिंग के लिए तैयार होकर बाहर खड़ी हो गईं!",
        "एक हल्का-फुल्का जोक सुनिए। डॉक्टर ने मरीज़ से कहा, आपको आराम की ज़रूरत है, मैं नींद की गोलियां दे रहा हूँ। मरीज़ बोला, डॉक्टर साहब ये मुझे कब खानी हैं? डॉक्टर ने कहा, आपको नहीं, ये आपकी पत्नी को खानी हैं ताकि आप चैन से सो सकें!",
        "सुनिए एक मज़ेदार जोक। चिंटू इंटरव्यू देने गया। बॉस ने पूछा, तुम्हारी सबसे बड़ी कमज़ोरी क्या है? चिंटू बोला, सर मैं बहुत ईमानदार हूँ। बॉस बोला, ये तो अच्छी बात है, कमज़ोरी कैसे हुई? चिंटू बोला, सर मुझे आपकी कंपनी का नाम भी याद नहीं है!",
        "एक और मज़ेदार चुटकुला। दोस्त ने पूछा, भाई तेरा मोबाइल इतना स्लो क्यों चलता है? दूसरा दोस्त बोला, अरे इसमें इतनी पुरानी यादें भरी हैं कि इसे भी सोचने में वक़्त लग जाता है!",
    )

    private val ENGLISH_JOKES = listOf(
        "Here is a fun joke for you. Why did the smartphone go to school? Because it wanted to improve its reception and become a little smarter!",
        "Here is a quick joke. A teacher asked a student, why are you doing your math homework on the floor? The student replied, because you told us not to use tables!",
        "Listen to this one. Why don't scientists trust atoms? Because they make up everything!",
    )
}
