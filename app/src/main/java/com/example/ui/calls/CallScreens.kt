package com.example.ui.calls

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CallSession
import com.example.ui.BobiMainViewModel
import com.example.ui.components.BobiAvatar
import com.example.ui.theme.BobiBeige
import com.example.ui.theme.BobiEspresso
import com.example.ui.theme.BobiLatte
import com.example.ui.theme.BobiWhite
import com.example.ui.theme.BobiYellow
import com.example.util.LocalBobiStrings
import com.example.util.SoundEffects
import com.example.webrtc.BobiWebRtcClient
import kotlinx.coroutines.launch
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

@Composable
fun IncomingCallOverlay(
    call: CallSession,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalBobiStrings.current

    DisposableEffect(call.id) {
        SoundEffects.startRingtone(context)
        onDispose { SoundEffects.stopRingtone() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BobiEspresso.copy(alpha = 0.96f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = strings.incomingCall,
                color = BobiYellow,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(20.dp))
            BobiAvatar(
                avatarUrl = call.callerAvatarUrl,
                name = call.callerName,
                size = 112.dp,
                ringColor = BobiYellow
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = call.callerName,
                color = BobiWhite,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = call.callType.uppercase(),
                color = BobiLatte,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 28.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(
                onClick = {
                    SoundEffects.stopRingtone()
                    onDecline()
                },
                colors = ButtonDefaults.buttonColors(containerColor = BobiLatte, contentColor = BobiEspresso),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.height(56.dp).testTag("decline_call_button")
            ) {
                Icon(Icons.Default.CallEnd, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.decline, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = {
                    SoundEffects.stopRingtone()
                    onAccept()
                },
                colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.height(56.dp).testTag("accept_call_button")
            ) {
                Icon(Icons.Default.Call, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.accept, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ActiveCallScreen(
    callId: String,
    isCaller: Boolean,
    viewModel: BobiMainViewModel,
    onCallEnded: () -> Unit
) {
    BackHandler {
        onCallEnded()
    }

    val context = LocalContext.current
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()

    val callSession by viewModel.callLiveRepo.observeCall(callId)
        .collectAsStateWithLifecycle(initialValue = null)
    val candidates by viewModel.callLiveRepo.observeIceCandidates(callId)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var hasPerms by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasPerms = result[Manifest.permission.RECORD_AUDIO] == true
    }

    LaunchedEffect(Unit) {
        if (!hasPerms) {
            permLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA))
        }
    }

    val session = callSession
    val isVideo = session?.callType != "audio"

    var isMuted by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(isVideo) }
    var remoteTrack by remember { mutableStateOf<VideoTrack?>(null) }
    var statusLabel by remember { mutableStateOf("Connecting...") }
    var answeredRemote by remember { mutableStateOf(false) }
    var sentOffer by remember { mutableStateOf(false) }
    val appliedCandidates = remember { mutableSetOf<String>() }

    val webRtc = remember(callId, hasPerms, isVideo) {
        if (!hasPerms) null
        else BobiWebRtcClient(
            context = context,
            isVideoCall = isVideo,
            onIceCandidate = { ice ->
                val participants = session?.participantUids ?: listOf(viewModel.currentUserId)
                scope.launch {
                    viewModel.callLiveRepo.sendIceCandidate(
                        callId = callId,
                        participantUids = participants,
                        sdpMid = ice.sdpMid ?: "",
                        sdpMLineIndex = ice.sdpMLineIndex,
                        candidate = ice.sdp
                    )
                }
            },
            onRemoteVideoTrack = { track ->
                remoteTrack = track
            },
            onConnectionStateChanged = { state ->
                statusLabel = state.name
            }
        )
    }

    DisposableEffect(webRtc) {
        onDispose { webRtc?.dispose() }
    }

    // Signaling exchange
    LaunchedEffect(webRtc, session, isCaller) {
        val rtc = webRtc ?: return@LaunchedEffect
        val s = session ?: return@LaunchedEffect
        if (s.status == "ended" || s.status == "rejected") {
            onCallEnded()
            return@LaunchedEffect
        }
        if (isCaller && !sentOffer && s.offerSdp.isBlank()) {
            sentOffer = true
            rtc.createOffer { offer ->
                scope.launch {
                    viewModel.callLiveRepo.updateCallOffer(callId, offer)
                }
            }
        }
        if (isCaller && s.answerSdp.isNotBlank() && !answeredRemote) {
            answeredRemote = true
            rtc.setRemoteAnswer(s.answerSdp)
            statusLabel = "Connected"
        }
        if (!isCaller && s.offerSdp.isNotBlank() && !answeredRemote) {
            answeredRemote = true
            rtc.setRemoteOfferAndCreateAnswer(s.offerSdp) { answer ->
                scope.launch {
                    viewModel.callLiveRepo.updateCallStatus(callId, "active", answer)
                    statusLabel = "Connected"
                }
            }
        }
    }

    LaunchedEffect(candidates, webRtc) {
        val rtc = webRtc ?: return@LaunchedEffect
        candidates.forEach { doc ->
            if (doc.senderId != viewModel.currentUserId && !appliedCandidates.contains(doc.id)) {
                appliedCandidates.add(doc.id)
                rtc.addRemoteIceCandidate(doc.sdpMid, doc.sdpMLineIndex.toInt(), doc.candidate)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1A100A))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (isVideo && webRtc != null) {
            if (remoteTrack != null) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceViewRenderer(ctx).also { webRtc.attachRemotePreview(it, remoteTrack) }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BobiAvatar(avatarUrl = session?.callerAvatarUrl.orEmpty(), name = session?.callerName ?: "Bobi", size = 96.dp, ringColor = BobiYellow)
                    Spacer(Modifier.height(12.dp))
                    Text(session?.callerName ?: "Bobi Call", color = BobiWhite, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                    Text(statusLabel, color = BobiLatte)
                }
            }

            // Local PIP Preview
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(width = 110.dp, height = 160.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(2.dp, BobiYellow, RoundedCornerShape(18.dp))
            ) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceViewRenderer(ctx).also { webRtc.attachLocalPreview(it) }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BobiAvatar(avatarUrl = session?.callerAvatarUrl.orEmpty(), name = session?.callerName ?: "Bobi", size = 120.dp, ringColor = BobiYellow)
                Spacer(Modifier.height(16.dp))
                Text(session?.callerName ?: "Voice Call", color = BobiWhite, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(statusLabel, color = BobiLatte)
            }
        }

        // Top Status Pill
        Surface(
            color = BobiEspresso.copy(alpha = 0.72f),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.align(Alignment.TopStart).padding(16.dp)
        ) {
            Text(
                text = "${session?.callType?.uppercase() ?: "CALL"} • $statusLabel",
                color = BobiYellow,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        // Bottom Controls
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { isMuted = webRtc?.toggleMute() ?: !isMuted },
                modifier = Modifier.size(56.dp).clip(CircleShape).background(if (isMuted) BobiYellow else BobiBeige)
            ) {
                Icon(if (isMuted) Icons.Default.MicOff else Icons.Default.Mic, contentDescription = "Mute", tint = BobiEspresso)
            }

            if (isVideo) {
                IconButton(
                    onClick = { webRtc?.switchCamera() },
                    modifier = Modifier.size(56.dp).clip(CircleShape).background(BobiBeige)
                ) {
                    Icon(Icons.Default.Cameraswitch, contentDescription = "Switch Camera", tint = BobiEspresso)
                }
            }

            IconButton(
                onClick = {
                    speakerOn = !speakerOn
                    webRtc?.setSpeakerphone(speakerOn)
                },
                modifier = Modifier.size(56.dp).clip(CircleShape).background(if (speakerOn) BobiYellow else BobiBeige)
            ) {
                Icon(Icons.Default.VolumeUp, contentDescription = "Speaker", tint = BobiEspresso)
            }

            IconButton(
                onClick = {
                    scope.launch {
                        viewModel.callLiveRepo.updateCallStatus(callId, "ended")
                        onCallEnded()
                    }
                },
                modifier = Modifier.size(64.dp).clip(CircleShape).background(BobiLatte).testTag("end_call_button")
            ) {
                Icon(Icons.Default.CallEnd, contentDescription = strings.endCall, tint = BobiWhite, modifier = Modifier.size(28.dp))
            }
        }
    }
}
