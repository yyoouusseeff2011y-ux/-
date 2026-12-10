package com.example.ui.live

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PublicUser
import com.example.data.model.UiState
import com.example.ui.BobiMainViewModel
import com.example.ui.components.BobiAvatar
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
fun LiveStreamScreen(
    streamId: String,
    viewModel: BobiMainViewModel,
    onExitLive: () -> Unit,
    onInspectAvatar: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()

    val stream by viewModel.callLiveRepo.observeLiveStream(streamId)
        .collectAsStateWithLifecycle(initialValue = null)
    val comments by viewModel.callLiveRepo.observeLiveComments(streamId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val allUsersState by viewModel.allUsersState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentPublicUser.collectAsStateWithLifecycle()

    val isHost = stream?.hostId == viewModel.currentUserId
    val isCoHost = stream?.coHostId == viewModel.currentUserId
    val isInvited = stream?.invitedUids?.contains(viewModel.currentUserId) == true

    var showEndDialog by remember { mutableStateOf(false) }
    var showInviteSheet by remember { mutableStateOf(false) }
    var commentInput by remember { mutableStateOf("") }
    var heartWaveCount by remember { mutableIntStateOf(0) }
    val floatingHeartIds = remember { mutableStateListOf<Int>() }

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPerm = granted
    }

    LaunchedEffect(isHost, isCoHost) {
        if ((isHost || isCoHost) && !hasCameraPerm) {
            permLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(stream?.status) {
        if (stream?.status == "ended" && !isHost) {
            onExitLive()
        }
    }

    BackHandler {
        if (isHost) showEndDialog = true else onExitLive()
    }

    val allFriends = ((allUsersState as? UiState.Success)?.data ?: emptyList())
        .filter { it.userId != viewModel.currentUserId }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF140D08))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Video Layout: Split screen when co-host is active!
        if (!stream?.coHostId.isNullOrBlank()) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    LiveCameraOrAvatarStage(
                        showCamera = (isHost && hasCameraPerm),
                        lifecycleOwner = lifecycleOwner,
                        avatarUrl = stream?.hostAvatarUrl.orEmpty(),
                        label = stream?.hostName ?: "Host"
                    )
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth().border(2.dp, BobiYellow)) {
                    val coHostUser = allFriends.firstOrNull { it.userId == stream?.coHostId }
                    LiveCameraOrAvatarStage(
                        showCamera = (isCoHost && hasCameraPerm),
                        lifecycleOwner = lifecycleOwner,
                        avatarUrl = coHostUser?.avatarUrl.orEmpty(),
                        label = coHostUser?.fullName ?: "Co-Host"
                    )
                }
            }
        } else {
            LiveCameraOrAvatarStage(
                showCamera = (isHost && hasCameraPerm),
                lifecycleOwner = lifecycleOwner,
                avatarUrl = stream?.hostAvatarUrl.orEmpty(),
                label = stream?.hostName ?: "Bobi Live"
            )
        }

        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BobiAvatar(
                    avatarUrl = stream?.hostAvatarUrl.orEmpty(),
                    name = stream?.hostName ?: "Host",
                    size = 42.dp,
                    ringColor = BobiYellow,
                    onLongPressInspect = onInspectAvatar
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(stream?.hostName ?: "Host", color = BobiWhite, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(color = BobiYellow, shape = RoundedCornerShape(10.dp)) {
                            Text(strings.liveNow, color = BobiEspresso, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                        Surface(color = BobiEspresso.copy(alpha = 0.7f), shape = RoundedCornerShape(10.dp)) {
                            Row(Modifier.padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Visibility, contentDescription = null, tint = BobiWhite, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("${stream?.viewerCount ?: 1L}", color = BobiWhite, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isHost) {
                    IconButton(
                        onClick = { showInviteSheet = true },
                        modifier = Modifier.size(44.dp).clip(CircleShape).background(BobiYellow)
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = "Invite", tint = BobiEspresso)
                    }
                    Spacer(Modifier.width(6.dp))
                } else if (isInvited && !isCoHost) {
                    Button(
                        onClick = {
                            scope.launch { viewModel.callLiveRepo.joinLiveAsCoHost(streamId) }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Join Split", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(6.dp))
                }

                IconButton(
                    onClick = { if (isHost) showEndDialog = true else onExitLive() },
                    modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(Icons.Default.Close, contentDescription = strings.endCall, tint = BobiWhite)
                }
            }
        }

        // Floating #C9A87C Hearts Animation
        floatingHeartIds.forEach { fid ->
            FloatingLatteHeart(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = 90.dp)
            )
            LaunchedEffect(fid) {
                delay(1100)
                floatingHeartIds.remove(fid)
            }
        }

        // Bottom Comments & Composer
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            LazyColumn(
                modifier = Modifier.height(170.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(comments, key = { it.id }) { comment ->
                    Surface(color = BobiEspresso.copy(alpha = 0.65f), shape = RoundedCornerShape(12.dp)) {
                        Text(
                            text = "${comment.authorName}: ${comment.text}",
                            color = BobiWhite,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = commentInput,
                    onValueChange = { commentInput = it },
                    placeholder = { Text(strings.writeComment, color = BobiWhite.copy(alpha = 0.7f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = BobiWhite,
                        unfocusedTextColor = BobiWhite,
                        focusedBorderColor = BobiYellow,
                        unfocusedBorderColor = BobiLatte
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val txt = commentInput.trim()
                        if (txt.isNotEmpty()) {
                            commentInput = ""
                            SoundEffects.play(BobiSoundType.SEND)
                            val author = currentUser ?: PublicUser(userId = viewModel.currentUserId, fullName = "Bobi")
                            scope.launch { viewModel.callLiveRepo.sendLiveComment(streamId, author, txt) }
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
                        heartWaveCount += 1
                        floatingHeartIds.add(heartWaveCount)
                        scope.launch { viewModel.callLiveRepo.sendLiveHeart(streamId) }
                    },
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(BobiEspresso.copy(alpha = 0.7f)).testTag("live_heart_button")
                ) {
                    Icon(Icons.Default.Favorite, contentDescription = "Heart", tint = BobiLatte)
                }
            }
        }
    }

    if (showInviteSheet) {
        ModalBottomSheet(onDismissRequest = { showInviteSheet = false }) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Invite Friends to Live", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    items(allFriends, key = { it.userId }) { friend ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        viewModel.callLiveRepo.inviteToLive(streamId, friend.userId)
                                        Toast.makeText(context, "Invited ${friend.fullName}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BobiAvatar(avatarUrl = friend.avatarUrl, name = friend.fullName, size = 40.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(friend.fullName, fontWeight = FontWeight.SemiBold)
                            }
                            Text(strings.send, color = BobiLatte, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showEndDialog) {
        AlertDialog(
            onDismissRequest = { showEndDialog = false },
            title = { Text(strings.endCall, fontWeight = FontWeight.Bold) },
            text = { Text(stream?.title ?: strings.liveNow) },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            scope.launch {
                                val host = currentUser ?: PublicUser(userId = viewModel.currentUserId, fullName = "Bobi")
                                viewModel.feedRepo.createPost(host, host.avatarUrl, "image", "Live Replay: ${stream?.title ?: "Bobi Live"}")
                                viewModel.callLiveRepo.endLiveStream(streamId, deleteRecord = false)
                                showEndDialog = false
                                onExitLive()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.saveAsPost, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                val host = currentUser ?: PublicUser(userId = viewModel.currentUserId, fullName = "Bobi")
                                viewModel.feedRepo.publishStory(
                                    author = host,
                                    mediaUrl = host.avatarUrl,
                                    mediaType = "image",
                                    filterName = "Warm Latte",
                                    musicTitle = "",
                                    musicUri = "",
                                    musicStartMs = 0L,
                                    musicEndMs = 15000L,
                                    musicVolume = 0.8,
                                    speed = 1.0,
                                    rotationDeg = 0L,
                                    cropRatio = "9:16",
                                    caption = stream?.title ?: "Live",
                                    overlayTexts = listOf("LIVE REPLAY"),
                                    stickers = listOf("✨"),
                                    pollQuestion = "",
                                    pollOptionA = "",
                                    pollOptionB = "",
                                    questionPrompt = ""
                                )
                                viewModel.callLiveRepo.endLiveStream(streamId, deleteRecord = false)
                                showEndDialog = false
                                onExitLive()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BobiBeige, contentColor = BobiEspresso),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.saveAsStory, fontWeight = FontWeight.Bold)
                    }
                    TextButton(
                        onClick = {
                            scope.launch {
                                viewModel.callLiveRepo.endLiveStream(streamId, deleteRecord = true)
                                showEndDialog = false
                                onExitLive()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.delete, color = BobiLatte, fontWeight = FontWeight.Bold)
                    }
                }
            }
        )
    }
}

@Composable
private fun LiveCameraOrAvatarStage(
    showCamera: Boolean,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    avatarUrl: String,
    label: String
) {
    val context = LocalContext.current
    if (showCamera) {
        AndroidView(
            factory = { ctx ->
                val pv = PreviewView(ctx)
                val future = ProcessCameraProvider.getInstance(ctx)
                future.addListener({
                    try {
                        val provider = future.get()
                        val preview = Preview.Builder().build().also { it.surfaceProvider = pv.surfaceProvider }
                        provider.unbindAll()
                        provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, preview)
                    } catch (_: Exception) {
                    }
                }, ContextCompat.getMainExecutor(context))
                pv
            },
            modifier = Modifier.fillMaxSize()
        )
    } else {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BobiAvatar(avatarUrl = avatarUrl, name = label, size = 96.dp, ringColor = BobiYellow)
                Spacer(Modifier.height(8.dp))
                Text(label, color = BobiWhite, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun FloatingLatteHeart(modifier: Modifier = Modifier) {
    var launched by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { launched = true }
    val rise by animateFloatAsState(
        targetValue = if (launched) -220f else 0f,
        animationSpec = tween(1000),
        label = "riseHeart"
    )
    val alpha by animateFloatAsState(
        targetValue = if (launched) 0f else 1f,
        animationSpec = tween(1000),
        label = "fadeHeart"
    )
    Icon(
        imageVector = Icons.Default.Favorite,
        contentDescription = null,
        tint = BobiLatte,
        modifier = modifier
            .offset(y = rise.dp)
            .alpha(alpha)
            .size(34.dp)
    )
}
