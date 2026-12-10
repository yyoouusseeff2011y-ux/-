package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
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
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.BobiBeige
import com.example.ui.theme.BobiBlush
import com.example.ui.theme.BobiEspresso
import com.example.ui.theme.BobiLatte
import com.example.ui.theme.BobiWhite
import com.example.ui.theme.BobiYellow
import com.example.util.BobiSoundType
import com.example.util.GallerySaver
import com.example.util.LocalBobiStrings
import com.example.util.SoundEffects
import com.example.util.SupportedBobiLanguages
import kotlinx.coroutines.launch

@Composable
fun BobiMediaImage(
    mediaUrl: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    if (mediaUrl.startsWith("data:image")) {
        val bitmap = remember(mediaUrl) {
            try {
                val b64 = mediaUrl.substringAfter("base64,", "")
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        }
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = contentScale
            )
        } else {
            Image(
                painter = painterResource(R.drawable.bobi_logo),
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = contentScale
            )
        }
    } else if (mediaUrl.isBlank()) {
        Image(
            painter = painterResource(R.drawable.bobi_logo),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    } else {
        AsyncImage(
            model = mediaUrl,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
            error = painterResource(R.drawable.bobi_logo),
            placeholder = painterResource(R.drawable.bobi_logo)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BobiAvatar(
    avatarUrl: String,
    name: String,
    size: Dp = 44.dp,
    ringColor: Color? = null,
    isOnline: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongPressInspect: ((String) -> Unit)? = null
) {
    val inspectTarget = avatarUrl.ifBlank { "" }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .then(
                if (ringColor != null) Modifier.border(2.5.dp, ringColor, CircleShape).padding(3.dp)
                else Modifier
            )
            .combinedClickable(
                onClick = { onClick?.invoke() },
                onLongClick = {
                    SoundEffects.play(BobiSoundType.CLICK)
                    onLongPressInspect?.invoke(inspectTarget)
                }
            )
    ) {
        BobiMediaImage(
            mediaUrl = avatarUrl,
            contentDescription = name,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape),
            contentScale = ContentScale.Crop
        )
        if (isOnline) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(BobiYellow)
                    .border(2.dp, BobiWhite, CircleShape)
            )
        }
    }
}

@Composable
fun FullscreenAvatarDialog(
    avatarUrl: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var dragY by remember { mutableFloatStateOf(0f) }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 4f)
        if (scale > 1f) {
            offset += panChange
        } else {
            offset = Offset.Zero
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
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragY > 140f) onDismiss() else dragY = 0f
                        },
                        onVerticalDrag = { _, amount ->
                            if (scale <= 1.05f && amount > 0f) dragY += amount
                        }
                    )
                }
        ) {
            BobiMediaImage(
                mediaUrl = avatarUrl,
                contentDescription = "Profile photo fullscreen",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .align(Alignment.Center)
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y + dragY
                    )
                    .transformable(transformState)
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = {
                            scale = if (scale > 1.2f) 1f else 2.2f
                            offset = Offset.Zero
                        })
                    }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .testTag("close_fullscreen_avatar")
                ) {
                    Icon(Icons.Default.Close, contentDescription = strings.cancel, tint = Color.White)
                }

                Button(
                    onClick = {
                        SoundEffects.play(BobiSoundType.CLICK)
                        scope.launch {
                            val res = if (avatarUrl.isBlank()) {
                                val bmp = BitmapFactory.decodeResource(context.resources, R.drawable.bobi_logo)
                                GallerySaver.saveBitmapToGallery(context, bmp, "bobi_avatar_${System.currentTimeMillis()}")
                            } else {
                                GallerySaver.saveMediaUrlToGallery(context, avatarUrl, isVideo = false)
                            }
                            Toast.makeText(
                                context,
                                if (res.isSuccess) strings.savedToGallery else (res.exceptionOrNull()?.localizedMessage ?: "Error"),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.testTag("save_fullscreen_avatar")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.save, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun LatteHeartBurstOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (visible) 1.25f else 0.4f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "heartBurst"
    )
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.4f),
        exit = fadeOut() + scaleOut(targetScale = 1.4f),
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.Filled.Favorite,
            contentDescription = null,
            tint = BobiLatte,
            modifier = Modifier
                .size(112.dp)
                .graphicsLayer(scaleX = scale, scaleY = scale)
        )
    }
}

