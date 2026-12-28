package com.example.ui.screens

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.auth.performSignOut
import com.example.data.cloud.AppEdition
import com.example.data.cloud.UserProfile
import com.example.ui.AccountRoomsActionState
import com.example.ui.CloudUiState
import com.example.ui.theme.LocalHudAccents
import com.google.firebase.auth.FirebaseUser

@Composable
fun AccountProfileScreen(
    profileState: CloudUiState<UserProfile?>,
    actionState: AccountRoomsActionState,
    onSaveProfile: (displayName: String, username: String, photoUrl: String?) -> Unit,
    onVerifyAccessKey: (String) -> Unit,
    onOpenVoiceRooms: () -> Unit,
    onBack: () -> Unit,
    hostActivity: Activity? = null,
    currentUser: FirebaseUser? = null,
    onSignedOut: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activityContext = hostActivity ?: context
    val scope = rememberCoroutineScope()
    val credentialManager = remember(activityContext) {
        runCatching { CredentialManager.create(activityContext) }.getOrNull()
    }
    val hudAccents = LocalHudAccents.current

    val profile = (profileState as? CloudUiState.Success)?.data
    val effectiveDisplayName = profile?.displayName?.takeIf { it.isNotBlank() }
        ?: currentUser?.displayName?.takeIf { it.isNotBlank() }
        ?: currentUser?.email?.substringBefore('@').orEmpty()
    val effectiveEmail = profile?.email?.takeIf { it.isNotBlank() }
        ?: currentUser?.email.orEmpty()
    val effectivePhotoUrl = profile?.photoUrl?.takeIf { it.isNotBlank() }
        ?: currentUser?.photoUrl?.toString()?.takeIf { it.isNotBlank() }

    var displayName by rememberSaveable(profile?.userId, currentUser?.uid) { mutableStateOf(effectiveDisplayName) }
    var username by rememberSaveable(profile?.userId, currentUser?.uid) { mutableStateOf(profile?.username.orEmpty()) }
    var accessKeyInput by rememberSaveable { mutableStateOf("") }
    var isSigningOut by remember { mutableStateOf(false) }

    LaunchedEffect(profile?.displayName, profile?.username, currentUser?.displayName) {
        if (displayName.isBlank() && effectiveDisplayName.isNotBlank()) {
            displayName = effectiveDisplayName
        }
        if (profile != null && username.isBlank()) {
            username = profile.username
        }
    }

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
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("account_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.privacy_back_desc),
                    )
                }
                Text(
                    text = stringResource(R.string.account_screen_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
            }

            if (actionState.statusMessage != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = hudAccents.onlineContainer,
                    border = BorderStroke(1.dp, hudAccents.onlineEmerald.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = actionState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = hudAccents.onlineEmerald,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (actionState.errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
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

            // Profile Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (!effectivePhotoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = effectivePhotoUrl,
                                contentDescription = stringResource(R.string.account_profile_section),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = stringResource(R.string.account_profile_section),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(56.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = effectiveDisplayName.ifBlank { stringResource(R.string.account_profile_section) },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (effectiveEmail.isNotBlank()) {
                                Text(
                                    text = "${stringResource(R.string.account_email_label)}: $effectiveEmail",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (currentUser != null) {
                                Text(
                                    text = stringResource(R.string.auth_verified_badge),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = hudAccents.onlineEmerald,
                                )
                            }
                        }
                    }

                    if (profileState is CloudUiState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                    } else {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it.take(80) },
                            label = { Text(stringResource(R.string.account_display_name_label)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_display_name_input"),
                        )
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it.take(32) },
                            label = { Text(stringResource(R.string.account_username_label)) },
                            singleLine = true,
                            prefix = { Text("@") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_username_input"),
                        )
                        Button(
                            onClick = { onSaveProfile(displayName, username, effectivePhotoUrl) },
                            enabled = !actionState.isBusy && displayName.isNotBlank() && username.trim().length >= 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("account_save_profile_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.account_save_profile_btn))
                        }
                    }
                }
            }

            // Edition & Access Key Card
            val isFull = profile?.parsedEdition == AppEdition.FULL && profile.accessVerified
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isFull) hudAccents.onlineEmerald.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier.fillMaxWidth(),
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
                            imageVector = if (isFull) Icons.Outlined.VerifiedUser else Icons.Outlined.Key,
                            contentDescription = null,
                            tint = if (isFull) hudAccents.onlineEmerald else MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.account_edition_section),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isFull) hudAccents.onlineContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    ) {
                        Text(
                            text = stringResource(
                                if (isFull) R.string.account_edition_full else R.string.account_edition_play,
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isFull) hudAccents.onlineEmerald else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                    Text(
                        text = stringResource(
                            if (isFull) R.string.account_edition_full_desc else R.string.account_edition_play_desc,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!isFull) {
                        OutlinedTextField(
                            value = accessKeyInput,
                            onValueChange = { accessKeyInput = it.take(64) },
                            label = { Text(stringResource(R.string.account_key_input_label)) },
                            placeholder = { Text(stringResource(R.string.account_key_input_hint)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_access_key_input"),
                        )
                        OutlinedButton(
                            onClick = { onVerifyAccessKey(accessKeyInput) },
                            enabled = !actionState.isBusy && accessKeyInput.trim().length >= 6,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("account_verify_key_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Key,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.account_verify_key_btn))
                        }
                    }
                }
            }

            // Voice Rooms Shortcut + Sign Out
            Button(
                onClick = onOpenVoiceRooms,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("account_open_voice_rooms_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Groups,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.account_open_rooms_btn))
            }

            OutlinedButton(
                onClick = {
                    isSigningOut = true
                    performSignOut(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = {
                            isSigningOut = false
                            onSignedOut()
                        },
                    )
                },
                enabled = !isSigningOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("account_sign_out_button"),
            ) {
                if (isSigningOut) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.auth_signing_out))
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.account_sign_out_btn))
                }
            }
        }
    }
}
