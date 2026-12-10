package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.example.data.model.Comment
import com.example.data.model.Post
import com.example.data.model.PublicUser
import com.example.data.model.Story
import com.example.data.model.StoryView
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

class BobiFeedRepository(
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

    fun observePosts(): Flow<List<Post>> = flow {
        val uid = requireUserId()
        val path = "posts"
        emitAll(
            db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observePostLikes(postId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "posts/$postId/likes"
        emitAll(
            db.collection("posts").document(postId).collection("likes")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeComments(postId: String): Flow<List<Comment>> = flow {
        val uid = requireUserId()
        val path = "posts/$postId/comments"
        emitAll(
            db.collection("posts").document(postId).collection("comments")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeActiveStories(): Flow<List<Story>> = flow {
        val uid = requireUserId()
        val path = "stories"
        emitAll(
            db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    val now = System.currentTimeMillis()
                    snap.toObjects(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.expiresAtMs > now || it.highlighted }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeStoryViews(storyId: String): Flow<List<StoryView>> = flow {
        val uid = requireUserId()
        val path = "stories/$storyId/views"
        emitAll(
            db.collection("stories").document(storyId).collection("views")
                .snapshots()
                .map { it.toObjects(StoryView::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createPost(
        author: PublicUser,
        mediaUrl: String,
        mediaType: String,
        caption: String
    ): Result<String> {
        var path = "posts"
        return try {
            val uid = requireUserId()
            val ref = db.collection("posts").document()
            path = ref.path
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to author.fullName.ifBlank { "Bobi User" }.take(80),
                "authorUsername" to author.username.ifBlank { "bobi" }.take(40),
                "authorAvatarUrl" to author.avatarUrl.take(4000),
                "mediaUrl" to mediaUrl.take(500000),
                "mediaType" to (if (mediaType == "video") "video" else "image"),
                "caption" to caption.trim().take(1000),
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.set(ref, payload)
            batch.update(
                db.collection("public_users").document(uid),
                mapOf("postsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLikePost(postId: String, currentlyLiked: Boolean): Result<Unit> {
        val path = "posts/$postId/likes"
        return try {
            val uid = requireUserId()
            val postRef = db.collection("posts").document(postId)
            val likeRef = postRef.collection("likes").document(uid)
            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(likeRef)
                batch.update(postRef, mapOf("likesCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp()))
            } else {
                batch.set(likeRef, mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp()))
                batch.update(postRef, mapOf("likesCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun likePostIfNotLiked(postId: String, alreadyLiked: Boolean): Result<Unit> {
        if (alreadyLiked) return Result.success(Unit)
        return toggleLikePost(postId, currentlyLiked = false)
    }

    suspend fun addComment(
        postId: String,
        author: PublicUser,
        text: String,
        parentCommentId: String = ""
    ): Result<Unit> {
        var path = "posts/$postId/comments"
        return try {
            val uid = requireUserId()
            val clean = text.trim().take(500)
            require(clean.isNotEmpty()) { "Comment cannot be empty" }
            val postRef = db.collection("posts").document(postId)
            val commentRef = postRef.collection("comments").document()
            path = commentRef.path
            val payload = mapOf(
                "postId" to postId,
                "authorId" to uid,
                "authorName" to author.fullName.ifBlank { "Bobi User" }.take(80),
                "authorAvatarUrl" to author.avatarUrl.take(4000),
                "text" to clean,
                "parentCommentId" to parentCommentId.take(128),
                "likesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.set(commentRef, payload)
            batch.update(postRef, mapOf("commentsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleCommentLike(postId: String, commentId: String): Result<Unit> {
        val path = "posts/$postId/comments/$commentId"
        return try {
            val uid = requireUserId()
            val commentRef = db.collection("posts").document(postId).collection("comments").document(commentId)
            val likeRef = commentRef.collection("likes").document(uid)
            val exists = likeRef.get().await().exists()
            val batch = db.batch()
            if (exists) {
                batch.delete(likeRef)
                batch.update(commentRef, mapOf("likesCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp()))
            } else {
                batch.set(likeRef, mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp()))
                batch.update(commentRef, mapOf("likesCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun publishStory(
        author: PublicUser,
        mediaUrl: String,
        mediaType: String,
        filterName: String,
        musicTitle: String,
        musicUri: String,
        musicStartMs: Long,
        musicEndMs: Long,
        musicVolume: Double,
        speed: Double,
        rotationDeg: Long,
        cropRatio: String,
        caption: String,
        overlayTexts: List<String>,
        stickers: List<String>,
        pollQuestion: String,
        pollOptionA: String,
        pollOptionB: String,
        questionPrompt: String,
        highlighted: Boolean = false,
        highlightTitle: String = ""
    ): Result<String> {
        var path = "stories"
        return try {
            val uid = requireUserId()
            val ref = db.collection("stories").document()
            path = ref.path
            val expiresAt = System.currentTimeMillis() + 24L * 60L * 60L * 1000L
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to author.fullName.ifBlank { "Bobi User" }.take(80),
                "authorUsername" to author.username.ifBlank { "bobi" }.take(40),
                "authorAvatarUrl" to author.avatarUrl.take(4000),
                "mediaUrl" to mediaUrl.take(500000),
                "mediaType" to (if (mediaType == "video") "video" else "image"),
                "filterName" to filterName.take(60),
                "musicTitle" to musicTitle.take(120),
                "musicUri" to musicUri.take(2000),
                "musicStartMs" to musicStartMs.coerceAtLeast(0L),
                "musicEndMs" to musicEndMs.coerceAtLeast(0L),
                "musicVolume" to musicVolume.coerceIn(0.0, 1.0),
                "speed" to speed.coerceIn(0.25, 4.0),
                "rotationDeg" to rotationDeg.coerceIn(0L, 360L),
                "cropRatio" to cropRatio.take(20),
                "caption" to caption.take(500),
                "overlayTexts" to overlayTexts.take(20),
                "stickers" to stickers.take(20),
                "pollQuestion" to pollQuestion.take(200),
                "pollOptionA" to pollOptionA.take(80),
                "pollOptionB" to pollOptionB.take(80),
                "pollVotesA" to 0L,
                "pollVotesB" to 0L,
                "questionPrompt" to questionPrompt.take(200),
                "highlighted" to highlighted,
                "highlightTitle" to highlightTitle.take(60),
                "viewsCount" to 0L,
                "expiresAtMs" to expiresAt,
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

    suspend fun recordStoryView(storyId: String, viewer: PublicUser): Result<Unit> {
        val path = "stories/$storyId/views"
        return try {
            val uid = requireUserId()
            val storyRef = db.collection("stories").document(storyId)
            val viewRef = storyRef.collection("views").document(uid)
            val alreadyViewed = viewRef.get().await().exists()
            if (!alreadyViewed) {
                val batch = db.batch()
                batch.set(
                    viewRef,
                    mapOf(
                        "viewerId" to uid,
                        "viewerName" to viewer.fullName.ifBlank { "Bobi User" }.take(80),
                        "viewerAvatarUrl" to viewer.avatarUrl.take(4000),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    storyRef,
                    mapOf("viewsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
                )
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun voteStoryPoll(storyId: String, optionA: Boolean): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            requireUserId()
            val field = if (optionA) "pollVotesA" else "pollVotesB"
            db.collection("stories").document(storyId).update(
                mapOf(field to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleHighlightStory(storyId: String, highlight: Boolean, title: String = "Highlights"): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            requireUserId()
            db.collection("stories").document(storyId).update(
                mapOf(
                    "highlighted" to highlight,
                    "highlightTitle" to title.take(60),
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
}
