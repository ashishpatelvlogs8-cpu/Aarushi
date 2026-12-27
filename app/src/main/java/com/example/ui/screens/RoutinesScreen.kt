package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.DailyReminderEntity
import com.example.data.local.VoiceRoutineEntity
import com.example.device.RoutineEngineLogic
import com.example.device.RoutineStep
import com.example.device.RoutineStepType
import com.example.ui.ArushiHudUiState
import com.example.ui.components.DailyPlanPanel
import com.example.ui.components.DailyReminderEditorSheet
import com.example.ui.components.RoutineEditorBottomSheet
import com.example.ui.components.RoutineExecutionBanner
import com.example.ui.components.shortcutIconForKey
import com.example.ui.theme.LocalHudAccents

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutinesScreen(
    state: ArushiHudUiState,
    onRunRoutine: (Long) -> Unit,
    onCancelRunningRoutine: () -> Unit,
    onToggleRoutineEnabled: (Long, Boolean) -> Unit,
    onSaveRoutine: (
        existingId: Long?,
        name: String,
        triggerPhrase: String,
        iconKey: String,
        steps: List<RoutineStep>,
    ) -> Unit,
    onDeleteRoutine: (Long) -> Unit,
    onResetDefaultRoutines: () -> Unit,
    onSaveReminder: (
        existingId: Long?,
        title: String,
        timeHour: Int,
        timeMinute: Int,
        repeatDaily: Boolean,
        isReminderEnabled: Boolean,
        category: String,
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onToggleReminderCompleted: (Long, Boolean) -> Unit = { _, _ -> },
    onToggleReminderEnabled: (Long, Boolean) -> Unit = { _, _ -> },
    onDeleteReminder: (Long) -> Unit = {},
    onResetDailyPlanDay: () -> Unit = {},
    onAskAiPlanDay: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showEditorSheet by rememberSaveable { mutableStateOf(false) }
    var editingRoutineId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showReminderSheet by rememberSaveable { mutableStateOf(false) }
    var editingReminderId by rememberSaveable { mutableStateOf<Long?>(null) }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { /* Receiver checks permission before posting */ }

    val requestNotificationPermIfNeeded = remember(context, notificationPermLauncher) {
        {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    val routineBeingEdited = remember(state.routines, editingRoutineId) {
        editingRoutineId?.let { targetId -> state.routines.firstOrNull { it.id == targetId } }
    }
    val reminderBeingEdited: DailyReminderEntity? = remember(state.reminders, editingReminderId) {
        editingReminderId?.let { targetId -> state.reminders.firstOrNull { it.id == targetId } }
    }

    val decodedByRoutineId = remember(state.routines) {
        state.routines.associate { routine ->
            routine.id to RoutineEngineLogic.decodeSteps(routine.stepsJson)
        }
    }

    val activeCount = remember(state.routines) { state.routines.count { it.isEnabled } }
    val totalSteps = remember(decodedByRoutineId) { decodedByRoutineId.values.sumOf { it.size } }
    val totalRuns = remember(state.routines) { state.routines.sumOf { it.runCount } }

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.background,
        )
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundBrush),
    ) {
        val horizontalPad = if (maxWidth >= 700.dp) 24.dp else 16.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.Center)
                .padding(horizontal = horizontalPad, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (selectedTab == 0) Icons.Rounded.PlaylistPlay else Icons.Rounded.EventNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = stringResource(
                            if (selectedTab == 0) R.string.routines_screen_title else R.string.routines_tab_daily_plan,
                        ),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selectedTab == 0) {
                        OutlinedButton(
                            onClick = onResetDefaultRoutines,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("reset_default_routines_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.RestartAlt,
                                contentDescription = stringResource(R.string.routines_reset_desc),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(stringResource(R.string.routines_reset_btn))
                        }
                        Button(
                            onClick = {
                                editingRoutineId = null
                                showEditorSheet = true
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("create_routine_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(stringResource(R.string.routines_new_btn))
                        }
                    } else {
                        OutlinedButton(
                            onClick = onResetDailyPlanDay,
                            enabled = state.reminders.any { it.isCompleted },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("daily_plan_reset_day_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.RestartAlt,
                                contentDescription = stringResource(R.string.daily_plan_reset_day_desc),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(stringResource(R.string.daily_plan_reset_day_btn))
                        }
                        Button(
                            onClick = {
                                editingReminderId = null
                                showReminderSheet = true
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("daily_plan_add_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(stringResource(R.string.daily_plan_add_btn))
                        }
                    }
                }
            }

            // Segmented tab selector: Voice Routines | Daily Plan
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = {
                        Text(
                            text = stringResource(R.string.routines_tab_routines),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.PlaylistPlay,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("routines_tab_routines"),
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = {
                        val badgeSuffix = if (state.reminders.isNotEmpty()) " (${state.reminders.size})" else ""
                        Text(
                            text = stringResource(R.string.routines_tab_daily_plan) + badgeSuffix,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.EventNote,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("routines_tab_daily_plan"),
                )
            }

            if (selectedTab == 1) {
                DailyPlanPanel(
                    reminders = state.reminders,
                    onToggleCompleted = onToggleReminderCompleted,
                    onToggleReminderEnabled = { id, enabled ->
                        if (enabled) requestNotificationPermIfNeeded()
                        onToggleReminderEnabled(id, enabled)
                    },
                    onEditReminder = { reminder ->
                        editingReminderId = reminder.id
                        showReminderSheet = true
                    },
                    onDeleteReminder = onDeleteReminder,
                    onQuickAddPreset = { title, hour, minute, category ->
                        requestNotificationPermIfNeeded()
                        onSaveReminder(null, title, hour, minute, true, true, category)
                    },
                    onAskAiPlanDay = onAskAiPlanDay,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            } else {
            // Summary telemetry & voice trigger tip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TelemetryBadgeChip(text = stringResource(R.string.routines_stats_active, activeCount))
                        TelemetryBadgeChip(text = stringResource(R.string.routines_stats_steps, totalSteps))
                        TelemetryBadgeChip(text = stringResource(R.string.routines_stats_runs, totalRuns))
                    }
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
                            text = stringResource(R.string.routines_voice_tip),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            state.routineExecutionProgress?.let { progress ->
                RoutineExecutionBanner(
                    progress = progress,
                    onCancel = onCancelRunningRoutine,
                )
            }

            if (state.routines.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlaylistPlay,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.routines_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.routines_empty_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("routines_list"),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.routines, key = { it.id }) { routine ->
                        val steps = decodedByRoutineId[routine.id].orEmpty()
                        RoutineCard(
                            routine = routine,
                            steps = steps,
                            isCurrentlyRunning = state.routineExecutionProgress?.routineId == routine.id,
                            disableRun = state.isProcessing,
                            onRun = { onRunRoutine(routine.id) },
                            onToggleEnabled = { enabled -> onToggleRoutineEnabled(routine.id, enabled) },
                            onEdit = {
                                editingRoutineId = routine.id
                                showEditorSheet = true
                            },
                            onDelete = { onDeleteRoutine(routine.id) },
                        )
                    }
                }
            }
            }
        }
    }

    if (showEditorSheet) {
        RoutineEditorBottomSheet(
            editingRoutine = routineBeingEdited,
            existingRoutines = state.routines,
            appLanguage = state.preferences.appLanguage,
            onDismiss = {
                showEditorSheet = false
                editingRoutineId = null
            },
            onSave = { existingId, name, triggerPhrase, iconKey, steps ->
                onSaveRoutine(existingId, name, triggerPhrase, iconKey, steps)
                showEditorSheet = false
                editingRoutineId = null
            },
        )
    }

    if (showReminderSheet) {
        DailyReminderEditorSheet(
            existing = reminderBeingEdited,
            onDismiss = {
                showReminderSheet = false
                editingReminderId = null
            },
            onSave = { existingId, title, hour, minute, repeatDaily, notifyEnabled, category ->
                if (notifyEnabled) requestNotificationPermIfNeeded()
                onSaveReminder(existingId, title, hour, minute, repeatDaily, notifyEnabled, category)
                showReminderSheet = false
                editingReminderId = null
            },
        )
    }
}

@Composable
private fun TelemetryBadgeChip(text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineCard(
    routine: VoiceRoutineEntity,
    steps: List<RoutineStep>,
    isCurrentlyRunning: Boolean,
    disableRun: Boolean,
    onRun: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val hudAccents = LocalHudAccents.current
    val hasProtectedStep = remember(steps) { RoutineEngineLogic.findSensitiveMatches(steps).isNotEmpty() }
    val toggleDesc = stringResource(R.string.routines_toggle_desc)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = if (isCurrentlyRunning) 1.5.dp else 1.dp,
            color = when {
                isCurrentlyRunning -> MaterialTheme.colorScheme.primary
                routine.isEnabled -> MaterialTheme.colorScheme.outline
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("routine_card_${routine.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = shortcutIconForKey(routine.iconKey),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = routine.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            ) {
                                Text(
                                    text = stringResource(R.string.routines_trigger_badge, routine.triggerPhrase),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                            }
                            if (hasProtectedStep) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = hudAccents.processingContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Security,
                                            contentDescription = null,
                                            tint = hudAccents.processingAmber,
                                            modifier = Modifier.size(12.dp),
                                        )
                                        Text(
                                            text = "${steps.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = hudAccents.processingAmber,
                                        )
                                    }
                                }
                            }
                            if (routine.runCount > 0) {
                                Text(
                                    text = stringResource(R.string.routines_run_count_badge, routine.runCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.CenterVertically),
                                )
                            }
                        }
                    }
                }

                Switch(
                    checked = routine.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .semantics { contentDescription = toggleDesc }
                        .testTag("routine_toggle_${routine.id}"),
                )
            }

            // Ordered Step Chain Preview
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                steps.forEachIndexed { idx, step ->
                    val isDevice = step.type == RoutineStepType.DEVICE_COMMAND
                    val stepBg = if (isDevice) {
                        hudAccents.onlineContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                    }
                    val stepTint = if (isDevice) {
                        hudAccents.onlineEmerald
                    } else {
                        MaterialTheme.colorScheme.primary
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = stepBg,
                            border = BorderStroke(1.dp, stepTint.copy(alpha = 0.35f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = if (isDevice) Icons.Rounded.SettingsRemote else Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = stepTint,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "${idx + 1}. ${step.commandText}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 180.dp),
                                )
                            }
                        }
                        if (idx < steps.lastIndex) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }

            // Action bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onRun,
                    enabled = !disableRun && steps.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("run_routine_${routine.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(stringResource(R.string.routines_run_now_btn))
                }

                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("edit_routine_${routine.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(stringResource(R.string.routines_edit_btn))
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_routine_${routine.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.routines_delete_desc),
                        tint = hudAccents.alertCoral,
                    )
                }
            }
        }
    }
}
