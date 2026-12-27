package com.example

import com.example.security.OwnerGuardEscalation
import com.example.security.OwnerGuardPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnerGuardPolicyTest {

    @Test
    fun escalatesThroughTwoWarningsAndLocksScreenOnThirdStrike() {
        val strike1 = OwnerGuardPolicy.recordUnauthorizedAttempt(currentStrikes = 0)
        assertEquals(1, strike1.strikeCount)
        assertEquals(OwnerGuardEscalation.WARNING_1, strike1.escalation)
        assertFalse(strike1.shouldLockScreen)

        val strike2 = OwnerGuardPolicy.recordUnauthorizedAttempt(currentStrikes = strike1.strikeCount)
        assertEquals(2, strike2.strikeCount)
        assertEquals(OwnerGuardEscalation.WARNING_2, strike2.escalation)
        assertFalse(strike2.shouldLockScreen)

        val strike3 = OwnerGuardPolicy.recordUnauthorizedAttempt(currentStrikes = strike2.strikeCount)
        assertEquals(3, strike3.strikeCount)
        assertEquals(OwnerGuardEscalation.LOCK_SCREEN_NOW, strike3.escalation)
        assertTrue(strike3.shouldLockScreen)

        val strike4 = OwnerGuardPolicy.recordUnauthorizedAttempt(currentStrikes = strike3.strikeCount)
        assertEquals(3, strike4.strikeCount)
        assertEquals(OwnerGuardEscalation.LOCK_SCREEN_NOW, strike4.escalation)
        assertTrue(strike4.shouldLockScreen)
    }

    @Test
    fun strictOwnerOnlyGuardBlocksAllNonOwnerCommandsAndAllowsVerifiedOwner() {
        // Non-sensitive and sensitive queries are both blocked when owner-only is active & session locked
        assertTrue(
            OwnerGuardPolicy.shouldGateCommand(
                isSecurityArmed = true,
                ownerOnlyModeEnabled = true,
                isSessionUnlocked = false,
                bypassBiometricGate = false,
                isSensitiveCommand = false,
                isSecurityUtilityCommand = false,
            ),
        )
        assertTrue(
            OwnerGuardPolicy.shouldGateCommand(
                isSecurityArmed = true,
                ownerOnlyModeEnabled = true,
                isSessionUnlocked = false,
                bypassBiometricGate = false,
                isSensitiveCommand = true,
                isSecurityUtilityCommand = false,
            ),
        )

        // Security utility commands (e.g. "Verify voice", "Enroll voice") remain reachable so owner can authenticate
        assertFalse(
            OwnerGuardPolicy.shouldGateCommand(
                isSecurityArmed = true,
                ownerOnlyModeEnabled = true,
                isSessionUnlocked = false,
                bypassBiometricGate = false,
                isSensitiveCommand = false,
                isSecurityUtilityCommand = true,
            ),
        )

        // Once the Mobile Owner verifies, everything is permitted
        assertFalse(
            OwnerGuardPolicy.shouldGateCommand(
                isSecurityArmed = true,
                ownerOnlyModeEnabled = true,
                isSessionUnlocked = true,
                bypassBiometricGate = false,
                isSensitiveCommand = true,
                isSecurityUtilityCommand = false,
            ),
        )
        assertFalse(
            OwnerGuardPolicy.shouldGateCommand(
                isSecurityArmed = true,
                ownerOnlyModeEnabled = true,
                isSessionUnlocked = true,
                bypassBiometricGate = false,
                isSensitiveCommand = false,
                isSecurityUtilityCommand = false,
            ),
        )

        // When strict owner-only is disabled, non-sensitive queries pass while sensitive commands still gate
        assertFalse(
            OwnerGuardPolicy.shouldGateCommand(
                isSecurityArmed = true,
                ownerOnlyModeEnabled = false,
                isSessionUnlocked = false,
                bypassBiometricGate = false,
                isSensitiveCommand = false,
                isSecurityUtilityCommand = false,
            ),
        )
        assertTrue(
            OwnerGuardPolicy.shouldGateCommand(
                isSecurityArmed = true,
                ownerOnlyModeEnabled = false,
                isSessionUnlocked = false,
                bypassBiometricGate = false,
                isSensitiveCommand = true,
                isSecurityUtilityCommand = false,
            ),
        )
    }

    @Test
    fun buildsBilingualWarningsWithScreenLockAnnouncementAndOwnerWelcome() {
        val w1Hi = OwnerGuardPolicy.buildWarningMessage(
            OwnerGuardPolicy.recordUnauthorizedAttempt(0),
            isHindi = true,
        )
        val w2Hi = OwnerGuardPolicy.buildWarningMessage(
            OwnerGuardPolicy.recordUnauthorizedAttempt(1),
            isHindi = true,
        )
        val w3Hi = OwnerGuardPolicy.buildWarningMessage(
            OwnerGuardPolicy.recordUnauthorizedAttempt(2),
            isHindi = true,
        )
        assertTrue(w1Hi.contains("1/3"))
        assertTrue(w2Hi.contains("2/3") && w2Hi.contains("स्क्रीन लॉक"))
        assertTrue(w3Hi.contains("3/3") && w3Hi.contains("मैं स्क्रीन लॉक कर दूंगी"))

        val w3En = OwnerGuardPolicy.buildWarningMessage(
            OwnerGuardPolicy.recordUnauthorizedAttempt(2),
            isHindi = false,
        )
        assertTrue(w3En.contains("3 of 3") && w3En.contains("lock the screen"))

        val welcomeHi = OwnerGuardPolicy.buildOwnerUnlockedMessage(isHindi = true)
        val welcomeEn = OwnerGuardPolicy.buildOwnerUnlockedMessage(isHindi = false)
        assertTrue(welcomeHi.contains("सब कुछ"))
        assertTrue(welcomeEn.contains("Owner"))
    }

    @Test
    fun respectsCustomStrangerWarningLimitsAndClampsBounds() {
        // Limit = 1 locks immediately on first unauthorized strike
        val singleLimit = OwnerGuardPolicy.recordUnauthorizedAttempt(currentStrikes = 0, maxWarnings = 1)
        assertEquals(1, singleLimit.strikeCount)
        assertEquals(1, singleLimit.maxWarnings)
        assertEquals(OwnerGuardEscalation.LOCK_SCREEN_NOW, singleLimit.escalation)
        assertTrue(singleLimit.shouldLockScreen)
        assertTrue(OwnerGuardPolicy.buildWarningMessage(singleLimit, isHindi = false).contains("1 of 1"))

        // Limit = 5 steps cleanly: WARNING_1 (1..3), WARNING_2 (4), LOCK_SCREEN_NOW (5)
        val s1 = OwnerGuardPolicy.recordUnauthorizedAttempt(0, maxWarnings = 5)
        val s3 = OwnerGuardPolicy.recordUnauthorizedAttempt(2, maxWarnings = 5)
        val s4 = OwnerGuardPolicy.recordUnauthorizedAttempt(3, maxWarnings = 5)
        val s5 = OwnerGuardPolicy.recordUnauthorizedAttempt(4, maxWarnings = 5)
        assertEquals(OwnerGuardEscalation.WARNING_1, s1.escalation)
        assertEquals(OwnerGuardEscalation.WARNING_1, s3.escalation)
        assertEquals(OwnerGuardEscalation.WARNING_2, s4.escalation)
        assertFalse(s4.shouldLockScreen)
        assertEquals(OwnerGuardEscalation.LOCK_SCREEN_NOW, s5.escalation)
        assertTrue(s5.shouldLockScreen)
        assertTrue(OwnerGuardPolicy.buildWarningMessage(s4, isHindi = true).contains("4/5"))
        assertTrue(OwnerGuardPolicy.buildWarningMessage(s5, isHindi = false).contains("5 of 5"))

        // Clamping out-of-range limits
        assertEquals(OwnerGuardPolicy.MIN_WARNING_LIMIT, OwnerGuardPolicy.clampWarningLimit(0))
        assertEquals(OwnerGuardPolicy.MAX_WARNING_LIMIT, OwnerGuardPolicy.clampWarningLimit(12))
    }
}
