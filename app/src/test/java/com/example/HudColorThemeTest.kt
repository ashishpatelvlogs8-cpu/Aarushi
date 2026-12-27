package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.HudColorTheme
import com.example.data.preferences.ReactorColorTheme
import com.example.data.preferences.VoicePreferencesRepository
import com.example.ui.theme.hudThemeBundleFor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HudColorThemeTest {

    @Test
    fun allHudThemesHaveDistinctColorsAndLocalizedLabels() {
        val enContext = ApplicationProvider.getApplicationContext<Context>()
        val hiConfig = Configuration(enContext.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("hi-IN"))
        }
        val hiContext = enContext.createConfigurationContext(hiConfig)

        val darkPrimaries = HudColorTheme.entries.map {
            hudThemeBundleFor(it, darkTheme = true).colorScheme.primary
        }
        val lightPrimaries = HudColorTheme.entries.map {
            hudThemeBundleFor(it, darkTheme = false).colorScheme.primary
        }

        assertEquals(HudColorTheme.entries.size, darkPrimaries.distinct().size)
        assertEquals(HudColorTheme.entries.size, lightPrimaries.distinct().size)

        HudColorTheme.entries.forEach { theme ->
            val darkBundle = hudThemeBundleFor(theme, darkTheme = true)
            val lightBundle = hudThemeBundleFor(theme, darkTheme = false)
            assertTrue(darkBundle.accents.isDarkHud)
            assertFalse(lightBundle.accents.isDarkHud)
            assertTrue(darkBundle.accents.hudGradientColors.size >= 3)
            assertTrue(enContext.getString(theme.labelRes).isNotBlank())
            assertTrue(enContext.getString(theme.subtitleRes).isNotBlank())
            assertTrue(hiContext.getString(theme.labelRes).isNotBlank())
            assertTrue(hiContext.getString(theme.subtitleRes).isNotBlank())
        }
    }

    @Test
    fun preferencesPersistsHudThemeAndOptionalReactorSync() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = VoicePreferencesRepository(context)

        assertEquals(HudColorTheme.CYBERPUNK_CYAN, repo.preferences.first().hudTheme)

        repo.setHudTheme(HudColorTheme.IRON_MAN_GOLD_RED)
        val afterIronMan = repo.preferences.first()
        assertEquals(HudColorTheme.IRON_MAN_GOLD_RED, afterIronMan.hudTheme)
        assertEquals(ReactorColorTheme.IRON_MAN_GOLD, afterIronMan.reactorTheme)

        repo.setSyncReactorWithHudTheme(false)
        repo.setHudTheme(HudColorTheme.MATRIX_GREEN)
        val afterMatrixUnsynced = repo.preferences.first()
        assertEquals(HudColorTheme.MATRIX_GREEN, afterMatrixUnsynced.hudTheme)
        assertEquals(ReactorColorTheme.IRON_MAN_GOLD, afterMatrixUnsynced.reactorTheme)

        repo.setSyncReactorWithHudTheme(true)
        assertEquals(ReactorColorTheme.EMERALD_PULSE, repo.preferences.first().reactorTheme)
    }
}
