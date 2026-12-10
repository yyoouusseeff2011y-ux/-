package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.example.data.model.CallSession
import com.example.data.model.IceCandidateDoc
import com.example.data.model.LiveComment
import com.example.data.model.LiveStream
import com.example.data.model.PublicUser
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BobiCallLiveRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Not authenticated")

    fun observeMyCalls(): Flow<List<CallSession>> = flow {
        val uid = requireUserId()
        val path = "calls"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeCall(callId: String): Flow<CallSession?> = flow {
        val uid = requireUserId()
        val path = "calls/$callId"
        emitAll(
            db.collection("calls").document(callId)
                .snapshots()
                .map { it.toObject(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeIceCandidates(callId: String): Flow<List<IceCandidateDoc>> = flow {
        val uid = requireUserId()
        val path = "calls/$callId/candidates"
        emitAll(
            db.collection("calls").document(callId).collection("candidates")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { it.toObjects(IceCandidateDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun startCall(
        caller: PublicUser,
        calleeIds: List<String>,
        chatId: String,
        callType: String,
        offerSdp: String
    ): Result<String> {
        var path = "calls"
        return try {
            val uid = requireUserId()
            val ref = db.collection("calls").document()
            path = ref.path
            val participants = (calleeIds + uid).distinct().take(25)
            val payload = mapOf(
                "callerId" to uid,
                "callerName" to caller.fullName.ifBlank { "Bobi User" }.take(80),
                "callerAvatarUrl" to caller.avatarUrl.take(4000),
                "calleeIds" to calleeIds.distinct().take(20),
                "participantUids" to participants,
                "chatId" to chatId.take(128),
                "callType" to (if (callType == "audio") "audio" else "video"),
                "status" to "ringing",
                "offerSdp" to offerSdp.take(50000),
                "answerSdp" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallStatus(callId: String, status: String, answerSdp: String? = null): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (answerSdp != null) updates["answerSdp"] = answerSdp.take(50000)
            db.collection("calls").document(callId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallOffer(callId: String, offerSdp: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            db.collection("calls").document(callId).update(
                mapOf(
                    "offerSdp" to offerSdp.take(50000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendIceCandidate(
        callId: String,
        participantUids: List<String>,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ): Result<Unit> {
        val path = "calls/$callId/candidates"
        return try {
            val uid = requireUserId()
            val ref = db.collection("calls").document(callId).collection("candidates").document()
            ref.set(
                mapOf(
                    "senderId" to uid,
                    "participantUids" to participantUids.distinct().take(25),
                    "sdpMid" to sdpMid,
                    "sdpMLineIndex" to sdpMLineIndex.toLong(),
                    "candidate" to candidate.take(5000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeActiveLiveStreams(): Flow<List<LiveStream>> = flow {
        val uid = requireUserId()
        val path = "live_streams"
        emitAll(
            db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LiveStream::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "live" }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeLiveStream(streamId: String): Flow<LiveStream?> = flow {
        val uid = requireUserId()
        val path = "live_streams/$streamId"
        emitAll(
            db.collection("live_streams").document(streamId)
                .snapshots()
                .map { it.toObject(LiveStream::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeLiveComments(streamId: String): Flow<List<LiveComment>> = flow {
        val uid = requireUserId()
        val path = "live_streams/$streamId/comments"
        emitAll(
            db.collection("live_streams").document(streamId).collection("comments")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(LiveComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun startLiveStream(host: PublicUser, title: String, offerSdp: String): Result<String> {
        var path = "live_streams"
        return try {
            val uid = requireUserId()
            val ref = db.collection("live_streams").document()
            path = ref.path
            ref.set(
                mapOf(
                    "hostId" to uid,
                    "hostName" to host.fullName.ifBlank { "Bobi Host" }.take(80),
                    "hostAvatarUrl" to host.avatarUrl.take(4000),
                    "title" to title.trim().ifBlank { "Bobi Live" }.take(150),
                    "status" to "live",
                    "viewerCount" to 1L,
                    "heartsCount" to 0L,
                    "coHostId" to "",
                    "invitedUids" to emptyList<String>(),
                    "offerSdp" to offerSdp.take(50000),
                    "answerSdp" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendLiveComment(streamId: String, author: PublicUser, text: String): Result<Unit> {
        val path = "live_streams/$streamId/comments"
        return try {
            val uid = requireUserId()
            val clean = text.trim().take(300)
            require(clean.isNotEmpty())
            val ref = db.collection("live_streams").document(streamId).collection("comments").document()
            ref.set(
                mapOf(
                    "streamId" to streamId,
                    "authorId" to uid,
                    "authorName" to author.fullName.ifBlank { "Bobi User" }.take(80),
                    "text" to clean,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendLiveHeart(streamId: String): Result<Unit> {
        val path = "live_streams/$streamId"
        return try {
            requireUserId()
            db.collection("live_streams").document(streamId).update(
                mapOf("heartsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun inviteToLive(streamId: String, friendId: String): Result<Unit> {
        val path = "live_streams/$streamId"
        return try {
            requireUserId()
            db.collection("live_streams").document(streamId).update(
                mapOf(
                    "invitedUids" to FieldValue.arrayUnion(friendId),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinLiveAsCoHost(streamId: String): Result<Unit> {
        val path = "live_streams/$streamId"
        return try {
            val uid = requireUserId()
            db.collection("live_streams").document(streamId).update(
                mapOf(
                    "coHostId" to uid,
                    "viewerCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinLiveAsViewer(streamId: String): Result<Unit> {
        val path = "live_streams/$streamId"
        return try {
            requireUserId()
            db.collection("live_streams").document(streamId).update(
                mapOf("viewerCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun endLiveStream(streamId: String, deleteRecord: Boolean): Result<Unit> {
        val path = "live_streams/$streamId"
        return try {
            requireUserId()
            val ref = db.collection("live_streams").document(streamId)
            if (deleteRecord) {
                ref.delete().await()
            } else {
                ref.update(mapOf("status" to "ended", "updatedAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
