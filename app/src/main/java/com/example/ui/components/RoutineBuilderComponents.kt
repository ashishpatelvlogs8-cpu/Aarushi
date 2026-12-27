package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.VoiceRoutineEntity
import com.example.data.preferences.AppLanguage
import com.example.device.RoutineEngineLogic
import com.example.device.RoutineExecutionProgress
import com.example.device.RoutineStep
import com.example.device.RoutineStepType
import com.example.ui.theme.LocalHudAccents
import java.util.UUID

@Composable
fun RoutineExecutionBanner(
    progress: RoutineExecutionProgress,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hudAccents = LocalHudAccents.current
    val fraction = ((progress.currentStepIndex + 1).toFloat() / progress.totalSteps.coerceAtLeast(1).toFloat())
        .coerceIn(0.08f, 1f)
    val isDeviceStep = progress.currentStepType == RoutineStepType.DEVICE_COMMAND
    val badgeColor = if (isDeviceStep) hudAccents.onlineEmerald else MaterialTheme.colorScheme.primary
    val badgeContainer = if (isDeviceStep) hudAccents.onlineContainer else MaterialTheme.colorScheme.primaryContainer

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("routine_execution_banner"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.routine_running_title, progress.routineName.uppercase()),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(
                            R.string.routine_running_step,
                            progress.currentStepIndex + 1,
                            progress.totalSteps,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Surface(
                    onClick = onCancel,
                    shape = RoundedCornerShape(999.dp),
                    color = hudAccents.alertContainer,
                    border = BorderStroke(1.dp, hudAccents.alertCoral.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("cancel_routine_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.StopCircle,
                            contentDescription = stringResource(R.string.routine_cancel_desc),
                            tint = hudAccents.alertCoral,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.routine_cancel_btn),
                            style = MaterialTheme.typography.labelMedium,
                            color = hudAccents.alertCoral,
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { fraction },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeContainer,
                ) {
                    Text(
                        text = stringResource(
                            if (isDeviceStep) R.string.routines_step_badge_device else R.string.routines_step_badge_ai
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = progress.currentStepCommand,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoutineEditorBottomSheet(
    editingRoutine: VoiceRoutineEntity?,
    existingRoutines: List<VoiceRoutineEntity>,
    appLanguage: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        name: String,
        triggerPhrase: String,
        iconKey: String,
        steps: List<RoutineStep>,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val hudAccents = LocalHudAccents.current

    var name by rememberSaveable(editingRoutine?.id) {
        mutableStateOf(editingRoutine?.name.orEmpty())
    }
    var triggerPhrase by rememberSaveable(editingRoutine?.id) {
        mutableStateOf(editingRoutine?.triggerPhrase.orEmpty())
    }
    var iconKey by rememberSaveable(editingRoutine?.id) {
        mutableStateOf(editingRoutine?.iconKey ?: "briefing")
    }

    val initialSteps = remember(editingRoutine?.id, editingRoutine?.stepsJson) {
        editingRoutine?.let { RoutineEngineLogic.decodeSteps(it.stepsJson) }.orEmpty()
    }
    val steps = remember(editingRoutine?.id) {
        mutableStateListOf<RoutineStep>().apply { addAll(initialSteps) }
    }

    var composerStepType by rememberSaveable(editingRoutine?.id) {
        mutableStateOf(RoutineStepType.DEVICE_COMMAND)
    }
    var composerCommandText by rememberSaveable(editingRoutine?.id) {
        mutableStateOf("")
    }
    var composerDelayMs by rememberSaveable(editingRoutine?.id) {
        mutableStateOf(0L)
    }
    var editingStepId by rememberSaveable(editingRoutine?.id) {
        mutableStateOf<String?>(null)
    }

    val presets = remember(appLanguage) { RoutineEngineLogic.presetSteps(appLanguage) }
    val filteredPresets = remember(presets, composerStepType) {
        presets.filter { it.type == composerStepType }
    }

    val hasConflict = remember(triggerPhrase, existingRoutines, editingRoutine?.id) {
        RoutineEngineLogic.hasTriggerConflict(
            candidateTrigger = triggerPhrase,
            existingRoutines = existingRoutines,
            excludeRoutineId = editingRoutine?.id,
        )
    }
    val sensitiveMatches = remember(steps.toList()) {
        RoutineEngineLogic.findSensitiveMatches(steps.toList())
    }

    val canSave = name.isNotBlank() && triggerPhrase.isNotBlank() && steps.isNotEmpty()

    fun commitComposerStep() {
        val cleaned = composerCommandText.trim()
        if (cleaned.isBlank()) return
        val activeEditId = editingStepId
        if (activeEditId != null) {
            val idx = steps.indexOfFirst { it.id == activeEditId }
            if (idx >= 0) {
                steps[idx] = steps[idx].copy(
                    type = composerStepType,
                    commandText = cleaned,
                    delayAfterMs = composerDelayMs,
                )
            }
            editingStepId = null
        } else {
            steps.add(
                RoutineStep(
                    id = UUID.randomUUID().toString(),
                    type = composerStepType,
                    commandText = cleaned,
                    delayAfterMs = composerDelayMs,
                )
            )
        }
        composerCommandText = ""
        composerDelayMs = 0L
    }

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
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        if (editingRoutine == null) R.string.routines_editor_new_title else R.string.routines_editor_edit_title
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("close_routine_editor_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cancel),
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.routines_name_label)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("routine_name_input"),
            )

            OutlinedTextField(
                value = triggerPhrase,
                onValueChange = { triggerPhrase = it },
                label = { Text(stringResource(R.string.routines_trigger_label)) },
                singleLine = true,
                isError = hasConflict,
                supportingText = if (hasConflict) {
                    {
                        Text(
                            text = stringResource(R.string.routines_trigger_conflict),
                            color = hudAccents.alertCoral,
                        )
                    }
                } else {
                    null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("routine_trigger_input"),
            )

            Text(
                text = stringResource(R.string.routines_icon_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ShortcutIconOptions.forEach { option ->
                    val optionLabel = stringResource(option.labelRes)
                    FilterChip(
                        selected = iconKey == option.key,
                        onClick = { iconKey = option.key },
                        leadingIcon = {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = optionLabel,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(optionLabel) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("routine_icon_chip_${option.key}"),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.routines_chain_title, steps.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (sensitiveMatches.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = hudAccents.processingContainer,
                    border = BorderStroke(1.dp, hudAccents.processingAmber.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Security,
                            contentDescription = null,
                            tint = hudAccents.processingAmber,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.routines_bio_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = hudAccents.processingAmber,
                        )
                    }
                }
            }

            if (steps.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Text(
                        text = stringResource(R.string.routines_chain_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                    )
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("routine_steps_editor_list"),
                ) {
                    steps.forEachIndexed { index, step ->
                        val isDevice = step.type == RoutineStepType.DEVICE_COMMAND
                        val typeColor = if (isDevice) hudAccents.onlineEmerald else MaterialTheme.colorScheme.primary
                        val typeContainer = if (isDevice) hudAccents.onlineContainer else MaterialTheme.colorScheme.primaryContainer
                        val isBeingEdited = editingStepId == step.id

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isBeingEdited) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isBeingEdited) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = typeContainer,
                                ) {
                                    Box(
                                        modifier = Modifier.size(26.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "${index + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = typeColor,
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = typeContainer,
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    if (isDevice) R.string.routines_step_badge_device else R.string.routines_step_badge_ai
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = typeColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                        if (step.delayAfterMs > 0L) {
                                            Text(
                                                text = "+${step.delayAfterMs / 1000L}s",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = step.commandText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        if (index > 0) {
                                            val item = steps.removeAt(index)
                                            steps.add(index - 1, item)
                                        }
                                    },
                                    enabled = index > 0,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("routine_step_move_up_$index"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = stringResource(R.string.routines_move_up_desc),
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        if (index < steps.lastIndex) {
                                            val item = steps.removeAt(index)
                                            steps.add(index + 1, item)
                                        }
                                    },
                                    enabled = index < steps.lastIndex,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("routine_step_move_down_$index"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = stringResource(R.string.routines_move_down_desc),
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        editingStepId = step.id
                                        composerStepType = step.type
                                        composerCommandText = step.commandText
                                        composerDelayMs = step.delayAfterMs
                                    },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("routine_step_edit_$index"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = stringResource(R.string.routines_edit_step_desc),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        if (editingStepId == step.id) {
                                            editingStepId = null
                                            composerCommandText = ""
                                        }
                                        steps.removeAt(index)
                                    },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("routine_step_delete_$index"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(R.string.routines_remove_step_desc),
                                        tint = hudAccents.alertCoral,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Step Composer Box
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = composerStepType == RoutineStepType.DEVICE_COMMAND,
                            onClick = { composerStepType = RoutineStepType.DEVICE_COMMAND },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.SettingsRemote,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(stringResource(R.string.routines_step_type_device)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = hudAccents.onlineContainer,
                                selectedLabelColor = hudAccents.onlineEmerald,
                                selectedLeadingIconColor = hudAccents.onlineEmerald,
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("step_type_device"),
                        )
                        FilterChip(
                            selected = composerStepType == RoutineStepType.AI_QUERY,
                            onClick = { composerStepType = RoutineStepType.AI_QUERY },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(stringResource(R.string.routines_step_type_ai)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("step_type_ai"),
                        )
                    }

                    Text(
                        text = stringResource(R.string.routines_presets_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        filteredPresets.forEachIndexed { idx, preset ->
                            FilterChip(
                                selected = composerCommandText == preset.commandText,
                                onClick = {
                                    if (editingStepId == null) {
                                        steps.add(
                                            RoutineStep(
                                                id = UUID.randomUUID().toString(),
                                                type = preset.type,
                                                commandText = preset.commandText,
                                                delayAfterMs = composerDelayMs,
                                            )
                                        )
                                    } else {
                                        composerCommandText = preset.commandText
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (preset.type == RoutineStepType.DEVICE_COMMAND) {
                                            Icons.Outlined.Bolt
                                        } else {
                                            Icons.Rounded.AutoAwesome
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                    )
                                },
                                label = { Text(preset.label) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("routine_preset_chip_${composerStepType.name.lowercase()}_$idx"),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = composerCommandText,
                        onValueChange = { composerCommandText = it },
                        label = {
                            Text(
                                stringResource(
                                    if (composerStepType == RoutineStepType.DEVICE_COMMAND) {
                                        R.string.routines_step_input_device_hint
                                    } else {
                                        R.string.routines_step_input_ai_hint
                                    }
                                )
                            )
                        },
                        minLines = 1,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("routine_step_input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.routines_delay_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val delayOptions = listOf(
                                0L to R.string.routines_delay_0s,
                                1000L to R.string.routines_delay_1s,
                                2000L to R.string.routines_delay_2s,
                            )
                            delayOptions.forEach { (delayVal, labelRes) ->
                                FilterChip(
                                    selected = composerDelayMs == delayVal,
                                    onClick = { composerDelayMs = delayVal },
                                    label = { Text(stringResource(labelRes)) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("routine_delay_chip_${delayVal}"),
                                )
                            }
                        }

                        Button(
                            onClick = { commitComposerStep() },
                            enabled = composerCommandText.isNotBlank(),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("add_step_to_chain_button"),
                        ) {
                            Icon(
                                imageVector = if (editingStepId != null) Icons.Rounded.Check else Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                stringResource(
                                    if (editingStepId != null) R.string.routines_update_step_btn else R.string.routines_add_step_btn
                                )
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("cancel_routine_editor_button"),
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Button(
                    onClick = {
                        onSave(
                            editingRoutine?.id,
                            name.trim(),
                            triggerPhrase.trim(),
                            iconKey,
                            steps.toList(),
                        )
                    },
                    enabled = canSave,
                    modifier = Modifier
                        .weight(1.4f)
                        .minimumInteractiveComponentSize()
                        .testTag("save_routine_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
}
