package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AnalyticsInputFilter
import com.example.data.local.UsageAnalyticsCalculator
import com.example.ui.ArushiHudUiState
import com.example.ui.components.CommandFrequencyBarChart
import com.example.ui.components.ResponseTimeAreaChart
import com.example.ui.components.TimeOfDayActivityChart
import com.example.ui.components.TopCommandsBreakdownChart
import com.example.ui.components.TopicDistributionChart
import com.example.ui.theme.LocalHudAccents

@Composable
fun AnalyticsScreen(
    state: ArushiHudUiState,
    onRunCommand: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val hudAccents = LocalHudAccents.current
    var inputFilterName by rememberSaveable { mutableStateOf(AnalyticsInputFilter.ALL.name) }
    val inputFilter = remember(inputFilterName) {
        runCatching { AnalyticsInputFilter.valueOf(inputFilterName) }.getOrDefault(AnalyticsInputFilter.ALL)
    }

    val todayShort = stringResource(R.string.analytics_today_short)
    val analytics = remember(state.messages, inputFilter, todayShort) {
        UsageAnalyticsCalculator.computeWeeklyAnalytics(
            messages = state.messages,
            inputFilter = inputFilter,
            todayLabel = todayShort,
        )
    }

    var selectedDayIndex by rememberSaveable { mutableIntStateOf(6) }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isWide = maxWidth >= 720.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isWide) 900.dp else 680.dp)
                .testTag("analytics_dashboard_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.analytics_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val peak = analytics.peakDay
                        if (peak != null) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.testTag("analytics_peak_day_badge"),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.analytics_peak_day_badge,
                                        peak.dayLabel,
                                        peak.totalCount,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                        ) {
                            Text(
                                text = stringResource(R.string.analytics_window_badge),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = inputFilter == AnalyticsInputFilter.ALL,
                        onClick = { inputFilterName = AnalyticsInputFilter.ALL.name },
                        label = { Text(stringResource(R.string.analytics_filter_all)) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("analytics_filter_all"),
                    )
                    FilterChip(
                        selected = inputFilter == AnalyticsInputFilter.VOICE_ONLY,
                        onClick = { inputFilterName = AnalyticsInputFilter.VOICE_ONLY.name },
                        label = { Text(stringResource(R.string.analytics_filter_voice)) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("analytics_filter_voice"),
                    )
                }
            }

            // KPI Summary Grid (2x2 on compact, 4x1 on wide)
            item {
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AnalyticsKpiCard(
                            icon = Icons.Outlined.QueryStats,
                            label = stringResource(R.string.analytics_kpi_commands),
                            value = analytics.totalCommands.toString(),
                            subtitle = stringResource(
                                R.string.analytics_kpi_commands_sub,
                                analytics.voiceCommands,
                                analytics.textCommands,
                            ),
                            accentColor = hudAccents.arcGlow,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_total_commands"),
                        )
                        AnalyticsKpiCard(
                            icon = Icons.Outlined.Mic,
                            label = stringResource(R.string.analytics_kpi_voice_share),
                            value = "${analytics.voiceSharePercent}%",
                            subtitle = stringResource(
                                if (analytics.totalCommands > 0) {
                                    R.string.analytics_kpi_voice_active
                                } else {
                                    R.string.analytics_kpi_voice_empty
                                }
                            ),
                            accentColor = hudAccents.processingAmber,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_voice_share"),
                        )
                        AnalyticsKpiCard(
                            icon = Icons.Outlined.Speed,
                            label = stringResource(R.string.analytics_kpi_latency),
                            value = UsageAnalyticsCalculator.formatLatency(analytics.avgResponseTimeMs),
                            subtitle = if (analytics.fastestResponseTimeMs != null) {
                                stringResource(
                                    R.string.analytics_kpi_latency_fastest,
                                    UsageAnalyticsCalculator.formatLatency(analytics.fastestResponseTimeMs),
                                )
                            } else {
                                stringResource(R.string.analytics_kpi_latency_empty)
                            },
                            accentColor = hudAccents.onlineEmerald,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_avg_latency"),
                        )
                        AnalyticsKpiCard(
                            icon = Icons.Outlined.Category,
                            label = stringResource(R.string.analytics_kpi_top_topic),
                            value = analytics.topTopic?.let { stringResource(it.labelRes) } ?: "--",
                            subtitle = analytics.topics.firstOrNull()?.let {
                                "${it.count} (${it.sharePercent.toInt()}%)"
                            } ?: "--",
                            accentColor = hudAccents.chartPalette.getOrElse(3) { hudAccents.arcGlow },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_top_topic"),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AnalyticsKpiCard(
                                icon = Icons.Outlined.QueryStats,
                                label = stringResource(R.string.analytics_kpi_commands),
                                value = analytics.totalCommands.toString(),
                                subtitle = stringResource(
                                    R.string.analytics_kpi_commands_sub,
                                    analytics.voiceCommands,
                                    analytics.textCommands,
                                ),
                                accentColor = hudAccents.arcGlow,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kpi_total_commands"),
                            )
                            AnalyticsKpiCard(
                                icon = Icons.Outlined.Mic,
                                label = stringResource(R.string.analytics_kpi_voice_share),
                                value = "${analytics.voiceSharePercent}%",
                                subtitle = stringResource(
                                    if (analytics.totalCommands > 0) {
                                        R.string.analytics_kpi_voice_active
                                    } else {
                                        R.string.analytics_kpi_voice_empty
                                    }
                                ),
                                accentColor = hudAccents.processingAmber,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kpi_voice_share"),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AnalyticsKpiCard(
                                icon = Icons.Outlined.Speed,
                                label = stringResource(R.string.analytics_kpi_latency),
                                value = UsageAnalyticsCalculator.formatLatency(analytics.avgResponseTimeMs),
                                subtitle = if (analytics.fastestResponseTimeMs != null) {
                                    stringResource(
                                        R.string.analytics_kpi_latency_fastest,
                                        UsageAnalyticsCalculator.formatLatency(analytics.fastestResponseTimeMs),
                                    )
                                } else {
                                    stringResource(R.string.analytics_kpi_latency_empty)
                                },
                                accentColor = hudAccents.onlineEmerald,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kpi_avg_latency"),
                            )
                            AnalyticsKpiCard(
                                icon = Icons.Outlined.Category,
                                label = stringResource(R.string.analytics_kpi_top_topic),
                                value = analytics.topTopic?.let { stringResource(it.labelRes) } ?: "--",
                                subtitle = analytics.topics.firstOrNull()?.let {
                                    "${it.count} (${it.sharePercent.toInt()}%)"
                                } ?: "--",
                                accentColor = hudAccents.chartPalette.getOrElse(3) { hudAccents.arcGlow },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kpi_top_topic"),
                            )
                        }
                    }
                }
            }

            // Chart 1: 7-Day Command Frequency
            item {
                DashboardChartCard(
                    icon = Icons.Outlined.BarChart,
                    title = stringResource(R.string.analytics_chart_frequency_title),
                    subtitle = stringResource(R.string.analytics_chart_frequency_sub),
                ) {
                    if (analytics.totalCommands == 0) {
                        EmptyChartPlaceholder(
                            icon = Icons.Outlined.GraphicEq,
                            message = stringResource(R.string.analytics_empty_commands),
                        )
                    } else {
                        CommandFrequencyBarChart(
                            dailyMetrics = analytics.dailyCommands,
                            selectedDayIndex = selectedDayIndex,
                            onSelectDay = { selectedDayIndex = it },
                        )
                    }
                }
            }

            // Chart 2: Most Common Query Topics
            item {
                DashboardChartCard(
                    icon = Icons.Outlined.Category,
                    title = stringResource(R.string.analytics_chart_topics_title),
                    subtitle = stringResource(R.string.analytics_chart_topics_sub),
                ) {
                    if (analytics.topics.isEmpty()) {
                        EmptyChartPlaceholder(
                            icon = Icons.Outlined.Category,
                            message = stringResource(R.string.analytics_empty_topics),
                        )
                    } else {
                        TopicDistributionChart(topics = analytics.topics)
                    }
                }
            }

            // Chart 3: Top Repeated Commands (7-Day Leaderboard)
            item {
                DashboardChartCard(
                    icon = Icons.Outlined.Leaderboard,
                    title = stringResource(R.string.analytics_chart_top_commands_title),
                    subtitle = stringResource(R.string.analytics_chart_top_commands_sub),
                ) {
                    if (analytics.topCommands.isEmpty()) {
                        EmptyChartPlaceholder(
                            icon = Icons.Outlined.Leaderboard,
                            message = stringResource(R.string.analytics_empty_top_commands),
                        )
                    } else {
                        TopCommandsBreakdownChart(
                            commands = analytics.topCommands,
                            onRunCommand = onRunCommand,
                        )
                    }
                }
            }

            // Chart 4: Activity by Time of Day
            item {
                DashboardChartCard(
                    icon = Icons.Outlined.Schedule,
                    title = stringResource(R.string.analytics_chart_rhythm_title),
                    subtitle = stringResource(R.string.analytics_chart_rhythm_sub),
                ) {
                    if (analytics.totalCommands == 0) {
                        EmptyChartPlaceholder(
                            icon = Icons.Outlined.Schedule,
                            message = stringResource(R.string.analytics_empty_rhythm),
                        )
                    } else {
                        TimeOfDayActivityChart(slots = analytics.timeOfDayActivity)
                    }
                }
            }

            // Chart 5: Response Times Over Past Week
            item {
                DashboardChartCard(
                    icon = Icons.Outlined.Timeline,
                    title = stringResource(R.string.analytics_chart_latency_title),
                    subtitle = stringResource(R.string.analytics_chart_latency_sub),
                ) {
                    if (analytics.totalResponses == 0) {
                        EmptyChartPlaceholder(
                            icon = Icons.Outlined.Speed,
                            message = stringResource(R.string.analytics_empty_latency),
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ResponseTimeAreaChart(
                                dailyLatency = analytics.dailyLatency,
                                overallAverageMs = analytics.avgResponseTimeMs,
                                selectedDayIndex = selectedDayIndex,
                                onSelectDay = { selectedDayIndex = it },
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LatencyStatPill(
                                    label = stringResource(R.string.analytics_latency_fastest),
                                    value = UsageAnalyticsCalculator.formatLatency(analytics.fastestResponseTimeMs),
                                    modifier = Modifier.weight(1f),
                                )
                                LatencyStatPill(
                                    label = stringResource(R.string.analytics_legend_mean),
                                    value = UsageAnalyticsCalculator.formatLatency(analytics.avgResponseTimeMs),
                                    modifier = Modifier.weight(1f),
                                )
                                LatencyStatPill(
                                    label = stringResource(R.string.analytics_latency_peak),
                                    value = UsageAnalyticsCalculator.formatLatency(analytics.slowestResponseTimeMs),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsKpiCard(
    icon: ImageVector,
    label: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DashboardChartCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun LatencyStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun EmptyChartPlaceholder(
    icon: ImageVector,
    message: String,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
