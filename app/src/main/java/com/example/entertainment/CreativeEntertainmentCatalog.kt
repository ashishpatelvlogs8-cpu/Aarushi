package com.example.entertainment

import com.example.data.preferences.AppLanguage
import com.example.device.EntertainmentKind

enum class CreativeCategory(
    val id: String,
    val kind: EntertainmentKind,
    val labelEn: String,
    val labelHi: String,
    val promptCueEn: String,
    val promptCueHi: String,
) {
    // Shayari Categories
    SHAYARI_LOVE(
        id = "shayari_love",
        kind = EntertainmentKind.SHAYARI,
        labelEn = "Love & Heart",
        labelHi = "मोहब्बत",
        promptCueEn = "warm, tender, poetic love and affection",
        promptCueHi = "प्यार, मोहब्बत और दिल से जुड़े जज़्बात",
    ),
    SHAYARI_FRIENDSHIP(
        id = "shayari_friendship",
        kind = EntertainmentKind.SHAYARI,
        labelEn = "Friendship",
        labelHi = "दोस्ती",
        promptCueEn = "loyal friendship and cherished companionship",
        promptCueHi = "सच्ची दोस्ती और यारी",
    ),
    SHAYARI_MOTIVATIONAL(
        id = "shayari_motivational",
        kind = EntertainmentKind.SHAYARI,
        labelEn = "Motivation",
        labelHi = "हौसला व प्रेरणा",
        promptCueEn = "courage, ambition, resilience, and rising after setbacks",
        promptCueHi = "हौसला, मेहनत, उम्मीद और कामयाबी",
    ),
    SHAYARI_SAD(
        id = "shayari_sad",
        kind = EntertainmentKind.SHAYARI,
        labelEn = "Emotional",
        labelHi = "दर्द व एहसास",
        promptCueEn = "quiet longing, bittersweet memories, and deep emotion",
        promptCueHi = "ख़ामोशी, यादें और गहरे एहसास",
    ),
    SHAYARI_ATTITUDE(
        id = "shayari_attitude",
        kind = EntertainmentKind.SHAYARI,
        labelEn = "Confidence",
        labelHi = "अंदाज़ व स्वाभिमान",
        promptCueEn = "dignified self-respect, calm confidence, and bold character",
        promptCueHi = "आत्मसम्मान, किरदार और शांत अंदाज़",
    ),

    // Story Categories
    STORY_MORAL(
        id = "story_moral",
        kind = EntertainmentKind.STORY,
        labelEn = "Moral & Wisdom",
        labelHi = "नैतिक व सीख",
        promptCueEn = "wisdom, empathy, and a memorable life lesson",
        promptCueHi = "बुद्धिमत्ता और गहरी जीवन सीख",
    ),
    STORY_INSPIRATIONAL(
        id = "story_inspirational",
        kind = EntertainmentKind.STORY,
        labelEn = "Inspirational",
        labelHi = "प्रेरणादायक",
        promptCueEn = "perseverance, overcoming doubt, and hopeful triumph",
        promptCueHi = "संघर्ष से सफलता और आत्मविश्वास",
    ),
    STORY_BEDTIME(
        id = "story_bedtime",
        kind = EntertainmentKind.STORY,
        labelEn = "Calm & Bedtime",
        labelHi = "शांत व सुकून",
        promptCueEn = "peaceful, soothing imagery for calm evening relaxation",
        promptCueHi = "सुकून भरी, मीठी और शांत शाम की कहानी",
    ),
    STORY_ADVENTURE(
        id = "story_adventure",
        kind = EntertainmentKind.STORY,
        labelEn = "Adventure",
        labelHi = "रोमांच",
        promptCueEn = "curiosity, travel, clever discovery, and wonder",
        promptCueHi = "खोज, साहस और रोमांचक सफ़र",
    ),
    STORY_FABLES(
        id = "story_fables",
        kind = EntertainmentKind.STORY,
        labelEn = "Classic Fables",
        labelHi = "बाल व पंचतंत्र",
        promptCueEn = "classic animal fable style filled with wit and kindness",
        promptCueHi = "पंचतंत्र जैसी रोचक और समझदारी भरी कथा",
    ),

    // Joke Categories
    JOKE_SCHOOL(
        id = "joke_school",
        kind = EntertainmentKind.JOKE,
        labelEn = "School & Student",
        labelHi = "स्कूल व छात्र",
        promptCueEn = "witty classroom banter between teacher and student",
        promptCueHi = "टीचर और छात्र की मज़ेदार नोकझोंक",
    ),
    JOKE_TECH(
        id = "joke_tech",
        kind = EntertainmentKind.JOKE,
        labelEn = "Tech & Office",
        labelHi = "टेक व ऑफिस",
        promptCueEn = "smartphones, coding, Wi-Fi, and lighthearted office humor",
        promptCueHi = "मोबाइल, इंटरनेट और ऑफिस की मज़ेदार बातें",
    ),
    JOKE_FAMILY(
        id = "joke_family",
        kind = EntertainmentKind.JOKE,
        labelEn = "Family & Friends",
        labelHi = "परिवार व दोस्त",
        promptCueEn = "warm everyday humor with friends and family",
        promptCueHi = "दोस्तों और परिवार के बीच हल्का-फुल्का हास्य",
    ),
    JOKE_DOCTOR(
        id = "joke_doctor",
        kind = EntertainmentKind.JOKE,
        labelEn = "Doctor & Clinic",
        labelHi = "डॉक्टर व मरीज़",
        promptCueEn = "clean doctor-and-patient punchline humor",
        promptCueHi = "डॉक्टर और मरीज़ के बीच साफ-सुथरा हास्य",
    ),
    JOKE_WORDPLAY(
        id = "joke_wordplay",
        kind = EntertainmentKind.JOKE,
        labelEn = "Quick One-Liners",
        labelHi = "वन-लाइनर",
        promptCueEn = "clever one-liner pun or quick riddle joke",
        promptCueHi = "तेज़ और स्मार्ट वन-लाइनर चुटकुला",
    );

    fun labelFor(language: AppLanguage): String =
        if (language == AppLanguage.HINDI) labelHi else labelEn
}

