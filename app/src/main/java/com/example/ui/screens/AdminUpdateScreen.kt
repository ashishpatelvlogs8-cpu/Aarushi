package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.SecurityUpdateWarning
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.preferences.AppLanguage
import com.example.ui.ArushiHudUiState
import com.example.ui.theme.LocalHudAccents
import com.example.update.UpdateEvaluationPolicy
import com.example.update.UpdateNotificationType
import com.example.update.UpdateReleaseItem
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminUpdateScreen(
    state: ArushiHudUiState,
    onBack: () -> Unit,
    onPublishUpdate: (
        type: UpdateNotificationType,
        title: String,
        description: String,
        versionCode: Int,
        versionName: String,
        downloadUrl: String,
        isImportantSecurity: Boolean,
    ) -> Unit,
    onSaveFeedConfig: (feedUrl: String, intervalHours: Int) -> Unit,
    onNotifyAgain: (UpdateReleaseItem) -> Unit,
    onDeleteAnnouncement: (Long) -> Unit,
    onExportManifestJson: suspend () -> String,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hudAccents = LocalHudAccents.current
    val isHindi = state.preferences.appLanguage == AppLanguage.HINDI

    var selectedType by rememberSaveable { mutableStateOf(UpdateNotificationType.APP_UPDATE) }
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var versionCodeInput by rememberSaveable { mutableStateOf((BuildConfig.VERSION_CODE + 1).toString()) }
    var versionNameInput by rememberSaveable { mutableStateOf("1.${BuildConfig.VERSION_CODE}") }
    var downloadUrl by rememberSaveable {
        mutableStateOf(UpdateEvaluationPolicy.defaultStoreUrlForInstaller(context))
    }
    var isImportantSecurity by rememberSaveable { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    val initialEffectiveFeedUrl = remember(state.preferences.updateFeedUrl) {
        UpdateEvaluationPolicy.resolveEffectiveFeedUrl(
            savedFeedUrl = state.preferences.updateFeedUrl,
            buildDefaultFeedUrl = BuildConfig.DEFAULT_UPDATE_FEED_URL,
        )
    }
    var feedUrlInput by rememberSaveable(initialEffectiveFeedUrl) {
        mutableStateOf(initialEffectiveFeedUrl)
    }
    var intervalHours by rememberSaveable(state.preferences.updateCheckIntervalHours) {
        mutableIntStateOf(state.preferences.updateCheckIntervalHours)
    }
    var feedError by remember { mutableStateOf<String?>(null) }
    var copiedNotice by remember { mutableStateOf<String?>(null) }

    val urlInvalidMessage = stringResource(R.string.admin_url_invalid)
    val feedHttpsInvalidMessage = stringResource(R.string.admin_feed_https_invalid)
    val copiedMessage = stringResource(R.string.admin_manifest_copied)
    val emptyTitleError = stringResource(R.string.admin_title_required_error)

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("admin_updates_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.privacy_back_desc),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.admin_update_screen_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(R.string.admin_update_dev_badge),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Publish Update / Feature / Security Announcement Composer
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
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
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.admin_update_type_label),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                UpdateNotificationType.APP_UPDATE to R.string.admin_type_app_update,
                                UpdateNotificationType.NEW_FEATURE to R.string.admin_type_new_feature,
                                UpdateNotificationType.SECURITY_ANNOUNCEMENT to R.string.admin_type_security,
                            ).forEach { (type, labelRes) ->
                                FilterChip(
                                    selected = selectedType == type,
                                    onClick = {
                                        selectedType = type
                                        if (type == UpdateNotificationType.SECURITY_ANNOUNCEMENT) {
                                            isImportantSecurity = true
                                        }
                                    },
                                    label = { Text(stringResource(labelRes)) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("admin_type_chip_${type.name}"),
                                )
                            }
                        }

                        TextButton(
                            onClick = {
                                title = when (selectedType) {
                                    UpdateNotificationType.NEW_FEATURE ->
                                        if (isHindi) "नया स्मार्ट फीचर" else "New Smart Feature"
                                    UpdateNotificationType.APP_UPDATE ->
                                        if (isHindi) "आरुशी नया वर्जन अपडेट" else "Aarushi New Version Update"
                                    UpdateNotificationType.SECURITY_ANNOUNCEMENT ->
                                        if (isHindi) "महत्वपूर्ण सुरक्षा सुधार" else "Important Security Patch"
                                }
                                description = UpdateEvaluationPolicy.defaultNotificationMessage(
                                    selectedType,
                                    state.preferences.appLanguage,
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("admin_fill_preset_button"),
                        ) {
                            Text(stringResource(R.string.admin_preset_btn_label))
                        }

                        OutlinedTextField(
                            value = title,
                            onValueChange = {
                                title = it.take(UpdateEvaluationPolicy.MAX_TITLE_LENGTH)
                                formError = null
                            },
                            label = { Text(stringResource(R.string.admin_title_label)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_title_input"),
                        )

                        OutlinedTextField(
                            value = description,
                            onValueChange = {
                                description = it.take(UpdateEvaluationPolicy.MAX_DESCRIPTION_LENGTH)
                            },
                            label = { Text(stringResource(R.string.admin_desc_label)) },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_desc_input"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = versionCodeInput,
                                onValueChange = { raw ->
                                    versionCodeInput = raw.filter { it.isDigit() }.take(6)
                                },
                                label = { Text(stringResource(R.string.admin_version_code_label)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_version_code_input"),
                            )
                            OutlinedTextField(
                                value = versionNameInput,
                                onValueChange = { versionNameInput = it.take(24) },
                                label = { Text(stringResource(R.string.admin_version_name_label)) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_version_name_input"),
                            )
                        }

                        OutlinedTextField(
                            value = downloadUrl,
                            onValueChange = {
                                downloadUrl = it.take(UpdateEvaluationPolicy.MAX_URL_LENGTH)
                                formError = null
                            },
                            label = { Text(stringResource(R.string.admin_url_label)) },
                            placeholder = { Text(stringResource(R.string.admin_url_hint)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_download_url_input"),
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val apkpureUrl = UpdateEvaluationPolicy.defaultApkPureUrl(context.packageName)
                            val playUrl = UpdateEvaluationPolicy.defaultPlayStoreUrl(context.packageName)
                            FilterChip(
                                selected = downloadUrl.trim() == apkpureUrl,
                                onClick = {
                                    downloadUrl = apkpureUrl
                                    formError = null
                                },
                                label = { Text(stringResource(R.string.admin_url_preset_apkpure)) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("admin_url_preset_apkpure"),
                            )
                            FilterChip(
                                selected = downloadUrl.trim() == playUrl,
                                onClick = {
                                    downloadUrl = playUrl
                                    formError = null
                                },
                                label = { Text(stringResource(R.string.admin_url_preset_play_store)) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("admin_url_preset_play_store"),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = stringResource(R.string.admin_security_toggle_title),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.admin_security_toggle_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = isImportantSecurity,
                                onCheckedChange = { isImportantSecurity = it },
                                modifier = Modifier.testTag("admin_security_switch"),
                            )
                        }

                        formError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        state.updateSnapshot.adminActionMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = hudAccents.onlineEmerald,
                            )
                        }

                        Button(
                            onClick = {
                                val cleanTitle = title.trim()
                                val cleanUrl = downloadUrl.trim()
                                when {
                                    cleanTitle.isEmpty() -> formError = emptyTitleError
                                    cleanUrl.isNotEmpty() && !UpdateEvaluationPolicy.isValidSafeUpdateUrl(cleanUrl) ->
                                        formError = urlInvalidMessage
                                    else -> {
                                        val parsedCode = versionCodeInput.toIntOrNull()
                                            ?: (BuildConfig.VERSION_CODE + 1)
                                        onPublishUpdate(
                                            selectedType,
                                            cleanTitle,
                                            description.trim(),
                                            parsedCode,
                                            versionNameInput.trim(),
                                            cleanUrl,
                                            isImportantSecurity,
                                        )
                                        title = ""
                                        description = ""
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("admin_publish_update_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(stringResource(R.string.admin_publish_btn))
                        }
                    }
                }
            }

            // Remote Feed Configuration & JSON Manifest Export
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
                        Text(
                            text = stringResource(R.string.admin_feed_card_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.admin_feed_card_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = feedUrlInput,
                            onValueChange = {
                                feedUrlInput = it.take(UpdateEvaluationPolicy.MAX_URL_LENGTH)
                                feedError = null
                            },
                            label = { Text(stringResource(R.string.admin_feed_url_label)) },
                            placeholder = { Text("https://example.com/aarushi/updates.json") },
                            trailingIcon = {
                                if (feedUrlInput.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            feedUrlInput = ""
                                            feedError = null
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
                            isError = feedError != null,
                            supportingText = feedError?.let { err -> { Text(err) } },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_feed_url_input"),
                        )

                        if (initialEffectiveFeedUrl.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.update_https_connected_fmt, initialEffectiveFeedUrl),
                                style = MaterialTheme.typography.labelSmall,
                                color = hudAccents.onlineEmerald,
                            )
                        }

                        Text(
                            text = stringResource(R.string.admin_interval_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(6, 12, 24).forEach { hours ->
                                FilterChip(
                                    selected = intervalHours == hours,
                                    onClick = { intervalHours = hours },
                                    label = { Text("${hours}h") },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("admin_interval_${hours}h"),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    val normalized = UpdateEvaluationPolicy.normalizeHttpsFeedUrl(feedUrlInput)
                                    if (normalized.isNotEmpty() && !UpdateEvaluationPolicy.isValidRemoteFeedUrl(normalized)) {
                                        feedError = feedHttpsInvalidMessage
                                    } else {
                                        feedError = null
                                        feedUrlInput = normalized
                                        onSaveFeedConfig(normalized, intervalHours)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("admin_save_feed_button"),
                            ) {
                                Text(stringResource(R.string.admin_feed_save_btn))
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val json = onExportManifestJson()
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(
                                            ClipData.newPlainText("aarushi_updates_json", json),
                                        )
                                        copiedNotice = copiedMessage
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("admin_copy_manifest_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(stringResource(R.string.admin_copy_manifest_btn))
                            }
                        }

                        copiedNotice?.let { notice ->
                            Text(
                                text = notice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // Published Updates & Announcements History
            item {
                Text(
                    text = stringResource(R.string.admin_history_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            val itemsList = state.updateSnapshot.announcements
            if (itemsList.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Text(
                            text = stringResource(R.string.admin_history_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                        )
                    }
                }
            } else {
                items(itemsList, key = { it.id }) { item ->
                    AdminAnnouncementHistoryCard(
                        item = item,
                        onNotifyAgain = onNotifyAgain,
                        onDelete = onDeleteAnnouncement,
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminAnnouncementHistoryCard(
    item: UpdateReleaseItem,
    onNotifyAgain: (UpdateReleaseItem) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val dateLabel = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        .format(Date(item.publishedAtMs))
    val typeLabel = when (item.type) {
        UpdateNotificationType.APP_UPDATE -> stringResource(R.string.admin_type_app_update)
        UpdateNotificationType.NEW_FEATURE -> stringResource(R.string.admin_type_new_feature)
        UpdateNotificationType.SECURITY_ANNOUNCEMENT -> stringResource(R.string.admin_type_security)
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (item.isImportantSecurity) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
            } else {
                MaterialTheme.colorScheme.outline
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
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
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = buildString {
                            append(typeLabel)
                            if (item.versionCode > 0) {
                                append(" · v${item.versionName} (${item.versionCode})")
                            }
                            append(" · $dateLabel")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(
                    onClick = { onDelete(item.id) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("admin_delete_announcement_${item.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(
                        text = stringResource(R.string.admin_delete_btn),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedButton(
                    onClick = { onNotifyAgain(item) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("admin_renotify_announcement_${item.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(stringResource(R.string.admin_renotify_btn))
                }
            }
        }
    }
}
