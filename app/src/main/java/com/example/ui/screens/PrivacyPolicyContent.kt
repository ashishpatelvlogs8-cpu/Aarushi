package com.example.ui.screens

import com.example.data.preferences.AppLanguage

data class PrivacyPolicySection(
    val number: Int,
    val title: String,
    val paragraphs: List<String>,
    val bullets: List<String> = emptyList(),
)

data class PrivacyPolicyDocument(
    val headerTitle: String,
    val appSubtitle: String,
    val lastUpdatedLabel: String,
    val sections: List<PrivacyPolicySection>,
    val developerNameLabel: String,
    val developerEmail: String,
    val whatsAppSupportUrl: String,
    val closingMessage: List<String>,
)

object PrivacyPolicyContent {
    const val DEVELOPER_EMAIL = "ashishpatelvnd@gmail.com"
    const val WHATSAPP_SUPPORT_URL = "https://chat.whatsapp.com/FXaxl5Bw0FS7KOUVfAQIdz"
    const val WHATSAPP_COMPLAINT_URL = "https://chat.whatsapp.com/LJR88enyQ6dBi9suf1J8vT?s=cl&p=a&iam=2"

    fun forLanguage(language: AppLanguage): PrivacyPolicyDocument {
        return when (language) {
            AppLanguage.HINDI -> hindiDocument
            AppLanguage.ENGLISH -> englishDocument
        }
    }

