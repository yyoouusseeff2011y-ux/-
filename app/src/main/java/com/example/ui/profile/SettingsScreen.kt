package com.example.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.ui.BobiMainViewModel
import com.example.ui.auth.signOutUser
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.theme.BobiBeige
import com.example.ui.theme.BobiEspresso
import com.example.ui.theme.BobiLatte
import com.example.ui.theme.BobiWhite
import com.example.ui.theme.BobiYellow
import com.example.util.BobiPreferences
import com.example.util.BobiSoundType
import com.example.util.LocalBobiStrings
import com.example.util.SoundEffects
import com.example.util.SupportedBobiLanguages
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    viewModel: BobiMainViewModel,
    preferences: BobiPreferences,
    onToggleSound: (Boolean) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onChangeLanguage: (String) -> Unit,
    onBack: () -> Unit,
    onSignedOut: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val currentPublic by viewModel.currentPublicUser.collectAsStateWithLifecycle()
    val currentPrivate by viewModel.currentPrivateUser.collectAsStateWithLifecycle()
    val allUsersState by viewModel.allUsersState.collectAsStateWithLifecycle()
    var showLanguageDialog by remember { mutableStateOf(false) }

    val allUsers = (allUsersState as? UiState.Success)?.data ?: emptyList()
    val blockedUsers = allUsers.filter { currentPrivate?.blockedUids?.contains(it.userId) == true }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.width(8.dp))
            Text(strings.settingsTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(16.dp))

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                SettingsToggleRow(
                    icon = Icons.Default.VolumeUp,
                    title = strings.soundEffects,
                    checked = preferences.soundEnabled,
                    tag = "toggle_sound",
                    onCheckedChange = {
                        onToggleSound(it)
                        scope.launch {
                            viewModel.userRepo.syncPreferencesToUserDoc(it, preferences.notificationsEnabled, preferences.darkModeEnabled, preferences.languageCode)
                        }
                    }
                )
                SettingsToggleRow(
                    icon = Icons.Default.Notifications,
                    title = strings.notifications,
                    checked = preferences.notificationsEnabled,
                    tag = "toggle_notifications",
                    onCheckedChange = {
                        SoundEffects.play(BobiSoundType.CLICK)
                        onToggleNotifications(it)
                        scope.launch {
                            viewModel.userRepo.syncPreferencesToUserDoc(preferences.soundEnabled, it, preferences.darkModeEnabled, preferences.languageCode)
                        }
                    }
                )
                SettingsToggleRow(
                    icon = Icons.Default.DarkMode,
                    title = strings.darkMode,
                    checked = preferences.darkModeEnabled,
                    tag = "toggle_dark_mode",
                    onCheckedChange = {
                        SoundEffects.play(BobiSoundType.CLICK)
                        onToggleDarkMode(it)
                        scope.launch {
                            viewModel.userRepo.syncPreferencesToUserDoc(preferences.soundEnabled, preferences.notificationsEnabled, it, preferences.languageCode)
                        }
                    }
                )
                SettingsToggleRow(
                    icon = Icons.Default.Lock,
                    title = strings.privateAccount,
                    checked = currentPublic?.privateAccount == true,
                    tag = "toggle_private_account",
                    onCheckedChange = { isPriv ->
                        SoundEffects.play(BobiSoundType.CLICK)
                        scope.launch { viewModel.userRepo.setPrivateAccount(isPriv) }
                    }
                )

                val currentLangName = SupportedBobiLanguages.firstOrNull { it.code == preferences.languageCode }?.nativeName ?: preferences.languageCode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showLanguageDialog = true }
                        .padding(horizontal = 8.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Language, contentDescription = null, tint = BobiLatte)
                        Spacer(Modifier.width(12.dp))
                        Text(strings.language, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    }
                    Text(currentLangName, color = BobiLatte, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (blockedUsers.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(strings.blockedUsers, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp)) {
                    blockedUsers.forEach { user ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Block, contentDescription = null, tint = BobiLatte)
                                Spacer(Modifier.width(8.dp))
                                Text("${user.fullName} (@${user.username})")
                            }
                            TextButton(onClick = {
                                scope.launch { viewModel.userRepo.toggleBlockUser(user.userId, true) }
                            }) {
                                Text("Unblock", color = BobiLatte)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = {
                SoundEffects.play(BobiSoundType.CLICK)
                scope.launch {
                    viewModel.userRepo.setOnlineStatus(false)
                    signOutUser(credentialManager, scope, onSignedOut)
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = BobiBeige, contentColor = BobiEspresso),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(strings.signOut, fontWeight = FontWeight.Bold)
        }
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            selectedCode = preferences.languageCode,
            onSelect = { code ->
                onChangeLanguage(code)
                scope.launch {
                    viewModel.userRepo.syncPreferencesToUserDoc(preferences.soundEnabled, preferences.notificationsEnabled, preferences.darkModeEnabled, code)
                }
            },
            onDismiss = { showLanguageDialog = false }
        )
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = BobiLatte)
            Spacer(Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = BobiEspresso,
                checkedTrackColor = BobiYellow,
                uncheckedThumbColor = BobiWhite,
                uncheckedTrackColor = BobiLatte.copy(alpha = 0.4f)
            )
        )
    }
}
