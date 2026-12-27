package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.ReactorColorTheme
import com.example.ui.CorePhase
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.reactorPaletteFor
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object HudVisualizerMath {
    fun isVisualizerActive(phase: CorePhase, isMuted: Boolean): Boolean {
        return !isMuted && (phase == CorePhase.LISTENING || phase == CorePhase.SPEAKING)
    }

    fun computeVisualizerEnergy(
        phase: CorePhase,
        rmsDb: Float,
        speakingEnergy: Float,
        isMuted: Boolean,
    ): Float {
        if (isMuted) return 0f
        return when (phase) {
            CorePhase.LISTENING -> (0.28f + rmsDb.coerceIn(0f, 1f) * 0.72f).coerceIn(0f, 1f)
            CorePhase.SPEAKING -> (0.36f + speakingEnergy.coerceIn(0f, 1f) * 0.64f).coerceIn(0f, 1f)
            CorePhase.THINKING -> 0.22f
            CorePhase.IDLE -> 0f
        }
    }

    fun radialBarAmplitude(
        index: Int,
        totalBars: Int,
        wavePhase: Float,
        energy: Float,
    ): Float {
        if (totalBars <= 0 || energy <= 0.001f) return 0.08f
        val angle = (2f * PI.toFloat() * index) / totalBars.toFloat()
        val harmonic1 = (sin(angle * 3f - wavePhase * 2.1f) + 1f) * 0.5f
        val harmonic2 = (cos(angle * 5f + wavePhase * 3.0f) + 1f) * 0.5f
        val harmonic3 = (sin(angle * 8f - wavePhase * 1.4f) + 1f) * 0.5f
        val blended = harmonic1 * 0.45f + harmonic2 * 0.35f + harmonic3 * 0.20f
        return (0.14f + energy.coerceIn(0f, 1f) * (0.24f + 0.62f * blended)).coerceIn(0.08f, 1f)
    }

    fun linearBarAmplitude(
        index: Int,
        totalBars: Int,
        wavePhase: Float,
        energy: Float,
    ): Float {
        if (totalBars <= 0) return 0.12f
        val centerIdx = (totalBars - 1) / 2f
        val distanceNorm = 1f - (abs(index - centerIdx) / (centerIdx + 1f))
        val harmonic1 = (sin(wavePhase * 1.9f + index * 0.62f) + 1f) * 0.5f
        val harmonic2 = (cos(wavePhase * 2.6f - index * 0.95f) + 1f) * 0.5f
        val envelope = 0.32f + 0.68f * distanceNorm
        val wave = 0.42f + 0.58f * (harmonic1 * 0.62f + harmonic2 * 0.38f)
        return (0.12f + energy.coerceIn(0f, 1f) * envelope * wave).coerceIn(0.10f, 1f)
    }
}

/**
 * Advanced tactical HUD audio visualizer arc ring wrapping the central assistant orb or mic button.
 * Expands smoothly when [phase] is [CorePhase.LISTENING] or [CorePhase.SPEAKING], rendering:
 * - Calibrated radial degree ticks
 * - Counter-rotating segmented tactical HUD arcs
 * - Live circular audio spectrum bars reacting to [rmsDb] and [speakingEnergy]
 * - Closed harmonic polar soundwave halo
 */
