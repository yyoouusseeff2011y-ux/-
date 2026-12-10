package com.example.ui.profile

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.Post
import com.example.data.model.PublicUser
import com.example.data.model.Story
import com.example.data.model.UiState
import com.example.ui.BobiMainViewModel
import com.example.ui.components.BobiAvatar
import com.example.ui.components.BobiMediaImage
import com.example.ui.theme.BobiBeige
import com.example.ui.theme.BobiEspresso
import com.example.ui.theme.BobiLatte
import com.example.ui.theme.BobiYellow
import com.example.util.BobiSoundType
import com.example.util.LocalBobiStrings
import com.example.util.MediaStorageHelper
import com.example.util.SoundEffects
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    viewModel: BobiMainViewModel,
    targetUserId: String,
    isOtherUser: Boolean = false,
    onBack: (() -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onOpenQr: () -> Unit,
    onOpenChatWithUser: (String) -> Unit,
    onOpenPostDetail: (Post) -> Unit,
    onOpenStory: (Story) -> Unit,
    onInspectAvatar: (String) -> Unit
) {
    if (isOtherUser && onBack != null) {
        BackHandler { onBack() }
    }

    val context = LocalContext.current
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()
    val storageHelper = remember { MediaStorageHelper(context) }

    val allUsersState by viewModel.allUsersState.collectAsStateWithLifecycle()
    val privateUser by viewModel.currentPrivateUser.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val storiesState by viewModel.storiesState.collectAsStateWithLifecycle()

    val profileUser: PublicUser? = when (val state = allUsersState) {
        is UiState.Success -> state.data.firstOrNull { it.userId == targetUserId }
        else -> null
    } ?: if (!isOtherUser) viewModel.currentPublicUser.collectAsStateWithLifecycle().value else null

    val isMe = targetUserId == viewModel.currentUserId
    val isFollowing = followingIds.contains(targetUserId)
    val isBlocked = privateUser?.blockedUids?.contains(targetUserId) == true

    val allPosts = (postsState as? UiState.Success)?.data ?: emptyList()
    val userPosts = remember(allPosts, targetUserId) {
        allPosts.filter { it.authorId == targetUserId }
    }
    val savedPostIds = privateUser?.savedPostIds ?: emptyList()
    val savedPosts = remember(allPosts, savedPostIds) {
        allPosts.filter { savedPostIds.contains(it.id) }
    }
    val allStories = (storiesState as? UiState.Success)?.data ?: emptyList()
    val highlights = remember(allStories, targetUserId) {
        allStories.filter { it.authorId == targetUserId && (it.highlighted || it.expiresAtMs > System.currentTimeMillis()) }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (isOtherUser && onBack != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
                }
                Text(
                    text = "@${profileUser?.username.orEmpty()}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = {
                    scope.launch { viewModel.userRepo.toggleBlockUser(targetUserId, isBlocked) }
                }) {
                    Text(if (isBlocked) "Unblock" else "Block", color = BobiLatte)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BobiAvatar(
                    avatarUrl = profileUser?.avatarUrl.orEmpty(),
                    name = profileUser?.fullName ?: "Bobi",
                    size = 86.dp,
                    ringColor = BobiLatte,
                    isOnline = profileUser?.online == true,
                    onClick = { onInspectAvatar(profileUser?.avatarUrl.orEmpty()) },
                    onLongPressInspect = onInspectAvatar
                )

                Spacer(Modifier.width(18.dp))

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ProfileStat(count = userPosts.size.toLong(), label = strings.posts)
                    ProfileStat(count = profileUser?.followersCount ?: 0L, label = strings.followers)
                    ProfileStat(count = profileUser?.followingCount ?: 0L, label = strings.following)
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = profileUser?.fullName?.ifBlank { "Bobi User" } ?: "Bobi User",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "@${profileUser?.username?.ifBlank { "bobi" } ?: "bobi"}",
                style = MaterialTheme.typography.bodyMedium,
                color = BobiLatte
            )
            if (!profileUser?.bio.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = profileUser?.bio.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isMe) {
                    Button(
                        onClick = { SoundEffects.play(BobiSoundType.CLICK); showEditDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = BobiBeige, contentColor = BobiEspresso),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.weight(1f).testTag("edit_profile_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.editProfile, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    }
                    IconButton(
                        onClick = { SoundEffects.play(BobiSoundType.CLICK); onOpenQr() },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(BobiYellow)
                            .testTag("profile_qr_button")
                    ) {
                        Icon(Icons.Default.QrCode2, contentDescription = strings.qrCodeTitle, tint = BobiEspresso)
                    }
                    IconButton(
                        onClick = { SoundEffects.play(BobiSoundType.CLICK); onOpenSettings() },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(BobiBeige)
                            .testTag("profile_settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = strings.settingsTitle, tint = BobiEspresso)
                    }
                } else {
                    Button(
                        onClick = {
                            SoundEffects.play(BobiSoundType.FOLLOW)
                            scope.launch {
                                viewModel.userRepo.toggleFollow(targetUserId, isFollowing)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isFollowing) BobiBeige else BobiYellow,
                            contentColor = BobiEspresso
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.weight(1f).testTag("follow_toggle_button")
                    ) {
                        Text(if (isFollowing) strings.unfollow else strings.follow, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            SoundEffects.play(BobiSoundType.OPEN_CHAT)
                            onOpenChatWithUser(targetUserId)
                        },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.weight(1f).testTag("message_user_button")
                    ) {
                        Text(strings.messagesTitle, color = BobiLatte, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = BobiLatte,
            indicator = { positions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(positions[selectedTab]),
                    color = BobiLatte
                )
            }
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                icon = { Icon(Icons.Default.GridOn, contentDescription = strings.posts, tint = if (selectedTab == 0) BobiLatte else MaterialTheme.colorScheme.onSurfaceVariant) }
            )
            if (isMe) {
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Bookmark, contentDescription = strings.savedTab, tint = if (selectedTab == 1) BobiLatte else MaterialTheme.colorScheme.onSurfaceVariant) }
                )
            }
            Tab(
                selected = selectedTab == (if (isMe) 2 else 1),
                onClick = { selectedTab = if (isMe) 2 else 1 },
                icon = { Icon(Icons.Default.Star, contentDescription = strings.highlightsTab, tint = if (selectedTab == (if (isMe) 2 else 1)) BobiLatte else MaterialTheme.colorScheme.onSurfaceVariant) }
            )
        }

        val showHighlights = (isMe && selectedTab == 2) || (!isMe && selectedTab == 1)
        val gridPosts = if (isMe && selectedTab == 1) savedPosts else userPosts

        if (showHighlights) {
            if (highlights.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(strings.highlightsTab, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(highlights, key = { it.id }) { story ->
                        Box(
                            modifier = Modifier
                                .aspectRatio(0.75f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(2.dp, BobiLatte, RoundedCornerShape(12.dp))
                                .clickable { onOpenStory(story) }
                        ) {
                            BobiMediaImage(
                                mediaUrl = story.mediaUrl,
                                contentDescription = story.highlightTitle,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                color = BobiEspresso.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.align(Alignment.BottomCenter).padding(4.dp)
                            ) {
                                Text(
                                    text = story.highlightTitle.ifBlank { story.filterName },
                                    color = com.example.ui.theme.BobiWhite,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (gridPosts.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(if (isMe && selectedTab == 1) strings.savedTab else strings.posts, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(gridPosts, key = { it.id }) { post ->
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(BobiBeige)
                                .clickable { onOpenPostDetail(post) }
                        ) {
                            BobiMediaImage(
                                mediaUrl = post.mediaUrl,
                                contentDescription = post.caption,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (post.mediaType == "video") {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Video",
                                    tint = BobiYellow,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(BobiEspresso.copy(alpha = 0.6f))
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog && profileUser != null) {
        EditProfileDialog(
            initialUser = profileUser,
            onDismiss = { showEditDialog = false },
            onSave = { name, handle, bioText, pickedUri ->
                scope.launch {
                    val uploaded = if (pickedUri != null) {
                        storageHelper.uploadImageUri(pickedUri, "avatars/${viewModel.currentUserId}", 512).getOrNull()
                    } else null
                    val res = viewModel.userRepo.updateProfile(name, handle, bioText, uploaded)
                    if (res.isSuccess) {
                        Toast.makeText(context, strings.save, Toast.LENGTH_SHORT).show()
                        showEditDialog = false
                    } else {
                        Toast.makeText(context, res.exceptionOrNull()?.localizedMessage ?: "Error", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }
}

@Composable
private fun ProfileStat(count: Long, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EditProfileDialog(
    initialUser: PublicUser,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Uri?) -> Unit
) {
    val strings = LocalBobiStrings.current
    var name by remember { mutableStateOf(initialUser.fullName) }
    var username by remember { mutableStateOf(initialUser.username) }
    var bio by remember { mutableStateOf(initialUser.bio) }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pickedUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.editProfile, fontWeight = FontWeight.Bold) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .border(2.dp, BobiLatte, CircleShape)
                        .clickable {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                ) {
                    if (pickedUri != null) {
                        AsyncImage(model = pickedUri, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        BobiMediaImage(mediaUrl = initialUser.avatarUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.fullName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(strings.username) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text(strings.bio) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isSaving = true
                    onSave(name, username, bio, pickedUri)
                },
                enabled = !isSaving && name.isNotBlank() && username.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso)
            ) {
                if (isSaving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text(strings.save, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = BobiLatte)
            }
        }
    )
}
