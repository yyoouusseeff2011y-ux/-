package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.example.data.model.PublicUser
import com.example.data.model.PrivateUser
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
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

class BobiUserRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    fun observePublicUser(userId: String): Flow<PublicUser?> {
        if (userId.isBlank()) return flow { emit(null) }
        val path = "public_users/$userId"
        return db.collection("public_users").document(userId)
            .snapshots()
            .map { snap -> snap.toObject(PublicUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                throw error
            }
    }

    fun observeAllPublicUsers(): Flow<List<PublicUser>> = flow {
        val uid = requireUserId()
        val path = "public_users"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap -> snap.toObjects(PublicUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observePrivateUser(userId: String): Flow<PrivateUser?> {
        if (userId.isBlank()) return flow { emit(null) }
        val path = "users/$userId"
        return db.collection("users").document(userId)
            .snapshots()
            .map { snap -> snap.toObject(PrivateUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                throw error
            }
    }

    fun observeFollowingIds(userId: String): Flow<Set<String>> {
        if (userId.isBlank()) return flow { emit(emptySet()) }
        val path = "users/$userId/following"
        return db.collection("users").document(userId).collection("following")
            .snapshots()
            .map { snap -> snap.documents.map { it.id }.toSet() }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                throw error
            }
    }

    suspend fun ensureUserInitialized(
        fullNameOverride: String = "",
        usernameOverride: String = "",
        avatarUrlOverride: String = "",
        emailOverride: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val user = auth.currentUser!!
        return try {
            val publicRef = db.collection("public_users").document(uid)
            val privateRef = db.collection("users").document(uid)
            val publicSnap = publicRef.get().await()
            val privateSnap = privateRef.get().await()

            val resolvedName = fullNameOverride.trim().ifBlank { user.displayName ?: "Bobi User" }.take(80)
            val rawHandle = usernameOverride.trim().ifBlank {
                (user.email?.substringBefore("@") ?: resolvedName.lowercase().replace(Regex("[^a-z0-9_]"), ""))
            }.replace("@", "").ifBlank { "bobi_${uid.take(6)}" }.take(40)
            val resolvedAvatar = avatarUrlOverride.ifBlank { user.photoUrl?.toString().orEmpty() }.take(4000)

            if (!publicSnap.exists()) {
                val publicPayload = mapOf(
                    "userId" to uid,
                    "fullName" to resolvedName,
                    "username" to rawHandle,
                    "usernameLower" to rawHandle.lowercase(),
                    "bio" to "",
                    "avatarUrl" to resolvedAvatar,
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "postsCount" to 0L,
                    "privateAccount" to false,
                    "online" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                publicRef.set(publicPayload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "online" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (fullNameOverride.isNotBlank()) updates["fullName"] = resolvedName
                if (usernameOverride.isNotBlank()) {
                    updates["username"] = rawHandle
                    updates["usernameLower"] = rawHandle.lowercase()
                }
                if (avatarUrlOverride.isNotBlank()) updates["avatarUrl"] = resolvedAvatar
                publicRef.update(updates).await()
            }

            if (!privateSnap.exists()) {
                val privatePayload = mapOf(
                    "userId" to uid,
                    "email" to (emailOverride.ifBlank { user.email.orEmpty() }).take(200),
                    "soundEnabled" to true,
                    "notificationsEnabled" to true,
                    "darkModeEnabled" to false,
                    "languageCode" to "ar",
                    "blockedUids" to emptyList<String>(),
                    "savedPostIds" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                privateRef.set(privatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "public_users/$uid")
            Result.failure(e)
        }
    }

    suspend fun getPublicUser(userId: String): Result<PublicUser?> = try {
        requireUserId()
        val snap = db.collection("public_users").document(userId).get().await()
        Result.success(snap.toObject(PublicUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "public_users/$userId")
        Result.failure(e)
    }

    suspend fun updateProfile(
        fullName: String,
        username: String,
        bio: String,
        avatarUrl: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        return try {
            val cleanName = fullName.trim().take(80)
            val cleanHandle = username.trim().replace("@", "").take(40)
            require(cleanName.isNotEmpty() && cleanHandle.length >= 2) { "Name and username are required" }
            val payload = mutableMapOf<String, Any>(
                "fullName" to cleanName,
                "username" to cleanHandle,
                "usernameLower" to cleanHandle.lowercase(),
                "bio" to bio.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!avatarUrl.isNullOrBlank()) {
                payload["avatarUrl"] = avatarUrl.take(4000)
            }
            db.collection("public_users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "public_users/$uid")
            Result.failure(e)
        }
    }

    suspend fun setOnlineStatus(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            db.collection("public_users").document(uid).update(
                mapOf(
                    "online" to online,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BobiUserRepo", "setOnlineStatus ignored: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(targetUserId: String, currentlyFollowing: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        if (uid == targetUserId) return Result.success(Unit)
        return try {
            val myFollowingRef = db.collection("users").document(uid).collection("following").document(targetUserId)
            val targetFollowerRef = db.collection("public_users").document(targetUserId).collection("followers").document(uid)
            val myPublicRef = db.collection("public_users").document(uid)
            val targetPublicRef = db.collection("public_users").document(targetUserId)

            val batch = db.batch()
            if (currentlyFollowing) {
                batch.delete(myFollowingRef)
                batch.delete(targetFollowerRef)
                batch.update(myPublicRef, mapOf("followingCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp()))
                batch.update(targetPublicRef, mapOf("followersCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp()))
            } else {
                batch.set(myFollowingRef, mapOf("userId" to targetUserId, "createdAt" to FieldValue.serverTimestamp()))
                batch.set(targetFollowerRef, mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp()))
                batch.update(myPublicRef, mapOf("followingCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
                batch.update(targetPublicRef, mapOf("followersCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/following/$targetUserId")
            Result.failure(e)
        }
    }

    suspend fun setPrivateAccount(isPrivate: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        return try {
            db.collection("public_users").document(uid).update(
                mapOf("privateAccount" to isPrivate, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "public_users/$uid")
            Result.failure(e)
        }
    }

    suspend fun toggleBlockUser(targetUserId: String, currentlyBlocked: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        return try {
            val op = if (currentlyBlocked) FieldValue.arrayRemove(targetUserId) else FieldValue.arrayUnion(targetUserId)
            db.collection("users").document(uid).update(
                mapOf("blockedUids" to op, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun toggleSavedPost(postId: String, currentlySaved: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        return try {
            val op = if (currentlySaved) FieldValue.arrayRemove(postId) else FieldValue.arrayUnion(postId)
            db.collection("users").document(uid).update(
                mapOf("savedPostIds" to op, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun syncPreferencesToUserDoc(
        soundEnabled: Boolean,
        notificationsEnabled: Boolean,
        darkModeEnabled: Boolean,
        languageCode: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "soundEnabled" to soundEnabled,
                    "notificationsEnabled" to notificationsEnabled,
                    "darkModeEnabled" to darkModeEnabled,
                    "languageCode" to languageCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BobiUserRepo", "syncPreferences ignored: ${e.message}")
            Result.failure(e)
        }
    }
}
