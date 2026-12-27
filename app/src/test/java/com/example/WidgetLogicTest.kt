package com.example

import com.example.data.preferences.AppLanguage
import com.example.data.preferences.ReactorColorTheme
import com.example.widget.WidgetOfflineLogic
import com.example.widget.WidgetSizeTier
import com.example.widget.resolveWidgetPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetLogicTest {

    @Test
    fun resolveWidgetTier_classifiesCompactStandardExpanded() {
        assertEquals(WidgetSizeTier.COMPACT, WidgetOfflineLogic.resolveWidgetTier(160f, 110f))
        assertEquals(WidgetSizeTier.COMPACT, WidgetOfflineLogic.resolveWidgetTier(240f, 115f))
        assertEquals(WidgetSizeTier.STANDARD, WidgetOfflineLogic.resolveWidgetTier(260f, 145f))
        assertEquals(WidgetSizeTier.EXPANDED, WidgetOfflineLogic.resolveWidgetTier(280f, 220f))
    }

    @Test
    fun computeMuteToggleResult_mutesAndRestoresPreviousLevel() {
        val (mutedTarget, savedLevel) = WidgetOfflineLogic.computeMuteToggleResult(
            currentVolume = 9,
            minVolume = 0,
            maxVolume = 15,
            savedRestoreVolume = 7,
        )
        assertEquals(0, mutedTarget)
        assertEquals(9, savedLevel)

        val (restoredTarget, _) = WidgetOfflineLogic.computeMuteToggleResult(
            currentVolume = 0,
            minVolume = 0,
            maxVolume = 15,
            savedRestoreVolume = savedLevel,
        )
        assertEquals(9, restoredTarget)
    }

    @Test
    fun computeMuteToggleResult_unmuteWithoutSavedFallsBackToMidpoint() {
        val (restoredTarget, _) = WidgetOfflineLogic.computeMuteToggleResult(
            currentVolume = 0,
            minVolume = 0,
            maxVolume = 15,
            savedRestoreVolume = 0,
        )
        assertEquals(8, restoredTarget)
    }

    @Test
    fun computeVolumeStepUp_incrementsAndClampsAtMax() {
        val stepped = WidgetOfflineLogic.computeVolumeStepUp(
            currentVolume = 5,
            minVolume = 0,
            maxVolume = 15,
        )
        assertTrue(stepped > 5 && stepped <= 15)

        val clamped = WidgetOfflineLogic.computeVolumeStepUp(
            currentVolume = 15,
            minVolume = 0,
            maxVolume = 15,
        )
        assertEquals(15, clamped)
    }

    @Test
    fun biometricGateBlocksOnlyWhenArmedAndExpired() {
        assertFalse(WidgetOfflineLogic.isDirectToggleBlockedByBiometrics(false, 0L, 1_000L))
        assertTrue(WidgetOfflineLogic.isDirectToggleBlockedByBiometrics(true, 0L, 1_000L))
        assertTrue(WidgetOfflineLogic.isDirectToggleBlockedByBiometrics(true, 1_000L, 1_000L))
        assertFalse(WidgetOfflineLogic.isDirectToggleBlockedByBiometrics(true, 5_000L, 1_000L))
    }

    @Test
    fun formatTelemetryPill_formatsOnlineAndOfflineInBothLanguages() {
        val enOffline = WidgetOfflineLogic.formatTelemetryPill(true, "Offline", 82, AppLanguage.ENGLISH)
        assertEquals("OFFLINE READY · 82%", enOffline)

        val hiOffline = WidgetOfflineLogic.formatTelemetryPill(true, "Offline", 64, AppLanguage.HINDI)
        assertEquals("ऑफ़लाइन तैयार · 64%", hiOffline)

        val enOnline = WidgetOfflineLogic.formatTelemetryPill(false, "Wi-Fi", 95, AppLanguage.ENGLISH)
        assertEquals("WI-FI · 95%", enOnline)
    }

    @Test
    fun resolveWidgetPalette_producesDistinctPrimaryColorsForAllThemes() {
        val darkPrimaries = ReactorColorTheme.entries.map {
            resolveWidgetPalette(it, darkHud = true).primary
        }.toSet()
        assertEquals(ReactorColorTheme.entries.size, darkPrimaries.size)

        val lightPalette = resolveWidgetPalette(ReactorColorTheme.IRON_MAN_GOLD, darkHud = false)
        val darkPalette = resolveWidgetPalette(ReactorColorTheme.IRON_MAN_GOLD, darkHud = true)
        assertNotEquals(lightPalette.background, darkPalette.background)
    }
}
