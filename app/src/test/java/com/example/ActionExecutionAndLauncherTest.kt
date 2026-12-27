package com.example

import com.example.data.preferences.AppLanguage
import com.example.device.AndroidAppLauncher
import com.example.device.CommandHandlingResult
import com.example.device.LaunchAppTarget
import com.example.device.OfflineCommand
import com.example.device.OfflineCommandParser
import com.example.voice.ActionExecutionManager
import com.example.voice.CommandDeduplicator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionExecutionAndLauncherTest {

    @Test
    fun deduplicatorSuppressesRepeatedVoiceUtteranceWithinWindow() {
        val deduplicator = CommandDeduplicator(windowMs = 2_000L)

        assertTrue(deduplicator.shouldAccept("YouTube खोलो!", nowMs = 1_000L))
        assertFalse(deduplicator.shouldAccept("  youtube   खोलो।  ", nowMs = 1_800L))
        assertTrue(deduplicator.shouldAccept("Instagram खोलो", nowMs = 1_900L))
        assertTrue(deduplicator.shouldAccept("youtube खोलो", nowMs = 4_000L))
    }

    @Test
    fun findBestInstalledMatchResolvesExactNormalizedAndPrefixNames() {
        val installed = listOf(
            "YouTube" to "com.google.android.youtube",
            "WhatsApp Business" to "com.whatsapp.w4b",
            "Truecaller" to "com.truecaller",
            "Google Chrome" to "com.android.chrome",
        )

        assertEquals(
            "com.google.android.youtube",
            AndroidAppLauncher.findBestInstalledMatch("youtube", installed)?.packageName,
        )
        assertEquals(
            "com.whatsapp.w4b",
            AndroidAppLauncher.findBestInstalledMatch("whatsappbusiness", installed)?.packageName,
        )
        assertEquals(
            "com.android.chrome",
            AndroidAppLauncher.findBestInstalledMatch("chrome", installed)?.packageName,
        )
        assertNotNull(AndroidAppLauncher.findBestInstalledMatch("Truecaller!", installed))
        assertNull(AndroidAppLauncher.findBestInstalledMatch("Spotify", installed))
        assertNull(AndroidAppLauncher.findBestInstalledMatch("a", installed))
    }

    @Test
    fun parserSupportsHinglishLaunchVerbsAndAvoidsSubstringFalsePositives() {
        assertEquals(
            OfflineCommand.LaunchApp(target = LaunchAppTarget.YOUTUBE, searchQuery = null),
            OfflineCommandParser.parseControlCommand("youtube kholo"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = LaunchAppTarget.INSTAGRAM, searchQuery = null),
            OfflineCommandParser.parseControlCommand("instagram khol do"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = LaunchAppTarget.SETTINGS, searchQuery = null),
            OfflineCommandParser.parseControlCommand("android settings kholo"),
        )
        assertEquals(
            OfflineCommand.LaunchApp(target = LaunchAppTarget.CAMERA, searchQuery = null),
            OfflineCommandParser.parseControlCommand("camera chala do"),
        )

        // Word-boundary negative cases must NOT trigger unrelated apps
        assertNull(OfflineCommandParser.parseControlCommand("how to install app update"))
        assertNull(OfflineCommandParser.parseControlCommand("plan my holiday trip"))
        assertNull(OfflineCommandParser.parseControlCommand("tell me an amazing story"))
    }

    @Test
    fun verifiedSpokenReplyNeverHidesFailureOrPermissionOrWebFallback() {
        val notInstalled = CommandHandlingResult.Handled(
            replyText = "Instagram आपके फोन में इंस्टॉल नहीं है।",
            actionTag = "APP LAUNCH",
            targetAppLabel = "Instagram",
            appLaunchSucceeded = false,
        )
        assertEquals(
            "Instagram आपके फोन में इंस्टॉल नहीं है।",
            ActionExecutionManager.buildVerifiedSpokenReply(notInstalled, AppLanguage.HINDI),
        )

        val permissionError = CommandHandlingResult.Handled(
            replyText = "Contacts अनुमति चाहिए।",
            actionTag = "PHONE CALL",
            missingPermission = "android.permission.READ_CONTACTS",
        )
        assertEquals(
            "Contacts अनुमति चाहिए।",
            ActionExecutionManager.buildVerifiedSpokenReply(permissionError, AppLanguage.HINDI),
        )

        val webFallback = CommandHandlingResult.Handled(
            replyText = "Groq ऐप इंस्टॉल नहीं मिला, इसलिए ब्राउज़र में वेबसाइट खोली गई है।",
            actionTag = "APP LAUNCH",
            targetAppLabel = "Groq",
            appLaunchSucceeded = true,
        )
        assertEquals(
            webFallback.replyText,
            ActionExecutionManager.buildVerifiedSpokenReply(webFallback, AppLanguage.HINDI),
        )

        val nativeSuccess = CommandHandlingResult.Handled(
            replyText = "YouTube खोल दिया गया है।",
            actionTag = "APP LAUNCH",
            targetAppLabel = "YouTube",
            appLaunchSucceeded = true,
        )
        val spokenNative = ActionExecutionManager.buildVerifiedSpokenReply(nativeSuccess, AppLanguage.ENGLISH)
        assertTrue(spokenNative.contains("YouTube"))
    }
}