@Composable
fun HudAudioVisualizerRing(
    phase: CorePhase,
    rmsDb: Float,
    speakingEnergy: Float = 0f,
    reactorTheme: ReactorColorTheme = ReactorColorTheme.NEON_BLUE,
    isMuted: Boolean = false,
    ringSize: Dp = 276.dp,
    isFemaleTheme: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val hudAccents = LocalHudAccents.current
    val palette = reactorPaletteFor(reactorTheme, hudAccents.isDarkHud)
    val isActive = HudVisualizerMath.isVisualizerActive(phase, isMuted)

    val presence by animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "hudVisualizerPresence",
    )

    val smoothRms by animateFloatAsState(
        targetValue = if (isMuted) 0f else rmsDb.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
        label = "hudVisualizerRms",
    )

    val smoothSpeaking by animateFloatAsState(
        targetValue = if (isMuted) 0f else speakingEnergy.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 500f),
        label = "hudVisualizerSpeaking",
    )

    val targetPrimaryColor = when {
        isMuted -> MaterialTheme.colorScheme.outline
        isFemaleTheme && phase == CorePhase.SPEAKING -> Color(0xFF4DE2FF)
        isFemaleTheme -> Color(0xFF9F7BFF)
        phase == CorePhase.SPEAKING -> palette.speaking
        phase == CorePhase.LISTENING -> palette.primary
        phase == CorePhase.THINKING -> palette.thinking
        else -> palette.primary.copy(alpha = 0.5f)
    }
    val primaryColor by animateColorAsState(
        targetValue = targetPrimaryColor,
        animationSpec = tween(durationMillis = 260),
        label = "hudRingPrimaryColor",
    )

    val targetSecondaryColor = when {
        isMuted -> MaterialTheme.colorScheme.outline
        isFemaleTheme && phase == CorePhase.SPEAKING -> Color(0xFFE1B8FF)
        isFemaleTheme -> Color(0xFF66D8FF)
        phase == CorePhase.SPEAKING -> palette.primary
        else -> palette.secondary
    }
    val secondaryColor by animateColorAsState(
        targetValue = targetSecondaryColor,
        animationSpec = tween(durationMillis = 260),
        label = "hudRingSecondaryColor",
    )

    val transition = rememberInfiniteTransition(label = "hudAudioRing")
    val outerRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (phase) {
                    CorePhase.SPEAKING -> 4200
                    CorePhase.LISTENING -> 5600
                    CorePhase.THINKING -> 2800
                    CorePhase.IDLE -> 14000
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "hudRingOuterRotation",
    )
    val innerRotation by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (phase) {
                    CorePhase.SPEAKING -> 3400
                    CorePhase.LISTENING -> 4400
                    CorePhase.THINKING -> 2200
                    CorePhase.IDLE -> 11000
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "hudRingInnerRotation",
    )
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (phase == CorePhase.SPEAKING) 950 else 1250,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "hudRingWavePhase",
    )

    val waveDesc = stringResource(R.string.hud_wave_desc)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(ringSize)
            .testTag("hud_audio_visualizer_ring"),
    ) {
        Canvas(
            modifier = Modifier
                .size(ringSize)
                .semantics { contentDescription = waveDesc },
        ) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val energy = HudVisualizerMath.computeVisualizerEnergy(
                phase = phase,
                rmsDb = smoothRms,
                speakingEnergy = smoothSpeaking,
                isMuted = isMuted,
            )

            val outerArcRadius = minDim * 0.48f
            val spectrumBaseRadius = minDim * 0.422f
            val innerArcRadius = minDim * 0.392f

            // Subtle standby reticle when idle, brightening seamlessly when listening or speaking
            val reticleAlpha = 0.14f + presence * 0.24f
            drawCircle(
                color = primaryColor.copy(alpha = reticleAlpha),
                radius = innerArcRadius,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )

            // Precision degree ticks around the perimeter
            val tickCount = 60
            for (i in 0 until tickCount) {
                val deg = i * (360f / tickCount) + outerRotation * 0.15f
                val rad = Math.toRadians(deg.toDouble())
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()
                val isMajor = i % 5 == 0
                val tickInner = outerArcRadius - if (isMajor) 5.5.dp.toPx() else 3.dp.toPx()
                val tickOuter = outerArcRadius
                val tickAlpha = (if (isMajor) 0.34f else 0.16f) + presence * (if (isMajor) 0.42f else 0.22f)
                drawLine(
                    color = primaryColor.copy(alpha = tickAlpha),
                    start = Offset(center.x + tickInner * cosA, center.y + tickInner * sinA),
                    end = Offset(center.x + tickOuter * cosA, center.y + tickOuter * sinA),
                    strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Counter-rotating tactical HUD segmented arc brackets
            val outerArcSize = Size(outerArcRadius * 2f, outerArcRadius * 2f)
            val outerArcTopLeft = Offset(center.x - outerArcRadius, center.y - outerArcRadius)
            val arcAngles = listOf(0f to 58f, 120f to 42f, 232f to 64f)
            arcAngles.forEach { (offsetDeg, sweep) ->
                val startAngle = outerRotation + offsetDeg
                drawArc(
                    color = primaryColor.copy(alpha = 0.22f + presence * 0.68f),
                    startAngle = startAngle,
                    sweepAngle = sweep + presence * 10f * energy,
                    useCenter = false,
                    topLeft = outerArcTopLeft,
                    size = outerArcSize,
                    style = Stroke(width = (2.0 + presence * 1.2).dp.toPx(), cap = StrokeCap.Round),
                )
            }

            val innerArcSize = Size(innerArcRadius * 2f, innerArcRadius * 2f)
            val innerArcTopLeft = Offset(center.x - innerArcRadius, center.y - innerArcRadius)
            val innerArcAngles = listOf(18f to 36f, 108f to 48f, 198f to 36f, 288f to 48f)
            innerArcAngles.forEach { (offsetDeg, sweep) ->
                drawArc(
                    color = secondaryColor.copy(alpha = 0.16f + presence * 0.62f),
                    startAngle = innerRotation + offsetDeg,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = innerArcTopLeft,
                    size = innerArcSize,
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            if (presence > 0.02f) {
                // Radial FFT-style spectrum bars reacting to live speech energy
                val barCount = 56
                val maxBarReach = minDim * 0.068f
                val inwardReach = minDim * 0.016f
                val strokePx = (minDim * 0.008f).coerceIn(1.6.dp.toPx(), 3.dp.toPx())

                val polarWavePath = Path()
                for (i in 0 until barCount) {
                    val deg = i * (360f / barCount)
                    val rad = Math.toRadians(deg.toDouble())
                    val cosA = cos(rad).toFloat()
                    val sinA = sin(rad).toFloat()

                    val amp = HudVisualizerMath.radialBarAmplitude(
                        index = i,
                        totalBars = barCount,
                        wavePhase = wavePhase,
                        energy = energy,
                    ) * presence

                    val startRadius = spectrumBaseRadius - inwardReach * amp
                    val endRadius = spectrumBaseRadius + maxBarReach * amp
                    val barColor = if (i % 2 == 0) primaryColor else secondaryColor

                    drawLine(
                        color = barColor.copy(alpha = (0.35f + 0.60f * amp) * presence),
                        start = Offset(center.x + startRadius * cosA, center.y + startRadius * sinA),
                        end = Offset(center.x + endRadius * cosA, center.y + endRadius * sinA),
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round,
                    )

                    val waveRadius = spectrumBaseRadius + maxBarReach * (0.22f + 0.68f * amp)
                    val wx = center.x + waveRadius * cosA
                    val wy = center.y + waveRadius * sinA
                    if (i == 0) {
                        polarWavePath.moveTo(wx, wy)
                    } else {
                        polarWavePath.lineTo(wx, wy)
                    }
                }
                polarWavePath.close()

                drawPath(
                    path = polarWavePath,
                    color = secondaryColor.copy(alpha = 0.28f * presence),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )
                drawPath(
                    path = polarWavePath,
                    color = primaryColor.copy(alpha = 0.78f * presence),
                    style = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }

        content()
    }
}

/**
 * Horizontal advanced HUD waveform & spectrum telemetry bar rendered when the assistant is
 * actively listening or speaking.
 */
@Composable
fun HudWaveformRibbon(
    phase: CorePhase,
    rmsDb: Float,
    speakingEnergy: Float = 0f,
    reactorTheme: ReactorColorTheme = ReactorColorTheme.NEON_BLUE,
    isMuted: Boolean = false,
    isFemaleTheme: Boolean = false,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val hudAccents = LocalHudAccents.current
    val palette = reactorPaletteFor(reactorTheme, hudAccents.isDarkHud)

    val smoothRms by animateFloatAsState(
        targetValue = if (isMuted) 0f else rmsDb.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 560f),
        label = "hudLinearRms",
    )
    val smoothSpeaking by animateFloatAsState(
        targetValue = if (isMuted) 0f else speakingEnergy.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "hudLinearSpeaking",
    )

    val primaryColor = when {
        isMuted -> MaterialTheme.colorScheme.outline
        isFemaleTheme && phase == CorePhase.SPEAKING -> Color(0xFF4DE2FF)
        isFemaleTheme -> Color(0xFF9F7BFF)
        phase == CorePhase.SPEAKING -> palette.speaking
        else -> palette.primary
    }
    val secondaryColor = when {
        isMuted -> MaterialTheme.colorScheme.outline
        isFemaleTheme && phase == CorePhase.SPEAKING -> Color(0xFFE1B8FF)
        isFemaleTheme -> Color(0xFF66D8FF)
        phase == CorePhase.SPEAKING -> palette.primary
        else -> palette.secondary
    }

    val transition = rememberInfiniteTransition(label = "hudLinearWave")
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (phase == CorePhase.SPEAKING) 900 else 1200,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "hudLinearWavePhase",
    )
    val dotPulse by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hudLiveDotPulse",
    )

    val modeLabel = if (phase == CorePhase.SPEAKING) {
        stringResource(R.string.hud_wave_speaking)
    } else {
        stringResource(R.string.hud_wave_listening)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = primaryColor.copy(alpha = if (hudAccents.isDarkHud) 0.10f else 0.08f),
        border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.42f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("hud_audio_waveform_ribbon"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Canvas(modifier = Modifier.size(8.dp)) {
                    drawCircle(
                        color = primaryColor.copy(alpha = dotPulse),
                        radius = size.minDimension * 0.5f,
                    )
                }
                Text(
                    text = modeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = primaryColor,
                )
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(if (compact) 22.dp else 28.dp),
            ) {
                val energy = HudVisualizerMath.computeVisualizerEnergy(
                    phase = phase,
                    rmsDb = smoothRms,
                    speakingEnergy = smoothSpeaking,
                    isMuted = isMuted,
                )
                val midY = size.height / 2f

                // Baseline HUD guide
                drawLine(
                    color = primaryColor.copy(alpha = 0.22f),
                    start = Offset(0f, midY),
                    end = Offset(size.width, midY),
                    strokeWidth = 1.dp.toPx(),
                )

                // Center-mirrored equalizer bars
                val barCount = 29
                val stepX = size.width / (barCount + 1)
                val barStroke = (stepX * 0.42f).coerceIn(1.6.dp.toPx(), 3.2.dp.toPx())

                for (i in 0 until barCount) {
                    val amp = HudVisualizerMath.linearBarAmplitude(
                        index = i,
                        totalBars = barCount,
                        wavePhase = wavePhase,
                        energy = energy,
                    )
                    val barH = size.height * amp
                    val x = stepX * (i + 1)
                    val topY = (size.height - barH) / 2f
                    val barColor = if (i % 2 == 0) primaryColor else secondaryColor
                    drawLine(
                        color = barColor.copy(alpha = 0.35f + 0.55f * amp),
                        start = Offset(x, topY),
                        end = Offset(x, topY + barH),
                        strokeWidth = barStroke,
                        cap = StrokeCap.Round,
                    )
                }

                // Smooth oscilloscope sine ribbon overlay
                val wavePath = Path()
                val samples = 48
                for (s in 0..samples) {
                    val t = s.toFloat() / samples.toFloat()
                    val x = size.width * t
                    val taper = sin(t * PI.toFloat())
                    val dy = sin(t * 4f * PI.toFloat() - wavePhase * 2f) *
                        (size.height * 0.38f * energy * taper)
                    val y = midY + dy
                    if (s == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
                }
                drawPath(
                    path = wavePath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.1f),
                            secondaryColor.copy(alpha = 0.92f),
                            primaryColor.copy(alpha = 0.92f),
                            secondaryColor.copy(alpha = 0.1f),
                        ),
                    ),
                    style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
}
