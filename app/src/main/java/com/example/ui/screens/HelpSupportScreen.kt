package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Preview
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.SettingsApplications
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Email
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.support.ComplaintChannel
import com.example.support.ComplaintSupportContract
import com.example.ui.theme.LocalHudAccents

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HelpSupportScreen(
    onBack: () -> Unit,
    onAskArushi: (String) -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val hudAccents = LocalHudAccents.current
    val categories = listOf(
        stringResource(R.string.help_cat_usage),
        stringResource(R.string.help_cat_tech),
        stringResource(R.string.help_cat_whatsapp),
        stringResource(R.string.help_cat_privacy),
    )
    var selectedCategoryIndex by rememberSaveable { mutableIntStateOf(1) }
    var issueText by rememberSaveable { mutableStateOf("") }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var statusMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var showPreviewDialog by rememberSaveable { mutableStateOf(false) }
    var previewChannelName by rememberSaveable { mutableStateOf(ComplaintChannel.EMAIL.name) }

    val previewChannel = runCatching { ComplaintChannel.valueOf(previewChannelName) }
        .getOrDefault(ComplaintChannel.EMAIL)

    val emptyErrorMsg = stringResource(R.string.help_empty_error)
    val emailOpenErrorMsg = stringResource(R.string.complaint_error_email_open)
    val whatsAppOpenErrorMsg = stringResource(R.string.complaint_error_whatsapp_open)
    val copiedNoticeMsg = stringResource(R.string.complaint_copied_notice)

    fun copyToClipboard(label: String, text: String) {
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        }
    }

    fun launchEmailComplaint() {
        errorMessage = null
        val emailBody = ComplaintSupportContract.formatEmailComplaintBody(issueText)
        val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:${ComplaintSupportContract.SUPPORT_EMAIL}")
            putExtra(Intent.EXTRA_SUBJECT, ComplaintSupportContract.COMPLAINT_EMAIL_SUBJECT)
            putExtra(Intent.EXTRA_TEXT, emailBody)
        }
        val canResolve = runCatching {
            emailIntent.resolveActivity(context.packageManager) != null
        }.getOrDefault(false)
        if (!canResolve) {
            errorMessage = emailOpenErrorMsg
            return
        }
        runCatching {
            context.startActivity(emailIntent)
        }.onFailure {
            errorMessage = emailOpenErrorMsg
        }
    }

    fun launchWhatsAppComplaint() {
        errorMessage = null
        if (issueText.trim().isNotEmpty()) {
            copyToClipboard(
                label = "AARUSHI Complaint",
                text = ComplaintSupportContract.formatWhatsAppComplaintMessage(issueText),
            )
            statusMessage = copiedNoticeMsg
        }
        val waIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(ComplaintSupportContract.WHATSAPP_COMPLAINT_URL),
        )
        val canResolve = runCatching {
            waIntent.resolveActivity(context.packageManager) != null
        }.getOrDefault(false)
        if (!canResolve) {
            errorMessage = whatsAppOpenErrorMsg
            return
        }
        runCatching {
            context.startActivity(waIntent)
        }.onFailure {
            errorMessage = whatsAppOpenErrorMsg
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.complaint_section_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("help_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.privacy_back_desc),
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
                // Error Banner (shown when WhatsApp/Email fails to open or validation error occurs)
                item {
                    AnimatedVisibility(visible = errorMessage != null) {
                        errorMessage?.let { msg ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("help_error_banner"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = stringResource(R.string.complaint_error_title),
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.complaint_error_title),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                        )
                                        Text(
                                            text = msg,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                        )
                                    }
                                    IconButton(
                                        onClick = { errorMessage = null },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("help_error_dismiss_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.complaint_error_dismiss),
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Helpful status / clipboard notice banner
                item {
                    AnimatedVisibility(visible = statusMessage != null) {
                        statusMessage?.let { info ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("help_status_banner"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = info,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = { statusMessage = null },
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.complaint_error_dismiss),
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Hero Support Banner
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SupportAgent,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.help_hero_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.complaint_section_sub),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = stringResource(R.string.help_hero_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Write Complaint Details, Preview, & Direct Complaint Options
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
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ReportProblem,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = stringResource(R.string.help_category_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                categories.forEachIndexed { index, label ->
                                    FilterChip(
                                        selected = selectedCategoryIndex == index,
                                        onClick = { selectedCategoryIndex = index },
                                        label = { Text(label) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("help_category_chip_$index"),
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = issueText,
                                onValueChange = {
                                    issueText = it
                                    if (errorMessage != null) errorMessage = null
                                },
                                label = { Text(stringResource(R.string.complaint_input_label)) },
                                placeholder = { Text(stringResource(R.string.complaint_input_hint)) },
                                minLines = 4,
                                maxLines = 8,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("help_problem_input"),
                            )

                            // Live Preview Summary before sending
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                ),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.complaint_live_preview_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "${stringResource(R.string.complaint_preview_to_label)}: ${ComplaintSupportContract.SUPPORT_EMAIL}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "${stringResource(R.string.complaint_preview_subject_label)}: ${ComplaintSupportContract.COMPLAINT_EMAIL_SUBJECT}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Text(
                                        text = ComplaintSupportContract.formatEmailComplaintBody(issueText),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }

                            // Preview Before Sending Button
                            OutlinedButton(
                                onClick = {
                                    errorMessage = null
                                    showPreviewDialog = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("help_preview_complaint_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Preview,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.complaint_preview_btn))
                            }

                            // Direct WhatsApp Complaint Button
                            Button(
                                onClick = { launchWhatsAppComplaint() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = hudAccents.onlineEmerald,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("help_whatsapp_complaint_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Forum,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.complaint_whatsapp_btn))
                            }

                            // Direct Email Complaint Button
                            Button(
                                onClick = { launchEmailComplaint() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("help_email_complaint_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Email,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.complaint_email_btn))
                            }

                            // Ask Aarushi AI Button
                            OutlinedButton(
                                onClick = {
                                    val trimmed = issueText.trim()
                                    if (trimmed.isEmpty()) {
                                        errorMessage = emptyErrorMsg
                                    } else {
                                        val selectedTopic = categories.getOrElse(selectedCategoryIndex) { "" }
                                        onAskArushi("$selectedTopic: $trimmed")
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("help_ask_arushi_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.help_ask_arushi_btn))
                            }
                        }
                    }
                }

                // WhatsApp Community Support Card
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, hudAccents.onlineEmerald.copy(alpha = 0.55f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Forum,
                                    contentDescription = null,
                                    tint = hudAccents.onlineEmerald,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = stringResource(R.string.help_whatsapp_card_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = stringResource(R.string.help_whatsapp_card_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = {
                                    errorMessage = null
                                    val waIntent = Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse(PrivacyPolicyContent.WHATSAPP_SUPPORT_URL),
                                    )
                                    val canResolve = runCatching {
                                        waIntent.resolveActivity(context.packageManager) != null
                                    }.getOrDefault(false)
                                    if (!canResolve) {
                                        errorMessage = whatsAppOpenErrorMsg
                                    } else {
                                        runCatching { context.startActivity(waIntent) }
                                            .onFailure { errorMessage = whatsAppOpenErrorMsg }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("help_whatsapp_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Forum,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.help_whatsapp_join_btn))
                            }
                        }
                    }
                }

                // Privacy & Permissions Shortcuts + Developer Credit Footer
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
                            Text(
                                text = stringResource(R.string.help_quick_links_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${stringResource(R.string.privacy_dev_label)}: Ashish Patel · ${ComplaintSupportContract.SUPPORT_EMAIL}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = onOpenPrivacyPolicy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("help_open_privacy_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.privacy_open_btn))
                            }
                            OutlinedButton(
                                onClick = {
                                    val permIntent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null),
                                    ).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    runCatching { context.startActivity(permIntent) }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("help_open_permissions_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SettingsApplications,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.privacy_permissions_btn))
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                text = stringResource(R.string.complaint_created_by_footer),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("help_created_by_footer"),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPreviewDialog) {
        val preview = ComplaintSupportContract.buildPreview(
            channel = previewChannel,
            complaintText = issueText,
        )
        ComplaintPreviewDialog(
            previewChannel = previewChannel,
            isComplaintEmpty = issueText.trim().isEmpty(),
            destinationLabel = preview.destinationLabel,
            subject = preview.subject,
            formattedMessage = preview.formattedMessage,
            onSelectChannel = { previewChannelName = it.name },
            onCopyMessage = {
                copyToClipboard("AARUSHI Complaint", preview.formattedMessage)
                statusMessage = copiedNoticeMsg
            },
            onDismiss = { showPreviewDialog = false },
            onConfirmSend = {
                showPreviewDialog = false
                when (previewChannel) {
                    ComplaintChannel.EMAIL -> launchEmailComplaint()
                    ComplaintChannel.WHATSAPP -> launchWhatsAppComplaint()
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComplaintPreviewDialog(
    previewChannel: ComplaintChannel,
    isComplaintEmpty: Boolean,
    destinationLabel: String,
    subject: String?,
    formattedMessage: String,
    onSelectChannel: (ComplaintChannel) -> Unit,
    onCopyMessage: () -> Unit,
    onDismiss: () -> Unit,
    onConfirmSend: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.complaint_preview_dialog_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.complaint_preview_dialog_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = previewChannel == ComplaintChannel.EMAIL,
                        onClick = { onSelectChannel(ComplaintChannel.EMAIL) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("preview_channel_email_tab"),
                    ) {
                        Text(stringResource(R.string.complaint_preview_channel_email))
                    }
                    SegmentedButton(
                        selected = previewChannel == ComplaintChannel.WHATSAPP,
                        onClick = { onSelectChannel(ComplaintChannel.WHATSAPP) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("preview_channel_whatsapp_tab"),
                    ) {
                        Text(stringResource(R.string.complaint_preview_channel_whatsapp))
                    }
                }

                if (isComplaintEmpty) {
                    Text(
                        text = stringResource(R.string.complaint_empty_preview_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val destTitle = if (previewChannel == ComplaintChannel.EMAIL) {
                            stringResource(R.string.complaint_preview_to_label)
                        } else {
                            stringResource(R.string.complaint_preview_link_label)
                        }
                        Text(
                            text = "$destTitle:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = destinationLabel,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        if (subject != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                text = "${stringResource(R.string.complaint_preview_subject_label)}:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = subject,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "${stringResource(R.string.complaint_preview_message_label)}:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formattedMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                OutlinedButton(
                    onClick = onCopyMessage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("preview_copy_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.complaint_preview_copy_btn))
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("preview_edit_button"),
            ) {
                Text(stringResource(R.string.complaint_preview_edit_btn))
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmSend,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("preview_confirm_send_button"),
            ) {
                Text(
                    if (previewChannel == ComplaintChannel.EMAIL) {
                        stringResource(R.string.complaint_preview_confirm_email_btn)
                    } else {
                        stringResource(R.string.complaint_preview_confirm_whatsapp_btn)
                    },
                )
            }
        },
    )
}
