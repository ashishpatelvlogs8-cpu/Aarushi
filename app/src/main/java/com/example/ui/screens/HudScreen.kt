package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin
import com.example.R
import com.example.data.local.QuickShortcutEntity
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.HudColorTheme
import com.example.data.preferences.ReactorColorTheme
import com.example.data.preferences.VoiceAssistantMode
import com.example.ui.ArushiHudUiState
import com.example.ui.CorePhase
import com.example.ui.components.ArcReactorCore
import com.example.ui.components.CommandInputBar
import com.example.ui.components.CustomizeShortcutsBottomSheet
import com.example.ui.components.HudAudioVisualizerRing
import com.example.ui.components.HudVisualizerMath
import com.example.ui.components.HudWaveformRibbon
import com.example.ui.components.ImportantSecurityBanner
import com.example.ui.components.MessageCard
import com.example.ui.components.NewFeatureHighlightBanner
import com.example.ui.components.QuickCommandRow
import com.example.ui.components.RoutineExecutionBanner
import com.example.ui.components.StreamingReplyCard
import com.example.ui.components.TelemetryStrip
import com.example.ui.components.TranscriptDrawerHandleBar
import com.example.ui.components.TranscriptDrawerSheet
import com.example.ui.components.VoiceSettingsBottomSheet
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.reactorPaletteFor
import com.example.update.UpdateReleaseItem

