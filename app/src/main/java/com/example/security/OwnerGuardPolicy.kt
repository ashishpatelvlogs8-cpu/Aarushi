package com.example.security

enum class OwnerGuardEscalation {
    WARNING_1,
    WARNING_2,
    LOCK_SCREEN_NOW,
}

data class OwnerGuardDecision(
    val strikeCount: Int,
    val maxWarnings: Int = OwnerGuardPolicy.MAX_WARNINGS_BEFORE_LOCK,
    val escalation: OwnerGuardEscalation,
    val shouldLockScreen: Boolean,
)

object OwnerGuardPolicy {
    const val MIN_WARNING_LIMIT = 1
    const val MAX_WARNING_LIMIT = 5
    const val DEFAULT_WARNING_LIMIT = 3
    const val MAX_WARNINGS_BEFORE_LOCK = DEFAULT_WARNING_LIMIT

    fun clampWarningLimit(limit: Int): Int = limit.coerceIn(MIN_WARNING_LIMIT, MAX_WARNING_LIMIT)

    fun recordUnauthorizedAttempt(
        currentStrikes: Int,
        maxWarnings: Int = DEFAULT_WARNING_LIMIT,
    ): OwnerGuardDecision {
        val limit = clampWarningLimit(maxWarnings)
        val next = (currentStrikes.coerceAtLeast(0) + 1).coerceAtMost(limit)
        return when {
            next >= limit -> OwnerGuardDecision(
                strikeCount = limit,
                maxWarnings = limit,
                escalation = OwnerGuardEscalation.LOCK_SCREEN_NOW,
                shouldLockScreen = true,
            )
            next == limit - 1 -> OwnerGuardDecision(
                strikeCount = next,
                maxWarnings = limit,
                escalation = OwnerGuardEscalation.WARNING_2,
                shouldLockScreen = false,
            )
            else -> OwnerGuardDecision(
                strikeCount = next,
                maxWarnings = limit,
                escalation = OwnerGuardEscalation.WARNING_1,
                shouldLockScreen = false,
            )
        }
    }

    fun shouldGateCommand(
        isSecurityArmed: Boolean,
        ownerOnlyModeEnabled: Boolean,
        isSessionUnlocked: Boolean,
        bypassBiometricGate: Boolean,
        isSensitiveCommand: Boolean,
        isSecurityUtilityCommand: Boolean,
    ): Boolean {
        if (!isSecurityArmed) return false
        if (bypassBiometricGate) return false
        if (isSessionUnlocked) return false
        if (isSecurityUtilityCommand) return false
        return if (ownerOnlyModeEnabled) true else isSensitiveCommand
    }

    fun buildWarningMessage(
        decision: OwnerGuardDecision,
        isHindi: Boolean,
    ): String {
        val step = decision.strikeCount
        val total = decision.maxWarnings.coerceAtLeast(1)
        return when (decision.escalation) {
            OwnerGuardEscalation.WARNING_1 -> if (isHindi) {
                "चेतावनी $step/$total: आप मोबाइल ओनर नहीं हैं। बिना ओनर की आवाज़ सत्यापित हुए मैं कोई भी कमांड नहीं चलाऊंगी। कृपया पहले अपनी आवाज़ सत्यापित करें।"
            } else {
                "Warning $step of $total: You are not verified as the mobile owner. I will not execute any command until the owner unlocks voice access."
            }

            OwnerGuardEscalation.WARNING_2 -> if (isHindi) {
                "चेतावनी $step/$total: आखिरी चेतावनी! सिर्फ़ मोबाइल ओनर ही मुझसे काम करवा सकते हैं। अगर आपने दोबारा कोशिश की तो मैं स्क्रीन लॉक कर दूंगी!"
            } else {
                "Warning $step of $total: Final warning! Only the verified mobile owner may command Arushi. Try again and I will lock the screen!"
            }

            OwnerGuardEscalation.LOCK_SCREEN_NOW -> if (isHindi) {
                "चेतावनी $step/$total: आपने मेरी चेतावनी नहीं मानी। मैं स्क्रीन लॉक कर दूंगी — अब स्क्रीन लॉक की जा रही है!"
            } else {
                "Warning $step of $total: Repeated unauthorized attempts detected. I will lock the screen now — locking screen!"
            }
        }
    }

    fun buildOwnerUnlockedMessage(isHindi: Boolean): String {
        return if (isHindi) {
            "स्वागत है मालिक! आपकी आवाज़ सत्यापित हो गई है। अब आप जो भी बोलेंगे, मैं सब कुछ करूँगी।"
        } else {
            "Welcome back, Owner! Your voiceprint is verified — full command access is unlocked for you."
        }
    }
}
