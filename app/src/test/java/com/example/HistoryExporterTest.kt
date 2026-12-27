package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChatMessageEntity
import com.example.data.local.HistoryExportFormat
import com.example.data.local.HistoryExporter
import com.example.data.local.MessageRole
import com.example.data.local.ResponseSource
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HistoryExporterTest {

    private val sampleMessages = listOf(
        ChatMessageEntity(
            id = 2L,
            role = MessageRole.ARUSHI,
            text = "Battery is at 88% and \"Wi-Fi\" is online.",
            source = ResponseSource.GEMINI_AI,
            actionTag = "GEMINI AI",
            timestamp = 1_700_000_005_000L,
        ),
        ChatMessageEntity(
            id = 1L,
            role = MessageRole.USER,
            text = "What is my system status?",
            source = ResponseSource.USER_INPUT,
            actionTag = "VOICE",
            timestamp = 1_700_000_000_000L,
        ),
    )

    @Test
    fun `formatAsJson outputs valid chronological JSON payload`() {
        val jsonText = HistoryExporter.formatAsJson(sampleMessages, exportedAtMs = 1_700_000_010_000L)
        val parsed = JSONObject(jsonText)

        assertEquals("Arushi", parsed.getString("app"))
        assertEquals(2, parsed.getInt("entryCount"))

        val entries = parsed.getJSONArray("entries")
        assertEquals(2, entries.length())
        // Sorted chronologically (id=1 before id=2)
        assertEquals("USER", entries.getJSONObject(0).getString("role"))
        assertEquals("VOICE", entries.getJSONObject(0).getString("actionTag"))
        assertEquals("What is my system status?", entries.getJSONObject(0).getString("text"))
        assertEquals("ARUSHI", entries.getJSONObject(1).getString("role"))
        assertEquals("GEMINI_AI", entries.getJSONObject(1).getString("source"))
    }

    @Test
    fun `formatAsPlainText renders readable transcript`() {
        val text = HistoryExporter.formatAsPlainText(sampleMessages, exportedAtMs = 1_700_000_010_000L)

        assertTrue(text.contains("Arushi Conversation History"))
        assertTrue(text.contains("Total Entries: 2"))
        assertTrue(text.contains("YOU [VOICE]:"))
        assertTrue(text.contains("What is my system status?"))
        assertTrue(text.contains("ARUSHI [GEMINI AI]:"))
    }

    @Test
    fun `writeExportFile writes json and txt files inside exports cache dir`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val jsonFile = HistoryExporter.writeExportFile(
            context = context,
            messages = sampleMessages,
            format = HistoryExportFormat.JSON,
            exportedAtMs = 1_700_000_010_000L,
        )
        assertTrue(jsonFile.exists())
        assertTrue(jsonFile.name.endsWith(".json"))
        assertTrue(jsonFile.readText().contains("\"entryCount\": 2"))

        val txtFile = HistoryExporter.writeExportFile(
            context = context,
            messages = sampleMessages,
            format = HistoryExportFormat.TEXT,
            exportedAtMs = 1_700_000_020_000L,
        )
        assertTrue(txtFile.exists())
        assertTrue(txtFile.name.endsWith(".txt"))
        assertTrue(txtFile.readText().contains("Total Entries: 2"))
    }
}
