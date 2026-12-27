package com.example.ui.components

import com.example.data.local.ChatMessageEntity
import com.example.data.local.MessageRole
import com.example.data.local.ResponseSource
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class TranscriptFilterMode {
    ALL,
    VOICE_TURNS,
    AI_REPLIES,
    DEVICE_ACTIONS,
}

data class TranscriptStats(
    val totalEntries: Int,
    val voiceQueriesCount: Int,
    val assistantRepliesCount: Int,
)

data class TranscriptDayLabels(
    val todayLabel: String = "Today",
    val yesterdayLabel: String = "Yesterday",
)

sealed interface TranscriptListItem {
    val key: String

    data class DayHeader(
        val label: String,
        override val key: String,
    ) : TranscriptListItem

    data class MessageItem(
        val message: ChatMessageEntity,
        override val key: String = "msg_${message.id}",
    ) : TranscriptListItem
}

object TranscriptDrawerLogic {

    fun computeStats(messages: List<ChatMessageEntity>): TranscriptStats {
        var voiceCount = 0
        var replyCount = 0
        for (msg in messages) {
            when (msg.role) {
                MessageRole.USER -> {
                    if (msg.actionTag.equals("VOICE", ignoreCase = true)) {
                        voiceCount++
                    }
                }
                MessageRole.ARUSHI -> replyCount++
            }
        }
        return TranscriptStats(
            totalEntries = messages.size,
            voiceQueriesCount = voiceCount,
            assistantRepliesCount = replyCount,
        )
    }

    fun filterMessages(
        messages: List<ChatMessageEntity>,
        filterMode: TranscriptFilterMode,
        query: String,
        oldestFirst: Boolean,
    ): List<ChatMessageEntity> {
        val chronological = messages.sortedWith(
            compareBy<ChatMessageEntity> { it.timestamp }.thenBy { it.id },
        )

        val modeFiltered = when (filterMode) {
            TranscriptFilterMode.ALL -> chronological
            TranscriptFilterMode.VOICE_TURNS -> extractVoiceTurns(chronological)
            TranscriptFilterMode.AI_REPLIES -> chronological.filter {
                it.source == ResponseSource.GEMINI_AI
            }
            TranscriptFilterMode.DEVICE_ACTIONS -> chronological.filter {
                it.source == ResponseSource.DEVICE_ACTION
            }
        }

        val cleanQuery = query.trim()
        val queryFiltered = if (cleanQuery.isBlank()) {
            modeFiltered
        } else {
            modeFiltered.filter { msg ->
                msg.text.contains(cleanQuery, ignoreCase = true) ||
                    (msg.actionTag?.contains(cleanQuery, ignoreCase = true) == true)
            }
        }

        return if (oldestFirst) queryFiltered else queryFiltered.asReversed()
    }

    private fun extractVoiceTurns(chronological: List<ChatMessageEntity>): List<ChatMessageEntity> {
        val result = ArrayList<ChatMessageEntity>(chronological.size)
        var inVoiceTurn = false
        for (msg in chronological) {
            when (msg.role) {
                MessageRole.USER -> {
                    inVoiceTurn = msg.actionTag.equals("VOICE", ignoreCase = true)
                    if (inVoiceTurn) {
                        result.add(msg)
                    }
                }
                MessageRole.ARUSHI -> {
                    if (inVoiceTurn) {
                        result.add(msg)
                    }
                }
            }
        }
        return result
    }

    fun buildGroupedRows(
        orderedMessages: List<ChatMessageEntity>,
        dayLabels: TranscriptDayLabels = TranscriptDayLabels(),
        nowMs: Long = System.currentTimeMillis(),
        locale: Locale = Locale.getDefault(),
    ): List<TranscriptListItem> {
        if (orderedMessages.isEmpty()) return emptyList()

        val todayStartMs = startOfDayMs(nowMs)
        val yesterdayStartMs = startOfDayMs(todayStartMs - 1L)
        val dateFormatter = SimpleDateFormat("EEE, MMM d", locale)

        val items = ArrayList<TranscriptListItem>(orderedMessages.size + 8)
        var lastDayBucketKey: Long? = null

        for (msg in orderedMessages) {
            val msgDayStart = startOfDayMs(msg.timestamp)
            if (msgDayStart != lastDayBucketKey) {
                lastDayBucketKey = msgDayStart
                val label = when {
                    msgDayStart >= todayStartMs -> dayLabels.todayLabel
                    msgDayStart >= yesterdayStartMs -> dayLabels.yesterdayLabel
                    else -> dateFormatter.format(Date(msg.timestamp))
                }
                items.add(
                    TranscriptListItem.DayHeader(
                        label = label,
                        key = "day_$msgDayStart",
                    ),
                )
            }
            items.add(TranscriptListItem.MessageItem(message = msg))
        }
        return items
    }

    fun latestPreviewEntry(messages: List<ChatMessageEntity>): ChatMessageEntity? {
        return messages.maxWithOrNull(compareBy<ChatMessageEntity> { it.timestamp }.thenBy { it.id })
    }

    private fun startOfDayMs(timestampMs: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = timestampMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
