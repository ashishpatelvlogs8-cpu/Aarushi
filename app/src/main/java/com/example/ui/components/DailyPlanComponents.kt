package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DailyReminderEntity
import com.example.device.DailyPlanTimeFormatter
import com.example.ui.theme.LocalHudAccents
import java.util.Locale

private data class DailyPlanCategoryOption(
    val key: String,
    @StringRes val labelRes: Int,
)

private val DailyPlanCategories = listOf(
    DailyPlanCategoryOption("Morning", R.string.daily_plan_cat_morning),
    DailyPlanCategoryOption("Focus", R.string.daily_plan_cat_focus),
    DailyPlanCategoryOption("Health", R.string.daily_plan_cat_health),
    DailyPlanCategoryOption("Routine", R.string.daily_plan_cat_routine),
    DailyPlanCategoryOption("Personal", R.string.daily_plan_cat_personal),
)

private data class QuickPlanPreset(
    @StringRes val titleRes: Int,
    val hour: Int,
    val minute: Int,
    val category: String,
)

private val QuickPlanPresets = listOf(
    QuickPlanPreset(R.string.daily_plan_preset_water, 10, 0, "Health"),
    QuickPlanPreset(R.string.daily_plan_preset_workout, 18, 0, "Health"),
    QuickPlanPreset(R.string.daily_plan_preset_deep_work, 11, 0, "Focus"),
    QuickPlanPreset(R.string.daily_plan_preset_read, 21, 0, "Personal"),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyPlanPanel(
    reminders: List<DailyReminderEntity>,
    onToggleCompleted: (Long, Boolean) -> Unit,
    onToggleReminderEnabled: (Long, Boolean) -> Unit,
    onEditReminder: (DailyReminderEntity) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onQuickAddPreset: (title: String, hour: Int, minute: Int, category: String) -> Unit,
    onAskAiPlanDay: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hudAccents = LocalHudAccents.current
    val completedCount = remember(reminders) { reminders.count { it.isCompleted } }
    val activeAlertsCount = remember(reminders) {
        reminders.count { it.isReminderEnabled && (!it.isCompleted || it.repeatDaily) }
    }
    val progress = if (reminders.isNotEmpty()) {
        completedCount.toFloat() / reminders.size.toFloat()
    } else {
        0f
    }
    val aiPrompt = stringResource(R.string.daily_plan_ai_plan_prompt)

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_plan_list"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "daily_plan_summary") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PlanBadgePill(
                            text = stringResource(R.string.daily_plan_progress_fmt, completedCount, reminders.size),
                            color = hudAccents.onlineEmerald,
                        )
                        PlanBadgePill(
                            text = stringResource(R.string.daily_plan_active_reminders_fmt, activeAlertsCount),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = hudAccents.onlineEmerald,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RecordVoiceOver,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.daily_plan_voice_tip),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = { onAskAiPlanDay(aiPrompt) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("daily_plan_ai_generate_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.daily_plan_ai_plan_btn))
                    }
                }
            }
        }

        item(key = "daily_plan_quick_presets") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.daily_plan_quick_add_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    QuickPlanPresets.forEach { preset ->
                        val title = stringResource(preset.titleRes)
                        AssistChip(
                            onClick = {
                                onQuickAddPreset(title, preset.hour, preset.minute, preset.category)
                            },
                            label = { Text(title) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("daily_plan_preset_${preset.category.lowercase(Locale.ROOT)}_${preset.hour}"),
                        )
                    }
                }
            }
        }

        if (reminders.isEmpty()) {
            item(key = "daily_plan_empty") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Alarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = stringResource(R.string.daily_plan_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.daily_plan_empty_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        } else {
            items(reminders, key = { it.id }) { reminder ->
                DailyReminderCard(
                    reminder = reminder,
                    onToggleCompleted = { onToggleCompleted(reminder.id, !reminder.isCompleted) },
                    onToggleReminderEnabled = { onToggleReminderEnabled(reminder.id, !reminder.isReminderEnabled) },
                    onEdit = { onEditReminder(reminder) },
                    onDelete = { onDeleteReminder(reminder.id) },
                )
            }
        }
    }
}

