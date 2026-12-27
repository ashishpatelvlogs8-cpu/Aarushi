package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ChatMessageEntity
import com.example.data.local.HistoryExportFormat
import com.example.data.local.HistoryExporter
import com.example.data.local.HistoryFilterType
import com.example.data.local.HistoryTimeRange
import com.example.data.local.MemoryNoteEntity
import com.example.data.local.MessageRole
import com.example.ui.ArushiHudUiState
import com.example.ui.components.MessageCard
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val HistoryFilterOptions = listOf(
    Triple(HistoryFilterType.ALL, R.string.logs_filter_all, "history_filter_all"),
    Triple(HistoryFilterType.VOICE, R.string.logs_filter_voice, "history_filter_voice"),
    Triple(HistoryFilterType.TEXT, R.string.logs_filter_text, "history_filter_text"),
    Triple(HistoryFilterType.GEMINI, R.string.logs_filter_ai, "history_filter_gemini"),
    Triple(HistoryFilterType.DEVICE, R.string.logs_filter_device, "history_filter_device"),
)

private val HistoryTimeOptions = listOf(
    Triple(HistoryTimeRange.ALL_TIME, R.string.logs_time_all, "history_time_all"),
    Triple(HistoryTimeRange.TODAY, R.string.logs_time_today, "history_time_today"),
    Triple(HistoryTimeRange.LAST_7_DAYS, R.string.logs_time_week, "history_time_week"),
)