data class CreativeEntry(
    val id: String,
    val kind: EntertainmentKind,
    val category: CreativeCategory,
    val language: AppLanguage,
    val title: String,
    val content: String,
    val isAiGenerated: Boolean = false,
)

object CreativeEntertainmentCatalog {

    fun categoriesFor(kind: EntertainmentKind): List<CreativeCategory> =
        CreativeCategory.entries.filter { it.kind == kind }

    fun defaultCategoryFor(kind: EntertainmentKind): CreativeCategory =
        categoriesFor(kind).first()

    fun entriesFor(
        kind: EntertainmentKind,
        category: CreativeCategory,
        language: AppLanguage,
    ): List<CreativeEntry> =
        PRELOADED_ENTRIES.filter {
            it.kind == kind && it.category == category && it.language == language
        }

    fun allEntriesFor(
        kind: EntertainmentKind,
        language: AppLanguage,
    ): List<CreativeEntry> =
        PRELOADED_ENTRIES.filter {
            it.kind == kind && it.language == language
        }

    fun pickNextEntry(
        kind: EntertainmentKind,
        category: CreativeCategory,
        language: AppLanguage,
        currentEntryId: String?,
    ): CreativeEntry? {
        val list = entriesFor(kind, category, language)
            .ifEmpty { allEntriesFor(kind, language) }
        if (list.isEmpty()) return null
        val currentIdx = list.indexOfFirst { it.id == currentEntryId }
        val nextIdx = if (currentIdx < 0) 0 else (currentIdx + 1) % list.size
        return list[nextIdx]
    }

    fun buildGenerationPrompt(
        kind: EntertainmentKind,
        category: CreativeCategory,
        language: AppLanguage,
        customTopic: String,
    ): String {
        val cleanTopic = customTopic.trim()
        val isHindi = language == AppLanguage.HINDI
        val categoryCue = if (isHindi) category.promptCueHi else category.promptCueEn
        val topicClause = if (cleanTopic.isNotEmpty()) {
            if (isHindi) " ख़ास विषय: \"$cleanTopic\"।" else " Specific topic focus: \"$cleanTopic\"."
        } else {
            ""
        }

        return when (kind) {
            EntertainmentKind.SHAYARI -> if (isHindi) {
                "श्रेणी: ${category.labelHi} ($categoryCue)।$topicClause कृपया एक बिल्कुल नई, भावपूर्ण, साफ-सुथरी हिन्दी शायरी लिखें (4 से 6 लयबद्ध पंक्तियाँ)। पहली पंक्ति में छोटा शीर्षक न लिखें और न ही **, *, ## या बुलेट चिन्ह उपयोग करें—सीधे बोलने और पढ़ने योग्य शुद्ध शायरी दें।"
            } else {
                "Category: ${category.labelEn} ($categoryCue).$topicClause Compose one original, soulful, rhythmic English Shayari or poetic quatrain (4 to 6 clean lines) suitable for reading and speaking aloud. Do not use markdown symbols like **, *, or ##."
            }

            EntertainmentKind.STORY -> if (isHindi) {
                "श्रेणी: ${category.labelHi} ($categoryCue)।$topicClause कृपया एक रोचक, सकारात्मक और सुंदर छोटी कहानी (लगभग 7 से 10 सरल वाक्य) सहज हिन्दी में लिखें जिसके अंत में एक प्यारी सीख हो। बिना किसी markdown चिन्ह के सीधे लिखें।"
            } else {
                "Category: ${category.labelEn} ($categoryCue).$topicClause Write an engaging, warm short story (about 7 to 10 clear sentences) in natural spoken English ending with a memorable takeaway. Do not use markdown symbols."
            }

            EntertainmentKind.JOKE -> if (isHindi) {
                "श्रेणी: ${category.labelHi} ($categoryCue)।$topicClause कृपया एक साफ-सुथरा, परिवार के साथ सुनाने योग्य, बहुत मज़ेदार हिन्दी चुटकुला लिखें जिसकी पंचलाइन तुरंत हँसा दे। बिना किसी markdown चिन्ह के लिखें।"
            } else {
                "Category: ${category.labelEn} ($categoryCue).$topicClause Write one original, clean, witty, family-friendly joke with a sharp punchline in natural spoken English. Do not use markdown symbols."
            }
        }
    }

