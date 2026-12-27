package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.SentimentVerySatisfied
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.preferences.AppLanguage
import com.example.device.EntertainmentKind
import com.example.entertainment.CreativeCategory
import com.example.entertainment.CreativeEntertainmentCatalog
import com.example.entertainment.CreativeEntry
import com.example.ui.CreativeStudioUiState
import com.example.ui.theme.LocalHudAccents
import com.example.voice.VoiceEngineState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreativeStudioScreen(
    studioState: CreativeStudioUiState,
    voiceState: VoiceEngineState,
    onSelectKind: (EntertainmentKind) -> Unit,
    onSelectCategory: (CreativeCategory) -> Unit,
    onSelectContentLanguage: (AppLanguage) -> Unit,
    onCustomTopicChange: (String) -> Unit,
    onGenerateWithAi: () -> Unit,
    onNextPreloaded: () -> Unit,
    onSelectEntry: (CreativeEntry) -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onSaveEntryToNotes: (CreativeEntry) -> Unit,
    onDismissNotice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val hudAccents = LocalHudAccents.current
    var localCopyBanner by rememberSaveable { mutableStateOf<String?>(null) }

    val categories = remember(studioState.selectedKind) {
        CreativeEntertainmentCatalog.categoriesFor(studioState.selectedKind)
    }
    val preloadedList = remember(
        studioState.selectedKind,
        studioState.selectedCategory,
        studioState.contentLanguage,
    ) {
        CreativeEntertainmentCatalog.entriesFor(
            kind = studioState.selectedKind,
            category = studioState.selectedCategory,
            language = studioState.contentLanguage,
        )
    }

    val copiedTextMsg = stringResource(R.string.creative_copied_msg)
    val shareTitle = stringResource(R.string.creative_share_chooser)

    fun copyContent(entry: CreativeEntry) {
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText(entry.title, entry.content))
        }
        localCopyBanner = copiedTextMsg
    }

    fun shareContent(entry: CreativeEntry) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, entry.title)
            putExtra(Intent.EXTRA_TEXT, "${entry.title}\n\n${entry.content}\n\n— AARUSHI App")
        }
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, shareTitle))
        }
    }

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.background,
        ),
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundBrush),
        contentAlignment = Alignment.TopCenter,
    ) {
        val horizontalPad = if (maxWidth >= 700.dp) 24.dp else 16.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header + Content Language Toggle
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.creative_screen_title),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = stringResource(R.string.creative_screen_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Bilingual Content Switcher (Hindi / English)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = studioState.contentLanguage == AppLanguage.HINDI,
                            onClick = { onSelectContentLanguage(AppLanguage.HINDI) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("creative_lang_hindi"),
                        ) {
                            Text(stringResource(R.string.creative_lang_hindi))
                        }
                        SegmentedButton(
                            selected = studioState.contentLanguage == AppLanguage.ENGLISH,
                            onClick = { onSelectContentLanguage(AppLanguage.ENGLISH) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("creative_lang_english"),
                        ) {
                            Text(stringResource(R.string.creative_lang_english))
                        }
                    }

                    // Kind Switcher (Shayari / Stories / Jokes)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = studioState.selectedKind == EntertainmentKind.SHAYARI,
                            onClick = { onSelectKind(EntertainmentKind.SHAYARI) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.FormatQuote,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("creative_kind_shayari"),
                        ) {
                            Text(
                                text = stringResource(R.string.creative_type_shayari),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        SegmentedButton(
                            selected = studioState.selectedKind == EntertainmentKind.STORY,
                            onClick = { onSelectKind(EntertainmentKind.STORY) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                            icon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("creative_kind_story"),
                        ) {
                            Text(
                                text = stringResource(R.string.creative_type_story),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        SegmentedButton(
                            selected = studioState.selectedKind == EntertainmentKind.JOKE,
                            onClick = { onSelectKind(EntertainmentKind.JOKE) },
                            shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.SentimentVerySatisfied,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("creative_kind_joke"),
                        ) {
                            Text(
                                text = stringResource(R.string.creative_type_joke),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Status / Feedback Banner
            item {
                val activeBanner = localCopyBanner ?: studioState.statusNotice
                AnimatedVisibility(visible = activeBanner != null) {
                    activeBanner?.let { msg ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("creative_status_banner"),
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
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        localCopyBanner = null
                                        onDismissNotice()
                                    },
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

            // Pre-Loaded Categories + Generator Controls Card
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
                        Text(
                            text = stringResource(R.string.creative_categories_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            categories.forEach { cat ->
                                FilterChip(
                                    selected = studioState.selectedCategory == cat,
                                    onClick = { onSelectCategory(cat) },
                                    label = { Text(cat.labelFor(studioState.contentLanguage)) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("creative_cat_${cat.id}"),
                                )
                            }
                        }

                        OutlinedTextField(
                            value = studioState.customTopic,
                            onValueChange = onCustomTopicChange,
                            label = { Text(stringResource(R.string.creative_topic_label)) },
                            placeholder = { Text(stringResource(R.string.creative_topic_hint)) },
                            singleLine = true,
                            trailingIcon = {
                                if (studioState.customTopic.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onCustomTopicChange("") },
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.logs_clear_search_desc),
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("creative_topic_input"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.creative_auto_speak_label),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.creative_auto_speak_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = studioState.autoSpeakGenerated,
                                onCheckedChange = { onToggleAutoSpeak() },
                                modifier = Modifier.testTag("creative_auto_speak_switch"),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = onGenerateWithAi,
                                enabled = !studioState.isGenerating,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("creative_generate_ai_button"),
                            ) {
                                if (studioState.isGenerating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (studioState.isGenerating) {
                                        stringResource(R.string.creative_generating_btn)
                                    } else {
                                        stringResource(R.string.creative_generate_ai_btn)
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            OutlinedButton(
                                onClick = onNextPreloaded,
                                enabled = !studioState.isGenerating,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("creative_next_preset_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shuffle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.creative_next_preloaded_btn),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Featured Spotlight Card (Streaming AI or Selected Entry)
            item {
                val activeEntry = studioState.activeEntry
                val streamingText = studioState.streamingText
                val displayedText = streamingText?.takeIf { it.isNotBlank() }
                    ?: activeEntry?.content.orEmpty()
                val isSpeakingThis = activeEntry != null &&
                    voiceState.isSpeaking &&
                    voiceState.activeSpeakingText == activeEntry.content

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (activeEntry?.isAiGenerated == true) {
                            hudAccents.arcGlow.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("creative_spotlight_card"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val badgeText = when {
                                studioState.isGenerating -> stringResource(R.string.creative_badge_generating)
                                activeEntry?.isAiGenerated == true -> stringResource(R.string.creative_badge_ai)
                                else -> stringResource(R.string.creative_badge_preloaded)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (activeEntry?.isAiGenerated == true) {
                                    hudAccents.arcGlow.copy(alpha = 0.18f)
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                            ) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (activeEntry?.isAiGenerated == true) {
                                        hudAccents.arcGlow
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }

                            Text(
                                text = "${studioState.selectedCategory.labelFor(studioState.contentLanguage)} · ${
                                    if (studioState.contentLanguage == AppLanguage.HINDI) "हिन्दी" else "EN"
                                }",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (!studioState.isGenerating && activeEntry != null) {
                            Text(
                                text = activeEntry.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        Text(
                            text = if (displayedText.isBlank() && studioState.isGenerating) {
                                stringResource(R.string.creative_generating_placeholder)
                            } else {
                                displayedText
                            },
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 16.sp,
                                lineHeight = 25.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        if (!studioState.isGenerating && activeEntry != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (isSpeakingThis) {
                                            onStopSpeaking()
                                        } else {
                                            onSpeakText(activeEntry.content)
                                        }
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("creative_speak_button"),
                                ) {
                                    Icon(
                                        imageVector = if (isSpeakingThis) {
                                            Icons.Outlined.StopCircle
                                        } else {
                                            Icons.Outlined.RecordVoiceOver
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (isSpeakingThis) {
                                            stringResource(R.string.note_stop)
                                        } else {
                                            stringResource(R.string.note_speak)
                                        },
                                    )
                                }

                                OutlinedButton(
                                    onClick = { copyContent(activeEntry) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("creative_copy_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.creative_copy_btn))
                                }

                                OutlinedButton(
                                    onClick = { shareContent(activeEntry) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("creative_share_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.creative_share_btn))
                                }

                                OutlinedButton(
                                    onClick = { onSaveEntryToNotes(activeEntry) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("creative_save_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.BookmarkAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.creative_save_btn))
                                }
                            }
                        }
                    }
                }
            }

            // Pre-Loaded Category Collection Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(
                            R.string.creative_library_header,
                            studioState.selectedCategory.labelFor(studioState.contentLanguage),
                            preloadedList.size,
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            // Pre-Loaded Category Cards
            items(preloadedList, key = { it.id }) { entry ->
                val isSelected = studioState.activeEntry?.id == entry.id
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectEntry(entry) }
                        .testTag("creative_item_${entry.id}"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { onSpeakText(entry.content) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.RecordVoiceOver,
                                    contentDescription = stringResource(R.string.replay_voice_desc),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Text(
                            text = entry.content,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
