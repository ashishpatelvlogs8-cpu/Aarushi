package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.cloud.VoiceRoom
import com.example.data.cloud.VoiceRoomParticipant
import com.example.ui.AccountRoomsActionState
import com.example.ui.CloudUiState
import com.example.ui.theme.LocalHudAccents

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceRoomsScreen(
    currentUserId: String,
    openRoomsState: CloudUiState<List<VoiceRoom>>,
    participantsState: CloudUiState<List<VoiceRoomParticipant>>,
    actionState: AccountRoomsActionState,
    onCreateRoom: (title: String, description: String?, maxMembers: Int) -> Unit,
    onJoinRoom: (String) -> Unit,
    onJoinByCode: (String) -> Unit,
    onSetMicMuted: (muted: Boolean, hasMicPermission: Boolean) -> Unit,
    onLeaveRoom: () -> Unit,
    onCloseRoom: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val hudAccents = LocalHudAccents.current
    var showCreateSheet by rememberSaveable { mutableStateOf(false) }
    var codeInput by rememberSaveable { mutableStateOf("") }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onSetMicMuted(false, true)
        }
    }

    BackHandler(enabled = actionState.activeRoomId != null) {
        onLeaveRoom()
    }

    val openRooms = (openRoomsState as? CloudUiState.Success)?.data.orEmpty()
    val activeRoom = actionState.activeRoomId?.let { id -> openRooms.firstOrNull { it.id == id } }
    val participants = (participantsState as? CloudUiState.Success)?.data.orEmpty()

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.background,
        ),
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundBrush),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    IconButton(
                        onClick = {
                            if (actionState.activeRoomId != null) onLeaveRoom() else onBack()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("voice_rooms_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.privacy_back_desc),
                        )
                    }
                    Text(
                        text = activeRoom?.title ?: stringResource(R.string.voice_rooms_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (actionState.activeRoomId == null) {
                    Button(
                        onClick = { showCreateSheet = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("voice_rooms_create_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.voice_rooms_create_btn))
                    }
                }
            }

            // No-recording privacy banner
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = hudAccents.onlineContainer,
                border = BorderStroke(1.dp, hudAccents.onlineEmerald.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = hudAccents.onlineEmerald,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.voice_rooms_no_record_banner),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = hudAccents.onlineEmerald,
                        )
                    }
                    Text(
                        text = stringResource(R.string.voice_rooms_media_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (actionState.errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = actionState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (actionState.activeRoomId != null) {
                // Active Room Stage
                if (activeRoom != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.voice_rooms_room_code_fmt, activeRoom.roomCode),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(
                                    R.string.voice_rooms_members_fmt,
                                    participants.size,
                                    activeRoom.maxMembers.toInt(),
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    items(participants, key = { it.userId }) { member ->
                        ParticipantTile(
                            participant = member,
                            isMe = member.userId == currentUserId,
                            isHost = activeRoom?.hostUid == member.userId,
                            liveLevelOverride = if (member.userId == currentUserId) actionState.localAudioLevel else null,
                        )
                    }
                }

                // Bottom Live Audio Controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            if (actionState.isMicMuted) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO,
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    onSetMicMuted(false, true)
                                } else {
                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            } else {
                                onSetMicMuted(true, true)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("voice_rooms_mic_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (actionState.isMicMuted) Icons.Outlined.MicOff else Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            stringResource(
                                if (actionState.isMicMuted) R.string.voice_rooms_unmute_btn else R.string.voice_rooms_mute_btn,
                            ),
                        )
                    }

                    OutlinedButton(
                        onClick = onLeaveRoom,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("voice_rooms_leave_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.voice_rooms_leave_btn))
                    }

                    if (activeRoom != null && activeRoom.hostUid == currentUserId) {
                        OutlinedButton(
                            onClick = { onCloseRoom(activeRoom.id) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("voice_rooms_close_button"),
                        ) {
                            Text(stringResource(R.string.voice_rooms_close_btn))
                        }
                    }
                }
            } else {
                // Join by Code Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it.uppercase().take(12) },
                        label = { Text(stringResource(R.string.voice_rooms_code_label)) },
                        placeholder = { Text(stringResource(R.string.voice_rooms_code_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_rooms_code_input"),
                    )
                    Button(
                        onClick = { onJoinByCode(codeInput) },
                        enabled = codeInput.trim().length >= 4 && !actionState.isBusy,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("voice_rooms_join_code_button"),
                    ) {
                        Text(stringResource(R.string.voice_rooms_join_btn))
                    }
                }

                Text(
                    text = stringResource(R.string.voice_rooms_open_heading),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                )

                when (openRoomsState) {
                    is CloudUiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    is CloudUiState.Error -> {
                        Text(
                            text = openRoomsState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    is CloudUiState.Success -> {
                        if (openRooms.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Groups,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(40.dp),
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.voice_rooms_empty_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.voice_rooms_empty_body),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 12.dp),
                            ) {
                                items(openRooms, key = { it.id }) { room ->
                                    VoiceRoomCard(
                                        room = room,
                                        onJoin = { onJoinRoom(room.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var title by rememberSaveable { mutableStateOf("") }
        var description by rememberSaveable { mutableStateOf("") }
        var maxMembers by rememberSaveable { mutableIntStateOf(8) }

        ModalBottomSheet(
            onDismissRequest = { showCreateSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.voice_rooms_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text(stringResource(R.string.voice_rooms_title_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_rooms_title_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(240) },
                    label = { Text(stringResource(R.string.voice_rooms_desc_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.voice_rooms_max_label, maxMembers),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { maxMembers = (maxMembers - 2).coerceAtLeast(2) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(imageVector = Icons.Rounded.Remove, contentDescription = "-")
                        }
                        IconButton(
                            onClick = { maxMembers = (maxMembers + 2).coerceAtMost(50) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(imageVector = Icons.Rounded.Add, contentDescription = "+")
                        }
                    }
                }
                Button(
                    onClick = {
                        onCreateRoom(title, description.ifBlank { null }, maxMembers)
                        showCreateSheet = false
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("voice_rooms_start_button"),
                ) {
                    Text(stringResource(R.string.voice_rooms_start_btn))
                }
            }
        }
    }
}

@Composable
private fun VoiceRoomCard(
    room: VoiceRoom,
    onJoin: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_room_card_${room.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = room.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!room.description.isNullOrBlank()) {
                    Text(
                        text = room.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "${stringResource(R.string.voice_rooms_room_code_fmt, room.roomCode)} · ${
                        stringResource(R.string.voice_rooms_members_fmt, room.memberCount.toInt(), room.maxMembers.toInt())
                    }",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Button(
                onClick = onJoin,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("voice_room_join_${room.id}"),
            ) {
                Text(stringResource(R.string.voice_rooms_join_btn))
            }
        }
    }
}

@Composable
private fun ParticipantTile(
    participant: VoiceRoomParticipant,
    isMe: Boolean,
    isHost: Boolean,
    liveLevelOverride: Double?,
) {
    val hudAccents = LocalHudAccents.current
    val effectiveLevel = (liveLevelOverride ?: participant.audioLevel).coerceIn(0.0, 1.0).toFloat()
    val isSpeakingNow = !participant.muted && (participant.speaking || effectiveLevel >= 0.14f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = if (isSpeakingNow) 1.5.dp else 1.dp,
            color = if (isSpeakingNow) hudAccents.onlineEmerald else MaterialTheme.colorScheme.outline,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (!participant.photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = participant.photoUrl,
                        contentDescription = participant.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AccountCircle,
                        contentDescription = participant.displayName,
                        tint = if (isSpeakingNow) hudAccents.onlineEmerald else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = participant.displayName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isMe) {
                            Text(
                                text = stringResource(R.string.voice_rooms_you_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (isHost) {
                            Text(
                                text = stringResource(R.string.voice_rooms_host_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = hudAccents.onlineEmerald,
                            )
                        }
                    }
                    Text(
                        text = "@${participant.username}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Icon(
                    imageVector = if (participant.muted) Icons.Outlined.MicOff else Icons.Rounded.Mic,
                    contentDescription = stringResource(
                        if (participant.muted) R.string.voice_rooms_muted else R.string.voice_rooms_speaking,
                    ),
                    tint = if (participant.muted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        hudAccents.onlineEmerald
                    },
                )
            }

            if (!participant.muted) {
                LinearProgressIndicator(
                    progress = { effectiveLevel },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = hudAccents.onlineEmerald,
                    trackColor = MaterialTheme.colorScheme.surface,
                )
            }
        }
    }
}
