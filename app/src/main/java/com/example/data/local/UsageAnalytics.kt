package com.example.data.local

import androidx.annotation.StringRes
import com.example.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class AnalyticsInputFilter {
    ALL,
    VOICE_ONLY,
}

enum class QueryTopic(
    val displayName: String,
    @StringRes val labelRes: Int,
) {
    WEATHER_BRIEFING("Weather & Briefing", R.string.topic_weather_briefing),
    DEVICE_CONTROL("Device Control", R.string.topic_device_control),
    TIMERS_TIME("Timers & Time", R.string.topic_timers_time),
    NOTES_MEMORY("Notes & Memory", R.string.topic_notes_memory),
    WEB_SEARCH("Web & Search", R.string.topic_web_search),
    GENERAL_AI("General AI Q&A", R.string.topic_general_ai),
}

data class DailyCommandMetric(
    val dayStartMs: Long,
    val dayLabel: String,
    val fullDateLabel: String,
    val voiceCount: Int,
    val textCount: Int,
) {
    val totalCount: Int
        get() = voiceCount + textCount
}

data class TopicMetric(
    val topic: QueryTopic,
    val count: Int,
    val sharePercent: Float,
)

data class DailyLatencyMetric(
    val dayStartMs: Long,
    val dayLabel: String,
    val fullDateLabel: String,
    val avgLatencyMs: Long?,
    val minLatencyMs: Long?,
    val maxLatencyMs: Long?,
    val sampleCount: Int,
)

enum class TimeOfDaySlot(@StringRes val labelRes: Int) {
    MORNING(R.string.analytics_slot_morning),
    AFTERNOON(R.string.analytics_slot_afternoon),
    EVENING(R.string.analytics_slot_evening),
    NIGHT(R.string.analytics_slot_night),
}

data class TopCommandMetric(
    val displayCommand: String,
    val count: Int,
    val voiceCount: Int,
    val topic: QueryTopic,
)

data class TimeOfDayMetric(
    val slot: TimeOfDaySlot,
    val count: Int,
    val sharePercent: Float,
)

data class WeeklyUsageAnalytics(
    val totalCommands: Int,
    val voiceCommands: Int,
    val textCommands: Int,
    val voiceSharePercent: Int,
    val totalResponses: Int,
    val avgResponseTimeMs: Long?,
    val fastestResponseTimeMs: Long?,
    val slowestResponseTimeMs: Long?,
    val topTopic: QueryTopic?,
    val peakDay: DailyCommandMetric?,
    val dailyCommands: List<DailyCommandMetric>,
    val topics: List<TopicMetric>,
    val dailyLatency: List<DailyLatencyMetric>,
    val topCommands: List<TopCommandMetric>,
    val timeOfDayActivity: List<TimeOfDayMetric>,
)

object UsageAnalyticsCalculator {

    private const val MAX_FALLBACK_PAIR_LATENCY_MS = 120_000L

    private data class CommandAggregate(
        var latestDisplayText: String,
        var totalCount: Int,
        var voiceCount: Int,
        var topic: QueryTopic,
    )

