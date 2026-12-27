package com.example.ui.components

import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ArushiLocalRepository
import com.example.data.local.QuickShortcutEntity
import com.example.data.preferences.AppLanguage

data class ShortcutIconOption(
    val key: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
)

val ShortcutIconOptions = listOf(
    ShortcutIconOption("weather", R.string.shortcut_icon_weather, Icons.Outlined.WbSunny),
    ShortcutIconOption("briefing", R.string.shortcut_icon_briefing, Icons.Outlined.Bolt),
    ShortcutIconOption("diagnostics", R.string.shortcut_icon_system, Icons.Rounded.Memory),
    ShortcutIconOption("flashlight", R.string.shortcut_icon_torch, Icons.Rounded.FlashlightOn),
    ShortcutIconOption("time", R.string.shortcut_icon_time, Icons.Rounded.Schedule),
    ShortcutIconOption("timer", R.string.shortcut_icon_timer, Icons.Rounded.Timer),
    ShortcutIconOption("alarm", R.string.shortcut_icon_alarm, Icons.Outlined.Alarm),
    ShortcutIconOption("notes", R.string.shortcut_icon_notes, Icons.Outlined.BookmarkAdd),
    ShortcutIconOption("search", R.string.shortcut_icon_search, Icons.Outlined.Search),
    ShortcutIconOption("spark", R.string.shortcut_icon_ai, Icons.Rounded.AutoAwesome),
)

fun shortcutIconForKey(iconKey: String): ImageVector {
    return ShortcutIconOptions.firstOrNull { it.key == iconKey }?.icon ?: Icons.Rounded.AutoAwesome
}

private data class ShortcutPresetTemplate(
    val label: String,
    val command: String,
    val iconKey: String,
)

