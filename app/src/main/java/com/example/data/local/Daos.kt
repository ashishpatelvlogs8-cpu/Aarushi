package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp DESC, id DESC")
    fun observeMessagesNewestFirst(): Flow<List<ChatMessageEntity>>

    @Query(
        "SELECT * FROM chat_messages " +
            "WHERE text LIKE '%' || :query || '%' " +
            "OR IFNULL(actionTag, '') LIKE '%' || :query || '%' " +
            "ORDER BY timestamp DESC, id DESC"
    )
    fun searchMessages(query: String): Flow<List<ChatMessageEntity>>

    @Query(
        """
        SELECT * FROM chat_messages
        WHERE (:query = '' OR text LIKE '%' || :query || '%' OR IFNULL(actionTag, '') LIKE '%' || :query || '%')
          AND (
            :filterType = 'ALL'
            OR (:filterType = 'VOICE' AND role = 'USER' AND actionTag = 'VOICE')
            OR (:filterType = 'TEXT' AND role = 'USER' AND IFNULL(actionTag, '') != 'VOICE')
            OR (:filterType = 'GEMINI' AND source = 'GEMINI_AI')
            OR (:filterType = 'DEVICE' AND source = 'DEVICE_ACTION')
          )
          AND (:minTimestamp <= 0 OR timestamp >= :minTimestamp)
        ORDER BY
          CASE WHEN :oldestFirst = 1 THEN timestamp END ASC,
          CASE WHEN :oldestFirst = 1 THEN id END ASC,
          CASE WHEN :oldestFirst = 0 THEN timestamp END DESC,
          CASE WHEN :oldestFirst = 0 THEN id END DESC
        """
    )
    fun queryHistory(
        query: String,
        filterType: String,
        minTimestamp: Long,
        oldestFirst: Boolean,
    ): Flow<List<ChatMessageEntity>>

    @Query("SELECT COUNT(*) FROM chat_messages")
    fun observeMessageCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteMessageById(id: Long)

    @Query("DELETE FROM chat_messages")
    suspend fun clearAllMessages()
}

@Dao
interface MemoryNoteDao {
    @Query("SELECT * FROM memory_notes ORDER BY timestamp DESC, id DESC")
    fun observeNotes(): Flow<List<MemoryNoteEntity>>

    @Query("SELECT * FROM memory_notes ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentNotes(limit: Int = 5): List<MemoryNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: MemoryNoteEntity): Long

    @Query("DELETE FROM memory_notes WHERE id = :id")
    suspend fun deleteNoteById(id: Long)
}

@Dao
interface QuickShortcutDao {
    @Query("SELECT * FROM quick_shortcuts ORDER BY sortOrder ASC, id ASC")
    fun observeShortcuts(): Flow<List<QuickShortcutEntity>>

    @Query("SELECT * FROM quick_shortcuts ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllShortcutsOnce(): List<QuickShortcutEntity>

    @Query("SELECT COUNT(*) FROM quick_shortcuts")
    suspend fun getShortcutCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShortcut(shortcut: QuickShortcutEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShortcuts(shortcuts: List<QuickShortcutEntity>)

    @Update
    suspend fun updateShortcut(shortcut: QuickShortcutEntity)

    @Query("DELETE FROM quick_shortcuts WHERE id = :id")
    suspend fun deleteShortcutById(id: Long)

    @Query("DELETE FROM quick_shortcuts")
    suspend fun clearAllShortcuts()
}

@Dao
interface VoiceRoutineDao {
    @Query("SELECT * FROM voice_routines ORDER BY isEnabled DESC, createdAtMs DESC, id DESC")
    fun observeRoutines(): Flow<List<VoiceRoutineEntity>>

    @Query("SELECT * FROM voice_routines ORDER BY isEnabled DESC, createdAtMs DESC, id DESC")
    suspend fun getAllRoutinesOnce(): List<VoiceRoutineEntity>

    @Query("SELECT * FROM voice_routines WHERE id = :id LIMIT 1")
    suspend fun getRoutineById(id: Long): VoiceRoutineEntity?

    @Query("SELECT COUNT(*) FROM voice_routines")
    suspend fun getRoutineCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutine(routine: VoiceRoutineEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutines(routines: List<VoiceRoutineEntity>)

    @Update
    suspend fun updateRoutine(routine: VoiceRoutineEntity)

    @Query("UPDATE voice_routines SET isEnabled = :enabled WHERE id = :id")
    suspend fun setRoutineEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE voice_routines SET runCount = runCount + 1, lastRunAtMs = :timestampMs WHERE id = :id")
    suspend fun markRoutineRan(id: Long, timestampMs: Long)

    @Query("DELETE FROM voice_routines WHERE id = :id")
    suspend fun deleteRoutineById(id: Long)

    @Query("DELETE FROM voice_routines")
    suspend fun clearAllRoutines()
}

@Dao
interface UpdateAnnouncementDao {
    @Query("SELECT * FROM update_announcements ORDER BY publishedAtMs DESC, id DESC")
    fun observeAll(): Flow<List<UpdateAnnouncementEntity>>

    @Query("SELECT * FROM update_announcements ORDER BY publishedAtMs DESC, id DESC")
    suspend fun getAllOnce(): List<UpdateAnnouncementEntity>

    @Query("SELECT * FROM update_announcements WHERE releaseId = :releaseId LIMIT 1")
    suspend fun getByReleaseId(releaseId: String): UpdateAnnouncementEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: UpdateAnnouncementEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<UpdateAnnouncementEntity>)

    @Query("DELETE FROM update_announcements WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface DailyReminderDao {
    @Query("SELECT * FROM daily_reminders ORDER BY isCompleted ASC, timeHour ASC, timeMinute ASC, id ASC")
    fun observeReminders(): Flow<List<DailyReminderEntity>>

    @Query("SELECT * FROM daily_reminders ORDER BY timeHour ASC, timeMinute ASC, id ASC")
    suspend fun getAllOnce(): List<DailyReminderEntity>

    @Query("SELECT * FROM daily_reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DailyReminderEntity?

    @Query("SELECT COUNT(*) FROM daily_reminders")
    suspend fun getCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: DailyReminderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(reminders: List<DailyReminderEntity>)

    @Update
    suspend fun update(reminder: DailyReminderEntity)

    @Query("UPDATE daily_reminders SET isCompleted = :completed WHERE id = :id")
    suspend fun setCompleted(id: Long, completed: Boolean)

    @Query("UPDATE daily_reminders SET isReminderEnabled = :enabled WHERE id = :id")
    suspend fun setReminderEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE daily_reminders SET isCompleted = 0")
    suspend fun resetAllCompleted()

    @Query("DELETE FROM daily_reminders WHERE id = :id")
    suspend fun deleteById(id: Long)
}