    fun computeWeeklyAnalytics(
        messages: List<ChatMessageEntity>,
        inputFilter: AnalyticsInputFilter = AnalyticsInputFilter.ALL,
        nowMs: Long = System.currentTimeMillis(),
        todayLabel: String = "Today",
    ): WeeklyUsageAnalytics {
        val dayBuckets = buildPastSevenDayBuckets(nowMs, todayLabel)
        val windowStartMs = dayBuckets.first().dayStartMs
        val windowEndMs = dayBuckets.last().dayEndMs

        val chronological = messages
            .filter { it.timestamp in windowStartMs..windowEndMs }
            .sortedWith(compareBy<ChatMessageEntity> { it.timestamp }.thenBy { it.id })

        val voicePerDay = IntArray(dayBuckets.size)
        val textPerDay = IntArray(dayBuckets.size)
        val latencyPerDay = Array(dayBuckets.size) { mutableListOf<Long>() }
        val topicCounts = mutableMapOf<QueryTopic, Int>()
        val timeOfDayCounts = mutableMapOf<TimeOfDaySlot, Int>()
        val commandAggregates = linkedMapOf<String, CommandAggregate>()
        val hourCal = Calendar.getInstance()

        var lastUserCommand: ChatMessageEntity? = null
        var lastUserCommandWasPaired = false

        chronological.forEach { msg ->
            val dayIndex = findDayIndex(dayBuckets, msg.timestamp)
            if (dayIndex < 0) return@forEach

            when (msg.role) {
                MessageRole.USER -> {
                    val isVoice = msg.actionTag.equals("VOICE", ignoreCase = true)
                    if (inputFilter == AnalyticsInputFilter.ALL || isVoice) {
                        if (isVoice) {
                            voicePerDay[dayIndex]++
                        } else {
                            textPerDay[dayIndex]++
                        }

                        hourCal.timeInMillis = msg.timestamp
                        val slot = slotForHour(hourCal.get(Calendar.HOUR_OF_DAY))
                        timeOfDayCounts[slot] = (timeOfDayCounts[slot] ?: 0) + 1

                        val cleanText = msg.text.trim()
                        val normalizedKey = normalizeCommandKey(cleanText)
                        if (normalizedKey.isNotEmpty()) {
                            val existing = commandAggregates[normalizedKey]
                            if (existing == null) {
                                commandAggregates[normalizedKey] = CommandAggregate(
                                    latestDisplayText = cleanText,
                                    totalCount = 1,
                                    voiceCount = if (isVoice) 1 else 0,
                                    topic = classifyTopic(cleanText, null),
                                )
                            } else {
                                existing.latestDisplayText = cleanText
                                existing.totalCount += 1
                                if (isVoice) existing.voiceCount += 1
                            }
                        }
                    }
                    lastUserCommand = msg
                    lastUserCommandWasPaired = false
                }

                MessageRole.ARUSHI -> {
                    val pairedUser = if (!lastUserCommandWasPaired) lastUserCommand else null
                    val belongsToVoice = pairedUser?.actionTag.equals("VOICE", ignoreCase = true)

                    if (pairedUser != null) {
                        lastUserCommandWasPaired = true
                    }

                    val includeEntry = when (inputFilter) {
                        AnalyticsInputFilter.ALL -> true
                        AnalyticsInputFilter.VOICE_ONLY -> belongsToVoice
                    }

                    if (!includeEntry) return@forEach

                    if (pairedUser != null) {
                        val topic = classifyTopic(pairedUser.text, msg)
                        topicCounts[topic] = (topicCounts[topic] ?: 0) + 1
                        val key = normalizeCommandKey(pairedUser.text.trim())
                        commandAggregates[key]?.topic = topic
                    } else if (msg.source == ResponseSource.DEVICE_ACTION) {
                        // Quick hardware toggle triggered without a USER message
                        textPerDay[dayIndex]++
                        val topic = classifyTopic(msg.text, msg)
                        topicCounts[topic] = (topicCounts[topic] ?: 0) + 1
                        hourCal.timeInMillis = msg.timestamp
                        val slot = slotForHour(hourCal.get(Calendar.HOUR_OF_DAY))
                        timeOfDayCounts[slot] = (timeOfDayCounts[slot] ?: 0) + 1
                    }

                    val latencyMs = resolveLatencyMs(msg, pairedUser)
                    if (latencyMs != null) {
                        latencyPerDay[dayIndex].add(latencyMs)
                    }
                }
            }
        }

        // Include trailing USER message that didn't get an ARUSHI reply yet in topic classification
        if (lastUserCommand != null && !lastUserCommandWasPaired) {
            val user = lastUserCommand!!
            val isVoice = user.actionTag.equals("VOICE", ignoreCase = true)
            if (inputFilter == AnalyticsInputFilter.ALL || isVoice) {
                val topic = classifyTopic(user.text, null)
                topicCounts[topic] = (topicCounts[topic] ?: 0) + 1
            }
        }

        val dailyCommands = dayBuckets.mapIndexed { index, bucket ->
            DailyCommandMetric(
                dayStartMs = bucket.dayStartMs,
                dayLabel = bucket.dayLabel,
                fullDateLabel = bucket.fullDateLabel,
                voiceCount = voicePerDay[index],
                textCount = textPerDay[index],
            )
        }

        val dailyLatency = dayBuckets.mapIndexed { index, bucket ->
            val samples = latencyPerDay[index]
            DailyLatencyMetric(
                dayStartMs = bucket.dayStartMs,
                dayLabel = bucket.dayLabel,
                fullDateLabel = bucket.fullDateLabel,
                avgLatencyMs = if (samples.isEmpty()) null else samples.average().toLong(),
                minLatencyMs = samples.minOrNull(),
                maxLatencyMs = samples.maxOrNull(),
                sampleCount = samples.size,
            )
        }

        val totalVoice = dailyCommands.sumOf { it.voiceCount }
        val totalText = dailyCommands.sumOf { it.textCount }
        val totalCommands = totalVoice + totalText
        val voiceSharePercent = if (totalCommands > 0) {
            ((totalVoice * 100f) / totalCommands).toInt().coerceIn(0, 100)
        } else {
            0
        }

        val allLatencies = latencyPerDay.flatMap { it }
        val avgResponseTimeMs = if (allLatencies.isEmpty()) null else allLatencies.average().toLong()
        val fastestResponseTimeMs = allLatencies.minOrNull()
        val slowestResponseTimeMs = allLatencies.maxOrNull()

        val totalTopicSamples = topicCounts.values.sum()
        val topicMetrics = topicCounts.entries
            .filter { it.value > 0 }
            .sortedByDescending { it.value }
            .map { (topic, count) ->
                TopicMetric(
                    topic = topic,
                    count = count,
                    sharePercent = if (totalTopicSamples > 0) {
                        (count * 100f) / totalTopicSamples
                    } else {
                        0f
                    },
                )
            }

        val topCommands = commandAggregates.values
            .sortedWith(compareByDescending<CommandAggregate> { it.totalCount }.thenByDescending { it.voiceCount })
            .take(5)
            .map { agg ->
                TopCommandMetric(
                    displayCommand = agg.latestDisplayText,
                    count = agg.totalCount,
                    voiceCount = agg.voiceCount,
                    topic = agg.topic,
                )
            }

        val totalRhythmCount = timeOfDayCounts.values.sum()
        val timeOfDayActivity = TimeOfDaySlot.entries.map { slot ->
            val count = timeOfDayCounts[slot] ?: 0
            TimeOfDayMetric(
                slot = slot,
                count = count,
                sharePercent = if (totalRhythmCount > 0) (count * 100f) / totalRhythmCount else 0f,
            )
        }

        val peakDay = dailyCommands.filter { it.totalCount > 0 }.maxByOrNull { it.totalCount }

        return WeeklyUsageAnalytics(
            totalCommands = totalCommands,
            voiceCommands = totalVoice,
            textCommands = totalText,
            voiceSharePercent = voiceSharePercent,
            totalResponses = allLatencies.size,
            avgResponseTimeMs = avgResponseTimeMs,
            fastestResponseTimeMs = fastestResponseTimeMs,
            slowestResponseTimeMs = slowestResponseTimeMs,
            topTopic = topicMetrics.firstOrNull()?.topic,
            peakDay = peakDay,
            dailyCommands = dailyCommands,
            topics = topicMetrics,
            dailyLatency = dailyLatency,
            topCommands = topCommands,
            timeOfDayActivity = timeOfDayActivity,
        )
    }

