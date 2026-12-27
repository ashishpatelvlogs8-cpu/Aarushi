package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ArushiDatabase
import com.example.data.local.ArushiLocalRepository
import com.example.data.local.ChatMessageEntity
import com.example.data.local.HistoryFilterType
import com.example.data.local.HistorySearchCriteria
import com.example.data.local.HistoryTimeRange
import com.example.data.local.MessageRole
import com.example.data.local.ResponseSource
import com.example.data.preferences.AppLanguage
import com.example.device.RoutineEngineLogic
import com.example.device.RoutineStep
import com.example.device.RoutineStepType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomHistoryLogTest {

    private lateinit var database: ArushiDatabase
    private lateinit var repository: ArushiLocalRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ArushiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ArushiLocalRepository(
            chatMessageDao = database.chatMessageDao(),
            memoryNoteDao = database.memoryNoteDao(),
            quickShortcutDao = database.quickShortcutDao(),
            voiceRoutineDao = database.voiceRoutineDao(),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `logs voice commands and replies newest first and supports search and delete`() = runTest {
        repository.logMessage(
            role = MessageRole.USER,
            text = "What is the weather in Mumbai?",
            source = ResponseSource.USER_INPUT,
            actionTag = "VOICE",
        )
        repository.logMessage(
            role = MessageRole.ARUSHI,
            text = "It is clear and warm in Mumbai right now.",
            source = ResponseSource.GEMINI_AI,
            actionTag = "GEMINI AI",
            responseTimeMs = 842L,
        )
        repository.logMessage(
            role = MessageRole.USER,
            text = "Turn on flashlight",
            source = ResponseSource.USER_INPUT,
            actionTag = "VOICE",
        )

        val allEntries = repository.messages.first()
        assertEquals(3, allEntries.size)
        assertEquals(3, repository.messageCount.first())
        assertEquals("Turn on flashlight", allEntries.first().text)
        assertEquals("VOICE", allEntries.first().actionTag)
        assertEquals(842L, allEntries[1].responseTimeMs)

        val mumbaiMatches = repository.searchMessages("Mumbai").first()
        assertEquals(2, mumbaiMatches.size)

        repository.deleteMessage(allEntries.first().id)
        val afterDelete = repository.messages.first()
        assertEquals(2, afterDelete.size)

        repository.clearHistory()
        assertTrue(repository.messages.first().isEmpty())
    }

    @Test
    fun `seeds default shortcuts and supports adding, editing, reordering, and deleting`() = runTest {
        repository.ensureDefaultShortcutsSeeded()
        val seeded = repository.shortcuts.first()
        assertEquals(10, seeded.size)
        assertEquals("Weather", seeded.first().label)
        assertEquals(
            listOf("ChatGPT", "Groq", "ElevenLabs", "Manus AI"),
            seeded.takeLast(4).map { it.label },
        )

        repository.addShortcut("News", "Give me top tech headlines today", "briefing")
        val afterAdd = repository.shortcuts.first()
        assertEquals(11, afterAdd.size)
        val added = afterAdd.last()
        assertEquals("News", added.label)

        repository.updateShortcut(added.copy(label = "Tech News"))
        assertEquals("Tech News", repository.shortcuts.first().last().label)

        repository.moveShortcut(added.id, -1)
        val afterMove = repository.shortcuts.first()
        assertEquals("Tech News", afterMove[afterMove.size - 2].label)

        repository.deleteShortcut(added.id)
        assertEquals(10, repository.shortcuts.first().size)

        repository.resetDefaultShortcuts(AppLanguage.HINDI)
        val hindiDefaults = repository.shortcuts.first()
        assertEquals(10, hindiDefaults.size)
        assertEquals("मौसम", hindiDefaults[0].label)
        assertEquals("दैनिक ब्रीफिंग", hindiDefaults[1].label)
        assertEquals("ChatGPT", hindiDefaults[6].label)
        assertEquals("Manus AI", hindiDefaults[9].label)
    }

    @Test
    fun `queryHistory filters by source type, time range, keyword, and sort order`() = runTest {
        val now = System.currentTimeMillis()
        val tenDaysAgo = now - 10L * 24L * 60L * 60L * 1000L
        val dao = database.chatMessageDao()

        dao.insertMessage(
            ChatMessageEntity(
                role = MessageRole.USER,
                text = "Old weather briefing",
                source = ResponseSource.USER_INPUT,
                actionTag = "VOICE",
                timestamp = tenDaysAgo,
            )
        )
        dao.insertMessage(
            ChatMessageEntity(
                role = MessageRole.USER,
                text = "Check Mumbai weather",
                source = ResponseSource.USER_INPUT,
                actionTag = "VOICE",
                timestamp = now - 5_000L,
            )
        )
        dao.insertMessage(
            ChatMessageEntity(
                role = MessageRole.USER,
                text = "Weather quick tap",
                source = ResponseSource.USER_INPUT,
                actionTag = "QUICK",
                timestamp = now - 4_000L,
            )
        )
        dao.insertMessage(
            ChatMessageEntity(
                role = MessageRole.ARUSHI,
                text = "Sunny in Mumbai today",
                source = ResponseSource.GEMINI_AI,
                actionTag = "GEMINI AI",
                responseTimeMs = 640L,
                timestamp = now - 3_000L,
            )
        )
        dao.insertMessage(
            ChatMessageEntity(
                role = MessageRole.ARUSHI,
                text = "Flashlight enabled",
                source = ResponseSource.DEVICE_ACTION,
                actionTag = "FLASHLIGHT ON",
                timestamp = now - 2_000L,
            )
        )

        val voiceMatches = repository.queryHistory(
            HistorySearchCriteria(
                query = "weather",
                filterType = HistoryFilterType.VOICE,
            )
        ).first()
        assertEquals(2, voiceMatches.size)
        assertEquals("Check Mumbai weather", voiceMatches.first().text)

        val textQuickMatches = repository.queryHistory(
            HistorySearchCriteria(filterType = HistoryFilterType.TEXT)
        ).first()
        assertEquals(1, textQuickMatches.size)
        assertEquals("Weather quick tap", textQuickMatches.first().text)

        val geminiMatches = repository.queryHistory(
            HistorySearchCriteria(filterType = HistoryFilterType.GEMINI)
        ).first()
        assertEquals(1, geminiMatches.size)
        assertEquals("Sunny in Mumbai today", geminiMatches.first().text)

        val deviceMatches = repository.queryHistory(
            HistorySearchCriteria(filterType = HistoryFilterType.DEVICE)
        ).first()
        assertEquals(1, deviceMatches.size)
        assertEquals("Flashlight enabled", deviceMatches.first().text)

        val todayOldestFirst = repository.queryHistory(
            HistorySearchCriteria(
                timeRange = HistoryTimeRange.TODAY,
                oldestFirst = true,
            )
        ).first()
        assertEquals(4, todayOldestFirst.size)
        assertEquals("Check Mumbai weather", todayOldestFirst.first().text)
        assertEquals("Flashlight enabled", todayOldestFirst.last().text)
    }

    @Test
    fun `seeds default routines and supports saving, toggling, marking runs, and deleting`() = runTest {
        repository.ensureDefaultRoutinesSeeded(AppLanguage.ENGLISH)
        val seeded = repository.routines.first()
        assertEquals(3, seeded.size)
        assertTrue(seeded.any { it.triggerPhrase == "Good morning" })

        repository.saveRoutine(
            name = "Desk Prep",
            triggerPhrase = "Desk mode",
            iconKey = "briefing",
            steps = listOf(
                RoutineStep(id = "d1", type = RoutineStepType.DEVICE_COMMAND, commandText = "Set volume to 50%"),
                RoutineStep(id = "d2", type = RoutineStepType.AI_QUERY, commandText = "Summarize today's focus"),
            ),
        )
        val afterAdd = repository.routines.first()
        assertEquals(4, afterAdd.size)
        val created = afterAdd.first { it.name == "Desk Prep" }
        assertEquals(2, RoutineEngineLogic.decodeSteps(created.stepsJson).size)

        repository.setRoutineEnabled(created.id, false)
        assertEquals(false, repository.getRoutineById(created.id)?.isEnabled)

        repository.markRoutineRan(created.id)
        val afterRun = repository.getRoutineById(created.id)
        assertEquals(1, afterRun?.runCount)
        assertTrue((afterRun?.lastRunAtMs ?: 0L) > 0L)

        repository.deleteRoutine(created.id)
        assertEquals(3, repository.routines.first().size)

        repository.resetDefaultRoutines(AppLanguage.HINDI)
        val hindiRoutines = repository.routines.first()
        assertEquals(3, hindiRoutines.size)
        assertTrue(hindiRoutines.any { it.triggerPhrase == "सुप्रभात" })
    }
}