@Composable
fun HudScreen(
    state: ArushiHudUiState,
    hasMicPermission: Boolean,
    showOpenSettings: Boolean,
    onRequestMicPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onCoreTapped: () -> Unit,
    onToggleHandsFree: () -> Unit,
    onToggleContinuousConversation: () -> Unit,
    onEndFollowUpConversation: () -> Unit,
    onToggleWakeWord: () -> Unit,
    onSubmitCommand: (String) -> Unit,
    onToggleFlashlight: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onToggleLanguage: () -> Unit,
    onSetAppLanguage: (AppLanguage) -> Unit = { onToggleLanguage() },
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
    onReplayVoice: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onDismissVoiceError: () -> Unit,
    onAddShortcut: (String, String, String) -> Unit,
    onUpdateShortcut: (QuickShortcutEntity) -> Unit,
    onDeleteShortcut: (Long) -> Unit,
    onMoveShortcut: (Long, Int) -> Unit,
    onResetShortcuts: () -> Unit,
    onSecurityBadgeTapped: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onOpenAssistantSettings: () -> Unit = {},
    onCancelRoutine: () -> Unit,
    onOpenRoutines: () -> Unit,
    onToggleMute: () -> Unit = {},
    onEndOrStartSession: () -> Unit = {},
    onMinimizeApp: () -> Unit = {},
    onUpdateNowClicked: (UpdateReleaseItem) -> Unit = {},
    onDismissUpdateBanner: (UpdateReleaseItem) -> Unit = {},
    onSelectVoiceAssistantMode: (VoiceAssistantMode) -> Unit = {},
    onDeleteMessage: (Long) -> Unit = {},
    onClearHistory: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    var showVoiceSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var showShortcutsSheet by rememberSaveable { mutableStateOf(false) }
    var showTranscriptDrawer by rememberSaveable { mutableStateOf(false) }
    var initialEditShortcutId by rememberSaveable { mutableStateOf<Long?>(null) }

    val hudAccents = LocalHudAccents.current
    val backgroundBrush = Brush.verticalGradient(colors = hudAccents.hudGradientColors)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .imePadding(),
    ) {
        if (hudAccents.isDarkHud) {
            CosmicStarfieldBackdrop(modifier = Modifier.fillMaxSize())
        }
        val isWideLayout = maxWidth >= 700.dp
        val hasConversationContent = state.messages.isNotEmpty() || !state.streamingReplyText.isNullOrBlank()

        if (isWideLayout) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                // Left pane: Voice Core & Telemetry
                Column(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    HudHeader(
                        assistantName = state.preferences.assistantName,
                        appLanguageBadge = state.preferences.appLanguage.shortBadge,
                        autoSpeak = state.preferences.effectiveAutoSpeak,
                        handsFreeMode = state.preferences.handsFreeMode,
                        onToggleLanguage = onToggleLanguage,
                        onToggleAutoSpeak = onToggleAutoSpeak,
                        onToggleHandsFree = onToggleHandsFree,
                        onOpenVoiceSettings = { showVoiceSettingsSheet = true },
                        onOpenSecuritySettings = onOpenSecuritySettings,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    TelemetryStrip(
                        telemetry = state.telemetry,
                        isGeminiLive = true,
                        isBiometricArmed = state.biometricProfile.isSecurityArmed,
                        isBiometricUnlocked = state.isBiometricSessionUnlocked,
                        unlockRemainingLabel = state.biometricUnlockRemainingLabel,
                        onSecurityChipTapped = onSecurityBadgeTapped,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    AssistantHudStage(
                        state = state,
                        hasMicPermission = hasMicPermission,
                        showOpenSettings = showOpenSettings,
                        onRequestMicPermission = onRequestMicPermission,
                        onOpenAppSettings = onOpenAppSettings,
                        onCoreTapped = onCoreTapped,
                        onToggleWakeWord = onToggleWakeWord,
                        onToggleContinuousConversation = onToggleContinuousConversation,
                        onEndFollowUpConversation = onEndFollowUpConversation,
                        onStopSpeaking = onStopSpeaking,
                        onDismissVoiceError = onDismissVoiceError,
                        onOpenRoutines = onOpenRoutines,
                        onToggleMute = onToggleMute,
                        onEndOrStartSession = onEndOrStartSession,
                        onMinimizeApp = onMinimizeApp,
                        onOpenTranscriptDrawer = { showTranscriptDrawer = true },
                        isWideLayout = true,
                        compactStage = false,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                }

                // Right pane: Feed & Input
                Column(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight(),
                ) {
                    state.updateSnapshot.activeSecurityBanner?.let { secBanner ->
                        ImportantSecurityBanner(
                            item = secBanner,
                            onUpdateNow = onUpdateNowClicked,
                            onDismiss = onDismissUpdateBanner,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    state.updateSnapshot.activeNewFeatureBanner?.let { featureBanner ->
                        NewFeatureHighlightBanner(
                            item = featureBanner,
                            language = state.preferences.appLanguage,
                            onDismiss = onDismissUpdateBanner,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    AnimatedVisibility(
                        visible = state.routineExecutionProgress != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        state.routineExecutionProgress?.let { progress ->
                            RoutineExecutionBanner(
                                progress = progress,
                                onCancel = onCancelRoutine,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                    }
                    TranscriptDrawerHandleBar(
                        messages = state.messages,
                        streamingReplyText = state.streamingReplyText,
                        onOpenDrawer = { showTranscriptDrawer = true },
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    ConversationFeed(
                        state = state,
                        onReplayVoice = onReplayVoice,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    QuickCommandRow(
                        shortcuts = state.shortcuts,
                        onCommandSelected = onSubmitCommand,
                        onFlashlightToggle = onToggleFlashlight,
                        isFlashlightOn = state.telemetry.isFlashlightOn,
                        onCustomizeClick = {
                            initialEditShortcutId = null
                            showShortcutsSheet = true
                        },
                        onEditShortcut = { shortcut ->
                            initialEditShortcutId = if (shortcut.isSystemAction) null else shortcut.id
                            showShortcutsSheet = true
                        },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CommandInputBar(
                        inputText = inputText,
                        onInputChange = { inputText = it },
                        onSend = {
                            val toSend = inputText.trim()
                            if (toSend.isNotEmpty()) {
                                inputText = ""
                                onSubmitCommand(toSend)
                            }
                        },
                        isProcessing = state.isProcessing,
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .align(Alignment.Center),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HudHeader(
                        assistantName = state.preferences.assistantName,
                        appLanguageBadge = state.preferences.appLanguage.shortBadge,
                        autoSpeak = state.preferences.effectiveAutoSpeak,
                        handsFreeMode = state.preferences.handsFreeMode,
                        onToggleLanguage = onToggleLanguage,
                        onToggleAutoSpeak = onToggleAutoSpeak,
                        onToggleHandsFree = onToggleHandsFree,
                        onOpenVoiceSettings = { showVoiceSettingsSheet = true },
                        onOpenSecuritySettings = onOpenSecuritySettings,
                    )
                    TelemetryStrip(
                        telemetry = state.telemetry,
                        isGeminiLive = true,
                        isBiometricArmed = state.biometricProfile.isSecurityArmed,
                        isBiometricUnlocked = state.isBiometricSessionUnlocked,
                        unlockRemainingLabel = state.biometricUnlockRemainingLabel,
                        onSecurityChipTapped = onSecurityBadgeTapped,
                    )
                    state.updateSnapshot.activeSecurityBanner?.let { secBanner ->
                        ImportantSecurityBanner(
                            item = secBanner,
                            onUpdateNow = onUpdateNowClicked,
                            onDismiss = onDismissUpdateBanner,
                        )
                    }
                    state.updateSnapshot.activeNewFeatureBanner?.let { featureBanner ->
                        NewFeatureHighlightBanner(
                            item = featureBanner,
                            language = state.preferences.appLanguage,
                            onDismiss = onDismissUpdateBanner,
                        )
                    }
                }

                if (hasConversationContent) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AssistantHudStage(
                            state = state,
                            hasMicPermission = hasMicPermission,
                            showOpenSettings = showOpenSettings,
                            onRequestMicPermission = onRequestMicPermission,
                            onOpenAppSettings = onOpenAppSettings,
                            onCoreTapped = onCoreTapped,
                            onToggleWakeWord = onToggleWakeWord,
                            onToggleContinuousConversation = onToggleContinuousConversation,
                            onEndFollowUpConversation = onEndFollowUpConversation,
                            onStopSpeaking = onStopSpeaking,
                            onDismissVoiceError = onDismissVoiceError,
                            onOpenRoutines = onOpenRoutines,
                            onToggleMute = onToggleMute,
                            onEndOrStartSession = onEndOrStartSession,
                            onMinimizeApp = onMinimizeApp,
                            onOpenTranscriptDrawer = { showTranscriptDrawer = true },
                            compactStage = true,
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    AnimatedVisibility(
                        visible = state.routineExecutionProgress != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        state.routineExecutionProgress?.let { progress ->
                            RoutineExecutionBanner(
                                progress = progress,
                                onCancel = onCancelRoutine,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                            )
                        }
                    }

                    TranscriptDrawerHandleBar(
                        messages = state.messages,
                        streamingReplyText = state.streamingReplyText,
                        onOpenDrawer = { showTranscriptDrawer = true },
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    )

                    ConversationFeed(
                        state = state,
                        onReplayVoice = onReplayVoice,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 16.dp),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AnimatedVisibility(
                                visible = state.routineExecutionProgress != null,
                                enter = fadeIn(),
                                exit = fadeOut(),
                            ) {
                                state.routineExecutionProgress?.let { progress ->
                                    RoutineExecutionBanner(
                                        progress = progress,
                                        onCancel = onCancelRoutine,
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    )
                                }
                            }
                            AssistantHudStage(
                                state = state,
                                hasMicPermission = hasMicPermission,
                                showOpenSettings = showOpenSettings,
                                onRequestMicPermission = onRequestMicPermission,
                                onOpenAppSettings = onOpenAppSettings,
                                onCoreTapped = onCoreTapped,
                                onToggleWakeWord = onToggleWakeWord,
                                onToggleContinuousConversation = onToggleContinuousConversation,
                                onEndFollowUpConversation = onEndFollowUpConversation,
                                onStopSpeaking = onStopSpeaking,
                                onDismissVoiceError = onDismissVoiceError,
                                onOpenRoutines = onOpenRoutines,
                                onToggleMute = onToggleMute,
                                onEndOrStartSession = onEndOrStartSession,
                                onMinimizeApp = onMinimizeApp,
                                onOpenTranscriptDrawer = { showTranscriptDrawer = true },
                                compactStage = false,
                            )
                        }
                    }

                    TranscriptDrawerHandleBar(
                        messages = state.messages,
                        streamingReplyText = state.streamingReplyText,
                        onOpenDrawer = { showTranscriptDrawer = true },
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp),
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                QuickCommandRow(
                    shortcuts = state.shortcuts,
                    onCommandSelected = onSubmitCommand,
                    onFlashlightToggle = onToggleFlashlight,
                    isFlashlightOn = state.telemetry.isFlashlightOn,
                    onCustomizeClick = {
                        initialEditShortcutId = null
                        showShortcutsSheet = true
                    },
                    onEditShortcut = { shortcut ->
                        initialEditShortcutId = if (shortcut.isSystemAction) null else shortcut.id
                        showShortcutsSheet = true
                    },
                )
                Spacer(modifier = Modifier.height(10.dp))
                CommandInputBar(
                    inputText = inputText,
                    onInputChange = { inputText = it },
                    onSend = {
                        val toSend = inputText.trim()
                        if (toSend.isNotEmpty()) {
                            inputText = ""
                            onSubmitCommand(toSend)
                        }
                    },
                    isProcessing = state.isProcessing,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                )
            }
        }
    }

    if (showVoiceSettingsSheet) {
        VoiceSettingsBottomSheet(
            state = state,
            onDismiss = { showVoiceSettingsSheet = false },
            onToggleAutoSpeak = onToggleAutoSpeak,
            onToggleContinuousConversation = onToggleContinuousConversation,
            onSetSpeechRate = onSetSpeechRate,
            onSetVoicePitch = onSetVoicePitch,
            onSetVoiceVolume = onSetVoiceVolume,
            onSetPreferFemaleVoice = onSetPreferFemaleVoice,
            onSetPreferredVoice = onSetPreferredVoice,
            onSetWakeWordPhrase = onSetWakeWordPhrase,
            onSetReactorTheme = onSetReactorTheme,
            onSetHudTheme = onSetHudTheme,
            onSetSyncReactorWithHudTheme = onSetSyncReactorWithHudTheme,
            onSetDarkHudTheme = onSetDarkHudTheme,
            onRefreshVoices = onRefreshVoices,
            onResetVoiceSettings = onResetVoiceSettings,
            onTestVoice = onTestVoice,
            onSelectVoiceAssistantMode = onSelectVoiceAssistantMode,
            onSetAppLanguage = onSetAppLanguage,
            onOpenAssistantSettings = onOpenAssistantSettings,
        )
    }

    if (showShortcutsSheet) {
        CustomizeShortcutsBottomSheet(
            shortcuts = state.shortcuts,
            appLanguage = state.preferences.appLanguage,
            initialEditShortcutId = initialEditShortcutId,
            onDismiss = {
                showShortcutsSheet = false
                initialEditShortcutId = null
            },
            onAddShortcut = onAddShortcut,
            onUpdateShortcut = onUpdateShortcut,
            onDeleteShortcut = onDeleteShortcut,
            onMoveShortcut = onMoveShortcut,
            onResetDefaults = onResetShortcuts,
        )
    }

    if (showTranscriptDrawer) {
        TranscriptDrawerSheet(
            state = state,
            onDismiss = { showTranscriptDrawer = false },
            onReplayVoice = onReplayVoice,
            onRerunCommand = onSubmitCommand,
            onDeleteMessage = onDeleteMessage,
            onClearHistory = onClearHistory,
        )
    }
}

@Composable
private fun HudHeader(
    assistantName: String,
    appLanguageBadge: String,
    autoSpeak: Boolean,
    handsFreeMode: Boolean,
    onToggleLanguage: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onToggleHandsFree: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = assistantName.uppercase(Locale.getDefault()),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.hud_subtitle),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = onToggleLanguage,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("toggle_language_button"),
            ) {
                Text(
                    text = appLanguageBadge,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                )
            }

            Surface(
                onClick = onToggleHandsFree,
                shape = RoundedCornerShape(14.dp),
                color = if (handsFreeMode) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (handsFreeMode) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("toggle_hands_free_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RecordVoiceOver,
                        contentDescription = stringResource(R.string.hands_free_toggle_desc),
                        tint = if (handsFreeMode) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.hands_free_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (handsFreeMode) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                IconButton(
                    onClick = onToggleAutoSpeak,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_auto_speak_button"),
                ) {
                    Icon(
                        imageVector = if (autoSpeak) Icons.Outlined.VolumeUp else Icons.Outlined.VolumeOff,
                        contentDescription = stringResource(R.string.toggle_voice_desc),
                        tint = if (autoSpeak) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                IconButton(
                    onClick = onOpenSecuritySettings,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("hud_open_security_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = stringResource(R.string.security_hud_open_desc),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                IconButton(
                    onClick = onOpenVoiceSettings,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("open_voice_settings_sheet_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = stringResource(R.string.voice_settings_desc),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun CosmicStarfieldBackdrop(
    modifier: Modifier = Modifier,
) {
    val stars = remember {
        listOf(
            Triple(0.08f, 0.09f, 1.4f),
            Triple(0.22f, 0.05f, 1.1f),
            Triple(0.39f, 0.12f, 1.5f),
            Triple(0.64f, 0.07f, 1.2f),
            Triple(0.84f, 0.11f, 1.6f),
            Triple(0.93f, 0.19f, 1.2f),
            Triple(0.14f, 0.24f, 1.1f),
            Triple(0.31f, 0.21f, 1.3f),
            Triple(0.75f, 0.23f, 1.2f),
            Triple(0.06f, 0.34f, 1.7f),
            Triple(0.18f, 0.39f, 1.2f),
            Triple(0.89f, 0.32f, 1.4f),
            Triple(0.95f, 0.44f, 1.3f),
            Triple(0.10f, 0.49f, 1.8f),
            Triple(0.26f, 0.56f, 1.2f),
            Triple(0.78f, 0.51f, 1.5f),
            Triple(0.90f, 0.58f, 1.7f),
            Triple(0.05f, 0.65f, 1.4f),
            Triple(0.16f, 0.67f, 1.6f),
            Triple(0.35f, 0.64f, 1.2f),
            Triple(0.69f, 0.68f, 1.3f),
            Triple(0.85f, 0.66f, 1.5f),
            Triple(0.11f, 0.77f, 1.2f),
            Triple(0.29f, 0.74f, 1.4f),
            Triple(0.54f, 0.79f, 1.2f),
            Triple(0.74f, 0.75f, 1.6f),
            Triple(0.92f, 0.81f, 1.3f),
            Triple(0.07f, 0.88f, 1.3f),
            Triple(0.42f, 0.91f, 1.1f),
            Triple(0.62f, 0.87f, 1.5f),
            Triple(0.81f, 0.92f, 1.2f),
        )
    }
    val infiniteTransition = rememberInfiniteTransition(label = "cosmicStars")
    val twinkle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "starTwinkle",
    )

    val hudAccents = LocalHudAccents.current
    Canvas(modifier = modifier) {
        stars.forEachIndexed { idx, (fx, fy, radiusDp) ->
            val phaseAlpha = 0.22f + 0.48f * ((sin(twinkle + idx * 0.9f) + 1f) * 0.5f)
            drawCircle(
                color = hudAccents.starfieldTint.copy(alpha = phaseAlpha),
                radius = radiusDp.dp.toPx(),
                center = Offset(size.width * fx, size.height * fy),
            )
        }
    }
}

@Composable
private fun AssistantHudStage(
    state: ArushiHudUiState,
    hasMicPermission: Boolean,
    showOpenSettings: Boolean,
    onRequestMicPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onCoreTapped: () -> Unit,
    onToggleWakeWord: () -> Unit,
    onToggleContinuousConversation: () -> Unit,
    onEndFollowUpConversation: () -> Unit,
    onStopSpeaking: () -> Unit,
    onDismissVoiceError: () -> Unit,
    onOpenRoutines: () -> Unit,
    onToggleMute: () -> Unit,
    onEndOrStartSession: () -> Unit,
    onMinimizeApp: () -> Unit,
    onOpenTranscriptDrawer: () -> Unit,
    isWideLayout: Boolean = false,
    compactStage: Boolean = false,
) {
    if (state.preferences.isNewFemaleAssistant) {
        FemaleVoiceStage(
            state = state,
            hasMicPermission = hasMicPermission,
            showOpenSettings = showOpenSettings,
            onRequestMicPermission = onRequestMicPermission,
            onOpenAppSettings = onOpenAppSettings,
            onCoreTapped = onCoreTapped,
            onToggleWakeWord = onToggleWakeWord,
            onToggleContinuousConversation = onToggleContinuousConversation,
            onEndFollowUpConversation = onEndFollowUpConversation,
            onStopSpeaking = onStopSpeaking,
            onDismissVoiceError = onDismissVoiceError,
            onOpenRoutines = onOpenRoutines,
            onToggleMute = onToggleMute,
            onEndOrStartSession = onEndOrStartSession,
            onMinimizeApp = onMinimizeApp,
            onOpenTranscriptDrawer = onOpenTranscriptDrawer,
            isWideLayout = isWideLayout,
            compactStage = compactStage,
        )
    } else {
        VoiceCoreStage(
            state = state,
            hasMicPermission = hasMicPermission,
            showOpenSettings = showOpenSettings,
            onRequestMicPermission = onRequestMicPermission,
            onOpenAppSettings = onOpenAppSettings,
            onCoreTapped = onCoreTapped,
            onToggleWakeWord = onToggleWakeWord,
            onToggleContinuousConversation = onToggleContinuousConversation,
            onEndFollowUpConversation = onEndFollowUpConversation,
            onStopSpeaking = onStopSpeaking,
            onDismissVoiceError = onDismissVoiceError,
            onOpenRoutines = onOpenRoutines,
            onToggleMute = onToggleMute,
            onEndOrStartSession = onEndOrStartSession,
            onMinimizeApp = onMinimizeApp,
            onOpenTranscriptDrawer = onOpenTranscriptDrawer,
            isWideLayout = isWideLayout,
            compactStage = compactStage,
        )
    }
}

@Composable
private fun FemaleVoiceStage(
    state: ArushiHudUiState,
    hasMicPermission: Boolean,
    showOpenSettings: Boolean,
    onRequestMicPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onCoreTapped: () -> Unit,
    onToggleWakeWord: () -> Unit,
    onToggleContinuousConversation: () -> Unit,
    onEndFollowUpConversation: () -> Unit,
    onStopSpeaking: () -> Unit,
    onDismissVoiceError: () -> Unit,
    onOpenRoutines: () -> Unit,
    onToggleMute: () -> Unit,
    onEndOrStartSession: () -> Unit,
    onMinimizeApp: () -> Unit,
    onOpenTranscriptDrawer: () -> Unit,
    isWideLayout: Boolean = false,
    compactStage: Boolean = false,
) {
    val hudAccents = LocalHudAccents.current
    val fadeBase = MaterialTheme.colorScheme.background
    val isSessionActive = state.corePhase != CorePhase.IDLE ||
        state.preferences.wakeWordEnabled ||
        state.wakeWordState.isServiceRunning ||
        state.preferences.handsFreeMode

    val statusHeadline = when {
        state.isMicMuted -> stringResource(R.string.female_status_muted)
        state.corePhase == CorePhase.THINKING -> stringResource(R.string.female_status_thinking)
        state.corePhase == CorePhase.SPEAKING -> stringResource(R.string.female_status_speaking)
        state.corePhase == CorePhase.LISTENING || state.preferences.wakeWordEnabled || state.wakeWordState.isHotwordListening ->
            stringResource(R.string.female_status_listening)
        else -> stringResource(R.string.female_status_ready)
    }

    val statusSubtitle = when {
        state.isMicMuted -> stringResource(R.string.female_subtitle_muted)
        state.preferences.wakeWordEnabled || state.corePhase != CorePhase.IDLE ->
            stringResource(R.string.female_subtitle_listening)
        else -> stringResource(R.string.female_subtitle_paused)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compactStage) 8.dp else 10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("female_voice_stage"),
    ) {
        if (compactStage) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f), CircleShape),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.arushi_female_avatar),
                            contentDescription = stringResource(R.string.voice_assistant_female_avatar_desc),
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = 1.42f
                                    scaleY = 1.42f
                                    transformOrigin = TransformOrigin(0.5f, 0.14f)
                                },
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = statusHeadline,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        FemaleWaveformBars(
                            phase = state.corePhase,
                            rmsDb = state.voiceState.rmsDb,
                            speakingEnergy = state.voiceState.speakingEnergy,
                            isMuted = state.isMicMuted,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(24.dp),
                        )
                    }
                    HudAudioVisualizerRing(
                        phase = state.corePhase,
                        rmsDb = state.voiceState.rmsDb,
                        speakingEnergy = state.voiceState.speakingEnergy,
                        reactorTheme = state.preferences.reactorTheme,
                        isMuted = state.isMicMuted,
                        ringSize = 84.dp,
                        isFemaleTheme = true,
                    ) {
                        FemaleGlowingMicButton(
                            phase = state.corePhase,
                            rmsDb = state.voiceState.rmsDb,
                            isMuted = state.isMicMuted,
                            hapticsEnabled = state.preferences.hapticFeedback,
                            buttonSize = 58.dp,
                            onTap = onCoreTapped,
                        )
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)),
            ) {
                Text(
                    text = stringResource(R.string.voice_assistant_female_badge),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                )
            }

            val stageHeight = if (isWideLayout) 248.dp else 266.dp
            val portraitWidth = if (isWideLayout) 252.dp else 268.dp
            val portraitHeight = if (isWideLayout) 216.dp else 232.dp

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(stageHeight),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    modifier = Modifier
                        .width(portraitWidth)
                        .height(portraitHeight)
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 54.dp, bottomEnd = 54.dp)),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.arushi_female_avatar),
                        contentDescription = stringResource(R.string.voice_assistant_female_avatar_desc),
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // Soft vignette fade blending portrait seamlessly into cosmic dark background
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    0.56f to Color.Transparent,
                                    0.82f to fadeBase.copy(alpha = 0.68f),
                                    1.0f to fadeBase,
                                ),
                            ),
                    )
                }

                HudAudioVisualizerRing(
                    phase = state.corePhase,
                    rmsDb = state.voiceState.rmsDb,
                    speakingEnergy = state.voiceState.speakingEnergy,
                    reactorTheme = state.preferences.reactorTheme,
                    isMuted = state.isMicMuted,
                    ringSize = 122.dp,
                    isFemaleTheme = true,
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    FemaleGlowingMicButton(
                        phase = state.corePhase,
                        rmsDb = state.voiceState.rmsDb,
                        isMuted = state.isMicMuted,
                        hapticsEnabled = state.preferences.hapticFeedback,
                        buttonSize = 82.dp,
                        onTap = onCoreTapped,
                    )
                }
            }

            Text(
                text = statusHeadline,
                fontWeight = FontWeight.Bold,
                fontSize = 23.sp,
                lineHeight = 29.sp,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )

            FemaleWaveformBars(
                phase = state.corePhase,
                rmsDb = state.voiceState.rmsDb,
                speakingEnergy = state.voiceState.speakingEnergy,
                isMuted = state.isMicMuted,
                modifier = Modifier
                    .width(220.dp)
                    .height(28.dp),
            )

            Text(
                text = statusSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        CosmicVoiceDock(
            isMuted = state.isMicMuted,
            isSessionActive = isSessionActive,
            onToggleMute = onToggleMute,
            onEndOrStartSession = onEndOrStartSession,
            onMinimizeApp = onMinimizeApp,
            compact = compactStage,
        )

        VoiceStageStatusAndControls(
            state = state,
            hasMicPermission = hasMicPermission,
            showOpenSettings = showOpenSettings,
            onRequestMicPermission = onRequestMicPermission,
            onOpenAppSettings = onOpenAppSettings,
            onToggleWakeWord = onToggleWakeWord,
            onToggleContinuousConversation = onToggleContinuousConversation,
            onEndFollowUpConversation = onEndFollowUpConversation,
            onStopSpeaking = onStopSpeaking,
            onDismissVoiceError = onDismissVoiceError,
            onOpenRoutines = onOpenRoutines,
            onOpenTranscriptDrawer = onOpenTranscriptDrawer,
        )
    }
}