    private fun slotForHour(hourOfDay: Int): TimeOfDaySlot = when (hourOfDay) {
        in 5..11 -> TimeOfDaySlot.MORNING
        in 12..16 -> TimeOfDaySlot.AFTERNOON
        in 17..21 -> TimeOfDaySlot.EVENING
        else -> TimeOfDaySlot.NIGHT
    }

    private fun normalizeCommandKey(raw: String): String =
        raw.lowercase(Locale.getDefault())
            .replace(Regex("[\\p{Punct}]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun classifyTopic(queryText: String, pairedReply: ChatMessageEntity? = null): QueryTopic {
        val tag = pairedReply?.actionTag?.uppercase(Locale.US).orEmpty()
        when {
            "FLASHLIGHT" in tag || "DIAGNOSTICS" in tag || "VOICE CONTROL" in tag ||
                "WI-FI" in tag || "VOLUME" in tag || "BLUETOOTH" in tag ||
                "OFFLINE" in tag || "HARDWARE" in tag || "BIOMETRIC" in tag ->
                return QueryTopic.DEVICE_CONTROL
            "TIMER" in tag || "TIME" in tag ->
                return QueryTopic.TIMERS_TIME
            "MEMORY" in tag || "NOTE" in tag ->
                return QueryTopic.NOTES_MEMORY
            "SEARCH" in tag ->
                return QueryTopic.WEB_SEARCH
        }

        val lower = queryText.lowercase(Locale.US)
        return when {
            lower.containsAny(
                "weather", "forecast", "temperature", "rain", "climate",
                "briefing", "daily briefing", "headlines", "news",
                "मौसम", "तापमान", "बारिश", "ब्रीफिंग", "समाचार",
            ) -> QueryTopic.WEATHER_BRIEFING

            lower.containsAny(
                "flashlight", "torch", "system status", "diagnostics", "battery",
                "wifi", "wi-fi", "wi fi", "network", "bluetooth", "charging", "stop listening",
                "hands free", "device status", "volume", "mute", "unmute", "louder", "quieter",
                "offline commands", "offline help",
                "टॉर्च", "फ्लैशलाइट", "बत्ती", "बैटरी", "सिस्टम", "नेटवर्क", "डिवाइस",
                "वाईफाई", "वाई-फ़ाई", "वाइफाई", "वॉल्यूम", "वोल्यूम", "म्यूट", "अनम्यूट",
                "आवाज़", "आवाज", "ब्लूटूथ", "ऑफलाइन",
            ) -> QueryTopic.DEVICE_CONTROL

            lower.containsAny(
                "timer", "alarm", "countdown", "what time", "time is it",
                "what date", "today's date", "day is it", "clock",
                "टाइमर", "अलार्म", "समय", "तारीख", "कितने बजे",
            ) -> QueryTopic.TIMERS_TIME

            lower.containsAny(
                "remember", "note", "notes", "memo", "remind me", "my notes",
                "save this", "recall",
                "याद रख", "नोट", "मेमोरी",
            ) -> QueryTopic.NOTES_MEMORY

            lower.containsAny(
                "search for", "search ", "look up", "google ", "find online",
                "खोज", "सर्च", "गूगल",
            ) -> QueryTopic.WEB_SEARCH

            else -> QueryTopic.GENERAL_AI
        }
    }

    fun formatLatency(ms: Long?): String {
        if (ms == null) return "--"
        return if (ms < 1000L) {
            "${ms}ms"
        } else {
            String.format(Locale.US, "%.1fs", ms / 1000f)
        }
    }

    private fun resolveLatencyMs(
        reply: ChatMessageEntity,
        pairedUser: ChatMessageEntity?,
    ): Long? {
        val recorded = reply.responseTimeMs
        if (recorded != null && recorded > 0L) {
            return recorded
        }
        if (pairedUser != null) {
            val delta = reply.timestamp - pairedUser.timestamp
            if (delta in 1L..MAX_FALLBACK_PAIR_LATENCY_MS) {
                return delta
            }
        }
        return null
    }

    private data class DayBucket(
        val dayStartMs: Long,
        val dayEndMs: Long,
        val dayLabel: String,
        val fullDateLabel: String,
    )

    private fun buildPastSevenDayBuckets(
        nowMs: Long,
        todayLabel: String,
    ): List<DayBucket> {
        val shortDayFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val fullDateFmt = SimpleDateFormat("MMM d", Locale.getDefault())

        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -6)
        }

        return List(7) { idx ->
            val start = cal.timeInMillis
            val label = if (idx == 6) todayLabel else shortDayFmt.format(Date(start))
            val fullDate = fullDateFmt.format(Date(start))
            cal.add(Calendar.DAY_OF_YEAR, 1)
            val end = cal.timeInMillis - 1L
            DayBucket(
                dayStartMs = start,
                dayEndMs = end,
                dayLabel = label,
                fullDateLabel = fullDate,
            )
        }
    }

    private fun findDayIndex(buckets: List<DayBucket>, timestampMs: Long): Int {
        return buckets.indexOfFirst { timestampMs in it.dayStartMs..it.dayEndMs }
    }

    private fun String.containsAny(vararg needles: String): Boolean =
        needles.any { this.contains(it) }
}
