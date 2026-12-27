package com.example

import com.example.data.local.ChatMessageEntity
import com.example.data.local.MessageRole
import com.example.data.local.ResponseSource
import com.example.ui.components.TranscriptDayLabels
import com.example.ui.components.TranscriptDrawerLogic
import com.example.ui.components.TranscriptFilterMode
import com.example.ui.components.TranscriptListItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class TranscriptDrawerLogicTest {

    private fun sampleMessages(): List<ChatMessageEntity> = listOf(
        // Newest-first as returned by Room
        ChatMessageEntity(
            id = 4L,
            role = MessageRole.ARUSHI,
            text = "Flashlight turned on.",
            source = ResponseSource.DEVICE_ACTION,
            actionTag = "TORCH",
            timestamp = 4_000L,
            responseTimeMs = 32L,
        ),
        ChatMessageEntity(
            id = 3L,
            role = MessageRole.USER,
            text = "Turn on flashlight",
            source = ResponseSource.USER_INPUT,
            actionTag = "TEXT",
            timestamp = 3_000L,
        ),
        ChatMessageEntity(
            id = 2L,
            role = MessageRole.ARUSHI,
            text = "The capital of India is New Delhi.",
            source = ResponseSource.GEMINI_AI,
            actionTag = "GEMINI AI",
            timestamp = 2_000L,
            responseTimeMs = 420L,
        ),
        ChatMessageEntity(
            id = 1L,
            role = MessageRole.USER,
            text = "What is the capital of India?",
            source = ResponseSource.USER_INPUT,
            actionTag = "VOICE",
            timestamp = 1_000L,
        ),
    )

    @Test
    fun `computeStats counts voice queries and assistant replies`() {
        val stats = TranscriptDrawerLogic.computeStats(sampleMessages())
        assertEquals(4, stats.totalEntries)
        assertEquals(1, stats.voiceQueriesCount)
        assertEquals(2, stats.assistantRepliesCount)
    }

    @Test
    fun `voice turns filter pairs voice user query with assistant response`() {
        val result = TranscriptDrawerLogic.filterMessages(
            messages = sampleMessages(),
            filterMode = TranscriptFilterMode.VOICE_TURNS,
            query = "",
            oldestFirst = false,
        )
        assertEquals(listOf(2L, 1L), result.map { it.id })
    }

    @Test
    fun `voice turns filter oldestFirst preserves chronological order`() {
        val result = TranscriptDrawerLogic.filterMessages(
            messages = sampleMessages(),
            filterMode = TranscriptFilterMode.VOICE_TURNS,
            query = "",
            oldestFirst = true,
        )
        assertEquals(listOf(1L, 2L), result.map { it.id })
    }

    @Test
    fun `search query filters matching messages case insensitively`() {
        val result = TranscriptDrawerLogic.filterMessages(
            messages = sampleMessages(),
            filterMode = TranscriptFilterMode.ALL,
            query = "delhi",
            oldestFirst = false,
        )
        assertEquals(listOf(2L), result.map { it.id })
    }

    @Test
    fun `buildGroupedRows inserts day dividers for today yesterday and older`() {
        val dayMs = 24L * 60L * 60L * 1000L
        val nowMs = 1_700_000_000_000L + 3 * dayMs
        val messages = listOf(
            ChatMessageEntity(10L, MessageRole.USER, "Now", ResponseSource.USER_INPUT, "VOICE", nowMs - 1_000L),
            ChatMessageEntity(11L, MessageRole.ARUSHI, "Yesterday", ResponseSource.GEMINI_AI, "GEMINI", nowMs - dayMs),
            ChatMessageEntity(12L, MessageRole.ARUSHI, "Older", ResponseSource.GEMINI_AI, "GEMINI", nowMs - 3 * dayMs),
        )

        val rows = TranscriptDrawerLogic.buildGroupedRows(
            orderedMessages = messages,
            dayLabels = TranscriptDayLabels(todayLabel = "Today", yesterdayLabel = "Yesterday"),
            nowMs = nowMs,
            locale = Locale.US,
        )

        val headers = rows.filterIsInstance<TranscriptListItem.DayHeader>()
        assertEquals(3, headers.size)
        assertEquals("Today", headers[0].label)
        assertEquals("Yesterday", headers[1].label)
    }

    @Test
    fun `latestPreviewEntry returns newest message or null when empty`() {
        assertNull(TranscriptDrawerLogic.latestPreviewEntry(emptyList()))
        val latest = TranscriptDrawerLogic.latestPreviewEntry(sampleMessages())
        assertEquals(4L, latest?.id)
    }
}
