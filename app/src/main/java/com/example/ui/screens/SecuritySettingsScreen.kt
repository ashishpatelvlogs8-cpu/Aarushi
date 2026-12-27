package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.security.BiometricSensitivity
import com.example.security.OwnerGuardPolicy
import com.example.security.SecurityTimeoutOption
import com.example.security.VoiceBiometricMatcher
import com.example.ui.ArushiHudUiState
import com.example.ui.theme.LocalHudAccents
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SecuritySettingsScreen(
    state: ArushiHudUiState,
    onBack: () -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onToggleOwnerOnlyMode: (Boolean) -> Unit,
    onEnableDeviceAdmin: () -> Unit,
    onOpenEnrollment: () -> Unit,
    onTestVerify: () -> Unit,
    onLockNow: () -> Unit,
    onDeleteVoiceprint: () -> Unit,
    onSelectSensitivity: (BiometricSensitivity) -> Unit,
    onSetMatchThreshold: (Float) -> Unit,
    onSelectTimeout: (SecurityTimeoutOption) -> Unit,
    onOpenPinSetup: () -> Unit,
    onRecoverPinViaVoiceprint: () -> Unit,
    onRemovePin: () -> Unit,
    onSetAllowPinOnVoiceFail: (Boolean) -> Unit,
    onSetAllowPinWhenOffline: (Boolean) -> Unit,
    onSetStrangerWarningLimit: (Int) -> Unit,
    onResetUnauthorizedStrikes: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val hudAccents = LocalHudAccents.current
    val profile = state.biometricProfile
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

    var sliderPct by remember {
        mutableFloatStateOf((profile.matchThreshold * 100f).roundToInt().toFloat())
    }
    LaunchedEffect(profile.matchThreshold) {
        sliderPct = (profile.matchThreshold * 100f).roundToInt().toFloat()
    }

    val statusText: String
    val statusColor = when {
        !profile.isEnrolled -> {
            statusText = stringResource(R.string.bio_status_not_enrolled)
            MaterialTheme.colorScheme.onSurfaceVariant
        }
        !profile.biometricLockEnabled -> {
            statusText = stringResource(R.string.bio_status_enrolled_paused)
            hudAccents.processingAmber
        }
        state.isBiometricSessionUnlocked -> {
            val remaining = state.biometricUnlockRemainingLabel
            statusText = if (remaining != null) {
                stringResource(R.string.bio_hud_unlocked_pill, remaining)
            } else {
                stringResource(R.string.bio_status_unlocked)
            }
            hudAccents.onlineEmerald
        }
        else -> {
            statusText = stringResource(R.string.bio_status_armed_locked)
            MaterialTheme.colorScheme.primary
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.security_screen_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("security_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.security_back_desc),
                        )
                    }
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = statusColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
                        modifier = Modifier.padding(end = 12.dp),
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Vault Lock Status & Master Controls Card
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = statusColor,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = stringResource(R.string.bio_section_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            if (profile.isSecurityArmed && !state.isBiometricSessionUnlocked) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = hudAccents.processingAmber.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, hudAccents.processingAmber.copy(alpha = 0.55f)),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.security_locked_notice),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        OutlinedButton(
                                            onClick = onTestVerify,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                                .testTag("security_verify_owner_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.VerifiedUser,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(stringResource(R.string.security_unlock_to_edit_btn))
                                        }
                                    }
                                }
                            }

                            SecuritySwitchRow(
                                title = stringResource(R.string.bio_toggle_title),
                                subtitle = stringResource(R.string.bio_toggle_sub),
                                checked = profile.biometricLockEnabled,
                                onCheckedChange = { wantEnable ->
                                    if (wantEnable && !profile.isEnrolled) {
                                        onOpenEnrollment()
                                    } else {
                                        onToggleBiometricLock(wantEnable)
                                    }
                                },
                                testTag = "security_bio_lock_switch",
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                            SecuritySwitchRow(
                                title = stringResource(R.string.bio_owner_only_title),
                                subtitle = stringResource(R.string.bio_owner_only_sub),
                                checked = profile.ownerOnlyModeEnabled,
                                onCheckedChange = onToggleOwnerOnlyMode,
                                testTag = "security_owner_only_switch",
                            )

                            if (!profile.isEnrolled) {
                                Button(
                                    onClick = onOpenEnrollment,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("security_enroll_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.bio_enroll_btn))
                                }
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = onTestVerify,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("security_test_verify_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.VerifiedUser,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.bio_test_verify_btn))
                                    }
                                    OutlinedButton(
                                        onClick = onOpenEnrollment,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("security_reenroll_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Mic,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.bio_reenroll_btn))
                                    }
                                    if (profile.isSecurityArmed && state.isBiometricSessionUnlocked) {
                                        OutlinedButton(
                                            onClick = onLockNow,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("security_lock_now_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Lock,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(stringResource(R.string.bio_lock_now_btn))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Voice Biometric Matching Threshold Card
                item {
                    val displayedPct = sliderPct.roundToInt()
                    val minPct = (VoiceBiometricMatcher.MIN_MATCH_THRESHOLD * 100f).roundToInt()
                    val maxPct = (VoiceBiometricMatcher.MAX_MATCH_THRESHOLD * 100f).roundToInt()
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
                                Row(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.security_threshold_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                                ) {
                                    Text(
                                        text = stringResource(R.string.security_threshold_pct, displayedPct),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            Text(
                                text = stringResource(R.string.security_threshold_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                BiometricSensitivity.entries.forEach { preset ->
                                    val presetPct = (preset.thresholdScore * 100f).roundToInt()
                                    FilterChip(
                                        selected = displayedPct == presetPct,
                                        onClick = {
                                            sliderPct = presetPct.toFloat()
                                            onSelectSensitivity(preset)
                                        },
                                        label = { Text(stringResource(preset.labelRes)) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("security_preset_${preset.name}"),
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Slider(
                                    value = sliderPct,
                                    onValueChange = { next ->
                                        sliderPct = next.roundToInt().coerceIn(minPct, maxPct).toFloat()
                                    },
                                    onValueChangeFinished = {
                                        onSetMatchThreshold(sliderPct.roundToInt() / 100f)
                                    },
                                    valueRange = minPct.toFloat()..maxPct.toFloat(),
                                    steps = (maxPct - minPct - 1).coerceAtLeast(0),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("security_threshold_slider"),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = stringResource(R.string.security_threshold_scale_low),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = stringResource(R.string.security_threshold_scale_high),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                            Text(
                                text = stringResource(R.string.bio_timeout_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SecurityTimeoutOption.entries.forEach { option ->
                                    FilterChip(
                                        selected = profile.unlockTimeout == option,
                                        onClick = { onSelectTimeout(option) },
                                        label = { Text(stringResource(option.labelRes)) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("security_timeout_${option.name}"),
                                    )
                                }
                            }

                            if (profile.isEnrolled && profile.passphrase.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.security_passphrase_cue_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = "\"${profile.passphrase}\"",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Fallback PIN Recovery Card
                item {
                    val pinAccent = if (profile.hasFallbackPin) hudAccents.onlineEmerald else hudAccents.processingAmber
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
                                Row(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Dialpad,
                                        contentDescription = null,
                                        tint = pinAccent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.security_pin_recovery_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = pinAccent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, pinAccent.copy(alpha = 0.45f)),
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (profile.hasFallbackPin) R.string.pin_status_configured else R.string.pin_status_not_set,
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = pinAccent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            Text(
                                text = stringResource(R.string.security_pin_recovery_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onOpenPinSetup,
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("security_pin_setup_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Password,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(
                                            if (profile.hasFallbackPin) R.string.pin_change_btn else R.string.pin_set_btn,
                                        ),
                                    )
                                }
                                if (profile.hasFallbackPin) {
                                    OutlinedButton(
                                        onClick = onRemovePin,
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error,
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("security_pin_remove_button"),
                                    ) {
                                        Text(stringResource(R.string.pin_remove_btn))
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.security_pin_recover_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Button(
                                        onClick = onRecoverPinViaVoiceprint,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("security_recover_pin_voice_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Mic,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.security_pin_recover_voice_btn))
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                            SecuritySwitchRow(
                                title = stringResource(R.string.security_pin_on_fail_title),
                                subtitle = stringResource(R.string.security_pin_on_fail_sub),
                                checked = profile.allowPinOnVoiceFail,
                                onCheckedChange = onSetAllowPinOnVoiceFail,
                                testTag = "security_pin_on_fail_switch",
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                            SecuritySwitchRow(
                                title = stringResource(R.string.security_pin_offline_title),
                                subtitle = stringResource(R.string.security_pin_offline_sub),
                                checked = profile.allowPinWhenOffline,
                                onCheckedChange = onSetAllowPinWhenOffline,
                                testTag = "security_pin_offline_switch",
                            )
                        }
                    }
                }

                // Stranger Warning Limits & Screen Lockdown Card
                item {
                    val limit = profile.strangerWarningLimit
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
                                Row(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Warning,
                                        contentDescription = null,
                                        tint = hudAccents.alertCoral,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.security_warning_limit_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = hudAccents.alertCoral.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, hudAccents.alertCoral.copy(alpha = 0.5f)),
                                ) {
                                    Text(
                                        text = stringResource(R.string.security_warning_limit_badge, limit),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = hudAccents.alertCoral,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            Text(
                                text = stringResource(R.string.security_warning_limit_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = { onSetStrangerWarningLimit(limit - 1) },
                                    enabled = limit > OwnerGuardPolicy.MIN_WARNING_LIMIT,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("security_warning_dec_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Remove,
                                        contentDescription = stringResource(R.string.security_warning_limit_step_down_desc),
                                    )
                                }
                                FlowRow(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    for (count in OwnerGuardPolicy.MIN_WARNING_LIMIT..OwnerGuardPolicy.MAX_WARNING_LIMIT) {
                                        FilterChip(
                                            selected = limit == count,
                                            onClick = { onSetStrangerWarningLimit(count) },
                                            label = { Text("$count") },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("security_warning_limit_chip_$count"),
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onSetStrangerWarningLimit(limit + 1) },
                                    enabled = limit < OwnerGuardPolicy.MAX_WARNING_LIMIT,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("security_warning_inc_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = stringResource(R.string.security_warning_limit_step_up_desc),
                                    )
                                }
                            }

                            // Escalation sequence preview
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.security_escalation_preview_title),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    for (step in 1..limit) {
                                        val stepText = when {
                                            step >= limit -> stringResource(
                                                R.string.security_escalation_lock_fmt,
                                                step,
                                                limit,
                                            )
                                            step == limit - 1 -> stringResource(
                                                R.string.security_escalation_final_fmt,
                                                step,
                                                limit,
                                            )
                                            else -> stringResource(
                                                R.string.security_escalation_step_fmt,
                                                step,
                                                limit,
                                            )
                                        }
                                        Text(
                                            text = stepText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (step == limit) {
                                                hudAccents.alertCoral
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.security_warning_active_strikes,
                                        state.unauthorizedStrikes.coerceAtMost(limit),
                                        limit,
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (state.unauthorizedStrikes > 0) {
                                        hudAccents.alertCoral
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                OutlinedButton(
                                    onClick = onResetUnauthorizedStrikes,
                                    enabled = state.unauthorizedStrikes > 0,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("security_reset_strikes_button"),
                                ) {
                                    Text(stringResource(R.string.security_reset_strikes_btn))
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                            val adminAccent = if (state.isDeviceAdminActive) {
                                hudAccents.onlineEmerald
                            } else {
                                hudAccents.processingAmber
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = adminAccent.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, adminAccent.copy(alpha = 0.45f)),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Shield,
                                                contentDescription = null,
                                                tint = adminAccent,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = stringResource(R.string.bio_admin_title),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                        if (state.isDeviceAdminActive) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = hudAccents.onlineEmerald.copy(alpha = 0.18f),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.bio_admin_active_badge),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = hudAccents.onlineEmerald,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = stringResource(
                                            if (state.isDeviceAdminActive) {
                                                R.string.bio_admin_active_sub
                                            } else {
                                                R.string.bio_admin_inactive_sub
                                            },
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (!state.isDeviceAdminActive) {
                                        OutlinedButton(
                                            onClick = onEnableDeviceAdmin,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                                .testTag("security_enable_admin_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(stringResource(R.string.bio_admin_enable_btn))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Voiceprint Deletion Danger Zone
                if (profile.isEnrolled) {
                    item {
                        OutlinedButton(
                            onClick = { showDeleteConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("security_delete_voiceprint_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.bio_delete_btn))
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.bio_delete_dialog_title)) },
            text = { Text(stringResource(R.string.bio_delete_dialog_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteVoiceprint()
                    },
                    modifier = Modifier.testTag("security_confirm_delete_button"),
                ) {
                    Text(
                        text = stringResource(R.string.bio_delete_btn),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun SecuritySwitchRow(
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
