package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.example.device.AndroidAppLauncher
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.example.R
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.HudColorTheme
import com.example.data.preferences.PersonaStyle
import com.example.data.preferences.ReactorColorTheme
import com.example.data.preferences.VoiceAssistantMode
import com.example.security.BiometricSensitivity
import com.example.security.SecurityTimeoutOption
import com.example.ui.ArushiHudUiState
import com.example.ui.CorePhase
import com.example.ui.components.ArcReactorCore
import com.example.ui.components.CustomWakePhraseDialog
import com.example.ui.components.HudThemeMenuSheet
import com.example.ui.components.HudThemeQuickPicker
import com.example.ui.components.ReactorThemePicker
import com.example.ui.components.VoiceBiometricSettingsCard
import com.example.ui.components.VoiceSynthesisControls
import com.example.ui.components.WakeWordPhraseControls
import com.example.ui.theme.LocalHudAccents
import com.example.voice.CallAnnouncementTiming
import com.example.voice.OfflineSpeechModelStatus
import com.example.voice.VoiceSynthesisConfig
import com.example.voice.WakeWordOfflineMode
import com.example.voice.WakeWordRecognizerMode
import com.example.widget.ArushiAppWidget
import com.example.widget.ArushiAppWidgetReceiver
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemsScreen(
    state: ArushiHudUiState,
    hasContactsPermission: Boolean,
    hasPhoneStatePermission: Boolean = false,
    hasCallScreeningRole: Boolean = false,
    onRequestContactsPermission: () -> Unit,
    onRequestPhonePermissions: () -> Unit = onRequestContactsPermission,
    onRequestCallScreeningRole: () -> Unit = {},
    onRefreshTelemetry: () -> Unit,
    onToggleFlashlight: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onSetIncomingCallAnnouncement: (Boolean) -> Unit = {},
    onSetCallAnnouncementTiming: (CallAnnouncementTiming) -> Unit = {},
    onSetAppLaunchAnnouncement: (Boolean) -> Unit = {},
    onSetBeepSoundEnabled: (Boolean) -> Unit = {},
    onSetShayariModeEnabled: (Boolean) -> Unit = {},
    onSetStoryModeEnabled: (Boolean) -> Unit = {},
    onSetJokeModeEnabled: (Boolean) -> Unit = {},
    onSetPreferFemaleVoice: (Boolean) -> Unit = {},
    onSetVoiceVolume: (Float) -> Unit = {},
    onSetAppLanguage: (AppLanguage) -> Unit,
    onSetHandsFreeMode: (Boolean) -> Unit,
    onSetContinuousConversationMode: (Boolean) -> Unit,
    onSetWakeWordEnabled: (Boolean) -> Unit,
    onSetWakeWordPhrase: (String) -> Unit,
    onSetWakeWordOfflineMode: (WakeWordOfflineMode) -> Unit,
    onRefreshOfflineWakeSupport: () -> Unit,
    onDownloadOfflineWakeModel: () -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onSetVoicePitch: (Float) -> Unit,
    onSetPreferredVoice: (String?) -> Unit,
    onRefreshVoices: () -> Unit,
    onResetVoiceSettings: () -> Unit,
    onSetPersonaStyle: (PersonaStyle) -> Unit,
    onSetReactorTheme: (ReactorColorTheme) -> Unit,
    onSetHudTheme: (HudColorTheme) -> Unit = {},
    onSetSyncReactorWithHudTheme: (Boolean) -> Unit = {},
    onSetHapticFeedback: (Boolean) -> Unit,
    onSetDarkHudTheme: (Boolean) -> Unit,
    onTestVoice: (String) -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onToggleOwnerOnlyMode: (Boolean) -> Unit,
    onEnableDeviceAdmin: () -> Unit,
    onOpenPinSetup: () -> Unit,
    onRemovePin: () -> Unit,
    onOpenBiometricEnrollment: () -> Unit,
    onTestBiometricVerify: () -> Unit,
    onLockBiometricSession: () -> Unit,
    onDeleteVoiceprint: () -> Unit,
    onSelectBiometricSensitivity: (BiometricSensitivity) -> Unit,
    onSelectBiometricTimeout: (SecurityTimeoutOption) -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onOpenAssistantSettings: () -> Unit = {},
    onOpenAccountProfile: () -> Unit = {},
    onOpenVoiceRooms: () -> Unit = {},
    onOpenPrivacyPolicy: () -> Unit,
    onOpenHelpSupport: () -> Unit,
    onRunExampleCommand: (String) -> Unit,
    onSelectVoiceAssistantMode: (VoiceAssistantMode) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val hudAccents = LocalHudAccents.current
    val testPhrase = stringResource(
        R.string.assistant_settings_test_phrase_fmt,
        state.preferences.assistantName,
    )
    var previewPulsing by remember { mutableStateOf(false) }
    var showHudThemeMenu by rememberSaveable { mutableStateOf(false) }
    val appContext = LocalContext.current.applicationContext
    val coroutineScope = rememberCoroutineScope()
    var widgetPinStatus by remember { mutableStateOf<String?>(null) }
    val pinRequestedMsg = stringResource(R.string.widget_pin_requested)
    val pinUnsupportedMsg = stringResource(R.string.widget_pin_unsupported)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.nav_systems),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            // Arushi Identity & AI Mode Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.arushi_official_icon),
                                contentDescription = "Arushi Official App Icon",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = state.preferences.assistantName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = state.preferences.personaStyle.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${state.telemetry.deviceName} · ${state.telemetry.androidVersion}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Button(
                            onClick = onOpenAssistantSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("systems_open_assistant_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.assistant_settings_open_btn),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = stringResource(R.string.gemini_card_title),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = stringResource(R.string.gemini_card_body),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Dual Voice Assistant Selection Card (Option 1 vs Option 2)
            item {
                VoiceAssistantSelectionCard(
                    selectedMode = state.preferences.voiceAssistantMode,
                    reactorTheme = state.preferences.reactorTheme,
                    onSelectMode = onSelectVoiceAssistantMode,
                )
            }

            // Language Selector Card (Hindi / English)
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Translate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.language_section_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = stringResource(R.string.language_section_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AppLanguage.entries.forEach { language ->
                                FilterChip(
                                    selected = state.preferences.appLanguage == language,
                                    onClick = { onSetAppLanguage(language) },
                                    label = { Text(language.nativeLabel) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("language_chip_${language.name}"),
                                )
                            }
                        }
                    }
                }
            }

            // Voice & Background Service Settings Card (All Requested Controls)
            item {
                BackgroundServiceSettingsCard(
                    state = state,
                    hasContactsPermission = hasContactsPermission,
                    hasPhoneStatePermission = hasPhoneStatePermission,
                    hasCallScreeningRole = hasCallScreeningRole,
                    onSetWakeWordEnabled = onSetWakeWordEnabled,
                    onSetWakeWordPhrase = onSetWakeWordPhrase,
                    onSetContinuousConversationMode = onSetContinuousConversationMode,
                    onToggleAutoSpeak = onToggleAutoSpeak,
                    onSetBeepSoundEnabled = onSetBeepSoundEnabled,
                    onSetShayariModeEnabled = onSetShayariModeEnabled,
                    onSetStoryModeEnabled = onSetStoryModeEnabled,
                    onSetJokeModeEnabled = onSetJokeModeEnabled,
                    onSetIncomingCallAnnouncement = onSetIncomingCallAnnouncement,
                    onSetCallAnnouncementTiming = onSetCallAnnouncementTiming,
                    onSetAppLaunchAnnouncement = onSetAppLaunchAnnouncement,
                    onSetAppLanguage = onSetAppLanguage,
                    onSetPreferFemaleVoice = onSetPreferFemaleVoice,
                    onSetVoiceVolume = onSetVoiceVolume,
                    onSetSpeechRate = onSetSpeechRate,
                    onSetVoicePitch = onSetVoicePitch,
                    onTestVoice = { onTestVoice(testPhrase) },
                    onRequestPhonePermissions = onRequestPhonePermissions,
                    onRequestCallScreeningRole = onRequestCallScreeningRole,
                )
            }

            // Voice Biometric Security Card
            item {
                VoiceBiometricSettingsCard(
                    profile = state.biometricProfile,
                    isSessionUnlocked = state.isBiometricSessionUnlocked,
                    remainingUnlockLabel = state.biometricUnlockRemainingLabel,
                    isDeviceAdminActive = state.isDeviceAdminActive,
                    onToggleLockEnabled = onToggleBiometricLock,
                    onToggleOwnerOnlyMode = onToggleOwnerOnlyMode,
                    onEnableDeviceAdmin = onEnableDeviceAdmin,
                    onOpenPinSetup = onOpenPinSetup,
                    onRemovePin = onRemovePin,
                    onOpenEnrollment = onOpenBiometricEnrollment,
                    onTestVerify = onTestBiometricVerify,
                    onLockNow = onLockBiometricSession,
                    onDeleteVoiceprint = onDeleteVoiceprint,
                    onSelectSensitivity = onSelectBiometricSensitivity,
                    onSelectTimeout = onSelectBiometricTimeout,
                    onOpenSecuritySettings = onOpenSecuritySettings,
                )
            }

            // Sci-Fi HUD & Arc Reactor Theme Customization Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        HudThemeQuickPicker(
                            selectedTheme = state.preferences.hudTheme,
                            isDarkHud = state.preferences.darkHudTheme,
                            onSelectTheme = onSetHudTheme,
                            onOpenThemeMenu = { showHudThemeMenu = true },
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                ArcReactorCore(
                                    phase = if (previewPulsing) CorePhase.SPEAKING else CorePhase.IDLE,
                                    rmsDb = if (previewPulsing) 0.72f else 0.1f,
                                    hapticsEnabled = state.preferences.hapticFeedback,
                                    onTap = { previewPulsing = !previewPulsing },
                                    reactorTheme = state.preferences.reactorTheme,
                                    coreSize = 104.dp,
                                    testTag = "reactor_theme_preview_core",
                                )
                                Text(
                                    text = stringResource(R.string.reactor_theme_preview_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(state.preferences.reactorTheme.labelRes),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.reactor_theme_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        ReactorThemePicker(
                            selectedTheme = state.preferences.reactorTheme,
                            onSelectTheme = onSetReactorTheme,
                        )
                    }
                }
            }

            // Live Device Telemetry
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.systems_telemetry_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            IconButton(
                                onClick = onRefreshTelemetry,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("refresh_telemetry_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Refresh telemetry",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        TelemetryRow(
                            icon = Icons.Outlined.BatteryChargingFull,
                            label = "Power Level",
                            value = "${state.telemetry.batteryPercent}% (${if (state.telemetry.isCharging) "Charging" else "Battery"})",
                        )
                        TelemetryRow(
                            icon = Icons.Outlined.Wifi,
                            label = "Connectivity",
                            value = state.telemetry.networkLabel,
                        )
                        TelemetryRow(
                            icon = Icons.Outlined.Mic,
                            label = "Speech Recognizer",
                            value = when {
                                state.voiceState.onDeviceRecognitionAvailable -> "On-Device + Service"
                                state.voiceState.recognitionAvailable -> "Service Ready"
                                else -> "Unavailable"
                            },
                        )
                        val activeVoiceOption = state.voiceState.availableVoices.firstOrNull {
                            it.name == (state.preferences.preferredVoiceName ?: state.voiceState.activeVoiceName)
                        }
                        TelemetryRow(
                            icon = Icons.Outlined.GraphicEq,
                            label = "Voice Synthesis (TTS)",
                            value = when {
                                !state.voiceState.ttsReady -> "Initializing"
                                activeVoiceOption != null -> "Online · ${activeVoiceOption.localeTag}"
                                else -> "Online"
                            },
                        )
                        TelemetryRow(
                            icon = Icons.Outlined.Contacts,
                            label = stringResource(R.string.contacts_perm_title),
                            value = stringResource(
                                if (hasContactsPermission) R.string.contacts_perm_granted else R.string.contacts_perm_missing,
                            ),
                        )
                        TelemetryRow(
                            icon = Icons.Outlined.PhoneInTalk,
                            label = stringResource(R.string.phone_perm_title),
                            value = stringResource(
                                if (hasPhoneStatePermission) R.string.phone_perm_granted else R.string.phone_perm_missing,
                            ),
                        )

                        if (!hasContactsPermission || !hasPhoneStatePermission) {
                            OutlinedButton(
                                onClick = {
                                    if (!hasPhoneStatePermission) {
                                        onRequestPhonePermissions()
                                    } else {
                                        onRequestContactsPermission()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("request_contacts_call_permission_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Contacts,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    stringResource(
                                        if (!hasPhoneStatePermission) {
                                            R.string.phone_perm_grant_btn
                                        } else {
                                            R.string.contacts_perm_grant_btn
                                        }
                                    )
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onToggleFlashlight,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("systems_flashlight_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FlashlightOn,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = if (state.telemetry.isFlashlightOn) {
                                    "Turn Off Flashlight"
                                } else {
                                    "Toggle Flashlight"
                                }
                            )
                        }
                    }
                }
            }

            // Voice & Persona Settings
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.systems_voice_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        SettingToggleRow(
                            title = stringResource(R.string.auto_speak_label),
                            subtitle = stringResource(R.string.auto_speak_sub),
                            checked = state.preferences.autoSpeak,
                            onCheckedChange = { onToggleAutoSpeak() },
                            testTag = "switch_auto_speak",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        SettingToggleRow(
                            title = stringResource(R.string.hands_free_setting_title),
                            subtitle = stringResource(R.string.hands_free_setting_sub),
                            checked = state.preferences.handsFreeMode,
                            onCheckedChange = onSetHandsFreeMode,
                            testTag = "switch_hands_free",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        SettingToggleRow(
                            title = stringResource(R.string.continuous_conv_setting_title),
                            subtitle = stringResource(R.string.continuous_conv_setting_sub),
                            checked = state.preferences.continuousConversationMode,
                            onCheckedChange = onSetContinuousConversationMode,
                            testTag = "switch_continuous_conversation",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        SettingToggleRow(
                            title = stringResource(R.string.wake_word_setting_title),
                            subtitle = stringResource(R.string.wake_word_setting_sub),
                            checked = state.preferences.wakeWordEnabled,
                            onCheckedChange = onSetWakeWordEnabled,
                            testTag = "switch_wake_word",
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (state.preferences.wakeWordEnabled) {
                                    val wakeStatusText = when {
                                        !state.wakeWordState.serviceError.isNullOrBlank() ->
                                            state.wakeWordState.serviceError
                                        state.wakeWordState.isPausedForAppCapture ->
                                            "Service active · Paused while Arushi responds"
                                        state.wakeWordState.isHotwordListening ->
                                            "Service active · Listening for \"${state.preferences.wakeWordPhrase}\""
                                        state.wakeWordState.isServiceRunning ->
                                            "Service armed · Standby"
                                        else -> "Starting background microphone service…"
                                    }
                                    Text(
                                        text = wakeStatusText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = stringResource(R.string.bg_keepalive_badge),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = hudAccents.onlineEmerald,
                                    )
                                    val isBatteryUnrestricted = remember(state.wakeWordState.isServiceRunning) {
                                        AndroidAppLauncher.isIgnoringBatteryOptimizations(appContext)
                                    }
                                    Text(
                                        text = stringResource(
                                            if (isBatteryUnrestricted) {
                                                R.string.bg_battery_status_unrestricted
                                            } else {
                                                R.string.bg_battery_status_restricted
                                            },
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isBatteryUnrestricted) {
                                            hudAccents.onlineEmerald
                                        } else {
                                            hudAccents.processingAmber
                                        },
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            val settingsIntent = AndroidAppLauncher.buildBatteryOptimizationSettingsIntent(appContext)
                                            runCatching { appContext.startActivity(settingsIntent) }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("open_battery_settings_button"),
                                    ) {
                                        Text(stringResource(R.string.bg_battery_btn))
                                    }
                                    if (AndroidAppLauncher.isVivoFamilyDevice()) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.bg_vivo_tip_title),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                Text(
                                                    text = stringResource(R.string.bg_vivo_tip_body),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                OutlinedButton(
                                                    onClick = {
                                                        AndroidAppLauncher.openOemBackgroundSettings(appContext)
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("open_vivo_background_settings_button"),
                                                ) {
                                                    Text(stringResource(R.string.bg_vivo_settings_btn))
                                                }
                                            }
                                        }
                                    }
                                }

                                val engineLabel = when (state.wakeWordState.activeRecognizerMode) {
                                    WakeWordRecognizerMode.ON_DEVICE_OFFLINE ->
                                        stringResource(R.string.wake_offline_engine_on_device)
                                    WakeWordRecognizerMode.PREFER_OFFLINE_SERVICE ->
                                        stringResource(R.string.wake_offline_engine_prefer_offline)
                                    WakeWordRecognizerMode.ONLINE_SERVICE ->
                                        stringResource(R.string.wake_offline_engine_online)
                                    WakeWordRecognizerMode.UNAVAILABLE ->
                                        stringResource(R.string.wake_offline_engine_unavailable)
                                }
                                val packStatusRes = when (state.wakeWordState.offlineModelStatus) {
                                    OfflineSpeechModelStatus.INSTALLED -> R.string.wake_offline_pack_installed
                                    OfflineSpeechModelStatus.DOWNLOADABLE -> R.string.wake_offline_pack_downloadable
                                    OfflineSpeechModelStatus.DOWNLOADING -> R.string.wake_offline_pack_downloading
                                    OfflineSpeechModelStatus.UNSUPPORTED,
                                    OfflineSpeechModelStatus.UNKNOWN -> R.string.wake_offline_pack_unsupported
                                }
                                val packColor = when (state.wakeWordState.offlineModelStatus) {
                                    OfflineSpeechModelStatus.INSTALLED -> hudAccents.onlineEmerald
                                    OfflineSpeechModelStatus.DOWNLOADABLE,
                                    OfflineSpeechModelStatus.DOWNLOADING -> hudAccents.processingAmber
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = engineLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        if (state.wakeWordState.offlineSwitchCount > 0) {
                                            Text(
                                                text = stringResource(
                                                    R.string.wake_offline_switches_count,
                                                    state.wakeWordState.offlineSwitchCount,
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = packColor.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, packColor.copy(alpha = 0.45f)),
                                        ) {
                                            Text(
                                                text = stringResource(packStatusRes),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = packColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = onRefreshOfflineWakeSupport,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("refresh_offline_model_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Refresh,
                                                contentDescription = "Refresh offline recognition support",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = stringResource(R.string.wake_offline_section_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    WakeWordOfflineMode.entries.forEach { mode ->
                                        FilterChip(
                                            selected = state.preferences.wakeWordOfflineMode == mode,
                                            onClick = { onSetWakeWordOfflineMode(mode) },
                                            label = { Text(stringResource(mode.labelRes)) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("wake_offline_mode_${mode.name}"),
                                        )
                                    }
                                }

                                if (state.wakeWordState.offlineModelStatus == OfflineSpeechModelStatus.DOWNLOADABLE) {
                                    OutlinedButton(
                                        onClick = onDownloadOfflineWakeModel,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("download_offline_model_button"),
                                    ) {
                                        Text(stringResource(R.string.wake_offline_download_btn))
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                                WakeWordPhraseControls(
                                    currentPhrase = state.preferences.wakeWordPhrase,
                                    onSelectPhrase = onSetWakeWordPhrase,
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        SettingToggleRow(
                            title = stringResource(R.string.haptic_label),
                            subtitle = stringResource(R.string.haptic_sub),
                            checked = state.preferences.hapticFeedback,
                            onCheckedChange = onSetHapticFeedback,
                            testTag = "switch_haptics",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        SettingToggleRow(
                            title = stringResource(R.string.systems_dark_hud_title),
                            subtitle = stringResource(R.string.systems_dark_hud_sub),
                            checked = state.preferences.darkHudTheme,
                            onCheckedChange = onSetDarkHudTheme,
                            testTag = "switch_dark_hud",
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.persona_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PersonaStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = state.preferences.personaStyle == style,
                                    onClick = { onSetPersonaStyle(style) },
                                    label = { Text(style.label) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("persona_chip_${style.name}"),
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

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
                        )
                    }
                }
            }

            // Voice Command Matrix
            item {
                val examples = if (state.preferences.appLanguage == AppLanguage.HINDI) {
                    listOf(
                        "YouTube खोलो",
                        "WhatsApp खोलो",
                        "Instagram खोलो",
                        "एक अच्छी शायरी सुनाओ",
                        "मुझे एक कहानी सुनाओ",
                        "कोई मज़ेदार जोक सुनाओ",
                        "भारत की राजधानी क्या है?",
                        "राहुल को कॉल लगाओ",
                        "गाना चालू करो",
                        "WhatsApp पे मैसेज करो",
                        "आवाज़ तेज़ करो",
                        "तुम क्या-क्या कर सकते हो?",
                        "फ्लैशलाइट चालू करो",
                    )
                } else {
                    listOf(
                        "Open YouTube",
                        "Open WhatsApp",
                        "Open Instagram",
                        "Tell me a good Shayari",
                        "Tell me a short story",
                        "Tell me a funny joke",
                        "What is the largest country in the world?",
                        "Call Rahul",
                        "Play a song on YouTube",
                        "Send WhatsApp message",
                        "Volume up",
                        "What can you do?",
                        "Turn on flashlight",
                    )
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.systems_commands_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.systems_examples_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            examples.forEachIndexed { idx, phrase ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onRunExampleCommand(phrase) },
                                    label = { Text("\"$phrase\"") },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("example_cmd_$idx"),
                                )
                            }
                        }
                    }
                }
            }
            // Home Screen Launcher Widget Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Widgets,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.widget_section_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.widget_section_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Button(
                            onClick = {
                                coroutineScope.launch {
                                    val supported = runCatching {
                                        GlanceAppWidgetManager(appContext).requestPinGlanceAppWidget(
                                            receiver = ArushiAppWidgetReceiver::class.java,
                                            preview = ArushiAppWidget(),
                                            previewState = DpSize(245.dp, 130.dp),
                                        )
                                    }.getOrDefault(false)
                                    widgetPinStatus = if (supported) pinRequestedMsg else pinUnsupportedMsg
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("pin_home_widget_button"),
                        ) {
                            Text(stringResource(R.string.widget_pin_btn))
                        }

                        widgetPinStatus?.let { status ->
                            Text(
                                text = status,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // Account, Edition & Live Voice Rooms Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.account_card_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.account_card_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onOpenAccountProfile,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("systems_open_account_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(stringResource(R.string.account_screen_title), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            Button(
                                onClick = onOpenVoiceRooms,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("systems_open_voice_rooms_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(stringResource(R.string.voice_rooms_title), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Privacy Policy & Help Me Support Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.legal_support_card_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.legal_support_card_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onOpenPrivacyPolicy,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("systems_open_privacy_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(stringResource(R.string.privacy_open_btn))
                            }

                            Button(
                                onClick = onOpenHelpSupport,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("systems_open_help_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SupportAgent,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(stringResource(R.string.help_open_btn))
                            }
                        }
                    }
                }
            }
        }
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

@Composable
private fun VoiceAssistantSelectionCard(
    selectedMode: VoiceAssistantMode,
    reactorTheme: ReactorColorTheme,
    onSelectMode: (VoiceAssistantMode) -> Unit,
) {
    val hudAccents = LocalHudAccents.current
    val isOldSelected = selectedMode == VoiceAssistantMode.OLD_ASSISTANT
    val isFemaleSelected = selectedMode == VoiceAssistantMode.NEW_FEMALE_ASSISTANT

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.RecordVoiceOver,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.voice_assistant_selection_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.voice_assistant_selection_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Option 1: Old Voice Assistant (Large Selection Button)
            VoiceAssistantOptionButton(
                optionBadge = stringResource(R.string.voice_assistant_option_1_badge),
                title = stringResource(R.string.voice_assistant_option_1_title),
                description = stringResource(R.string.voice_assistant_option_1_desc),
                isSelected = isOldSelected,
                accentColor = MaterialTheme.colorScheme.primary,
                activeBadgeColor = hudAccents.onlineEmerald,
                testTag = "select_assistant_old_button",
                onClick = { onSelectMode(VoiceAssistantMode.OLD_ASSISTANT) },
                preview = {
                    ArcReactorCore(
                        phase = if (isOldSelected) CorePhase.LISTENING else CorePhase.IDLE,
                        rmsDb = if (isOldSelected) 0.45f else 0.1f,
                        hapticsEnabled = false,
                        onTap = { onSelectMode(VoiceAssistantMode.OLD_ASSISTANT) },
                        reactorTheme = reactorTheme,
                        coreSize = 58.dp,
                        testTag = "option_old_preview_core",
                    )
                },
            )

            // Option 2: New Female Voice Assistant (Large Selection Button)
            VoiceAssistantOptionButton(
                optionBadge = stringResource(R.string.voice_assistant_option_2_badge),
                title = stringResource(R.string.voice_assistant_option_2_title),
                description = stringResource(R.string.voice_assistant_option_2_desc),
                isSelected = isFemaleSelected,
                accentColor = MaterialTheme.colorScheme.secondary,
                activeBadgeColor = hudAccents.onlineEmerald,
                testTag = "select_assistant_female_button",
                onClick = { onSelectMode(VoiceAssistantMode.NEW_FEMALE_ASSISTANT) },
                preview = {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape),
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
                },
            )
        }
    }
}

@Composable
private fun VoiceAssistantOptionButton(
    optionBadge: String,
    title: String,
    description: String,
    isSelected: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    activeBadgeColor: androidx.compose.ui.graphics.Color,
    testTag: String,
    onClick: () -> Unit,
    preview: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) {
            accentColor.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
        },
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) accentColor else MaterialTheme.colorScheme.outline,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            preview()
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = 0.18f),
                    ) {
                        Text(
                            text = optionBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    if (isSelected) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = activeBadgeColor.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, activeBadgeColor.copy(alpha = 0.55f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = activeBadgeColor,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = stringResource(R.string.voice_assistant_selected_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = activeBadgeColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TelemetryRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BackgroundServiceSettingsCard(
    state: ArushiHudUiState,
    hasContactsPermission: Boolean,
    hasPhoneStatePermission: Boolean,
    hasCallScreeningRole: Boolean,
    onSetWakeWordEnabled: (Boolean) -> Unit,
    onSetWakeWordPhrase: (String) -> Unit,
    onSetContinuousConversationMode: (Boolean) -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onSetBeepSoundEnabled: (Boolean) -> Unit,
    onSetShayariModeEnabled: (Boolean) -> Unit,
    onSetStoryModeEnabled: (Boolean) -> Unit,
    onSetJokeModeEnabled: (Boolean) -> Unit,
    onSetIncomingCallAnnouncement: (Boolean) -> Unit,
    onSetCallAnnouncementTiming: (CallAnnouncementTiming) -> Unit,
    onSetAppLaunchAnnouncement: (Boolean) -> Unit,
    onSetAppLanguage: (AppLanguage) -> Unit,
    onSetPreferFemaleVoice: (Boolean) -> Unit,
    onSetVoiceVolume: (Float) -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onSetVoicePitch: (Float) -> Unit,
    onTestVoice: () -> Unit,
    onRequestPhonePermissions: () -> Unit,
    onRequestCallScreeningRole: () -> Unit,
) {
    val hudAccents = LocalHudAccents.current
    var showWakePhraseDialog by rememberSaveable { mutableStateOf(false) }
    var draftVolume by remember { mutableFloatStateOf(state.preferences.voiceVolume) }
    var draftRate by remember { mutableFloatStateOf(state.preferences.speechRate) }
    var draftPitch by remember { mutableFloatStateOf(state.preferences.voicePitch) }
    LaunchedEffect(state.preferences.voiceVolume) {
        draftVolume = state.preferences.voiceVolume
    }
    LaunchedEffect(state.preferences.speechRate) {
        draftRate = state.preferences.speechRate
    }
    LaunchedEffect(state.preferences.voicePitch) {
        draftPitch = state.preferences.voicePitch
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.RecordVoiceOver,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.bg_settings_card_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.bg_settings_card_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 1. Background Voice Listening – ON/OFF
            SettingToggleRow(
                title = stringResource(R.string.bg_setting_voice_assistant_title),
                subtitle = stringResource(R.string.bg_setting_voice_assistant_sub),
                checked = state.preferences.wakeWordEnabled,
                onCheckedChange = onSetWakeWordEnabled,
                testTag = "switch_bg_voice_assistant",
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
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
                                text = stringResource(
                                    R.string.wake_word_active_trigger,
                                    state.preferences.wakeWordPhrase,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showWakePhraseDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bg_edit_wake_phrase_button"),
                    ) {
                        Text(stringResource(R.string.wake_word_edit_btn))
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            // 2. Voice Conversation – ON/OFF
            SettingToggleRow(
                title = stringResource(R.string.bg_setting_voice_conv_title),
                subtitle = stringResource(R.string.bg_setting_voice_conv_sub),
                checked = state.preferences.continuousConversationMode,
                onCheckedChange = onSetContinuousConversationMode,
                testTag = "switch_bg_voice_conversation",
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            // 3. Automatic Voice Reply – ON/OFF
            SettingToggleRow(
                title = stringResource(R.string.bg_setting_voice_response_title),
                subtitle = stringResource(R.string.bg_setting_voice_response_sub),
                checked = state.preferences.autoSpeak,
                onCheckedChange = { onToggleAutoSpeak() },
                testTag = "switch_bg_voice_response",
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            // 4. Beep Sound – OFF by default
            SettingToggleRow(
                title = stringResource(R.string.bg_setting_beep_sound_title),
                subtitle = stringResource(R.string.bg_setting_beep_sound_sub),
                checked = state.preferences.beepSoundEnabled,
                onCheckedChange = onSetBeepSoundEnabled,
                testTag = "switch_bg_beep_sound",
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            // 5. Shayari Mode – ON/OFF
            SettingToggleRow(
                title = stringResource(R.string.bg_setting_shayari_mode_title),
                subtitle = stringResource(R.string.bg_setting_shayari_mode_sub),
                checked = state.preferences.shayariModeEnabled,
                onCheckedChange = onSetShayariModeEnabled,
                testTag = "switch_bg_shayari_mode",
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            // 6. Story Mode – ON/OFF
            SettingToggleRow(
                title = stringResource(R.string.bg_setting_story_mode_title),
                subtitle = stringResource(R.string.bg_setting_story_mode_sub),
                checked = state.preferences.storyModeEnabled,
                onCheckedChange = onSetStoryModeEnabled,
                testTag = "switch_bg_story_mode",
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            // 7. Joke Mode – ON/OFF
            SettingToggleRow(
                title = stringResource(R.string.bg_setting_joke_mode_title),
                subtitle = stringResource(R.string.bg_setting_joke_mode_sub),
                checked = state.preferences.jokeModeEnabled,
                onCheckedChange = onSetJokeModeEnabled,
                testTag = "switch_bg_joke_mode",
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            // 3. Incoming Call Announcement – ON/OFF + Timing + Permissions
            SettingToggleRow(
                title = stringResource(R.string.bg_setting_incoming_call_title),
                subtitle = stringResource(R.string.bg_setting_incoming_call_sub),
                checked = state.preferences.incomingCallAnnouncementEnabled,
                onCheckedChange = onSetIncomingCallAnnouncement,
                testTag = "switch_incoming_call_announce",
            )

            if (state.preferences.incomingCallAnnouncementEnabled) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.call_timing_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                CallAnnouncementTiming.WITH_RINGTONE to R.string.call_timing_with_ringtone,
                                CallAnnouncementTiming.BEFORE_RINGTONE to R.string.call_timing_before_ringtone,
                            ).forEach { (timing, labelRes) ->
                                FilterChip(
                                    selected = state.preferences.callAnnouncementTiming == timing,
                                    onClick = { onSetCallAnnouncementTiming(timing) },
                                    label = { Text(stringResource(labelRes)) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("call_timing_chip_${timing.name}"),
                                )
                            }
                        }

                        if (!hasPhoneStatePermission || !hasContactsPermission) {
                            OutlinedButton(
                                onClick = onRequestPhonePermissions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("grant_phone_contacts_perm_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PhoneInTalk,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(stringResource(R.string.phone_perm_grant_btn))
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            if (hasCallScreeningRole) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = hudAccents.onlineEmerald,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.caller_id_role_ready),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = hudAccents.onlineEmerald,
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onRequestCallScreeningRole,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("enable_caller_id_role_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PhoneInTalk,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text(stringResource(R.string.caller_id_role_btn))
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            // 4. Application Announcement – ON/OFF
            SettingToggleRow(
                title = stringResource(R.string.bg_setting_app_announce_title),
                subtitle = stringResource(R.string.bg_setting_app_announce_sub),
                checked = state.preferences.appLaunchAnnouncementEnabled,
                onCheckedChange = onSetAppLaunchAnnouncement,
                testTag = "switch_app_launch_announce",
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            // 5. Hindi Voice – ON/OFF + Female Natural Voice
            SettingToggleRow(
                title = stringResource(R.string.bg_setting_hindi_voice_title),
                subtitle = stringResource(R.string.bg_setting_hindi_voice_sub),
                checked = state.preferences.appLanguage == AppLanguage.HINDI,
                onCheckedChange = { useHindi ->
                    onSetAppLanguage(if (useHindi) AppLanguage.HINDI else AppLanguage.ENGLISH)
                },
                testTag = "switch_hindi_voice",
            )
            SettingToggleRow(
                title = stringResource(R.string.female_voice_toggle_title),
                subtitle = stringResource(R.string.female_voice_toggle_sub),
                checked = state.preferences.preferFemaleVoice,
                onCheckedChange = onSetPreferFemaleVoice,
                testTag = "switch_bg_female_voice",
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            // 6. Voice Volume Control
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.voice_volume_label),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = VoiceSynthesisConfig.formatVolumePercent(draftVolume),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = draftVolume,
                    onValueChange = { draftVolume = VoiceSynthesisConfig.clampVoiceVolume(it) },
                    onValueChangeFinished = { onSetVoiceVolume(draftVolume) },
                    valueRange = VoiceSynthesisConfig.MIN_VOICE_VOLUME..VoiceSynthesisConfig.MAX_VOICE_VOLUME,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("slider_bg_voice_volume"),
                )
            }

            // 7. Speech Speed Control
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.speech_rate_label),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = VoiceSynthesisConfig.formatMultiplier(draftRate),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = draftRate,
                    onValueChange = { draftRate = VoiceSynthesisConfig.clampSpeechRate(it) },
                    onValueChangeFinished = { onSetSpeechRate(draftRate) },
                    valueRange = VoiceSynthesisConfig.MIN_SPEECH_RATE..VoiceSynthesisConfig.MAX_SPEECH_RATE,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("slider_bg_speech_rate"),
                )
            }

            // 8. Voice Pitch Control
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.voice_pitch_label),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = VoiceSynthesisConfig.formatMultiplier(draftPitch),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("bg_pitch_value_label"),
                    )
                }
                Slider(
                    value = draftPitch,
                    onValueChange = { draftPitch = VoiceSynthesisConfig.clampVoicePitch(it) },
                    onValueChangeFinished = { onSetVoicePitch(draftPitch) },
                    valueRange = VoiceSynthesisConfig.MIN_VOICE_PITCH..VoiceSynthesisConfig.MAX_VOICE_PITCH,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("slider_bg_voice_pitch"),
                )
            }

            OutlinedButton(
                onClick = {
                    onSetVoiceVolume(draftVolume)
                    onSetSpeechRate(draftRate)
                    onSetVoicePitch(draftPitch)
                    onTestVoice()
                },
                enabled = state.voiceState.ttsReady,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("bg_test_voice_button"),
            ) {
                Text(stringResource(R.string.test_voice_btn))
            }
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
}
