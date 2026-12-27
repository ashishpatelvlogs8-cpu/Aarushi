package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.HudColorTheme
import com.example.data.preferences.ReactorColorTheme
import com.example.data.preferences.VoiceAssistantMode
import com.example.ui.ArushiHudUiState
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.hudThemeBundleFor
import com.example.ui.theme.reactorPaletteFor
import com.example.voice.VoiceSynthesisConfig
import com.example.voice.WakeWordMatcher
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceSettingsBottomSheet(
    state: ArushiHudUiState,
    onDismiss: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onToggleContinuousConversation: () -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onSetVoicePitch: (Float) -> Unit,
    onSetVoiceVolume: (Float) -> Unit = {},
    onSetPreferFemaleVoice: (Boolean) -> Unit = {},
    onSetPreferredVoice: (String?) -> Unit,
    onSetWakeWordPhrase: (String) -> Unit,
    onSetReactorTheme: (ReactorColorTheme) -> Unit,
    onSetHudTheme: (HudColorTheme) -> Unit = {},
    onSetSyncReactorWithHudTheme: (Boolean) -> Unit = {},
    onSetDarkHudTheme: (Boolean) -> Unit = {},
    onRefreshVoices: () -> Unit,
    onResetVoiceSettings: () -> Unit,
    onTestVoice: (String) -> Unit,
    onSelectVoiceAssistantMode: (VoiceAssistantMode) -> Unit = {},
    onSetAppLanguage: (AppLanguage) -> Unit = {},
    onOpenAssistantSettings: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val testPhrase = stringResource(
        R.string.assistant_settings_test_phrase_fmt,
        state.preferences.assistantName,
    )
    var showWakePhraseDialog by rememberSaveable { mutableStateOf(false) }
    var showHudThemeMenu by rememberSaveable { mutableStateOf(false) }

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.voice_settings_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("close_voice_settings_sheet_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cancel),
                    )
                }
            }

            if (onOpenAssistantSettings != null) {
                Surface(
                    onClick = {
                        onDismiss()
                        onOpenAssistantSettings()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("sheet_open_assistant_settings_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.preferences.assistantName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.assistant_settings_open_btn),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.voice_assistant_selection_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = !state.preferences.isNewFemaleAssistant,
                            onClick = { onSelectVoiceAssistantMode(VoiceAssistantMode.OLD_ASSISTANT) },
                            label = { Text(stringResource(R.string.voice_assistant_option_1_title)) },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("sheet_select_assistant_old"),
                        )
                        FilterChip(
                            selected = state.preferences.isNewFemaleAssistant,
                            onClick = { onSelectVoiceAssistantMode(VoiceAssistantMode.NEW_FEMALE_ASSISTANT) },
                            label = { Text(stringResource(R.string.voice_assistant_option_2_title)) },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("sheet_select_assistant_female"),
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Translate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.language_section_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = stringResource(R.string.language_section_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppLanguage.entries.forEach { language ->
                            val selected = state.preferences.appLanguage == language
                            FilterChip(
                                selected = selected,
                                onClick = { onSetAppLanguage(language) },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                } else null,
                                label = { Text(language.nativeLabel) },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("sheet_language_chip_${language.name}"),
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Hearing,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.wake_word_phrase_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "\"${state.preferences.wakeWordPhrase}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showWakePhraseDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sheet_edit_wake_phrase_button"),
                    ) {
                        Text(stringResource(R.string.wake_word_edit_btn))
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.auto_speak_label),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.auto_speak_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.preferences.autoSpeak,
                        onCheckedChange = { onToggleAutoSpeak() },
                        modifier = Modifier.testTag("sheet_switch_auto_speak"),
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.continuous_conv_setting_title),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.continuous_conv_setting_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.preferences.continuousConversationMode,
                        onCheckedChange = { onToggleContinuousConversation() },
                        modifier = Modifier.testTag("sheet_switch_continuous_conversation"),
                    )
                }
            }

            VoiceSynthesisControls(
                state = state,
                testPhrase = testPhrase,
                onSetSpeechRate = onSetSpeechRate,
                onSetVoicePitch = onSetVoicePitch,
                onSetVoiceVolume = onSetVoiceVolume,
                onSetPreferFemaleVoice = onSetPreferFemaleVoice,
                onSetPreferredVoice = onSetPreferredVoice,
                onRefreshVoices = onRefreshVoices,
                onResetVoiceSettings = onResetVoiceSettings,
                onTestVoice = onTestVoice,
                tagPrefix = "sheet_",
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            HudThemeQuickPicker(
                selectedTheme = state.preferences.hudTheme,
                isDarkHud = state.preferences.darkHudTheme,
                onSelectTheme = onSetHudTheme,
                onOpenThemeMenu = { showHudThemeMenu = true },
                tagPrefix = "sheet_",
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            ReactorThemePicker(
                selectedTheme = state.preferences.reactorTheme,
                onSelectTheme = onSetReactorTheme,
                tagPrefix = "sheet_",
            )
        }
    }

    if (showWakePhraseDialog) {
        CustomWakePhraseDialog(
            currentPhrase = state.preferences.wakeWordPhrase,
            onDismiss = { showWakePhraseDialog = false },
            onSavePhrase = { phrase ->
                onSetWakeWordPhrase(phrase)
                showWakePhraseDialog = false
            },
        )
    }

    if (showHudThemeMenu) {
        HudThemeMenuSheet(
            selectedTheme = state.preferences.hudTheme,
            isDarkHud = state.preferences.darkHudTheme,
            syncReactorWithHud = state.preferences.syncReactorWithHudTheme,
            onSelectTheme = onSetHudTheme,
            onToggleDarkHud = onSetDarkHudTheme,
            onToggleSyncReactor = onSetSyncReactorWithHudTheme,
            onDismiss = { showHudThemeMenu = false },
        )
    }
}

