package com.example.device

import android.Manifest
import android.annotation.SuppressLint
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.speech.SpeechRecognizer
import android.telecom.TelecomManager
import android.util.Log
import com.example.data.local.ArushiLocalRepository
import com.example.data.preferences.AppLanguage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val DEVICE_ENGINE_TAG = "DeviceCommandEngine"

data class DeviceTelemetry(
    val batteryPercent: Int,
    val isCharging: Boolean,
    val networkLabel: String,
    val deviceName: String,
    val androidVersion: String,
    val flashlightAvailable: Boolean,
    val isFlashlightOn: Boolean,
    val speechAvailable: Boolean,
    val wifiEnabled: Boolean? = null,
    val mediaVolumePercent: Int = 50,
) {
    val isOffline: Boolean
        get() = networkLabel == "Offline"

    fun shortSummary(): String {
        val chargeState = if (isCharging) "charging" else "on battery"
        return "Battery $batteryPercent% ($chargeState), network $networkLabel, media volume $mediaVolumePercent%."
    }
}

sealed interface CommandHandlingResult {
    data class Handled(
        val replyText: String,
        val actionTag: String,
        val missingPermission: String? = null,
        val targetAppLabel: String? = null,
        val appLaunchSucceeded: Boolean? = null,
    ) : CommandHandlingResult

    data object NotDeviceCommand : CommandHandlingResult
}

