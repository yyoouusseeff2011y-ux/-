package com.example.ui.messages

import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableStateListOf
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
import com.example.data.model.Chat
import com.example.data.model.PublicUser
import com.example.data.model.UiState
import com.example.ui.BobiMainViewModel
import com.example.ui.components.BobiAvatar
import com.example.ui.theme.BobiBeige
import com.example.ui.theme.BobiBlush
import com.example.ui.theme.BobiEspresso
import com.example.ui.theme.BobiLatte
import com.example.ui.theme.BobiYellow
import com.example.util.BobiSoundType
import com.example.util.LocalBobiStrings
import com.example.util.MediaStorageHelper
import com.example.util.SoundEffects
import kotlinx.coroutines.launch

@Composable
fun MessagesScreen(
    viewModel: BobiMainViewModel,
    onOpenChat: (String) -> Unit,
    onOpenQr: () -> Unit,
    onStartDirectCall: (PublicUser, String) -> Unit,
    onInspectAvatar: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()
    val storageHelper = remember { MediaStorageHelper(context) }

    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val callsState by viewModel.callsState.collectAsStateWithLifecycle()
    val usersState by viewModel.allUsersState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentPublicUser.collectAsStateWithLifecycle()
    val privateUser by viewModel.currentPrivateUser.collectAsStateWithLifecycle()

    val blocked = privateUser?.blockedUids?.toSet() ?: emptySet()
    val allUsers = ((usersState as? UiState.Success)?.data ?: emptyList())
        .filter { !blocked.contains(it.userId) }
    val usersMap = allUsers.associateBy { it.userId }
    val allChats = (chatsState as? UiState.Success)?.data ?: emptyList()
    val callHistory = (callsState as? UiState.Success)?.data ?: emptyList()

    var selectedTab by remember { mutableIntStateOf(0) } // 0=All Chats, 1=Groups, 2=Call History
    var showCreateGroup by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Action Row: QR Connect + New Group
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.messagesTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { SoundEffects.play(BobiSoundType.CLICK); showCreateGroup = true },
                    colors = ButtonDefaults.buttonColors(containerColor = BobiBeige, contentColor = BobiEspresso),
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("new_group_button")
                ) {
                    Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.newGroup, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                }

                IconButton(
                    onClick = { SoundEffects.play(BobiSoundType.CLICK); onOpenQr() },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(BobiYellow)
                        .testTag("messages_qr_button")
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = strings.qrCodeTitle, tint = BobiEspresso)
                }
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = BobiLatte,
            indicator = { pos ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(pos[selectedTab]),
                    color = BobiLatte
                )
            }
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(strings.messagesTitle, fontWeight = FontWeight.Bold) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(strings.groupsTab, fontWeight = FontWeight.Bold) })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(strings.callsTab, fontWeight = FontWeight.Bold) })
        }

        when (selectedTab) {
            2 -> {
                if (callHistory.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(strings.callsTab, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(callHistory, key = { it.id }) { call ->
                            val otherId = call.participantUids.firstOrNull { it != viewModel.currentUserId }
                            val otherUser = otherId?.let { usersMap[it] }
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BobiAvatar(
                                        avatarUrl = otherUser?.avatarUrl ?: call.callerAvatarUrl,
                                        name = otherUser?.fullName ?: call.callerName,
                                        size = 46.dp,
                                        ringColor = BobiBeige,
                                        isOnline = otherUser?.online == true,
                                        onLongPressInspect = onInspectAvatar
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = otherUser?.fullName ?: call.callerName,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${call.callType.uppercase()} • ${call.status}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BobiLatte
                                        )
                                    }
                                    if (otherUser != null) {
                                        IconButton(onClick = { onStartDirectCall(otherUser, call.callType) }) {
                                            Icon(
                                                imageVector = if (call.callType == "audio") Icons.Default.Call else Icons.Default.Videocam,
                                                contentDescription = "Redial",
                                                tint = BobiLatte
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                val filteredChats = if (selectedTab == 1) allChats.filter { it.groupChat } else allChats
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filteredChats.isEmpty() && selectedTab == 0) {
                        val contacts = allUsers.filter { it.userId != viewModel.currentUserId }
                        if (contacts.isEmpty()) {
                            item {
                                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                                    Text(strings.messagesTitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        } else {
                            item {
                                Text(strings.users, style = MaterialTheme.typography.labelLarge, color = BobiLatte, fontWeight = FontWeight.Bold)
                            }
                            items(contacts, key = { "contact_${it.userId}" }) { friend ->
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            SoundEffects.play(BobiSoundType.OPEN_CHAT)
                                            scope.launch {
                                                val chatId = viewModel.chatRepo.getOrCreateDirectChat(friend.userId).getOrNull()
                                                if (chatId != null) onOpenChat(chatId)
                                            }
                                        }
                                ) {
                                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        BobiAvatar(
                                            avatarUrl = friend.avatarUrl,
                                            name = friend.fullName,
                                            size = 48.dp,
                                            isOnline = friend.online,
                                            ringColor = BobiBeige,
                                            onLongPressInspect = onInspectAvatar
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(friend.fullName, fontWeight = FontWeight.Bold)
                                            Text("@${friend.username}", style = MaterialTheme.typography.labelSmall, color = BobiLatte)
                                        }
                                        Text(
                                            text = if (friend.online) strings.online else strings.offline,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BobiLatte
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredChats, key = { it.id }) { chat ->
                            val otherUid = chat.memberUids.firstOrNull { it != viewModel.currentUserId }
                            val otherUser = otherUid?.let { usersMap[it] }
                            val displayTitle = if (chat.groupChat) chat.title.ifBlank { "Bobi Group" } else (otherUser?.fullName ?: "Bobi Friend")
                            val displayAvatar = if (chat.groupChat) chat.photoUrl else (otherUser?.avatarUrl ?: "")
                            val hasUnread = chat.lastSenderId.isNotBlank() && chat.lastSenderId != viewModel.currentUserId

                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        SoundEffects.play(BobiSoundType.OPEN_CHAT)
                                        onOpenChat(chat.id)
                                    }
                                    .testTag("chat_row_${chat.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BobiAvatar(
                                        avatarUrl = displayAvatar,
                                        name = displayTitle,
                                        size = 52.dp,
                                        ringColor = if (hasUnread) BobiLatte else BobiBeige,
                                        isOnline = !chat.groupChat && otherUser?.online == true,
                                        onClick = { onOpenChat(chat.id) },
                                        onLongPressInspect = onInspectAvatar
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(displayTitle, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (chat.groupChat) {
                                                Spacer(Modifier.width(6.dp))
                                                Surface(color = BobiBeige, shape = RoundedCornerShape(8.dp)) {
                                                    Text("${chat.memberUids.size}", style = MaterialTheme.typography.labelSmall, color = BobiEspresso, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                                }
                                            }
                                        }
                                        Text(
                                            text = chat.lastMessage.ifBlank { strings.messagesTitle },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (hasUnread) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(BobiBlush)
                                                .border(1.5.dp, BobiLatte, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("1", style = MaterialTheme.typography.labelSmall, color = BobiEspresso, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateGroup) {
        CreateGroupDialog(
            friends = allUsers.filter { it.userId != viewModel.currentUserId },
            onDismiss = { showCreateGroup = false },
            onCreate = { title, photoUri, memberIds ->
                scope.launch {
                    val photoUrl = photoUri?.let { storageHelper.uploadImageUri(it, "groups/${viewModel.currentUserId}", 512).getOrNull() }.orEmpty()
                    val res = viewModel.chatRepo.createGroupChat(title, photoUrl, memberIds)
                    val newId = res.getOrNull()
                    if (newId != null) {
                        showCreateGroup = false
                        onOpenChat(newId)
                    } else {
                        Toast.makeText(context, res.exceptionOrNull()?.localizedMessage ?: "Error", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }
}

@Composable
private fun CreateGroupDialog(
    friends: List<PublicUser>,
    onDismiss: () -> Unit,
    onCreate: (String, Uri?, List<String>) -> Unit
) {
    val strings = LocalBobiStrings.current
    var title by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    val selectedIds = remember { mutableStateListOf<String>() }
    var creating by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) photoUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.newGroup, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(BobiBeige)
                            .border(2.dp, BobiLatte, CircleShape)
                            .clickable {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (photoUri != null) {
                            AsyncImage(model = photoUri, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Icon(Icons.Default.GroupAdd, contentDescription = null, tint = BobiEspresso)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(strings.groupsTab) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.height(220.dp)) {
                    items(friends, key = { it.userId }) { user ->
                        val checked = selectedIds.contains(user.userId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedIds.remove(user.userId) else selectedIds.add(user.userId)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (checked) selectedIds.remove(user.userId) else selectedIds.add(user.userId)
                                },
                                colors = CheckboxDefaults.colors(checkedColor = BobiYellow, checkmarkColor = BobiEspresso)
                            )
                            BobiAvatar(avatarUrl = user.avatarUrl, name = user.fullName, size = 34.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(user.fullName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    creating = true
                    onCreate(title, photoUri, selectedIds.toList())
                },
                enabled = !creating && title.isNotBlank() && selectedIds.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso)
            ) {
                if (creating) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Icon(Icons.Default.Check, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(strings.newGroup, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel, color = BobiLatte) }
        }
    )
}
