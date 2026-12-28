package com.example.device

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.DailyReminderEntity
import java.util.Calendar
import java.util.Locale

data class ParsedReminderRequest(
    val title: String,
    val hour: Int,
    val minute: Int,
    val repeatDaily: Boolean,
)

object DailyPlanTimeFormatter {
    fun formatTime12Hour(hour: Int, minute: Int): String {
        val h24 = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val period = if (h24 >= 12) "PM" else "AM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.US, "%d:%02d %s", h12, m, period)
    }

    fun nextTriggerMillis(hour: Int, minute: Int, nowMs: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowMs + 1_000L) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }
}

object DailyReminderParser {
    private val TIME_REGEX = Regex(
        """(?<!\d)(\d{1,2})(?::(\d{2}))?\s*(am|pm|a\.m\.|p\.m\.|बजे)?(?=$|\s|[,.;:!?।])""",
        RegexOption.IGNORE_CASE,
    )

    fun isShowPlanQuery(rawInput: String): Boolean {
        val lower = rawInput.trim().lowercase(Locale.ROOT)
        return listOf(
            "show my daily plan",
            "what is my daily plan",
            "what's my daily plan",
            "my daily plan",
            "show reminders",
            "list reminders",
            "my reminders",
            "today's plan",
            "todays plan",
            "आज का प्लान",
            "मेरा प्लान",
            "डेली प्लान",
            "मेरे रिमाइंडर",
            "रिमाइंडर दिखाओ",
            "रिमाइंडर बताओ",
        ).any { lower.contains(it) }
    }

    fun parseAddReminder(rawInput: String): ParsedReminderRequest? {
        val trimmed = rawInput.trim()
        val lower = trimmed.lowercase(Locale.ROOT)
        val triggers = listOf(
            "remind me to ",
            "remind me about ",
            "remind me ",
            "add reminder ",
            "set a reminder to ",
            "set reminder to ",
            "set a reminder for ",
            "set reminder ",
            "add to my daily plan ",
            "daily plan ",
            "रिमाइंडर लगाओ",
            "रिमाइंडर सेट करो",
            "रिमाइंडर जोड़ो",
            "याद दिलाना",
            "याद दिलाओ",
            "प्लान में जोड़ो",
        )
        if (triggers.none { lower.contains(it) }) return null

        val isDaily = lower.contains("every day") ||
            lower.contains("everyday") ||
            lower.contains("daily") ||
            lower.contains("रोज") ||
            lower.contains("डेली") ||
            lower.contains("प्रतिदिन")

        val isMorningHint = lower.contains("morning") || lower.contains("सुबह")
        val isEveningHint = lower.contains("evening") || lower.contains("afternoon") ||
            lower.contains("night") || lower.contains("शाम") || lower.contains("दोपहर") || lower.contains("रात")

        val timeMatch = TIME_REGEX.findAll(trimmed).firstOrNull { match ->
            val hasMarker = match.groupValues[2].isNotBlank() ||
                match.groupValues[3].isNotBlank() ||
                lower.contains("at ${match.groupValues[1]}")
            val h = match.groupValues[1].toIntOrNull() ?: return@firstOrNull false
            hasMarker && h in 0..23
        }

        val parsedHour: Int
        val parsedMinute: Int
        if (timeMatch != null) {
            var h = timeMatch.groupValues[1].toIntOrNull() ?: 9
            val m = (timeMatch.groupValues[2].toIntOrNull() ?: 0).coerceIn(0, 59)
            val marker = timeMatch.groupValues[3].lowercase(Locale.ROOT)
            when {
                marker.startsWith("p") && h in 1..11 -> h += 12
                marker.startsWith("a") && h == 12 -> h = 0
                isEveningHint && h in 1..11 && !marker.startsWith("a") -> h += 12
                isMorningHint && h == 12 && !marker.startsWith("p") -> h = 0
            }
            parsedHour = h.coerceIn(0, 23)
            parsedMinute = m
        } else {
            parsedHour = when {
                isMorningHint -> 8
                isEveningHint -> 18
                else -> 9
            }
            parsedMinute = 0
        }

        var working = if (timeMatch != null) {
            trimmed.removeRange(timeMatch.range)
        } else {
            trimmed
        }

        val stripPatterns = listOf(
            Regex("""^(?:hey\s+\w+,?\s*)?(?:please\s+)?(?:set\s+(?:a\s+)?reminder(?:\s+(?:to|for|about))?|add\s+(?:a\s+)?reminder(?:\s+(?:to|for|about))?|remind\s+me(?:\s+(?:to|about|for))?|add\s+to\s+(?:my\s+)?daily\s+plan)\s*""", RegexOption.IGNORE_CASE),
            Regex("""\s*(?:at|for|by|on)\s*$""", RegexOption.IGNORE_CASE),
            Regex("""\s*(?:every\s*day|everyday|daily|in\s+the\s+morning|in\s+the\s+evening|tonight|today)\s*""", RegexOption.IGNORE_CASE),
            Regex("""(?:सुबह|शाम|दोपहर|रात|रोज़|रोज|डेली|प्रतिदिन|को|का|की|के|लिए|पर|में)?\s*(?:रिमाइंडर\s*(?:लगाओ|सेट\s*करो|जोड़ो|बनाओ)?|याद\s*(?:दिलाओ|दिलाना)|प्लान\s*में\s*जोड़ो)"""),
            Regex("""^\s*(?:सुबह|शाम|दोपहर|रात|रोज़|रोज|डेली|प्रतिदिन|बजे|at|for|to)\s+""", RegexOption.IGNORE_CASE),
        )
        repeat(2) {
            stripPatterns.forEach { regex ->
                working = working.replace(regex, " ").trim()
            }
        }
        working = working
            .replace(Regex("""\s+"""), " ")
            .trim(' ', ',', '.', '!', '?', ':', ';', '-', '।')

        val title = working.ifBlank { return null }
            .replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString() }
        return ParsedReminderRequest(
            title = title.take(80),
            hour = parsedHour,
            minute = parsedMinute,
            repeatDaily = isDaily || lower.contains("plan") || lower.contains("प्लान"),
        )
    }
}