@Composable
private fun FemaleGlowingMicButton(
    phase: CorePhase,
    rmsDb: Float,
    isMuted: Boolean,
    hapticsEnabled: Boolean,
    buttonSize: Dp,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val transition = rememberInfiniteTransition(label = "femaleMicGlow")
    val pulse by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "femaleMicPulse",
    )
    val smoothRms by animateFloatAsState(
        targetValue = rmsDb.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 110),
        label = "femaleMicRms",
    )

    val themePrimary = MaterialTheme.colorScheme.primary
    val themeSecondary = MaterialTheme.colorScheme.secondary
    val themeTertiary = MaterialTheme.colorScheme.tertiary
    val hudSurfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val hudSurface = MaterialTheme.colorScheme.surface
    val hudBg = MaterialTheme.colorScheme.background

    val ringColors = when {
        isMuted -> listOf(Color(0xFFF48D3B), Color(0xFF8C532B), Color(0xFFF48D3B))
        phase == CorePhase.SPEAKING -> listOf(themePrimary, themeSecondary, themeTertiary, themePrimary)
        phase == CorePhase.THINKING -> listOf(themeSecondary, themePrimary, themeTertiary, themeSecondary)
        else -> listOf(themePrimary.copy(alpha = 0.85f), themeSecondary, themePrimary, themePrimary.copy(alpha = 0.85f))
    }

    val activeScale = when (phase) {
        CorePhase.LISTENING, CorePhase.SPEAKING -> 1f + (smoothRms * 0.1f)
        CorePhase.THINKING -> pulse
        CorePhase.IDLE -> if (isMuted) 0.97f else pulse
    }

    val iconVector = when {
        isMuted -> Icons.Rounded.MicOff
        phase == CorePhase.SPEAKING -> Icons.Rounded.StopCircle
        else -> Icons.Rounded.Mic
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(buttonSize)
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = activeScale
                scaleY = activeScale
            }
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        hudSurfaceHigh,
                        hudSurface,
                        hudBg,
                    ),
                ),
            )
            .border(
                width = 3.dp,
                brush = Brush.sweepGradient(colors = ringColors),
                shape = CircleShape,
            )
            .testTag("female_assistant_mic_button")
            .clickable(role = Role.Button) {
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                onTap()
            },
    ) {
        Icon(
            imageVector = iconVector,
            contentDescription = stringResource(R.string.voice_assistant_female_mic_desc),
            tint = if (isMuted) Color(0xFFF48D3B) else themePrimary,
            modifier = Modifier.size(if (buttonSize >= 80.dp) 34.dp else 26.dp),
        )
    }
}