class DeviceCommandEngine(
    private val context: Context,
    private val localRepository: ArushiLocalRepository,
) {
    private val cameraManager: CameraManager? =
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private val audioManager: AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val wifiManager: WifiManager? =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private val appLauncher = AndroidAppLauncher(context)

    @Volatile
    private var torchEnabled: Boolean = false

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                cameraManager?.registerTorchCallback(
                    object : CameraManager.TorchCallback() {
                        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                            torchEnabled = enabled
                        }
                    },
                    null,
                )
            }
        }
    }

    private fun findFlashCameraId(): String? {
        val manager = cameraManager ?: return null
        return runCatching {
            manager.cameraIdList.firstOrNull { id ->
                val chars = manager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    fun readTelemetry(): DeviceTelemetry {
        val batteryIntent = runCatching {
            context.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            )
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPercent = if (level >= 0 && scale > 0) (level * 100) / scale else 100
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val networkLabel = resolveNetworkLabel()
        val hasFlash = runCatching {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH) &&
                findFlashCameraId() != null
        }.getOrDefault(false)

        val brand = Build.MANUFACTURER.orEmpty().replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
        }

        val wifiEnabled = runCatching { wifiManager?.isWifiEnabled }.getOrNull()
        val mediaVolumePercent = readStreamPercent(AudioManager.STREAM_MUSIC)
        val speechAvailable = runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)

        return DeviceTelemetry(
            batteryPercent = batteryPercent,
            isCharging = isCharging,
            networkLabel = networkLabel,
            deviceName = "$brand ${Build.MODEL.orEmpty()}".trim(),
            androidVersion = "Android ${Build.VERSION.RELEASE.orEmpty()}".trim(),
            flashlightAvailable = hasFlash,
            isFlashlightOn = torchEnabled,
            speechAvailable = speechAvailable,
            wifiEnabled = wifiEnabled,
            mediaVolumePercent = mediaVolumePercent,
        )
    }

    private fun readStreamPercent(streamType: Int): Int {
        val manager = audioManager ?: return 50
        return runCatching {
            val max = manager.getStreamMaxVolume(streamType).coerceAtLeast(1)
            val current = manager.getStreamVolume(streamType)
            ((current * 100f) / max).roundToInt().coerceIn(0, 100)
        }.getOrDefault(50)
    }

    private fun resolveNetworkLabel(): String {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return@runCatching "Offline"
            val activeNetwork = cm.activeNetwork ?: return@runCatching "Offline"
            val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return@runCatching "Offline"
            when {
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "Connected"
            }
        }.getOrDefault("Offline")
    }

    fun toggleFlashlight(
        explicitState: Boolean? = null,
        language: AppLanguage = AppLanguage.ENGLISH,
    ): CommandHandlingResult.Handled {
        val isHindi = language == AppLanguage.HINDI
        val cameraId = findFlashCameraId()
        val manager = cameraManager
        if (cameraId == null || manager == null) {
            return CommandHandlingResult.Handled(
                replyText = if (isHindi) {
                    "इस डिवाइस पर फ्लैशलाइट हार्डवेयर उपलब्ध नहीं है।"
                } else {
                    "Flashlight hardware is unavailable on this device."
                },
                actionTag = "HARDWARE",
            )
        }
        val nextState = explicitState ?: !torchEnabled
        return runCatching {
            manager.setTorchMode(cameraId, nextState)
            torchEnabled = nextState
            com.example.widget.WidgetStateStore.setTorchOn(context, nextState)
            com.example.widget.ArushiWidgetUpdater.requestUpdate(context)
            CommandHandlingResult.Handled(
                replyText = when {
                    isHindi && nextState -> "फ्लैशलाइट चालू कर दी गई है।"
                    isHindi && !nextState -> "फ्लैशलाइट बंद कर दी गई है।"
                    nextState -> "Flashlight turned on."
                    else -> "Flashlight turned off."
                },
                actionTag = "FLASHLIGHT",
            )
        }.getOrElse { err ->
            CommandHandlingResult.Handled(
                replyText = if (isHindi) {
                    "फ्लैशलाइट नियंत्रित नहीं हो सकी: ${err.localizedMessage ?: "उपलब्ध नहीं"}।"
                } else {
                    "Unable to control flashlight: ${err.localizedMessage ?: "unavailable"}."
                },
                actionTag = "HARDWARE",
            )
        }
    }

    @Volatile
    private var activeLaunchHook: ((Intent) -> Unit)? = null

    private fun launchActivityInternal(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activeLaunchHook?.invoke(intent)
        context.startActivity(intent)
    }

    fun resolveAppLaunchTargetLabel(
        rawInput: String,
        language: AppLanguage,
    ): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return null
        val isHindi = language == AppLanguage.HINDI
        val lower = trimmed.lowercase(Locale.ROOT)
        return when (val cmd = OfflineCommandParser.parseControlCommand(trimmed)) {
            is OfflineCommand.LaunchApp -> {
                val (enName, hiName) = launchAppDisplayNames(cmd.target)
                if (isHindi) hiName else enName
            }
            is OfflineCommand.LaunchDynamicApp -> cmd.appName.trim().takeIf { it.isNotBlank() }
            else -> when {
                lower.contains("open calculator") || lower == "calculator" || lower.contains("कैलकुलेटर") ->
                    if (isHindi) "कैलकुलेटर" else "Calculator"
                lower.contains("open calendar") || lower == "calendar" || lower.contains("कैलेंडर") ->
                    if (isHindi) "कैलेंडर" else "Calendar"
                else -> null
            }
        }
    }

    private fun launchAppDisplayNames(target: LaunchAppTarget): Pair<String, String> = when (target) {
        LaunchAppTarget.YOUTUBE -> "YouTube" to "YouTube"
        LaunchAppTarget.YOUTUBE_MUSIC -> "YouTube Music" to "YouTube Music"
        LaunchAppTarget.CHROME -> "Chrome" to "Chrome"
        LaunchAppTarget.CAMERA -> "Camera" to "कैमरा"
        LaunchAppTarget.MAPS -> "Google Maps" to "गूगल मैप्स"
        LaunchAppTarget.WHATSAPP -> "WhatsApp" to "WhatsApp"
        LaunchAppTarget.INSTAGRAM -> "Instagram" to "Instagram"
        LaunchAppTarget.FACEBOOK -> "Facebook" to "Facebook"
        LaunchAppTarget.TELEGRAM -> "Telegram" to "Telegram"
        LaunchAppTarget.GMAIL -> "Gmail" to "Gmail"
        LaunchAppTarget.PLAY_STORE -> "Google Play Store" to "प्ले स्टोर"
        LaunchAppTarget.MESSAGES -> "Messages" to "मैसेज ऐप"
        LaunchAppTarget.CONTACTS -> "Contacts" to "कॉन्टैक्ट्स"
        LaunchAppTarget.GALLERY -> "Gallery" to "गैलरी"
        LaunchAppTarget.SPOTIFY -> "Spotify" to "Spotify"
        LaunchAppTarget.JIOSAAVN -> "JioSaavn" to "JioSaavn"
        LaunchAppTarget.GAANA -> "Gaana" to "गाना ऐप"
        LaunchAppTarget.WYNK -> "Wynk Music" to "विंक म्यूज़िक"
        LaunchAppTarget.AMAZON_MUSIC -> "Amazon Music" to "अमेज़न म्यूज़िक"
        LaunchAppTarget.APPLE_MUSIC -> "Apple Music" to "एप्पल म्यूज़िक"
        LaunchAppTarget.SNAPCHAT -> "Snapchat" to "Snapchat"
        LaunchAppTarget.X_TWITTER -> "X (Twitter)" to "ट्विटर (X)"
        LaunchAppTarget.LINKEDIN -> "LinkedIn" to "LinkedIn"
        LaunchAppTarget.PHONEPE -> "PhonePe" to "PhonePe"
        LaunchAppTarget.GPAY -> "Google Pay" to "Google Pay"
        LaunchAppTarget.PAYTM -> "Paytm" to "Paytm"
        LaunchAppTarget.AMAZON -> "Amazon" to "Amazon"
        LaunchAppTarget.FLIPKART -> "Flipkart" to "Flipkart"
        LaunchAppTarget.NETFLIX -> "Netflix" to "Netflix"
        LaunchAppTarget.HOTSTAR -> "JioHotstar" to "हॉटस्टार"
        LaunchAppTarget.PRIME_VIDEO -> "Prime Video" to "प्राइम वीडियो"
        LaunchAppTarget.SWIGGY -> "Swiggy" to "Swiggy"
        LaunchAppTarget.ZOMATO -> "Zomato" to "Zomato"
        LaunchAppTarget.UBER -> "Uber" to "Uber"
        LaunchAppTarget.OLA -> "Ola" to "Ola"
        LaunchAppTarget.FILES -> "Files" to "फ़ाइल मैनेजर"
        LaunchAppTarget.PHONE_DIALER -> "Phone Dialer" to "फ़ोन डायलर"
        LaunchAppTarget.CLOCK -> "Clock" to "घड़ी"
        LaunchAppTarget.CALCULATOR -> "Calculator" to "कैलकुलेटर"
        LaunchAppTarget.CALENDAR -> "Calendar" to "कैलेंडर"
        LaunchAppTarget.SETTINGS -> "Settings" to "सेटिंग्स"
        LaunchAppTarget.DISPLAY_SETTINGS -> "Display Settings" to "डिस्प्ले सेटिंग्स"
        LaunchAppTarget.LOCATION_SETTINGS -> "Location Settings" to "लोकेशन सेटिंग्स"
        LaunchAppTarget.CHATGPT -> "ChatGPT" to "ChatGPT"
        LaunchAppTarget.GROQ -> "Groq" to "Groq"
        LaunchAppTarget.ELEVENLABS -> "ElevenLabs" to "ElevenLabs"
        LaunchAppTarget.MANUS_AI -> "Manus AI" to "Manus AI"
    }

    suspend fun tryExecuteCommand(
        rawInput: String,
        language: AppLanguage = AppLanguage.ENGLISH,
        onActivityLaunchAttempt: ((Intent) -> Unit)? = null,
    ): CommandHandlingResult {
        activeLaunchHook = onActivityLaunchAttempt
        try {
            return tryExecuteCommandInternal(rawInput, language)
        } finally {
            activeLaunchHook = null
        }
    }

    private suspend fun tryExecuteCommandInternal(
        rawInput: String,
        language: AppLanguage,
    ): CommandHandlingResult {
        val isHindi = language == AppLanguage.HINDI
        val trimmed = rawInput.trim()
        val lower = trimmed.lowercase(Locale.ROOT)

        when (val offlineCmd = OfflineCommandParser.parseControlCommand(trimmed)) {
            is OfflineCommand.Flashlight -> return toggleFlashlight(offlineCmd.explicitState, language)
            is OfflineCommand.Wifi -> return handleWifiCommand(offlineCmd.desiredState, language)
            is OfflineCommand.Volume -> return handleVolumeCommand(offlineCmd, language)
            OfflineCommand.Bluetooth -> return handleBluetoothCommand(language)
            OfflineCommand.OfflineHelp -> return CommandHandlingResult.Handled(
                replyText = buildOfflineFallbackReply(language, includeHeader = false),
                actionTag = "OFFLINE HELP",
            )
            OfflineCommand.FullCapabilities -> return CommandHandlingResult.Handled(
                replyText = OfflineCommandParser.buildCapabilitiesReply(isHindiLocale = isHindi, rawInput = trimmed),
                actionTag = "CAPABILITIES",
            )
            is OfflineCommand.PlayMusic -> return handlePlayMusicCommand(offlineCmd, language)
            is OfflineCommand.SendMessage -> return handleSendMessageCommand(offlineCmd, language)
            is OfflineCommand.MakeCall -> return handleMakeCallCommand(offlineCmd, language)
            is OfflineCommand.LaunchApp -> return handleLaunchAppCommand(offlineCmd, language)
            is OfflineCommand.LaunchDynamicApp -> return handleLaunchDynamicAppCommand(offlineCmd, language)
            null -> Unit
        }

        if (OfflineCommandParser.isCreatorQuery(trimmed)) {
            return CommandHandlingResult.Handled(
                replyText = OfflineCommandParser.buildCreatorReply(trimmed, isHindi),
                actionTag = "IDENTITY",
            )
        }

        if (lower.contains("what time") || lower == "time" || lower.contains("current time") ||
            lower.contains("date today") || lower.contains("what day") || lower.contains("time & date") ||
            lower.contains("समय") || lower.contains("कितने बजे") || lower.contains("तारीख") || lower.contains("आज कौन सा दिन")
        ) {
            val locale = if (isHindi) Locale.forLanguageTag("hi-IN") else Locale.getDefault()
            val timeText = SimpleDateFormat("h:mm a", locale).format(Date())
            val dateText = SimpleDateFormat("EEEE, d MMMM yyyy", locale).format(Date())
            return CommandHandlingResult.Handled(
                replyText = if (isHindi) {
                    "अभी समय $timeText और आज $dateText है।"
                } else {
                    "The current time is $timeText on $dateText."
                },
                actionTag = "CLOCK",
            )
        }

        if (lower.contains("system status") || lower.contains("diagnostics") ||
            lower.contains("battery") || lower.contains("network status") ||
            lower.contains("सिस्टम स्टेटस") || lower.contains("बैटरी") || lower.contains("नेटवर्क") || lower.contains("डिवाइस स्थिति")
        ) {
            val telemetry = readTelemetry()
            return if (isHindi) {
                val chargeLabel = if (telemetry.isCharging) "चार्ज हो रहा है" else "बैटरी पर"
                CommandHandlingResult.Handled(
                    replyText = "${telemetry.deviceName} की स्थिति: बैटरी ${telemetry.batteryPercent}% ($chargeLabel), नेटवर्क ${telemetry.networkLabel}, ${telemetry.androidVersion} सक्रिय है।",
                    actionTag = "DIAGNOSTICS",
                )
            } else {
                val chargeLabel = if (telemetry.isCharging) "charging" else "on battery"
                CommandHandlingResult.Handled(
                    replyText = "Diagnostics for ${telemetry.deviceName}: Battery is at ${telemetry.batteryPercent}% ($chargeLabel), network is ${telemetry.networkLabel}, running ${telemetry.androidVersion}.",
                    actionTag = "DIAGNOSTICS",
                )
            }
        }

        val notePrefixes = listOf(
            "remember that ", "remember to ", "remember ", "save note ", "note that ",
            "याद रखना कि ", "याद रखो कि ", "याद रखना ", "याद रखो ", "नोट लिखो ", "नोट सेव करो ",
        )
        val matchedNotePrefix = notePrefixes.firstOrNull { lower.startsWith(it) }
        if (matchedNotePrefix != null) {
            val noteBody = trimmed.drop(matchedNotePrefix.length).trim()
            if (noteBody.isNotBlank()) {
                val noteTitle = noteBody.split(" ").take(4).joinToString(" ")
                localRepository.saveNote(title = noteTitle, content = noteBody, category = "Voice Note")
                return CommandHandlingResult.Handled(
                    replyText = if (isHindi) {
                        "आपकी मेमोरी में सहेजा गया: \"$noteBody\"।"
                    } else {
                        "Saved to your memory vault: \"$noteBody\"."
                    },
                    actionTag = "MEMORY SAVED",
                )
            }
        }

        if (lower.contains("my notes") || lower.contains("read notes") || lower.contains("recall") ||
            lower.contains("मेरे नोट्स") || lower.contains("नोट्स पढ़ो") || lower.contains("मेरी मेमोरी")
        ) {
            val savedNotes = localRepository.getRecentNotes(5)
            return if (savedNotes.isEmpty()) {
                CommandHandlingResult.Handled(
                    replyText = if (isHindi) {
                        "आपकी मेमोरी खाली है। कोई नोट सहेजने के लिए \"याद रखो\" कहकर आगे बोलें।"
                    } else {
                        "Your memory vault is empty. Say \"Remember\" followed by any note to save it."
                    },
                    actionTag = "MEMORY",
                )
            } else {
                val summary = savedNotes.mapIndexed { index, item ->
                    "${index + 1}. ${item.content}"
                }.joinToString("\n")
                CommandHandlingResult.Handled(
                    replyText = if (isHindi) {
                        "आपके हाल के सहेजे गए नोट्स:\n$summary"
                    } else {
                        "Your latest saved notes:\n$summary"
                    },
                    actionTag = "MEMORY",
                )
            }
        }

        if (DailyReminderParser.isShowPlanQuery(trimmed)) {
            val reminders = localRepository.getAllRemindersOnce()
            return if (reminders.isEmpty()) {
                CommandHandlingResult.Handled(
                    replyText = if (isHindi) {
                        "आपका डेली प्लान अभी खाली है। नया रिमाइंडर जोड़ने के लिए \"सुबह 7 बजे योग का रिमाइंडर लगाओ\" कहें या Routines टैब में Daily Plan खोलें।"
                    } else {
                        "Your daily plan is empty right now. Say \"Remind me to stretch at 7 AM\" or open Daily Plan inside the Routines tab."
                    },
                    actionTag = "DAILY PLAN",
                )
            } else {
                val doneCount = reminders.count { it.isCompleted }
                val summary = reminders.take(6).mapIndexed { index, item ->
                    val statusMark = if (item.isCompleted) "✓" else "•"
                    val timeLabel = DailyPlanTimeFormatter.formatTime12Hour(item.timeHour, item.timeMinute)
                    "$statusMark ${index + 1}. ${item.title} ($timeLabel)"
                }.joinToString("\n")
                CommandHandlingResult.Handled(
                    replyText = if (isHindi) {
                        "आज का डेली प्लान ($doneCount/${reminders.size} पूरा):\n$summary"
                    } else {
                        "Today's daily plan ($doneCount/${reminders.size} done):\n$summary"
                    },
                    actionTag = "DAILY PLAN",
                )
            }
        }

        val parsedReminder = DailyReminderParser.parseAddReminder(trimmed)
        if (parsedReminder != null) {
            val saved = localRepository.saveReminder(
                title = parsedReminder.title,
                timeHour = parsedReminder.hour,
                timeMinute = parsedReminder.minute,
                repeatDaily = parsedReminder.repeatDaily,
                isReminderEnabled = true,
                category = "Routine",
            )
            if (saved != null) {
                DailyReminderScheduler.schedule(context, saved)
                val timeLabel = DailyPlanTimeFormatter.formatTime12Hour(saved.timeHour, saved.timeMinute)
                return CommandHandlingResult.Handled(
                    replyText = if (isHindi) {
                        val repeatText = if (saved.repeatDaily) "रोजाना " else ""
                        "रिमाइंडर सहेजा गया: \"${saved.title}\" (${repeatText}$timeLabel)।"
                    } else {
                        val repeatText = if (saved.repeatDaily) "daily at " else "at "
                        "Reminder saved: \"${saved.title}\" ($repeatText$timeLabel)."
                    },
                    actionTag = "REMINDER",
                )
            }
        }

        if (lower.contains("timer") || lower.contains("टाइमर")) {
            val minutes = Regex("(\\d+)\\s*(min|minute|minutes|मिनट)").find(lower)?.groupValues?.get(1)?.toIntOrNull()
            val seconds = Regex("(\\d+)\\s*(sec|second|seconds|सेकंड)").find(lower)?.groupValues?.get(1)?.toIntOrNull()
            val lengthSeconds = when {
                minutes != null -> minutes * 60
                seconds != null -> seconds
                else -> 300
            }
            val timerIntent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, lengthSeconds)
                putExtra(AlarmClock.EXTRA_MESSAGE, "Arushi Timer")
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return launchIntentSafely(
                intent = timerIntent,
                successMsg = if (isHindi) {
                    "${formatDurationHindi(lengthSeconds)} का टाइमर शुरू करने के लिए घड़ी ऐप खोला जा रहा है।"
                } else {
                    "Opening Clock to start a ${formatDuration(lengthSeconds)} timer."
                },
                fallbackMsg = if (isHindi) {
                    "इस डिवाइस पर टाइमर सेट करने के लिए उपयुक्त घड़ी ऐप नहीं मिला।"
                } else {
                    "No compatible Clock timer app is available on this device."
                },
                actionTag = "TIMER",
            )
        }

        if (lower.contains("alarm") || lower.contains("अलार्म")) {
            val match = Regex("(\\d{1,2})(?::(\\d{2}))?").find(lower)
            val hour = (match?.groupValues?.get(1)?.toIntOrNull() ?: 7).coerceIn(0, 23)
            val minute = (match?.groupValues?.get(2)?.toIntOrNull() ?: 0).coerceIn(0, 59)
            val alarmIntent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                putExtra(AlarmClock.EXTRA_MESSAGE, "Arushi Alarm")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return launchIntentSafely(
                intent = alarmIntent,
                successMsg = if (isHindi) {
                    "%02d:%02d का अलार्म सेट करने के लिए घड़ी ऐप खोला जा रहा है।".format(hour, minute)
                } else {
                    "Opening Clock to set an alarm for %02d:%02d.".format(hour, minute)
                },
                fallbackMsg = if (isHindi) {
                    "इस डिवाइस पर अलार्म सेट करने के लिए घड़ी ऐप उपलब्ध नहीं है।"
                } else {
                    "No compatible Clock alarm app is available on this device."
                },
                actionTag = "ALARM",
            )
        }

        val searchPrefixes = listOf("search for ", "search ", "google ", "look up ", "सर्च करो ", "खोजो ", "गूगल करो ")
        val matchedSearchPrefix = searchPrefixes.firstOrNull { lower.startsWith(it) }
        if (matchedSearchPrefix != null) {
            val query = trimmed.drop(matchedSearchPrefix.length).trim()
            if (query.isNotBlank()) {
                val searchUri = Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
                val browserIntent = Intent(Intent.ACTION_VIEW, searchUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                return launchIntentSafely(
                    intent = browserIntent,
                    successMsg = if (isHindi) {
                        "\"$query\" के लिए वेब खोज खोली जा रही है।"
                    } else {
                        "Opening web search for \"$query\"."
                    },
                    fallbackMsg = if (isHindi) {
                        "वेब खोज के लिए कोई ब्राउज़र ऐप उपलब्ध नहीं है।"
                    } else {
                        "No browser app is available for web search."
                    },
                    actionTag = "WEB SEARCH",
                )
            }
        }

        if (lower.contains("open calculator") || lower == "calculator" || lower.contains("कैलकुलेटर")) {
            val calcIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_CALCULATOR)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return launchIntentSafely(
                intent = calcIntent,
                successMsg = if (isHindi) "कैलकुलेटर खोला जा रहा है।" else "Launching Calculator.",
                fallbackMsg = if (isHindi) "इस डिवाइस पर कैलकुलेटर ऐप नहीं खुल सका।" else "Calculator app could not be opened on this device.",
                actionTag = "APP LAUNCH",
                targetAppLabel = if (isHindi) "कैलकुलेटर" else "Calculator",
            )
        }

        if (lower.contains("open calendar") || lower == "calendar" || lower.contains("कैलेंडर")) {
            val calIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_CALENDAR)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return launchIntentSafely(
                intent = calIntent,
                successMsg = if (isHindi) "कैलेंडर खोला जा रहा है।" else "Launching Calendar.",
                fallbackMsg = if (isHindi) "इस डिवाइस पर कैलेंडर ऐप नहीं खुल सका।" else "Calendar app could not be opened on this device.",
                actionTag = "APP LAUNCH",
                targetAppLabel = if (isHindi) "कैलेंडर" else "Calendar",
            )
        }

        return CommandHandlingResult.NotDeviceCommand
    }

    fun buildOfflineFallbackReply(
        language: AppLanguage,
        includeHeader: Boolean = true,
    ): String {
        return if (language == AppLanguage.HINDI) {
            val prefix = if (includeHeader) "आप अभी ऑफ़लाइन हैं, इसलिए Gemini AI से संपर्क नहीं हो सका। " else ""
            "${prefix}बिना इंटरनेट के भी आप ये कमांड चला सकते हैं: \"फ्लैशलाइट चालू/बंद करो\", \"वाई-फ़ाई खोलो\", \"वॉल्यूम बढ़ाओ/कम करो या 50% करो\", \"म्यूट करो\", \"ब्लूटूथ खोलो\", \"अभी समय क्या है\", \"सिस्टम स्टेटस\", और \"याद रखो...\"।"
        } else {
            val prefix = if (includeHeader) "You're currently offline, so Gemini cloud AI isn't reachable. " else ""
            "${prefix}Offline local controls ready: \"Turn on flashlight\", \"Toggle Wi-Fi\", \"Volume up / down / 50%\", \"Mute audio\", \"Bluetooth settings\", \"What time is it\", \"System status\", and \"Remember ...\" notes."
        }
    }

    private fun handleWifiCommand(
        desiredState: Boolean?,
        language: AppLanguage,
    ): CommandHandlingResult.Handled {
        val isHindi = language == AppLanguage.HINDI
        val currentlyEnabled = runCatching { wifiManager?.isWifiEnabled }.getOrNull()

        val statusHint = when {
            currentlyEnabled == true && desiredState == true -> if (isHindi) {
                "वाई-फ़ाई पहले से चालू है। नेटवर्क बदलने के लिए वाई-फ़ाई नियंत्रण खोला जा रहा है।"
            } else {
                "Wi-Fi is already on. Opening Wi-Fi controls to switch or manage networks."
            }
            currentlyEnabled == false && desiredState == false -> if (isHindi) {
                "वाई-फ़ाई पहले से बंद है। वाई-फ़ाई नियंत्रण पैनल खोला जा रहा है।"
            } else {
                "Wi-Fi is already off. Opening Wi-Fi controls."
            }
            currentlyEnabled == true -> if (isHindi) {
                "वाई-फ़ाई अभी चालू है। बंद करने या बदलने के लिए वाई-फ़ाई पैनल खोला जा रहा है।"
            } else {
                "Wi-Fi is currently on. Opening Android Wi-Fi quick panel so you can toggle it."
            }
            currentlyEnabled == false -> if (isHindi) {
                "वाई-फ़ाई अभी बंद है। चालू करने के लिए वाई-फ़ाई पैनल खोला जा रहा है।"
            } else {
                "Wi-Fi is currently off. Opening Android Wi-Fi quick panel so you can turn it on."
            }
            else -> if (isHindi) {
                "वाई-फ़ाई नियंत्रण पैनल खोला जा रहा है।"
            } else {
                "Opening Android Wi-Fi quick panel."
            }
        }

        val wifiIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        val fallbackSettingsIntent = Intent(Settings.ACTION_WIFI_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val launched = runCatching {
            if (wifiIntent.resolveActivity(context.packageManager) != null) {
                launchActivityInternal(wifiIntent)
                true
            } else if (fallbackSettingsIntent.resolveActivity(context.packageManager) != null) {
                launchActivityInternal(fallbackSettingsIntent)
                true
            } else {
                false
            }
        }.getOrDefault(false)

        return CommandHandlingResult.Handled(
            replyText = if (launched) {
                statusHint
            } else if (isHindi) {
                "इस डिवाइस पर वाई-फ़ाई सेटिंग्स नहीं खुल सकीं।"
            } else {
                "Unable to open Wi-Fi settings on this device."
            },
            actionTag = "WI-FI",
        )
    }

    private fun handleVolumeCommand(
        cmd: OfflineCommand.Volume,
        language: AppLanguage,
    ): CommandHandlingResult.Handled {
        val isHindi = language == AppLanguage.HINDI
        val manager = audioManager
            ?: return CommandHandlingResult.Handled(
                replyText = if (isHindi) "डिवाइस ऑडियो सेवा उपलब्ध नहीं है।" else "Device audio service is unavailable.",
                actionTag = "VOLUME",
            )

        val streamType = when (cmd.stream) {
            VolumeStream.MEDIA -> AudioManager.STREAM_MUSIC
            VolumeStream.ALARM -> AudioManager.STREAM_ALARM
            VolumeStream.RING -> AudioManager.STREAM_RING
            VolumeStream.CALL -> AudioManager.STREAM_VOICE_CALL
        }
        val streamLabelEn = when (cmd.stream) {
            VolumeStream.MEDIA -> "Media volume"
            VolumeStream.ALARM -> "Alarm volume"
            VolumeStream.RING -> "Ring volume"
            VolumeStream.CALL -> "Call volume"
        }
        val streamLabelHi = when (cmd.stream) {
            VolumeStream.MEDIA -> "मीडिया वॉल्यूम"
            VolumeStream.ALARM -> "अलार्म वॉल्यूम"
            VolumeStream.RING -> "रिंग वॉल्यूम"
            VolumeStream.CALL -> "कॉल वॉल्यूम"
        }

        if (cmd.action == VolumeAction.OPEN_PANEL) {
            return openVolumePanel(isHindi, streamLabelEn, streamLabelHi, readStreamPercent(streamType))
        }

        return runCatching {
            val maxVol = manager.getStreamMaxVolume(streamType).coerceAtLeast(1)
            val minVol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                manager.getStreamMinVolume(streamType)
            } else {
                0
            }

            when (cmd.action) {
                VolumeAction.RAISE -> {
                    manager.adjustStreamVolume(streamType, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                }
                VolumeAction.LOWER -> {
                    manager.adjustStreamVolume(streamType, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                }
                VolumeAction.MUTE -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        manager.adjustStreamVolume(streamType, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                    } else {
                        manager.setStreamVolume(streamType, minVol, AudioManager.FLAG_SHOW_UI)
                    }
                }
                VolumeAction.UNMUTE -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        manager.adjustStreamVolume(streamType, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                    } else {
                        val safeRestore = ((maxVol * 0.5f).roundToInt()).coerceIn(minVol, maxVol)
                        manager.setStreamVolume(streamType, safeRestore, AudioManager.FLAG_SHOW_UI)
                    }
                }
                VolumeAction.SET_PERCENT -> {
                    val targetPercent = (cmd.percent ?: 50).coerceIn(0, 100)
                    val targetIndex = (minVol + ((maxVol - minVol) * (targetPercent / 100f)).roundToInt())
                        .coerceIn(minVol, maxVol)
                    manager.setStreamVolume(streamType, targetIndex, AudioManager.FLAG_SHOW_UI)
                }
                VolumeAction.OPEN_PANEL -> Unit
            }

            val updatedPercent = readStreamPercent(streamType)
            val reply = when (cmd.action) {
                VolumeAction.RAISE -> if (isHindi) {
                    "$streamLabelHi बढ़ाकर $updatedPercent% कर दिया गया है।"
                } else {
                    "$streamLabelEn raised to $updatedPercent%."
                }
                VolumeAction.LOWER -> if (isHindi) {
                    "$streamLabelHi कम करके $updatedPercent% कर दिया गया है।"
                } else {
                    "$streamLabelEn lowered to $updatedPercent%."
                }
                VolumeAction.MUTE -> if (isHindi) {
                    "$streamLabelHi म्यूट कर दिया गया है।"
                } else {
                    "$streamLabelEn muted."
                }
                VolumeAction.UNMUTE -> if (isHindi) {
                    "$streamLabelHi अनम्यूट कर दिया गया है ($updatedPercent%)।"
                } else {
                    "$streamLabelEn unmuted ($updatedPercent%)."
                }
                VolumeAction.SET_PERCENT -> if (isHindi) {
                    "$streamLabelHi $updatedPercent% पर सेट किया गया है।"
                } else {
                    "$streamLabelEn set to $updatedPercent%."
                }
                VolumeAction.OPEN_PANEL -> ""
            }
            CommandHandlingResult.Handled(replyText = reply, actionTag = "VOLUME")
        }.getOrElse {
            openVolumePanel(isHindi, streamLabelEn, streamLabelHi, readStreamPercent(streamType))
        }
    }

    private fun openVolumePanel(
        isHindi: Boolean,
        streamLabelEn: String,
        streamLabelHi: String,
        currentPercent: Int,
    ): CommandHandlingResult.Handled {
        val volumeIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_VOLUME).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_SOUND_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return launchIntentSafely(
            intent = volumeIntent,
            successMsg = if (isHindi) {
                "$streamLabelHi अभी $currentPercent% पर है। वॉल्यूम नियंत्रण पैनल खोला जा रहा है।"
            } else {
                "$streamLabelEn is at $currentPercent%. Opening volume controls."
            },
            fallbackMsg = if (isHindi) {
                "$streamLabelHi अभी $currentPercent% पर है।"
            } else {
                "$streamLabelEn is currently at $currentPercent%."
            },
            actionTag = "VOLUME",
        )
    }

    private fun handleBluetoothCommand(language: AppLanguage): CommandHandlingResult.Handled {
        val isHindi = language == AppLanguage.HINDI
        val btIntent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchIntentSafely(
            intent = btIntent,
            successMsg = if (isHindi) {
                "ब्लूटूथ सेटिंग्स खोली जा रही हैं।"
            } else {
                "Opening Bluetooth settings."
            },
            fallbackMsg = if (isHindi) {
                "इस डिवाइस पर ब्लूटूथ सेटिंग्स नहीं खुल सकीं।"
            } else {
                "Bluetooth settings could not be opened on this device."
            },
            actionTag = "BLUETOOTH",
        )
    }

    private fun handleLaunchAppCommand(
        cmd: OfflineCommand.LaunchApp,
        language: AppLanguage,
    ): CommandHandlingResult.Handled {
        val isHindi = language == AppLanguage.HINDI
        val (enName, hiName) = launchAppDisplayNames(cmd.target)
        val displayLabel = if (isHindi) hiName else enName
        val hook = activeLaunchHook

        fun categoryIntents(category: String): List<Intent> = listOf(
            Intent(Intent.ACTION_MAIN).apply { addCategory(category) },
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, category),
        )

        val outcome: AppLaunchOutcome = when (cmd.target) {
            LaunchAppTarget.YOUTUBE -> {
                val searchIntents = if (!cmd.searchQuery.isNullOrBlank()) {
                    val ytSearchUrl = Uri.parse(
                        "https://www.youtube.com/results?search_query=${Uri.encode(cmd.searchQuery)}",
                    )
                    listOf(
                        Intent(Intent.ACTION_VIEW, ytSearchUrl).apply {
                            setPackage("com.google.android.youtube")
                        },
                    )
                } else {
                    emptyList()
                }
                val webFallback = if (!cmd.searchQuery.isNullOrBlank()) {
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(cmd.searchQuery)}"),
                    )
                } else {
                    null
                }
                appLauncher.launchKnownPackages(
                    appLabel = displayLabel,
                    packages = listOf("com.google.android.youtube"),
                    searchOrFallbackIntents = searchIntents,
                    allowWebFallbackIntent = webFallback,
                    onActivityLaunchAttempt = hook,
                )
            }

            LaunchAppTarget.YOUTUBE_MUSIC -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.google.android.apps.youtube.music"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.CHROME -> {
                val searchIntents = if (!cmd.searchQuery.isNullOrBlank()) {
                    val searchUri = Uri.parse("https://www.google.com/search?q=${Uri.encode(cmd.searchQuery)}")
                    listOf(
                        Intent(Intent.ACTION_VIEW, searchUri).apply { setPackage("com.android.chrome") },
                    )
                } else {
                    emptyList()
                }
                val webFallback = if (!cmd.searchQuery.isNullOrBlank()) {
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/search?q=${Uri.encode(cmd.searchQuery)}"),
                    )
                } else {
                    null
                }
                appLauncher.launchKnownPackages(
                    appLabel = displayLabel,
                    packages = listOf("com.android.chrome", "com.chrome.beta"),
                    searchOrFallbackIntents = searchIntents,
                    allowWebFallbackIntent = webFallback,
                    onActivityLaunchAttempt = hook,
                )
            }

            LaunchAppTarget.CAMERA -> appLauncher.launchSystemIntents(
                appLabel = displayLabel,
                intents = AndroidAppLauncher.buildCameraIntents(),
                fallbackPackages = listOf(
                    "com.sec.android.app.camera",
                    "com.vivo.camera",
                    "com.android.camera",
                    "com.android.camera2",
                ),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.MAPS -> {
                val searchIntents = if (!cmd.searchQuery.isNullOrBlank()) {
                    val mapUri = Uri.parse("geo:0,0?q=${Uri.encode(cmd.searchQuery)}")
                    listOf(
                        Intent(Intent.ACTION_VIEW, mapUri).apply {
                            setPackage("com.google.android.apps.maps")
                        },
                        Intent(Intent.ACTION_VIEW, mapUri),
                    )
                } else {
                    emptyList()
                }
                appLauncher.launchKnownPackages(
                    appLabel = displayLabel,
                    packages = listOf("com.google.android.apps.maps"),
                    searchOrFallbackIntents = searchIntents,
                    onActivityLaunchAttempt = hook,
                )
            }

            LaunchAppTarget.WHATSAPP -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.whatsapp", "com.whatsapp.w4b"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.INSTAGRAM -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.instagram.android", "com.instagram.lite"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.FACEBOOK -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.facebook.katana", "com.facebook.lite"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.TELEGRAM -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("org.telegram.messenger"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.GMAIL -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.google.android.gm"),
                searchOrFallbackIntents = categoryIntents(Intent.CATEGORY_APP_EMAIL),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.PLAY_STORE -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.android.vending"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.MESSAGES -> appLauncher.launchSystemIntents(
                appLabel = displayLabel,
                intents = categoryIntents(Intent.CATEGORY_APP_MESSAGING),
                fallbackPackages = listOf("com.google.android.apps.messaging", "com.android.mms"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.CONTACTS -> appLauncher.launchSystemIntents(
                appLabel = displayLabel,
                intents = categoryIntents(Intent.CATEGORY_APP_CONTACTS),
                fallbackPackages = listOf("com.google.android.contacts", "com.android.contacts"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.GALLERY -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf(
                    "com.google.android.apps.photos",
                    "com.vivo.gallery",
                    "com.sec.android.gallery3d",
                    "com.miui.gallery",
                ),
                searchOrFallbackIntents = categoryIntents(Intent.CATEGORY_APP_GALLERY),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.SPOTIFY -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.spotify.music"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.JIOSAAVN -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.jio.media.jiobeats"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.GAANA -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.gaana"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.WYNK -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.bsbportal.music"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.AMAZON_MUSIC -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.amazon.mp3"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.APPLE_MUSIC -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.apple.android.music"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.SNAPCHAT -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.snapchat.android"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.X_TWITTER -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.twitter.android"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.LINKEDIN -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.linkedin.android"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.PHONEPE -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.phonepe.app"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.GPAY -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.google.android.apps.nbu.paisa.user"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.PAYTM -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("net.one97.paytm"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.AMAZON -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("in.amazon.mShop.android.shopping"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.FLIPKART -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.flipkart.android"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.NETFLIX -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.netflix.mediaclient"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.HOTSTAR -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("in.startv.hotstar"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.PRIME_VIDEO -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.amazon.avod.thirdpartyclient"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.SWIGGY -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("in.swiggy.android"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.ZOMATO -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.application.zomato"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.UBER -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.ubercab"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.OLA -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.olacabs.customer"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.FILES -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf(
                    "com.google.android.apps.nbu.files",
                    "com.vivo.filemanager",
                    "com.android.filemanager",
                ),
                searchOrFallbackIntents = categoryIntents(Intent.CATEGORY_APP_FILES),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.PHONE_DIALER -> appLauncher.launchSystemIntents(
                appLabel = displayLabel,
                intents = listOf(Intent(Intent.ACTION_DIAL)),
                fallbackPackages = listOf("com.google.android.dialer", "com.android.dialer"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.CLOCK -> appLauncher.launchSystemIntents(
                appLabel = displayLabel,
                intents = AndroidAppLauncher.buildClockIntents(),
                fallbackPackages = listOf(
                    "com.google.android.deskclock",
                    "com.android.BBKClock",
                    "com.vivo.clock",
                    "com.android.deskclock",
                ),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.CALCULATOR -> appLauncher.launchSystemIntents(
                appLabel = displayLabel,
                intents = categoryIntents(Intent.CATEGORY_APP_CALCULATOR),
                fallbackPackages = listOf(
                    "com.google.android.calculator",
                    "com.android.bbkcalculator",
                    "com.vivo.calculator",
                    "com.sec.android.app.popupcalculator",
                    "com.miui.calculator",
                ),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.CALENDAR -> appLauncher.launchSystemIntents(
                appLabel = displayLabel,
                intents = categoryIntents(Intent.CATEGORY_APP_CALENDAR),
                fallbackPackages = listOf("com.google.android.calendar", "com.bbk.calendar"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.SETTINGS -> appLauncher.launchSystemIntents(
                appLabel = displayLabel,
                intents = AndroidAppLauncher.buildSettingsIntent(),
                fallbackPackages = listOf("com.android.settings"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.DISPLAY_SETTINGS -> appLauncher.launchSystemIntents(
                appLabel = displayLabel,
                intents = listOf(Intent(Settings.ACTION_DISPLAY_SETTINGS)),
                fallbackPackages = listOf("com.android.settings"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.LOCATION_SETTINGS -> appLauncher.launchSystemIntents(
                appLabel = displayLabel,
                intents = listOf(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)),
                fallbackPackages = listOf("com.android.settings"),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.CHATGPT -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("com.openai.chatgpt"),
                allowWebFallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://chatgpt.com")),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.GROQ -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = emptyList(),
                allowWebFallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://groq.com")),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.ELEVENLABS -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("io.elevenlabs.coreapp"),
                allowWebFallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://elevenlabs.io")),
                onActivityLaunchAttempt = hook,
            )

            LaunchAppTarget.MANUS_AI -> appLauncher.launchKnownPackages(
                appLabel = displayLabel,
                packages = listOf("tech.butterfly.app"),
                allowWebFallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://manus.im")),
                onActivityLaunchAttempt = hook,
            )
        }

        val querySuffixEn = cmd.searchQuery?.let { " for \"$it\"" }.orEmpty()
        val querySuffixHi = cmd.searchQuery?.let { " (\"$it\")" }.orEmpty()
        return buildResultFromLaunchOutcome(
            outcome = outcome,
            isHindi = isHindi,
            querySuffixEn = querySuffixEn,
            querySuffixHi = querySuffixHi,
        )
    }

    private fun buildResultFromLaunchOutcome(
        outcome: AppLaunchOutcome,
        isHindi: Boolean,
        querySuffixEn: String = "",
        querySuffixHi: String = "",
    ): CommandHandlingResult.Handled {
        val label = outcome.appLabel
        val reply = when (outcome) {
            is AppLaunchOutcome.LaunchedNative -> {
                if (isHindi) "$label$querySuffixHi चालू हो गया है।"
                else "$label$querySuffixEn is now open."
            }

            is AppLaunchOutcome.LaunchedSystemAction -> {
                if (isHindi) "$label$querySuffixHi खुल गया है।"
                else "$label$querySuffixEn opened."
            }

            is AppLaunchOutcome.OpenedWebFallback -> {
                if (isHindi) "$label ऐप इंस्टॉल नहीं है, इसलिए ब्राउज़र में वेबसाइट खोली गई है।"
                else "$label app is not installed, so the website was opened in your browser."
            }

            is AppLaunchOutcome.NotInstalled -> {
                if (isHindi) "$label इस डिवाइस पर इंस्टॉल नहीं है।"
                else "$label is not installed on this device."
            }

            is AppLaunchOutcome.PermissionOrSecurityError -> {
                if (isHindi) "$label खोलने के लिए सिस्टम अनुमति नहीं मिली: ${outcome.errorMessage}"
                else "Permission denied while opening $label: ${outcome.errorMessage}"
            }

            is AppLaunchOutcome.LaunchFailed -> {
                if (isHindi) "$label नहीं खुल सका: ${outcome.errorMessage}"
                else "Could not open $label: ${outcome.errorMessage}"
            }
        }
        return CommandHandlingResult.Handled(
            replyText = reply,
            actionTag = "APP LAUNCH",
            targetAppLabel = label,
            appLaunchSucceeded = outcome.succeeded,
        )
    }

    private fun handlePlayMusicCommand(
        cmd: OfflineCommand.PlayMusic,
        language: AppLanguage,
    ): CommandHandlingResult.Handled {
        val isHindi = language == AppLanguage.HINDI
        val pm = context.packageManager
        val effectiveQuery = cmd.songQuery?.takeIf { it.isNotBlank() } ?: "latest hindi songs"

        fun mediaSearchIntent(pkg: String? = null): Intent =
            Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                if (pkg != null) setPackage(pkg)
                putExtra(MediaStore.EXTRA_MEDIA_FOCUS, MediaStore.Audio.Media.ENTRY_CONTENT_TYPE)
                putExtra(SearchManager.QUERY, effectiveQuery)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        fun viewUrlIntent(url: String, pkg: String? = null): Intent =
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                if (pkg != null) setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        fun packageIntent(pkg: String): Intent? =
            runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull()?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        val (enLabel, hiLabel, candidateIntents) = when (cmd.appPreference) {
            MusicAppPreference.YOUTUBE -> Triple(
                "YouTube",
                "YouTube",
                listOfNotNull(
                    mediaSearchIntent("com.google.android.youtube"),
                    viewUrlIntent(
                        "https://www.youtube.com/results?search_query=${Uri.encode(if (cmd.songQuery.isNullOrBlank()) "trending songs" else "${cmd.songQuery} song")}",
                        pkg = "com.google.android.youtube",
                    ),
                    packageIntent("com.google.android.youtube"),
                    viewUrlIntent(
                        "https://www.youtube.com/results?search_query=${Uri.encode(if (cmd.songQuery.isNullOrBlank()) "trending songs" else "${cmd.songQuery} song")}",
                    ),
                ),
            )

            MusicAppPreference.YOUTUBE_MUSIC -> Triple(
                "YouTube Music",
                "YouTube Music",
                listOfNotNull(
                    mediaSearchIntent("com.google.android.apps.youtube.music"),
                    packageIntent("com.google.android.apps.youtube.music"),
                    viewUrlIntent("https://music.youtube.com/search?q=${Uri.encode(effectiveQuery)}"),
                ),
            )

            MusicAppPreference.SPOTIFY -> Triple(
                "Spotify",
                "Spotify",
                listOfNotNull(
                    mediaSearchIntent("com.spotify.music"),
                    packageIntent("com.spotify.music"),
                    viewUrlIntent("https://open.spotify.com/search/${Uri.encode(effectiveQuery)}"),
                ),
            )

            MusicAppPreference.JIOSAAVN -> Triple(
                "JioSaavn",
                "JioSaavn",
                listOfNotNull(
                    mediaSearchIntent("com.jio.media.jiobeats"),
                    packageIntent("com.jio.media.jiobeats"),
                    viewUrlIntent("https://www.jiosaavn.com/search/song/${Uri.encode(effectiveQuery)}"),
                ),
            )

            MusicAppPreference.GAANA -> Triple(
                "Gaana",
                "Gaana",
                listOfNotNull(
                    mediaSearchIntent("com.gaana"),
                    packageIntent("com.gaana"),
                    viewUrlIntent("https://gaana.com/search/${Uri.encode(effectiveQuery)}"),
                ),
            )

            MusicAppPreference.WYNK -> Triple(
                "Wynk Music",
                "Wynk Music",
                listOfNotNull(
                    mediaSearchIntent("com.bsbportal.music"),
                    packageIntent("com.bsbportal.music"),
                ),
            )

            MusicAppPreference.AMAZON_MUSIC -> Triple(
                "Amazon Music",
                "Amazon Music",
                listOfNotNull(
                    mediaSearchIntent("com.amazon.mp3"),
                    packageIntent("com.amazon.mp3"),
                ),
            )

            MusicAppPreference.APPLE_MUSIC -> Triple(
                "Apple Music",
                "Apple Music",
                listOfNotNull(
                    mediaSearchIntent("com.apple.android.music"),
                    packageIntent("com.apple.android.music"),
                ),
            )

            MusicAppPreference.DEFAULT_MUSIC_PLAYER -> Triple(
                "music player",
                "म्यूज़िक ऐप",
                listOfNotNull(
                    mediaSearchIntent("com.google.android.apps.youtube.music"),
                    mediaSearchIntent("com.spotify.music"),
                    mediaSearchIntent("com.jio.media.jiobeats"),
                    mediaSearchIntent(null),
                    Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                    mediaSearchIntent("com.google.android.youtube"),
                    viewUrlIntent("https://music.youtube.com/search?q=${Uri.encode(effectiveQuery)}"),
                ),
            )
        }

        val launched = candidateIntents.any { intent ->
            if (intent.resolveActivity(pm) != null) {
                runCatching {
                    launchActivityInternal(intent)
                    true
                }.getOrDefault(false)
            } else {
                false
            }
        }

        val bgNoteHi = if (cmd.inBackground) " (बैकग्राउंड प्लेबैक के लिए)" else ""
        val bgNoteEn = if (cmd.inBackground) " for background playback" else ""
        val songDescHi = cmd.songQuery?.let { "\"$it\" गाना " } ?: "गाना "
        val songDescEn = cmd.songQuery?.let { "\"$it\" " } ?: "music "

        val reply = if (launched) {
            if (isHindi) {
                "$hiLabel पर ${songDescHi}चालू किया जा रहा है$bgNoteHi।"
            } else {
                "Playing ${songDescEn}on $enLabel$bgNoteEn."
            }
        } else {
            if (isHindi) {
                "$hiLabel या म्यूज़िक प्लेयर इस डिवाइस पर उपलब्ध नहीं मिला।"
            } else {
                "Unable to find $enLabel or a compatible music app on this device."
            }
        }

        return CommandHandlingResult.Handled(
            replyText = reply,
            actionTag = "PLAY MUSIC",
        )
    }

    private fun handleMakeCallCommand(
        cmd: OfflineCommand.MakeCall,
        language: AppLanguage,
    ): CommandHandlingResult.Handled {
        val isHindi = language == AppLanguage.HINDI
        val rawTarget = cmd.target?.trim().orEmpty()
        if (rawTarget.isBlank()) {
            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return launchIntentSafely(
                intent = dialIntent,
                successMsg = if (isHindi) {
                    "किसको कॉल लगाना है? कृपया नाम या नंबर बोलें।"
                } else {
                    "Who would you like to call? Please say a contact name or number."
                },
                fallbackMsg = if (isHindi) {
                    "इस डिवाइस पर कोई डायलर ऐप उपलब्ध नहीं है।"
                } else {
                    "No dialer app is available on this device."
                },
                actionTag = "PHONE CALL",
            )
        }

        val hasDigits = rawTarget.count { it.isDigit() } >= 3 && rawTarget.none { it.isLetter() }
        if (hasDigits) {
            val phoneDigits = rawTarget.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
            return placeOrDialCall(
                displayName = phoneDigits,
                phoneNumber = phoneDigits,
                isHindi = isHindi,
            )
        }

        // Contact-name lookup requires READ_CONTACTS permission
        if (!ContactLookupHelper.hasContactsPermission(context)) {
            return CommandHandlingResult.Handled(
                replyText = if (isHindi) {
                    "\"$rawTarget\" को कॉल लगाने के लिए कॉन्टैक्ट्स (Contacts) की अनुमति आवश्यक है। कृपया अनुमति दें।"
                } else {
                    "Contacts permission is needed to find \"$rawTarget\" and place the call. Please grant access."
                },
                actionTag = "PERMISSION NEEDED",
                missingPermission = Manifest.permission.READ_CONTACTS,
            )
        }

        val evaluation = ContactLookupHelper.lookupByName(context, rawTarget)
        val best = evaluation.bestMatch
        if (best != null) {
            return placeOrDialCall(
                displayName = best.displayName,
                phoneNumber = best.phoneNumber,
                isHindi = isHindi,
            )
        }

        if (evaluation.tiedCandidates.isNotEmpty()) {
            val namesList = evaluation.tiedCandidates.joinToString(", ") { it.displayName }
            return CommandHandlingResult.Handled(
                replyText = if (isHindi) {
                    "\"$rawTarget\" नाम से कई संपर्क मिले: $namesList। कृपया पूरा नाम बोलकर कॉल करें।"
                } else {
                    "I found multiple contacts matching \"$rawTarget\": $namesList. Please say the full name to call."
                },
                actionTag = "PHONE CALL",
            )
        }

        return CommandHandlingResult.Handled(
            replyText = if (isHindi) {
                "आपकी कॉन्टैक्ट लिस्ट में \"$rawTarget\" नाम से कोई नंबर नहीं मिला।"
            } else {
                "I couldn't find \"$rawTarget\" in your contacts."
            },
            actionTag = "PHONE CALL",
        )
    }

    @SuppressLint("MissingPermission")
    private fun placeOrDialCall(
        displayName: String,
        phoneNumber: String,
        isHindi: Boolean,
    ): CommandHandlingResult.Handled {
        val encodedUri = Uri.fromParts("tel", phoneNumber, null)
        val canDirectCall = ContactLookupHelper.hasCallPhonePermission(context)
        val label = if (displayName == phoneNumber) phoneNumber else "$displayName ($phoneNumber)"

        if (canDirectCall) {
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            val placedViaTelecom = if (telecomManager != null) {
                runCatching {
                    telecomManager.placeCall(encodedUri, Bundle())
                    true
                }.getOrDefault(false)
            } else {
                false
            }
            if (placedViaTelecom) {
                return CommandHandlingResult.Handled(
                    replyText = if (isHindi) {
                        "$label को कॉल लगाया जा रहा है।"
                    } else {
                        "Calling $label."
                    },
                    actionTag = "PHONE CALL",
                )
            }

            val callIntent = Intent(Intent.ACTION_CALL, encodedUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (callIntent.resolveActivity(context.packageManager) != null) {
                val called = runCatching {
                    launchActivityInternal(callIntent)
                    true
                }.getOrDefault(false)
                if (called) {
                    return CommandHandlingResult.Handled(
                        replyText = if (isHindi) {
                            "$label को कॉल लगाया जा रहा है।"
                        } else {
                            "Calling $label."
                        },
                        actionTag = "PHONE CALL",
                    )
                }
            }
        }

        val dialIntent = Intent(Intent.ACTION_DIAL, encodedUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchIntentSafely(
            intent = dialIntent,
            successMsg = if (isHindi) {
                "$label के लिए फ़ोन डायलर खोला जा रहा है।"
            } else {
                "Opening dialer for $label."
            },
            fallbackMsg = if (isHindi) {
                "इस डिवाइस पर कोई डायलर ऐप उपलब्ध नहीं है।"
            } else {
                "No dialer app is available on this device."
            },
            actionTag = "PHONE CALL",
        )
    }

    private fun handleSendMessageCommand(
        cmd: OfflineCommand.SendMessage,
        language: AppLanguage,
    ): CommandHandlingResult.Handled {
        val isHindi = language == AppLanguage.HINDI
        val pm = context.packageManager
        val rawBody = cmd.messageBody.orEmpty()
        val rawDigits = cmd.recipient?.filter { it.isDigit() }.orEmpty()
        val resolvedContact = if (rawDigits.length < 7 && !cmd.recipient.isNullOrBlank() && ContactLookupHelper.hasContactsPermission(context)) {
            ContactLookupHelper.lookupByName(context, cmd.recipient).bestMatch
        } else {
            null
        }
        val effectiveRecipientLabel = resolvedContact?.displayName ?: cmd.recipient
        val digits = (resolvedContact?.phoneNumber ?: cmd.recipient)?.filter { it.isDigit() }.orEmpty()
        val hasPhone = digits.length >= 7

        fun packageIntent(pkg: String): Intent? =
            runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull()?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        fun sendTextIntent(pkg: String?, text: String): Intent =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                if (pkg != null) setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        val (enChannel, hiChannel, candidateIntents) = when (cmd.channel) {
            MessageChannel.WHATSAPP -> {
                val intents = buildList {
                    if (hasPhone) {
                        val waNumber = if (digits.length == 10) "91$digits" else digits
                        val waUrl = "https://api.whatsapp.com/send?phone=$waNumber&text=${Uri.encode(rawBody)}"
                        add(
                            Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
                                setPackage("com.whatsapp")
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            },
                        )
                        add(
                            Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
                                setPackage("com.whatsapp.w4b")
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            },
                        )
                        add(
                            Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            },
                        )
                    } else if (rawBody.isNotBlank()) {
                        add(sendTextIntent("com.whatsapp", rawBody))
                        add(sendTextIntent("com.whatsapp.w4b", rawBody))
                    }
                    packageIntent("com.whatsapp")?.let(::add)
                    packageIntent("com.whatsapp.w4b")?.let(::add)
                    if (rawBody.isNotBlank()) {
                        add(sendTextIntent(null, rawBody))
                    }
                }
                Triple("WhatsApp", "WhatsApp", intents)
            }

            MessageChannel.TELEGRAM -> {
                val intents = buildList {
                    if (rawBody.isNotBlank()) {
                        add(sendTextIntent("org.telegram.messenger", rawBody))
                    }
                    packageIntent("org.telegram.messenger")?.let(::add)
                }
                Triple("Telegram", "Telegram", intents)
            }

            MessageChannel.INSTAGRAM -> {
                val intents = buildList {
                    if (rawBody.isNotBlank()) {
                        add(sendTextIntent("com.instagram.android", rawBody))
                    }
                    packageIntent("com.instagram.android")?.let(::add)
                }
                Triple("Instagram", "Instagram", intents)
            }

            MessageChannel.SMS,
            MessageChannel.GENERIC -> {
                val targetNumber = if (hasPhone) {
                    cmd.recipient?.filter { it.isDigit() || it == '+' }.orEmpty()
                } else {
                    ""
                }
                val smsUri = Uri.parse("smsto:${Uri.encode(targetNumber)}")
                val intents = buildList {
                    add(
                        Intent(Intent.ACTION_SENDTO, smsUri).apply {
                            if (rawBody.isNotBlank()) {
                                putExtra("sms_body", rawBody)
                            }
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        },
                    )
                    if (rawBody.isNotBlank()) {
                        add(sendTextIntent(null, rawBody))
                    }
                    add(
                        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        },
                    )
                }
                Triple("Messages", "मैसेज ऐप", intents)
            }
        }

        val launched = candidateIntents.any { intent ->
            if (intent.resolveActivity(pm) != null) {
                runCatching {
                    launchActivityInternal(intent)
                    true
                }.getOrDefault(false)
            } else {
                false
            }
        }

        val recipientDescHi = effectiveRecipientLabel?.let { "$it के लिए " }.orEmpty()
        val recipientDescEn = effectiveRecipientLabel?.let { " to $it" }.orEmpty()
        val bodyDescHi = cmd.messageBody?.let { "संदेश \"$it\" के साथ " }.orEmpty()
        val bodyDescEn = cmd.messageBody?.let { " with \"$it\"" }.orEmpty()

        val reply = if (launched) {
            if (isHindi) {
                "$recipientDescHi$hiChannel पर ${bodyDescHi}मैसेज तैयार करके खोला जा रहा है।"
            } else {
                "Opening $enChannel to send a message$recipientDescEn$bodyDescEn."
            }
        } else {
            if (isHindi) {
                "$hiChannel इस डिवाइस पर उपलब्ध नहीं मिला।"
            } else {
                "$enChannel could not be opened on this device."
            }
        }

        return CommandHandlingResult.Handled(
            replyText = reply,
            actionTag = "MESSAGE",
        )
    }

    private fun handleLaunchDynamicAppCommand(
        cmd: OfflineCommand.LaunchDynamicApp,
        language: AppLanguage,
    ): CommandHandlingResult.Handled {
        val outcome = appLauncher.launchBySpokenName(
            spokenAppName = cmd.appName,
            onActivityLaunchAttempt = activeLaunchHook,
        )
        return buildResultFromLaunchOutcome(
            outcome = outcome,
            isHindi = language == AppLanguage.HINDI,
        )
    }

    private fun launchIntentSafely(
        intent: Intent,
        successMsg: String,
        fallbackMsg: String,
        actionTag: String,
        targetAppLabel: String? = null,
    ): CommandHandlingResult.Handled {
        val resolvedPkg = appLauncher.resolveComponentSafely(intent)
        return if (resolvedPkg != null) {
            try {
                launchActivityInternal(intent)
                Log.i(DEVICE_ENGINE_TAG, "Launched intent action=${intent.action} pkg=$resolvedPkg tag=$actionTag")
                CommandHandlingResult.Handled(
                    replyText = successMsg,
                    actionTag = actionTag,
                    targetAppLabel = targetAppLabel,
                    appLaunchSucceeded = if (targetAppLabel != null) true else null,
                )
            } catch (e: SecurityException) {
                Log.e(DEVICE_ENGINE_TAG, "SecurityException launching action=${intent.action} pkg=$resolvedPkg", e)
                val detail = e.localizedMessage ?: fallbackMsg
                CommandHandlingResult.Handled(
                    replyText = "$fallbackMsg ($detail)",
                    actionTag = actionTag,
                    targetAppLabel = targetAppLabel,
                    appLaunchSucceeded = if (targetAppLabel != null) false else null,
                )
            } catch (e: Exception) {
                Log.e(DEVICE_ENGINE_TAG, "Failed launching action=${intent.action} pkg=$resolvedPkg", e)
                CommandHandlingResult.Handled(
                    replyText = fallbackMsg,
                    actionTag = actionTag,
                    targetAppLabel = targetAppLabel,
                    appLaunchSucceeded = if (targetAppLabel != null) false else null,
                )
            }
        } else {
            Log.w(DEVICE_ENGINE_TAG, "No activity resolved for action=${intent.action} tag=$actionTag")
            CommandHandlingResult.Handled(
                replyText = fallbackMsg,
                actionTag = actionTag,
                targetAppLabel = targetAppLabel,
                appLaunchSucceeded = if (targetAppLabel != null) false else null,
            )
        }
    }

    private fun formatDuration(totalSeconds: Int): String {
        val mins = totalSeconds / 60
        val secs = totalSeconds % 60
        return when {
            mins > 0 && secs > 0 -> "$mins minute $secs second"
            mins > 0 -> "$mins minute"
            else -> "$secs second"
        }
    }

    private fun formatDurationHindi(totalSeconds: Int): String {
        val mins = totalSeconds / 60
        val secs = totalSeconds % 60
        return when {
            mins > 0 && secs > 0 -> "$mins मिनट $secs सेकंड"
            mins > 0 -> "$mins मिनट"
            else -> "$secs सेकंड"
        }
    }
}
