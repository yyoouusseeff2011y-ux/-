package com.example.ui.search

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Post
import com.example.data.model.UiState
import com.example.ui.BobiMainViewModel
import com.example.ui.components.BobiAvatar
import com.example.ui.components.BobiMediaImage
import com.example.ui.theme.BobiBeige
import com.example.ui.theme.BobiEspresso
import com.example.ui.theme.BobiLatte
import com.example.ui.theme.BobiWhite
import com.example.ui.theme.BobiYellow
import com.example.util.BobiSoundType
import com.example.util.LocalBobiStrings
import com.example.util.SoundEffects

@Composable
fun SearchScreen(
    viewModel: BobiMainViewModel,
    onOpenUserProfile: (String) -> Unit,
    onOpenPostDetail: (Post) -> Unit,
    onInspectAvatar: (String) -> Unit
) {
    val strings = LocalBobiStrings.current
    var query by remember { mutableStateOf("") }

    val usersState by viewModel.allUsersState.collectAsStateWithLifecycle()
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val privateUser by viewModel.currentPrivateUser.collectAsStateWithLifecycle()
    val blocked = privateUser?.blockedUids?.toSet() ?: emptySet()

    val allUsers = ((usersState as? UiState.Success)?.data ?: emptyList()).filter { !blocked.contains(it.userId) }
    val allPosts = ((postsState as? UiState.Success)?.data ?: emptyList()).filter { !blocked.contains(it.authorId) }

    val q = query.trim().lowercase()
    val filteredUsers = remember(allUsers, q) {
        if (q.isBlank()) allUsers.take(8)
        else allUsers.filter {
            it.fullName.lowercase().contains(q) || it.usernameLower.contains(q)
        }
    }
    val trendingPosts = remember(allPosts, q) {
        val base = if (q.isBlank()) allPosts else allPosts.filter {
            it.caption.lowercase().contains(q) || it.authorName.lowercase().contains(q) || it.authorUsername.lowercase().contains(q)
        }
        base.sortedByDescending { it.likesCount }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(strings.searchPlaceholder) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = BobiLatte) },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = BobiLatte,
                unfocusedBorderColor = BobiBeige,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("search_input")
        )

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filteredUsers.isNotEmpty()) {
                item {
                    Text(strings.users, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                items(filteredUsers, key = { "u_${it.userId}" }) { user ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                SoundEffects.play(BobiSoundType.CLICK)
                                onOpenUserProfile(user.userId)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BobiAvatar(
                                avatarUrl = user.avatarUrl,
                                name = user.fullName,
                                size = 48.dp,
                                ringColor = BobiLatte,
                                isOnline = user.online,
                                onClick = { onOpenUserProfile(user.userId) },
                                onLongPressInspect = onInspectAvatar
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.fullName, fontWeight = FontWeight.Bold)
                                Text("@${user.username}", style = MaterialTheme.typography.labelSmall, color = BobiLatte)
                            }
                            Text("${user.followersCount} ${strings.followers}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Icon(Icons.Default.TrendingUp, contentDescription = null, tint = BobiLatte)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.trending, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }

            val rows = trendingPosts.chunked(2)
            items(rows.size) { rowIndex ->
                val pair = rows[rowIndex]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { post ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(BobiBeige)
                                .clickable { onOpenPostDetail(post) }
                        ) {
                            BobiMediaImage(mediaUrl = post.mediaUrl, contentDescription = post.caption, modifier = Modifier.fillMaxSize())
                            if (post.mediaType == "video") {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = "Video",
                                    tint = BobiYellow,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(BobiEspresso.copy(alpha = 0.6f))
                                )
                            }
                            Surface(
                                color = BobiEspresso.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Favorite, contentDescription = null, tint = BobiLatte, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(post.likesCount.toString(), color = BobiWhite, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
