package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.preferences.AppLanguage
import com.example.device.RoutineEngineLogic
import com.example.device.RoutineStep
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Calendar

class ArushiTypeConverters {
    @TypeConverter
    fun fromMessageRole(role: MessageRole): String = role.name

    @TypeConverter
    fun toMessageRole(value: String): MessageRole =
        runCatching { MessageRole.valueOf(value) }.getOrDefault(MessageRole.ARUSHI)

    @TypeConverter
    fun fromResponseSource(source: ResponseSource): String = source.name

    @TypeConverter
    fun toResponseSource(value: String): ResponseSource =
        runCatching { ResponseSource.valueOf(value) }.getOrDefault(ResponseSource.SYSTEM_NOTICE)

    @TypeConverter
    fun fromUpdateNotificationType(type: com.example.update.UpdateNotificationType): String = type.name

    @TypeConverter
    fun toUpdateNotificationType(value: String): com.example.update.UpdateNotificationType =
        runCatching { com.example.update.UpdateNotificationType.valueOf(value) }
            .getOrDefault(com.example.update.UpdateNotificationType.APP_UPDATE)

    @TypeConverter
    fun fromUpdateSource(source: com.example.update.UpdateSource): String = source.name

    @TypeConverter
    fun toUpdateSource(value: String): com.example.update.UpdateSource =
        runCatching { com.example.update.UpdateSource.valueOf(value) }
            .getOrDefault(com.example.update.UpdateSource.LOCAL_ADMIN)
}

@Database(
    entities = [
        ChatMessageEntity::class,
        MemoryNoteEntity::class,
        QuickShortcutEntity::class,
        VoiceRoutineEntity::class,
        UpdateAnnouncementEntity::class,
        DailyReminderEntity::class,
    ],
    version = 7,
    exportSchema = false,
)
@TypeConverters(ArushiTypeConverters::class)
abstract class ArushiDatabase : RoomDatabase() {
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun memoryNoteDao(): MemoryNoteDao
    abstract fun quickShortcutDao(): QuickShortcutDao
    abstract fun voiceRoutineDao(): VoiceRoutineDao
    abstract fun updateAnnouncementDao(): UpdateAnnouncementDao
    abstract fun dailyReminderDao(): DailyReminderDao

