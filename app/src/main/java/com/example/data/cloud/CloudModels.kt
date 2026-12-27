package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppEdition(val wireValue: String) {
    PLAY("PLAY"),
    FULL("FULL");

    companion object {
        fun fromWire(raw: String?): AppEdition =
            entries.firstOrNull { it.wireValue == raw } ?: PLAY
    }
}

enum class VoiceRoomStatus(val wireValue: String) {
    OPEN("OPEN"),
    CLOSED("CLOSED");

    companion object {
        fun fromWire(raw: String?): VoiceRoomStatus =
            entries.firstOrNull { it.wireValue == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val photoUrl: String? = null,
    val email: String? = null,
    val edition: String = AppEdition.PLAY.wireValue,
    val accessVerified: Boolean = false,
    val accessKeyLastFour: String? = null,
    val accessKeyHash: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedEdition: AppEdition
        get() = AppEdition.fromWire(edition)
}

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val photoUrl: String? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AccessKeyRecord(
    @DocumentId val id: String = "",
    val active: Boolean = false,
    val tier: String = AppEdition.FULL.wireValue,
    val redeemedByUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class VoiceRoom(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val title: String = "",
    val description: String? = null,
    val roomCode: String = "",
    val status: String = VoiceRoomStatus.OPEN.wireValue,
    val memberCount: Long = 0L,
    val maxMembers: Long = 10L,
    val audioRecorded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class VoiceRoomParticipant(
    @DocumentId val id: String = "",
    val userId: String = "",
    val roomId: String = "",
    val displayName: String = "",
    val username: String = "",
    val photoUrl: String? = null,
    val muted: Boolean = true,
    val speaking: Boolean = false,
    val audioLevel: Double = 0.0,
    @ServerTimestamp val joinedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
