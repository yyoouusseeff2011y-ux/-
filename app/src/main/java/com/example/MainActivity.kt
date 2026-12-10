package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.Post
import com.example.data.model.PublicUser
import com.example.data.model.Story
import com.example.data.model.UiState
import com.example.data.repository.BobiCallLiveRepository
import com.example.data.repository.BobiChatRepository
import com.example.data.repository.BobiFeedRepository
import com.example.data.repository.BobiUserRepository
import com.example.ui.BobiMainViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.bluetooth.BluetoothShareDialog
import com.example.ui.calls.ActiveCallScreen
import com.example.ui.calls.IncomingCallOverlay
import com.example.ui.components.BobiBottomNavBar
import com.example.ui.components.BobiTab
import com.example.ui.components.BobiTopHeader
import com.example.ui.components.FullscreenAvatarDialog
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.feed.BobiPostCard
import com.example.ui.feed.CommentsBottomSheet
import com.example.ui.feed.HomeFeedScreen
import com.example.ui.feed.SharePostBottomSheet
import com.example.ui.live.LiveStreamScreen
import com.example.ui.messages.ChatDetailScreen
import com.example.ui.messages.MessagesScreen
import com.example.ui.messages.QrCodeScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.profile.SettingsScreen
import com.example.ui.search.SearchScreen
import com.example.ui.stories.CameraAndStudioScreen
import com.example.ui.stories.StoryViewerDialog
import com.example.ui.theme.BobiTheme
import com.example.util.BobiPreferences
import com.example.util.BobiSoundType
import com.example.util.LocalBobiStrings
import com.example.util.PreferencesStore
import com.example.util.SoundEffects
import com.example.util.layoutDirectionForLanguage
import com.example.util.stringsForLanguage
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BobiRootApp()
        }
    }
}

private fun authUidFlow(): Flow<String?> = callbackFlow {
    val auth = Firebase.auth
    trySend(auth.currentUser?.uid)
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser?.uid)
    }
    auth.addAuthStateListener(listener)
    awaitClose { auth.removeAuthStateListener(listener) }
}

private class BobiViewModelFactory(
    private val appContext: Context,
    private val uid: String
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return BobiMainViewModel(
            userRepo = BobiUserRepository(appContext),
            feedRepo = BobiFeedRepository(appContext),
            chatRepo = BobiChatRepository(appContext),
            callLiveRepo = BobiCallLiveRepository(appContext),
            currentUserId = uid
        ) as T
    }
}

private sealed interface BobiSubScreen {
    data class OtherProfile(val userId: String) : BobiSubScreen
    data object Settings : BobiSubScreen
    data object QrCode : BobiSubScreen
    data class CameraStudio(val initialStory: Boolean) : BobiSubScreen
    data class ChatDetail(val chatId: String) : BobiSubScreen
    data class ActiveCall(val callId: String, val isCaller: Boolean) : BobiSubScreen
    data class LiveRoom(val streamId: String) : BobiSubScreen
}

@Composable
fun BobiRootApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsStore = remember { PreferencesStore(context.applicationContext) }
    val prefs by prefsStore.preferencesFlow.collectAsStateWithLifecycle(initialValue = BobiPreferences())
    val currentUid by remember { authUidFlow() }.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser?.uid)

    LaunchedEffect(prefs.soundEnabled) {
        SoundEffects.enabled = prefs.soundEnabled
    }

    val localizedStrings = remember(prefs.languageCode) { stringsForLanguage(prefs.languageCode) }
    val layoutDirection = remember(prefs.languageCode) { layoutDirectionForLanguage(prefs.languageCode) }

    CompositionLocalProvider(
        LocalBobiStrings provides localizedStrings,
        LocalLayoutDirection provides layoutDirection
    ) {
        BobiTheme(darkTheme = prefs.darkModeEnabled) {
            if (currentUid == null) {
                AuthScreen(
                    selectedLanguageCode = prefs.languageCode,
                    onChangeLanguage = { code -> scope.launch { prefsStore.setLanguageCode(code) } },
                    onAuthSuccess = {}
                )
            } else {
                val uid = currentUid!!
                key(uid) {
                    val vm: BobiMainViewModel = viewModel(
                        key = uid,
                        factory = BobiViewModelFactory(context.applicationContext, uid)
                    )
                    BobiAuthenticatedShell(
                        viewModel = vm,
                        preferences = prefs,
                        prefsStore = prefsStore
                    )
                }
            }
        }
    }
}

