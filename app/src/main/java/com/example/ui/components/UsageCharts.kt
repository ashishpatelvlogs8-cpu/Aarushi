package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DailyCommandMetric
import com.example.data.local.DailyLatencyMetric
import com.example.data.local.QueryTopic
import com.example.data.local.TimeOfDayMetric
import com.example.data.local.TopCommandMetric
import com.example.data.local.TopicMetric
import com.example.data.local.UsageAnalyticsCalculator
import com.example.ui.theme.LocalHudAccents
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max

@Composable
fun CommandFrequencyBarChart(
    dailyMetrics: List<DailyCommandMetric>,
    selectedDayIndex: Int,
    onSelectDay: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hudAccents = LocalHudAccents.current
    val voiceColor = hudAccents.arcGlow
    val textColor = hudAccents.processingAmber
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val surfaceHighlight = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)

    var animateIn by remember { mutableStateOf(false) }
    LaunchedEffect(dailyMetrics) {
        animateIn = true
    }
    val revealProgress by animateFloatAsState(
        targetValue = if (animateIn) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "barChartReveal",
    )

    val rawMax = remember(dailyMetrics) {
        dailyMetrics.maxOfOrNull { it.totalCount } ?: 0
    }
    val axisMax = remember(rawMax) {
        when {
            rawMax <= 4 -> 4
            else -> ((ceil(rawMax / 4.0) * 4.0).toInt()).coerceAtLeast(4)
        }
    }
    val selectedDay = dailyMetrics.getOrNull(selectedDayIndex)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ChartLegendItem(color = voiceColor, label = stringResource(R.string.analytics_legend_voice))
                ChartLegendItem(color = textColor, label = stringResource(R.string.analytics_legend_text))
            }

            if (selectedDay != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.testTag("frequency_selected_tooltip"),
                ) {
                    Text(
                        text = stringResource(
                            R.string.analytics_day_tooltip_format,
                            selectedDay.fullDateLabel,
                            selectedDay.voiceCount,
                            selectedDay.textCount,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            // Y-axis scale column
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(28.dp)
                    .padding(bottom = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = "$axisMax",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${axisMax / 2}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "0",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("command_frequency_canvas")
                    .semantics {
                        contentDescription = "Weekly voice and text command frequency bar chart"
                    }
                    .pointerInput(dailyMetrics) {
                        detectTapGestures { offset ->
                            if (dailyMetrics.isNotEmpty() && size.width > 0) {
                                val slotWidth = size.width.toFloat() / dailyMetrics.size
                                val tappedIdx = (offset.x / slotWidth).toInt()
                                    .coerceIn(0, dailyMetrics.lastIndex)
                                onSelectDay(tappedIdx)
                            }
                        }
                    },
            ) {
                if (dailyMetrics.isEmpty()) return@Canvas

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                val topPad = 8.dp.toPx()
                val bottomPad = 4.dp.toPx()
                val chartHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val slotWidth = size.width / dailyMetrics.size
                val barWidth = (slotWidth * 0.44f).coerceIn(12.dp.toPx(), 28.dp.toPx())

                // Dashed grid lines (top, mid, baseline)
                for (step in 0..2) {
                    val fraction = step / 2f
                    val y = topPad + chartHeight * (1f - fraction)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = if (step == 0) 1.5.dp.toPx() else 1.dp.toPx(),
                        pathEffect = if (step == 0) null else dashEffect,
                    )
                }

                dailyMetrics.forEachIndexed { index, metric ->
                    val centerX = slotWidth * index + slotWidth / 2f
                    val barLeft = centerX - barWidth / 2f

                    if (index == selectedDayIndex) {
                        drawRoundRect(
                            color = surfaceHighlight,
                            topLeft = Offset(centerX - slotWidth * 0.4f, topPad),
                            size = Size(slotWidth * 0.8f, chartHeight),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        )
                    }

                    val voiceH = (metric.voiceCount.toFloat() / axisMax) * chartHeight * revealProgress
                    val textH = (metric.textCount.toFloat() / axisMax) * chartHeight * revealProgress
                    val baseY = topPad + chartHeight

                    if (voiceH > 0f) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(voiceColor, voiceColor.copy(alpha = 0.65f)),
                                startY = baseY - voiceH,
                                endY = baseY,
                            ),
                            topLeft = Offset(barLeft, baseY - voiceH),
                            size = Size(barWidth, voiceH),
                            cornerRadius = CornerRadius(
                                x = 5.dp.toPx(),
                                y = if (textH <= 0f) 5.dp.toPx() else 2.dp.toPx(),
                            ),
                        )
                    }

                    if (textH > 0f) {
                        val gap = if (voiceH > 0f) 2.dp.toPx() else 0f
                        val textTop = (baseY - voiceH - gap - textH).coerceAtLeast(topPad)
                        val adjustedTextH = (baseY - voiceH - gap - textTop).coerceAtLeast(2.dp.toPx())
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(textColor, textColor.copy(alpha = 0.7f)),
                                startY = textTop,
                                endY = textTop + adjustedTextH,
                            ),
                            topLeft = Offset(barLeft, textTop),
                            size = Size(barWidth, adjustedTextH),
                            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                        )
                    }
                }
            }
        }

        // X-axis day pills (tappable)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 36.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            dailyMetrics.forEachIndexed { index, metric ->
                val isSelected = index == selectedDayIndex
                Text(
                    text = metric.dayLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectDay(index) }
                        .padding(vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
fun TopicDistributionChart(
    topics: List<TopicMetric>,
    modifier: Modifier = Modifier,
) {
    val hudAccents = LocalHudAccents.current
    val palette = hudAccents.chartPalette
    var selectedTopic by remember(topics) { mutableStateOf<QueryTopic?>(topics.firstOrNull()?.topic) }
    val activeTopic = topics.firstOrNull { it.topic == selectedTopic } ?: topics.firstOrNull()

    var animateIn by remember { mutableStateOf(false) }
    LaunchedEffect(topics) {
        animateIn = true
    }
    val sweepScale by animateFloatAsState(
        targetValue = if (animateIn) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "donutReveal",
    )

    val totalCount = remember(topics) { topics.sumOf { it.count } }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier.size(144.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .size(144.dp)
                        .testTag("topic_donut_canvas")
                        .semantics {
                            contentDescription = "Query topic distribution donut chart"
                        }
                        .pointerInput(topics, totalCount) {
                            detectTapGestures { offset ->
                                if (topics.isEmpty() || totalCount <= 0) return@detectTapGestures
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val dx = offset.x - cx
                                val dy = offset.y - cy
                                val radius = hypot(dx, dy)
                                if (radius < size.width * 0.18f || radius > size.width * 0.55f) return@detectTapGestures

                                var angleDeg = ((atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI) + 90.0) % 360.0
                                if (angleDeg < 0.0) angleDeg += 360.0

                                val gapDeg = if (topics.size > 1) 4.0 else 0.0
                                val availableDeg = (360.0 - gapDeg * topics.size).coerceAtLeast(180.0)
                                var cursor = 0.0
                                for (metric in topics) {
                                    val sweep = (metric.count.toDouble() / totalCount) * availableDeg
                                    if (angleDeg in cursor..(cursor + sweep + gapDeg)) {
                                        selectedTopic = metric.topic
                                        break
                                    }
                                    cursor += sweep + gapDeg
                                }
                            }
                        },
                ) {
                    val strokePx = 22.dp.toPx()
                    val inset = strokePx / 2f + 6.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)

                    if (topics.isEmpty() || totalCount == 0) {
                        drawArc(
                            color = gridPlaceholderColor(hudAccents.subtleGrid),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx),
                        )
                        return@Canvas
                    }

                    val gapDeg = if (topics.size > 1) 4f else 0f
                    val availableDeg = (360f - gapDeg * topics.size).coerceAtLeast(180f)
                    var startAngle = -90f

                    topics.forEach { metric ->
                        val color = topicColorFor(metric.topic, palette)
                        val sweep = (metric.count.toFloat() / totalCount) * availableDeg * sweepScale
                        val isSelected = activeTopic?.topic == metric.topic
                        val activeStroke = if (isSelected) strokePx + 4.dp.toPx() else strokePx

                        if (isSelected) {
                            drawArc(
                                color = color.copy(alpha = 0.25f),
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = activeStroke + 8.dp.toPx(), cap = StrokeCap.Butt),
                            )
                        }
                        drawArc(
                            color = color,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = activeStroke, cap = StrokeCap.Butt),
                        )
                        startAngle += sweep + gapDeg
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                    if (activeTopic != null) {
                        Text(
                            text = "${activeTopic.sharePercent.toInt()}%",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.analytics_cmds_short, activeTopic.count),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = "0",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                topics.forEach { metric ->
                    val color = topicColorFor(metric.topic, palette)
                    val isSelected = activeTopic?.topic == metric.topic
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) {
                            color.copy(alpha = 0.14f)
                        } else {
                            Color.Transparent
                        },
                        border = if (isSelected) BorderStroke(1.dp, color.copy(alpha = 0.55f)) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedTopic = metric.topic }
                            .testTag("topic_legend_${metric.topic.name}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(color),
                                    )
                                    Text(
                                        text = stringResource(metric.topic.labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = "${metric.count} (${metric.sharePercent.toInt()}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (metric.sharePercent / 100f).coerceIn(0.03f, 1f) },
                                color = color,
                                trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ResponseTimeAreaChart(
    dailyLatency: List<DailyLatencyMetric>,
    overallAverageMs: Long?,
    selectedDayIndex: Int,
    onSelectDay: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hudAccents = LocalHudAccents.current
    val lineColor = hudAccents.onlineEmerald
    val avgLineColor = hudAccents.processingAmber
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val dotCenterColor = MaterialTheme.colorScheme.surfaceVariant

    var animateIn by remember { mutableStateOf(false) }
    LaunchedEffect(dailyLatency) {
        animateIn = true
    }
    val revealProgress by animateFloatAsState(
        targetValue = if (animateIn) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "latencyReveal",
    )

    val maxLatencyMs = remember(dailyLatency, overallAverageMs) {
        val peak = dailyLatency.mapNotNull { it.avgLatencyMs }.maxOrNull() ?: overallAverageMs ?: 1000L
        max(500L, ((peak * 1.25f).toLong()))
    }
    val selectedDay = dailyLatency.getOrNull(selectedDayIndex)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ChartLegendItem(color = lineColor, label = stringResource(R.string.analytics_legend_daily_avg))
                ChartLegendItem(
                    color = avgLineColor,
                    label = "${stringResource(R.string.analytics_legend_mean)} (${UsageAnalyticsCalculator.formatLatency(overallAverageMs)})",
                )
            }

            if (selectedDay != null) {
                val detailText = if (selectedDay.avgLatencyMs != null) {
                    "${selectedDay.fullDateLabel}: ${UsageAnalyticsCalculator.formatLatency(selectedDay.avgLatencyMs)} (${selectedDay.sampleCount})"
                } else {
                    "${selectedDay.fullDateLabel}: ${stringResource(R.string.analytics_no_replies)}"
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.testTag("latency_selected_tooltip"),
                ) {
                    Text(
                        text = detailText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(42.dp)
                    .padding(bottom = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = UsageAnalyticsCalculator.formatLatency(maxLatencyMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = UsageAnalyticsCalculator.formatLatency(maxLatencyMs / 2),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "0ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("response_latency_canvas")
                    .semantics {
                        contentDescription = "Weekly assistant response time area chart"
                    }
                    .pointerInput(dailyLatency) {
                        detectTapGestures { offset ->
                            if (dailyLatency.isNotEmpty() && size.width > 0) {
                                val slotWidth = size.width.toFloat() / dailyLatency.size
                                val tappedIdx = (offset.x / slotWidth).toInt()
                                    .coerceIn(0, dailyLatency.lastIndex)
                                onSelectDay(tappedIdx)
                            }
                        }
                    },
            ) {
                if (dailyLatency.isEmpty()) return@Canvas

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                val topPad = 10.dp.toPx()
                val bottomPad = 6.dp.toPx()
                val chartHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val slotWidth = size.width / dailyLatency.size
                val baseY = topPad + chartHeight

                for (step in 0..2) {
                    val y = topPad + chartHeight * (1f - step / 2f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = if (step == 0) 1.5.dp.toPx() else 1.dp.toPx(),
                        pathEffect = if (step == 0) null else dashEffect,
                    )
                }

                // Draw 7-day mean reference line
                if (overallAverageMs != null && overallAverageMs > 0L) {
                    val normAvg = (overallAverageMs.toFloat() / maxLatencyMs).coerceIn(0f, 1f)
                    val avgY = baseY - normAvg * chartHeight
                    drawLine(
                        color = avgLineColor.copy(alpha = 0.8f),
                        start = Offset(0f, avgY),
                        end = Offset(size.width, avgY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                    )
                }

                // Selected day vertical crosshair
                if (selectedDayIndex in dailyLatency.indices) {
                    val selectedX = slotWidth * selectedDayIndex + slotWidth / 2f
                    drawLine(
                        color = lineColor.copy(alpha = 0.35f),
                        start = Offset(selectedX, topPad),
                        end = Offset(selectedX, baseY),
                        strokeWidth = 1.5.dp.toPx(),
                    )
                }

                val activePoints = dailyLatency.mapIndexedNotNull { idx, metric ->
                    val avg = metric.avgLatencyMs ?: return@mapIndexedNotNull null
                    val x = slotWidth * idx + slotWidth / 2f
                    val normalized = (avg.toFloat() / maxLatencyMs).coerceIn(0f, 1f) * revealProgress
                    val y = baseY - normalized * chartHeight
                    idx to Offset(x, y)
                }

                if (activePoints.size >= 2) {
                    val linePath = Path()
                    val areaPath = Path()

                    val firstPt = activePoints.first().second
                    linePath.moveTo(firstPt.x, firstPt.y)
                    areaPath.moveTo(firstPt.x, baseY)
                    areaPath.lineTo(firstPt.x, firstPt.y)

                    for (i in 1 until activePoints.size) {
                        val prev = activePoints[i - 1].second
                        val curr = activePoints[i].second
                        val ctrlX = (prev.x + curr.x) / 2f
                        linePath.cubicTo(ctrlX, prev.y, ctrlX, curr.y, curr.x, curr.y)
                        areaPath.cubicTo(ctrlX, prev.y, ctrlX, curr.y, curr.x, curr.y)
                    }

                    val lastPt = activePoints.last().second
                    areaPath.lineTo(lastPt.x, baseY)
                    areaPath.close()

                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                lineColor.copy(alpha = 0.34f),
                                lineColor.copy(alpha = 0.02f),
                            ),
                            startY = topPad,
                            endY = baseY,
                        ),
                    )

                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                activePoints.forEach { (idx, pt) ->
                    val isSelected = idx == selectedDayIndex
                    if (isSelected) {
                        drawCircle(
                            color = lineColor.copy(alpha = 0.25f),
                            radius = 11.dp.toPx(),
                            center = pt,
                        )
                    }
                    drawCircle(
                        color = lineColor,
                        radius = if (isSelected) 5.5.dp.toPx() else 4.dp.toPx(),
                        center = pt,
                    )
                    drawCircle(
                        color = dotCenterColor,
                        radius = if (isSelected) 2.5.dp.toPx() else 1.8.dp.toPx(),
                        center = pt,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 50.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            dailyLatency.forEachIndexed { index, metric ->
                val isSelected = index == selectedDayIndex
                Text(
                    text = metric.dayLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (isSelected) {
                        hudAccents.onlineEmerald
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectDay(index) }
                        .padding(vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
fun TopCommandsBreakdownChart(
    commands: List<TopCommandMetric>,
    onRunCommand: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val hudAccents = LocalHudAccents.current
    val palette = hudAccents.chartPalette
    val maxCount = remember(commands) { (commands.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1) }

    var animateIn by remember { mutableStateOf(false) }
    LaunchedEffect(commands) {
        animateIn = true
    }
    val revealProgress by animateFloatAsState(
        targetValue = if (animateIn) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "topCommandsReveal",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("top_commands_chart"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        commands.forEachIndexed { index, cmd ->
            val accent = topicColorFor(cmd.topic, palette)
            val fraction = ((cmd.count.toFloat() / maxCount) * revealProgress).coerceIn(0.05f, 1f)

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .then(
                        if (onRunCommand != null) {
                            Modifier.clickable { onRunCommand(cmd.displayCommand) }
                        } else {
                            Modifier
                        }
                    )
                    .testTag("top_command_row_$index"),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = accent.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                            Text(
                                text = cmd.displayCommand,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (cmd.voiceCount > 0) {
                                Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = null,
                                    tint = hudAccents.arcGlow,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accent.copy(alpha = 0.14f),
                            ) {
                                Text(
                                    text = "${cmd.count}×",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                            if (onRunCommand != null) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.analytics_run_command_desc),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(accent.copy(alpha = 0.7f), accent),
                                        )
                                    ),
                            )
                        }
                        Text(
                            text = stringResource(cmd.topic.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TimeOfDayActivityChart(
    slots: List<TimeOfDayMetric>,
    modifier: Modifier = Modifier,
) {
    val hudAccents = LocalHudAccents.current
    val palette = hudAccents.chartPalette
    val maxCount = remember(slots) { (slots.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1) }

    var animateIn by remember { mutableStateOf(false) }
    LaunchedEffect(slots) {
        animateIn = true
    }
    val revealProgress by animateFloatAsState(
        targetValue = if (animateIn) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "timeOfDayReveal",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(148.dp)
            .testTag("time_of_day_chart"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        slots.forEachIndexed { idx, item ->
            val barColor = palette[idx % palette.size]
            val heightFraction = ((item.count.toFloat() / maxCount) * revealProgress).coerceIn(0f, 1f)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Text(
                    text = if (item.count > 0) "${item.count} (${item.sharePercent.toInt()}%)" else "0",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.count > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(0.62f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (heightFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(heightFraction.coerceAtLeast(0.08f))
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(barColor, barColor.copy(alpha = 0.55f)),
                                    )
                                ),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(item.slot.labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ChartLegendItem(
    color: Color,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun gridPlaceholderColor(base: Color): Color = base.copy(alpha = 0.45f)

private fun topicColorFor(topic: QueryTopic, palette: List<Color>): Color {
    val index = when (topic) {
        QueryTopic.WEATHER_BRIEFING -> 0
        QueryTopic.DEVICE_CONTROL -> 1
        QueryTopic.TIMERS_TIME -> 2
        QueryTopic.NOTES_MEMORY -> 3
        QueryTopic.WEB_SEARCH -> 4
        QueryTopic.GENERAL_AI -> 5
    }
    return palette[index % palette.size]
}