private fun suggestedShortcutPresets(language: AppLanguage): List<ShortcutPresetTemplate> =
    if (language == AppLanguage.HINDI) {
        listOf(
            ShortcutPresetTemplate("मौसम", "आज का मौसम और तापमान सलाह क्या है?", "weather"),
            ShortcutPresetTemplate("दैनिक ब्रीफिंग", "मुझे आज के लिए एक संक्षिप्त JARVIS दैनिक ब्रीफिंग दो", "briefing"),
            ShortcutPresetTemplate("नोट्स पढ़ें", "मेरे नोट्स पढ़ो", "notes"),
            ShortcutPresetTemplate("सुबह 7 अलार्म", "सुबह 7 बजे का अलार्म सेट करो", "alarm"),
            ShortcutPresetTemplate("फोकस टिप", "आज के लिए एक 60-सेकंड उत्पादकता सुझाव दो", "spark"),
            ShortcutPresetTemplate("ChatGPT", "Open ChatGPT", "spark"),
            ShortcutPresetTemplate("Groq", "Open Groq", "briefing"),
            ShortcutPresetTemplate("ElevenLabs", "Open ElevenLabs", "spark"),
            ShortcutPresetTemplate("Manus AI", "Open Manus AI", "spark"),
        )
    } else {
        listOf(
            ShortcutPresetTemplate("Weather", "What's the weather outlook and temperature advice for today?", "weather"),
            ShortcutPresetTemplate("Daily Briefing", "Give me a crisp JARVIS-style daily briefing", "briefing"),
            ShortcutPresetTemplate("Read Notes", "Read my notes", "notes"),
            ShortcutPresetTemplate("7 AM Alarm", "Set an alarm for 7:00 AM", "alarm"),
            ShortcutPresetTemplate("Focus Tip", "Give me one 60-second productivity tip", "spark"),
            ShortcutPresetTemplate("ChatGPT", "Open ChatGPT", "spark"),
            ShortcutPresetTemplate("Groq", "Open Groq", "briefing"),
            ShortcutPresetTemplate("ElevenLabs", "Open ElevenLabs", "spark"),
            ShortcutPresetTemplate("Manus AI", "Open Manus AI", "spark"),
        )
    }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuickCommandRow(
    shortcuts: List<QuickShortcutEntity>,
    onCommandSelected: (String) -> Unit,
    onFlashlightToggle: () -> Unit,
    isFlashlightOn: Boolean,
    onCustomizeClick: () -> Unit,
    onEditShortcut: (QuickShortcutEntity) -> Unit = { onCustomizeClick() },
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val chipShape = RoundedCornerShape(10.dp)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = stringResource(R.string.shortcuts_row_title).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                onClick = onCustomizeClick,
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("customize_shortcuts_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = stringResource(R.string.shortcuts_customize_desc),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(R.string.shortcuts_customize_btn),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quick_shortcuts_row"),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(shortcuts, key = { it.id }) { shortcut ->
                val isFlashlightAction = shortcut.isSystemAction &&
                    shortcut.command == ArushiLocalRepository.FLASHLIGHT_ACTION_COMMAND
                val displayLabel = if (isFlashlightAction && isFlashlightOn) {
                    stringResource(R.string.shortcuts_torch_on)
                } else {
                    shortcut.label
                }
                val isHighlighted = isFlashlightAction && isFlashlightOn
                val interactionSource = remember { MutableInteractionSource() }

                Surface(
                    shape = chipShape,
                    color = if (isHighlighted) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isHighlighted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(chipShape)
                        .testTag("quick_chip_${shortcut.id}")
                        .combinedClickable(
                            interactionSource = interactionSource,
                            indication = ripple(bounded = true),
                            role = Role.Button,
                            onClick = {
                                if (isFlashlightAction) {
                                    onFlashlightToggle()
                                } else {
                                    onCommandSelected(shortcut.command)
                                }
                            },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onEditShortcut(shortcut)
                            },
                        ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = shortcutIconForKey(shortcut.iconKey),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = displayLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isHighlighted) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            item(key = "add_shortcut_chip") {
                AssistChip(
                    onClick = onCustomizeClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("quick_add_shortcut_chip"),
                    label = {
                        Text(
                            text = stringResource(R.string.shortcuts_add_btn),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.shortcuts_customize_desc),
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        labelColor = MaterialTheme.colorScheme.primary,
                        leadingIconContentColor = MaterialTheme.colorScheme.primary,
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomizeShortcutsBottomSheet(
    shortcuts: List<QuickShortcutEntity>,
    appLanguage: AppLanguage = AppLanguage.ENGLISH,
    initialEditShortcutId: Long? = null,
    onDismiss: () -> Unit,
    onAddShortcut: (label: String, command: String, iconKey: String) -> Unit,
    onUpdateShortcut: (QuickShortcutEntity) -> Unit,
    onDeleteShortcut: (Long) -> Unit,
    onMoveShortcut: (Long, Int) -> Unit,
    onResetDefaults: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editingShortcut by rememberSaveable(initialEditShortcutId) { mutableStateOf(initialEditShortcutId) }
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(initialEditShortcutId) {
        if (initialEditShortcutId != null) {
            editingShortcut = initialEditShortcutId
        }
    }

    val shortcutBeingEdited = shortcuts.firstOrNull { it.id == editingShortcut }
    val presets = remember(appLanguage) { suggestedShortcutPresets(appLanguage) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.shortcuts_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.shortcuts_long_press_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("close_shortcuts_sheet_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cancel),
                    )
                }
            }

            Text(
                text = stringResource(R.string.shortcuts_presets_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                presets.forEachIndexed { idx, preset ->
                    val alreadyAdded = shortcuts.any {
                        it.label.equals(preset.label, ignoreCase = true)
                    }
                    FilterChip(
                        selected = alreadyAdded,
                        onClick = {
                            if (!alreadyAdded) {
                                onAddShortcut(preset.label, preset.command, preset.iconKey)
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = shortcutIconForKey(preset.iconKey),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(if (alreadyAdded) preset.label else "+ ${preset.label}") },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("shortcut_preset_chip_$idx"),
                    )
                }
            }

            if (shortcuts.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Text(
                        text = stringResource(R.string.shortcuts_empty_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .testTag("shortcuts_editor_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(shortcuts, key = { _, item -> item.id }) { index, item ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = shortcutIconForKey(item.iconKey),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (item.isSystemAction) {
                                            stringResource(R.string.shortcuts_system_toggle_sub)
                                        } else {
                                            item.command
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveShortcut(item.id, -1) },
                                    enabled = index > 0,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("move_up_shortcut_${item.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = stringResource(R.string.shortcuts_move_up_desc),
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveShortcut(item.id, 1) },
                                    enabled = index < shortcuts.lastIndex,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("move_down_shortcut_${item.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = stringResource(R.string.shortcuts_move_down_desc),
                                    )
                                }
                                if (!item.isSystemAction) {
                                    IconButton(
                                        onClick = { editingShortcut = item.id },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("edit_shortcut_${item.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = stringResource(R.string.shortcuts_edit_desc),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteShortcut(item.id) },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("delete_shortcut_${item.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(R.string.delete_desc),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onResetDefaults,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reset_shortcuts_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(stringResource(R.string.shortcuts_reset_btn))
                }
                Button(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("add_shortcut_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(stringResource(R.string.shortcuts_add_btn))
                }
            }
        }
    }

    if (showCreateDialog) {
        ShortcutEditorDialog(
            initialLabel = "",
            initialCommand = "",
            initialIconKey = "spark",
            isEditing = false,
            onDismiss = { showCreateDialog = false },
            onSave = { label, command, iconKey ->
                onAddShortcut(label, command, iconKey)
                showCreateDialog = false
            },
        )
    }

    if (shortcutBeingEdited != null) {
        ShortcutEditorDialog(
            initialLabel = shortcutBeingEdited.label,
            initialCommand = shortcutBeingEdited.command,
            initialIconKey = shortcutBeingEdited.iconKey,
            isEditing = true,
            onDismiss = { editingShortcut = null },
            onSave = { label, command, iconKey ->
                onUpdateShortcut(
                    shortcutBeingEdited.copy(
                        label = label.trim(),
                        command = command.trim(),
                        iconKey = iconKey,
                    )
                )
                editingShortcut = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShortcutEditorDialog(
    initialLabel: String,
    initialCommand: String,
    initialIconKey: String,
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
) {
    var label by rememberSaveable(initialLabel) { mutableStateOf(initialLabel) }
    var command by rememberSaveable(initialCommand) { mutableStateOf(initialCommand) }
    var iconKey by rememberSaveable(initialIconKey) { mutableStateOf(initialIconKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (isEditing) R.string.shortcuts_edit_title else R.string.shortcuts_new_title
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.shortcuts_label_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shortcut_label_input"),
                )
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it },
                    label = { Text(stringResource(R.string.shortcuts_command_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shortcut_command_input"),
                )
                Text(
                    text = stringResource(R.string.shortcuts_icon_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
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
                                .testTag("shortcut_icon_chip_${option.key}"),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(label, command, iconKey) },
                enabled = label.isNotBlank() && command.isNotBlank(),
                modifier = Modifier.testTag("save_shortcut_button"),
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