    private val hindiDocument = PrivacyPolicyDocument(
        headerTitle = "PRIVACY POLICY",
        appSubtitle = "आरुसी (AARUSHI) – Smart Voice Assistant Application",
        lastUpdatedLabel = "अंतिम अपडेट: 27 दिसंबर 2026",
        sections = listOf(
            PrivacyPolicySection(
                number = 1,
                title = "परिचय (Introduction)",
                paragraphs = listOf(
                    "आरुसी (Aarushi) एक स्मार्ट वॉइस असिस्टेंट एप्लीकेशन है, जिसे उपयोगकर्ताओं की सुविधा के लिए बनाया गया है। इस एप्लीकेशन का उद्देश्य आवाज के माध्यम से मोबाइल फोन के विभिन्न कार्यों को आसान और तेज बनाना है।",
                    "आरुसी ऐप उपयोगकर्ता के वॉइस कमांड के अनुसार मोबाइल में उपलब्ध और अनुमत सुविधाओं को नियंत्रित करने में सहायता करता है।",
                ),
            ),
            PrivacyPolicySection(
                number = 2,
                title = "आरुसी ऐप की मुख्य सुविधाएँ (Main Features)",
                paragraphs = listOf(
                    "आरुसी ऐप में निम्नलिखित सुविधाएँ उपलब्ध हो सकती हैं:",
                ),
                bullets = listOf(
                    "Voice Command: बोलकर मोबाइल को कमांड देना।",
                    "Application Control: बोलने पर YouTube, Instagram, Facebook और अन्य ऐप खोलना।",
                    "Music Control: आवाज से गाना चलाना और बैकग्राउंड म्यूजिक का उपयोग करना।",
                    "Call Control: बोलकर किसी संपर्क को फोन कॉल करना।",
                    "Message Service: SMS और समर्थित मैसेजिंग ऐप के माध्यम से मैसेज भेजने में सहायता।",
                    "WhatsApp Support: WhatsApp खोलना और समर्थित कमांड के माध्यम से मैसेज करने में सहायता।",
                    "Torch Control: बोलकर मोबाइल की टॉर्च चालू और बंद करना।",
                    "Background Service: अनुमति मिलने पर बैकग्राउंड में वॉइस असिस्टेंट सेवा चलाना।",
                    "Help & Support: किसी समस्या के लिए Help Me सेक्शन से सहायता मांगना।",
                ),
            ),
            PrivacyPolicySection(
                number = 3,
                title = "माइक्रोफोन की अनुमति (Microphone Permission)",
                paragraphs = listOf(
                    "आरुसी ऐप वॉइस कमांड सुनने और समझने के लिए माइक्रोफोन की अनुमति मांग सकता है।",
                    "माइक्रोफोन का उपयोग उपयोगकर्ता के निर्देशों को समझने और संबंधित कार्य करने के लिए किया जाता है।",
                ),
            ),
            PrivacyPolicySection(
                number = 4,
                title = "बैकग्राउंड में काम करना (Background Activity)",
                paragraphs = listOf(
                    "आरुसी ऐप उपयोगकर्ता की अनुमति और डिवाइस की सेटिंग के अनुसार बैकग्राउंड में काम कर सकता है।",
                    "इसका उद्देश्य वॉइस असिस्टेंट की सुविधाओं को उपलब्ध कराना है। बैकग्राउंड सेवा के दौरान बैटरी और सिस्टम संसाधनों का उपयोग हो सकता है।",
                ),
            ),
            PrivacyPolicySection(
                number = 5,
                title = "कॉल और मैसेज की अनुमति (Call & Message Permission)",
                paragraphs = listOf(
                    "कॉल और मैसेज से संबंधित सुविधाओं के लिए आवश्यक Android अनुमतियाँ मांगी जा सकती हैं।",
                    "कॉल करने या मैसेज भेजने से पहले उपयोगकर्ता के निर्देश और आवश्यक सिस्टम अनुमति का उपयोग किया जाएगा।",
                    "उपयोगकर्ता अपने मोबाइल की सेटिंग में जाकर इन अनुमतियों को कभी भी बदल सकता है।",
                ),
            ),
            PrivacyPolicySection(
                number = 6,
                title = "WhatsApp, Instagram, Facebook और YouTube",
                paragraphs = listOf(
                    "आरुसी ऐप उपयोगकर्ता के निर्देश पर समर्थित बाहरी एप्लीकेशन खोलने में सहायता करता है।",
                    "इनमें WhatsApp, Instagram, Facebook और YouTube शामिल हो सकते हैं।",
                    "ये सभी बाहरी एप्लीकेशन अपनी अलग-अलग Privacy Policy और Terms & Conditions के अनुसार काम करते हैं। आरुसी ऐप इन कंपनियों का आधिकारिक एप्लीकेशन नहीं है।",
                ),
            ),
            PrivacyPolicySection(
                number = 7,
                title = "कॉन्टैक्ट्स की गोपनीयता (Contacts Privacy)",
                paragraphs = listOf(
                    "यह ऐप आपके कॉन्टैक्ट्स को केवल आपके फोन पर पढ़ता है, ताकि किसी व्यक्ति के नाम को उसके मोबाइल नंबर में बदला जा सके।",
                    "आपकी पूरी कॉन्टैक्ट लिस्ट कभी भी सर्वर पर अपलोड नहीं की जाती।",
                ),
            ),
            PrivacyPolicySection(
                number = 8,
                title = "Full Edition और Play Edition (Editions & Access Key)",
                paragraphs = listOf(
                    "Aarushi के Full Edition में, जब आप अनुमति देते हैं, तब यह आपकी स्क्रीन को पढ़ सकता है और उस पर कार्रवाई कर सकता है। इसके अलावा, खरीदी गई Access Key (एक्सेस कुंजी) को हमारे डेटाबेस से सत्यापित कर सकता है।",
                    "जबकि Play Edition में ये दोनों सुविधाएँ उपलब्ध नहीं हैं।",
                ),
            ),
            PrivacyPolicySection(
                number = 9,
                title = "निःशुल्क अकाउंट और प्रोफ़ाइल जानकारी (Account & Profile)",
                paragraphs = listOf(
                    "अब Aarushi का उपयोग करने के लिए एक निःशुल्क अकाउंट बनाना आवश्यक है (ईमेल या Google अकाउंट के माध्यम से), ताकि आप Voice Rooms का उपयोग कर सकें।",
                    "इस अकाउंट के माध्यम से आपका नाम, यूज़रनेम और प्रोफ़ाइल फोटो हमारे सर्वर पर सुरक्षित रखे जाते हैं।",
                ),
            ),
            PrivacyPolicySection(
                number = 10,
                title = "Voice Rooms और लाइव ऑडियो (No Audio Recording)",
                paragraphs = listOf(
                    "Voice Rooms एक ऐसी सुविधा है, जिसमें आप अपने दोस्तों के साथ लाइव ग्रुप ऑडियो बातचीत कर सकते हैं।",
                    "Voice Rooms में आपकी आवाज़ लाइव रूप से उस रूम में मौजूद लोगों तक पहुँचाई जाती है। हम इस ऑडियो को रिकॉर्ड नहीं करते हैं।",
                ),
            ),
            PrivacyPolicySection(
                number = 11,
                title = "व्यक्तिगत जानकारी की सुरक्षा (Data Security)",
                paragraphs = listOf(
                    "हम उपयोगकर्ताओं की गोपनीयता का सम्मान करते हैं।",
                    "ऐप में उपयोग होने वाली जानकारी को केवल संबंधित सुविधाओं के संचालन के लिए उपयोग किया जाना चाहिए। यदि कोई जानकारी स्टोर या किसी सर्वर पर भेजी जाती है, तो उसका उपयोग और सुरक्षा संबंधित तरीके से किया जाएगा।",
                    "हम बिना अनुमति किसी की निजी जानकारी सार्वजनिक करने का समर्थन नहीं करते।",
                ),
            ),
            PrivacyPolicySection(
                number = 12,
                title = "Help Me और सहायता सेवा (Help & Support)",
                paragraphs = listOf(
                    "यदि उपयोगकर्ता को आरुसी ऐप चलाने में कोई परेशानी होती है, तो वह ऐप के Help Me सेक्शन में जाकर अपनी समस्या लिख सकता है।",
                    "उपयोगकर्ता यहाँ से:",
                ),
                bullets = listOf(
                    "ऐप से संबंधित सवाल पूछ सकता है।",
                    "तकनीकी समस्या की जानकारी दे सकता है।",
                    "WhatsApp सहायता विकल्प का उपयोग कर सकता है।",
                    "ऐप के उपयोग से संबंधित सहायता मांग सकता है।",
                ),
            ),
            PrivacyPolicySection(
                number = 13,
                title = "उपयोगकर्ता के अधिकार (User Rights)",
                paragraphs = listOf(
                    "उपयोगकर्ता को निम्नलिखित अधिकार प्राप्त हैं:",
                ),
                bullets = listOf(
                    "ऐप की अनुमतियों को नियंत्रित करना।",
                    "माइक्रोफोन की अनुमति बंद करना।",
                    "बैकग्राउंड सेवा बंद करना।",
                    "आवश्यकतानुसार ऐप का उपयोग बंद करना।",
                    "अपनी गोपनीयता से संबंधित सवाल पूछना।",
                ),
            ),
            PrivacyPolicySection(
                number = 14,
                title = "बच्चों की गोपनीयता (Children's Privacy)",
                paragraphs = listOf(
                    "आरुसी ऐप उपयोगकर्ताओं की गोपनीयता का सम्मान करता है। बच्चों की व्यक्तिगत जानकारी का संग्रह या उपयोग लागू कानूनों और आवश्यक अभिभावकीय सहमति के अनुसार होना चाहिए।",
                ),
            ),
            PrivacyPolicySection(
                number = 15,
                title = "Privacy Policy में बदलाव (Policy Updates)",
                paragraphs = listOf(
                    "आरुसी ऐप की सुविधाओं और सुरक्षा में बदलाव होने पर इस Privacy Policy को अपडेट किया जा सकता है।",
                    "अपडेट की गई पॉलिसी ऐप के Settings सेक्शन में उपलब्ध कराई जाएगी।",
                ),
            ),
            PrivacyPolicySection(
                number = 16,
                title = "संपर्क करें (Contact Us)",
                paragraphs = listOf(
                    "आरुसी ऐप से संबंधित किसी भी समस्या, सुझाव या गोपनीयता से जुड़े सवाल के लिए ऐप डेवलपर से संपर्क कर सकते हैं।",
                ),
            ),
        ),
        developerNameLabel = "आशिष पटेल (Ashish Patel)",
        developerEmail = DEVELOPER_EMAIL,
        whatsAppSupportUrl = WHATSAPP_SUPPORT_URL,
        closingMessage = listOf(
            "धन्यवाद!",
            "आरुसी (Aarushi) का उपयोग करने के लिए धन्यवाद।",
            "हमारा उद्देश्य आपकी आवाज के माध्यम से मोबाइल का उपयोग आसान, सुविधाजनक और बेहतर बनाना है।",
            "आरुसी – आपकी आवाज, आपका स्मार्ट असिस्टेंट।",
        ),
    )

