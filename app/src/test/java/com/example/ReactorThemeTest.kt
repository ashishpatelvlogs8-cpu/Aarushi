package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.ReactorColorTheme
import com.example.data.preferences.VoicePreferencesRepository
import com.example.ui.theme.reactorPaletteFor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReactorThemeTest {

    @Test
    fun `reactor themes have unique colors and localized labels in English and Hindi`() {
        val enContext = ApplicationProvider.getApplicationContext<Context>()
        val hiConfig = Configuration(enContext.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("hi-IN"))
        }
        val hiContext = enContext.createConfigurationContext(hiConfig)

        val darkPrimaries = ReactorColorTheme.entries.map { reactorPaletteFor(it, darkTheme = true).primary }
        val lightPrimaries = ReactorColorTheme.entries.map { reactorPaletteFor(it, darkTheme = false).primary }

        assertEquals(ReactorColorTheme.entries.size, darkPrimaries.distinct().size)
        assertEquals(ReactorColorTheme.entries.size, lightPrimaries.distinct().size)

        ReactorColorTheme.entries.forEach { theme ->
            val enLabel = enContext.getString(theme.labelRes)
            val hiLabel = hiContext.getString(theme.labelRes)
            assertTrue("English label missing for $theme", enLabel.isNotBlank())
            assertTrue("Hindi label missing for $theme", hiLabel.isNotBlank())
        }
    }

    @Test
    fun `preferences repository persists selected reactor color theme`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = VoicePreferencesRepository(context)

        assertEquals(ReactorColorTheme.NEON_BLUE, repo.preferences.first().reactorTheme)

        repo.setReactorTheme(ReactorColorTheme.IRON_MAN_GOLD)
        assertEquals(ReactorColorTheme.IRON_MAN_GOLD, repo.preferences.first().reactorTheme)

        repo.setReactorTheme(ReactorColorTheme.CYBERPUNK_PURPLE)
        assertEquals(ReactorColorTheme.CYBERPUNK_PURPLE, repo.preferences.first().reactorTheme)
    }
}
