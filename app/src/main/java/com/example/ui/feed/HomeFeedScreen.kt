package com.example.ui.feed

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Chat
import com.example.data.model.Comment
import com.example.data.model.LiveStream
import com.example.data.model.Post
import com.example.data.model.PublicUser
import com.example.data.model.Story
import com.example.data.model.UiState
import com.example.ui.BobiMainViewModel
import com.example.ui.components.BobiAvatar
import com.example.ui.components.BobiMediaImage
import com.example.ui.components.LatteHeartBurstOverlay
import com.example.ui.theme.BobiBeige
import com.example.ui.theme.BobiBlush
import com.example.ui.theme.BobiEspresso
import com.example.ui.theme.BobiGrayRing
import com.example.ui.theme.BobiLatte
import com.example.ui.theme.BobiWhite
import com.example.ui.theme.BobiYellow
import com.example.util.BobiSoundType
import com.example.util.GallerySaver
import com.example.util.LocalBobiStrings
import com.example.util.SoundEffects
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeFeedScreen(
    viewModel: BobiMainViewModel,
    onOpenCameraForStory: () -> Unit,
    onOpenCameraForPost: () -> Unit,
    onOpenStory: (Story) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onJoinLiveStream: (LiveStream) -> Unit,
    onOpenBluetoothShare: () -> Unit,
    onInspectAvatar: (String) -> Unit
) {
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()

    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val storiesState by viewModel.storiesState.collectAsStateWithLifecycle()
    val liveStreamsState by viewModel.liveStreamsState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentPublicUser.collectAsStateWithLifecycle()
    val privateUser by viewModel.currentPrivateUser.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val allUsersState by viewModel.allUsersState.collectAsStateWithLifecycle()
    val viewedStoryIds by viewModel.viewedStoryIds.collectAsStateWithLifecycle()

    var commentsSheetPost by remember { mutableStateOf<Post?>(null) }
    var shareSheetPost by remember { mutableStateOf<Post?>(null) }

    val blockedUids = privateUser?.blockedUids?.toSet() ?: emptySet()
    val savedPostIds = privateUser?.savedPostIds?.toSet() ?: emptySet()
    val allUsersMap = ((allUsersState as? UiState.Success)?.data ?: emptyList()).associateBy { it.userId }

    val stories = ((storiesState as? UiState.Success)?.data ?: emptyList())
        .filter { !blockedUids.contains(it.authorId) }
    val liveStreams = ((liveStreamsState as? UiState.Success)?.data ?: emptyList())
        .filter { !blockedUids.contains(it.hostId) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 104.dp)
    ) {
        // 1. Stories Strip
        item(key = "stories_row") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "add_story_card") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(72.dp)
                            .clickable {
                                SoundEffects.play(BobiSoundType.CAMERA)
                                onOpenCameraForStory()
                            }
                            .testTag("add_story_button")
                    ) {
                        Box(modifier = Modifier.size(66.dp)) {
                            BobiAvatar(
                                avatarUrl = currentUser?.avatarUrl.orEmpty(),
                                name = currentUser?.fullName ?: strings.addStory,
                                size = 66.dp,
                                ringColor = BobiBeige,
                                onClick = {
                                    SoundEffects.play(BobiSoundType.CAMERA)
                                    onOpenCameraForStory()
                                },
                                onLongPressInspect = onInspectAvatar
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(BobiYellow)
                                    .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = BobiEspresso, modifier = Modifier.size(14.dp))
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(strings.addStory, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                items(stories, key = { it.id }) { story ->
                    val isViewed = viewedStoryIds.contains(story.id)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(72.dp)
                            .clickable {
                                SoundEffects.play(BobiSoundType.CLICK)
                                viewModel.markStoryViewed(story)
                                onOpenStory(story)
                            }
                            .testTag("story_item_${story.id}")
                    ) {
                        BobiAvatar(
                            avatarUrl = story.authorAvatarUrl,
                            name = story.authorName,
                            size = 66.dp,
                            ringColor = if (isViewed) BobiGrayRing else BobiLatte,
                            onClick = {
                                SoundEffects.play(BobiSoundType.CLICK)
                                viewModel.markStoryViewed(story)
                                onOpenStory(story)
                            },
                            onLongPressInspect = onInspectAvatar
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(story.authorName, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // 2. Active Live Streams Bar
        if (liveStreams.isNotEmpty()) {
            item(key = "live_streams_bar") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(liveStreams, key = { it.id }) { stream ->
                        Surface(
                            color = BobiBlush,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .border(1.5.dp, BobiLatte, RoundedCornerShape(18.dp))
                                .clickable {
                                    SoundEffects.play(BobiSoundType.OPEN_CHAT)
                                    onJoinLiveStream(stream)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Videocam, contentDescription = null, tint = BobiEspresso, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("${strings.liveNow}: ${stream.hostName}", color = BobiEspresso, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        // 3. Posts Feed
        when (val state = postsState) {
            is UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = BobiLatte)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        color = BobiBlush,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(16.dp)
                    ) {
                        Text(state.message, color = BobiEspresso, modifier = Modifier.padding(16.dp))
                    }
                }
            }
            is UiState.Success -> {
                val visiblePosts = state.data.filter { post ->
                    if (blockedUids.contains(post.authorId)) return@filter false
                    val author = allUsersMap[post.authorId]
                    if (author?.privateAccount == true && post.authorId != viewModel.currentUserId && !followingIds.contains(post.authorId)) {
                        false
                    } else true
                }

                if (visiblePosts.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(26.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth().padding(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(strings.feedEmptyTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(8.dp))
                                Text(strings.feedEmptySubtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(16.dp))
                                Button(
                                    onClick = { SoundEffects.play(BobiSoundType.CAMERA); onOpenCameraForPost() },
                                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso),
                                    shape = RoundedCornerShape(22.dp)
                                ) {
                                    Text(strings.capturePhoto, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    items(visiblePosts, key = { it.id }) { post ->
                        BobiPostCard(
                            post = post,
                            viewModel = viewModel,
                            isSaved = savedPostIds.contains(post.id),
                            onUserClick = { onOpenUserProfile(post.authorId) },
                            onInspectAvatar = onInspectAvatar,
                            onCommentClick = {
                                SoundEffects.play(BobiSoundType.COMMENT)
                                commentsSheetPost = post
                            },
                            onShareClick = {
                                SoundEffects.play(BobiSoundType.SHARE)
                                shareSheetPost = post
                            },
                            onSaveToggle = { currentlySaved ->
                                SoundEffects.play(BobiSoundType.CLICK)
                                scope.launch {
                                    viewModel.userRepo.toggleSavedPost(post.id, currentlySaved)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    commentsSheetPost?.let { post ->
        CommentsBottomSheet(
            post = post,
            viewModel = viewModel,
            onDismiss = { commentsSheetPost = null },
            onUserClick = { uid ->
                commentsSheetPost = null
                onOpenUserProfile(uid)
            },
            onInspectAvatar = onInspectAvatar
        )
    }

    shareSheetPost?.let { post ->
        SharePostBottomSheet(
            post = post,
            viewModel = viewModel,
            onDismiss = { shareSheetPost = null },
            onOpenBluetooth = {
                shareSheetPost = null
                onOpenBluetoothShare()
            }
        )
    }
}

@Composable
fun BobiPostCard(
    post: Post,
    viewModel: BobiMainViewModel,
    isSaved: Boolean,
    onUserClick: () -> Unit,
    onInspectAvatar: (String) -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    onSaveToggle: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()

    val likeUids by viewModel.feedRepo.observePostLikes(post.id)
        .collectAsStateWithLifecycle(initialValue = emptySet())
    val isLiked = likeUids.contains(viewModel.currentUserId)

    var showHeartBurst by remember { mutableStateOf(false) }
    var heartPopTrigger by remember { mutableStateOf(false) }

    val heartScale by animateFloatAsState(
        targetValue = if (heartPopTrigger) 1.35f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "heartPop"
    )

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(750)
            showHeartBurst = false
        }
    }

    LaunchedEffect(heartPopTrigger) {
        if (heartPopTrigger) {
            delay(220)
            heartPopTrigger = false
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .shadow(4.dp, RoundedCornerShape(24.dp), ambientColor = BobiBeige, spotColor = BobiLatte),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column {
            // Post Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BobiAvatar(
                    avatarUrl = post.authorAvatarUrl,
                    name = post.authorName,
                    size = 42.dp,
                    ringColor = BobiBeige,
                    onClick = onUserClick,
                    onLongPressInspect = onInspectAvatar
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f).clickable { onUserClick() }) {
                    Text(post.authorName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("@${post.authorUsername}", style = MaterialTheme.typography.labelSmall, color = BobiLatte)
                }
            }

            // Media Area with Double-Tap Latte Heart Burst
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(BobiBeige)
                    .pointerInput(post.id, isLiked) {
                        detectTapGestures(
                            onDoubleTap = {
                                SoundEffects.play(BobiSoundType.LIKE)
                                showHeartBurst = true
                                heartPopTrigger = true
                                scope.launch {
                                    viewModel.feedRepo.likePostIfNotLiked(post.id, isLiked)
                                }
                            }
                        )
                    }
            ) {
                if (post.mediaType == "video") {
                    BobiVideoPlayer(
                        videoUrl = post.mediaUrl,
                        modifier = Modifier.fillMaxSize(),
                        initialMuted = true,
                        onDoubleTap = {
                            SoundEffects.play(BobiSoundType.LIKE)
                            showHeartBurst = true
                            heartPopTrigger = true
                            scope.launch {
                                viewModel.feedRepo.likePostIfNotLiked(post.id, isLiked)
                            }
                        }
                    )
                } else {
                    BobiMediaImage(
                        mediaUrl = post.mediaUrl,
                        contentDescription = post.caption,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                LatteHeartBurstOverlay(
                    visible = showHeartBurst,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // Action Bar: Heart + Count, Comment + Count, Share, Download, Save
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            SoundEffects.play(BobiSoundType.LIKE)
                            heartPopTrigger = true
                            scope.launch {
                                viewModel.feedRepo.toggleLikePost(post.id, isLiked)
                            }
                        },
                        modifier = Modifier.size(48.dp).testTag("like_button_${post.id}")
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "Like",
                            tint = BobiLatte,
                            modifier = Modifier.size(26.dp).graphicsLayer(scaleX = heartScale, scaleY = heartScale)
                        )
                    }
                    Text(
                        text = post.likesCount.coerceAtLeast(likeUids.size.toLong()).toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = BobiLatte
                    )

                    Spacer(Modifier.width(8.dp))

                    IconButton(
                        onClick = onCommentClick,
                        modifier = Modifier.size(48.dp).testTag("comment_button_${post.id}")
                    ) {
                        Icon(Icons.Default.ChatBubbleOutline, contentDescription = strings.comments, tint = MaterialTheme.colorScheme.onSurface)
                    }
                    Text(
                        text = post.commentsCount.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.width(4.dp))

                    IconButton(
                        onClick = onShareClick,
                        modifier = Modifier.size(48.dp).testTag("share_button_${post.id}")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = strings.shareToBobi, tint = MaterialTheme.colorScheme.onSurface)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            SoundEffects.play(BobiSoundType.CLICK)
                            scope.launch {
                                val res = GallerySaver.saveMediaUrlToGallery(
                                    context,
                                    post.mediaUrl,
                                    isVideo = post.mediaType == "video"
                                )
                                Toast.makeText(
                                    context,
                                    if (res.isSuccess) strings.savedToGallery else (res.exceptionOrNull()?.localizedMessage ?: "Error"),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier.size(48.dp).testTag("download_button_${post.id}")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = strings.download, tint = MaterialTheme.colorScheme.onSurface)
                    }

                    IconButton(
                        onClick = { onSaveToggle(isSaved) },
                        modifier = Modifier.size(48.dp).testTag("save_button_${post.id}")
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = strings.save,
                            tint = if (isSaved) BobiLatte else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (post.caption.isNotBlank()) {
                Text(
                    text = post.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsBottomSheet(
    post: Post,
    viewModel: BobiMainViewModel,
    onDismiss: () -> Unit,
    onUserClick: (String) -> Unit,
    onInspectAvatar: (String) -> Unit
) {
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()
    val comments by viewModel.feedRepo.observeComments(post.id)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val currentUser by viewModel.currentPublicUser.collectAsStateWithLifecycle()

    var input by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<Comment?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(strings.comments, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))

            LazyColumn(modifier = Modifier.height(300.dp)) {
                items(comments, key = { it.id }) { comment ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .padding(start = if (comment.parentCommentId.isNotBlank()) 28.dp else 0.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        BobiAvatar(
                            avatarUrl = comment.authorAvatarUrl,
                            name = comment.authorName,
                            size = 34.dp,
                            onClick = { onUserClick(comment.authorId) },
                            onLongPressInspect = onInspectAvatar
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(comment.authorName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                            Text(comment.text, style = MaterialTheme.typography.bodyMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { replyingTo = comment }) {
                                    Text(strings.reply, color = BobiLatte, style = MaterialTheme.typography.labelSmall)
                                }
                                TextButton(onClick = {
                                    SoundEffects.play(BobiSoundType.LIKE)
                                    scope.launch { viewModel.feedRepo.toggleCommentLike(post.id, comment.id) }
                                }) {
                                    Icon(Icons.Default.Favorite, contentDescription = null, tint = BobiLatte, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(comment.likesCount.toString(), color = BobiLatte, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            if (replyingTo != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(BobiBeige.copy(alpha = 0.4f), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${strings.reply}: @${replyingTo?.authorName}", style = MaterialTheme.typography.labelSmall)
                    TextButton(onClick = { replyingTo = null }) { Text(strings.cancel, color = BobiLatte) }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(strings.writeComment) },
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val text = input.trim()
                        if (text.isNotEmpty()) {
                            SoundEffects.play(BobiSoundType.SEND)
                            val author = currentUser ?: PublicUser(userId = viewModel.currentUserId, fullName = "Bobi User")
                            val parentId = replyingTo?.id.orEmpty()
                            input = ""
                            replyingTo = null
                            scope.launch {
                                viewModel.feedRepo.addComment(post.id, author, text, parentId)
                            }
                        }
                    },
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(BobiYellow)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.send, tint = BobiEspresso)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharePostBottomSheet(
    post: Post,
    viewModel: BobiMainViewModel,
    onDismiss: () -> Unit,
    onOpenBluetooth: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()
    val usersState by viewModel.allUsersState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentPublicUser.collectAsStateWithLifecycle()
    val friends = ((usersState as? UiState.Success)?.data ?: emptyList()).filter { it.userId != viewModel.currentUserId }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(strings.shareToBobi, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))

            if (friends.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(friends, key = { it.userId }) { friend ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(74.dp)
                                .clickable {
                                    SoundEffects.play(BobiSoundType.SEND)
                                    scope.launch {
                                        val chatId = viewModel.chatRepo.getOrCreateDirectChat(friend.userId).getOrNull()
                                        if (chatId != null) {
                                            val sender = currentUser ?: PublicUser(userId = viewModel.currentUserId, fullName = "Bobi User")
                                            val chat = Chat(id = chatId, memberUids = listOf(viewModel.currentUserId, friend.userId))
                                            viewModel.chatRepo.sendMessage(
                                                chat = chat,
                                                sender = sender,
                                                messageType = "shared_post",
                                                text = post.caption.ifBlank { post.authorName },
                                                mediaUrl = post.mediaUrl,
                                                sharedPostId = post.id
                                            )
                                            Toast.makeText(context, "${strings.send} -> ${friend.fullName}", Toast.LENGTH_SHORT).show()
                                        }
                                        onDismiss()
                                    }
                                }
                        ) {
                            BobiAvatar(avatarUrl = friend.avatarUrl, name = friend.fullName, size = 54.dp, ringColor = BobiYellow)
                            Spacer(Modifier.height(4.dp))
                            Text(friend.fullName, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Button(
                    onClick = onOpenBluetooth,
                    colors = ButtonDefaults.buttonColors(containerColor = BobiBeige, contentColor = BobiEspresso),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.shareBluetooth)
                }

                Button(
                    onClick = {
                        SoundEffects.play(BobiSoundType.SHARE)
                        val shareText = "Check out this Bobi post by @${post.authorUsername}: https://bobi.app/post/${post.id}"
                        val waIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            setPackage("com.whatsapp")
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        try {
                            context.startActivity(waIntent)
                        } catch (_: Exception) {
                            val fallback = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(fallback, strings.shareWhatsapp))
                        }
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text(strings.shareWhatsapp, fontWeight = FontWeight.Bold)
                }

                IconButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Bobi Post", "https://bobi.app/post/${post.id}"))
                        Toast.makeText(context, strings.linkCopied, Toast.LENGTH_SHORT).show()
                        onDismiss()
                    },
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(BobiBeige)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = strings.copyLink, tint = BobiEspresso)
                }
            }
        }
    }
}
