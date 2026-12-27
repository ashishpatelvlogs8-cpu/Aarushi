package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.SecurityUpdateWarning
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.VoicePreferences
import com.example.ui.UpdateUiSnapshot
import com.example.ui.theme.LocalHudAccents
import com.example.update.UpdateEvaluationPolicy
import com.example.update.UpdateNotificationType
import com.example.update.UpdateReleaseItem
import java.text.DateFormat
import java.util.Date

@Composable
fun ImportantSecurityBanner(
    item: UpdateReleaseItem,
    onUpdateNow: (UpdateReleaseItem) -> Unit,
    onDismiss: (UpdateReleaseItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
        modifier = modifier
            .fillMaxWidth()
            .testTag("important_security_banner"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SecurityUpdateWarning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.update_security_banner_badge),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                IconButton(
                    onClick = { onDismiss(item) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("security_banner_dismiss_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.update_action_dismiss),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            if (item.downloadUrl.isNotBlank() || item.versionCode > BuildConfig.VERSION_CODE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    TextButton(
                        onClick = { onDismiss(item) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("security_banner_later_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.update_action_later),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                    Button(
                        onClick = { onUpdateNow(item) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("security_banner_update_now_button"),
                    ) {
                        Text(stringResource(R.string.update_action_now))
                    }
                }
            }
        }
    }
}

@Composable
fun NewFeatureHighlightBanner(
    item: UpdateReleaseItem,
    language: AppLanguage,
    onDismiss: (UpdateReleaseItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("new_feature_highlight_banner"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = item.description.ifBlank {
                        UpdateEvaluationPolicy.defaultNotificationMessage(item.type, language)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(
                onClick = { onDismiss(item) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("new_feature_banner_dismiss_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.update_action_dismiss),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun PlayUpdateReadyBanner(
    onRestartToInstall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        modifier = modifier
            .fillMaxWidth()
            .testTag("play_update_ready_banner"),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.update_play_downloaded_banner_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = stringResource(R.string.update_play_downloaded_banner_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Button(
                onClick = onRestartToInstall,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("play_update_restart_install_button"),
            ) {
                Text(stringResource(R.string.update_play_restart_install_btn))
            }
        }
    }
}

@Composable
fun UpdateAvailableDialog(
    item: UpdateReleaseItem,
    language: AppLanguage,
    onUpdateNow: (UpdateReleaseItem) -> Unit,
    onLater: (UpdateReleaseItem) -> Unit,
) {
    val defaultPrompt = UpdateEvaluationPolicy.defaultNotificationMessage(item.type, language)
    AlertDialog(
        onDismissRequest = { onLater(item) },
        icon = {
            Icon(
                imageVector = if (item.isImportantSecurity) {
                    Icons.Rounded.SecurityUpdateWarning
                } else {
                    Icons.Rounded.NewReleases
                },
                contentDescription = null,
                tint = if (item.isImportantSecurity) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = stringResource(R.string.update_dialog_title))
                if (item.versionName.isNotBlank()) {
                    Text(
                        text = stringResource(
                            R.string.update_dialog_version_badge,
                            item.versionName,
                            item.versionCode,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = defaultPrompt,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                )
                if (item.title.isNotBlank()) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (item.description.isNotBlank() && item.description != defaultPrompt) {
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onUpdateNow(item) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("update_dialog_update_now_button"),
            ) {
                Text(stringResource(R.string.update_action_now))
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onLater(item) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("update_dialog_later_button"),
            ) {
                Text(stringResource(R.string.update_action_later))
            }
        },
    )
}

@Composable
fun SmartUpdateSettingsCard(
    preferences: VoicePreferences,
    updateSnapshot: UpdateUiSnapshot,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onSetNewFeatureNotifications: (Boolean) -> Unit,
    onSetAppUpdateNotifications: (Boolean) -> Unit,
    onSetImportantAnnouncements: (Boolean) -> Unit,
    onCheckForUpdatesNow: () -> Unit,
    onOpenAdminUpdates: () -> Unit,
    onSaveUpdateFeedConfig: (String, Int) -> Unit = { _, _ -> },
    onOpenAnyAppUpdate: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val hudAccents = LocalHudAccents.current
    var showHttpsLinkDialog by rememberSaveable { mutableStateOf(false) }
    val effectiveFeedUrl = remember(preferences.updateFeedUrl) {
        UpdateEvaluationPolicy.resolveEffectiveFeedUrl(
            savedFeedUrl = preferences.updateFeedUrl,
            buildDefaultFeedUrl = BuildConfig.DEFAULT_UPDATE_FEED_URL,
        )
    }
    val lastCheckedLabel = if (preferences.lastUpdateCheckedAtMs > 0L) {
        val formatted = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            .format(Date(preferences.lastUpdateCheckedAtMs))
        stringResource(R.string.update_last_checked_fmt, formatted)
    } else {
        stringResource(R.string.update_last_checked_never)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier,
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
                    imageVector = Icons.Outlined.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.update_settings_card_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.update_settings_card_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(
                            R.string.update_current_version_label,
                            BuildConfig.VERSION_NAME,
                            BuildConfig.VERSION_CODE,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = lastCheckedLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val channelLabelRes = when {
                        updateSnapshot.isPlayAutoCheckAvailable && updateSnapshot.hasRemoteFeedConfigured ->
                            R.string.update_channel_play_and_feed
                        updateSnapshot.hasRemoteFeedConfigured ->
                            R.string.update_channel_feed_only
                        updateSnapshot.isPlayAutoCheckAvailable ->
                            R.string.update_channel_play_only
                        else ->
                            R.string.update_channel_local_note
                    }
                    Text(
                        text = stringResource(channelLabelRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (updateSnapshot.isPlayAutoCheckAvailable || updateSnapshot.hasRemoteFeedConfigured) {
                            hudAccents.onlineEmerald
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    if (effectiveFeedUrl.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.update_https_connected_fmt, effectiveFeedUrl),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (!hasNotificationPermission) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.update_perm_missing_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedButton(
                            onClick = onRequestNotificationPermission,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("grant_update_notification_permission_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(stringResource(R.string.update_perm_grant_btn))
                        }
                    }
                }
            }

            UpdateSwitchRow(
                title = stringResource(R.string.update_notif_new_features_title),
                subtitle = stringResource(R.string.update_notif_new_features_sub),
                checked = preferences.newFeatureNotificationsEnabled,
                onCheckedChange = onSetNewFeatureNotifications,
                testTag = "switch_notif_new_features",
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            UpdateSwitchRow(
                title = stringResource(R.string.update_notif_app_updates_title),
                subtitle = stringResource(R.string.update_notif_app_updates_sub),
                checked = preferences.appUpdateNotificationsEnabled,
                onCheckedChange = onSetAppUpdateNotifications,
                testTag = "switch_notif_app_updates",
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            UpdateSwitchRow(
                title = stringResource(R.string.update_notif_important_title),
                subtitle = stringResource(R.string.update_notif_important_sub),
                checked = preferences.importantAnnouncementsEnabled,
                onCheckedChange = onSetImportantAnnouncements,
                testTag = "switch_notif_important_announcements",
            )

            updateSnapshot.updateStatusMessage?.let { statusMsg ->
                Text(
                    text = statusMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = hudAccents.onlineEmerald,
                )
            }

            Button(
                onClick = onCheckForUpdatesNow,
                enabled = !updateSnapshot.isCheckingUpdates,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("check_updates_now_button"),
            ) {
                if (updateSnapshot.isCheckingUpdates) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(stringResource(R.string.update_checking_btn))
                } else {
                    Text(stringResource(R.string.update_check_now_btn))
                }
            }

            OutlinedButton(
                onClick = { showHttpsLinkDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("add_https_link_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    stringResource(
                        if (effectiveFeedUrl.isNotEmpty()) {
                            R.string.update_edit_https_link_btn
                        } else {
                            R.string.update_add_https_link_btn
                        },
                    ),
                )
            }

            OutlinedButton(
                onClick = onOpenAnyAppUpdate,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("update_via_any_app_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(stringResource(R.string.update_via_any_app_btn))
            }

            OutlinedButton(
                onClick = onOpenAdminUpdates,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("open_admin_updates_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.AdminPanelSettings,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(stringResource(R.string.update_admin_entry_btn))
            }
            Text(
                text = stringResource(R.string.update_admin_entry_sub),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showHttpsLinkDialog) {
        AddHttpsFeedLinkDialog(
            currentUrl = effectiveFeedUrl,
            onDismiss = { showHttpsLinkDialog = false },
            onSave = { cleanUrl ->
                onSaveUpdateFeedConfig(cleanUrl, preferences.updateCheckIntervalHours)
                showHttpsLinkDialog = false
            },
        )
    }
}

@Composable
private fun AddHttpsFeedLinkDialog(
    currentUrl: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var urlInput by rememberSaveable(currentUrl) { mutableStateOf(currentUrl) }
    var validationError by remember { mutableStateOf<String?>(null) }
    val invalidErrorMsg = stringResource(R.string.admin_feed_https_invalid)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.update_https_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.update_https_dialog_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it.take(UpdateEvaluationPolicy.MAX_URL_LENGTH)
                        validationError = null
                    },
                    label = { Text(stringResource(R.string.admin_feed_url_label)) },
                    placeholder = { Text("https://example.com/aarushi/updates.json") },
                    singleLine = true,
                    trailingIcon = {
                        if (urlInput.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    urlInput = ""
                                    validationError = null
                                },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.admin_feed_clear_desc),
                                )
                            }
                        }
                    },
                    isError = validationError != null,
                    supportingText = validationError?.let { err -> { Text(err) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("https_link_dialog_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val normalized = UpdateEvaluationPolicy.normalizeHttpsFeedUrl(urlInput)
                    if (normalized.isNotEmpty() && !UpdateEvaluationPolicy.isValidRemoteFeedUrl(normalized)) {
                        validationError = invalidErrorMsg
                    } else {
                        onSave(normalized)
                    }
                },
                modifier = Modifier.testTag("https_link_dialog_save_button"),
            ) {
                Text(stringResource(R.string.update_https_save_check_btn))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun UpdateSwitchRow(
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

@Composable
fun VerifiedUpdateChooserDialog(
    item: UpdateReleaseItem,
    requiresOwnerChallenge: Boolean,
    onDismiss: () -> Unit,
    onConfirmVerifiedLaunch: (UpdateReleaseItem, String) -> Unit,
) {
    val context = LocalContext.current
    val hudAccents = LocalHudAccents.current
    val apkPureDefault = remember(context.packageName) {
        UpdateEvaluationPolicy.defaultApkPureUrl(context.packageName)
    }
    val releaseCandidateUrl = remember(item.downloadUrl, context.packageName) {
        UpdateEvaluationPolicy.resolveExternalUpdateUrl(item, context.packageName)
    }
    var urlInput by rememberSaveable(item.releaseId, releaseCandidateUrl) {
        mutableStateOf(releaseCandidateUrl)
    }
    var userConfirmedVerify by rememberSaveable(item.releaseId) {
        mutableStateOf(false)
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val report = remember(
        urlInput,
        item,
        requiresOwnerChallenge,
        userConfirmedVerify,
    ) {
        UpdateEvaluationPolicy.verifyUpdateRelease(
            item = item,
            installedVersionCode = BuildConfig.VERSION_CODE,
            targetUrl = urlInput,
            requiresOwnerVerification = false,
            isOwnerVerified = true,
        )
    }

    val invalidHttpsMsg = stringResource(R.string.update_verify_need_https_err)
    val downgradeErrMsg = stringResource(R.string.update_verify_downgrade_err)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                tint = hudAccents.onlineEmerald,
            )
        },
        title = {
            Text(stringResource(R.string.update_verify_dialog_title))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.update_verify_dialog_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(
                        1.dp,
                        if (report.canProceed) {
                            hudAccents.onlineEmerald.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                        },
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        VerificationChecklistRow(
                            passed = report.isHttpsVerified,
                            text = if (report.isHttpsVerified) {
                                stringResource(R.string.update_verify_https_label, report.hostName)
                            } else {
                                stringResource(R.string.update_verify_https_invalid_host)
                            },
                        )
                        val versionLabel = if (item.type == UpdateNotificationType.APP_UPDATE &&
                            item.versionCode > BuildConfig.VERSION_CODE
                        ) {
                            stringResource(
                                R.string.update_verify_version_label,
                                item.versionName.ifBlank { item.versionCode.toString() },
                                item.versionCode,
                                BuildConfig.VERSION_CODE,
                            )
                        } else {
                            stringResource(
                                R.string.update_verify_version_latest_label,
                                BuildConfig.VERSION_NAME,
                                BuildConfig.VERSION_CODE,
                            )
                        }
                        VerificationChecklistRow(
                            passed = report.isVersionUpgradeValid,
                            text = versionLabel,
                        )
                        VerificationChecklistRow(
                            passed = report.isPublisherVerified,
                            text = stringResource(R.string.update_verify_publisher_label, report.publisherName),
                        )
                        VerificationChecklistRow(
                            passed = report.isSha256ValidFormat,
                            text = if (report.sha256Fingerprint.isNotEmpty()) {
                                stringResource(
                                    R.string.update_verify_sha_label,
                                    report.sha256Fingerprint.take(16),
                                )
                            } else {
                                stringResource(R.string.update_verify_sha_optional)
                            },
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (requiresOwnerChallenge) {
                                    Icons.Rounded.Lock
                                } else {
                                    Icons.Rounded.CheckCircle
                                },
                                contentDescription = null,
                                tint = if (requiresOwnerChallenge) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    hudAccents.onlineEmerald
                                },
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(
                                    if (requiresOwnerChallenge) {
                                        R.string.update_verify_owner_locked_label
                                    } else {
                                        R.string.update_verify_owner_unlocked_label
                                    },
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = urlInput.trim() == apkPureDefault,
                        onClick = {
                            urlInput = apkPureDefault
                            validationError = null
                        },
                        label = { Text(stringResource(R.string.update_verify_preset_apkpure)) },
                        modifier = Modifier.testTag("verified_update_chip_apkpure"),
                    )
                    if (releaseCandidateUrl != apkPureDefault) {
                        FilterChip(
                            selected = urlInput.trim() == releaseCandidateUrl,
                            onClick = {
                                urlInput = releaseCandidateUrl
                                validationError = null
                            },
                            label = { Text(stringResource(R.string.update_verify_preset_release)) },
                            modifier = Modifier.testTag("verified_update_chip_release"),
                        )
                    }
                }

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it.take(UpdateEvaluationPolicy.MAX_URL_LENGTH)
                        validationError = null
                    },
                    label = { Text(stringResource(R.string.update_verify_custom_url_label)) },
                    placeholder = { Text(apkPureDefault) },
                    singleLine = true,
                    isError = validationError != null,
                    supportingText = validationError?.let { err -> { Text(err) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verified_update_url_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Checkbox(
                        checked = userConfirmedVerify,
                        onCheckedChange = { userConfirmedVerify = it },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("verified_update_confirm_checkbox"),
                    )
                    Text(
                        text = stringResource(R.string.update_verify_confirm_checkbox),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val normalized = UpdateEvaluationPolicy.normalizeHttpsFeedUrl(urlInput)
                    if (!UpdateEvaluationPolicy.isValidRemoteFeedUrl(normalized)) {
                        validationError = invalidHttpsMsg
                    } else if (!report.isVersionUpgradeValid || !report.isSha256ValidFormat) {
                        validationError = downgradeErrMsg
                    } else {
                        onConfirmVerifiedLaunch(item, normalized)
                    }
                },
                enabled = userConfirmedVerify && report.canProceed,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("verified_update_launch_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(stringResource(R.string.update_verify_launch_btn))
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

@Composable
private fun VerificationChecklistRow(
    passed: Boolean,
    text: String,
) {
    val hudAccents = LocalHudAccents.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = if (passed) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = if (passed) hudAccents.onlineEmerald else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

