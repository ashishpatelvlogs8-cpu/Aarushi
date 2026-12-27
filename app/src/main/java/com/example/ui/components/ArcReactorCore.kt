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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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

private val IrisGoldenInner = Color(0xFFFFEA8A)
private val IrisAmberMid = Color(0xFFF3A833)
private val IrisWarmHalo = Color(0xFFDF943E)
private val IrisTealRay = Color(0xFF42DFD5)
private val IrisTealDeep = Color(0xFF106A6A)
private val IrisScleraDark = Color(0xFF0A2428)
private val IrisScleraEdge = Color(0xFF16434A)
private val IrisPupilVoid = Color(0xFF030409)

@Composable
fun ArcReactorCore(
    phase: CorePhase,
    rmsDb: Float,
    hapticsEnabled: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    reactorTheme: ReactorColorTheme = ReactorColorTheme.NEON_BLUE,
    coreSize: Dp = 216.dp,
    testTag: String = "voice_core_button",
    isMuted: Boolean = false,
) {
    val hudAccents = LocalHudAccents.current
    val reactorPalette = reactorPaletteFor(reactorTheme, hudAccents.isDarkHud)
    val haptics = LocalHapticFeedback.current
    val coreDescription = stringResource(R.string.core_orb_desc)

    val isDefaultCosmic = reactorTheme == ReactorColorTheme.NEON_BLUE

    val targetRayOuterColor = when {
        isMuted -> IrisScleraEdge
        isDefaultCosmic && phase == CorePhase.THINKING -> Color(0xFF56E4DA)
        isDefaultCosmic && phase == CorePhase.SPEAKING -> Color(0xFF52E9C8)
        isDefaultCosmic -> IrisTealRay
        phase == CorePhase.THINKING -> reactorPalette.thinking
        phase == CorePhase.SPEAKING -> reactorPalette.speaking
        else -> reactorPalette.primary
    }
    val rayOuterColor by animateColorAsState(
        targetValue = targetRayOuterColor,
        animationSpec = tween(durationMillis = 320),
        label = "irisRayOuterColor",
    )

    val targetHaloColor = when {
        isMuted -> IrisScleraEdge.copy(alpha = 0.45f)
        isDefaultCosmic -> IrisWarmHalo
        else -> lerp(IrisWarmHalo, reactorPalette.secondary, 0.35f)
    }
    val haloColor by animateColorAsState(
        targetValue = targetHaloColor,
        animationSpec = tween(durationMillis = 320),
        label = "irisHaloColor",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "cosmicIris")

    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (phase) {
                    CorePhase.SPEAKING -> 900
                    CorePhase.LISTENING -> 1250
                    CorePhase.THINKING -> 1450
                    CorePhase.IDLE -> 3400
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "irisWavePhase",
    )

    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (phase) {
                    CorePhase.THINKING -> 1800
                    CorePhase.SPEAKING -> 3200
                    CorePhase.LISTENING -> 5200
                    CorePhase.IDLE -> 16000
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "irisSweepAngle",
    )

    val breathingScale by infiniteTransition.animateFloat(
        initialValue = 0.965f,
        targetValue = 1.035f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (phase) {
                    CorePhase.LISTENING -> 540
                    CorePhase.SPEAKING -> 420
                    CorePhase.THINKING -> 680
                    CorePhase.IDLE -> 2600
                },
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "irisBreathingScale",
    )

    val smoothedRms by animateFloatAsState(
        targetValue = if (isMuted) 0f else rmsDb.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "irisSmoothedRms",
    )

    val activityIntensity by animateFloatAsState(
        targetValue = when {
            isMuted -> 0.12f
            phase == CorePhase.IDLE -> 0.35f
            phase == CorePhase.LISTENING -> 0.65f + smoothedRms * 0.35f
            phase == CorePhase.THINKING -> 0.80f
            phase == CorePhase.SPEAKING -> 0.88f
            else -> 0.35f
        },
        animationSpec = tween(durationMillis = 260),
        label = "irisActivityIntensity",
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(coreSize)
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .testTag(testTag)
            .semantics { contentDescription = coreDescription }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = rayOuterColor),
                role = Role.Button,
                onClick = {
                    if (hapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onTap()
                },
            ),
    ) {
        Canvas(modifier = Modifier.size(coreSize)) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val audioBoost = when {
                isMuted -> 0f
                phase == CorePhase.LISTENING -> smoothedRms * 0.08f
                phase == CorePhase.SPEAKING -> 0.04f + 0.03f * abs(sin(wavePhase * 2f))
                else -> 0f
            }
            val irisScale = ((breathingScale + audioBoost) * 0.99f).coerceIn(0.92f, 1.09f)

            // 1. Warm golden-amber outer atmospheric halo (extends softly around sclera)
            val outerGlowRadius = minDim * 0.50f
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to IrisAmberMid.copy(alpha = 0.15f),
                    0.56f to haloColor.copy(alpha = (0.34f + activityIntensity * 0.16f).coerceIn(0f, 0.56f)),
                    0.78f to haloColor.copy(alpha = (0.16f + activityIntensity * 0.08f).coerceIn(0f, 0.28f)),
                    1.0f to Color.Transparent,
                    center = center,
                    radius = outerGlowRadius,
                ),
                radius = outerGlowRadius,
                center = center,
            )

            // 2. Dark teal scleral / iris frame disc
            val scleraRadius = minDim * 0.375f * irisScale
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to IrisScleraDark,
                    0.72f to IrisScleraDark,
                    0.91f to IrisScleraEdge.copy(alpha = 0.95f),
                    1.0f to haloColor.copy(alpha = 0.28f),
                    center = center,
                    radius = scleraRadius,
                ),
                radius = scleraRadius,
                center = center,
            )

            // 3. Soft cyan-teal under-glow inside the sunburst cavity
            val cavityRadius = scleraRadius * 0.78f
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to IrisGoldenInner.copy(alpha = if (isMuted) 0.20f else 0.45f),
                    0.38f to IrisAmberMid.copy(alpha = if (isMuted) 0.12f else 0.28f),
                    0.72f to rayOuterColor.copy(alpha = if (isMuted) 0.10f else 0.22f),
                    1.0f to Color.Transparent,
                    center = center,
                    radius = cavityRadius,
                ),
                radius = cavityRadius,
                center = center,
            )

            // 4. Radiating 44-ray sunburst iris filaments (golden-amber inner collar -> luminous teal-cyan rays)
            val rayCount = 44
            val pupilRadiusBase = scleraRadius * 0.265f
            val dynamicPupilDilate = when {
                isMuted -> 0.92f
                phase == CorePhase.LISTENING -> 1f + smoothedRms * 0.16f
                phase == CorePhase.SPEAKING -> 1f + 0.08f * abs(sin(wavePhase * 1.5f))
                else -> 1f
            }
            val pupilRadius = (pupilRadiusBase * dynamicPupilDilate).coerceIn(scleraRadius * 0.22f, scleraRadius * 0.33f)
            val rayInnerStart = pupilRadius * 0.96f
            val rayOuterBase = scleraRadius * 0.775f
            val deepTipColor = if (isDefaultCosmic) IrisTealDeep else rayOuterColor.copy(alpha = 0.45f)
            val rayAlpha = if (isMuted) 0.48f else 0.96f

            for (i in 0 until rayCount) {
                val baseDeg = i * (360f / rayCount)
                val angleRad = Math.toRadians((baseDeg + sweepAngle * 0.04f).toDouble())
                val cosA = cos(angleRad).toFloat()
                val sinA = sin(angleRad).toFloat()
                val perpX = -sinA
                val perpY = cosA

                val harmonic = (sin(i * 0.85f + wavePhase * 1.8f) + 1f) * 0.5f
                val pulseMod = when {
                    isMuted -> 0f
                    phase == CorePhase.LISTENING -> (0.04f + smoothedRms * 0.09f) * harmonic
                    phase == CorePhase.SPEAKING -> 0.06f * harmonic
                    phase == CorePhase.THINKING -> {
                        val diff = abs(((baseDeg - sweepAngle + 540f) % 360f) - 180f)
                        if (diff < 65f) 0.09f * (1f - diff / 65f) else 0.01f
                    }
                    else -> 0.025f * harmonic
                }

                val rayOuterRadius = (rayOuterBase * (0.965f + pulseMod)).coerceAtMost(scleraRadius * 0.86f)
                val innerWidth = scleraRadius * 0.022f
                val outerWidth = scleraRadius * 0.056f

                val pInner = Offset(center.x + rayInnerStart * cosA, center.y + rayInnerStart * sinA)
                val pMid = Offset(
                    center.x + lerpFloat(rayInnerStart, rayOuterRadius, 0.38f) * cosA,
                    center.y + lerpFloat(rayInnerStart, rayOuterRadius, 0.38f) * sinA,
                )
                val pOuter = Offset(center.x + rayOuterRadius * cosA, center.y + rayOuterRadius * sinA)

                val rayPath = Path().apply {
                    moveTo(pInner.x - perpX * innerWidth, pInner.y - perpY * innerWidth)
                    lineTo(pOuter.x - perpX * outerWidth, pOuter.y - perpY * outerWidth)
                    lineTo(pOuter.x + perpX * outerWidth, pOuter.y + perpY * outerWidth)
                    lineTo(pInner.x + perpX * innerWidth, pInner.y + perpY * innerWidth)
                    close()
                }

                drawPath(
                    path = rayPath,
                    brush = Brush.linearGradient(
                        0.0f to IrisGoldenInner.copy(alpha = rayAlpha),
                        0.26f to IrisAmberMid.copy(alpha = rayAlpha),
                        0.58f to rayOuterColor.copy(alpha = rayAlpha * 0.94f),
                        0.92f to deepTipColor.copy(alpha = rayAlpha * 0.55f),
                        1.0f to Color.Transparent,
                        start = pInner,
                        end = pOuter,
                    ),
                )

                // Soft glowing spine along each ray for that crisp luminous iris shimmer
                drawLine(
                    brush = Brush.linearGradient(
                        0.0f to IrisGoldenInner.copy(alpha = rayAlpha * 0.9f),
                        0.32f to IrisAmberMid.copy(alpha = rayAlpha * 0.85f),
                        0.72f to rayOuterColor.copy(alpha = rayAlpha * 0.72f),
                        1.0f to Color.Transparent,
                        start = pInner,
                        end = pMid + (pOuter - pMid) * 0.92f,
                    ),
                    start = pInner,
                    end = pOuter,
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // 5. Warm golden-amber luminous inner collar hugging the pupil
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to IrisPupilVoid,
                    0.66f to IrisPupilVoid,
                    0.76f to IrisGoldenInner.copy(alpha = if (isMuted) 0.50f else 0.95f),
                    0.90f to IrisAmberMid.copy(alpha = if (isMuted) 0.25f else 0.65f),
                    1.0f to Color.Transparent,
                    center = center,
                    radius = pupilRadius * 1.48f,
                ),
                radius = pupilRadius * 1.48f,
                center = center,
            )

            // 6. Pure obsidian pupil void (no center icon obstructing the eye)
            drawCircle(
                color = IrisPupilVoid,
                radius = pupilRadius,
                center = center,
            )

            // 7. Upper-left crisp white specular catchlight (matching the reference photo)
            val highlightCenter = Offset(
                x = center.x - scleraRadius * 0.24f,
                y = center.y - scleraRadius * 0.22f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to Color.White.copy(alpha = if (isMuted) 0.55f else 0.98f),
                    0.34f to Color.White.copy(alpha = if (isMuted) 0.30f else 0.72f),
                    0.68f to IrisGoldenInner.copy(alpha = if (isMuted) 0.12f else 0.30f),
                    1.0f to Color.Transparent,
                    center = highlightCenter,
                    radius = scleraRadius * 0.22f,
                ),
                radius = scleraRadius * 0.22f,
                center = highlightCenter,
            )
            rotate(degrees = -42f, pivot = highlightCenter) {
                drawOval(
                    color = Color.White.copy(alpha = if (isMuted) 0.65f else 0.95f),
                    topLeft = Offset(
                        x = highlightCenter.x - scleraRadius * 0.085f,
                        y = highlightCenter.y - scleraRadius * 0.055f,
                    ),
                    size = androidx.compose.ui.geometry.Size(
                        width = scleraRadius * 0.17f,
                        height = scleraRadius * 0.11f,
                    ),
                )
            }
        }
    }
}

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float {
    return start + (stop - start) * fraction
}
