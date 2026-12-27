package com.example.ui.components

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MessageRole
import com.example.data.local.ResponseSource
import com.example.device.DeviceTelemetry
import com.example.ui.theme.LocalHudAccents
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TelemetryStrip(
    telemetry: DeviceTelemetry,
    isGeminiLive: Boolean,
    modifier: Modifier = Modifier,
    isBiometricArmed: Boolean = false,
    isBiometricUnlocked: Boolean = false,
    unlockRemainingLabel: String? = null,
    onSecurityChipTapped: (() -> Unit)? = null,
) {
    val hudAccents = LocalHudAccents.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TelemetryChip(
            icon = Icons.Rounded.BatteryChargingFull,
            label = "${telemetry.batteryPercent}%",
            tint = if (telemetry.batteryPercent > 20) hudAccents.onlineEmerald else hudAccents.alertCoral,
        )
        TelemetryChip(
            icon = Icons.Rounded.Wifi,
            label = telemetry.networkLabel,
            tint = MaterialTheme.colorScheme.primary,
        )
        if (isBiometricArmed && onSecurityChipTapped != null) {
            val secColor = if (isBiometricUnlocked) hudAccents.onlineEmerald else hudAccents.processingAmber
            val secLabel = if (isBiometricUnlocked) {
                if (unlockRemainingLabel != null) {
                    stringResource(R.string.bio_hud_unlocked_pill, unlockRemainingLabel)
                } else {
                    stringResource(R.string.bio_hud_unlocked_sticky)
                }
            } else {
                stringResource(R.string.bio_hud_locked_pill)
            }
            Surface(
                onClick = onSecurityChipTapped,
                shape = RoundedCornerShape(10.dp),
                color = secColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, secColor.copy(alpha = 0.55f)),
                modifier = Modifier.testTag("hud_biometric_status_chip"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = if (isBiometricUnlocked) Icons.Rounded.VerifiedUser else Icons.Rounded.Lock,
                        contentDescription = secLabel,
                        tint = secColor,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = secLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = secColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        if (isGeminiLive) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
            ) {
                Text(
                    text = stringResource(R.string.gemini_live_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun TelemetryChip(
    icon: ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun StreamingReplyCard(
    text: String,
    modifier: Modifier = Modifier,
    assistantName: String = "Arushi",
) {
    val hudAccents = LocalHudAccents.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = assistantName.uppercase(Locale.getDefault()),
                    style = MaterialTheme.typography.labelMedium,
                    color = hudAccents.onlineEmerald,
                    maxLines = 1,
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = "STREAMING",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun MessageCard(
    message: ChatMessageEntity,
    onReplayVoice: (String) -> Unit,
    modifier: Modifier = Modifier,
    isCurrentlySpeaking: Boolean = false,
    showFullTimestamp: Boolean = false,
    highlightQuery: String = "",
    onRerunCommand: ((String) -> Unit)? = null,
    assistantName: String = "Arushi",
) {
    val hudAccents = LocalHudAccents.current
    val isUser = message.role == MessageRole.USER
    val pattern = if (showFullTimestamp && !DateUtils.isToday(message.timestamp)) {
        "MMM d · HH:mm"
    } else {
        "HH:mm"
    }
    val timeString = SimpleDateFormat(pattern, Locale.getDefault()).format(Date(message.timestamp))

    val borderColor = when {
        isUser -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
        message.source == ResponseSource.SAMPLE_AI -> hudAccents.processingAmber.copy(alpha = 0.45f)
        else -> hudAccents.onlineEmerald.copy(alpha = 0.4f)
    }

    val containerColor = if (isUser) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    val highlightBackground = MaterialTheme.colorScheme.primary.copy(alpha = 0.26f)
    val highlightContent = MaterialTheme.colorScheme.primary
    val annotatedBody = remember(message.text, highlightQuery, highlightBackground, highlightContent) {
        buildHighlightedText(
            fullText = message.text,
            query = highlightQuery,
            highlightBg = highlightBackground,
            highlightFg = highlightContent,
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (isUser) "YOU" else assistantName.uppercase(Locale.getDefault()),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isUser) MaterialTheme.colorScheme.primary else hudAccents.onlineEmerald,
                        maxLines = 1,
                    )
                    if (!message.actionTag.isNullOrBlank()) {
                        val tagColor = when {
                            isUser -> MaterialTheme.colorScheme.primary
                            message.source == ResponseSource.SAMPLE_AI -> hudAccents.processingAmber
                            else -> MaterialTheme.colorScheme.primary
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = tagColor.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = message.actionTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = tagColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (showFullTimestamp && !isUser && message.responseTimeMs != null) {
                        Text(
                            text = "${message.responseTimeMs} ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = timeString,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (isUser && onRerunCommand != null) {
                        Spacer(modifier = Modifier.width(2.dp))
                        IconButton(
                            onClick = { onRerunCommand(message.text) },
                            modifier = Modifier
                                .size(36.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("rerun_command_button_${message.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay,
                                contentDescription = stringResource(R.string.rerun_command_desc),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (!isUser || showFullTimestamp) {
                        Spacer(modifier = Modifier.width(2.dp))
                        IconButton(
                            onClick = { onReplayVoice(message.text) },
                            modifier = Modifier
                                .size(36.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("replay_tts_button_${message.id}"),
                        ) {
                            Icon(
                                imageVector = if (isCurrentlySpeaking) {
                                    Icons.Rounded.StopCircle
                                } else {
                                    Icons.Outlined.VolumeUp
                                },
                                contentDescription = stringResource(
                                    if (isCurrentlySpeaking) R.string.stop_speaking_desc else R.string.replay_voice_desc
                                ),
                                tint = if (isCurrentlySpeaking) {
                                    hudAccents.onlineEmerald
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = annotatedBody,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private fun buildHighlightedText(
    fullText: String,
    query: String,
    highlightBg: Color,
    highlightFg: Color,
): AnnotatedString {
    val cleanQuery = query.trim()
    if (cleanQuery.isBlank()) return AnnotatedString(fullText)

    return buildAnnotatedString {
        append(fullText)
        var startIndex = 0
        while (startIndex < fullText.length) {
            val foundIndex = fullText.indexOf(cleanQuery, startIndex = startIndex, ignoreCase = true)
            if (foundIndex < 0) break
            addStyle(
                style = SpanStyle(
                    background = highlightBg,
                    color = highlightFg,
                    fontWeight = FontWeight.SemiBold,
                ),
                start = foundIndex,
                end = foundIndex + cleanQuery.length,
            )
            startIndex = foundIndex + cleanQuery.length
        }
    }
}

@Composable
fun CommandInputBar(
    inputText: String,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    isProcessing: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        tonalElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = onInputChange,
                placeholder = {
                    Text(
                        text = stringResource(R.string.input_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                    focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("command_text_input"),
            )
            FilledIconButton(
                onClick = onSend,
                enabled = inputText.isNotBlank() && !isProcessing,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("send_command_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = stringResource(R.string.send_command_desc),
                )
            }
        }
    }
}
