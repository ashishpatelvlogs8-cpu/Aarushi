package com.example.widget

import androidx.compose.ui.graphics.Color
import com.example.data.preferences.ReactorColorTheme
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanContainer
import com.example.ui.theme.ArcCyanSoft
import com.example.ui.theme.CrimsonCore
import com.example.ui.theme.CrimsonCoreLab
import com.example.ui.theme.CrimsonFlame
import com.example.ui.theme.CrimsonFlameLab
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.CyberMagentaLab
import com.example.ui.theme.CyberPurple
import com.example.ui.theme.CyberPurpleLab
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.EmeraldLab
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.EmeraldTealLab
import com.example.ui.theme.HudOutline
import com.example.ui.theme.HudSurface
import com.example.ui.theme.HudSurfaceElevated
import com.example.ui.theme.IceWhite
import com.example.ui.theme.LabAzure
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabFrost
import com.example.ui.theme.LabInk
import com.example.ui.theme.LabMuted
import com.example.ui.theme.LabOutline
import com.example.ui.theme.LabSurface
import com.example.ui.theme.LabSurfaceElevated
import com.example.ui.theme.MarkCrimson
import com.example.ui.theme.MarkCrimsonLab
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCoralContainer
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarAmberContainer
import com.example.ui.theme.StarkGold
import com.example.ui.theme.StarkGoldLab
import com.example.ui.theme.VoidBlack

data class ArushiWidgetPalette(
    val background: Color,
    val cardBg: Color,
    val heroBg: Color,
    val tileBg: Color,
    val tileActiveBg: Color,
    val outline: Color,
    val primary: Color,
    val secondary: Color,
    val onPrimary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val onlineText: Color,
    val onlineBg: Color,
    val offlineText: Color,
    val offlineBg: Color,
    val alertText: Color,
    val alertBg: Color,
)

fun resolveWidgetPalette(
    reactorTheme: ReactorColorTheme,
    darkHud: Boolean,
): ArushiWidgetPalette {
    val accentPair = if (darkHud) {
        when (reactorTheme) {
            ReactorColorTheme.NEON_BLUE -> ArcCyan to ArcCyanSoft
            ReactorColorTheme.IRON_MAN_GOLD -> StarkGold to MarkCrimson
            ReactorColorTheme.CYBERPUNK_PURPLE -> CyberPurple to CyberMagenta
            ReactorColorTheme.EMERALD_PULSE -> SignalEmerald to EmeraldTeal
            ReactorColorTheme.CRIMSON_OVERDRIVE -> CrimsonCore to CrimsonFlame
        }
    } else {
        when (reactorTheme) {
            ReactorColorTheme.NEON_BLUE -> LabCyan to LabAzure
            ReactorColorTheme.IRON_MAN_GOLD -> StarkGoldLab to MarkCrimsonLab
            ReactorColorTheme.CYBERPUNK_PURPLE -> CyberPurpleLab to CyberMagentaLab
            ReactorColorTheme.EMERALD_PULSE -> EmeraldLab to EmeraldTealLab
            ReactorColorTheme.CRIMSON_OVERDRIVE -> CrimsonCoreLab to CrimsonFlameLab
        }
    }

    val (primary, secondary) = accentPair
    return if (darkHud) {
        ArushiWidgetPalette(
            background = VoidBlack,
            cardBg = DeepNavy,
            heroBg = HudSurfaceElevated,
            tileBg = HudSurface,
            tileActiveBg = ArcCyanContainer,
            outline = HudOutline,
            primary = primary,
            secondary = secondary,
            onPrimary = VoidBlack,
            textPrimary = IceWhite,
            textSecondary = SlateMuted,
            onlineText = SignalEmerald,
            onlineBg = SignalEmeraldContainer,
            offlineText = SolarAmber,
            offlineBg = SolarAmberContainer,
            alertText = SignalCoral,
            alertBg = SignalCoralContainer,
        )
    } else {
        ArushiWidgetPalette(
            background = LabFrost,
            cardBg = LabSurface,
            heroBg = LabSurfaceElevated,
            tileBg = LabSurfaceElevated,
            tileActiveBg = primary.copy(alpha = 0.16f),
            outline = LabOutline,
            primary = primary,
            secondary = secondary,
            onPrimary = LabSurface,
            textPrimary = LabInk,
            textSecondary = LabMuted,
            onlineText = EmeraldLab,
            onlineBg = Color(0xFFCFFAE2),
            offlineText = Color(0xFF9C5700),
            offlineBg = Color(0xFFFFF0C7),
            alertText = Color(0xFFC62848),
            alertBg = Color(0xFFFFDADF),
        )
    }
}