    private val PRELOADED_ENTRIES: List<CreativeEntry> = listOf(
        // ==================== SHAYARI — HINDI ====================
        CreativeEntry(
            id = "sh_hi_love_1",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_LOVE,
            language = AppLanguage.HINDI,
            title = "चुपचाप एहसास",
            content = "तुम्हारी मुस्कान से ही मेरी सुबह रोशन होती है,\nवरना इस भागती दुनिया में कहाँ इतनी सुकून की बात होती है।\nलफ़्ज़ कम पड़ जाएं तो भी दिल समझ लेता है सब कुछ,\nसच्ची मोहब्बत हमेशा ख़ामोश नज़रों से ही बयां होती है।",
        ),
        CreativeEntry(
            id = "sh_hi_love_2",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_LOVE,
            language = AppLanguage.HINDI,
            title = "चाँद और साथ",
            content = "चाँद से भी प्यारा लगता है तेरा नाम मुझे,\nतेरी एक झलक में मिल जाता है सारा आराम मुझे।\nरास्ते चाहे कितने भी मुश्किल क्यों न हों ज़िंदगी के,\nतेरा हाथ थाम कर आसान लगता है हर मुक़ाम मुझे।",
        ),
        CreativeEntry(
            id = "sh_hi_love_3",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_LOVE,
            language = AppLanguage.HINDI,
            title = "धड़कनों की ज़ुबान",
            content = "तेरी यादों का मौसम हर पल बहार लाता है,\nदिल का हर कोना तेरे नाम से जगमगाता है।\nकोई पूछे कि क्या है सुकून की असली परिभाषा,\nतो होठों पर बस तेरा ही नाम मुस्कुराता है।",
        ),
        CreativeEntry(
            id = "sh_hi_friend_1",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_FRIENDSHIP,
            language = AppLanguage.HINDI,
            title = "सच्ची यारी",
            content = "दोस्ती कोई खोज नहीं होती, हर किसी से ये रोज़ नहीं होती।\nअपनी ज़िंदगी में हमारी मौजूदगी को बेवजह मत समझना,\nक्योंकि पलकें कभी आँखों पर बोझ नहीं होतीं।",
        ),
        CreativeEntry(
            id = "sh_hi_friend_2",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_FRIENDSHIP,
            language = AppLanguage.HINDI,
            title = "हर मोड़ पर साथ",
            content = "वक़्त की धूप में साया बनकर रहते हैं सच्चे दोस्त,\nहर ग़म को हँसी में बदल देते हैं सच्चे दोस्त।\nदुनिया चाहे लाख बदल जाए अपनी रफ़्तार से,\nमगर दिल के सबसे क़रीब हमेशा रहते हैं सच्चे दोस्त।",
        ),
        CreativeEntry(
            id = "sh_hi_mot_1",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_MOTIVATIONAL,
            language = AppLanguage.HINDI,
            title = "हौसलों की उड़ान",
            content = "मंज़िलें उन्हीं को मिलती हैं जिनके सपनों में जान होती है,\nसिर्फ़ पंखों से कुछ नहीं होता, हौसलों से ही उड़ान होती है।\nरुकना मत कभी छोटी-मोटी ठोकरों से घबराकर,\nमेहनत करने वालों के नाम ही एक दिन पहचान होती है।",
        ),
        CreativeEntry(
            id = "sh_hi_mot_2",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_MOTIVATIONAL,
            language = AppLanguage.HINDI,
            title = "नया सवेरा",
            content = "जितना बड़ा संघर्ष होगा, जीत उतनी ही शानदार होगी,\nधैर्य और मेहनत की हर कोशिश एक दिन असरदार होगी।\nअँधेरी रातों से डरकर जो दीपक जलाना नहीं छोड़ते,\nसुबह की पहली किरण उन्हीं के नाम बेक़रार होगी।",
        ),
        CreativeEntry(
            id = "sh_hi_sad_1",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_SAD,
            language = AppLanguage.HINDI,
            title = "बदलता वक़्त",
            content = "वक़्त बदलता है ज़िंदगी के साथ,\nज़िंदगी बदलती है वक़्त के साथ।\nवक़्त नहीं बदलता अपनों के साथ,\nबस अपने ही बदल जाते हैं वक़्त के साथ।",
        ),
        CreativeEntry(
            id = "sh_hi_sad_2",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_SAD,
            language = AppLanguage.HINDI,
            title = "अनकही ख़ामोशी",
            content = "कुछ बातें बिना कहे ही दिल पर निशान छोड़ जाती हैं,\nकुछ यादें मुस्कुराते हुए भी आँखें नम कर जाती हैं।\nसमेटे फिरते हैं हम हर एहसास को मुस्कुराहट के पीछे,\nक्योंकि ख़ामोशियाँ भी अक्सर पूरी दास्ताँ सुना जाती हैं।",
        ),
        CreativeEntry(
            id = "sh_hi_att_1",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_ATTITUDE,
            language = AppLanguage.HINDI,
            title = "किरदार की चमक",
            content = "चमक सूरज की नहीं मेरे किरदार की है,\nख़बर ये आसमान के हर अख़बार की है।\nमैं चलूँ तो मेरे संग कारवाँ अपने-आप चले,\nबात ग़ुरूर की नहीं, सब के ऐतबार की है।",
        ),
        CreativeEntry(
            id = "sh_hi_att_2",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_ATTITUDE,
            language = AppLanguage.HINDI,
            title = "शांत स्वाभिमान",
            content = "हम शोर मचाकर अपनी पहचान नहीं बनाते,\nहमारा काम खुद ही हमारी कहानी सुना देता है।\nझुकते वहीं हैं जहाँ रिश्तों में सम्मान दिखे,\nवरना स्वाभिमान हर कदम पर नया रास्ता बना देता है।",
        ),

        // ==================== SHAYARI — ENGLISH ====================
        CreativeEntry(
            id = "sh_en_love_1",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_LOVE,
            language = AppLanguage.ENGLISH,
            title = "Quiet Harbor",
            content = "In the rush of noisy days and endless skies,\nPeace arrives whenever I meet your gentle eyes.\nNo grand poetry can hold what my heart feels true,\nEvery quiet tomorrow begins and shines with you.",
        ),
        CreativeEntry(
            id = "sh_en_love_2",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_LOVE,
            language = AppLanguage.ENGLISH,
            title = "Moonlit Promise",
            content = "Even when distance stretches across miles apart,\nYour name stays softly anchored inside my heart.\nLike lanterns glowing through an autumn night,\nYour warmth turns every shadow into light.",
        ),
        CreativeEntry(
            id = "sh_en_friend_1",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_FRIENDSHIP,
            language = AppLanguage.ENGLISH,
            title = "True Companions",
            content = "Words may fade like footprints upon the sand,\nYet true friendship stays strong when we lend a hand.\nThrough quiet winters and bright summer sun,\nTwo loyal hearts make every journey one.",
        ),
        CreativeEntry(
            id = "sh_en_friend_2",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_FRIENDSHIP,
            language = AppLanguage.ENGLISH,
            title = "Shared Laughter",
            content = "A real friend hears the silence behind your smile,\nAnd walks beside you down the longest mile.\nNo season of life can ever dim that grace,\nWhere shared laughter becomes your safest place.",
        ),
        CreativeEntry(
            id = "sh_en_mot_1",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_MOTIVATIONAL,
            language = AppLanguage.ENGLISH,
            title = "Stars in the Dark",
            content = "Stars only shine when the night grows deep,\nAnd dreams stay alive when promises keep.\nWalk forward with courage and steady grace,\nEvery persistent dawn finds its brightest space.",
        ),
        CreativeEntry(
            id = "sh_en_mot_2",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_MOTIVATIONAL,
            language = AppLanguage.ENGLISH,
            title = "Flame of Patience",
            content = "A quiet heart holds the brightest flame,\nPatience and effort carve out your name.\nEven small steps across stone and tide,\nCarry you safely to the other side.",
        ),
        CreativeEntry(
            id = "sh_en_sad_1",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_SAD,
            language = AppLanguage.ENGLISH,
            title = "Silent Echoes",
            content = "Some memories linger like rain on window glass,\nSoftly reminding us of moments that pass.\nEven behind a calm and cheerful face,\nThe heart keeps rooms time cannot erase.",
        ),
        CreativeEntry(
            id = "sh_en_sad_2",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_SAD,
            language = AppLanguage.ENGLISH,
            title = "Quiet Dusk",
            content = "Seasons turn fast while old photographs stay,\nHolding the laughter of yesterday.\nThough twilight whispers what we lost to time,\nHealing blooms slowly in gentle rhyme.",
        ),
        CreativeEntry(
            id = "sh_en_att_1",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_ATTITUDE,
            language = AppLanguage.ENGLISH,
            title = "Calm Strength",
            content = "I never race with noise to prove my worth,\nActions speak louder across this earth.\nWith steady focus and dignity intact,\nConfidence shines brightest in every single act.",
        ),
        CreativeEntry(
            id = "sh_en_att_2",
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_ATTITUDE,
            language = AppLanguage.ENGLISH,
            title = "Own Path",
            content = "Waves try to shake a mountain standing tall,\nYet steady stone answers none of them at all.\nBuild your own crown through discipline and grace,\nAnd let your silence command every space.",
        ),

        // ==================== STORIES — HINDI ====================
        CreativeEntry(
            id = "st_hi_moral_1",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_MORAL,
            language = AppLanguage.HINDI,
            title = "दो घड़े और फूलों का रास्ता",
            content = "एक गाँव में एक किसान के पास दो घड़े थे। एक घड़ा बिल्कुल सही था, जबकि दूसरे में एक छोटी दरार थी। रोज़ नदी से घर लौटते समय दरार वाला घड़ा आधा पानी रास्ते में गिरा देता और खुद को बेकार समझकर बहुत उदास रहता। एक दिन उसने मालिक से माफ़ी मांगी। किसान मुस्कुराया और बोला, ज़रा अपने साइड के रास्ते को देखो। दरार वाले घड़े ने देखा कि पूरे रास्ते के किनारे रंग-बिरंगे सुंदर फूल खिले थे। किसान ने कहा, मैंने तुम्हारी कमी को जानकर वहां फूलों के बीज बो दिए थे और तुमने रोज़ उन्हें सींचा। सीख: हमारी कमियाँ भी सही दिशा में किसी के जीवन को सुंदर बना सकती हैं।",
        ),
        CreativeEntry(
            id = "st_hi_moral_2",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_MORAL,
            language = AppLanguage.HINDI,
            title = "बीरबल की लंबी लकीर",
            content = "एक दिन बादशाह अकबर ने दरबार में ज़मीन पर एक लंबी लकीर खींची और कहा, बिना इसे छुए या मिटाए इसे छोटा करके दिखाओ। सभी दरबारी हैरान होकर एक-दूसरे का मुँह देखने लगे। तब बीरबल आगे आए और उन्होंने उस लकीर के ठीक बगल में उससे भी बड़ी एक लकीर खींच दी। पहली लकीर बिना छुए ही अपने-आप छोटी दिखने लगी। बादशाह मुस्कुरा उठे। सीख: दूसरों को नीचे खींचे बिना भी अपनी मेहनत से बड़ी लकीर खींचकर आगे बढ़ा जा सकता है।",
        ),
        CreativeEntry(
            id = "st_hi_insp_1",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_INSPIRATIONAL,
            language = AppLanguage.HINDI,
            title = "कुएँ से निकला साहस",
            content = "एक किसान का गधा गहरे सूखे कुएँ में गिर गया। उसे बाहर निकालना कठिन देखकर किसान ने सोचा कि कुएँ में मिट्टी डालकर उसे बंद कर दिया जाए। जब ऊपर से मिट्टी गिरी तो पहले तो गधा घबराया, फिर उसने हार नहीं मानी। हर बार जब मिट्टी उसकी पीठ पर गिरती, वह उसे झटककर नीचे गिराता और उस मिट्टी पर चढ़ता जाता। धीरे-धीरे मिट्टी का स्तर ऊपर आता गया और आखिरकार गधा कुएँ से बाहर छलांग लगाकर निकल आया। सीख: मुसीबतों को झाड़कर उन पर कदम रखते हुए ऊपर उठना ही असली जीत है।",
        ),
        CreativeEntry(
            id = "st_hi_insp_2",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_INSPIRATIONAL,
            language = AppLanguage.HINDI,
            title = "बांस का पेड़ और धैर्य",
            content = "एक माली ने दो अलग-अलग बीज बोए—एक फर्न का और दूसरा चीनी बांस का। पहले ही साल फर्न तेजी से हरा-भरा होकर उग आया, लेकिन बांस की ज़मीन पर चार साल तक कुछ भी नहीं दिखा। लोग माली पर हँसते थे, फिर भी वह रोज़ बांस को पानी देता रहा। पाँचवें साल अचानक बांस का पौधा निकला और कुछ ही हफ़्तों में साठ फीट ऊँचा बढ़ गया। दरअसल पिछले चार साल वह ज़मीन के नीचे गहरी जड़ें बना रहा था। सीख: जब परिणाम तुरंत न दिखें, तब भी निरंतर मेहनत आपकी जड़ें मज़बूत कर रही होती है।",
        ),
        CreativeEntry(
            id = "st_hi_bed_1",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_BEDTIME,
            language = AppLanguage.HINDI,
            title = "जुगनुओं का शांत बाग़",
            content = "पहाड़ों की गोद में बसे एक छोटे से गाँव के पास रात को एक शांत बाग़ जगमगाया करता था। दिन भर काम करने के बाद एक छोटा लड़का आर्यन अपनी दादी के साथ उस बाग़ के किनारे बैठता और ठंडी हवा में तारों को गिनता था। हर जुगनू जैसे धीरे से कहता कि दिन की सारी थकान को वहीं छोड़ दो। ठंडी चाँदनी और पत्तों की सरसराहट सुनते-सुनते आर्यन की आँखें सुकून से बंद हो जातीं। जीवन की सबसे बड़ी शांति सादगी, आभार और अपनों के साथ बिताए शांत पलों में छिपी होती है।",
        ),
        CreativeEntry(
            id = "st_hi_bed_2",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_BEDTIME,
            language = AppLanguage.HINDI,
            title = "चाँद की नाव",
            content = "एक शांत झील के किनारे हर रात एक छोटा सा दीपक जलता था, जिसकी रोशनी पानी पर सुनहरी लहरें बनाती थी। उस गाँव की सबसे बुज़ुर्ग दादी बच्चों को बताती थीं कि आसमान का चाँद हर रात आराम से अपने सपनों की नाव लेकर तैरता है और दिन भर के थके लोगों के लिए मीठे सपने छोड़ जाता है। हल्की हवा के साथ जब झील का पानी शांत होता, पूरा गाँव चैन और निश्चिंतता की नींद सो जाता।",
        ),
        CreativeEntry(
            id = "st_hi_adv_1",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_ADVENTURE,
            language = AppLanguage.HINDI,
            title = "पुराने नक़्शे का रहस्य",
            content = "लाइब्रेरी की एक पुरानी किताब साफ़ करते समय मीरा को एक पीला पड़ चुका नक़्शा मिला, जिस पर गाँव की पुरानी झील के पास एक तारे का निशान बना था। वह अपने भाई के साथ सुबह ही झील की ओर निकल पड़ी। रास्ते में उन्होंने एक जर्जर लकड़ी का पुल पार किया और बरगद के खोखले तने में एक पीतल का डिब्बा पाया। डिब्बे में सोना नहीं, बल्कि पचास साल पहले उनके दादाजी के बचपन की डायरी और अनोखे बीजों के पैकेट थे, जिन पर लिखा था, अगली पीढ़ी के लिए एक हरा उपहार। मीरा ने वही बीज झील किनारे बो दिए, जो आज भी हर यात्री को छाया देते हैं।",
        ),
        CreativeEntry(
            id = "st_hi_adv_2",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_ADVENTURE,
            language = AppLanguage.HINDI,
            title = "नीली पहाड़ी का रास्ता",
            content = "कबीर और उसकी छोटी बहन रिया ने छुट्टियों में घर के पीछे की नीली पहाड़ी की चोटी तक जाने का फ़ैसला किया। रास्ते में हल्की धुंध थी, लेकिन उन्होंने लाल पत्थरों के निशान देखकर सही पगडंडी चुनी। दोपहर तक वे एक छोटे से झरने के पास पहुँचे जहाँ पानी शीशे जैसा साफ़ था और चारों ओर रंगीन तितलियाँ उड़ रही थीं। चोटी से उन्होंने अपना पूरा गाँव एक सुंदर चित्र की तरह देखा और समझा कि साहस का हर कदम दुनिया को बड़ा और सुंदर दिखाता है।",
        ),
        CreativeEntry(
            id = "st_hi_fab_1",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_FABLES,
            language = AppLanguage.HINDI,
            title = "चतुर खरगोश और गूँज",
            content = "जंगल के एक घमंडी शेर को सब जानवरों ने मिलकर एक बुद्धिमान खरगोश के पास भेजा। खरगोश ने शेर से कहा कि रास्ते में एक दूसरा शेर खुद को जंगल का राजा बता रहा है। क्रोधित शेर कुएँ के पास गया और नीचे झाँका। पानी में अपनी ही परछाई देखकर वह जोर से दहाड़ा। कुएँ से दुगुनी आवाज़ में गूँज वापस आई, जिसे सुनकर वह घबरा गया और शांत होकर लौट गया। सीख: शारीरिक बल से कहीं बड़ी शक्ति शांत बुद्धि और सूझबूझ में होती है।",
        ),
        CreativeEntry(
            id = "st_hi_fab_2",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_FABLES,
            language = AppLanguage.HINDI,
            title = "प्यासी चिड़िया की सूझबूझ",
            content = "तपती गर्मी में एक छोटी चिड़िया को बगीचे में पानी का एक ऊँचा मटका मिला, जिसमें पानी बहुत नीचे था। उसकी चोंच वहाँ तक नहीं पहुँच रही थी, फिर भी उसने हार नहीं मानी। उसने पास पड़े छोटे-छोटे कंकड़ देखे और एक-एक करके मटके में डालने शुरू किए। थोड़ी ही देर में पानी ऊपर आ गया। चिड़िया ने जी भरकर पानी पिया और खुशी से उड़ गई। सीख: धैर्य और छोटे-छोटे समझदारी भरे कदम बड़ी मुश्किलों को हल कर देते हैं।",
        ),

        // ==================== STORIES — ENGLISH ====================
        CreativeEntry(
            id = "st_en_moral_1",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_MORAL,
            language = AppLanguage.ENGLISH,
            title = "The Cracked Water Pot",
            content = "A young potter carried two water pots from the river every morning. One pot was flawless, while the other had a tiny crack and arrived half empty. Feeling ashamed, the cracked pot apologized for wasting water. The potter smiled and pointed back along the trail. Colorful wildflowers bloomed all along the cracked pot's side of the path. The potter explained that he had planted flower seeds there knowing the pot would water them every single day. Even our quiet imperfections can help beauty bloom for others.",
        ),
        CreativeEntry(
            id = "st_en_moral_2",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_MORAL,
            language = AppLanguage.ENGLISH,
            title = "Birbal's Longer Line",
            content = "Emperor Akbar once drew a bold line on the royal floor and challenged his court to make it shorter without touching or erasing a single part of it. Every minister stared in silence until Birbal calmly stepped forward. He picked up the chalk and drew a much longer line right beside the first one. Instantly, the emperor's line looked shorter by comparison. True growth never requires pulling someone else down; you rise simply by building something greater.",
        ),
        CreativeEntry(
            id = "st_en_insp_1",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_INSPIRATIONAL,
            language = AppLanguage.ENGLISH,
            title = "Roots Beneath the Soil",
            content = "A gardener planted a fern seed and a bamboo seed side by side. Within weeks, the fern sprouted lush green leaves, while the bamboo spot showed nothing for four whole years. Neighbors doubted anything would ever grow, yet the gardener kept watering the bare soil with quiet patience. In the fifth year, a small shoot finally appeared and shot up sixty feet in just six weeks. All those unseen years, it was growing deep roots strong enough to hold its height. Stay consistent even before results become visible.",
        ),
        CreativeEntry(
            id = "st_en_insp_2",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_INSPIRATIONAL,
            language = AppLanguage.ENGLISH,
            title = "The Starfish Thrower",
            content = "At sunrise, a traveler spotted a boy gently tossing stranded starfish back into the ocean along miles of sandy shore. Smiling kindly, the traveler asked how he could possibly make a difference when thousands lay ahead. The boy picked up one more starfish, sent it gliding cleanly into the waves, and answered, it made all the difference to that one. Small acts of care always matter.",
        ),
        CreativeEntry(
            id = "st_en_bed_1",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_BEDTIME,
            language = AppLanguage.ENGLISH,
            title = "The Lantern Keeper's Hill",
            content = "High above a quiet coastal village, an old keeper lit a warm amber lantern each twilight so fishing boats could find their way home. Sitting by the window, he listened to the rhythmic hush of silver waves and the soft chime of distant bells. One by one, the small lamps in the valley flickered out as families drifted off to sleep. Knowing everyone had returned safely to shore, the keeper finally closed his eyes under a blanket of gentle stars.",
        ),
        CreativeEntry(
            id = "st_en_bed_2",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_BEDTIME,
            language = AppLanguage.ENGLISH,
            title = "Cloud Painter's Evening",
            content = "Every sunset, a gentle breeze brushed soft lavender and rose across the quiet sky above a mountain meadow. Pine trees swayed in slow rhythm like guardians humming an ancient lullaby. Beneath the cool silver moon, the valley rested in stillness, saving fresh energy for the bright morning ahead.",
        ),
        CreativeEntry(
            id = "st_en_adv_1",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_ADVENTURE,
            language = AppLanguage.ENGLISH,
            title = "The Brass Compass",
            content = "Inside an attic trunk, Leo discovered a tarnished brass compass whose needle pointed west instead of north. Curious, he followed the strange pull past the pine ridge until he reached an overgrown stone observatory. At the center stood a marble sundial aligned with the morning sun, revealing a hidden drawer filled with hand-drawn star charts from a century ago. Leo spent the whole summer restoring the observatory so his town could watch meteor showers together again. Curiosity always turns ordinary afternoons into unforgettable adventures.",
        ),
        CreativeEntry(
            id = "st_en_adv_2",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_ADVENTURE,
            language = AppLanguage.ENGLISH,
            title = "Island of Echoes",
            content = "Rowing across a glassy morning lake, Maya landed on a tiny cedar island no map had marked. Following a stone staircase, she found a wind-carved arch that sang soft flute notes whenever a breeze passed through. Sketching the arch in her notebook, Maya promised to return with her friends to protect the hidden sanctuary.",
        ),
        CreativeEntry(
            id = "st_en_fab_1",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_FABLES,
            language = AppLanguage.ENGLISH,
            title = "The Clever Sparrow",
            content = "During a dry summer, a little sparrow found a tall pitcher with water sitting way down at the bottom. Unable to reach it with her beak, she refused to give up. Watching nearby pebbles glisten in the sun, she began dropping them into the pitcher one by one. Slowly the water rose higher with each stone until she could finally drink deeply and fly off refreshed. Patience and small smart steps can solve even towering problems.",
        ),
        CreativeEntry(
            id = "st_en_fab_2",
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_FABLES,
            language = AppLanguage.ENGLISH,
            title = "The Turtle and the River Reed",
            content = "A proud oak boasted that it never bent for anyone, while slender river reeds bowed low in every gust. When a fierce monsoon storm swept the valley, the rigid oak snapped while the flexible reeds sprang right back under the clearing sky. Gentle adaptability often outlasts stubborn pride.",
        ),

        // ==================== JOKES — HINDI ====================
        CreativeEntry(
            id = "jk_hi_school_1",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_SCHOOL,
            language = AppLanguage.HINDI,
            title = "क्लास में रफ़्तार",
            content = "टीचर ने पप्पू से पूछा, बताओ दुनिया का सबसे तेज़ प्राणी कौन है? पप्पू बोला, सर हमारे घर की मम्मी! टीचर ने हैरान होकर पूछा, वो कैसे? पप्पू बोला, कल पापा ने कहा कि बस दो मिनट शांत बैठो, मम्मी डेढ़ मिनट में शॉपिंग के लिए तैयार होकर बाहर खड़ी हो गईं!",
        ),
        CreativeEntry(
            id = "jk_hi_school_2",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_SCHOOL,
            language = AppLanguage.HINDI,
            title = "टेबल्स का नियम",
            content = "टीचर ने छात्र से पूछा, तुम मैथ का होमवर्क ज़मीन पर बैठकर क्यों कर रहे हो? छात्र ने मासूमियत से जवाब दिया, सर आपने ही तो कहा था कि आज बिना टेबल्स इस्तेमाल किए सवाल हल करना!",
        ),
        CreativeEntry(
            id = "jk_hi_tech_1",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_TECH,
            language = AppLanguage.HINDI,
            title = "स्लो मोबाइल का राज़",
            content = "दोस्त ने पूछा, भाई तेरा फ़ोन आजकल इतना स्लो क्यों चलता है? दूसरे दोस्त ने गंभीर होकर जवाब दिया, अरे इसमें इतनी पुरानी यादें सेव हैं कि बेचारे को खुद याद करने में वक़्त लग जाता है!",
        ),
        CreativeEntry(
            id = "jk_hi_tech_2",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_TECH,
            language = AppLanguage.HINDI,
            title = "ईमानदार इंटरव्यू",
            content = "इंटरव्यू में बॉस ने चिंटू से पूछा, तुम्हारी सबसे बड़ी कमज़ोरी क्या है? चिंटू बोला, सर मैं बहुत ईमानदार हूँ। बॉस बोला, यह तो अच्छी बात है, कमज़ोरी कैसे हुई? चिंटू बोला, सर सच कहूँ तो मुझे आपकी कंपनी का नाम भी याद नहीं आ रहा!",
        ),
        CreativeEntry(
            id = "jk_hi_fam_1",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_FAMILY,
            language = AppLanguage.HINDI,
            title = "घर का मौसम",
            content = "दोस्त ने पूछा, यार मौसम ऐप के बिना कैसे पता चलता है कि आज घर में तूफ़ान आने वाला है? दूसरा दोस्त बोला, जब शाम को चाय बिना कुछ कहे ही बिल्कुल शांत माहौल में मेज़ पर रख दी जाए!",
        ),
        CreativeEntry(
            id = "jk_hi_fam_2",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_FAMILY,
            language = AppLanguage.HINDI,
            title = "वीकेंड की सफ़ाई",
            content = "मम्मी ने कहा, बेटा आज कमरे से फालतू सामान बाहर निकालो। मैंने मुस्कुराकर सारा सामान बेड के नीचे खिसका दिया और बोला, मम्मी मिशन पूरा हुआ!",
        ),
        CreativeEntry(
            id = "jk_hi_doc_1",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_DOCTOR,
            language = AppLanguage.HINDI,
            title = "चैन की नींद",
            content = "डॉक्टर ने मरीज़ से कहा, आपको पूरे आराम की ज़रूरत है, इसलिए ये नींद की गोलियां दे रहा हूँ। मरीज़ ने पूछा, डॉक्टर साहब इन्हें मुझे कब खाना है? डॉक्टर मुस्कुराकर बोले, आपको नहीं—ये आपकी पत्नी को खानी हैं ताकि आप चैन से सो सकें!",
        ),
        CreativeEntry(
            id = "jk_hi_doc_2",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_DOCTOR,
            language = AppLanguage.HINDI,
            title = "चश्मे का कमाल",
            content = "मरीज़: डॉक्टर साहब, क्या ये चश्मा पहनने के बाद मैं पढ़ पाऊँगा? डॉक्टर: बिल्कुल! मरीज़: बहुत बढ़िया, वरना मुझे तो पहले कभी पढ़ना आता ही नहीं था!",
        ),
        CreativeEntry(
            id = "jk_hi_word_1",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_WORDPLAY,
            language = AppLanguage.HINDI,
            title = "अलार्म का भरोसा",
            content = "सुबह का अलार्म भी कमाल की चीज़ है—बजता तो है हमें जगाने के लिए, मगर हम उसे स्नूज़ करके पाँच मिनट और सोने का असली सुख लेते हैं!",
        ),
        CreativeEntry(
            id = "jk_hi_word_2",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_WORDPLAY,
            language = AppLanguage.HINDI,
            title = "कैलेंडर की उम्र",
            content = "बताइए, कौन-सी चीज़ हर साल नई आती है पर कुछ ही महीनों में उसकी सारी तारीख़ें बीत जाती हैं? जवाब: हमारा दीवार वाला कैलेंडर, जिसे हम फिर भी दिसंबर तक संभाले रखते हैं!",
        ),

        // ==================== JOKES — ENGLISH ====================
        CreativeEntry(
            id = "jk_en_school_1",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_SCHOOL,
            language = AppLanguage.ENGLISH,
            title = "No Tables Allowed",
            content = "A math teacher noticed a student sitting on the floor during homework time and asked why. The student replied, you told the whole class we had to solve today's problems without using tables!",
        ),
        CreativeEntry(
            id = "jk_en_school_2",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_SCHOOL,
            language = AppLanguage.ENGLISH,
            title = "History Was Easy",
            content = "Dad asked his son why his history grade improved so fast. The boy grinned and said, nothing new happened since last week's quiz, so there was way less to memorize!",
        ),
        CreativeEntry(
            id = "jk_en_tech_1",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_TECH,
            language = AppLanguage.ENGLISH,
            title = "Smart Reception",
            content = "Why did the smartphone decide to go back to school? Because it wanted to improve its reception and become a little smarter!",
        ),
        CreativeEntry(
            id = "jk_en_tech_2",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_TECH,
            language = AppLanguage.ENGLISH,
            title = "Dark Mode Logic",
            content = "Why do programmers always prefer dark mode? Because bright light attracts way too many bugs!",
        ),
        CreativeEntry(
            id = "jk_en_fam_1",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_FAMILY,
            language = AppLanguage.ENGLISH,
            title = "Weekend Chores",
            content = "My friend asked what I achieved over the weekend. I proudly answered, I managed to turn a five-minute errand into a four-hour snack break!",
        ),
        CreativeEntry(
            id = "jk_en_fam_2",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_FAMILY,
            language = AppLanguage.ENGLISH,
            title = "Secret Recipe",
            content = "I asked my brother for his secret to cooking dinner so fast. He pointed at the microwave and whispered, teamwork!",
        ),
        CreativeEntry(
            id = "jk_en_doc_1",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_DOCTOR,
            language = AppLanguage.ENGLISH,
            title = "Too Much Screen Time",
            content = "Patient: Doctor, my eyes hurt every time I drink hot coffee. Doctor: Have you tried taking the spoon out of the mug first?",
        ),
        CreativeEntry(
            id = "jk_en_doc_2",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_DOCTOR,
            language = AppLanguage.ENGLISH,
            title = "Instant Cure",
            content = "Patient: Doctor, everyone keeps ignoring me! Doctor: Next please!",
        ),
        CreativeEntry(
            id = "jk_en_word_1",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_WORDPLAY,
            language = AppLanguage.ENGLISH,
            title = "Trust Issues",
            content = "Why don't scientists ever trust atoms? Because they make up literally everything!",
        ),
        CreativeEntry(
            id = "jk_en_word_2",
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_WORDPLAY,
            language = AppLanguage.ENGLISH,
            title = "Calendar Days",
            content = "Why was the calendar always worried? Because its days were clearly numbered!",
        ),
    )
}
