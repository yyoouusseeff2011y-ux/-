package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CallSession
import com.example.data.model.Chat
import com.example.data.model.LiveStream
import com.example.data.model.Post
import com.example.data.model.PrivateUser
import com.example.data.model.PublicUser
import com.example.data.model.Story
import com.example.data.model.UiState
import com.example.data.repository.BobiCallLiveRepository
import com.example.data.repository.BobiChatRepository
import com.example.data.repository.BobiFeedRepository
import com.example.data.repository.BobiUserRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BobiMainViewModel(
    val userRepo: BobiUserRepository,
    val feedRepo: BobiFeedRepository,
    val chatRepo: BobiChatRepository,
    val callLiveRepo: BobiCallLiveRepository,
    val currentUserId: String
) : ViewModel() {

    private fun <T> unwrapFirestoreError(error: Throwable, tag: String): UiState<T> {
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && error is CancellationException) throw error
        val root = fsErr ?: error
        Log.w(tag, "Stream error", root)
        return UiState.Error(root.message ?: "Unable to sync data")
    }

    val currentPublicUser: StateFlow<PublicUser?> = userRepo.observePublicUser(currentUserId)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val currentPrivateUser: StateFlow<PrivateUser?> = userRepo.observePrivateUser(currentUserId)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val allUsersState: StateFlow<UiState<List<PublicUser>>> = userRepo.observeAllPublicUsers()
        .map<List<PublicUser>, UiState<List<PublicUser>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "UsersVM")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val followingIds: StateFlow<Set<String>> = userRepo.observeFollowingIds(currentUserId)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val postsState: StateFlow<UiState<List<Post>>> = feedRepo.observePosts()
        .map<List<Post>, UiState<List<Post>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "PostsVM")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val storiesState: StateFlow<UiState<List<Story>>> = feedRepo.observeActiveStories()
        .map<List<Story>, UiState<List<Story>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "StoriesVM")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val chatsState: StateFlow<UiState<List<Chat>>> = chatRepo.observeMyChats()
        .map<List<Chat>, UiState<List<Chat>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "ChatsVM")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val callsState: StateFlow<UiState<List<CallSession>>> = callLiveRepo.observeMyCalls()
        .map<List<CallSession>, UiState<List<CallSession>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "CallsVM")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val liveStreamsState: StateFlow<UiState<List<LiveStream>>> = callLiveRepo.observeActiveLiveStreams()
        .map<List<LiveStream>, UiState<List<LiveStream>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "LiveVM")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val viewedStoryIds = MutableStateFlow<Set<String>>(emptySet())

    init {
        viewModelScope.launch {
            userRepo.ensureUserInitialized()
        }
    }

    fun markStoryViewed(story: Story) {
        viewedStoryIds.value = viewedStoryIds.value + story.id
        val viewer = currentPublicUser.value ?: PublicUser(userId = currentUserId, fullName = "Bobi User")
        viewModelScope.launch {
            feedRepo.recordStoryView(story.id, viewer)
        }
    }
}
