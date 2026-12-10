package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.example.data.model.Chat
import com.example.data.model.ChatMessage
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

class BobiChatRepository(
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

    fun observeMyChats(): Flow<List<Chat>> = flow {
        val uid = requireUserId()
        val path = "chats"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Chat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeMessages(chatId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun getOrCreateDirectChat(targetUserId: String): Result<String> {
        val path = "chats"
        return try {
            val uid = requireUserId()
            val sortedIds = listOf(uid, targetUserId).distinct().sorted()
            val deterministicId = if (sortedIds.size == 1) "self_${sortedIds[0]}" else "dm_${sortedIds[0]}_${sortedIds[1]}"
            val chatRef = db.collection("chats").document(deterministicId)
            val snap = try { chatRef.get().await() } catch (_: Exception) { null }
            if (snap == null || !snap.exists()) {
                val payload = mapOf(
                    "memberUids" to sortedIds,
                    "adminUids" to sortedIds,
                    "groupChat" to false,
                    "title" to "",
                    "photoUrl" to "",
                    "lastMessage" to "",
                    "lastSenderId" to "",
                    "mutedBy" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                chatRef.set(payload).await()
            }
            Result.success(deterministicId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        title: String,
        photoUrl: String,
        memberIds: List<String>
    ): Result<String> {
        var path = "chats"
        return try {
            val uid = requireUserId()
            val members = (memberIds + uid).distinct().take(50)
            val ref = db.collection("chats").document()
            path = ref.path
            val payload = mapOf(
                "memberUids" to members,
                "adminUids" to listOf(uid),
                "groupChat" to true,
                "title" to title.trim().ifBlank { "Bobi Group" }.take(100),
                "photoUrl" to photoUrl.take(4000),
                "lastMessage" to "",
                "lastSenderId" to uid,
                "mutedBy" to emptyList<String>(),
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

    suspend fun sendMessage(
        chat: Chat,
        sender: PublicUser,
        messageType: String,
        text: String = "",
        mediaUrl: String = "",
        fileName: String = "",
        sharedPostId: String = "",
        durationMs: Long = 0L,
        waveform: List<Long> = emptyList()
    ): Result<Unit> {
        var path = "chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val chatRef = db.collection("chats").document(chat.id)
            val msgRef = chatRef.collection("messages").document()
            path = msgRef.path
            val members = (chat.memberUids + uid).distinct().take(50)
            val payload = mapOf(
                "chatId" to chat.id,
                "senderId" to uid,
                "senderName" to sender.fullName.ifBlank { "Bobi User" }.take(80),
                "senderAvatarUrl" to sender.avatarUrl.take(4000),
                "memberUids" to members,
                "messageType" to messageType,
                "text" to text.trim().take(2000),
                "mediaUrl" to mediaUrl.take(500000),
                "fileName" to fileName.take(200),
                "sharedPostId" to sharedPostId.take(128),
                "durationMs" to durationMs.coerceAtLeast(0L),
                "waveform" to waveform.take(120),
                "createdAt" to FieldValue.serverTimestamp()
            )
            val preview = when (messageType) {
                "voice" -> "🎤 Voice message"
                "image" -> "📷 Photo"
                "video" -> "🎬 Video"
                "file" -> "📎 ${fileName.ifBlank { "File" }}"
                "sticker" -> text
                "shared_post" -> "✨ Shared Bobi post"
                "story_reply" -> "💬 Story reply: $text"
                else -> text
            }.take(500)
            val batch = db.batch()
            batch.set(msgRef, payload)
            batch.update(
                chatRef,
                mapOf(
                    "lastMessage" to preview,
                    "lastSenderId" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addGroupMember(chatId: String, newMemberId: String): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId).update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(newMemberId),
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

    suspend fun removeGroupMember(chatId: String, memberId: String): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId).update(
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(memberId),
                    "adminUids" to FieldValue.arrayRemove(memberId),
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

    suspend fun makeGroupAdmin(chatId: String, memberId: String): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId).update(
                mapOf(
                    "adminUids" to FieldValue.arrayUnion(memberId),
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

    suspend fun toggleMuteChat(chatId: String, currentlyMuted: Boolean): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            val uid = requireUserId()
            val op = if (currentlyMuted) FieldValue.arrayRemove(uid) else FieldValue.arrayUnion(uid)
            db.collection("chats").document(chatId).update(
                mapOf("mutedBy" to op, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteGroup(chatId: String): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
