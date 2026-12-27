package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.VoiceBiometricProfile
import com.example.security.BiometricSensitivity
import com.example.security.OwnerGuardPolicy
import com.example.security.SecurityTimeoutOption
import com.example.security.VoiceBiometricMatcher
import com.example.security.VoiceVerificationResult
import com.example.ui.theme.LocalHudAccents
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

enum class BiometricCaptureStage {
    READY,
    CAPTURING,
    MATCHED,
    DENIED,
    ERROR,
}

data class BiometricEnrollmentUiState(
    val isVisible: Boolean = false,
    val capturedSamples: Int = 0,
    val totalSamples: Int = VoiceBiometricMatcher.REQUIRED_ENROLL_SAMPLES,
    val isCapturing: Boolean = false,
    val captureProgress: Float = 0f,
    val liveMicLevel: Float = 0f,
    val passphrase: String = VoiceBiometricProfile.DEFAULT_EN_PASSPHRASE,
    val optionalPin: String = "",
    val completed: Boolean = false,
    val errorMessage: String? = null,
)

data class BiometricVerificationUiState(
    val isVisible: Boolean = false,
    val pendingLabel: String = "",
    val pendingCommandPreview: String = "",
    val passphraseHint: String = "",
    val stage: BiometricCaptureStage = BiometricCaptureStage.READY,
    val captureProgress: Float = 0f,
    val liveMicLevel: Float = 0f,
    val lastResult: VoiceVerificationResult? = null,
    val errorMessage: String? = null,
    val warningStrike: Int = 0,
    val warningMaxStrikes: Int = OwnerGuardPolicy.DEFAULT_WARNING_LIMIT,
    val warningText: String? = null,
    val hasFallbackPin: Boolean = false,
    val isOffline: Boolean = false,
    val allowPinOnVoiceFail: Boolean = true,
    val allowPinWhenOffline: Boolean = true,
    val allowPinFallback: Boolean = true,
    val isPinEntryMode: Boolean = false,
    val pinDigits: String = "",
    val pinErrorMessage: String? = null,
)

