package com.example.ui.stories

import android.media.MediaPlayer
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Chat
import com.example.data.model.PublicUser
import com.example.data.model.Story
import com.example.ui.BobiMainViewModel
import com.example.ui.components.BobiAvatar
import com.example.ui.components.BobiMediaImage
import com.example.ui.components.LatteHeartBurstOverlay
import com.example.ui.feed.BobiVideoPlayer
import com.example.ui.theme.BobiBeige
import com.example.ui.theme.BobiEspresso
import com.example.ui.theme.BobiLatte
import com.example.ui.theme.BobiWhite
import com.example.ui.theme.BobiYellow
import com.example.util.BobiSoundType
import com.example.util.LocalBobiStrings
import com.example.util.SoundEffects
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryViewerDialog(
    story: Story,
    viewModel: BobiMainViewModel,
    onDismiss: () -> Unit,
    onInspectAvatar: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()
    val currentUser by viewModel.currentPublicUser.collectAsStateWithLifecycle()
    val viewers by viewModel.feedRepo.observeStoryViews(story.id)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var replyText by remember { mutableStateOf("") }
    var showViewersSheet by remember { mutableStateOf(false) }
    var showHeartBurst by remember { mutableStateOf(false) }

    val isOwner = story.authorId == viewModel.currentUserId

    DisposableEffect(story.id) {
        val player = if (story.musicUri.isNotBlank()) {
            try {
                MediaPlayer.create(context, Uri.parse(story.musicUri))?.apply {
                    val vol = story.musicVolume.toFloat().coerceIn(0f, 1f)
                    setVolume(vol, vol)
                    isLooping = true
                    start()
                }
            } catch (_: Exception) {
                null
            }
        } else null
        onDispose {
            player?.release()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            if (story.mediaType == "video") {
                BobiVideoPlayer(
                    videoUrl = story.mediaUrl,
                    playbackSpeed = story.speed.toFloat(),
                    initialMuted = false,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(rotationZ = story.rotationDeg.toFloat())
                )
            } else {
                BobiMediaImage(
                    mediaUrl = story.mediaUrl,
                    contentDescription = story.caption,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(rotationZ = story.rotationDeg.toFloat())
                )
            }

            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BobiAvatar(
                        avatarUrl = story.authorAvatarUrl,
                        name = story.authorName,
                        size = 40.dp,
                        ringColor = BobiLatte,
                        onLongPressInspect = onInspectAvatar
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(story.authorName, color = Color.White, fontWeight = FontWeight.Bold)
                        if (story.musicTitle.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.MusicNote, contentDescription = null, tint = BobiYellow, modifier = Modifier.size(14.dp))
                                Text(story.musicTitle, color = BobiYellow, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isOwner) {
                        IconButton(onClick = {
                            scope.launch {
                                viewModel.feedRepo.toggleHighlightStory(story.id, !story.highlighted)
                                Toast.makeText(context, strings.highlightsTab, Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(Icons.Default.Star, contentDescription = strings.highlightsTab, tint = if (story.highlighted) BobiYellow else Color.White)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = strings.cancel, tint = Color.White)
                    }
                }
            }

            // Story Overlays, Poll & Question
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (story.stickers.isNotEmpty()) {
                    Text(story.stickers.joinToString(" "), fontSize = 32.sp)
                }
                story.overlayTexts.forEach { txt ->
                    Surface(color = BobiEspresso.copy(alpha = 0.65f), shape = RoundedCornerShape(12.dp)) {
                        Text(txt, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                }
                if (story.pollQuestion.isNotBlank()) {
                    Surface(color = BobiWhite.copy(alpha = 0.94f), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(story.pollQuestion, color = BobiEspresso, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { scope.launch { viewModel.feedRepo.voteStoryPoll(story.id, true) } },
                                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso)
                                ) {
                                    Text("${story.pollOptionA.ifBlank { "Yes" }} (${story.pollVotesA})")
                                }
                                Button(
                                    onClick = { scope.launch { viewModel.feedRepo.voteStoryPoll(story.id, false) } },
                                    colors = ButtonDefaults.buttonColors(containerColor = BobiBeige, contentColor = BobiEspresso)
                                ) {
                                    Text("${story.pollOptionB.ifBlank { "No" }} (${story.pollVotesB})")
                                }
                            }
                        }
                    }
                }
                if (story.questionPrompt.isNotBlank()) {
                    var questionAnswer by remember { mutableStateOf("") }
                    Surface(color = BobiBeige.copy(alpha = 0.94f), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(story.questionPrompt, color = BobiEspresso, fontWeight = FontWeight.Bold)
                            if (!isOwner) {
                                Spacer(Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = questionAnswer,
                                        onValueChange = { questionAnswer = it },
                                        placeholder = { Text(strings.reply) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Button(
                                        onClick = {
                                            val ans = questionAnswer.trim()
                                            if (ans.isNotEmpty()) {
                                                SoundEffects.play(BobiSoundType.SEND)
                                                questionAnswer = ""
                                                scope.launch {
                                                    val chatId = viewModel.chatRepo.getOrCreateDirectChat(story.authorId).getOrNull()
                                                    if (chatId != null) {
                                                        val sender = currentUser ?: PublicUser(userId = viewModel.currentUserId, fullName = "Bobi User")
                                                        val chat = Chat(id = chatId, memberUids = listOf(viewModel.currentUserId, story.authorId))
                                                        viewModel.chatRepo.sendMessage(chat, sender, "story_reply", text = "${story.questionPrompt}: $ans", mediaUrl = story.mediaUrl)
                                                        Toast.makeText(context, strings.send, Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso)
                                    ) {
                                        Text(strings.send, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LatteHeartBurstOverlay(visible = showHeartBurst, modifier = Modifier.align(Alignment.Center))

            // Bottom: Viewers list (for owner) or Reply + Heart reaction (for viewers)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isOwner) {
                    Surface(
                        color = Color.White.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.clickable { showViewersSheet = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, tint = BobiYellow)
                            Spacer(Modifier.width(8.dp))
                            Text("${viewers.size} ${strings.viewers}", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        placeholder = { Text(strings.reply, color = Color.White.copy(alpha = 0.7f)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = BobiYellow,
                            unfocusedBorderColor = BobiLatte
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            val msg = replyText.trim()
                            if (msg.isNotEmpty()) {
                                SoundEffects.play(BobiSoundType.SEND)
                                replyText = ""
                                scope.launch {
                                    val chatId = viewModel.chatRepo.getOrCreateDirectChat(story.authorId).getOrNull()
                                    if (chatId != null) {
                                        val sender = currentUser ?: PublicUser(userId = viewModel.currentUserId, fullName = "Bobi User")
                                        val chat = Chat(id = chatId, memberUids = listOf(viewModel.currentUserId, story.authorId))
                                        viewModel.chatRepo.sendMessage(chat, sender, "story_reply", text = msg, mediaUrl = story.mediaUrl)
                                        Toast.makeText(context, strings.send, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        },
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(BobiYellow)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.send, tint = BobiEspresso)
                    }
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            SoundEffects.play(BobiSoundType.LIKE)
                            scope.launch {
                                showHeartBurst = true
                                val chatId = viewModel.chatRepo.getOrCreateDirectChat(story.authorId).getOrNull()
                                if (chatId != null) {
                                    val sender = currentUser ?: PublicUser(userId = viewModel.currentUserId, fullName = "Bobi User")
                                    val chat = Chat(id = chatId, memberUids = listOf(viewModel.currentUserId, story.authorId))
                                    viewModel.chatRepo.sendMessage(chat, sender, "story_reply", text = "🤎", mediaUrl = story.mediaUrl)
                                }
                                delay(700)
                                showHeartBurst = false
                            }
                        },
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f))
                    ) {
                        Icon(Icons.Default.Favorite, contentDescription = "Heart", tint = BobiLatte)
                    }
                }
            }
        }
    }

    if (showViewersSheet) {
        ModalBottomSheet(onDismissRequest = { showViewersSheet = false }) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("${strings.viewers} (${viewers.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    items(viewers, key = { it.viewerId }) { viewer ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BobiAvatar(avatarUrl = viewer.viewerAvatarUrl, name = viewer.viewerName, size = 40.dp, onLongPressInspect = onInspectAvatar)
                            Spacer(Modifier.width(10.dp))
                            Text(viewer.viewerName, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
