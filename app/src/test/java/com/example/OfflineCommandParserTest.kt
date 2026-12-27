package com.example

import com.example.device.OfflineCommand
import com.example.device.OfflineCommandParser
import com.example.device.VolumeAction
import com.example.device.VolumeStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OfflineCommandParserTest {

    @Test
    fun parsesEnglishAndHindiFlashlightCommands() {
        assertEquals(
            OfflineCommand.Flashlight(explicitState = true),
            OfflineCommandParser.parseControlCommand("Turn on flashlight"),
        )
        assertEquals(
            OfflineCommand.Flashlight(explicitState = false),
            OfflineCommandParser.parseControlCommand("Turn off the torch"),
        )
        assertEquals(
            OfflineCommand.Flashlight(explicitState = null),
            OfflineCommandParser.parseControlCommand("Toggle flashlight"),
        )
        assertEquals(
            OfflineCommand.Flashlight(explicitState = true),
            OfflineCommandParser.parseControlCommand("फ्लैशलाइट चालू करो"),
        )
        assertEquals(
            OfflineCommand.Flashlight(explicitState = false),
            OfflineCommandParser.parseControlCommand("टॉर्च बंद करो"),
        )
    }

    @Test
    fun parsesWifiCommandsAndLeavesNetworkDiagnosticsUntouched() {
        assertEquals(
            OfflineCommand.Wifi(desiredState = null),
            OfflineCommandParser.parseControlCommand("Toggle Wi-Fi"),
        )
        assertEquals(
            OfflineCommand.Wifi(desiredState = true),
            OfflineCommandParser.parseControlCommand("Turn on wifi"),
        )
        assertEquals(
            OfflineCommand.Wifi(desiredState = false),
            OfflineCommandParser.parseControlCommand("वाई-फ़ाई बंद करो"),
        )
        assertNull(OfflineCommandParser.parseControlCommand("Check network status"))
        assertNull(OfflineCommandParser.parseControlCommand("Wi-Fi status diagnostics"))
    }

    @Test
    fun parsesVolumeAdjustmentsMutePercentAndStreams() {
        assertEquals(
            OfflineCommand.Volume(action = VolumeAction.RAISE, stream = VolumeStream.MEDIA),
            OfflineCommandParser.parseControlCommand("Volume up"),
        )
        assertEquals(
            OfflineCommand.Volume(action = VolumeAction.LOWER, stream = VolumeStream.MEDIA),
            OfflineCommandParser.parseControlCommand("वॉल्यूम कम करो"),
        )
        assertEquals(
            OfflineCommand.Volume(action = VolumeAction.MUTE, stream = VolumeStream.RING),
            OfflineCommandParser.parseControlCommand("Mute ringtone"),
        )
        assertEquals(
            OfflineCommand.Volume(action = VolumeAction.UNMUTE, stream = VolumeStream.MEDIA),
            OfflineCommandParser.parseControlCommand("Unmute volume"),
        )
        assertEquals(
            OfflineCommand.Volume(
                action = VolumeAction.SET_PERCENT,
                stream = VolumeStream.ALARM,
                percent = 80,
            ),
            OfflineCommandParser.parseControlCommand("Set alarm volume to 80%"),
        )
        assertEquals(
            OfflineCommand.Volume(
                action = VolumeAction.SET_PERCENT,
                stream = VolumeStream.MEDIA,
                percent = 100,
            ),
            OfflineCommandParser.parseControlCommand("Max volume"),
        )
        assertEquals(
            OfflineCommand.Volume(action = VolumeAction.OPEN_PANEL, stream = VolumeStream.MEDIA),
            OfflineCommandParser.parseControlCommand("Open sound settings"),
        )
    }

    @Test
    fun parsesBluetoothAndOfflineHelp() {
        assertEquals(
            OfflineCommand.Bluetooth,
            OfflineCommandParser.parseControlCommand("ब्लूटूथ सेटिंग्स खोलो"),
        )
        assertEquals(
            OfflineCommand.OfflineHelp,
            OfflineCommandParser.parseControlCommand("What can you do offline?"),
        )
        assertEquals(
            OfflineCommand.OfflineHelp,
            OfflineCommandParser.parseControlCommand("ऑफलाइन कमांड दिखाओ"),
        )
    }

    @Test
    fun detectsCreatorQueriesAndReturnsAshishPatelAttribution() {
        val hindiPrompt = "आरसी तुमसे कोई भी पूछेगा तुम्हें कौन बनाया"
        org.junit.Assert.assertTrue(OfflineCommandParser.isCreatorQuery("आरसी तुम्हें कौन बनाया"))
        org.junit.Assert.assertTrue(OfflineCommandParser.isCreatorQuery("तुम्हें किसने बनाया है?"))
        org.junit.Assert.assertTrue(OfflineCommandParser.isCreatorQuery("किसने बनाया"))
        org.junit.Assert.assertTrue(OfflineCommandParser.isCreatorQuery("Arushi tumhe kisne banaya"))
        org.junit.Assert.assertTrue(OfflineCommandParser.isCreatorQuery("Who created you?"))
        org.junit.Assert.assertTrue(OfflineCommandParser.isCreatorQuery("Hey Arushi, who made you?"))
        org.junit.Assert.assertTrue(OfflineCommandParser.isCreatorQuery("Who is your creator?"))

        org.junit.Assert.assertFalse(OfflineCommandParser.isCreatorQuery("ताजमहल किसने बनाया?"))
        org.junit.Assert.assertFalse(OfflineCommandParser.isCreatorQuery("Who built the Eiffel Tower?"))
        org.junit.Assert.assertFalse(OfflineCommandParser.isCreatorQuery(hindiPrompt.take(10)))

        assertEquals(
            "मुझे बनाया है आशीष पटेल जी ने।",
            OfflineCommandParser.buildCreatorReply("आरसी तुम्हें कौन बनाया", isHindiLocale = false),
        )
        assertEquals(
            "मुझे बनाया है आशीष पटेल जी ने।",
            OfflineCommandParser.buildCreatorReply("Arushi tumhe kisne banaya", isHindiLocale = false),
        )
        assertEquals(
            "मुझे बनाया है आशीष पटेल जी ने।",
            OfflineCommandParser.buildCreatorReply("Who made you?", isHindiLocale = true),
        )
        assertEquals(
            "I was created by Ashish Patel ji.",
            OfflineCommandParser.buildCreatorReply("Who created you?", isHindiLocale = false),
        )
    }

    @Test
    fun parsesNaturalHindiAndHinglishVolumeCommands() {
        assertEquals(
            OfflineCommand.Volume(action = VolumeAction.RAISE, stream = VolumeStream.MEDIA),
            OfflineCommandParser.parseControlCommand("आवाज़ तेज़ करो"),
        )
        assertEquals(
            OfflineCommand.Volume(action = VolumeAction.RAISE, stream = VolumeStream.MEDIA),
            OfflineCommandParser.parseControlCommand("आवाज तेज करो"),
        )
        assertEquals(
            OfflineCommand.Volume(action = VolumeAction.LOWER, stream = VolumeStream.MEDIA),
            OfflineCommandParser.parseControlCommand("आवाज कम करो"),
        )
        assertEquals(
            OfflineCommand.Volume(action = VolumeAction.RAISE, stream = VolumeStream.MEDIA),
            OfflineCommandParser.parseControlCommand("साउंड बढ़ाओ"),
        )
        assertEquals(
            OfflineCommand.Volume(action = VolumeAction.LOWER, stream = VolumeStream.MEDIA),
            OfflineCommandParser.parseControlCommand("awaz kam karo"),
        )
        assertEquals(
            OfflineCommand.Volume(action = VolumeAction.RAISE, stream = VolumeStream.MEDIA),
            OfflineCommandParser.parseControlCommand("volume tez karo"),
        )
        assertEquals(
            OfflineCommand.Volume(
                action = VolumeAction.SET_PERCENT,
                stream = VolumeStream.MEDIA,
                percent = 75,
            ),
            OfflineCommandParser.parseControlCommand("वॉल्यूम 75% करो"),
        )
    }

    @Test
    fun parsesAppLaunchCommandsForYoutubeChromeAndSystemApps() {
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.YOUTUBE, searchQuery = null),
            OfflineCommandParser.parseControlCommand("YouTube ओपन करें"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.YOUTUBE, searchQuery = null),
            OfflineCommandParser.parseControlCommand("यूट्यूब खोलो"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.YOUTUBE, searchQuery = "भजन"),
            OfflineCommandParser.parseControlCommand("youtube पर भजन चलाओ"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.CHROME, searchQuery = null),
            OfflineCommandParser.parseControlCommand("Chrome ओपन करें"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.CHROME, searchQuery = null),
            OfflineCommandParser.parseControlCommand("chrome chalu karo"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.CAMERA, searchQuery = null),
            OfflineCommandParser.parseControlCommand("Open camera"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.WHATSAPP, searchQuery = null),
            OfflineCommandParser.parseControlCommand("WhatsApp खोलो"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.MAPS, searchQuery = null),
            OfflineCommandParser.parseControlCommand("गूगल मैप खोलो"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.SETTINGS, searchQuery = null),
            OfflineCommandParser.parseControlCommand("सेटिंग्स खोलो"),
        )
    }

    @Test
    fun detectsCapabilityQueriesAndRespondsWithEverythingStatement() {
        assertEquals(
            OfflineCommand.FullCapabilities,
            OfflineCommandParser.parseControlCommand("तुम क्या-क्या कर सकते हो?"),
        )
        assertEquals(
            OfflineCommand.FullCapabilities,
            OfflineCommandParser.parseControlCommand("आप क्या क्या कर सकते हैं?"),
        )
        assertEquals(
            OfflineCommand.FullCapabilities,
            OfflineCommandParser.parseControlCommand("What can you do?"),
        )

        val hindiReply = OfflineCommandParser.buildCapabilitiesReply(
            isHindiLocale = false,
            rawInput = "तुम क्या-क्या कर सकते हो?",
        )
        org.junit.Assert.assertTrue(hindiReply.contains("मैं सब कुछ कर सकती हूँ"))
        org.junit.Assert.assertTrue(hindiReply.contains("YouTube"))
        org.junit.Assert.assertTrue(hindiReply.contains("Chrome"))

        val englishReply = OfflineCommandParser.buildCapabilitiesReply(
            isHindiLocale = false,
            rawInput = "What can you do?",
        )
        org.junit.Assert.assertTrue(englishReply.contains("I can do everything you ask"))
        org.junit.Assert.assertTrue(englishReply.contains("YouTube"))
        org.junit.Assert.assertTrue(englishReply.contains("Chrome"))
    }

    @Test
    fun parsesSongPlaybackOnYoutubeAnyAppAndBackground() {
        assertEquals(
            OfflineCommand.PlayMusic(
                appPreference = com.example.device.MusicAppPreference.YOUTUBE,
                songQuery = null,
                inBackground = false,
            ),
            OfflineCommandParser.parseControlCommand("गाना चालू करो"),
        )
        assertEquals(
            OfflineCommand.PlayMusic(
                appPreference = com.example.device.MusicAppPreference.YOUTUBE,
                songQuery = "केसरिया",
                inBackground = false,
            ),
            OfflineCommandParser.parseControlCommand("केसरिया गाना चलाओ"),
        )
        assertEquals(
            OfflineCommand.PlayMusic(
                appPreference = com.example.device.MusicAppPreference.SPOTIFY,
                songQuery = "अरिजीत सिंह",
                inBackground = false,
            ),
            OfflineCommandParser.parseControlCommand("Spotify पर अरिजीत सिंह का गाना चलाओ"),
        )
        assertEquals(
            OfflineCommand.PlayMusic(
                appPreference = com.example.device.MusicAppPreference.DEFAULT_MUSIC_PLAYER,
                songQuery = null,
                inBackground = true,
            ),
            OfflineCommandParser.parseControlCommand("प्लेग्राउंड में गाना चलाओ"),
        )
        assertEquals(
            OfflineCommand.PlayMusic(
                appPreference = com.example.device.MusicAppPreference.DEFAULT_MUSIC_PLAYER,
                songQuery = null,
                inBackground = true,
            ),
            OfflineCommandParser.parseControlCommand("बैकग्राउंड में गाना चालू करो"),
        )
    }

    @Test
    fun parsesWhatsappSmsAndTelegramMessagingCommands() {
        assertEquals(
            OfflineCommand.SendMessage(
                channel = com.example.device.MessageChannel.WHATSAPP,
                recipient = null,
                messageBody = null,
            ),
            OfflineCommandParser.parseControlCommand("WhatsApp पे मैसेज करो"),
        )
        assertEquals(
            OfflineCommand.SendMessage(
                channel = com.example.device.MessageChannel.WHATSAPP,
                recipient = null,
                messageBody = null,
            ),
            OfflineCommandParser.parseControlCommand("WhatsApp मैसेज करें"),
        )
        assertEquals(
            OfflineCommand.SendMessage(
                channel = com.example.device.MessageChannel.WHATSAPP,
                recipient = "Rahul",
                messageBody = "नमस्ते",
            ),
            OfflineCommandParser.parseControlCommand("WhatsApp पर Rahul को नमस्ते भेजो"),
        )
        assertEquals(
            OfflineCommand.SendMessage(
                channel = com.example.device.MessageChannel.WHATSAPP,
                recipient = "9876543210",
                messageBody = "मैं आ रहा हूँ",
            ),
            OfflineCommandParser.parseControlCommand("WhatsApp पर 9876543210 को मैं आ रहा हूँ मैसेज करो"),
        )
        assertEquals(
            OfflineCommand.SendMessage(
                channel = com.example.device.MessageChannel.WHATSAPP,
                recipient = "Amit",
                messageBody = "hi how are you",
            ),
            OfflineCommandParser.parseControlCommand("Send WhatsApp message to Amit saying hi how are you"),
        )
        assertEquals(
            OfflineCommand.SendMessage(
                channel = com.example.device.MessageChannel.SMS,
                recipient = null,
                messageBody = "मैं 5 मिनट में आ रहा हूँ",
            ),
            OfflineCommandParser.parseControlCommand("मैसेज करो कि मैं 5 मिनट में आ रहा हूँ"),
        )
        assertEquals(
            OfflineCommand.SendMessage(
                channel = com.example.device.MessageChannel.TELEGRAM,
                recipient = "अंकित",
                messageBody = "हाय",
            ),
            OfflineCommandParser.parseControlCommand("Telegram पर अंकित को हाय भेजो"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.MESSAGES, searchQuery = null),
            OfflineCommandParser.parseControlCommand("Messages ओपन करें"),
        )
    }

    @Test
    fun parsesSocialCameraPopularAndDynamicApps() {
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.INSTAGRAM, searchQuery = null),
            OfflineCommandParser.parseControlCommand("Instagram चालू करें"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.WHATSAPP, searchQuery = null),
            OfflineCommandParser.parseControlCommand("WhatsApp चालू करें"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.FACEBOOK, searchQuery = null),
            OfflineCommandParser.parseControlCommand("Facebook चालू करें"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.CAMERA, searchQuery = null),
            OfflineCommandParser.parseControlCommand("कैमरा चालू करें"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.PHONEPE, searchQuery = null),
            OfflineCommandParser.parseControlCommand("PhonePe खोलो"),
        )
        assertEquals(
            OfflineCommand.LaunchDynamicApp(appName = "Truecaller"),
            OfflineCommandParser.parseControlCommand("Truecaller ओपन करें"),
        )
    }

    @Test
    fun parsesAiAssistantApps() {
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.CHATGPT, searchQuery = null),
            OfflineCommandParser.parseControlCommand("Open ChatGPT"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.GROQ, searchQuery = null),
            OfflineCommandParser.parseControlCommand("Open Groq"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.ELEVENLABS, searchQuery = null),
            OfflineCommandParser.parseControlCommand("Open ElevenLabs"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.MANUS_AI, searchQuery = null),
            OfflineCommandParser.parseControlCommand("Open Manus AI"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.CHATGPT, searchQuery = null),
            OfflineCommandParser.parseControlCommand("चैटजीपीटी खोलो"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.GROQ, searchQuery = null),
            OfflineCommandParser.parseControlCommand("Groq चालू करें"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.ELEVENLABS, searchQuery = null),
            OfflineCommandParser.parseControlCommand("इलेवनलैब्स खोलो"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = com.example.device.LaunchAppTarget.MANUS_AI, searchQuery = null),
            OfflineCommandParser.parseControlCommand("मैनस एआई खोलो"),
        )
    }

    @Test
    fun parsesMakeCallByNameAndNumberCommands() {
        assertEquals(
            OfflineCommand.MakeCall(target = "राहुल"),
            OfflineCommandParser.parseControlCommand("राहुल को कॉल लगाओ"),
        )
        assertEquals(
            OfflineCommand.MakeCall(target = "मम्मी"),
            OfflineCommandParser.parseControlCommand("मम्मी को फोन करो"),
        )
        assertEquals(
            OfflineCommand.MakeCall(target = "आशीष पटेल"),
            OfflineCommandParser.parseControlCommand("कॉल लगाओ आशीष पटेल को"),
        )
        assertEquals(
            OfflineCommand.MakeCall(target = "अमित"),
            OfflineCommandParser.parseControlCommand("अमित का नंबर लगाओ"),
        )
        assertEquals(
            OfflineCommand.MakeCall(target = "Rahul"),
            OfflineCommandParser.parseControlCommand("Rahul ko call lagao"),
        )
        assertEquals(
            OfflineCommand.MakeCall(target = "Mom"),
            OfflineCommandParser.parseControlCommand("Call Mom"),
        )
        assertEquals(
            OfflineCommand.MakeCall(target = "Priya Sharma"),
            OfflineCommandParser.parseControlCommand("Make a call to Priya Sharma"),
        )
        assertEquals(
            OfflineCommand.MakeCall(target = "9876543210"),
            OfflineCommandParser.parseControlCommand("9876543210 को कॉल करो"),
        )
        assertEquals(
            OfflineCommand.MakeCall(target = null),
            OfflineCommandParser.parseControlCommand("कॉल लगाओ"),
        )
    }
}