    companion object {
        @Volatile
        private var INSTANCE: ArushiDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `quick_shortcuts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `label` TEXT NOT NULL,
                        `command` TEXT NOT NULL,
                        `iconKey` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `isSystemAction` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `responseTimeMs` INTEGER")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `voice_routines` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `triggerPhrase` TEXT NOT NULL,
                        `iconKey` TEXT NOT NULL,
                        `stepsJson` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `lastRunAtMs` INTEGER,
                        `runCount` INTEGER NOT NULL,
                        `createdAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `update_announcements` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `releaseId` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `versionCode` INTEGER NOT NULL,
                        `versionName` TEXT NOT NULL,
                        `downloadUrl` TEXT NOT NULL,
                        `isImportantSecurity` INTEGER NOT NULL,
                        `publishedBy` TEXT NOT NULL,
                        `publishedAtMs` INTEGER NOT NULL,
                        `source` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `update_announcements` ADD COLUMN `sha256` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_reminders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `timeHour` INTEGER NOT NULL,
                        `timeMinute` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `isReminderEnabled` INTEGER NOT NULL,
                        `repeatDaily` INTEGER NOT NULL,
                        `category` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): ArushiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ArushiDatabase::class.java,
                    "arushi_assistant.db",
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

enum class HistoryFilterType {
    ALL,
    VOICE,
    TEXT,
    GEMINI,
    DEVICE,
}

enum class HistoryTimeRange {
    ALL_TIME,
    TODAY,
    LAST_7_DAYS,
}

data class HistorySearchCriteria(
    val query: String = "",
    val filterType: HistoryFilterType = HistoryFilterType.ALL,
    val timeRange: HistoryTimeRange = HistoryTimeRange.ALL_TIME,
    val oldestFirst: Boolean = false,
)

class ArushiLocalRepository(
    private val chatMessageDao: ChatMessageDao,
    private val memoryNoteDao: MemoryNoteDao,
    private val quickShortcutDao: QuickShortcutDao,
    private val voiceRoutineDao: VoiceRoutineDao? = null,
    private val dailyReminderDao: DailyReminderDao? = null,
) {
    private val shortcutSeedMutex = Mutex()
    private val routineSeedMutex = Mutex()
    private val reminderSeedMutex = Mutex()

    val messages: Flow<List<ChatMessageEntity>> = chatMessageDao.observeMessagesNewestFirst()
    val messageCount: Flow<Int> = chatMessageDao.observeMessageCount()
    val notes: Flow<List<MemoryNoteEntity>> = memoryNoteDao.observeNotes()
    val shortcuts: Flow<List<QuickShortcutEntity>> = quickShortcutDao.observeShortcuts()
    val routines: Flow<List<VoiceRoutineEntity>> =
        voiceRoutineDao?.observeRoutines() ?: kotlinx.coroutines.flow.flowOf(emptyList())
    val reminders: Flow<List<DailyReminderEntity>> =
        dailyReminderDao?.observeReminders() ?: kotlinx.coroutines.flow.flowOf(emptyList())

    fun searchMessages(query: String): Flow<List<ChatMessageEntity>> =
        if (query.isBlank()) messages else chatMessageDao.searchMessages(query.trim())

    fun queryHistory(criteria: HistorySearchCriteria): Flow<List<ChatMessageEntity>> {
        val minTimestamp = when (criteria.timeRange) {
            HistoryTimeRange.ALL_TIME -> 0L
            HistoryTimeRange.TODAY -> Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            HistoryTimeRange.LAST_7_DAYS -> System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
        }
        return chatMessageDao.queryHistory(
            query = criteria.query.trim(),
            filterType = criteria.filterType.name,
            minTimestamp = minTimestamp,
            oldestFirst = criteria.oldestFirst,
        )
    }

    suspend fun logMessage(
        role: MessageRole,
        text: String,
        source: ResponseSource,
        actionTag: String? = null,
        responseTimeMs: Long? = null,
    ) {
        chatMessageDao.insertMessage(
            ChatMessageEntity(
                role = role,
                text = text,
                source = source,
                actionTag = actionTag,
                responseTimeMs = responseTimeMs,
            )
        )
    }

    suspend fun deleteMessage(id: Long) = chatMessageDao.deleteMessageById(id)

    suspend fun clearHistory() = chatMessageDao.clearAllMessages()

    suspend fun saveNote(title: String, content: String, category: String = "Voice Memory") {
        memoryNoteDao.insertNote(
            MemoryNoteEntity(
                title = title.ifBlank { "Quick Note" },
                content = content,
                category = category,
            )
        )
    }

    suspend fun getRecentNotes(limit: Int = 5): List<MemoryNoteEntity> =
        memoryNoteDao.getRecentNotes(limit)

    suspend fun deleteNote(id: Long) = memoryNoteDao.deleteNoteById(id)

    suspend fun getAllRemindersOnce(): List<DailyReminderEntity> =
        dailyReminderDao?.getAllOnce().orEmpty()

    suspend fun getReminderById(id: Long): DailyReminderEntity? =
        dailyReminderDao?.getById(id)

    suspend fun saveReminder(
        existingId: Long? = null,
        title: String,
        timeHour: Int,
        timeMinute: Int,
        repeatDaily: Boolean = true,
        isReminderEnabled: Boolean = true,
        category: String = "Routine",
    ): DailyReminderEntity? {
        val dao = dailyReminderDao ?: return null
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return null
        val h = timeHour.coerceIn(0, 23)
        val m = timeMinute.coerceIn(0, 59)
        val cleanCategory = category.trim().ifBlank { "Routine" }
        return if (existingId != null && existingId > 0L) {
            val prev = dao.getById(existingId)
            val updated = (prev ?: DailyReminderEntity(
                id = existingId,
                title = cleanTitle,
                timeHour = h,
                timeMinute = m,
            )).copy(
                title = cleanTitle,
                timeHour = h,
                timeMinute = m,
                repeatDaily = repeatDaily,
                isReminderEnabled = isReminderEnabled,
                category = cleanCategory,
            )
            dao.update(updated)
            updated
        } else {
            val entity = DailyReminderEntity(
                title = cleanTitle,
                timeHour = h,
                timeMinute = m,
                isCompleted = false,
                isReminderEnabled = isReminderEnabled,
                repeatDaily = repeatDaily,
                category = cleanCategory,
            )
            val id = dao.insert(entity)
            entity.copy(id = id)
        }
    }

    suspend fun setReminderCompleted(id: Long, completed: Boolean) {
        dailyReminderDao?.setCompleted(id, completed)
    }

    suspend fun setReminderEnabled(id: Long, enabled: Boolean) {
        dailyReminderDao?.setReminderEnabled(id, enabled)
    }

    suspend fun resetDailyPlanCompletion() {
        dailyReminderDao?.resetAllCompleted()
    }

    suspend fun deleteReminder(id: Long) {
        dailyReminderDao?.deleteById(id)
    }

    suspend fun ensureDefaultRemindersSeeded(language: AppLanguage = AppLanguage.ENGLISH) {
        val dao = dailyReminderDao ?: return
        reminderSeedMutex.withLock {
            if (dao.getCount() == 0) {
                dao.insertAll(defaultDailyReminders(language))
            }
        }
    }

    private fun defaultDailyReminders(language: AppLanguage): List<DailyReminderEntity> =
        if (language == AppLanguage.HINDI) {
            listOf(
                DailyReminderEntity(title = "सुबह पानी और स्ट्रेचिंग", timeHour = 7, timeMinute = 0, category = "Health"),
                DailyReminderEntity(title = "आज के 3 मुख्य लक्ष्य तय करें", timeHour = 9, timeMinute = 0, category = "Focus"),
                DailyReminderEntity(title = "लंच ब्रेक और टहलना", timeHour = 13, timeMinute = 30, category = "Health"),
                DailyReminderEntity(title = "शाम की समीक्षा और रिमाइंडर", timeHour = 19, timeMinute = 30, category = "Routine"),
            )
        } else {
            listOf(
                DailyReminderEntity(title = "Morning hydration & stretch", timeHour = 7, timeMinute = 0, category = "Health"),
                DailyReminderEntity(title = "Review top 3 priorities", timeHour = 9, timeMinute = 0, category = "Focus"),
                DailyReminderEntity(title = "Lunch break & short walk", timeHour = 13, timeMinute = 30, category = "Health"),
                DailyReminderEntity(title = "Evening wrap-up & tomorrow plan", timeHour = 19, timeMinute = 30, category = "Routine"),
            )
        }

    suspend fun ensureDefaultShortcutsSeeded(language: AppLanguage = AppLanguage.ENGLISH) {
        shortcutSeedMutex.withLock {
            if (quickShortcutDao.getShortcutCount() == 0) {
                quickShortcutDao.insertShortcuts(defaultShortcuts(language))
            }
        }
    }

    suspend fun ensureAiAppShortcutsSeeded() {
        shortcutSeedMutex.withLock {
            val existing = quickShortcutDao.getAllShortcutsOnce()
            val existingCommands = existing.map { it.command.trim().lowercase() }.toSet()
            val existingLabels = existing.map { it.label.trim().lowercase() }.toSet()
            var nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
            val toInsert = aiAppShortcuts(startOrder = nextOrder).filter { candidate ->
                candidate.command.trim().lowercase() !in existingCommands &&
                    candidate.label.trim().lowercase() !in existingLabels
            }.mapIndexed { idx, entity ->
                entity.copy(sortOrder = nextOrder + idx)
            }
            if (toInsert.isNotEmpty()) {
                quickShortcutDao.insertShortcuts(toInsert)
            }
        }
    }

    suspend fun addShortcut(label: String, command: String, iconKey: String) {
        val cleanLabel = label.trim()
        val cleanCommand = command.trim()
        if (cleanLabel.isBlank() || cleanCommand.isBlank()) return

        val existing = quickShortcutDao.getAllShortcutsOnce()
        val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        quickShortcutDao.insertShortcut(
            QuickShortcutEntity(
                label = cleanLabel,
                command = cleanCommand,
                iconKey = iconKey,
                sortOrder = nextOrder,
                isSystemAction = false,
            )
        )
    }

    suspend fun updateShortcut(shortcut: QuickShortcutEntity) {
        quickShortcutDao.updateShortcut(shortcut)
    }

    suspend fun deleteShortcut(id: Long) {
        quickShortcutDao.deleteShortcutById(id)
    }

    suspend fun moveShortcut(id: Long, direction: Int) {
        val items = quickShortcutDao.getAllShortcutsOnce().toMutableList()
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return
        val targetIndex = index + direction
        if (targetIndex !in items.indices) return

        val current = items[index]
        val neighbor = items[targetIndex]
        items[index] = neighbor
        items[targetIndex] = current

        items.forEachIndexed { idx, item ->
            if (item.sortOrder != idx) {
                quickShortcutDao.updateShortcut(item.copy(sortOrder = idx))
            }
        }
    }

    suspend fun resetDefaultShortcuts(language: AppLanguage = AppLanguage.ENGLISH) {
        shortcutSeedMutex.withLock {
            quickShortcutDao.clearAllShortcuts()
            quickShortcutDao.insertShortcuts(defaultShortcuts(language))
        }
    }

    suspend fun ensureDefaultRoutinesSeeded(language: AppLanguage = AppLanguage.ENGLISH) {
        val dao = voiceRoutineDao ?: return
        routineSeedMutex.withLock {
            if (dao.getRoutineCount() == 0) {
                val baseTs = System.currentTimeMillis()
                dao.insertRoutines(
                    RoutineEngineLogic.defaultRoutines(language).mapIndexed { index, spec ->
                        VoiceRoutineEntity(
                            name = spec.name,
                            triggerPhrase = spec.triggerPhrase,
                            iconKey = spec.iconKey,
                            stepsJson = RoutineEngineLogic.encodeSteps(spec.steps),
                            isEnabled = true,
                            createdAtMs = baseTs - index * 1000L,
                        )
                    }
                )
            }
        }
    }

    suspend fun getAllRoutinesOnce(): List<VoiceRoutineEntity> =
        voiceRoutineDao?.getAllRoutinesOnce().orEmpty()

    suspend fun getRoutineById(id: Long): VoiceRoutineEntity? =
        voiceRoutineDao?.getRoutineById(id)

    suspend fun saveRoutine(
        existingId: Long? = null,
        name: String,
        triggerPhrase: String,
        iconKey: String,
        steps: List<RoutineStep>,
    ) {
        val dao = voiceRoutineDao ?: return
        val cleanName = name.trim()
        val cleanTrigger = RoutineEngineLogic.sanitizeTriggerPhrase(triggerPhrase)
        val validSteps = steps.filter { it.commandText.isNotBlank() }
        if (cleanName.isBlank() || cleanTrigger.isBlank() || validSteps.isEmpty()) return

        val encodedSteps = RoutineEngineLogic.encodeSteps(validSteps)
        val existing = existingId?.let { dao.getRoutineById(it) }
        if (existing != null) {
            dao.updateRoutine(
                existing.copy(
                    name = cleanName,
                    triggerPhrase = cleanTrigger,
                    iconKey = iconKey,
                    stepsJson = encodedSteps,
                )
            )
        } else {
            dao.insertRoutine(
                VoiceRoutineEntity(
                    name = cleanName,
                    triggerPhrase = cleanTrigger,
                    iconKey = iconKey,
                    stepsJson = encodedSteps,
                    isEnabled = true,
                )
            )
        }
    }

    suspend fun setRoutineEnabled(id: Long, enabled: Boolean) {
        voiceRoutineDao?.setRoutineEnabled(id, enabled)
    }

    suspend fun markRoutineRan(id: Long) {
        voiceRoutineDao?.markRoutineRan(id, System.currentTimeMillis())
    }

    suspend fun deleteRoutine(id: Long) {
        voiceRoutineDao?.deleteRoutineById(id)
    }

    suspend fun resetDefaultRoutines(language: AppLanguage = AppLanguage.ENGLISH) {
        val dao = voiceRoutineDao ?: return
        routineSeedMutex.withLock {
            dao.clearAllRoutines()
            val baseTs = System.currentTimeMillis()
            dao.insertRoutines(
                RoutineEngineLogic.defaultRoutines(language).mapIndexed { index, spec ->
                    VoiceRoutineEntity(
                        name = spec.name,
                        triggerPhrase = spec.triggerPhrase,
                        iconKey = spec.iconKey,
                        stepsJson = RoutineEngineLogic.encodeSteps(spec.steps),
                        isEnabled = true,
                        createdAtMs = baseTs - index * 1000L,
                    )
                }
            )
        }
    }

    private fun defaultShortcuts(language: AppLanguage): List<QuickShortcutEntity> =
        if (language == AppLanguage.HINDI) {
            listOf(
                QuickShortcutEntity(
                    label = "मौसम",
                    command = "आज का मौसम और तापमान सलाह क्या है?",
                    iconKey = "weather",
                    sortOrder = 0,
                ),
                QuickShortcutEntity(
                    label = "दैनिक ब्रीफिंग",
                    command = "मुझे आज के लिए एक संक्षिप्त JARVIS दैनिक ब्रीफिंग दो",
                    iconKey = "briefing",
                    sortOrder = 1,
                ),
                QuickShortcutEntity(
                    label = "सिस्टम स्टेटस",
                    command = "सिस्टम स्टेटस",
                    iconKey = "diagnostics",
                    sortOrder = 2,
                ),
                QuickShortcutEntity(
                    label = "फ्लैशलाइट",
                    command = FLASHLIGHT_ACTION_COMMAND,
                    iconKey = "flashlight",
                    sortOrder = 3,
                    isSystemAction = true,
                ),
                QuickShortcutEntity(
                    label = "समय व तारीख",
                    command = "अभी समय क्या है?",
                    iconKey = "time",
                    sortOrder = 4,
                ),
                QuickShortcutEntity(
                    label = "5 मिनट टाइमर",
                    command = "5 मिनट का टाइमर सेट करो",
                    iconKey = "timer",
                    sortOrder = 5,
                ),
            ) + aiAppShortcuts(startOrder = 6)
        } else {
            listOf(
                QuickShortcutEntity(
                    label = "Weather",
                    command = "What's the weather outlook and temperature advice for today?",
                    iconKey = "weather",
                    sortOrder = 0,
                ),
                QuickShortcutEntity(
                    label = "Daily Briefing",
                    command = "Give me a crisp JARVIS-style daily briefing",
                    iconKey = "briefing",
                    sortOrder = 1,
                ),
                QuickShortcutEntity(
                    label = "System Status",
                    command = "System status",
                    iconKey = "diagnostics",
                    sortOrder = 2,
                ),
                QuickShortcutEntity(
                    label = "Flashlight",
                    command = FLASHLIGHT_ACTION_COMMAND,
                    iconKey = "flashlight",
                    sortOrder = 3,
                    isSystemAction = true,
                ),
                QuickShortcutEntity(
                    label = "Time & Date",
                    command = "What time is it?",
                    iconKey = "time",
                    sortOrder = 4,
                ),
                QuickShortcutEntity(
                    label = "5m Timer",
                    command = "Set a timer for 5 minutes",
                    iconKey = "timer",
                    sortOrder = 5,
                ),
            ) + aiAppShortcuts(startOrder = 6)
        }

    private fun aiAppShortcuts(startOrder: Int): List<QuickShortcutEntity> = listOf(
        QuickShortcutEntity(
            label = "ChatGPT",
            command = "Open ChatGPT",
            iconKey = "spark",
            sortOrder = startOrder,
        ),
        QuickShortcutEntity(
            label = "Groq",
            command = "Open Groq",
            iconKey = "briefing",
            sortOrder = startOrder + 1,
        ),
        QuickShortcutEntity(
            label = "ElevenLabs",
            command = "Open ElevenLabs",
            iconKey = "spark",
            sortOrder = startOrder + 2,
        ),
        QuickShortcutEntity(
            label = "Manus AI",
            command = "Open Manus AI",
            iconKey = "spark",
            sortOrder = startOrder + 3,
        ),
    )

    companion object {
        const val FLASHLIGHT_ACTION_COMMAND = "__FLASHLIGHT__"
    }
}