    private val englishDocument = PrivacyPolicyDocument(
        headerTitle = "PRIVACY POLICY",
        appSubtitle = "AARUSHI – Smart Voice Assistant Application",
        lastUpdatedLabel = "Last Updated: December 27, 2026",
        sections = listOf(
            PrivacyPolicySection(
                number = 1,
                title = "Introduction",
                paragraphs = listOf(
                    "Aarushi is a smart voice assistant application designed for user convenience. Its goal is to make mobile phone tasks faster and easier using voice commands.",
                    "Aarushi helps control available and permitted features on your mobile device according to your voice instructions.",
                ),
            ),
            PrivacyPolicySection(
                number = 2,
                title = "Main Features",
                paragraphs = listOf(
                    "The following features may be available in the Aarushi app (subject to your device, Android OS, and granted permissions):",
                ),
                bullets = listOf(
                    "Voice Command: Control your phone simply by speaking.",
                    "Application Control: Open YouTube, Instagram, Facebook, Chrome, and other apps by voice.",
                    "Music Control: Play songs by voice and control music playback.",
                    "Call Control: Place phone calls to contacts by voice.",
                    "Message Service: Assist in sending messages via SMS and supported messaging apps.",
                    "WhatsApp Support: Open WhatsApp and compose messages through supported voice commands.",
                    "Torch Control: Turn the device flashlight on and off by voice.",
                    "Background Service: Keep voice assistant wake listening active in the background when permitted.",
                    "Help & Support: Request assistance directly through the in-app Help Me section.",
                ),
            ),
            PrivacyPolicySection(
                number = 3,
                title = "Microphone Permission",
                paragraphs = listOf(
                    "Aarushi may request Microphone permission to hear and understand voice commands.",
                    "Microphone audio is used to interpret your instructions and perform requested actions.",
                ),
            ),
            PrivacyPolicySection(
                number = 4,
                title = "Background Activity",
                paragraphs = listOf(
                    "With your permission and depending on device settings, Aarushi may operate in the background.",
                    "This enables hands-free wake-word detection and voice assistant readiness. Battery and system resources may be used while the background service is active.",
                ),
            ),
            PrivacyPolicySection(
                number = 5,
                title = "Call & Message Permission",
                paragraphs = listOf(
                    "Required Android permissions may be requested for calling and messaging features.",
                    "Your explicit instructions and the required system permissions are used before placing calls or sending messages.",
                    "You can modify or revoke these permissions anytime from your Android device Settings.",
                ),
            ),
            PrivacyPolicySection(
                number = 6,
                title = "WhatsApp, Instagram, Facebook & YouTube",
                paragraphs = listOf(
                    "Aarushi helps launch supported external applications on your command, which may include WhatsApp, Instagram, Facebook, and YouTube.",
                    "Each third-party application operates under its own Privacy Policy and Terms & Conditions. Aarushi is not an official app of these companies.",
                ),
            ),
            PrivacyPolicySection(
                number = 7,
                title = "Contacts Privacy (On-Device Only)",
                paragraphs = listOf(
                    "This app reads your contacts strictly on your phone solely to resolve a person's name into their mobile number.",
                    "Your full contact list is never uploaded to any server.",
                ),
            ),
            PrivacyPolicySection(
                number = 8,
                title = "Full Edition vs. Play Edition & Access Key",
                paragraphs = listOf(
                    "In the Full Edition of Aarushi, when you grant permission, the app can read your screen and perform actions on it, and it can verify a purchased Access Key against our database.",
                    "In the Play Edition, neither of these two features is available.",
                ),
            ),
            PrivacyPolicySection(
                number = 9,
                title = "Free Account & Profile Data",
                paragraphs = listOf(
                    "A free account (via Google or Email sign-in) is now required to use Aarushi so that you can access Voice Rooms.",
                    "Through this account, your display name, username, and profile photo are stored securely on our server.",
                ),
            ),
            PrivacyPolicySection(
                number = 10,
                title = "Voice Rooms & Live Audio (Not Recorded)",
                paragraphs = listOf(
                    "Voice Rooms allow you to have live group audio conversations with your friends.",
                    "Your voice is transmitted live only to participants in that room. We do not record this audio.",
                ),
            ),
            PrivacyPolicySection(
                number = 11,
                title = "Data Security",
                paragraphs = listOf(
                    "We respect user privacy.",
                    "Information processed within the app is used solely to operate the requested features. When data is stored locally or sent to a service for AI responses, it is handled appropriately.",
                    "We do not support disclosing anyone's personal information publicly without permission.",
                ),
            ),
            PrivacyPolicySection(
                number = 12,
                title = "Help Me & Support",
                paragraphs = listOf(
                    "If you face any difficulty using Aarushi, you can open the Help Me section inside the app to write your issue or query.",
                    "From Help Me, you can:",
                ),
                bullets = listOf(
                    "Ask questions about how to use the app.",
                    "Report a technical problem to the developer.",
                    "Use the WhatsApp Support community option.",
                    "Request general assistance with app features.",
                ),
            ),
            PrivacyPolicySection(
                number = 13,
                title = "User Rights",
                paragraphs = listOf(
                    "Users have the right to:",
                ),
                bullets = listOf(
                    "Manage and control all app permissions.",
                    "Disable microphone permission at any time.",
                    "Turn off the background wake-word service.",
                    "Stop using the application whenever desired.",
                    "Contact the developer with privacy-related questions.",
                ),
            ),
            PrivacyPolicySection(
                number = 14,
                title = "Children's Privacy",
                paragraphs = listOf(
                    "Aarushi respects the privacy of all users. Collection or use of children's personal information must comply with applicable laws and required parental consent.",
                ),
            ),
            PrivacyPolicySection(
                number = 15,
                title = "Policy Updates",
                paragraphs = listOf(
                    "This Privacy Policy may be updated when Aarushi's features or security practices change.",
                    "Any updated Privacy Policy will be made available directly inside the app's Settings section.",
                ),
            ),
            PrivacyPolicySection(
                number = 16,
                title = "Contact Us",
                paragraphs = listOf(
                    "For any issues, feedback, or privacy questions regarding Aarushi, you may contact the app developer directly:",
                ),
            ),
        ),
        developerNameLabel = "Ashish Patel (आशिष पटेल)",
        developerEmail = DEVELOPER_EMAIL,
        whatsAppSupportUrl = WHATSAPP_SUPPORT_URL,
        closingMessage = listOf(
            "Thank you for using Aarushi!",
            "Our goal is to make mobile interaction simpler, faster, and more convenient through your voice.",
            "Aarushi – Your Voice, Your Smart Assistant.",
        ),
    )
}
