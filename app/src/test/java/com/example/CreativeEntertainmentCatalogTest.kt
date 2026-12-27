package com.example

import com.example.data.preferences.AppLanguage
import com.example.device.EntertainmentKind
import com.example.entertainment.CreativeCategory
import com.example.entertainment.CreativeEntertainmentCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CreativeEntertainmentCatalogTest {

    @Test
    fun `every kind has preloaded categories populated in both Hindi and English`() {
        EntertainmentKind.entries.forEach { kind ->
            val categories = CreativeEntertainmentCatalog.categoriesFor(kind)
            assertTrue("Expected categories for $kind", categories.size >= 5)

            categories.forEach { category ->
                AppLanguage.entries.forEach { language ->
                    val entries = CreativeEntertainmentCatalog.entriesFor(kind, category, language)
                    assertTrue(
                        "Expected at least 2 entries for $kind / $category / $language",
                        entries.size >= 2,
                    )
                    entries.forEach { entry ->
                        assertTrue(entry.title.isNotBlank())
                        assertTrue(entry.content.isNotBlank())
                    }
                }
            }
        }
    }

    @Test
    fun `pickNextEntry cycles cleanly through curated entries`() {
        val first = CreativeEntertainmentCatalog.pickNextEntry(
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_LOVE,
            language = AppLanguage.HINDI,
            currentEntryId = null,
        )
        assertNotNull(first)

        val second = CreativeEntertainmentCatalog.pickNextEntry(
            kind = EntertainmentKind.SHAYARI,
            category = CreativeCategory.SHAYARI_LOVE,
            language = AppLanguage.HINDI,
            currentEntryId = first!!.id,
        )
        assertNotNull(second)
        assertNotEquals(first.id, second!!.id)
    }

    @Test
    fun `buildGenerationPrompt embeds category, language, and custom topic`() {
        val hiPrompt = CreativeEntertainmentCatalog.buildGenerationPrompt(
            kind = EntertainmentKind.STORY,
            category = CreativeCategory.STORY_MORAL,
            language = AppLanguage.HINDI,
            customTopic = "ईमानदारी",
        )
        assertTrue(hiPrompt.contains(CreativeCategory.STORY_MORAL.labelHi))
        assertTrue(hiPrompt.contains("ईमानदारी"))

        val enPrompt = CreativeEntertainmentCatalog.buildGenerationPrompt(
            kind = EntertainmentKind.JOKE,
            category = CreativeCategory.JOKE_TECH,
            language = AppLanguage.ENGLISH,
            customTopic = "Coffee",
        )
        assertTrue(enPrompt.contains(CreativeCategory.JOKE_TECH.labelEn))
        assertTrue(enPrompt.contains("Coffee"))
        assertEquals(CreativeCategory.JOKE_SCHOOL, CreativeEntertainmentCatalog.defaultCategoryFor(EntertainmentKind.JOKE))
    }
}
