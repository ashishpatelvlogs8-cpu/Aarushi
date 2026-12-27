package com.example

import com.example.data.local.AnalyticsInputFilter
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MessageRole
import com.example.data.local.QueryTopic
import com.example.data.local.ResponseSource
import com.example.data.local.TimeOfDaySlot
import com.example.data.local.UsageAnalyticsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class UsageAnalyticsTest {

    @Test
    fun `computes 7-day command frequencies, topic distribution, and response latencies`() {
        val nowCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 9)
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMs = nowCal.timeInMillis
        val oneDayMs = 24L * 60L * 60L * 1000L

        val messages = listOf(
            // Today: 2 voice commands + 1 text command
            ChatMessageEntity(
                id = 1L,
                role = MessageRole.USER,
                text = "What is the weather forecast today?",
                source = ResponseSource.USER_INPUT,
                actionTag = "VOICE",
                timestamp = nowMs - 60_000L,
            ),
            ChatMessageEntity(
                id = 2L,
                role = MessageRole.ARUSHI,
                text = "Clear skies and 24C.",
                source = ResponseSource.GEMINI_AI,
                actionTag = "GEMINI AI",
                timestamp = nowMs - 58_800L,
                responseTimeMs = 1200L,
            ),
            ChatMessageEntity(
                id = 3L,
                role = MessageRole.USER,
                text = "System status",
                source = ResponseSource.USER_INPUT,
                actionTag = "VOICE",
                timestamp = nowMs - 30_000L,
            ),
            ChatMessageEntity(
                id = 4L,
                role = MessageRole.ARUSHI,
                text = "Battery 91%, Wi-Fi online.",
                source = ResponseSource.DEVICE_ACTION,
                actionTag = "DIAGNOSTICS",
                timestamp = nowMs - 29_900L,
                responseTimeMs = 100L,
            ),
            ChatMessageEntity(
                id = 5L,
                role = MessageRole.USER,
                text = "Tell me about quantum computing",
                source = ResponseSource.USER_INPUT,
                actionTag = "TEXT",
                timestamp = nowMs - 10_000L,
            ),
            ChatMessageEntity(
                id = 6L,
                role = MessageRole.ARUSHI,
                text = "Quantum computing uses qubits.",
                source = ResponseSource.GEMINI_AI,
                actionTag = "GEMINI AI",
                timestamp = nowMs - 8_200L, // fallback latency delta = 1800ms
                responseTimeMs = null,
            ),
            // 2 days ago: 1 voice command
            ChatMessageEntity(
                id = 7L,
                role = MessageRole.USER,
                text = "What's the weather outlook?",
                source = ResponseSource.USER_INPUT,
                actionTag = "VOICE",
                timestamp = nowMs - 2 * oneDayMs,
            ),
            ChatMessageEntity(
                id = 8L,
                role = MessageRole.ARUSHI,
                text = "Sunny afternoon expected.",
                source = ResponseSource.GEMINI_AI,
                actionTag = "GEMINI AI",
                timestamp = nowMs - 2 * oneDayMs + 900L,
                responseTimeMs = 900L,
            ),
            // 10 days ago: outside 7-day window, should be excluded
            ChatMessageEntity(
                id = 9L,
                role = MessageRole.USER,
                text = "Remember to buy milk",
                source = ResponseSource.USER_INPUT,
                actionTag = "VOICE",
                timestamp = nowMs - 10 * oneDayMs,
            ),
        )

        val allStats = UsageAnalyticsCalculator.computeWeeklyAnalytics(
            messages = messages,
            inputFilter = AnalyticsInputFilter.ALL,
            nowMs = nowMs,
        )

        assertEquals(7, allStats.dailyCommands.size)
        assertEquals(7, allStats.dailyLatency.size)
        assertEquals("Today", allStats.dailyCommands.last().dayLabel)

        assertEquals(4, allStats.totalCommands)
        assertEquals(3, allStats.voiceCommands)
        assertEquals(1, allStats.textCommands)
        assertEquals(75, allStats.voiceSharePercent)
        assertEquals(4, allStats.totalResponses)
        assertEquals(1000L, allStats.avgResponseTimeMs) // (1200 + 100 + 1800 + 900) / 4
        assertEquals(100L, allStats.fastestResponseTimeMs)
        assertEquals(1800L, allStats.slowestResponseTimeMs)
        assertEquals(QueryTopic.WEATHER_BRIEFING, allStats.topTopic)
        assertEquals("Today", allStats.peakDay?.dayLabel)
        assertEquals(3, allStats.peakDay?.totalCount)

        // All 4 commands happened around 13:59-14:00 (Afternoon slot)
        val afternoonBucket = allStats.timeOfDayActivity.first { it.slot == TimeOfDaySlot.AFTERNOON }
        assertEquals(4, afternoonBucket.count)
        assertEquals(100f, afternoonBucket.sharePercent, 0.01f)

        // Today bucket
        val todayCmds = allStats.dailyCommands.last()
        assertEquals(2, todayCmds.voiceCount)
        assertEquals(1, todayCmds.textCount)

        // Voice-only filter excludes the 1 TEXT command and its 1800ms response
        val voiceOnlyStats = UsageAnalyticsCalculator.computeWeeklyAnalytics(
            messages = messages,
            inputFilter = AnalyticsInputFilter.VOICE_ONLY,
            nowMs = nowMs,
        )
        assertEquals(3, voiceOnlyStats.totalCommands)
        assertEquals(3, voiceOnlyStats.voiceCommands)
        assertEquals(0, voiceOnlyStats.textCommands)
        assertEquals(100, voiceOnlyStats.voiceSharePercent)
        assertEquals(3, voiceOnlyStats.totalResponses)
    }

    @Test
    fun `aggregates repeated commands regardless of punctuation or casing`() {
        val nowCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMs = nowCal.timeInMillis

        val messages = listOf(
            ChatMessageEntity(1L, MessageRole.USER, "System Status", ResponseSource.USER_INPUT, "VOICE", nowMs - 90_000L),
            ChatMessageEntity(2L, MessageRole.USER, "system status!", ResponseSource.USER_INPUT, "VOICE", nowMs - 60_000L),
            ChatMessageEntity(3L, MessageRole.USER, "System status?", ResponseSource.USER_INPUT, "QUICK", nowMs - 30_000L),
            ChatMessageEntity(4L, MessageRole.USER, "What time is it?", ResponseSource.USER_INPUT, "VOICE", nowMs - 10_000L),
        )

        val stats = UsageAnalyticsCalculator.computeWeeklyAnalytics(
            messages = messages,
            inputFilter = AnalyticsInputFilter.ALL,
            nowMs = nowMs,
        )

        assertEquals(2, stats.topCommands.size)
        assertEquals("System status?", stats.topCommands.first().displayCommand)
        assertEquals(3, stats.topCommands.first().count)
        assertEquals(2, stats.topCommands.first().voiceCount)
        assertEquals(QueryTopic.DEVICE_CONTROL, stats.topCommands.first().topic)

        val morningBucket = stats.timeOfDayActivity.first { it.slot == TimeOfDaySlot.MORNING }
        assertEquals(4, morningBucket.count)
    }

    @Test
    fun `empty history produces clean zeroed analytics without placeholder data`() {
        val emptyStats = UsageAnalyticsCalculator.computeWeeklyAnalytics(emptyList())

        assertEquals(0, emptyStats.totalCommands)
        assertEquals(0, emptyStats.voiceCommands)
        assertEquals(0, emptyStats.textCommands)
        assertEquals(0, emptyStats.voiceSharePercent)
        assertNull(emptyStats.avgResponseTimeMs)
        assertNull(emptyStats.topTopic)
        assertNull(emptyStats.peakDay)
        assertTrue(emptyStats.topics.isEmpty())
        assertTrue(emptyStats.topCommands.isEmpty())
        assertEquals(4, emptyStats.timeOfDayActivity.size)
        assertTrue(emptyStats.timeOfDayActivity.all { it.count == 0 })
        assertEquals(7, emptyStats.dailyCommands.size)
        assertTrue(emptyStats.dailyCommands.all { it.totalCount == 0 })
    }

    @Test
    fun `formatLatency renders ms under 1s and seconds above 1s`() {
        assertEquals("--", UsageAnalyticsCalculator.formatLatency(null))
        assertEquals("240ms", UsageAnalyticsCalculator.formatLatency(240L))
        assertEquals("1.5s", UsageAnalyticsCalculator.formatLatency(1500L))
    }

    @Test
    fun `classifies Hindi voice queries into matching query topics`() {
        assertEquals(
            QueryTopic.WEATHER_BRIEFING,
            UsageAnalyticsCalculator.classifyTopic("आज का मौसम और तापमान बताओ"),
        )
        assertEquals(
            QueryTopic.DEVICE_CONTROL,
            UsageAnalyticsCalculator.classifyTopic("फ्लैशलाइट चालू करो"),
        )
        assertEquals(
            QueryTopic.NOTES_MEMORY,
            UsageAnalyticsCalculator.classifyTopic("याद रखो शाम 6 बजे मीटिंग है"),
        )
        assertEquals(
            QueryTopic.TIMERS_TIME,
            UsageAnalyticsCalculator.classifyTopic("5 मिनट का टाइमर सेट करो"),
        )
    }
}
