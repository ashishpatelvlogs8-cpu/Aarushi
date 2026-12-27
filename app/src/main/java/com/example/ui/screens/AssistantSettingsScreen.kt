package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.PersonaStyle
import com.example.data.preferences.VoiceAssistantMode
import com.example.data.preferences.VoicePreferencesRepository
import com.example.ui.ArushiHudUiState
import com.example.ui.components.VoiceSynthesisControls
import com.example.ui.theme.LocalHudAccents
import kotlinx.coroutines.launch

private val AssistantNamePresets = listOf("Arushi", "Nova", "Jarvis", "Aria", "Friday")

private data class PersonalityPromptTemplate(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val promptRes: Int,
)

private val PersonalityTemplates = listOf(
    PersonalityPromptTemplate("tactical", R.string.assistant_tpl_tactical_title, R.string.assistant_tpl_tactical_prompt),
    PersonalityPromptTemplate("warm", R.string.assistant_tpl_warm_title, R.string.assistant_tpl_warm_prompt),
    PersonalityPromptTemplate("tutor", R.string.assistant_tpl_tutor_title, R.string.assistant_tpl_tutor_prompt),
    PersonalityPromptTemplate("witty", R.string.assistant_tpl_witty_title, R.string.assistant_tpl_witty_prompt),
    PersonalityPromptTemplate("coder", R.string.assistant_tpl_coder_title, R.string.assistant_tpl_coder_prompt),
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AssistantSettingsScreen(
    state: ArushiHudUiState,
    onBack: () -> Unit,
    onSetAssistantName: (String) -> Unit,
    onSetWakeWordPhrase: (String) -> Unit,
    onSetPersonaStyle: (PersonaStyle) -> Unit,
    onSetPersonalityPrompt: (String) -> Unit,
    onResetAssistantProfile: () -> Unit,
    onSetAppLanguage: (AppLanguage) -> Unit,
    onSelectVoiceAssistantMode: (VoiceAssistantMode) -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onSetVoicePitch: (Float) -> Unit,
    onSetVoiceVolume: (Float) -> Unit,
    onSetPreferFemaleVoice: (Boolean) -> Unit,
    onSetPreferredVoice: (String?) -> Unit,
    onRefreshVoices: () -> Unit,
    onResetVoiceSettings: () -> Unit,
    onTestVoice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val prefs = state.preferences
    val hudAccents = LocalHudAccents.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var nameDraft by rememberSaveable { mutableStateOf(prefs.assistantName) }
    var promptDraft by rememberSaveable { mutableStateOf(prefs.personalityPrompt) }

    LaunchedEffect(prefs.assistantName) {
        nameDraft = prefs.assistantName
    }
    LaunchedEffect(prefs.personalityPrompt) {
        promptDraft = prefs.personalityPrompt
    }

    val showToast: (String) -> Unit = { message ->
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    val saveName: (String) -> Unit = { raw ->
        val clean = VoicePreferencesRepository.sanitizeAssistantName(raw)
        nameDraft = clean
        onSetAssistantName(clean)
        focusManager.clearFocus()
        showToast(context.getString(R.string.assistant_name_saved_toast, clean))
    }

    val savePrompt: (String) -> Unit = { raw ->
        val clean = VoicePreferencesRepository.sanitizePersonalityPrompt(raw)
        promptDraft = clean
        onSetPersonalityPrompt(clean)
        focusManager.clearFocus()
        val msg = if (clean.isBlank()) {
            context.getString(R.string.assistant_personality_cleared_toast)
        } else {
            context.getString(R.string.assistant_personality_saved_toast)
        }
        showToast(msg)
    }

    val sanitizedDraftName = VoicePreferencesRepository.sanitizeAssistantName(nameDraft)
    val isNameDirty = nameDraft.trim() != prefs.assistantName && sanitizedDraftName != prefs.assistantName
    val suggestedWakePhrase = "Hey ${prefs.assistantName}"
    val showWakeSync = !prefs.wakeWordPhrase.equals(suggestedWakePhrase, ignoreCase = true)
    val hasCustomPrompt = prefs.personalityPrompt.isNotBlank()
    val isPromptDirty = promptDraft.trim() != prefs.personalityPrompt
    val testPhrase = stringResource(R.string.assistant_settings_test_phrase_fmt, prefs.assistantName)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(hudAccents.hudGradientColors)),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Column {
                    TopAppBar(
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                            navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                            actionIconContentColor = MaterialTheme.colorScheme.primary,
                        ),
                        title = {
                            Text(
                                text = stringResource(R.string.assistant_settings_title),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("assistant_settings_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.assistant_settings_back_desc),
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    onResetAssistantProfile()
                                    showToast(context.getString(R.string.assistant_settings_reset_toast))
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("assistant_settings_reset_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.RestartAlt,
                                    contentDescription = stringResource(R.string.assistant_settings_reset_desc),
                                )
                            }
                        },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .testTag("assistant_settings_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Section 1: Identity & Assistant Name
                    item(key = "identity_name_section") {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.arushi_official_icon),
                                        contentDescription = prefs.assistantName,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .border(
                                                width = 1.5.dp,
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                                shape = RoundedCornerShape(18.dp),
                                            ),
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = prefs.assistantName,
                                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.testTag("assistant_settings_hero_name"),
                                        )
                                        Text(
                                            text = prefs.personaStyle.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val badgeColor = if (hasCustomPrompt) {
                                            hudAccents.onlineEmerald
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = badgeColor.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f)),
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    if (hasCustomPrompt) {
                                                        R.string.assistant_settings_identity_badge_custom
                                                    } else {
                                                        R.string.assistant_settings_identity_badge_default
                                                    },
                                                ),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = badgeColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                                SettingsSectionHeader(
                                    icon = Icons.Outlined.Badge,
                                    title = stringResource(R.string.assistant_settings_name_section_title),
                                    subtitle = stringResource(R.string.assistant_settings_name_section_sub),
                                )

                                OutlinedTextField(
                                    value = nameDraft,
                                    onValueChange = { updated ->
                                        if (updated.length <= VoicePreferencesRepository.MAX_ASSISTANT_NAME_LENGTH) {
                                            nameDraft = updated
                                        }
                                    },
                                    label = { Text(stringResource(R.string.assistant_name_label)) },
                                    placeholder = { Text(stringResource(R.string.assistant_name_hint)) },
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(
                                                R.string.assistant_personality_char_count,
                                                nameDraft.length,
                                                VoicePreferencesRepository.MAX_ASSISTANT_NAME_LENGTH,
                                            ),
                                        )
                                    },
                                    trailingIcon = {
                                        if (nameDraft.isNotEmpty() && nameDraft != VoicePreferencesRepository.DEFAULT_ASSISTANT_NAME) {
                                            IconButton(
                                                onClick = { nameDraft = "" },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("assistant_name_clear_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Clear,
                                                    contentDescription = stringResource(R.string.assistant_personality_clear_btn),
                                                )
                                            }
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Words,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (isNameDirty) {
                                                saveName(nameDraft)
                                            } else {
                                                focusManager.clearFocus()
                                            }
                                        },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("assistant_name_input"),
                                )

                                Button(
                                    onClick = { saveName(nameDraft) },
                                    enabled = isNameDirty,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("assistant_name_save_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.assistant_name_save_btn))
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = stringResource(R.string.assistant_name_presets_label),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        AssistantNamePresets.forEach { preset ->
                                            val selected = prefs.assistantName.equals(preset, ignoreCase = true)
                                            FilterChip(
                                                selected = selected,
                                                onClick = { saveName(preset) },
                                                label = { Text(preset) },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("assistant_name_preset_${preset.lowercase()}"),
                                            )
                                        }
                                    }
                                }

                                if (showWakeSync) {
                                    OutlinedButton(
                                        onClick = {
                                            onSetWakeWordPhrase(suggestedWakePhrase)
                                            showToast(
                                                context.getString(
                                                    R.string.assistant_name_wake_synced_toast,
                                                    suggestedWakePhrase,
                                                ),
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("assistant_name_sync_wake_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Hearing,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(
                                                R.string.assistant_name_sync_wake_btn,
                                                suggestedWakePhrase,
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Section 2: Voice & Language Options
                    item(key = "voice_options_section") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                SettingsSectionHeader(
                                    icon = Icons.Outlined.GraphicEq,
                                    title = stringResource(R.string.assistant_voice_section_title),
                                    subtitle = stringResource(R.string.assistant_voice_section_sub),
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = stringResource(R.string.assistant_voice_language_label),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        AppLanguage.entries.forEach { language ->
                                            FilterChip(
                                                selected = prefs.appLanguage == language,
                                                onClick = { onSetAppLanguage(language) },
                                                label = { Text(language.nativeLabel) },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("assistant_lang_chip_${language.name}"),
                                            )
                                        }
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = stringResource(R.string.assistant_voice_mode_label),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        FilterChip(
                                            selected = !prefs.isNewFemaleAssistant,
                                            onClick = { onSelectVoiceAssistantMode(VoiceAssistantMode.OLD_ASSISTANT) },
                                            label = {
                                                Text(
                                                    text = stringResource(R.string.assistant_voice_mode_classic),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .testTag("assistant_mode_classic_chip"),
                                        )
                                        FilterChip(
                                            selected = prefs.isNewFemaleAssistant,
                                            onClick = { onSelectVoiceAssistantMode(VoiceAssistantMode.NEW_FEMALE_ASSISTANT) },
                                            label = {
                                                Text(
                                                    text = stringResource(R.string.assistant_voice_mode_expressive),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .testTag("assistant_mode_expressive_chip"),
                                        )
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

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
                                    tagPrefix = "assistant_screen_",
                                )
                            }
                        }
                    }

                    // Section 3: Personality & Prompt
                    item(key = "personality_prompt_section") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                SettingsSectionHeader(
                                    icon = Icons.Outlined.AutoAwesome,
                                    title = stringResource(R.string.assistant_personality_title),
                                    subtitle = stringResource(R.string.assistant_personality_sub),
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = stringResource(R.string.assistant_personality_style_label),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        PersonaStyle.entries.forEach { style ->
                                            FilterChip(
                                                selected = prefs.personaStyle == style,
                                                onClick = { onSetPersonaStyle(style) },
                                                label = { Text(style.label) },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("assistant_persona_chip_${style.name}"),
                                            )
                                        }
                                    }
                                    Text(
                                        text = prefs.personaStyle.tagline,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = stringResource(R.string.assistant_personality_templates_label),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        PersonalityTemplates.forEach { template ->
                                            val templateText = stringResource(template.promptRes)
                                            val matchesDraft = promptDraft.trim() == templateText.trim()
                                            FilterChip(
                                                selected = matchesDraft,
                                                onClick = { promptDraft = templateText },
                                                label = { Text(stringResource(template.titleRes)) },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("assistant_prompt_tpl_${template.id}"),
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = promptDraft,
                                    onValueChange = { updated ->
                                        if (updated.length <= VoicePreferencesRepository.MAX_PERSONALITY_PROMPT_LENGTH) {
                                            promptDraft = updated
                                        }
                                    },
                                    label = { Text(stringResource(R.string.assistant_personality_label)) },
                                    placeholder = { Text(stringResource(R.string.assistant_personality_hint)) },
                                    minLines = 4,
                                    maxLines = 8,
                                    supportingText = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    if (hasCustomPrompt) {
                                                        R.string.assistant_personality_status_active
                                                    } else {
                                                        R.string.assistant_personality_status_default
                                                    },
                                                ),
                                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                            )
                                            Text(
                                                text = stringResource(
                                                    R.string.assistant_personality_char_count,
                                                    promptDraft.length,
                                                    VoicePreferencesRepository.MAX_PERSONALITY_PROMPT_LENGTH,
                                                ),
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("assistant_personality_input"),
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = { savePrompt("") },
                                        enabled = promptDraft.isNotBlank() || hasCustomPrompt,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("assistant_personality_clear_button"),
                                    ) {
                                        Text(stringResource(R.string.assistant_personality_clear_btn))
                                    }
                                    Button(
                                        onClick = { savePrompt(promptDraft) },
                                        enabled = isPromptDirty,
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("assistant_personality_save_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(stringResource(R.string.assistant_personality_save_btn))
                                    }
                                }
                            }
                        }
                    }

                    item(key = "bottom_spacer") {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(8.dp)
                    .size(20.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
