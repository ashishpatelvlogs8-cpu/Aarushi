package com.example.data.cloud

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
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
import java.security.MessageDigest
import java.util.Locale

class CloudAccountRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing your account.")

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val loggable = firestoreError ?: (error as? Exception)
                    if (loggable != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(loggable, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val privatePath = "users/$uid"
        return try {
            val privateRef = db.collection("users").document(uid)
            val publicRef = db.collection("public_profiles").document(uid)
            val existingSnap = privateRef.get().await()
            if (!existingSnap.exists()) {
                val safeName = user.displayName?.trim()?.take(80)?.ifBlank { null }
                    ?: user.email?.substringBefore('@')?.take(40)?.ifBlank { null }
                    ?: "Aarushi User"
                val baseUsername = sanitizeUsername(
                    user.email?.substringBefore('@') ?: safeName
                ) + "_" + uid.take(4).lowercase(Locale.ROOT)
                val safePhoto = user.photoUrl?.toString()?.take(512)?.takeIf { it.isNotBlank() }
                val safeEmail = user.email?.trim()?.take(160)?.takeIf { it.isNotBlank() }

                val privatePayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "username" to baseUsername.take(32),
                    "photoUrl" to safePhoto,
                    "email" to safeEmail,
                    "edition" to AppEdition.PLAY.wireValue,
                    "accessVerified" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }

                val publicPayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "username" to baseUsername.take(32),
                    "photoUrl" to safePhoto,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }

                val batch = db.batch()
                batch.set(privateRef, privatePayload)
                batch.set(publicRef, publicPayload)
                batch.commit().await()
            } else {
                val updates = mutableMapOf<String, Any>()
                val existingName = existingSnap.getString("displayName").orEmpty()
                val existingPhoto = existingSnap.getString("photoUrl").orEmpty()
                val googleName = user.displayName?.trim()?.take(80)?.takeIf { it.isNotBlank() }
                val googlePhoto = user.photoUrl?.toString()?.take(512)?.takeIf { it.isNotBlank() }

                if (existingName.isBlank() && googleName != null) updates["displayName"] = googleName
                if (existingPhoto.isBlank() && googlePhoto != null) updates["photoUrl"] = googlePhoto

                if (updates.isNotEmpty()) {
                    updates["updatedAt"] = FieldValue.serverTimestamp()
                    privateRef.update(updates).await()
                    runCatching { publicRef.update(updates).await() }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, privatePath)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        username: String,
        photoUrl: String?,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(80)
            val cleanUsername = sanitizeUsername(username).take(32)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty." }
            require(cleanUsername.length >= 3) { "Username must be at least 3 characters." }

            val cleanPhoto = photoUrl?.trim()?.take(512)?.takeIf {
                it.startsWith("https://") || it.startsWith("http://")
            }

            val privateRef = db.collection("users").document(uid)
            val publicRef = db.collection("public_profiles").document(uid)
            docPath = privateRef.path

            val privateUpdate = mapOf(
                "displayName" to cleanName,
                "username" to cleanUsername,
                "photoUrl" to cleanPhoto,
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val publicUpdate = mapOf(
                "displayName" to cleanName,
                "username" to cleanUsername,
                "photoUrl" to cleanPhoto,
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val batch = db.batch()
            batch.update(privateRef, privateUpdate)
            batch.update(publicRef, publicUpdate)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun verifyAndRedeemAccessKey(rawKey: String): Result<String> {
        val normalized = rawKey.trim().uppercase(Locale.ROOT)
        if (normalized.length < 6) {
            return Result.failure(IllegalArgumentException("Please enter a valid Access Key."))
        }
        val keyHash = sha256Hex(normalized)
        val keyPath = "access_keys/$keyHash"
        return try {
            val uid = requireUserId()
            val keyRef = db.collection("access_keys").document(keyHash)
            val userRef = db.collection("users").document(uid)

            val keySnap = keyRef.get().await()
            if (!keySnap.exists()) {
                return Result.failure(IllegalArgumentException("Access Key not found in database."))
            }
            val record = keySnap.toObject(
                AccessKeyRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: return Result.failure(IllegalStateException("Unable to read Access Key record."))

            if (!record.active) {
                return Result.failure(IllegalStateException("This Access Key is inactive or revoked."))
            }
            if (!record.redeemedByUid.isNullOrBlank() && record.redeemedByUid != uid) {
                return Result.failure(IllegalStateException("This Access Key is already redeemed by another account."))
            }

            val lastFour = normalized.takeLast(4)
            val batch = db.batch()
            batch.update(
                keyRef,
                mapOf(
                    "redeemedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                userRef,
                mapOf(
                    "edition" to AppEdition.FULL.wireValue,
                    "accessVerified" to true,
                    "accessKeyLastFour" to lastFour,
                    "accessKeyHash" to keyHash,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(lastFour)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, keyPath)
            Result.failure(e)
        }
    }

    companion object {
        fun sanitizeUsername(raw: String): String {
            val cleaned = raw.trim().lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9_]+"), "_")
                .trim('_')
            return if (cleaned.length >= 3) cleaned.take(26) else (cleaned + "user").take(26)
        }

        fun sha256Hex(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