@Composable
fun BobiTopHeader(
    title: String,
    onBluetoothClick: () -> Unit,
    onGlobeClick: () -> Unit,
    trailingContent: @Composable () -> Unit = {}
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.bobi_logo),
                    contentDescription = title,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, BobiLatte, CircleShape),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                trailingContent()
                IconButton(
                    onClick = {
                        SoundEffects.play(BobiSoundType.CLICK)
                        onBluetoothClick()
                    },
                    modifier = Modifier.size(48.dp).testTag("header_bluetooth_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Bluetooth,
                        contentDescription = "Bluetooth Share",
                        tint = BobiLatte
                    )
                }
                IconButton(
                    onClick = {
                        SoundEffects.play(BobiSoundType.CLICK)
                        onGlobeClick()
                    },
                    modifier = Modifier.size(48.dp).testTag("header_globe_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = "Language Picker",
                        tint = BobiLatte
                    )
                }
            }
        }
    }
}

enum class BobiTab {
    HOME, SEARCH, CAMERA, MESSAGES, PROFILE
}

@Composable
fun BobiBottomNavBar(
    currentTab: BobiTab,
    unreadMessagesCount: Int,
    onSelectTab: (BobiTab) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .shadow(12.dp, RoundedCornerShape(32.dp), ambientColor = BobiLatte, spotColor = BobiLatte),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { SoundEffects.play(BobiSoundType.CLICK); onSelectTab(BobiTab.HOME) },
                    modifier = Modifier.size(48.dp).testTag("nav_home")
                ) {
                    Icon(
                        imageVector = if (currentTab == BobiTab.HOME) Icons.Filled.Home else Icons.Outlined.Home,
                        contentDescription = "Home",
                        tint = if (currentTab == BobiTab.HOME) BobiLatte else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                }

                IconButton(
                    onClick = { SoundEffects.play(BobiSoundType.CLICK); onSelectTab(BobiTab.SEARCH) },
                    modifier = Modifier.size(48.dp).testTag("nav_search")
                ) {
                    Icon(
                        imageVector = if (currentTab == BobiTab.SEARCH) Icons.Filled.Search else Icons.Outlined.Search,
                        contentDescription = "Search",
                        tint = if (currentTab == BobiTab.SEARCH) BobiLatte else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(Modifier.width(64.dp))

                Box {
                    IconButton(
                        onClick = { SoundEffects.play(BobiSoundType.OPEN_CHAT); onSelectTab(BobiTab.MESSAGES) },
                        modifier = Modifier.size(48.dp).testTag("nav_messages")
                    ) {
                        Icon(
                            imageVector = if (currentTab == BobiTab.MESSAGES) Icons.Filled.Mail else Icons.Outlined.MailOutline,
                            contentDescription = "Messages",
                            tint = if (currentTab == BobiTab.MESSAGES) BobiLatte else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(27.dp)
                        )
                    }
                    if (unreadMessagesCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 6.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(BobiBlush)
                                .border(1.dp, BobiLatte, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = unreadMessagesCount.coerceAtMost(99).toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = BobiEspresso,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { SoundEffects.play(BobiSoundType.CLICK); onSelectTab(BobiTab.PROFILE) },
                    modifier = Modifier.size(48.dp).testTag("nav_profile")
                ) {
                    Icon(
                        imageVector = if (currentTab == BobiTab.PROFILE) Icons.Filled.Person else Icons.Outlined.PersonOutline,
                        contentDescription = "Profile",
                        tint = if (currentTab == BobiTab.PROFILE) BobiLatte else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        // Floating Big Bright Yellow Center Camera Button
        Box(
            modifier = Modifier
                .offset(y = (-14).dp)
                .size(66.dp)
                .shadow(14.dp, CircleShape, ambientColor = BobiEspresso, spotColor = BobiLatte)
                .clip(CircleShape)
                .background(BobiYellow)
                .border(3.dp, MaterialTheme.colorScheme.background, CircleShape)
                .clickable {
                    SoundEffects.play(BobiSoundType.CAMERA)
                    onSelectTab(BobiTab.CAMERA)
                }
                .testTag("nav_camera_fab"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.CameraAlt,
                contentDescription = "Camera",
                tint = BobiEspresso,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
fun LanguagePickerDialog(
    selectedCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalBobiStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Language, contentDescription = null, tint = BobiLatte)
                Spacer(Modifier.width(8.dp))
                Text("${strings.language} (${SupportedBobiLanguages.size}+)", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            LazyColumn(modifier = Modifier.height(380.dp)) {
                items(SupportedBobiLanguages, key = { it.code }) { lang ->
                    val isSelected = lang.code == selectedCode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) BobiBeige.copy(alpha = 0.5f) else Color.Transparent)
                            .clickable {
                                SoundEffects.play(BobiSoundType.CLICK)
                                onSelect(lang.code)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(lang.nativeName, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text(lang.englishName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isSelected) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = BobiLatte)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = BobiLatte, fontWeight = FontWeight.Bold)
            }
        }
    )
}
