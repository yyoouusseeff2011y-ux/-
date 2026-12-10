package com.example.ui.messages

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Chat
import com.example.data.model.ChatMessage
import com.example.data.model.PublicUser
import com.example.data.model.UiState
import com.example.ui.BobiMainViewModel
import com.example.ui.components.BobiAvatar
import com.example.ui.components.BobiMediaImage
import com.example.ui.feed.BobiVideoPlayer
import com.example.ui.theme.BobiBeige
import com.example.ui.theme.BobiBlush
import com.example.ui.theme.BobiEspresso
import com.example.ui.theme.BobiLatte
import com.example.ui.theme.BobiWhite
import com.example.ui.theme.BobiYellow
import com.example.util.BobiSoundType
import com.example.util.LocalBobiStrings
import com.example.util.MediaStorageHelper
import com.example.util.SoundEffects
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    chatId: String,
    viewModel: BobiMainViewModel,
    onBack: () -> Unit,
    onStartCall: (Chat, String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onInspectAvatar: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()
    val storageHelper = remember { MediaStorageHelper(context) }

    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val usersState by viewModel.allUsersState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentPublicUser.collectAsStateWithLifecycle()
    val messages by viewModel.chatRepo.observeMessages(chatId)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val allChats = (chatsState as? UiState.Success)?.data ?: emptyList()
    val chat = allChats.firstOrNull { it.id == chatId }
        ?: Chat(id = chatId, memberUids = listOf(viewModel.currentUserId))
    val allUsers = (usersState as? UiState.Success)?.data ?: emptyList()
    val usersMap = allUsers.associateBy { it.userId }

    val otherUid = chat.memberUids.firstOrNull { it != viewModel.currentUserId }
    val otherUser = otherUid?.let { usersMap[it] }
    val title = if (chat.groupChat) chat.title.ifBlank { "Bobi Group" } else (otherUser?.fullName ?: "Bobi")
    val headerAvatar = if (chat.groupChat) chat.photoUrl else (otherUser?.avatarUrl ?: "")

    var textInput by remember { mutableStateOf("") }
    var showStickerTray by remember { mutableStateOf(false) }
    var showGroupSheet by remember { mutableStateOf(false) }
    var isUploadingMedia by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }

    // Voice Recording state
    var isRecordingVoice by remember { mutableStateOf(false) }
    var activeRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordedVoiceFile by remember { mutableStateOf<File?>(null) }
    var recordingStartMs by remember { mutableStateOf(0L) }
    val recordedWaveform = remember { mutableStateListOf<Long>() }

    // Voice Playback state
    var playingMsgId by remember { mutableStateOf<String?>(null) }
    var voicePlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try { activeRecorder?.release() } catch (_: Exception) {}
            try { voicePlayer?.release() } catch (_: Exception) {}
        }
    }

    LaunchedEffect(isRecordingVoice) {
        if (isRecordingVoice) {
            while (isRecordingVoice) {
                val amp = try {
                    ((activeRecorder?.maxAmplitude ?: 1000) / 300L).coerceIn(4L, 40L)
                } catch (_: Exception) {
                    10L
                }
                recordedWaveform.add(amp)
                delay(150)
            }
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) Toast.makeText(context, "Microphone permission required", Toast.LENGTH_SHORT).show()
    }

    val mediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val isVid = mime.startsWith("video")
            isUploadingMedia = true
            uploadProgress = 0.05f
            scope.launch {
                val upload = if (isVid) {
                    storageHelper.uploadFileUri(uri, "chats/$chatId", "mp4") { uploadProgress = it }
                } else {
                    storageHelper.uploadImageUri(uri, "chats/$chatId") { uploadProgress = it }
                }
                isUploadingMedia = false
                val url = upload.getOrNull()
                if (url != null) {
                    SoundEffects.play(BobiSoundType.SEND)
                    val sender = currentUser ?: PublicUser(userId = viewModel.currentUserId, fullName = "Bobi")
                    viewModel.chatRepo.sendMessage(
                        chat = chat,
                        sender = sender,
                        messageType = if (isVid) "video" else "image",
                        mediaUrl = url
                    )
                } else {
                    Toast.makeText(context, upload.exceptionOrNull()?.localizedMessage ?: "Upload failed", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "bobi_file"
            isUploadingMedia = true
            uploadProgress = 0.05f
            scope.launch {
                val ext = fileName.substringAfterLast('.', "bin")
                val upload = storageHelper.uploadFileUri(uri, "chats/$chatId/files", ext) { uploadProgress = it }
                isUploadingMedia = false
                val url = upload.getOrNull()
                if (url != null) {
                    SoundEffects.play(BobiSoundType.SEND)
                    val sender = currentUser ?: PublicUser(userId = viewModel.currentUserId, fullName = "Bobi")
                    viewModel.chatRepo.sendMessage(
                        chat = chat,
                        sender = sender,
                        messageType = "file",
                        mediaUrl = url,
                        fileName = fileName
                    )
                } else {
                    Toast.makeText(context, upload.exceptionOrNull()?.localizedMessage ?: "Upload failed", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Chat Header
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                BobiAvatar(
                    avatarUrl = headerAvatar,
                    name = title,
                    size = 42.dp,
                    ringColor = BobiLatte,
                    isOnline = !chat.groupChat && otherUser?.online == true,
                    onClick = { if (!chat.groupChat && otherUid != null) onOpenUserProfile(otherUid) },
                    onLongPressInspect = onInspectAvatar
                )
                Spacer(Modifier.width(10.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            if (chat.groupChat) showGroupSheet = true
                            else if (otherUid != null) onOpenUserProfile(otherUid)
                        }
                ) {
                    Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = if (chat.groupChat) "${chat.memberUids.size} ${strings.users}" else if (otherUser?.online == true) strings.online else strings.offline,
                        style = MaterialTheme.typography.labelSmall,
                        color = BobiLatte
                    )
                }

                IconButton(
                    onClick = { SoundEffects.play(BobiSoundType.CLICK); onStartCall(chat, "audio") },
                    modifier = Modifier.size(48.dp).testTag("chat_audio_call_button")
                ) {
                    Icon(Icons.Default.Call, contentDescription = "Voice Call", tint = BobiLatte)
                }
                IconButton(
                    onClick = { SoundEffects.play(BobiSoundType.CLICK); onStartCall(chat, "video") },
                    modifier = Modifier.size(48.dp).testTag("chat_video_call_button")
                ) {
                    Icon(Icons.Default.Videocam, contentDescription = "Video Call", tint = BobiLatte)
                }
                if (chat.groupChat) {
                    IconButton(
                        onClick = { showGroupSheet = true },
                        modifier = Modifier.size(48.dp).testTag("group_manage_button")
                    ) {
                        Icon(Icons.Default.Group, contentDescription = strings.groupsTab, tint = BobiEspresso)
                    }
                }
            }
        }

        if (isUploadingMedia) {
            LinearProgressIndicator(
                progress = { uploadProgress },
                color = BobiYellow,
                trackColor = BobiBeige,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Messages List
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val isMine = msg.senderId == viewModel.currentUserId
                MessageBubble(
                    message = msg,
                    isMine = isMine,
                    isGroup = chat.groupChat,
                    isPlayingVoice = playingMsgId == msg.id,
                    onPlayVoiceToggle = {
                        if (playingMsgId == msg.id) {
                            voicePlayer?.stop()
                            voicePlayer?.release()
                            voicePlayer = null
                            playingMsgId = null
                        } else {
                            voicePlayer?.release()
                            playingMsgId = msg.id
                            try {
                                voicePlayer = MediaPlayer().apply {
                                    setDataSource(msg.mediaUrl)
                                    setOnPreparedListener { start() }
                                    setOnCompletionListener {
                                        playingMsgId = null
                                        release()
                                        voicePlayer = null
                                    }
                                    prepareAsync()
                                }
                            } catch (_: Exception) {
                                playingMsgId = null
                            }
                        }
                    },
                    onOpenFile = {
                        if (msg.mediaUrl.isNotBlank()) {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(msg.mediaUrl)))
                            } catch (_: Exception) {
                                Toast.makeText(context, msg.fileName, Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onInspectAvatar = onInspectAvatar
                )
            }
        }

        if (showStickerTray) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BobiBeige.copy(alpha = 0.45f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(listOf("☕", "🤎", "💛", "✨", "🔥", "🎉", "🌸", "😍", "👏", "👋")) { sticker ->
                    Text(
                        text = sticker,
                        fontSize = 28.sp,
                        modifier = Modifier.clickable {
                            SoundEffects.play(BobiSoundType.SEND)
                            val sender = currentUser ?: PublicUser(userId = viewModel.currentUserId, fullName = "Bobi")
                            scope.launch {
                                viewModel.chatRepo.sendMessage(chat, sender, "sticker", text = sticker)
                            }
                        }
                    )
                }
            }
        }

        // Composer Row
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showStickerTray = !showStickerTray }, modifier = Modifier.size(42.dp)) {
                    Icon(Icons.Default.EmojiEmotions, contentDescription = strings.stickers, tint = BobiLatte)
                }
                IconButton(
                    onClick = { mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = "Gallery", tint = BobiLatte)
                }
                IconButton(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = "File", tint = BobiLatte)
                }

                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    placeholder = { Text(if (isRecordingVoice) "Recording..." else strings.writeComment) },
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.weight(1f).testTag("chat_message_input")
                )

                Spacer(Modifier.width(6.dp))

                if (textInput.isNotBlank()) {
                    IconButton(
                        onClick = {
                            val txt = textInput.trim()
                            textInput = ""
                            SoundEffects.play(BobiSoundType.SEND)
                            val sender = currentUser ?: PublicUser(userId = viewModel.currentUserId, fullName = "Bobi")
                            scope.launch {
                                viewModel.chatRepo.sendMessage(chat, sender, "text", text = txt)
                            }
                        },
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(BobiYellow).testTag("chat_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.send, tint = BobiEspresso)
                    }
                } else {
                    IconButton(
                        onClick = {
                            val hasAudio = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (!hasAudio) {
                                audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                return@IconButton
                            }
                            if (!isRecordingVoice) {
                                try {
                                    val file = File(context.cacheDir, "bobi_voice_${System.currentTimeMillis()}.m4a")
                                    val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        MediaRecorder(context)
                                    } else {
                                        @Suppress("DEPRECATION")
                                        MediaRecorder()
                                    }
                                    recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
                                    recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                                    recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                                    recorder.setOutputFile(file.absolutePath)
                                    recorder.prepare()
                                    recorder.start()
                                    activeRecorder = recorder
                                    recordedVoiceFile = file
                                    recordedWaveform.clear()
                                    recordingStartMs = System.currentTimeMillis()
                                    isRecordingVoice = true
                                } catch (e: Exception) {
                                    Toast.makeText(context, e.localizedMessage, Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                isRecordingVoice = false
                                val dur = (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(600L)
                                try {
                                    activeRecorder?.stop()
                                    activeRecorder?.release()
                                } catch (_: Exception) {}
                                activeRecorder = null
                                val file = recordedVoiceFile
                                if (file != null && file.exists()) {
                                    isUploadingMedia = true
                                    uploadProgress = 0.2f
                                    scope.launch {
                                        val res = storageHelper.uploadLocalFile(file, "chats/$chatId/voice", "m4a") { uploadProgress = it }
                                        isUploadingMedia = false
                                        val url = res.getOrNull()
                                        if (url != null) {
                                            SoundEffects.play(BobiSoundType.SEND)
                                            val sender = currentUser ?: PublicUser(userId = viewModel.currentUserId, fullName = "Bobi")
                                            viewModel.chatRepo.sendMessage(
                                                chat = chat,
                                                sender = sender,
                                                messageType = "voice",
                                                mediaUrl = url,
                                                durationMs = dur,
                                                waveform = recordedWaveform.toList().ifEmpty { listOf(10L, 22L, 16L, 28L, 18L, 12L) }
                                            )
                                        } else {
                                            Toast.makeText(context, res.exceptionOrNull()?.localizedMessage ?: "Voice upload failed", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (isRecordingVoice) BobiLatte else BobiYellow)
                            .testTag("chat_voice_record_button")
                    ) {
                        Icon(
                            imageVector = if (isRecordingVoice) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = strings.holdToRecordVoice,
                            tint = if (isRecordingVoice) BobiWhite else BobiEspresso
                        )
                    }
                }
            }
        }
    }

    if (showGroupSheet && chat.groupChat) {
        val isAdmin = chat.adminUids.contains(viewModel.currentUserId)
        val isMuted = chat.mutedBy.contains(viewModel.currentUserId)
        val nonMembers = allUsers.filter { !chat.memberUids.contains(it.userId) }

        ModalBottomSheet(onDismissRequest = { showGroupSheet = false }, containerColor = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(chat.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    IconButton(onClick = {
                        scope.launch { viewModel.chatRepo.toggleMuteChat(chat.id, isMuted) }
                    }) {
                        Icon(Icons.Default.NotificationsOff, contentDescription = "Mute", tint = if (isMuted) BobiYellow else BobiLatte)
                    }
                }
                Spacer(Modifier.height(8.dp))

                LazyColumn(modifier = Modifier.height(220.dp)) {
                    items(chat.memberUids, key = { it }) { memberUid ->
                        val u = usersMap[memberUid]
                        val memberIsAdmin = chat.adminUids.contains(memberUid)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BobiAvatar(avatarUrl = u?.avatarUrl.orEmpty(), name = u?.fullName ?: "Member", size = 38.dp, onLongPressInspect = onInspectAvatar)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(u?.fullName ?: memberUid.take(8), fontWeight = FontWeight.SemiBold)
                                if (memberIsAdmin) Text("Admin", style = MaterialTheme.typography.labelSmall, color = BobiLatte)
                            }
                            if (isAdmin && memberUid != viewModel.currentUserId) {
                                if (!memberIsAdmin) {
                                    IconButton(onClick = {
                                        scope.launch { viewModel.chatRepo.makeGroupAdmin(chat.id, memberUid) }
                                    }) {
                                        Icon(Icons.Default.Shield, contentDescription = "Make Admin", tint = BobiLatte)
                                    }
                                }
                                TextButton(onClick = {
                                    scope.launch { viewModel.chatRepo.removeGroupMember(chat.id, memberUid) }
                                }) {
                                    Text("Remove", color = BobiEspresso)
                                }
                            }
                        }
                    }

                    if (isAdmin && nonMembers.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(8.dp))
                            Text("Add Members", fontWeight = FontWeight.Bold, color = BobiLatte)
                        }
                        items(nonMembers, key = { "add_${it.userId}" }) { candidate ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(candidate.fullName)
                                IconButton(onClick = {
                                    scope.launch { viewModel.chatRepo.addGroupMember(chat.id, candidate.userId) }
                                }) {
                                    Icon(Icons.Default.PersonAdd, contentDescription = "Add", tint = BobiLatte)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            scope.launch {
                                viewModel.chatRepo.removeGroupMember(chat.id, viewModel.currentUserId)
                                showGroupSheet = false
                                onBack()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BobiBeige, contentColor = BobiEspresso),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Leave")
                    }

                    if (isAdmin) {
                        Button(
                            onClick = {
                                scope.launch {
                                    viewModel.chatRepo.deleteGroup(chat.id)
                                    showGroupSheet = false
                                    onBack()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BobiBlush, contentColor = BobiEspresso),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.delete)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    isGroup: Boolean,
    isPlayingVoice: Boolean,
    onPlayVoiceToggle: () -> Unit,
    onOpenFile: () -> Unit,
    onInspectAvatar: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isMine && isGroup) {
            BobiAvatar(
                avatarUrl = message.senderAvatarUrl,
                name = message.senderName,
                size = 30.dp,
                onLongPressInspect = onInspectAvatar
            )
            Spacer(Modifier.width(6.dp))
        }

        Surface(
            color = if (isMine) BobiYellow.copy(alpha = 0.85f) else BobiBeige.copy(alpha = 0.72f),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                if (!isMine && isGroup) {
                    Text(message.senderName, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = BobiLatte)
                }

                when (message.messageType) {
                    "sticker" -> Text(message.text, fontSize = 38.sp)
                    "image" -> {
                        BobiMediaImage(
                            mediaUrl = message.mediaUrl,
                            contentDescription = "Photo",
                            modifier = Modifier.size(210.dp).clip(RoundedCornerShape(14.dp))
                        )
                    }
                    "video" -> {
                        BobiVideoPlayer(
                            videoUrl = message.mediaUrl,
                            modifier = Modifier.width(220.dp).height(220.dp).clip(RoundedCornerShape(14.dp)),
                            initialMuted = false
                        )
                    }
                    "voice" -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { onPlayVoiceToggle() }
                        ) {
                            Icon(
                                imageVector = if (isPlayingVoice) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Voice",
                                tint = BobiEspresso
                            )
                            Spacer(Modifier.width(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val bars = message.waveform.ifEmpty { listOf(8L, 18L, 14L, 24L, 16L, 10L) }
                                bars.take(18).forEach { h ->
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(h.coerceIn(6L, 32L).toInt().dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(BobiEspresso)
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("${(message.durationMs / 1000L).coerceAtLeast(1L)}s", style = MaterialTheme.typography.labelSmall, color = BobiEspresso)
                        }
                    }
                    "file" -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { onOpenFile() }
                        ) {
                            Icon(Icons.Default.AttachFile, contentDescription = null, tint = BobiEspresso)
                            Spacer(Modifier.width(6.dp))
                            Text(message.fileName.ifBlank { "File" }, color = BobiEspresso, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    "shared_post", "story_reply" -> {
                        if (message.mediaUrl.isNotBlank()) {
                            BobiMediaImage(
                                mediaUrl = message.mediaUrl,
                                contentDescription = null,
                                modifier = Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                        if (message.text.isNotBlank()) {
                            Text(message.text, color = BobiEspresso)
                        }
                    }
                    else -> {
                        Text(message.text, color = BobiEspresso)
                    }
                }
            }
        }
    }
}