@Composable
private fun DailyReminderCard(
    reminder: DailyReminderEntity,
    onToggleCompleted: () -> Unit,
    onToggleReminderEnabled: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val hudAccents = LocalHudAccents.current
    val timeLabel = DailyPlanTimeFormatter.formatTime12Hour(reminder.timeHour, reminder.timeMinute)
    val borderColor = when {
        reminder.isCompleted -> hudAccents.onlineEmerald.copy(alpha = 0.45f)
        reminder.isReminderEnabled -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_reminder_card_${reminder.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Checkbox(
                checked = reminder.isCompleted,
                onCheckedChange = { onToggleCompleted() },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("daily_reminder_check_${reminder.id}"),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = reminder.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    color = if (reminder.isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlanBadgePill(
                        text = timeLabel,
                        color = if (reminder.isCompleted) hudAccents.onlineEmerald else MaterialTheme.colorScheme.primary,
                    )
                    PlanBadgePill(
                        text = stringResource(
                            if (reminder.repeatDaily) R.string.daily_plan_badge_daily else R.string.daily_plan_badge_once,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            IconButton(
                onClick = onToggleReminderEnabled,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("daily_reminder_bell_${reminder.id}"),
            ) {
                Icon(
                    imageVector = if (reminder.isReminderEnabled) {
                        Icons.Outlined.NotificationsActive
                    } else {
                        Icons.Outlined.NotificationsOff
                    },
                    contentDescription = stringResource(R.string.daily_plan_toggle_bell_desc),
                    tint = if (reminder.isReminderEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            IconButton(
                onClick = onEdit,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("daily_reminder_edit_${reminder.id}"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = stringResource(R.string.daily_plan_edit_desc),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("daily_reminder_delete_${reminder.id}"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.daily_plan_delete_desc),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PlanBadgePill(
    text: String,
    color: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DailyReminderEditorSheet(
    existing: DailyReminderEntity?,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        title: String,
        timeHour: Int,
        timeMinute: Int,
        repeatDaily: Boolean,
        isReminderEnabled: Boolean,
        category: String,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by rememberSaveable(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var hour by rememberSaveable(existing?.id) { mutableIntStateOf(existing?.timeHour ?: 9) }
    var minute by rememberSaveable(existing?.id) { mutableIntStateOf(existing?.timeMinute ?: 0) }
    var category by rememberSaveable(existing?.id) { mutableStateOf(existing?.category ?: "Routine") }
    var repeatDaily by rememberSaveable(existing?.id) { mutableStateOf(existing?.repeatDaily ?: true) }
    var notifyEnabled by rememberSaveable(existing?.id) { mutableStateOf(existing?.isReminderEnabled ?: true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        if (existing == null) R.string.daily_plan_sheet_add_title else R.string.daily_plan_sheet_edit_title,
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("close_daily_reminder_sheet_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cancel),
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) title = it },
                label = { Text(stringResource(R.string.daily_plan_title_label)) },
                placeholder = { Text(stringResource(R.string.daily_plan_title_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_reminder_title_input"),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${stringResource(R.string.daily_plan_time_label)} · ${DailyPlanTimeFormatter.formatTime12Hour(hour, minute)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TimeStepperCard(
                        label = stringResource(R.string.daily_plan_hour_label),
                        valueText = String.format(Locale.US, "%02d", hour),
                        onDecrement = { hour = (hour + 23) % 24 },
                        onIncrement = { hour = (hour + 1) % 24 },
                        tagPrefix = "reminder_hour",
                        modifier = Modifier.weight(1f),
                    )
                    TimeStepperCard(
                        label = stringResource(R.string.daily_plan_minute_label),
                        valueText = String.format(Locale.US, "%02d", minute),
                        onDecrement = { minute = (minute + 55) % 60 },
                        onIncrement = { minute = (minute + 5) % 60 },
                        tagPrefix = "reminder_minute",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.daily_plan_category_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DailyPlanCategories.forEach { option ->
                        FilterChip(
                            selected = category == option.key,
                            onClick = { category = option.key },
                            label = { Text(stringResource(option.labelRes)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("daily_reminder_cat_${option.key.lowercase(Locale.ROOT)}"),
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = stringResource(R.string.daily_plan_repeat_daily_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.daily_plan_repeat_daily_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = repeatDaily,
                    onCheckedChange = { repeatDaily = it },
                    modifier = Modifier.testTag("daily_reminder_repeat_switch"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = stringResource(R.string.daily_plan_notify_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.daily_plan_notify_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = notifyEnabled,
                    onCheckedChange = { notifyEnabled = it },
                    modifier = Modifier.testTag("daily_reminder_notify_switch"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Button(
                    onClick = {
                        onSave(
                            existing?.id,
                            title.trim(),
                            hour,
                            minute,
                            repeatDaily,
                            notifyEnabled,
                            category,
                        )
                        onDismiss()
                    },
                    enabled = title.trim().isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("daily_reminder_save_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.daily_plan_save_btn))
                }
            }
        }
    }
}

@Composable
private fun TimeStepperCard(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(
                    onClick = onDecrement,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${tagPrefix}_dec"),
                ) {
                    Icon(imageVector = Icons.Rounded.Remove, contentDescription = "-")
                }
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
                IconButton(
                    onClick = onIncrement,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${tagPrefix}_inc"),
                ) {
                    Icon(imageVector = Icons.Rounded.Add, contentDescription = "+")
                }
            }
        }
    }
}
