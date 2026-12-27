package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.preferences.HudColorTheme
import com.example.data.preferences.ReactorColorTheme

@Immutable
data class ReactorPalette(
    val primary: Color,
    val secondary: Color,
    val thinking: Color,
    val speaking: Color,
)

fun reactorPaletteFor(theme: ReactorColorTheme, darkTheme: Boolean): ReactorPalette {
    return if (darkTheme) {
        when (theme) {
            ReactorColorTheme.NEON_BLUE -> ReactorPalette(
                primary = ArcCyan,
                secondary = ArcCyanSoft,
                thinking = SolarAmber,
                speaking = SignalEmerald,
            )
            ReactorColorTheme.IRON_MAN_GOLD -> ReactorPalette(
                primary = StarkGold,
                secondary = MarkCrimson,
                thinking = StarkAmberCore,
                speaking = MarkCrimson,
            )
            ReactorColorTheme.CYBERPUNK_PURPLE -> ReactorPalette(
                primary = CyberPurple,
                secondary = ArcCyan,
                thinking = CyberMagenta,
                speaking = ArcCyanSoft,
            )
            ReactorColorTheme.EMERALD_PULSE -> ReactorPalette(
                primary = SignalEmerald,
                secondary = EmeraldTeal,
                thinking = SolarAmber,
                speaking = ArcCyanSoft,
            )
            ReactorColorTheme.CRIMSON_OVERDRIVE -> ReactorPalette(
                primary = CrimsonCore,
                secondary = CrimsonFlame,
                thinking = SolarAmber,
                speaking = CyberMagenta,
            )
        }
    } else {
        when (theme) {
            ReactorColorTheme.NEON_BLUE -> ReactorPalette(
                primary = LabCyan,
                secondary = LabAzure,
                thinking = Color(0xFFD98200),
                speaking = EmeraldLab,
            )
            ReactorColorTheme.IRON_MAN_GOLD -> ReactorPalette(
                primary = StarkGoldLab,
                secondary = MarkCrimsonLab,
                thinking = SolarAmber,
                speaking = MarkCrimsonLab,
            )
            ReactorColorTheme.CYBERPUNK_PURPLE -> ReactorPalette(
                primary = CyberPurpleLab,
                secondary = LabCyan,
                thinking = CyberMagentaLab,
                speaking = LabAzure,
            )
            ReactorColorTheme.EMERALD_PULSE -> ReactorPalette(
                primary = EmeraldLab,
                secondary = EmeraldTealLab,
                thinking = Color(0xFFD98200),
                speaking = LabCyan,
            )
            ReactorColorTheme.CRIMSON_OVERDRIVE -> ReactorPalette(
                primary = CrimsonCoreLab,
                secondary = CrimsonFlameLab,
                thinking = Color(0xFFD98200),
                speaking = CyberMagentaLab,
            )
        }
    }
}

@Immutable
data class ArushiHudAccents(
    val isDarkHud: Boolean,
    val arcGlow: Color,
    val processingAmber: Color,
    val processingContainer: Color,
    val onlineEmerald: Color,
    val onlineContainer: Color,
    val alertCoral: Color,
    val alertContainer: Color,
    val subtleGrid: Color,
    val chartPalette: List<Color>,
    val hudGradientColors: List<Color> = listOf(
        Color(0xFF0A1628),
        Color(0xFF070F1D),
        VoidBlack,
    ),
    val navBarContainer: Color = DeepNavy,
    val starfieldTint: Color = Color(0xFFDDE6FF),
)

@Immutable
data class HudThemeBundle(
    val colorScheme: ColorScheme,
    val accents: ArushiHudAccents,
)