data class PinSetupUiState(
    val isVisible: Boolean = false,
    val hasExistingPin: Boolean = false,
    val pinInput: String = "",
    val confirmInput: String = "",
    val errorMessage: String? = null,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceBiometricSettingsCard(
    profile: VoiceBiometricProfile,
    isSessionUnlocked: Boolean,
    remainingUnlockLabel: String?,
    isDeviceAdminActive: Boolean,
    onToggleLockEnabled: (Boolean) -> Unit,
    onToggleOwnerOnlyMode: (Boolean) -> Unit,
    onEnableDeviceAdmin: () -> Unit,
    onOpenPinSetup: () -> Unit,
    onRemovePin: () -> Unit,
    onOpenEnrollment: () -> Unit,
    onTestVerify: () -> Unit,
    onLockNow: () -> Unit,
    onDeleteVoiceprint: () -> Unit,
    onSelectSensitivity: (BiometricSensitivity) -> Unit,
    onSelectTimeout: (SecurityTimeoutOption) -> Unit,
    onOpenSecuritySettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hudAccents = LocalHudAccents.current
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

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
        isSessionUnlocked -> {
            statusText = if (remainingUnlockLabel != null) {
                stringResource(R.string.bio_hud_unlocked_pill, remainingUnlockLabel)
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

    Surface(
        modifier = modifier.fillMaxWidth(),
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
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Text(
                text = stringResource(R.string.bio_section_sub),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedButton(
                onClick = onOpenSecuritySettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("bio_open_security_settings_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.security_open_btn))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = stringResource(R.string.bio_toggle_title),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.bio_toggle_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = profile.biometricLockEnabled,
                    onCheckedChange = { wantEnable ->
                        if (wantEnable && !profile.isEnrolled) {
                            onOpenEnrollment()
                        } else {
                            onToggleLockEnabled(wantEnable)
                        }
                    },
                    modifier = Modifier.testTag("bio_lock_switch"),
                )
            }

            if (!profile.isEnrolled) {
                Button(
                    onClick = onOpenEnrollment,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("bio_enroll_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.bio_enroll_btn))
                }
            } else {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.bio_owner_only_title),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.bio_owner_only_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = profile.ownerOnlyModeEnabled,
                        onCheckedChange = onToggleOwnerOnlyMode,
                        modifier = Modifier.testTag("bio_owner_only_switch"),
                    )
                }

                val adminAccent = if (isDeviceAdminActive) hudAccents.onlineEmerald else hudAccents.processingAmber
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
                            Text(
                                text = stringResource(R.string.bio_admin_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            if (isDeviceAdminActive) {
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
                                if (isDeviceAdminActive) R.string.bio_admin_active_sub else R.string.bio_admin_inactive_sub,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!isDeviceAdminActive) {
                            OutlinedButton(
                                onClick = onEnableDeviceAdmin,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("bio_enable_admin_button"),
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

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                Text(
                    text = stringResource(R.string.bio_sensitivity_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BiometricSensitivity.entries.forEach { option ->
                        FilterChip(
                            selected = profile.sensitivity == option,
                            onClick = { onSelectSensitivity(option) },
                            label = { Text(stringResource(option.labelRes)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("bio_sensitivity_${option.name}"),
                        )
                    }
                }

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
                                .testTag("bio_timeout_${option.name}"),
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onTestVerify,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bio_test_verify_button"),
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
                            .testTag("bio_reenroll_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.bio_reenroll_btn))
                    }

                    if (profile.isSecurityArmed && isSessionUnlocked) {
                        OutlinedButton(
                            onClick = onLockNow,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("bio_lock_now_button"),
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

                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bio_delete_voiceprint_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.bio_delete_btn))
                    }
                }

                // 4-Digit Backup PIN Fallback Configuration Card
                val pinAccent = if (profile.hasFallbackPin) hudAccents.onlineEmerald else hudAccents.processingAmber
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = pinAccent.copy(alpha = 0.11f),
                    border = BorderStroke(1.dp, pinAccent.copy(alpha = 0.45f)),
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Dialpad,
                                    contentDescription = null,
                                    tint = pinAccent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.pin_section_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = pinAccent.copy(alpha = 0.18f),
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
                            text = stringResource(
                                if (profile.hasFallbackPin) R.string.pin_section_active_sub else R.string.pin_section_empty_sub,
                            ),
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
                                    .testTag("bio_setup_pin_button"),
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
                                        .testTag("bio_remove_pin_button"),
                                ) {
                                    Text(stringResource(R.string.pin_remove_btn))
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            ) {
                Text(
                    text = stringResource(
                        if (profile.ownerOnlyModeEnabled) {
                            R.string.bio_owner_guard_hint
                        } else {
                            R.string.bio_protected_categories_hint
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp),
                )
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
                    modifier = Modifier.testTag("bio_confirm_delete_button"),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceBiometricEnrollSheet(
    state: BiometricEnrollmentUiState,
    appLanguage: AppLanguage,
    onPassphraseChange: (String) -> Unit,
    onOptionalPinChange: (String) -> Unit,
    onCaptureSample: () -> Unit,
    onDismiss: () -> Unit,
) {
    val hudAccents = LocalHudAccents.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val defaultHint = VoiceBiometricProfile.defaultPassphraseFor(appLanguage)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.bio_enroll_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.bio_enroll_sheet_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cancel),
                    )
                }
            }

            // Progress pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (step in 1..state.totalSamples) {
                    val isDone = step <= state.capturedSamples || state.completed
                    val isCurrent = !state.completed && step == state.capturedSamples + 1
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        color = when {
                            isDone -> hudAccents.onlineEmerald.copy(alpha = 0.2f)
                            isCurrent -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                isDone -> hudAccents.onlineEmerald
                                isCurrent -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            },
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.bio_enroll_step_label, step, state.totalSamples),
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            color = when {
                                isDone -> hudAccents.onlineEmerald
                                isCurrent -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                }
            }

            VoiceprintScanOrb(
                micLevel = state.liveMicLevel,
                progress = state.captureProgress,
                isActive = state.isCapturing,
                isSuccess = state.completed,
                isError = !state.errorMessage.isNullOrBlank(),
            )

            OutlinedTextField(
                value = state.passphrase.ifBlank { defaultHint },
                onValueChange = onPassphraseChange,
                enabled = state.capturedSamples == 0 && !state.isCapturing && !state.completed,
                label = { Text(stringResource(R.string.bio_enroll_passphrase_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bio_passphrase_input"),
            )

            OutlinedTextField(
                value = state.optionalPin,
                onValueChange = { raw -> onOptionalPinChange(raw.filter(Char::isDigit).take(4)) },
                enabled = !state.isCapturing && !state.completed,
                label = { Text(stringResource(R.string.pin_enroll_optional_label)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bio_enroll_optional_pin_input"),
            )

            if (!state.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (state.completed) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = hudAccents.onlineEmerald.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, hudAccents.onlineEmerald),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = hudAccents.onlineEmerald,
                        )
                        Text(
                            text = stringResource(R.string.bio_enroll_success_msg),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("bio_enroll_done_btn"),
                ) {
                    Text(stringResource(R.string.save))
                }
            } else {
                Button(
                    onClick = onCaptureSample,
                    enabled = !state.isCapturing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("bio_enroll_capture_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (state.isCapturing) {
                            stringResource(R.string.bio_enroll_capturing_btn)
                        } else {
                            stringResource(R.string.bio_enroll_capture_btn)
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceBiometricVerifySheet(
    state: BiometricVerificationUiState,
    matchThreshold: Float,
    onScanVoice: () -> Unit,
    onSwitchVerifyMode: (Boolean) -> Unit,
    onPinDigitPressed: (Char) -> Unit,
    onPinBackspace: () -> Unit,
    onPinClear: () -> Unit,
    onSubmitPin: () -> Unit,
    onDismiss: () -> Unit,
) {
    val hudAccents = LocalHudAccents.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val requiredPct = (matchThreshold * 100f).roundToInt()
    val maxStrikes = state.warningMaxStrikes.coerceAtLeast(1)
    val voiceFailed = state.stage == BiometricCaptureStage.DENIED ||
        state.stage == BiometricCaptureStage.ERROR ||
        state.warningStrike > 0
    val canOfferPinFallback = state.allowPinFallback && state.hasFallbackPin && (
        (state.isOffline && state.allowPinWhenOffline) ||
            (voiceFailed && state.allowPinOnVoiceFail) ||
            state.isPinEntryMode
        )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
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
                        imageVector = if (state.isPinEntryMode) Icons.Rounded.Dialpad else Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.bio_verify_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cancel),
                    )
                }
            }

            if (state.isOffline && state.hasFallbackPin && state.allowPinFallback && state.allowPinWhenOffline) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = hudAccents.processingAmber.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, hudAccents.processingAmber.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bio_offline_pin_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = hudAccents.processingAmber,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.pin_verify_offline_pill),
                            style = MaterialTheme.typography.labelMedium,
                            color = hudAccents.processingAmber,
                        )
                    }
                }
            }

            if (state.warningStrike > 0 || !state.warningText.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bio_warning_banner"),
                    shape = RoundedCornerShape(14.dp),
                    color = hudAccents.alertCoral.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, hudAccents.alertCoral.copy(alpha = 0.7f)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (state.warningStrike > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = hudAccents.alertCoral,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(
                                        R.string.bio_warning_strike_badge,
                                        state.warningStrike.coerceIn(1, maxStrikes),
                                        maxStrikes,
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = hudAccents.alertCoral,
                                )
                            }
                        }
                        if (!state.warningText.isNullOrBlank()) {
                            Text(
                                text = state.warningText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            if (state.pendingLabel.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.bio_verify_pending_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = state.pendingLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (state.pendingCommandPreview.isNotBlank()) {
                            Text(
                                text = "\"${state.pendingCommandPreview}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (state.isPinEntryMode && state.hasFallbackPin && state.allowPinFallback) {
                Text(
                    text = stringResource(R.string.pin_verify_prompt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )

                PinDigitsIndicator(
                    enteredCount = state.pinDigits.length,
                    isError = !state.pinErrorMessage.isNullOrBlank(),
                    isMatched = state.stage == BiometricCaptureStage.MATCHED,
                )

                if (!state.pinErrorMessage.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Text(
                            text = state.pinErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                NumericPinKeypad(
                    enabled = state.stage != BiometricCaptureStage.MATCHED,
                    onDigit = onPinDigitPressed,
                    onBackspace = onPinBackspace,
                    onClear = onPinClear,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { onSwitchVerifyMode(false) },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("bio_back_to_voice_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.pin_fallback_back_to_voice_btn))
                    }
                    Button(
                        onClick = onSubmitPin,
                        enabled = state.pinDigits.length == 4 && state.stage != BiometricCaptureStage.MATCHED,
                        modifier = Modifier
                            .weight(1.2f)
                            .minimumInteractiveComponentSize()
                            .testTag("bio_pin_submit_btn"),
                    ) {
                        Text(stringResource(R.string.pin_verify_submit_btn))
                    }
                }
            } else {
                VoiceprintScanOrb(
                    micLevel = state.liveMicLevel,
                    progress = state.captureProgress,
                    isActive = state.stage == BiometricCaptureStage.CAPTURING,
                    isSuccess = state.stage == BiometricCaptureStage.MATCHED,
                    isError = state.stage == BiometricCaptureStage.DENIED || state.stage == BiometricCaptureStage.ERROR,
                )

                Text(
                    text = stringResource(R.string.bio_verify_prompt, requiredPct),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                if (state.passphraseHint.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = "\"${state.passphraseHint}\"",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }

                val result = state.lastResult
                if (result != null) {
                    val meterColor = if (result.matched) hudAccents.onlineEmerald else MaterialTheme.colorScheme.error
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = meterColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, meterColor.copy(alpha = 0.55f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = if (result.matched) {
                                    stringResource(R.string.bio_verify_granted, result.confidencePercent)
                                } else {
                                    stringResource(
                                        R.string.bio_verify_denied,
                                        result.confidencePercent,
                                        result.thresholdPercent,
                                    )
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = meterColor,
                            )
                            LinearProgressIndicator(
                                progress = { (result.confidencePercent / 100f).coerceIn(0f, 1f) },
                                color = meterColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                            )
                        }
                    }
                }

                if (!state.errorMessage.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                if (canOfferPinFallback && state.stage != BiometricCaptureStage.MATCHED) {
                    OutlinedButton(
                        onClick = { onSwitchVerifyMode(true) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("bio_use_pin_fallback_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Dialpad,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                when {
                                    voiceFailed -> R.string.pin_fallback_failed_btn
                                    state.isOffline -> R.string.pin_fallback_offline_btn
                                    else -> R.string.pin_fallback_use_btn
                                },
                            ),
                        )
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
                            .testTag("bio_verify_cancel_btn"),
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                    Button(
                        onClick = onScanVoice,
                        enabled = state.stage != BiometricCaptureStage.CAPTURING &&
                            state.stage != BiometricCaptureStage.MATCHED,
                        modifier = Modifier
                            .weight(1.4f)
                            .minimumInteractiveComponentSize()
                            .testTag("bio_verify_scan_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when (state.stage) {
                                BiometricCaptureStage.CAPTURING -> stringResource(R.string.bio_verify_scanning_btn)
                                BiometricCaptureStage.DENIED,
                                BiometricCaptureStage.ERROR -> stringResource(R.string.bio_verify_retry_btn)
                                else -> stringResource(R.string.bio_verify_scan_btn)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PinDigitsIndicator(
    enteredCount: Int,
    isError: Boolean,
    isMatched: Boolean,
) {
    val hudAccents = LocalHudAccents.current
    val activeColor = when {
        isMatched -> hudAccents.onlineEmerald
        isError -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 4.dp),
    ) {
        for (i in 0 until 4) {
            val filled = i < enteredCount
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(12.dp),
                color = if (filled) activeColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    width = if (filled) 1.5.dp else 1.dp,
                    color = if (filled) activeColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                ),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (filled) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(activeColor),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NumericPinKeypad(
    enabled: Boolean,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
) {
    val rows = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9'),
    )
    Column(
        modifier = Modifier.widthIn(max = 300.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rows.forEach { rowDigits ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowDigits.forEach { digit ->
                    OutlinedButton(
                        onClick = { onDigit(digit) },
                        enabled = enabled,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("pin_digit_$digit"),
                    ) {
                        Text(
                            text = digit.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onClear,
                enabled = enabled,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("pin_clear_btn"),
            ) {
                Text(
                    text = stringResource(R.string.pin_verify_clear_btn),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            OutlinedButton(
                onClick = { onDigit('0') },
                enabled = enabled,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("pin_digit_0"),
            ) {
                Text(
                    text = "0",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            OutlinedButton(
                onClick = onBackspace,
                enabled = enabled,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("pin_backspace_btn"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                    contentDescription = stringResource(R.string.pin_backspace_desc),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinSetupBottomSheet(
    state: PinSetupUiState,
    onPinChange: (String) -> Unit,
    onConfirmChange: (String) -> Unit,
    onSave: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.pin_setup_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.pin_setup_sheet_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cancel),
                    )
                }
            }

            OutlinedTextField(
                value = state.pinInput,
                onValueChange = { raw -> onPinChange(raw.filter(Char::isDigit).take(4)) },
                label = { Text(stringResource(R.string.pin_setup_enter_label)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pin_setup_input"),
            )

            OutlinedTextField(
                value = state.confirmInput,
                onValueChange = { raw -> onConfirmChange(raw.filter(Char::isDigit).take(4)) },
                label = { Text(stringResource(R.string.pin_setup_confirm_label)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pin_setup_confirm_input"),
            )

            if (!state.errorMessage.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Button(
                onClick = onSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("pin_setup_save_btn"),
            ) {
                Text(stringResource(R.string.pin_setup_save_btn))
            }

            if (state.hasExistingPin) {
                OutlinedButton(
                    onClick = onRemove,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("pin_setup_remove_btn"),
                ) {
                    Text(stringResource(R.string.pin_remove_btn))
                }
            }
        }
    }
}

@Composable
private fun VoiceprintScanOrb(
    micLevel: Float,
    progress: Float,
    isActive: Boolean,
    isSuccess: Boolean,
    isError: Boolean,
) {
    val hudAccents = LocalHudAccents.current
    val smoothedLevel by animateFloatAsState(
        targetValue = micLevel,
        animationSpec = tween(durationMillis = 90),
        label = "bioMicLevel",
    )
    val accentColor = when {
        isSuccess -> hudAccents.onlineEmerald
        isError -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(116.dp),
        ) {
            Canvas(modifier = Modifier.size(116.dp)) {
                val stroke = 6.dp.toPx()
                val radius = (size.minDimension - stroke) / 2f
                drawCircle(
                    color = trackColor,
                    radius = radius,
                    style = Stroke(width = stroke),
                )
                if (isActive || isSuccess) {
                    val sweep = if (isSuccess) 360f else (progress.coerceIn(0f, 1f) * 360f)
                    drawArc(
                        color = accentColor,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
                if (isActive) {
                    drawCircle(
                        color = accentColor.copy(alpha = 0.16f + smoothedLevel * 0.2f),
                        radius = radius * (0.68f + smoothedLevel * 0.24f),
                    )
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
            ) {
                Icon(
                    imageVector = when {
                        isSuccess -> Icons.Rounded.CheckCircle
                        isActive -> Icons.Rounded.GraphicEq
                        else -> Icons.Rounded.Lock
                    },
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(30.dp),
                )
            }
        }

        // Live 15-bar spectral waveform
        Canvas(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .height(34.dp),
        ) {
            val barCount = 15
            val totalW = size.width
            val slotW = totalW / barCount
            val barW = slotW * 0.56f
            val centerIndex = barCount / 2f
            val maxH = size.height

            for (i in 0 until barCount) {
                val distFactor = 1f - (abs(i - centerIndex) / (centerIndex + 1f)) * 0.55f
                val wave = 0.65f + 0.35f * abs(sin((progress * 14f + i * 0.7f).toDouble()).toFloat())
                val activeBoost = if (isActive) (0.2f + smoothedLevel * 0.8f) * wave else if (isSuccess) 0.55f else 0.14f
                val barH = (maxH * activeBoost * distFactor).coerceIn(4.dp.toPx(), maxH)
                val left = i * slotW + (slotW - barW) / 2f
                val top = (maxH - barH) / 2f
                drawRoundRect(
                    color = accentColor.copy(alpha = if (isActive || isSuccess) 0.9f else 0.4f),
                    topLeft = Offset(left, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                )
            }
        }
    }
}

@Composable
fun OwnerLockdownOverlay(
    lockdownMessage: String?,
    passphraseHint: String,
    hasFallbackPin: Boolean,
    isDeviceAdminActive: Boolean,
    onVerifyOwner: () -> Unit,
    onUnlockWithPin: () -> Unit,
    onEnableDeviceAdmin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hudAccents = LocalHudAccents.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.97f))
            .testTag("owner_lockdown_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .padding(20.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, hudAccents.alertCoral.copy(alpha = 0.8f)),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(hudAccents.alertCoral.copy(alpha = 0.16f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = hudAccents.alertCoral,
                        modifier = Modifier.size(36.dp),
                    )
                }

                Text(
                    text = stringResource(R.string.lockdown_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = hudAccents.alertCoral,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = lockdownMessage ?: stringResource(R.string.lockdown_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )

                if (passphraseHint.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = "\"$passphraseHint\"",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        )
                    }
                }

                Button(
                    onClick = onVerifyOwner,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("lockdown_verify_owner_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.lockdown_verify_btn))
                }

                if (hasFallbackPin) {
                    OutlinedButton(
                        onClick = onUnlockWithPin,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("lockdown_use_pin_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Dialpad,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.lockdown_use_pin_btn))
                    }
                }

                if (!isDeviceAdminActive) {
                    OutlinedButton(
                        onClick = onEnableDeviceAdmin,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("lockdown_enable_admin_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.lockdown_enable_sys_lock_btn))
                    }
                }
            }
        }
    }
}