@Composable
private fun FemaleWaveformBars(
    phase: CorePhase,
    rmsDb: Float,
    speakingEnergy: Float = 0f,
    isMuted: Boolean,
    modifier: Modifier = Modifier,
) {
    val barPrimary = MaterialTheme.colorScheme.primary
    val barSecondary = MaterialTheme.colorScheme.secondary
    val transition = rememberInfiniteTransition(label = "femaleWave")
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (phase == CorePhase.SPEAKING) 950 else 1200,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "femaleWavePhase",
    )
    val smoothRms by animateFloatAsState(
        targetValue = rmsDb.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 100),
        label = "femaleWaveRms",
    )
    val smoothSpeaking by animateFloatAsState(
        targetValue = speakingEnergy.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 100),
        label = "femaleWaveSpeaking",
    )

    Canvas(modifier = modifier.testTag("female_audio_waveform")) {
        val barCount = 21
        val spacing = size.width / (barCount + 1)
        val barStroke = (spacing * 0.42f).coerceIn(2.dp.toPx(), 4.dp.toPx())
        val energy = HudVisualizerMath.computeVisualizerEnergy(
            phase = phase,
            rmsDb = smoothRms,
            speakingEnergy = smoothSpeaking,
            isMuted = isMuted,
        )

        for (i in 0 until barCount) {
            val fraction = HudVisualizerMath.linearBarAmplitude(
                index = i,
                totalBars = barCount,
                wavePhase = wavePhase,
                energy = if (isMuted) 0f else maxOf(energy, 0.16f),
            )
            val barHeight = size.height * fraction
            val x = spacing * (i + 1)
            val topY = (size.height - barHeight) / 2f
            val color = if (isMuted) {
                Color(0xFFF48D3B).copy(alpha = 0.55f)
            } else if (i % 2 == 0) {
                barPrimary
            } else {
                barSecondary
            }
            drawLine(
                color = color,
                start = Offset(x, topY),
                end = Offset(x, topY + barHeight),
                strokeWidth = barStroke,
                cap = StrokeCap.Round,
            )
        }

        if (HudVisualizerMath.isVisualizerActive(phase, isMuted)) {
            val midY = size.height / 2f
            val wavePath = Path()
            val samples = 40
            for (s in 0..samples) {
                val t = s.toFloat() / samples.toFloat()
                val x = size.width * t
                val taper = sin(t * PI.toFloat())
                val dy = sin(t * 4f * PI.toFloat() - wavePhase * 2f) *
                    (size.height * 0.40f * energy * taper)
                val y = midY + dy
                if (s == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
            }
            drawPath(
                path = wavePath,
                color = Color(0xFF8BE9FF).copy(alpha = 0.85f),
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceCoreStage(
    state: ArushiHudUiState,
    hasMicPermission: Boolean,
    showOpenSettings: Boolean,
    onRequestMicPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onCoreTapped: () -> Unit,
    onToggleWakeWord: () -> Unit,
    onToggleContinuousConversation: () -> Unit,
    onEndFollowUpConversation: () -> Unit,
    onStopSpeaking: () -> Unit,
    onDismissVoiceError: () -> Unit,
    onOpenRoutines: () -> Unit,
    onToggleMute: () -> Unit,
    onEndOrStartSession: () -> Unit,
    onMinimizeApp: () -> Unit,
    onOpenTranscriptDrawer: () -> Unit,
    isWideLayout: Boolean = false,
    compactStage: Boolean = false,
) {
    val hudAccents = LocalHudAccents.current
    val isSessionActive = state.corePhase != CorePhase.IDLE ||
        state.preferences.wakeWordEnabled ||
        state.wakeWordState.isServiceRunning ||
        state.preferences.handsFreeMode

    val eyeHeadline = when {
        state.isMicMuted -> stringResource(R.string.eye_status_muted)
        state.corePhase == CorePhase.THINKING -> stringResource(R.string.eye_status_thinking)
        state.corePhase == CorePhase.SPEAKING -> stringResource(R.string.eye_status_speaking)
        state.corePhase == CorePhase.LISTENING || state.preferences.wakeWordEnabled || state.wakeWordState.isHotwordListening ->
            stringResource(R.string.eye_status_listening)
        else -> stringResource(R.string.eye_status_paused)
    }

    val eyeSubtitle = when {
        state.isMicMuted -> stringResource(R.string.eye_subtitle_muted)
        state.preferences.wakeWordEnabled || state.corePhase != CorePhase.IDLE ->
            stringResource(R.string.eye_subtitle_background)
        else -> stringResource(R.string.eye_subtitle_resume)
    }

    val orbSize = when {
        isWideLayout -> 212.dp
        compactStage -> 158.dp
        else -> 214.dp
    }
    val ringSize = orbSize + if (compactStage) 42.dp else 56.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compactStage) 8.dp else 12.dp),
    ) {
        HudAudioVisualizerRing(
            phase = state.corePhase,
            rmsDb = state.voiceState.rmsDb,
            speakingEnergy = state.voiceState.speakingEnergy,
            reactorTheme = state.preferences.reactorTheme,
            isMuted = state.isMicMuted,
            ringSize = ringSize,
            isFemaleTheme = false,
        ) {
            ArcReactorCore(
                phase = state.corePhase,
                rmsDb = state.voiceState.rmsDb,
                hapticsEnabled = state.preferences.hapticFeedback,
                onTap = onCoreTapped,
                reactorTheme = state.preferences.reactorTheme,
                coreSize = orbSize,
                isMuted = state.isMicMuted,
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Text(
                text = eyeHeadline,
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.Medium,
                fontSize = if (compactStage) 24.sp else 30.sp,
                lineHeight = if (compactStage) 30.sp else 36.sp,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Text(
                text = eyeSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        AnimatedVisibility(
            visible = HudVisualizerMath.isVisualizerActive(state.corePhase, state.isMicMuted),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            HudWaveformRibbon(
                phase = state.corePhase,
                rmsDb = state.voiceState.rmsDb,
                speakingEnergy = state.voiceState.speakingEnergy,
                reactorTheme = state.preferences.reactorTheme,
                isMuted = state.isMicMuted,
                compact = compactStage,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }

        CosmicVoiceDock(
            isMuted = state.isMicMuted,
            isSessionActive = isSessionActive,
            onToggleMute = onToggleMute,
            onEndOrStartSession = onEndOrStartSession,
            onMinimizeApp = onMinimizeApp,
            compact = compactStage,
        )

        VoiceStageStatusAndControls(
            state = state,
            hasMicPermission = hasMicPermission,
            showOpenSettings = showOpenSettings,
            onRequestMicPermission = onRequestMicPermission,
            onOpenAppSettings = onOpenAppSettings,
            onToggleWakeWord = onToggleWakeWord,
            onToggleContinuousConversation = onToggleContinuousConversation,
            onEndFollowUpConversation = onEndFollowUpConversation,
            onStopSpeaking = onStopSpeaking,
            onDismissVoiceError = onDismissVoiceError,
            onOpenRoutines = onOpenRoutines,
            onOpenTranscriptDrawer = onOpenTranscriptDrawer,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceStageStatusAndControls(
    state: ArushiHudUiState,
    hasMicPermission: Boolean,
    showOpenSettings: Boolean,
    onRequestMicPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onToggleWakeWord: () -> Unit,
    onToggleContinuousConversation: () -> Unit,
    onEndFollowUpConversation: () -> Unit,
    onStopSpeaking: () -> Unit,
    onDismissVoiceError: () -> Unit,
    onOpenRoutines: () -> Unit,
    onOpenTranscriptDrawer: () -> Unit,
) {
    val hudAccents = LocalHudAccents.current
    val reactorPalette = reactorPaletteFor(state.preferences.reactorTheme, hudAccents.isDarkHud)
    val wakeActive = state.preferences.wakeWordEnabled
    val isOfflineWake = state.wakeWordState.isUsingOfflineRecognizer || state.telemetry.isOffline
    val wakeColor = if (wakeActive) hudAccents.onlineEmerald else MaterialTheme.colorScheme.onSurfaceVariant
    val continuousActive = state.preferences.effectiveContinuousConversation
    val continuousColor = if (continuousActive) {
        reactorPalette.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            onClick = onToggleWakeWord,
            shape = RoundedCornerShape(999.dp),
            color = if (wakeActive) wakeColor.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, if (wakeActive) wakeColor.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("wake_word_status_pill"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Hearing,
                    contentDescription = null,
                    tint = wakeColor,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = if (wakeActive) {
                        stringResource(R.string.wake_word_badge_listening, state.preferences.wakeWordPhrase.uppercase())
                    } else {
                        stringResource(R.string.wake_word_badge_off, state.preferences.wakeWordPhrase.uppercase())
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = wakeColor,
                )
                if (wakeActive && isOfflineWake) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                    ) {
                        Text(
                            text = stringResource(R.string.wake_offline_badge_tag),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("wake_word_offline_badge"),
                        )
                    }
                }
            }
        }

        Surface(
            onClick = onToggleContinuousConversation,
            shape = RoundedCornerShape(999.dp),
            color = if (continuousActive) {
                continuousColor.copy(alpha = 0.14f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            border = BorderStroke(
                width = 1.dp,
                color = if (continuousActive) {
                    continuousColor.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.outline
                },
            ),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("toggle_continuous_conversation_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Forum,
                    contentDescription = stringResource(R.string.continuous_conv_toggle_desc),
                    tint = continuousColor,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = stringResource(
                        if (continuousActive) R.string.continuous_conv_chip_on else R.string.continuous_conv_chip_off
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = continuousColor,
                )
            }
        }

        val enabledRoutinesCount = state.routines.count { it.isEnabled }
        Surface(
            onClick = onOpenRoutines,
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("hud_open_routines_pill"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlaylistPlay,
                    contentDescription = stringResource(R.string.routines_hud_pill_desc),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.routines_hud_pill, enabledRoutinesCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Surface(
            onClick = onOpenTranscriptDrawer,
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("hud_open_transcript_pill"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                    contentDescription = stringResource(R.string.transcript_drawer_desc),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = if (state.messages.isNotEmpty()) {
                        stringResource(R.string.transcript_drawer_pill, state.messages.size)
                    } else {
                        stringResource(R.string.transcript_drawer_open_empty)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }

    AnimatedVisibility(
        visible = state.voiceState.isFollowUpWindowActive || state.voiceState.isFollowUpPending,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = reactorPalette.primary.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, reactorPalette.primary.copy(alpha = 0.6f)),
            modifier = Modifier.testTag("followup_active_status_pill"),
        ) {
            Row(
                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(
                        if (state.voiceState.isFollowUpWindowActive) {
                            R.string.followup_active_pill
                        } else {
                            R.string.followup_armed_pill
                        }
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = reactorPalette.primary,
                )
                Surface(
                    onClick = onEndFollowUpConversation,
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, reactorPalette.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("end_followup_button"),
                ) {
                    Text(
                        text = stringResource(R.string.followup_end_btn),
                        style = MaterialTheme.typography.labelSmall,
                        color = reactorPalette.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }

    AnimatedVisibility(
        visible = state.corePhase == CorePhase.SPEAKING,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        OutlinedButton(
            onClick = onStopSpeaking,
            border = BorderStroke(1.dp, reactorPalette.speaking.copy(alpha = 0.6f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("stop_speaking_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.StopCircle,
                contentDescription = stringResource(R.string.stop_speaking_desc),
                tint = reactorPalette.speaking,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = stringResource(R.string.stop_voice_btn),
                style = MaterialTheme.typography.labelLarge,
                color = reactorPalette.speaking,
            )
        }
    }

    AnimatedVisibility(
        visible = state.corePhase == CorePhase.LISTENING || state.voiceState.partialTranscript.isNotBlank(),
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, reactorPalette.primary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LinearProgressIndicator(
                    progress = { state.voiceState.rmsDb.coerceIn(0.08f, 1f) },
                    color = reactorPalette.primary,
                    trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                )
                Text(
                    text = when {
                        state.voiceState.partialTranscript.isNotBlank() ->
                            "\"${state.voiceState.partialTranscript}\""
                        state.voiceState.isFollowUpWindowActive ->
                            stringResource(R.string.followup_listening_prompt)
                        else ->
                            stringResource(R.string.listening_prompt)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (!hasMicPermission) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.MicOff,
                    contentDescription = null,
                    tint = hudAccents.processingAmber,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.mic_permission_needed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (showOpenSettings) {
                    OutlinedButton(
                        onClick = onOpenAppSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("open_mic_settings_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.mic_open_settings),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                Button(
                    onClick = onRequestMicPermission,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("grant_mic_button"),
                ) {
                    Text(
                        text = stringResource(R.string.mic_permission_grant),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    } else if (!state.voiceState.recognitionAvailable) {
        Text(
            text = stringResource(R.string.speech_unavailable_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }

    val activeError = state.aiErrorMessage ?: state.voiceState.voiceError
    if (!activeError.isNullOrBlank()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = hudAccents.alertContainer,
            border = BorderStroke(1.dp, hudAccents.alertCoral.copy(alpha = 0.5f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = activeError,
                    style = MaterialTheme.typography.bodySmall,
                    color = hudAccents.alertCoral,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismissVoiceError,
                    modifier = Modifier
                        .size(32.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("dismiss_voice_error_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        tint = hudAccents.alertCoral,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationFeed(
    state: ArushiHudUiState,
    onReplayVoice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val streamingText = state.streamingReplyText
    if (state.messages.isEmpty() && streamingText.isNullOrBlank()) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.hud_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.hud_empty_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            reverseLayout = true,
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!streamingText.isNullOrBlank()) {
                item(key = "streaming_reply") {
                    StreamingReplyCard(
                        text = streamingText,
                        assistantName = state.preferences.assistantName,
                    )
                }
            }
            items(state.messages.take(16), key = { it.id }) { msg ->
                val isSpeakingThis = state.voiceState.isSpeaking &&
                    state.voiceState.activeSpeakingText == msg.text
                MessageCard(
                    message = msg,
                    onReplayVoice = onReplayVoice,
                    isCurrentlySpeaking = isSpeakingThis,
                    assistantName = state.preferences.assistantName,
                )
            }
        }
    }
}

@Composable
private fun CosmicVoiceDock(
    isMuted: Boolean,
    isSessionActive: Boolean,
    onToggleMute: () -> Unit,
    onEndOrStartSession: () -> Unit,
    onMinimizeApp: () -> Unit,
    compact: Boolean,
) {
    val hudAccents = LocalHudAccents.current
    val sideButtonColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val sideContentColor = MaterialTheme.colorScheme.onSurface
    val mutedAccentColor = Color(0xFFF48D3B)
    val endCoralColor = hudAccents.alertCoral
    val startTealColor = MaterialTheme.colorScheme.primary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    val sideSize = if (compact) 48.dp else 56.dp
    val centerSize = if (compact) 56.dp else 64.dp

    Row(
        horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 2.dp),
    ) {
        DockCircleButton(
            icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
            label = stringResource(if (isMuted) R.string.dock_unmute else R.string.dock_mute),
            containerColor = if (isMuted) mutedAccentColor.copy(alpha = 0.22f) else sideButtonColor,
            contentColor = if (isMuted) mutedAccentColor else sideContentColor,
            labelColor = if (isMuted) mutedAccentColor else labelColor,
            buttonSize = sideSize,
            testTag = "dock_mute_button",
            onClick = onToggleMute,
        )

        DockCircleButton(
            icon = if (isSessionActive) Icons.Rounded.CallEnd else Icons.Rounded.Mic,
            label = stringResource(if (isSessionActive) R.string.dock_end else R.string.dock_start),
            containerColor = if (isSessionActive) endCoralColor else startTealColor,
            contentColor = Color.White,
            labelColor = labelColor,
            buttonSize = centerSize,
            testTag = "dock_end_button",
            onClick = onEndOrStartSession,
        )

        DockCircleButton(
            icon = Icons.Rounded.KeyboardArrowDown,
            label = stringResource(R.string.dock_minimize),
            containerColor = sideButtonColor,
            contentColor = sideContentColor,
            labelColor = labelColor,
            buttonSize = sideSize,
            testTag = "dock_minimize_button",
            onClick = onMinimizeApp,
        )
    }
}

@Composable
private fun DockCircleButton(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    labelColor: Color,
    buttonSize: Dp,
    testTag: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(buttonSize)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(containerColor)
                .testTag(testTag)
                .clickable(role = Role.Button, onClick = onClick),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(if (buttonSize >= 60.dp) 26.dp else 22.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = labelColor,
            maxLines = 1,
        )
    }
}