val LocalHudAccents = staticCompositionLocalOf {
    ArushiHudAccents(
        isDarkHud = true,
        arcGlow = ArcCyan,
        processingAmber = SolarAmber,
        processingContainer = SolarAmberContainer,
        onlineEmerald = SignalEmerald,
        onlineContainer = SignalEmeraldContainer,
        alertCoral = SignalCoral,
        alertContainer = SignalCoralContainer,
        subtleGrid = HudOutline,
        chartPalette = listOf(ArcCyan, SolarAmber, SignalEmerald, HudViolet, HudAzure, SignalCoral),
        hudGradientColors = listOf(Color(0xFF0D1D36), Color(0xFF081122), VoidBlack),
        navBarContainer = Color(0xFF070E1A),
        starfieldTint = ArcCyanSoft,
    )
}

fun hudThemeBundleFor(theme: HudColorTheme, darkTheme: Boolean): HudThemeBundle {
    return if (darkTheme) {
        when (theme) {
            HudColorTheme.CYBERPUNK_CYAN -> HudThemeBundle(
                colorScheme = darkColorScheme(
                    primary = ArcCyan,
                    onPrimary = VoidBlack,
                    primaryContainer = ArcCyanContainer,
                    onPrimaryContainer = ArcCyanSoft,
                    secondary = CyberMagenta,
                    onSecondary = VoidBlack,
                    secondaryContainer = Color(0xFF3E1029),
                    onSecondaryContainer = Color(0xFFFFB2CE),
                    tertiary = SignalEmerald,
                    onTertiary = VoidBlack,
                    tertiaryContainer = SignalEmeraldContainer,
                    onTertiaryContainer = SignalEmerald,
                    background = VoidBlack,
                    onBackground = IceWhite,
                    surface = DeepNavy,
                    onSurface = IceWhite,
                    surfaceVariant = HudSurface,
                    onSurfaceVariant = SlateMuted,
                    surfaceContainerHigh = HudSurfaceElevated,
                    outline = HudOutline,
                    outlineVariant = HudOutline,
                    error = SignalCoral,
                    onError = VoidBlack,
                    errorContainer = SignalCoralContainer,
                    onErrorContainer = SignalCoral,
                ),
                accents = ArushiHudAccents(
                    isDarkHud = true,
                    arcGlow = ArcCyan,
                    processingAmber = SolarAmber,
                    processingContainer = SolarAmberContainer,
                    onlineEmerald = SignalEmerald,
                    onlineContainer = SignalEmeraldContainer,
                    alertCoral = SignalCoral,
                    alertContainer = SignalCoralContainer,
                    subtleGrid = HudOutline,
                    chartPalette = listOf(ArcCyan, CyberMagenta, SignalEmerald, SolarAmber, HudAzure, SignalCoral),
                    hudGradientColors = listOf(Color(0xFF0C223B), Color(0xFF081224), VoidBlack, Color(0xFF04070D)),
                    navBarContainer = Color(0xFF070E1A),
                    starfieldTint = ArcCyanSoft,
                ),
            )
            HudColorTheme.IRON_MAN_GOLD_RED -> HudThemeBundle(
                colorScheme = darkColorScheme(
                    primary = StarkGold,
                    onPrimary = Color(0xFF1A0D00),
                    primaryContainer = Color(0xFF473100),
                    onPrimaryContainer = StarkAmberCore,
                    secondary = MarkCrimson,
                    onSecondary = Color(0xFF220406),
                    secondaryContainer = Color(0xFF4B1218),
                    onSecondaryContainer = Color(0xFFFFB3B6),
                    tertiary = StarkAmberCore,
                    onTertiary = Color(0xFF1A0D00),
                    tertiaryContainer = Color(0xFF3A2404),
                    onTertiaryContainer = StarkAmberCore,
                    background = Color(0xFF0C0506),
                    onBackground = Color(0xFFFFF6EA),
                    surface = Color(0xFF160A0C),
                    onSurface = Color(0xFFFFF6EA),
                    surfaceVariant = Color(0xFF211013),
                    onSurfaceVariant = Color(0xFFD6B9B0),
                    surfaceContainerHigh = Color(0xFF2E171B),
                    outline = Color(0xFF562826),
                    outlineVariant = Color(0xFF43201E),
                    error = SignalCoral,
                    onError = VoidBlack,
                    errorContainer = SignalCoralContainer,
                    onErrorContainer = SignalCoral,
                ),
                accents = ArushiHudAccents(
                    isDarkHud = true,
                    arcGlow = StarkGold,
                    processingAmber = StarkAmberCore,
                    processingContainer = Color(0xFF3D2A04),
                    onlineEmerald = SignalEmerald,
                    onlineContainer = SignalEmeraldContainer,
                    alertCoral = MarkCrimson,
                    alertContainer = Color(0xFF4A1016),
                    subtleGrid = Color(0xFF562826),
                    chartPalette = listOf(StarkGold, MarkCrimson, StarkAmberCore, Color(0xFFFF8A65), SignalEmerald, SignalCoral),
                    hudGradientColors = listOf(Color(0xFF2E1113), Color(0xFF1A090B), Color(0xFF0E0506), Color(0xFF090405)),
                    navBarContainer = Color(0xFF120709),
                    starfieldTint = StarkAmberCore,
                ),
            )
            HudColorTheme.MATRIX_GREEN -> HudThemeBundle(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF00FF66),
                    onPrimary = Color(0xFF001F0B),
                    primaryContainer = Color(0xFF073B1B),
                    onPrimaryContainer = Color(0xFF8CFFAF),
                    secondary = EmeraldTeal,
                    onSecondary = Color(0xFF00201A),
                    secondaryContainer = Color(0xFF08382F),
                    onSecondaryContainer = Color(0xFF8EFCE5),
                    tertiary = Color(0xFF76FF03),
                    onTertiary = Color(0xFF0D1F00),
                    tertiaryContainer = Color(0xFF1A3A05),
                    onTertiaryContainer = Color(0xFFBEFF8C),
                    background = Color(0xFF030A05),
                    onBackground = Color(0xFFE5FFE9),
                    surface = Color(0xFF07140B),
                    onSurface = Color(0xFFE5FFE9),
                    surfaceVariant = Color(0xFF0C1F12),
                    onSurfaceVariant = Color(0xFF8DC49D),
                    surfaceContainerHigh = Color(0xFF122C1A),
                    outline = Color(0xFF1D4D2C),
                    outlineVariant = Color(0xFF163A22),
                    error = SignalCoral,
                    onError = VoidBlack,
                    errorContainer = SignalCoralContainer,
                    onErrorContainer = SignalCoral,
                ),
                accents = ArushiHudAccents(
                    isDarkHud = true,
                    arcGlow = Color(0xFF00FF66),
                    processingAmber = Color(0xFFB2FF59),
                    processingContainer = Color(0xFF1F3806),
                    onlineEmerald = Color(0xFF00FF66),
                    onlineContainer = Color(0xFF073B1B),
                    alertCoral = SignalCoral,
                    alertContainer = SignalCoralContainer,
                    subtleGrid = Color(0xFF1D4D2C),
                    chartPalette = listOf(Color(0xFF00FF66), EmeraldTeal, Color(0xFF76FF03), ArcCyanSoft, SolarAmber, SignalCoral),
                    hudGradientColors = listOf(Color(0xFF0B2915), Color(0xFF06160B), Color(0xFF030B05), Color(0xFF020703)),
                    navBarContainer = Color(0xFF050F08),
                    starfieldTint = Color(0xFF8CFFAF),
                ),
            )
            HudColorTheme.NEON_AMETHYST -> HudThemeBundle(
                colorScheme = darkColorScheme(
                    primary = Color(0xFFC084FC),
                    onPrimary = Color(0xFF1B0633),
                    primaryContainer = Color(0xFF331559),
                    onPrimaryContainer = Color(0xFFECD6FF),
                    secondary = ArcCyan,
                    onSecondary = VoidBlack,
                    secondaryContainer = ArcCyanContainer,
                    onSecondaryContainer = ArcCyanSoft,
                    tertiary = CyberMagenta,
                    onTertiary = VoidBlack,
                    tertiaryContainer = Color(0xFF420E28),
                    onTertiaryContainer = Color(0xFFFFB8D6),
                    background = Color(0xFF070512),
                    onBackground = IceWhite,
                    surface = Color(0xFF100C24),
                    onSurface = IceWhite,
                    surfaceVariant = Color(0xFF171232),
                    onSurfaceVariant = Color(0xFFB1A5D6),
                    surfaceContainerHigh = Color(0xFF211A44),
                    outline = Color(0xFF382C6B),
                    outlineVariant = Color(0xFF2D2357),
                    error = SignalCoral,
                    onError = VoidBlack,
                    errorContainer = SignalCoralContainer,
                    onErrorContainer = SignalCoral,
                ),
                accents = ArushiHudAccents(
                    isDarkHud = true,
                    arcGlow = Color(0xFFC084FC),
                    processingAmber = SolarAmber,
                    processingContainer = SolarAmberContainer,
                    onlineEmerald = SignalEmerald,
                    onlineContainer = SignalEmeraldContainer,
                    alertCoral = SignalCoral,
                    alertContainer = SignalCoralContainer,
                    subtleGrid = Color(0xFF382C6B),
                    chartPalette = listOf(Color(0xFFC084FC), ArcCyan, CyberMagenta, SignalEmerald, SolarAmber, SignalCoral),
                    hudGradientColors = listOf(Color(0xFF1D133C), Color(0xFF110D26), Color(0xFF070713), Color(0xFF05050B)),
                    navBarContainer = Color(0xFF090714),
                    starfieldTint = Color(0xFFDDE6FF),
                ),
            )
            HudColorTheme.CRIMSON_OVERDRIVE -> HudThemeBundle(
                colorScheme = darkColorScheme(
                    primary = CrimsonCore,
                    onPrimary = Color(0xFF240309),
                    primaryContainer = Color(0xFF4D101B),
                    onPrimaryContainer = Color(0xFFFFB5C0),
                    secondary = CrimsonFlame,
                    onSecondary = Color(0xFF241000),
                    secondaryContainer = Color(0xFF472103),
                    onSecondaryContainer = Color(0xFFFFCC99),
                    tertiary = SolarAmber,
                    onTertiary = VoidBlack,
                    tertiaryContainer = SolarAmberContainer,
                    onTertiaryContainer = SolarAmber,
                    background = Color(0xFF0E0507),
                    onBackground = Color(0xFFFFF1F3),
                    surface = Color(0xFF180A0D),
                    onSurface = Color(0xFFFFF1F3),
                    surfaceVariant = Color(0xFF231015),
                    onSurfaceVariant = Color(0xFFD1AEB5),
                    surfaceContainerHigh = Color(0xFF31161D),
                    outline = Color(0xFF59222D),
                    outlineVariant = Color(0xFF451B24),
                    error = SignalCoral,
                    onError = VoidBlack,
                    errorContainer = SignalCoralContainer,
                    onErrorContainer = SignalCoral,
                ),
                accents = ArushiHudAccents(
                    isDarkHud = true,
                    arcGlow = CrimsonCore,
                    processingAmber = CrimsonFlame,
                    processingContainer = Color(0xFF472103),
                    onlineEmerald = SignalEmerald,
                    onlineContainer = SignalEmeraldContainer,
                    alertCoral = CrimsonCore,
                    alertContainer = Color(0xFF4D101B),
                    subtleGrid = Color(0xFF59222D),
                    chartPalette = listOf(CrimsonCore, CrimsonFlame, SolarAmber, CyberMagenta, SignalEmerald, ArcCyan),
                    hudGradientColors = listOf(Color(0xFF300D15), Color(0xFF1B080D), Color(0xFF0E0507), Color(0xFF080305)),
                    navBarContainer = Color(0xFF130609),
                    starfieldTint = Color(0xFFFFB5C0),
                ),
            )
        }
    } else {
        when (theme) {
            HudColorTheme.CYBERPUNK_CYAN -> HudThemeBundle(
                colorScheme = lightColorScheme(
                    primary = LabCyan,
                    onPrimary = LabSurface,
                    primaryContainer = LabCyanContainer,
                    onPrimaryContainer = LabInk,
                    secondary = CyberMagentaLab,
                    onSecondary = LabSurface,
                    secondaryContainer = Color(0xFFFFD8E7),
                    onSecondaryContainer = Color(0xFF4F0021),
                    tertiary = EmeraldLab,
                    onTertiary = LabSurface,
                    tertiaryContainer = Color(0xFFCFFAE2),
                    onTertiaryContainer = Color(0xFF003B1C),
                    background = LabFrost,
                    onBackground = LabInk,
                    surface = LabSurface,
                    onSurface = LabInk,
                    surfaceVariant = LabSurfaceElevated,
                    onSurfaceVariant = LabMuted,
                    surfaceContainerHigh = LabSurfaceElevated,
                    outline = LabOutline,
                    outlineVariant = LabOutline,
                    error = Color(0xFFC62848),
                    onError = LabSurface,
                    errorContainer = Color(0xFFFFDADF),
                    onErrorContainer = Color(0xFF5D081D),
                ),
                accents = ArushiHudAccents(
                    isDarkHud = false,
                    arcGlow = LabCyan,
                    processingAmber = Color(0xFFD98200),
                    processingContainer = Color(0xFFFFF0C7),
                    onlineEmerald = EmeraldLab,
                    onlineContainer = Color(0xFFCFFAE2),
                    alertCoral = Color(0xFFC62848),
                    alertContainer = Color(0xFFFFDADF),
                    subtleGrid = LabOutline,
                    chartPalette = listOf(LabCyan, CyberMagentaLab, EmeraldLab, Color(0xFFD98200), LabAzure, Color(0xFFC62848)),
                    hudGradientColors = listOf(LabFrost, LabSurface, LabFrost),
                    navBarContainer = LabSurface,
                    starfieldTint = LabCyan,
                ),
            )
            HudColorTheme.IRON_MAN_GOLD_RED -> HudThemeBundle(
                colorScheme = lightColorScheme(
                    primary = StarkGoldLab,
                    onPrimary = LabSurface,
                    primaryContainer = Color(0xFFFFEAB3),
                    onPrimaryContainer = Color(0xFF3E2700),
                    secondary = MarkCrimsonLab,
                    onSecondary = LabSurface,
                    secondaryContainer = Color(0xFFFFDAD6),
                    onSecondaryContainer = Color(0xFF520808),
                    tertiary = Color(0xFFD84315),
                    onTertiary = LabSurface,
                    tertiaryContainer = Color(0xFFFFDBCF),
                    onTertiaryContainer = Color(0xFF4A1300),
                    background = Color(0xFFFFF9F2),
                    onBackground = Color(0xFF23160E),
                    surface = LabSurface,
                    onSurface = Color(0xFF23160E),
                    surfaceVariant = Color(0xFFF9EFE4),
                    onSurfaceVariant = Color(0xFF6B5546),
                    surfaceContainerHigh = Color(0xFFF3E5D5),
                    outline = Color(0xFFE2CBB5),
                    outlineVariant = Color(0xFFEAD7C5),
                    error = Color(0xFFC62848),
                    onError = LabSurface,
                    errorContainer = Color(0xFFFFDADF),
                    onErrorContainer = Color(0xFF5D081D),
                ),
                accents = ArushiHudAccents(
                    isDarkHud = false,
                    arcGlow = StarkGoldLab,
                    processingAmber = Color(0xFFD98200),
                    processingContainer = Color(0xFFFFEAB3),
                    onlineEmerald = EmeraldLab,
                    onlineContainer = Color(0xFFCFFAE2),
                    alertCoral = MarkCrimsonLab,
                    alertContainer = Color(0xFFFFDAD6),
                    subtleGrid = Color(0xFFE2CBB5),
                    chartPalette = listOf(StarkGoldLab, MarkCrimsonLab, Color(0xFFD84315), EmeraldLab, LabAzure, Color(0xFFC62848)),
                    hudGradientColors = listOf(Color(0xFFFFF7EB), LabSurface, Color(0xFFFFF9F2)),
                    navBarContainer = LabSurface,
                    starfieldTint = StarkGoldLab,
                ),
            )
            HudColorTheme.MATRIX_GREEN -> HudThemeBundle(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF007A33),
                    onPrimary = LabSurface,
                    primaryContainer = Color(0xFFC8F9D8),
                    onPrimaryContainer = Color(0xFF003312),
                    secondary = EmeraldTealLab,
                    onSecondary = LabSurface,
                    secondaryContainer = Color(0xFFC6F4EE),
                    onSecondaryContainer = Color(0xFF003730),
                    tertiary = Color(0xFF2E7D32),
                    onTertiary = LabSurface,
                    tertiaryContainer = Color(0xFFD5F5D6),
                    onTertiaryContainer = Color(0xFF0A330C),
                    background = Color(0xFFF2FBF5),
                    onBackground = Color(0xFF0C2214),
                    surface = LabSurface,
                    onSurface = Color(0xFF0C2214),
                    surfaceVariant = Color(0xFFE3F5E9),
                    onSurfaceVariant = Color(0xFF416850),
                    surfaceContainerHigh = Color(0xFFD6EEDF),
                    outline = Color(0xFFB5DBC2),
                    outlineVariant = Color(0xFFC6E5D0),
                    error = Color(0xFFC62848),
                    onError = LabSurface,
                    errorContainer = Color(0xFFFFDADF),
                    onErrorContainer = Color(0xFF5D081D),
                ),
                accents = ArushiHudAccents(
                    isDarkHud = false,
                    arcGlow = Color(0xFF007A33),
                    processingAmber = Color(0xFFD98200),
                    processingContainer = Color(0xFFFFF0C7),
                    onlineEmerald = Color(0xFF007A33),
                    onlineContainer = Color(0xFFC8F9D8),
                    alertCoral = Color(0xFFC62848),
                    alertContainer = Color(0xFFFFDADF),
                    subtleGrid = Color(0xFFB5DBC2),
                    chartPalette = listOf(Color(0xFF007A33), EmeraldTealLab, Color(0xFF2E7D32), LabCyan, Color(0xFFD98200), Color(0xFFC62848)),
                    hudGradientColors = listOf(Color(0xFFEEFAF2), LabSurface, Color(0xFFF2FBF5)),
                    navBarContainer = LabSurface,
                    starfieldTint = Color(0xFF007A33),
                ),
            )
            HudColorTheme.NEON_AMETHYST -> HudThemeBundle(
                colorScheme = lightColorScheme(
                    primary = CyberPurpleLab,
                    onPrimary = LabSurface,
                    primaryContainer = Color(0xFFF1D9FF),
                    onPrimaryContainer = Color(0xFF390056),
                    secondary = LabCyan,
                    onSecondary = LabSurface,
                    secondaryContainer = LabCyanContainer,
                    onSecondaryContainer = LabInk,
                    tertiary = CyberMagentaLab,
                    onTertiary = LabSurface,
                    tertiaryContainer = Color(0xFFFFD8E7),
                    onTertiaryContainer = Color(0xFF4F0021),
                    background = Color(0xFFF7F4FD),
                    onBackground = Color(0xFF18102B),
                    surface = LabSurface,
                    onSurface = Color(0xFF18102B),
                    surfaceVariant = Color(0xFFEDE6FA),
                    onSurfaceVariant = Color(0xFF5D4F7A),
                    surfaceContainerHigh = Color(0xFFE4DAF8),
                    outline = Color(0xFFCFC0ED),
                    outlineVariant = Color(0xFFDDD2F3),
                    error = Color(0xFFC62848),
                    onError = LabSurface,
                    errorContainer = Color(0xFFFFDADF),
                    onErrorContainer = Color(0xFF5D081D),
                ),
                accents = ArushiHudAccents(
                    isDarkHud = false,
                    arcGlow = CyberPurpleLab,
                    processingAmber = Color(0xFFD98200),
                    processingContainer = Color(0xFFFFF0C7),
                    onlineEmerald = EmeraldLab,
                    onlineContainer = Color(0xFFCFFAE2),
                    alertCoral = Color(0xFFC62848),
                    alertContainer = Color(0xFFFFDADF),
                    subtleGrid = Color(0xFFCFC0ED),
                    chartPalette = listOf(CyberPurpleLab, LabCyan, CyberMagentaLab, EmeraldLab, Color(0xFFD98200), Color(0xFFC62848)),
                    hudGradientColors = listOf(Color(0xFFF4EFFD), LabSurface, Color(0xFFF7F4FD)),
                    navBarContainer = LabSurface,
                    starfieldTint = CyberPurpleLab,
                ),
            )
            HudColorTheme.CRIMSON_OVERDRIVE -> HudThemeBundle(
                colorScheme = lightColorScheme(
                    primary = CrimsonCoreLab,
                    onPrimary = LabSurface,
                    primaryContainer = Color(0xFFFFDADF),
                    onPrimaryContainer = Color(0xFF5D081D),
                    secondary = CrimsonFlameLab,
                    onSecondary = LabSurface,
                    secondaryContainer = Color(0xFFFFE0D3),
                    onSecondaryContainer = Color(0xFF4F1700),
                    tertiary = Color(0xFFD98200),
                    onTertiary = LabSurface,
                    tertiaryContainer = Color(0xFFFFF0C7),
                    onTertiaryContainer = Color(0xFF4F3700),
                    background = Color(0xFFFFF4F6),
                    onBackground = Color(0xFF280D12),
                    surface = LabSurface,
                    onSurface = Color(0xFF280D12),
                    surfaceVariant = Color(0xFFFCE8EC),
                    onSurfaceVariant = Color(0xFF724B53),
                    surfaceContainerHigh = Color(0xFFF6DCE1),
                    outline = Color(0xFFE7BFC7),
                    outlineVariant = Color(0xFFEFCFD6),
                    error = Color(0xFFC62848),
                    onError = LabSurface,
                    errorContainer = Color(0xFFFFDADF),
                    onErrorContainer = Color(0xFF5D081D),
                ),
                accents = ArushiHudAccents(
                    isDarkHud = false,
                    arcGlow = CrimsonCoreLab,
                    processingAmber = CrimsonFlameLab,
                    processingContainer = Color(0xFFFFE0D3),
                    onlineEmerald = EmeraldLab,
                    onlineContainer = Color(0xFFCFFAE2),
                    alertCoral = CrimsonCoreLab,
                    alertContainer = Color(0xFFFFDADF),
                    subtleGrid = Color(0xFFE7BFC7),
                    chartPalette = listOf(CrimsonCoreLab, CrimsonFlameLab, Color(0xFFD98200), CyberMagentaLab, EmeraldLab, LabAzure),
                    hudGradientColors = listOf(Color(0xFFFFF0F3), LabSurface, Color(0xFFFFF4F6)),
                    navBarContainer = LabSurface,
                    starfieldTint = CrimsonCoreLab,
                ),
            )
        }
    }
}

private val ArushiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun ArushiTheme(
    darkTheme: Boolean = true,
    hudTheme: HudColorTheme = HudColorTheme.CYBERPUNK_CYAN,
    content: @Composable () -> Unit,
) {
    val bundle = hudThemeBundleFor(theme = hudTheme, darkTheme = darkTheme)

    CompositionLocalProvider(LocalHudAccents provides bundle.accents) {
        MaterialTheme(
            colorScheme = bundle.colorScheme,
            typography = ArushiTypography,
            shapes = ArushiShapes,
            content = content,
        )
    }
}