private val DefaultWakePresets = listOf(
    "Hey Arushi",
    "OK Arushi",
    "Arushi",
    "Hey Jarvis",
    "Computer",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WakeWordPhraseControls(
    currentPhrase: String,
    onSelectPhrase: (String) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "",
    externalDraftPhrase: String? = null,
    onDraftPhraseChange: ((String) -> Unit)? = null,
    showApplyButton: Boolean = true,
) {
    var internalDraftPhrase by rememberSaveable(currentPhrase) { mutableStateOf(currentPhrase) }
    LaunchedEffect(currentPhrase) {
        if (externalDraftPhrase == null) {
            internalDraftPhrase = currentPhrase
        }
    }

    val draftPhrase = externalDraftPhrase ?: internalDraftPhrase
    val updateDraft: (String) -> Unit = { updated ->
        val bounded = updated.take(WakeWordMatcher.MAX_PHRASE_LENGTH)
        if (onDraftPhraseChange != null) {
            onDraftPhraseChange(bounded)
        } else {
            internalDraftPhrase = bounded
        }
    }

    val sanitizedDraft = WakeWordMatcher.sanitizePhrase(draftPhrase)
    val isValidDraft = sanitizedDraft.isNotBlank()
    val hasPendingChange = isValidDraft && !sanitizedDraft.equals(currentPhrase, ignoreCase = false)
    val isPreset = DefaultWakePresets.any { it.equals(currentPhrase, ignoreCase = true) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.wake_word_phrase_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.wake_word_active_trigger, currentPhrase),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DefaultWakePresets.forEachIndexed { idx, phrase ->
                FilterChip(
                    selected = currentPhrase.equals(phrase, ignoreCase = true),
                    onClick = {
                        updateDraft(phrase)
                        onSelectPhrase(phrase)
                    },
                    label = { Text(phrase) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${tagPrefix}wake_phrase_chip_$idx"),
                )
            }
            if (!isPreset) {
                FilterChip(
                    selected = true,
                    onClick = {},
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = { Text("${stringResource(R.string.wake_word_custom_chip)}: $currentPhrase") },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${tagPrefix}wake_phrase_custom_chip"),
                )
            }
        }

        OutlinedTextField(
            value = draftPhrase,
            onValueChange = updateDraft,
            label = { Text(stringResource(R.string.wake_word_custom_input_label)) },
            placeholder = { Text(stringResource(R.string.wake_word_custom_input_hint)) },
            singleLine = true,
            isError = draftPhrase.isNotBlank() && !isValidDraft,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = {
                    if (isValidDraft) {
                        onSelectPhrase(sanitizedDraft)
                    }
                },
            ),
            supportingText = if (draftPhrase.isNotBlank() && !isValidDraft) {
                { Text(stringResource(R.string.wake_word_min_chars_error)) }
            } else {
                null
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${tagPrefix}custom_wake_phrase_input"),
        )

        if (showApplyButton || !currentPhrase.equals("Hey Arushi", ignoreCase = true)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showApplyButton) {
                    Button(
                        onClick = {
                            if (isValidDraft) {
                                onSelectPhrase(sanitizedDraft)
                            }
                        },
                        enabled = hasPendingChange,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${tagPrefix}apply_custom_wake_phrase_button"),
                    ) {
                        Text(stringResource(R.string.wake_word_apply_btn))
                    }
                }
                if (!currentPhrase.equals("Hey Arushi", ignoreCase = true)) {
                    TextButton(
                        onClick = {
                            updateDraft("Hey Arushi")
                            onSelectPhrase("Hey Arushi")
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${tagPrefix}reset_wake_phrase_button"),
                    ) {
                        Text(stringResource(R.string.wake_word_reset_btn))
                    }
                }
            }
        }
    }
}

