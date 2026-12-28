package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cloud.AppEdition
import com.example.data.cloud.CloudAccountRepository
import com.example.data.cloud.UserProfile
import com.example.data.cloud.VoiceRoom
import com.example.data.cloud.VoiceRoomParticipant
import com.example.data.cloud.VoiceRoomRepository
import com.example.voice.LiveAudioLevelMonitor
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.abs

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

data class AccountRoomsActionState(
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val activeRoomId: String? = null,
    val isMicMuted: Boolean = true,
    val localAudioLevel: Double = 0.0,
)

@OptIn(ExperimentalCoroutinesApi::class)
class CloudAccountViewModel(
    private val userId: String,
    private val accountRepository: CloudAccountRepository,
    private val voiceRoomRepository: VoiceRoomRepository,
) : ViewModel() {

    private val _actionState = MutableStateFlow(AccountRoomsActionState())
    val actionState: StateFlow<AccountRoomsActionState> = _actionState.asStateFlow()

    private var audioMonitorJob: Job? = null
    private var lastSyncedLevel = 0.0
    private var lastSyncTimeMs = 0L

    val profileState: StateFlow<CloudUiState<UserProfile?>> = accountRepository.observeProfile(userId)
        .map<UserProfile?, CloudUiState<UserProfile?>> { CloudUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(CloudUiState.Error((firestoreError ?: error).message ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = CloudUiState.Loading,
        )

    val openRoomsState: StateFlow<CloudUiState<List<VoiceRoom>>> = voiceRoomRepository.observeOpenRooms()
        .map<List<VoiceRoom>, CloudUiState<List<VoiceRoom>>> { CloudUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(CloudUiState.Error((firestoreError ?: error).message ?: "Failed to load Voice Rooms"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = CloudUiState.Loading,
        )

    val activeParticipantsState: StateFlow<CloudUiState<List<VoiceRoomParticipant>>> =
        _actionState
            .map { it.activeRoomId }
            .flatMapLatest { roomId ->
                if (roomId.isNullOrBlank()) {
                    flowOf(CloudUiState.Success(emptyList()))
                } else {
                    voiceRoomRepository.observeParticipants(roomId)
                        .map<List<VoiceRoomParticipant>, CloudUiState<List<VoiceRoomParticipant>>> {
                            CloudUiState.Success(it)
                        }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            emit(
                                CloudUiState.Error(
                                    (firestoreError ?: error).message ?: "Failed to load participants"
                                )
                            )
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudUiState.Success(emptyList()),
            )

    val currentEdition: StateFlow<AppEdition> = profileState
        .map { state ->
            when (state) {
                is CloudUiState.Success -> state.data?.parsedEdition ?: AppEdition.PLAY
                else -> AppEdition.PLAY
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppEdition.PLAY)

    val currentProfile: UserProfile?
        get() = (profileState.value as? CloudUiState.Success)?.data

    init {
        viewModelScope.launch {
            val user = runCatching { Firebase.auth.currentUser }.getOrNull()
            if (user != null && user.uid == userId) {
                accountRepository.ensureUserProfile(user).onFailure { err ->
                    _actionState.value = _actionState.value.copy(
                        errorMessage = err.localizedMessage ?: "Unable to initialize profile.",
                    )
                }
            }
        }
    }

    fun clearMessages() {
        _actionState.value = _actionState.value.copy(statusMessage = null, errorMessage = null)
    }

    fun updateProfile(displayName: String, username: String, photoUrl: String?) {
        viewModelScope.launch {
            _actionState.value = _actionState.value.copy(isBusy = true, statusMessage = null, errorMessage = null)
            val result = accountRepository.updateProfile(displayName, username, photoUrl)
            _actionState.value = if (result.isSuccess) {
                _actionState.value.copy(isBusy = false, statusMessage = "Profile updated.")
            } else {
                _actionState.value.copy(
                    isBusy = false,
                    errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to update profile.",
                )
            }
        }
    }

    fun verifyAccessKey(rawKey: String) {
        viewModelScope.launch {
            _actionState.value = _actionState.value.copy(isBusy = true, statusMessage = null, errorMessage = null)
            val result = accountRepository.verifyAndRedeemAccessKey(rawKey)
            _actionState.value = if (result.isSuccess) {
                val suffix = result.getOrNull().orEmpty()
                _actionState.value.copy(
                    isBusy = false,
                    statusMessage = "Full Edition Access Key verified (••••$suffix).",
                )
            } else {
                _actionState.value.copy(
                    isBusy = false,
                    errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Access Key verification failed.",
                )
            }
        }
    }

    fun createRoom(title: String, description: String?, maxMembers: Int) {
        viewModelScope.launch {
            _actionState.value = _actionState.value.copy(isBusy = true, statusMessage = null, errorMessage = null)
            val result = voiceRoomRepository.createRoom(
                title = title,
                description = description,
                maxMembers = maxMembers,
                profile = currentProfile,
            )
            result.onSuccess { room ->
                _actionState.value = _actionState.value.copy(
                    isBusy = false,
                    activeRoomId = room.id,
                    isMicMuted = true,
                    localAudioLevel = 0.0,
                    statusMessage = "Room created · Code: ${room.roomCode}",
                )
            }.onFailure { err ->
                _actionState.value = _actionState.value.copy(
                    isBusy = false,
                    errorMessage = err.localizedMessage ?: "Unable to create Voice Room.",
                )
            }
        }
    }

    fun joinRoom(roomId: String) {
        viewModelScope.launch {
            _actionState.value = _actionState.value.copy(isBusy = true, statusMessage = null, errorMessage = null)
            val result = voiceRoomRepository.joinRoom(roomId, currentProfile)
            _actionState.value = if (result.isSuccess) {
                _actionState.value.copy(
                    isBusy = false,
                    activeRoomId = roomId,
                    isMicMuted = true,
                    localAudioLevel = 0.0,
                )
            } else {
                _actionState.value.copy(
                    isBusy = false,
                    errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Unable to join room.",
                )
            }
        }
    }

    fun joinRoomByCode(code: String) {
        val clean = code.trim().uppercase()
        val rooms = (openRoomsState.value as? CloudUiState.Success)?.data.orEmpty()
        val match = rooms.firstOrNull { it.roomCode.equals(clean, ignoreCase = true) }
        if (match == null) {
            _actionState.value = _actionState.value.copy(
                errorMessage = "No open Voice Room found for code \"$clean\".",
            )
        } else {
            joinRoom(match.id)
        }
    }

    fun setMicMuted(muted: Boolean, hasMicPermission: Boolean) {
        val roomId = _actionState.value.activeRoomId ?: return
        if (!muted && !hasMicPermission) {
            _actionState.value = _actionState.value.copy(
                errorMessage = "Microphone permission is required to unmute in a Voice Room.",
            )
            return
        }
        _actionState.value = _actionState.value.copy(isMicMuted = muted, localAudioLevel = 0.0)
        if (muted) {
            stopAudioMonitor()
            viewModelScope.launch {
                voiceRoomRepository.updateMyAudioState(roomId, muted = true, speaking = false, audioLevel = 0.0)
            }
        } else {
            startAudioMonitor(roomId)
        }
    }

    private fun startAudioMonitor(roomId: String) {
        stopAudioMonitor()
        lastSyncTimeMs = 0L
        lastSyncedLevel = -1.0
        audioMonitorJob = viewModelScope.launch {
            voiceRoomRepository.updateMyAudioState(roomId, muted = false, speaking = false, audioLevel = 0.0)
            LiveAudioLevelMonitor.observeLiveAmplitude().collect { level ->
                _actionState.value = _actionState.value.copy(localAudioLevel = level)
                val now = System.currentTimeMillis()
                if (now - lastSyncTimeMs >= 450L && abs(level - lastSyncedLevel) >= 0.08) {
                    lastSyncTimeMs = now
                    lastSyncedLevel = level
                    voiceRoomRepository.updateMyAudioState(
                        roomId = roomId,
                        muted = false,
                        speaking = level >= 0.14,
                        audioLevel = level,
                    )
                }
            }
        }
    }

    private fun stopAudioMonitor() {
        audioMonitorJob?.cancel()
        audioMonitorJob = null
    }

    fun leaveActiveRoom() {
        val roomId = _actionState.value.activeRoomId ?: return
        stopAudioMonitor()
        _actionState.value = _actionState.value.copy(
            activeRoomId = null,
            isMicMuted = true,
            localAudioLevel = 0.0,
        )
        viewModelScope.launch {
            voiceRoomRepository.leaveRoom(roomId)
        }
    }

    fun closeActiveRoom(roomId: String) {
        stopAudioMonitor()
        viewModelScope.launch {
            _actionState.value = _actionState.value.copy(isBusy = true, statusMessage = null, errorMessage = null)
            val result = voiceRoomRepository.closeRoom(roomId)
            _actionState.value = if (result.isSuccess) {
                _actionState.value.copy(
                    isBusy = false,
                    activeRoomId = null,
                    isMicMuted = true,
                    localAudioLevel = 0.0,
                    statusMessage = "Voice Room closed.",
                )
            } else {
                _actionState.value.copy(
                    isBusy = false,
                    errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to close room.",
                )
            }
        }
    }

    override fun onCleared() {
        stopAudioMonitor()
        super.onCleared()
    }

    companion object {
        fun create(context: Context, userId: String): CloudAccountViewModel {
            val appCtx = context.applicationContext
            return CloudAccountViewModel(
                userId = userId,
                accountRepository = CloudAccountRepository(appCtx),
                voiceRoomRepository = VoiceRoomRepository(appCtx),
            )
        }
    }
}
