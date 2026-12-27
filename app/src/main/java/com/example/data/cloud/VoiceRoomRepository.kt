package com.example.data.cloud

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class VoiceRoomRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Sign in with Google to use Voice Rooms.")

    fun observeOpenRooms(): Flow<List<VoiceRoom>> = flow {
        val uid = requireUserId()
        val path = "voice_rooms"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", VoiceRoomStatus.OPEN.wireValue)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VoiceRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val loggable = firestoreError ?: (error as? Exception)
                    if (loggable != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(loggable, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeParticipants(roomId: String): Flow<List<VoiceRoomParticipant>> = flow {
        val uid = requireUserId()
        require(roomId.isNotBlank()) { "Room ID must not be blank" }
        val path = "voice_rooms/$roomId/participants"
        emitAll(
            db.collection("voice_rooms").document(roomId).collection("participants")
                .whereEqualTo("roomId", roomId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VoiceRoomParticipant::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.joinedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val loggable = firestoreError ?: (error as? Exception)
                    if (loggable != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(loggable, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createRoom(
        title: String,
        description: String?,
        maxMembers: Int,
        profile: UserProfile?,
    ): Result<VoiceRoom> {
        var docPath = "voice_rooms"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Room title cannot be empty." }
            val cleanDesc = description?.trim()?.take(240)?.ifBlank { null }
            val safeMax = maxMembers.coerceIn(2, 50).toLong()
            val hostName = profile?.displayName?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: "Host"
            val username = profile?.username?.takeIf { it.length >= 3 }
                ?: CloudAccountRepository.sanitizeUsername(hostName)
            val code = generateRoomCode()

            val roomRef = db.collection("voice_rooms").document()
            docPath = roomRef.path
            val participantRef = roomRef.collection("participants").document(uid)

            val roomPayload = mapOf(
                "hostUid" to uid,
                "hostName" to hostName.take(80),
                "title" to cleanTitle,
                "description" to cleanDesc,
                "roomCode" to code,
                "status" to VoiceRoomStatus.OPEN.wireValue,
                "memberCount" to 1L,
                "maxMembers" to safeMax,
                "audioRecorded" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val participantPayload = mapOf(
                "userId" to uid,
                "roomId" to roomRef.id,
                "displayName" to hostName.take(80),
                "username" to username.take(32),
                "photoUrl" to profile?.photoUrl?.takeIf { it.isNotBlank() },
                "muted" to true,
                "speaking" to false,
                "audioLevel" to 0.0,
                "joinedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val batch = db.batch()
            batch.set(roomRef, roomPayload)
            batch.set(participantRef, participantPayload)
            batch.commit().await()

            Result.success(
                VoiceRoom(
                    id = roomRef.id,
                    hostUid = uid,
                    hostName = hostName.take(80),
                    title = cleanTitle,
                    description = cleanDesc,
                    roomCode = code,
                    status = VoiceRoomStatus.OPEN.wireValue,
                    memberCount = 1L,
                    maxMembers = safeMax,
                    audioRecorded = false,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(
        roomId: String,
        profile: UserProfile?,
    ): Result<Unit> {
        val docPath = "voice_rooms/$roomId"
        return try {
            val uid = requireUserId()
            require(roomId.isNotBlank()) { "Room ID is required." }
            val displayName = profile?.displayName?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: "Guest"
            val username = profile?.username?.takeIf { it.length >= 3 }
                ?: CloudAccountRepository.sanitizeUsername(displayName)

            val roomRef = db.collection("voice_rooms").document(roomId)
            val participantRef = roomRef.collection("participants").document(uid)
            val existingParticipant = participantRef.get().await()

            val batch = db.batch()
            if (!existingParticipant.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "roomId" to roomId,
                    "displayName" to displayName.take(80),
                    "username" to username.take(32),
                    "photoUrl" to profile?.photoUrl?.takeIf { it.isNotBlank() },
                    "muted" to true,
                    "speaking" to false,
                    "audioLevel" to 0.0,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                batch.set(participantRef, payload)
                batch.update(
                    roomRef,
                    mapOf(
                        "memberCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMyAudioState(
        roomId: String,
        muted: Boolean,
        speaking: Boolean,
        audioLevel: Double,
    ): Result<Unit> {
        var docPath = "voice_rooms/$roomId/participants"
        return try {
            val uid = requireUserId()
            val ref = db.collection("voice_rooms").document(roomId)
                .collection("participants").document(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "muted" to muted,
                    "speaking" to (if (muted) false else speaking),
                    "audioLevel" to (if (muted) 0.0 else audioLevel.coerceIn(0.0, 1.0)),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(roomId: String): Result<Unit> {
        val docPath = "voice_rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("voice_rooms").document(roomId)
            val participantRef = roomRef.collection("participants").document(uid)
            val participantSnap = participantRef.get().await()
            val roomSnap = roomRef.get().await()
            val currentCount = roomSnap.getLong("memberCount") ?: 0L
            val isOpen = roomSnap.getString("status") == VoiceRoomStatus.OPEN.wireValue

            val batch = db.batch()
            if (participantSnap.exists()) {
                batch.delete(participantRef)
            }
            if (isOpen && currentCount > 0L && participantSnap.exists()) {
                batch.update(
                    roomRef,
                    mapOf(
                        "memberCount" to (currentCount - 1L).coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun closeRoom(roomId: String): Result<Unit> {
        val docPath = "voice_rooms/$roomId"
        return try {
            requireUserId()
            db.collection("voice_rooms").document(roomId).update(
                mapOf(
                    "status" to VoiceRoomStatus.CLOSED.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        fun generateRoomCode(length: Int = 6): String =
            buildString {
                repeat(length) {
                    append(CODE_ALPHABET[Random.nextInt(CODE_ALPHABET.length)])
                }
            }
    }
}