@Composable
fun CustomWakePhraseDialog(
    currentPhrase: String,
    onDismiss: () -> Unit,
    onSavePhrase: (String) -> Unit,
) {
    var draftPhrase by rememberSaveable(currentPhrase) { mutableStateOf(currentPhrase) }
    val sanitized = WakeWordMatcher.sanitizePhrase(draftPhrase)
    val isValid = sanitized.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wake_word_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.wake_word_dialog_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                WakeWordPhraseControls(
                    currentPhrase = currentPhrase,
                    onSelectPhrase = { chosen ->
                        draftPhrase = chosen
                        onSavePhrase(chosen)
                    },
                    tagPrefix = "dialog_",
                    externalDraftPhrase = draftPhrase,
                    onDraftPhraseChange = { draftPhrase = it },
                    showApplyButton = false,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isValid) onSavePhrase(sanitized)
                },
                enabled = isValid,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("dialog_confirm_wake_phrase_button"),
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReactorThemePicker(
    selectedTheme: ReactorColorTheme,
    onSelectTheme: (ReactorColorTheme) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "",
) {
    val hudAccents = LocalHudAccents.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = reactorPaletteFor(selectedTheme, hudAccents.isDarkHud).primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.reactor_theme_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = stringResource(R.string.reactor_theme_sub),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReactorColorTheme.entries.forEach { theme ->
                val palette = reactorPaletteFor(theme, hudAccents.isDarkHud)
                val isSelected = selectedTheme == theme
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectTheme(theme) },
                    leadingIcon = {
                        Canvas(modifier = Modifier.size(18.dp)) {
                            val c = Offset(size.width / 2f, size.height / 2f)
                            drawCircle(
                                color = palette.primary.copy(alpha = 0.25f),
                                radius = size.minDimension * 0.48f,
                                center = c,
                            )
                            drawCircle(
                                color = palette.primary,
                                radius = size.minDimension * 0.42f,
                                center = c,
                                style = Stroke(width = 2.dp.toPx()),
                            )
                            drawCircle(
                                color = palette.secondary,
                                radius = size.minDimension * 0.22f,
                                center = c,
                            )
                        }
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else null,
                    label = { Text(stringResource(theme.labelRes)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.primary.copy(alpha = 0.16f),
                        selectedLabelColor = palette.primary,
                        selectedLeadingIconColor = palette.primary,
                        selectedTrailingIconColor = palette.primary,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        selectedBorderColor = palette.primary.copy(alpha = 0.8f),
                        selectedBorderWidth = 1.5.dp,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${tagPrefix}reactor_theme_chip_${theme.name}"),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HudThemeQuickPicker(
    selectedTheme: HudColorTheme,
    isDarkHud: Boolean,
    onSelectTheme: (HudColorTheme) -> Unit,
    onOpenThemeMenu: () -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "",
) {
    val activeBundle = remember(selectedTheme, isDarkHud) {
        hudThemeBundleFor(selectedTheme, isDarkHud)
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Palette,
                    contentDescription = null,
                    tint = activeBundle.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Column {
                    Text(
                        text = stringResource(R.string.hud_theme_menu_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(selectedTheme.labelRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = activeBundle.colorScheme.primary,
                    )
                }
            }
            OutlinedButton(
                onClick = onOpenThemeMenu,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("${tagPrefix}open_hud_theme_menu_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.hud_theme_open_menu_btn))
            }
        }

        HudThemeLivePreviewCard(
            theme = selectedTheme,
            isDarkHud = isDarkHud,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HudColorTheme.entries.forEach { theme ->
                val bundle = remember(theme, isDarkHud) { hudThemeBundleFor(theme, isDarkHud) }
                val isSelected = selectedTheme == theme
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectTheme(theme) },
                    leadingIcon = {
                        Canvas(modifier = Modifier.size(18.dp)) {
                            val r = size.minDimension * 0.45f
                            val c = Offset(size.width / 2f, size.height / 2f)
                            drawCircle(
                                color = bundle.colorScheme.surface,
                                radius = r,
                                center = c,
                            )
                            drawArc(
                                color = bundle.colorScheme.primary,
                                startAngle = -90f,
                                sweepAngle = 180f,
                                useCenter = true,
                                size = size,
                            )
                            drawArc(
                                color = bundle.colorScheme.secondary,
                                startAngle = 90f,
                                sweepAngle = 180f,
                                useCenter = true,
                                size = size,
                            )
                            drawCircle(
                                color = bundle.colorScheme.outline,
                                radius = r,
                                center = c,
                                style = Stroke(width = 1.5.dp.toPx()),
                            )
                        }
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else null,
                    label = { Text(stringResource(theme.labelRes)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = bundle.colorScheme.primary.copy(alpha = 0.16f),
                        selectedLabelColor = bundle.colorScheme.primary,
                        selectedLeadingIconColor = bundle.colorScheme.primary,
                        selectedTrailingIconColor = bundle.colorScheme.primary,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        selectedBorderColor = bundle.colorScheme.primary.copy(alpha = 0.85f),
                        selectedBorderWidth = 1.5.dp,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${tagPrefix}hud_theme_chip_${theme.name}"),
                )
            }
        }
    }
}

@Composable
fun HudThemeLivePreviewCard(
    theme: HudColorTheme,
    isDarkHud: Boolean,
    modifier: Modifier = Modifier,
) {
    val bundle = remember(theme, isDarkHud) { hudThemeBundleFor(theme, isDarkHud) }
    val primary = bundle.colorScheme.primary
    val secondary = bundle.colorScheme.secondary
    val tertiary = bundle.colorScheme.tertiary
    val themeName = stringResource(theme.labelRes)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.horizontalGradient(bundle.accents.hudGradientColors))
            .padding(1.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(15.dp),
            color = bundle.colorScheme.surface.copy(alpha = 0.82f),
            border = BorderStroke(1.dp, primary.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = stringResource(R.string.hud_theme_preview_label),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = primary,
                    )
                    Text(
                        text = stringResource(R.string.hud_theme_preview_status, themeName),
                        style = MaterialTheme.typography.labelMedium,
                        color = bundle.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(theme.subtitleRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = bundle.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(primary, secondary, tertiary).forEach { dotColor ->
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HudThemeMenuSheet(
    selectedTheme: HudColorTheme,
    isDarkHud: Boolean,
    syncReactorWithHud: Boolean,
    onSelectTheme: (HudColorTheme) -> Unit,
    onToggleDarkHud: (Boolean) -> Unit,
    onToggleSyncReactor: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.hud_theme_sheet_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.hud_theme_sheet_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("close_hud_theme_menu_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cancel),
                    )
                }
            }

            HudThemeLivePreviewCard(
                theme = selectedTheme,
                isDarkHud = isDarkHud,
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = stringResource(R.string.systems_dark_hud_title),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.systems_dark_hud_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = isDarkHud,
                            onCheckedChange = onToggleDarkHud,
                            modifier = Modifier.testTag("hud_theme_sheet_dark_switch"),
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = stringResource(R.string.hud_theme_sync_reactor_title),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.hud_theme_sync_reactor_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = syncReactorWithHud,
                            onCheckedChange = onToggleSyncReactor,
                            modifier = Modifier.testTag("hud_theme_sheet_sync_reactor_switch"),
                        )
                    }
                }
            }

            HudColorTheme.entries.forEach { theme ->
                val bundle = remember(theme, isDarkHud) { hudThemeBundleFor(theme, isDarkHud) }
                val isSelected = selectedTheme == theme
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) {
                        bundle.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        bundle.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                    },
                    border = BorderStroke(
                        width = if (isSelected) 1.75.dp else 1.dp,
                        color = if (isSelected) {
                            bundle.colorScheme.primary
                        } else {
                            bundle.colorScheme.outline.copy(alpha = 0.75f)
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(role = Role.RadioButton) { onSelectTheme(theme) }
                        .testTag("hud_theme_menu_option_${theme.name}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.linearGradient(bundle.accents.hudGradientColors))
                                .padding(6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(bundle.colorScheme.primary),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(bundle.colorScheme.secondary),
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(theme.labelRes),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isSelected) bundle.colorScheme.primary else bundle.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(theme.subtitleRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = bundle.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = bundle.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceSynthesisControls(
    state: ArushiHudUiState,
    testPhrase: String,
    onSetSpeechRate: (Float) -> Unit,
    onSetVoicePitch: (Float) -> Unit,
    onSetVoiceVolume: (Float) -> Unit = {},
    onSetPreferFemaleVoice: (Boolean) -> Unit = {},
    onSetPreferredVoice: (String?) -> Unit,
    onRefreshVoices: () -> Unit,
    onResetVoiceSettings: () -> Unit,
    onTestVoice: (String) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "",
) {
    val context = LocalContext.current
    val ttsSettingsIntent = remember {
        Intent("com.android.settings.TTS_SETTINGS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    val canOpenTtsSettings = remember(context) {
        ttsSettingsIntent.resolveActivity(context.packageManager) != null
    }

    var draftRate by remember { mutableFloatStateOf(state.preferences.speechRate) }
    var draftPitch by remember { mutableFloatStateOf(state.preferences.voicePitch) }
    var draftVolume by remember { mutableFloatStateOf(state.preferences.voiceVolume) }
    LaunchedEffect(state.preferences.speechRate) {
        draftRate = state.preferences.speechRate
    }
    LaunchedEffect(state.preferences.voicePitch) {
        draftPitch = state.preferences.voicePitch
    }
    LaunchedEffect(state.preferences.voiceVolume) {
        draftVolume = state.preferences.voiceVolume
    }

    val rateFormatted = VoiceSynthesisConfig.formatMultiplier(draftRate)
    val pitchFormatted = VoiceSynthesisConfig.formatMultiplier(draftPitch)
    val volumeFormatted = VoiceSynthesisConfig.formatVolumePercent(draftVolume)
    val isPreviewing = state.voiceState.isSpeaking &&
        state.voiceState.activeSpeakingText == testPhrase

    val speedPresets = listOf(
        0.75f to stringResource(R.string.tts_rate_preset_slow),
        1.05f to stringResource(R.string.tts_rate_preset_balanced),
        1.30f to stringResource(R.string.tts_rate_preset_brisk),
        1.60f to stringResource(R.string.tts_rate_preset_fast),
    )
    val pitchPresets = listOf(
        0.75f to stringResource(R.string.tts_pitch_preset_deep),
        1.00f to stringResource(R.string.tts_pitch_preset_natural),
        1.15f to stringResource(R.string.tts_pitch_preset_bright),
        1.35f to stringResource(R.string.tts_pitch_preset_crisp),
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Speaking Rate Slider Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        Icon(
                            imageVector = Icons.Outlined.Speed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.speech_rate_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.speech_rate_sub),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier.testTag("${tagPrefix}rate_value_badge"),
                    ) {
                        Text(
                            text = rateFormatted,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = {
                            val next = VoiceSynthesisConfig.stepSpeechRate(draftRate, -1)
                            draftRate = next
                            onSetSpeechRate(next)
                        },
                        enabled = draftRate > VoiceSynthesisConfig.MIN_SPEECH_RATE + 0.005f,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${tagPrefix}rate_step_down"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = stringResource(R.string.tts_rate_decrease_desc),
                        )
                    }
                    Slider(
                        value = draftRate,
                        onValueChange = { draftRate = VoiceSynthesisConfig.clampSpeechRate(it) },
                        onValueChangeFinished = { onSetSpeechRate(draftRate) },
                        valueRange = VoiceSynthesisConfig.MIN_SPEECH_RATE..VoiceSynthesisConfig.MAX_SPEECH_RATE,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("${tagPrefix}slider_speech_rate"),
                    )
                    IconButton(
                        onClick = {
                            val next = VoiceSynthesisConfig.stepSpeechRate(draftRate, +1)
                            draftRate = next
                            onSetSpeechRate(next)
                        },
                        enabled = draftRate < VoiceSynthesisConfig.MAX_SPEECH_RATE - 0.005f,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${tagPrefix}rate_step_up"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.tts_rate_increase_desc),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.tts_scale_slow),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.tts_scale_normal),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.tts_scale_fast),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    speedPresets.forEach { (preset, label) ->
                        FilterChip(
                            selected = abs(draftRate - preset) < 0.03f,
                            onClick = {
                                draftRate = preset
                                onSetSpeechRate(preset)
                            },
                            label = { Text(label) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("${tagPrefix}rate_preset_${preset}"),
                        )
                    }
                }
            }
        }

        // Voice Pitch Slider Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        Icon(
                            imageVector = Icons.Outlined.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.voice_pitch_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.voice_pitch_sub),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier.testTag("${tagPrefix}pitch_value_badge"),
                    ) {
                        Text(
                            text = pitchFormatted,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = {
                            val next = VoiceSynthesisConfig.stepVoicePitch(draftPitch, -1)
                            draftPitch = next
                            onSetVoicePitch(next)
                        },
                        enabled = draftPitch > VoiceSynthesisConfig.MIN_VOICE_PITCH + 0.005f,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${tagPrefix}pitch_step_down"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = stringResource(R.string.tts_pitch_decrease_desc),
                        )
                    }
                    Slider(
                        value = draftPitch,
                        onValueChange = { draftPitch = VoiceSynthesisConfig.clampVoicePitch(it) },
                        onValueChangeFinished = { onSetVoicePitch(draftPitch) },
                        valueRange = VoiceSynthesisConfig.MIN_VOICE_PITCH..VoiceSynthesisConfig.MAX_VOICE_PITCH,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("${tagPrefix}slider_voice_pitch"),
                    )
                    IconButton(
                        onClick = {
                            val next = VoiceSynthesisConfig.stepVoicePitch(draftPitch, +1)
                            draftPitch = next
                            onSetVoicePitch(next)
                        },
                        enabled = draftPitch < VoiceSynthesisConfig.MAX_VOICE_PITCH - 0.005f,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${tagPrefix}pitch_step_up"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.tts_pitch_increase_desc),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.tts_scale_low),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.tts_scale_normal),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.tts_scale_high),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    pitchPresets.forEach { (preset, label) ->
                        FilterChip(
                            selected = abs(draftPitch - preset) < 0.03f,
                            onClick = {
                                draftPitch = preset
                                onSetVoicePitch(preset)
                            },
                            label = { Text(label) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("${tagPrefix}pitch_preset_${preset}"),
                        )
                    }
                }
            }
        }

        // Voice Volume Slider Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        Icon(
                            imageVector = Icons.Outlined.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.voice_volume_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.voice_volume_sub),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier.testTag("${tagPrefix}volume_value_badge"),
                    ) {
                        Text(
                            text = volumeFormatted,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = {
                            val next = VoiceSynthesisConfig.stepVoiceVolume(draftVolume, -1)
                            draftVolume = next
                            onSetVoiceVolume(next)
                        },
                        enabled = draftVolume > VoiceSynthesisConfig.MIN_VOICE_VOLUME + 0.005f,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${tagPrefix}volume_step_down"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = stringResource(R.string.tts_volume_decrease_desc),
                        )
                    }
                    Slider(
                        value = draftVolume,
                        onValueChange = { draftVolume = VoiceSynthesisConfig.clampVoiceVolume(it) },
                        onValueChangeFinished = { onSetVoiceVolume(draftVolume) },
                        valueRange = VoiceSynthesisConfig.MIN_VOICE_VOLUME..VoiceSynthesisConfig.MAX_VOICE_VOLUME,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("${tagPrefix}slider_voice_volume"),
                    )
                    IconButton(
                        onClick = {
                            val next = VoiceSynthesisConfig.stepVoiceVolume(draftVolume, +1)
                            draftVolume = next
                            onSetVoiceVolume(next)
                        },
                        enabled = draftVolume < VoiceSynthesisConfig.MAX_VOICE_VOLUME - 0.005f,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${tagPrefix}volume_step_up"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.tts_volume_increase_desc),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.tts_volume_scale_low),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.tts_volume_scale_mid),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.tts_volume_scale_high),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Natural Female Voice Preference Toggle
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RecordVoiceOver,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.female_voice_toggle_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.female_voice_toggle_sub),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = state.preferences.preferFemaleVoice,
                    onCheckedChange = onSetPreferFemaleVoice,
                    modifier = Modifier.testTag("${tagPrefix}switch_female_voice"),
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

        // System Voices
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.tts_voice_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (canOpenTtsSettings) {
                    TextButton(
                        onClick = { runCatching { context.startActivity(ttsSettingsIntent) } },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${tagPrefix}open_system_tts_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(stringResource(R.string.open_system_tts_settings))
                    }
                }
                IconButton(
                    onClick = onRefreshVoices,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${tagPrefix}refresh_voices_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.refresh_voices_desc),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        if (state.voiceState.availableVoices.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            ) {
                Text(
                    text = stringResource(R.string.tts_voices_empty_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            }
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val isDefaultSelected = state.preferences.preferredVoiceName == null
                FilterChip(
                    selected = isDefaultSelected,
                    onClick = { onSetPreferredVoice(null) },
                    leadingIcon = if (isDefaultSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else null,
                    label = { Text(stringResource(R.string.tts_voice_system_default)) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${tagPrefix}tts_voice_chip_default"),
                )
                state.voiceState.availableVoices.forEach { voiceOption ->
                    val selected = state.preferences.preferredVoiceName == voiceOption.name
                    FilterChip(
                        selected = selected,
                        onClick = { onSetPreferredVoice(voiceOption.name) },
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else null,
                        label = { Text(voiceOption.label) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${tagPrefix}tts_voice_chip_${voiceOption.name}"),
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${tagPrefix}tts_profile_summary"),
        ) {
            Text(
                text = stringResource(
                    R.string.tts_profile_summary_vol,
                    rateFormatted,
                    pitchFormatted,
                    volumeFormatted,
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = {
                    draftRate = VoiceSynthesisConfig.DEFAULT_SPEECH_RATE
                    draftPitch = VoiceSynthesisConfig.DEFAULT_VOICE_PITCH
                    draftVolume = VoiceSynthesisConfig.DEFAULT_VOICE_VOLUME
                    onResetVoiceSettings()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("${tagPrefix}reset_voice_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(stringResource(R.string.reset_voice_defaults))
            }

            Button(
                onClick = {
                    onSetSpeechRate(draftRate)
                    onSetVoicePitch(draftPitch)
                    onSetVoiceVolume(draftVolume)
                    onTestVoice(testPhrase)
                },
                enabled = state.voiceState.ttsReady,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("${tagPrefix}test_voice_button"),
            ) {
                Icon(
                    imageVector = if (isPreviewing) Icons.Rounded.StopCircle else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    stringResource(
                        if (isPreviewing) R.string.stop_voice_btn else R.string.test_voice_btn
                    )
                )
            }
        }
    }
}
