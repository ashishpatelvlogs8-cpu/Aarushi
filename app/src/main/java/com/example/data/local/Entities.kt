package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class MessageRole {
    USER,
    ARUSHI,
}

enum class ResponseSource {
    USER_INPUT,
    DEVICE_ACTION,
    GEMINI_AI,
    SAMPLE_AI,
    SYSTEM_NOTICE,
}

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: MessageRole,
    val text: String,
    val source: ResponseSource,
    val actionTag: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val responseTimeMs: Long? = null,
)

@Entity(tableName = "memory_notes")
data class MemoryNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val category: String = "Personal",
    val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "quick_shortcuts")
data class QuickShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val command: String,
    val iconKey: String = "spark",
    val sortOrder: Int = 0,
    val isSystemAction: Boolean = false,
)

@Entity(tableName = "voice_routines")
data class VoiceRoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val triggerPhrase: String,
    val iconKey: String = "briefing",
    val stepsJson: String,
    val isEnabled: Boolean = true,
    val lastRunAtMs: Long? = null,
    val runCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "update_announcements")
data class UpdateAnnouncementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val releaseId: String,
    val type: com.example.update.UpdateNotificationType,
    val title: String,
    val description: String,
    val versionCode: Int = 0,
    val versionName: String = "",
    val downloadUrl: String = "",
    val isImportantSecurity: Boolean = false,
    val publishedBy: String = "Ashish Patel",
    val publishedAtMs: Long = System.currentTimeMillis(),
    val source: com.example.update.UpdateSource = com.example.update.UpdateSource.LOCAL_ADMIN,
    val sha256: String = "",
)

@Entity(tableName = "daily_reminders")
data class DailyReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val timeHour: Int,
    val timeMinute: Int,
    val isCompleted: Boolean = false,
    val isReminderEnabled: Boolean = true,
    val repeatDaily: Boolean = true,
    val category: String = "Routine",
    val createdAtMs: Long = System.currentTimeMillis(),
)