@Composable
private fun BobiAuthenticatedShell(
    viewModel: BobiMainViewModel,
    preferences: BobiPreferences,
    prefsStore: PreferencesStore
) {
    val scope = rememberCoroutineScope()
    val strings = LocalBobiStrings.current

    var currentTab by remember { mutableStateOf(BobiTab.HOME) }
    val backStack = remember { mutableStateListOf<BobiSubScreen>() }

    var activeStory by remember { mutableStateOf<Story?>(null) }
    var inspectedAvatarUrl by remember { mutableStateOf<String?>(null) }
    var detailPost by remember { mutableStateOf<Post?>(null) }
    var showBluetoothDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val callsState by viewModel.callsState.collectAsStateWithLifecycle()
    val currentPublicUser by viewModel.currentPublicUser.collectAsStateWithLifecycle()

    DisposableEffect(viewModel.currentUserId) {
        scope.launch { viewModel.userRepo.setOnlineStatus(true) }
        onDispose {
            scope.launch { viewModel.userRepo.setOnlineStatus(false) }
        }
    }

    val allChats = (chatsState as? UiState.Success)?.data ?: emptyList()
    val unreadMessagesCount = allChats.count { it.lastSenderId.isNotBlank() && it.lastSenderId != viewModel.currentUserId }

    val allCalls = (callsState as? UiState.Success)?.data ?: emptyList()
    val topScreen = backStack.lastOrNull()
    val incomingRingingCall = remember(allCalls, topScreen) {
        if (topScreen is BobiSubScreen.ActiveCall) null
        else allCalls.firstOrNull { it.status == "ringing" && it.callerId != viewModel.currentUserId }
    }

    val popSubScreen: () -> Unit = {
        if (backStack.isNotEmpty()) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    val pushSubScreen: (BobiSubScreen) -> Unit = { screen ->
        backStack.add(screen)
    }

    val startCallWithParticipants: (List<String>, String, String) -> Unit = { targets, chatId, callType ->
        scope.launch {
            val caller = currentPublicUser ?: PublicUser(userId = viewModel.currentUserId, fullName = "Bobi")
            val res = viewModel.callLiveRepo.startCall(
                caller = caller,
                calleeIds = targets,
                chatId = chatId,
                callType = callType,
                offerSdp = ""
            )
            val newCallId = res.getOrNull()
            if (newCallId != null) {
                pushSubScreen(BobiSubScreen.ActiveCall(newCallId, isCaller = true))
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (topScreen != null) {
            when (topScreen) {
                is BobiSubScreen.OtherProfile -> {
                    ProfileScreen(
                        viewModel = viewModel,
                        targetUserId = topScreen.userId,
                        isOtherUser = true,
                        onBack = popSubScreen,
                        onOpenSettings = { pushSubScreen(BobiSubScreen.Settings) },
                        onOpenQr = { pushSubScreen(BobiSubScreen.QrCode) },
                        onOpenChatWithUser = { targetUid ->
                            scope.launch {
                                val chatId = viewModel.chatRepo.getOrCreateDirectChat(targetUid).getOrNull()
                                if (chatId != null) pushSubScreen(BobiSubScreen.ChatDetail(chatId))
                            }
                        },
                        onOpenPostDetail = { detailPost = it },
                        onOpenStory = { activeStory = it },
                        onInspectAvatar = { inspectedAvatarUrl = it }
                    )
                }
                BobiSubScreen.Settings -> {
                    SettingsScreen(
                        viewModel = viewModel,
                        preferences = preferences,
                        onToggleSound = { enabled -> scope.launch { prefsStore.setSoundEnabled(enabled) } },
                        onToggleDarkMode = { enabled -> scope.launch { prefsStore.setDarkModeEnabled(enabled) } },
                        onToggleNotifications = { enabled -> scope.launch { prefsStore.setNotificationsEnabled(enabled) } },
                        onChangeLanguage = { code -> scope.launch { prefsStore.setLanguageCode(code) } },
                        onBack = popSubScreen,
                        onSignedOut = { backStack.clear() }
                    )
                }
                BobiSubScreen.QrCode -> {
                    QrCodeScreen(
                        viewModel = viewModel,
                        onBack = popSubScreen,
                        onUserScannedOpenChat = { chatId ->
                            popSubScreen()
                            pushSubScreen(BobiSubScreen.ChatDetail(chatId))
                        }
                    )
                }
                is BobiSubScreen.CameraStudio -> {
                    CameraAndStudioScreen(
                        viewModel = viewModel,
                        initialModeStory = topScreen.initialStory,
                        onBack = popSubScreen,
                        onStartLiveStream = { title ->
                            scope.launch {
                                val host = currentPublicUser ?: PublicUser(userId = viewModel.currentUserId, fullName = "Bobi")
                                val streamId = viewModel.callLiveRepo.startLiveStream(host, title, "").getOrNull()
                                if (streamId != null) {
                                    popSubScreen()
                                    pushSubScreen(BobiSubScreen.LiveRoom(streamId))
                                }
                            }
                        },
                        onPublished = {
                            popSubScreen()
                            currentTab = BobiTab.HOME
                        }
                    )
                }
                is BobiSubScreen.ChatDetail -> {
                    ChatDetailScreen(
                        chatId = topScreen.chatId,
                        viewModel = viewModel,
                        onBack = popSubScreen,
                        onStartCall = { chat, callType ->
                            val targets = chat.memberUids.filter { it != viewModel.currentUserId }
                            startCallWithParticipants(targets, chat.id, callType)
                        },
                        onOpenUserProfile = { uid -> pushSubScreen(BobiSubScreen.OtherProfile(uid)) },
                        onInspectAvatar = { inspectedAvatarUrl = it }
                    )
                }
                is BobiSubScreen.ActiveCall -> {
                    ActiveCallScreen(
                        callId = topScreen.callId,
                        isCaller = topScreen.isCaller,
                        viewModel = viewModel,
                        onCallEnded = popSubScreen
                    )
                }
                is BobiSubScreen.LiveRoom -> {
                    LiveStreamScreen(
                        streamId = topScreen.streamId,
                        viewModel = viewModel,
                        onExitLive = popSubScreen,
                        onInspectAvatar = { inspectedAvatarUrl = it }
                    )
                }
            }
        } else {
            Scaffold(
                topBar = {
                    BobiTopHeader(
                        title = strings.appName,
                        onBluetoothClick = { showBluetoothDialog = true },
                        onGlobeClick = { showLanguageDialog = true }
                    )
                },
                bottomBar = {
                    BobiBottomNavBar(
                        currentTab = currentTab,
                        unreadMessagesCount = unreadMessagesCount,
                        onSelectTab = { tab ->
                            if (tab == BobiTab.CAMERA) {
                                pushSubScreen(BobiSubScreen.CameraStudio(initialStory = false))
                            } else {
                                currentTab = tab
                            }
                        }
                    )
                }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(top = innerPadding.calculateTopPadding())) {
                    when (currentTab) {
                        BobiTab.HOME -> {
                            HomeFeedScreen(
                                viewModel = viewModel,
                                onOpenCameraForStory = { pushSubScreen(BobiSubScreen.CameraStudio(initialStory = true)) },
                                onOpenCameraForPost = { pushSubScreen(BobiSubScreen.CameraStudio(initialStory = false)) },
                                onOpenStory = { activeStory = it },
                                onOpenUserProfile = { uid ->
                                    if (uid == viewModel.currentUserId) currentTab = BobiTab.PROFILE
                                    else pushSubScreen(BobiSubScreen.OtherProfile(uid))
                                },
                                onJoinLiveStream = { stream ->
                                    scope.launch { viewModel.callLiveRepo.joinLiveAsViewer(stream.id) }
                                    pushSubScreen(BobiSubScreen.LiveRoom(stream.id))
                                },
                                onOpenBluetoothShare = { showBluetoothDialog = true },
                                onInspectAvatar = { inspectedAvatarUrl = it }
                            )
                        }
                        BobiTab.SEARCH -> {
                            SearchScreen(
                                viewModel = viewModel,
                                onOpenUserProfile = { uid ->
                                    if (uid == viewModel.currentUserId) currentTab = BobiTab.PROFILE
                                    else pushSubScreen(BobiSubScreen.OtherProfile(uid))
                                },
                                onOpenPostDetail = { detailPost = it },
                                onInspectAvatar = { inspectedAvatarUrl = it }
                            )
                        }
                        BobiTab.CAMERA -> Unit
                        BobiTab.MESSAGES -> {
                            MessagesScreen(
                                viewModel = viewModel,
                                onOpenChat = { chatId -> pushSubScreen(BobiSubScreen.ChatDetail(chatId)) },
                                onOpenQr = { pushSubScreen(BobiSubScreen.QrCode) },
                                onStartDirectCall = { friend, callType ->
                                    startCallWithParticipants(listOf(friend.userId), "", callType)
                                },
                                onInspectAvatar = { inspectedAvatarUrl = it }
                            )
                        }
                        BobiTab.PROFILE -> {
                            ProfileScreen(
                                viewModel = viewModel,
                                targetUserId = viewModel.currentUserId,
                                isOtherUser = false,
                                onOpenSettings = { pushSubScreen(BobiSubScreen.Settings) },
                                onOpenQr = { pushSubScreen(BobiSubScreen.QrCode) },
                                onOpenChatWithUser = {},
                                onOpenPostDetail = { detailPost = it },
                                onOpenStory = { activeStory = it },
                                onInspectAvatar = { inspectedAvatarUrl = it }
                            )
                        }
                    }
                }
            }
        }

        incomingRingingCall?.let { call ->
            IncomingCallOverlay(
                call = call,
                onAccept = {
                    scope.launch { viewModel.callLiveRepo.updateCallStatus(call.id, "active") }
                    pushSubScreen(BobiSubScreen.ActiveCall(call.id, isCaller = false))
                },
                onDecline = {
                    scope.launch { viewModel.callLiveRepo.updateCallStatus(call.id, "rejected") }
                }
            )
        }
    }

    activeStory?.let { story ->
        StoryViewerDialog(
            story = story,
            viewModel = viewModel,
            onDismiss = { activeStory = null },
            onInspectAvatar = { inspectedAvatarUrl = it }
        )
    }

    inspectedAvatarUrl?.let { url ->
        FullscreenAvatarDialog(
            avatarUrl = url,
            onDismiss = { inspectedAvatarUrl = null }
        )
    }

    detailPost?.let { post ->
        PostDetailDialog(
            post = post,
            viewModel = viewModel,
            onDismiss = { detailPost = null },
            onOpenUserProfile = { uid ->
                detailPost = null
                if (uid == viewModel.currentUserId) currentTab = BobiTab.PROFILE
                else pushSubScreen(BobiSubScreen.OtherProfile(uid))
            },
            onOpenBluetoothShare = {
                detailPost = null
                showBluetoothDialog = true
            },
            onInspectAvatar = { inspectedAvatarUrl = it }
        )
    }

    if (showBluetoothDialog) {
        BluetoothShareDialog(onDismiss = { showBluetoothDialog = false })
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            selectedCode = preferences.languageCode,
            onSelect = { code ->
                scope.launch {
                    prefsStore.setLanguageCode(code)
                    viewModel.userRepo.syncPreferencesToUserDoc(
                        soundEnabled = preferences.soundEnabled,
                        notificationsEnabled = preferences.notificationsEnabled,
                        darkModeEnabled = preferences.darkModeEnabled,
                        languageCode = code
                    )
                }
            },
            onDismiss = { showLanguageDialog = false }
        )
    }
}

@Composable
private fun PostDetailDialog(
    post: Post,
    viewModel: BobiMainViewModel,
    onDismiss: () -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onOpenBluetoothShare: () -> Unit,
    onInspectAvatar: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val privateUser by viewModel.currentPrivateUser.collectAsStateWithLifecycle()
    val isSaved = privateUser?.savedPostIds?.contains(post.id) == true
    var showComments by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 52.dp, bottom = 24.dp)
            ) {
                BobiPostCard(
                    post = post,
                    viewModel = viewModel,
                    isSaved = isSaved,
                    onUserClick = { onOpenUserProfile(post.authorId) },
                    onInspectAvatar = onInspectAvatar,
                    onCommentClick = {
                        SoundEffects.play(BobiSoundType.COMMENT)
                        showComments = true
                    },
                    onShareClick = {
                        SoundEffects.play(BobiSoundType.SHARE)
                        showShare = true
                    },
                    onSaveToggle = { saved ->
                        SoundEffects.play(BobiSoundType.CLICK)
                        scope.launch { viewModel.userRepo.toggleSavedPost(post.id, saved) }
                    }
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onBackground)
            }
        }
    }

    if (showComments) {
        CommentsBottomSheet(
            post = post,
            viewModel = viewModel,
            onDismiss = { showComments = false },
            onUserClick = { uid ->
                showComments = false
                onOpenUserProfile(uid)
            },
            onInspectAvatar = onInspectAvatar
        )
    }

    if (showShare) {
        SharePostBottomSheet(
            post = post,
            viewModel = viewModel,
            onDismiss = { showShare = false },
            onOpenBluetooth = {
                showShare = false
                onOpenBluetoothShare()
            }
        )
    }
}