@Composable
fun LogsScreen(
    state: ArushiHudUiState,
    onSearchQueryChange: (String) -> Unit,
    onFilterTypeSelected: (HistoryFilterType) -> Unit,
    onTimeRangeSelected: (HistoryTimeRange) -> Unit,
    onToggleSortOrder: () -> Unit,
    onResetFilters: () -> Unit,
    onReplayVoice: (String) -> Unit,
    onRerunCommand: (String) -> Unit,
    onDeleteMessage: (Long) -> Unit,
    onClearHistory: () -> Unit,
    onSaveNote: (String, String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAddNoteDialog by rememberSaveable { mutableStateOf(false) }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    var showExportDialog by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    val historyListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val showJumpToTop by remember {
        derivedStateOf {
            selectedTab == 0 && historyListState.firstVisibleItemIndex > 2
        }
    }

    val commandCount = remember(state.messages) {
        state.messages.count { it.role == MessageRole.USER }
    }
    val replyCount = remember(state.messages) {
        state.messages.count { it.role == MessageRole.ARUSHI }
    }

    val criteria = state.historyCriteria
    val filteredMessages = state.filteredMessages
    val hasActiveFilter = criteria.query.isNotBlank() ||
        criteria.filterType != HistoryFilterType.ALL ||
        criteria.timeRange != HistoryTimeRange.ALL_TIME ||
        criteria.oldestFirst

    val filteredNotes = remember(state.notes, criteria.query) {
        state.notes.filter {
            criteria.query.isBlank() ||
                it.title.contains(criteria.query, ignoreCase = true) ||
                it.content.contains(criteria.query, ignoreCase = true)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.logs_screen_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (selectedTab == 0 && state.messages.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = { showExportDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("export_history_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.export_history_desc),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(text = stringResource(R.string.export_history_btn))
                        }
                        TextButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clear_history_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.clear_history),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("logs_tab_history"),
                ) {
                    Text("${stringResource(R.string.logs_tab_history)} (${state.messages.size})")
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("logs_tab_notes"),
                ) {
                    Text("${stringResource(R.string.logs_tab_notes)} (${state.notes.size})")
                }
            }

            if (selectedTab == 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Storage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (hasActiveFilter) {
                                    stringResource(
                                        R.string.logs_matches_count,
                                        filteredMessages.size,
                                        state.messages.size,
                                    )
                                } else {
                                    stringResource(R.string.logs_summary_format, commandCount, replyCount)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (hasActiveFilter) {
                            TextButton(
                                onClick = onResetFilters,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("logs_reset_filters_top_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.RestartAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(stringResource(R.string.logs_reset_filters))
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = criteria.query,
                onValueChange = onSearchQueryChange,
                placeholder = { Text(stringResource(R.string.logs_search_hint)) },
                leadingIcon = {
                    Icon(imageVector = Icons.Outlined.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (criteria.query.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("logs_clear_search_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.logs_clear_search_desc),
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("logs_search_input"),
            )

            if (selectedTab == 0) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(HistoryFilterOptions, key = { it.first.name }) { (filterType, labelRes, tag) ->
                        FilterChip(
                            selected = criteria.filterType == filterType,
                            onClick = { onFilterTypeSelected(filterType) },
                            label = { Text(stringResource(labelRes)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag(tag),
                        )
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(HistoryTimeOptions, key = { it.first.name }) { (timeRange, labelRes, tag) ->
                        FilterChip(
                            selected = criteria.timeRange == timeRange,
                            onClick = { onTimeRangeSelected(timeRange) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Schedule,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(stringResource(labelRes)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag(tag),
                        )
                    }
                    item(key = "sort_order") {
                        FilterChip(
                            selected = criteria.oldestFirst,
                            onClick = onToggleSortOrder,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.SwapVert,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = {
                                Text(
                                    stringResource(
                                        if (criteria.oldestFirst) R.string.logs_sort_oldest else R.string.logs_sort_newest
                                    )
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("history_sort_toggle"),
                        )
                    }
                }

                if (filteredMessages.isEmpty()) {
                    val emptyMessage = if (state.messages.isEmpty()) {
                        stringResource(R.string.logs_empty_history)
                    } else {
                        stringResource(R.string.logs_no_matches)
                    }
                    EmptyLogsCard(
                        icon = Icons.Outlined.Forum,
                        text = emptyMessage,
                        actionLabel = if (state.messages.isNotEmpty() && hasActiveFilter) {
                            stringResource(R.string.logs_reset_filters)
                        } else null,
                        onActionClick = if (state.messages.isNotEmpty() && hasActiveFilter) {
                            onResetFilters
                        } else null,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LazyColumn(
                        state = historyListState,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("logs_history_list"),
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(filteredMessages, key = { it.id }) { msg ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                val isSpeakingThis = state.voiceState.isSpeaking &&
                                    state.voiceState.activeSpeakingText == msg.text
                                MessageCard(
                                    message = msg,
                                    onReplayVoice = onReplayVoice,
                                    isCurrentlySpeaking = isSpeakingThis,
                                    showFullTimestamp = true,
                                    highlightQuery = criteria.query,
                                    onRerunCommand = onRerunCommand,
                                    assistantName = state.preferences.assistantName,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { onDeleteMessage(msg.id) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("delete_message_${msg.id}"),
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
            } else {
                if (filteredNotes.isEmpty()) {
                    EmptyLogsCard(
                        icon = Icons.Outlined.BookmarkBorder,
                        text = stringResource(R.string.logs_empty_notes),
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("logs_notes_list"),
                        contentPadding = PaddingValues(bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(filteredNotes, key = { it.id }) { note ->
                            val spokenNoteText = "${note.title}. ${note.content}"
                            val isSpeakingNote = state.voiceState.isSpeaking &&
                                state.voiceState.activeSpeakingText == spokenNoteText
                            MemoryNoteCard(
                                note = note,
                                isCurrentlySpeaking = isSpeakingNote,
                                onReadAloud = { onReplayVoice(spokenNoteText) },
                                onDelete = { onDeleteNote(note.id) },
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showJumpToTop,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
        ) {
            SmallFloatingActionButton(
                onClick = {
                    coroutineScope.launch {
                        historyListState.animateScrollToItem(0)
                    }
                },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("scroll_latest_history_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = stringResource(R.string.logs_scroll_top),
                )
            }
        }

        if (selectedTab == 1) {
            FloatingActionButton(
                onClick = { showAddNoteDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("add_note_fab"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.add_note),
                )
            }
        }
    }

    if (showAddNoteDialog) {
        AddNoteDialog(
            onDismiss = { showAddNoteDialog = false },
            onSave = { title, content ->
                onSaveNote(title, content)
                showAddNoteDialog = false
            },
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.clear_dialog_title)) },
            text = { Text(stringResource(R.string.clear_dialog_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        onClearHistory()
                        showClearDialog = false
                    },
                    modifier = Modifier.testTag("confirm_clear_history"),
                ) {
                    Text(stringResource(R.string.clear_history))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showExportDialog) {
        ExportHistoryDialog(
            allMessages = state.messages,
            filteredMessages = filteredMessages,
            onDismiss = { showExportDialog = false },
            onExportFormatSelected = { targetMessages, format ->
                showExportDialog = false
                coroutineScope.launch {
                    HistoryExporter.exportAndShare(
                        context = context,
                        messages = targetMessages,
                        format = format,
                    ).onFailure {
                        Toast.makeText(
                            context,
                            context.getString(R.string.export_failed_msg),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
        )
    }
}

@Composable
private fun ExportHistoryDialog(
    allMessages: List<ChatMessageEntity>,
    filteredMessages: List<ChatMessageEntity>,
    onDismiss: () -> Unit,
    onExportFormatSelected: (List<ChatMessageEntity>, HistoryExportFormat) -> Unit,
) {
    val hasDistinctFilter = filteredMessages.isNotEmpty() && filteredMessages.size != allMessages.size
    var exportFilteredOnly by rememberSaveable(hasDistinctFilter) { mutableStateOf(false) }
    val targetMessages = if (hasDistinctFilter && exportFilteredOnly) filteredMessages else allMessages

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.export_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.export_dialog_subtitle, targetMessages.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (hasDistinctFilter) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !exportFilteredOnly,
                            onClick = { exportFilteredOnly = false },
                            label = { Text(stringResource(R.string.export_scope_all, allMessages.size)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("export_scope_all_chip"),
                        )
                        FilterChip(
                            selected = exportFilteredOnly,
                            onClick = { exportFilteredOnly = true },
                            label = { Text(stringResource(R.string.export_scope_filtered, filteredMessages.size)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("export_scope_filtered_chip"),
                        )
                    }
                }

                Button(
                    onClick = { onExportFormatSelected(targetMessages, HistoryExportFormat.JSON) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("export_format_json_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DataObject,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(stringResource(R.string.export_json_btn))
                }

                OutlinedButton(
                    onClick = { onExportFormatSelected(targetMessages, HistoryExportFormat.TEXT) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("export_format_txt_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(stringResource(R.string.export_text_btn))
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun EmptyLogsCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onActionClick != null) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onActionClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("empty_logs_reset_filters_button"),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
private fun MemoryNoteCard(
    note: MemoryNoteEntity,
    isCurrentlySpeaking: Boolean,
    onReadAloud: () -> Unit,
    onDelete: () -> Unit,
) {
    val dateLabel = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(note.timestamp))
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = note.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${note.category.uppercase()} · $dateLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Row {
                    TextButton(
                        onClick = onReadAloud,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("read_note_${note.id}"),
                    ) {
                        Text(stringResource(if (isCurrentlySpeaking) R.string.note_stop else R.string.note_speak))
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_note_${note.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.delete_desc),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = note.content,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun AddNoteDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var content by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_note)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.note_title_hint)) },
                    singleLine = true,
                    modifier = Modifier.testTag("note_title_input"),
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(stringResource(R.string.note_content_hint)) },
                    minLines = 3,
                    modifier = Modifier.testTag("note_content_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, content) },
                enabled = content.isNotBlank(),
                modifier = Modifier.testTag("save_note_button"),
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