object DailyReminderScheduler {
    const val CHANNEL_ID = "arushi_daily_reminders"
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_REMINDER_TITLE = "extra_reminder_title"
    const val EXTRA_REMINDER_HOUR = "extra_reminder_hour"
    const val EXTRA_REMINDER_MINUTE = "extra_reminder_minute"
    const val EXTRA_REMINDER_REPEAT_DAILY = "extra_reminder_repeat_daily"
    const val EXTRA_REMINDER_CATEGORY = "extra_reminder_category"

    private const val REQUEST_CODE_OFFSET = 41_000

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.daily_plan_notif_channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.daily_plan_notif_channel_desc)
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun schedule(context: Context, reminder: DailyReminderEntity) {
        if (reminder.id <= 0L) return
        if (!reminder.isReminderEnabled || (reminder.isCompleted && !reminder.repeatDaily)) {
            cancel(context, reminder.id)
            return
        }
        runCatching {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            ensureChannel(context)
            val pendingIntent = buildPendingIntent(context, reminder)
            val triggerAtMs = DailyPlanTimeFormatter.nextTriggerMillis(reminder.timeHour, reminder.timeMinute)
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMs,
                pendingIntent,
            )
        }
    }

    fun cancel(context: Context, reminderId: Long) {
        if (reminderId <= 0L) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, DailyReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_OFFSET + (reminderId % 10_000).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        runCatching { alarmManager.cancel(pendingIntent) }
    }

    private fun buildPendingIntent(context: Context, reminder: DailyReminderEntity): PendingIntent {
        val intent = Intent(context, DailyReminderReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_ID, reminder.id)
            putExtra(EXTRA_REMINDER_TITLE, reminder.title)
            putExtra(EXTRA_REMINDER_HOUR, reminder.timeHour)
            putExtra(EXTRA_REMINDER_MINUTE, reminder.timeMinute)
            putExtra(EXTRA_REMINDER_REPEAT_DAILY, reminder.repeatDaily)
            putExtra(EXTRA_REMINDER_CATEGORY, reminder.category)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_OFFSET + (reminder.id % 10_000).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

class DailyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(DailyReminderScheduler.EXTRA_REMINDER_ID, 0L)
        val title = intent.getStringExtra(DailyReminderScheduler.EXTRA_REMINDER_TITLE)
            ?.takeIf { it.isNotBlank() } ?: return
        val hour = intent.getIntExtra(DailyReminderScheduler.EXTRA_REMINDER_HOUR, 9)
        val minute = intent.getIntExtra(DailyReminderScheduler.EXTRA_REMINDER_MINUTE, 0)
        val repeatDaily = intent.getBooleanExtra(DailyReminderScheduler.EXTRA_REMINDER_REPEAT_DAILY, true)
        val category = intent.getStringExtra(DailyReminderScheduler.EXTRA_REMINDER_CATEGORY).orEmpty()

        DailyReminderScheduler.ensureChannel(context)

        val canPost = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

        if (canPost) {
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                (id % 10_000).toInt() + 51_000,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val timeLabel = DailyPlanTimeFormatter.formatTime12Hour(hour, minute)
            val body = if (category.isNotBlank()) "$timeLabel · $category" else timeLabel
            val notification = NotificationCompat.Builder(context, DailyReminderScheduler.CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(contentIntent)
                .build()
            runCatching {
                NotificationManagerCompat.from(context).notify(
                    (id % 10_000).toInt() + 61_000,
                    notification,
                )
            }
        }

        if (repeatDaily && id > 0L) {
            DailyReminderScheduler.schedule(
                context = context,
                reminder = DailyReminderEntity(
                    id = id,
                    title = title,
                    timeHour = hour,
                    timeMinute = minute,
                    isCompleted = false,
                    isReminderEnabled = true,
                    repeatDaily = true,
                    category = category.ifBlank { "Routine" },
                ),
            )
        }
    }
}
