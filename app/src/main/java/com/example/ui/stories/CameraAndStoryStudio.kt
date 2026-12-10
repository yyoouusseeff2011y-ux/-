package com.example.ui.stories

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.PublicUser
import com.example.ui.BobiMainViewModel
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
import kotlin.math.roundToInt

private data class DrawStroke(
    val points: List<Offset>,
    val color: Color,
    val width: Float,
    val eraser: Boolean
)

private data class TextOverlayItem(
    val id: Long,
    val text: String,
    val color: Color,
    val sizeSp: Float,
    val serif: Boolean,
    val offsetX: Float,
    val offsetY: Float
)

private data class VideoClipSegment(
    val id: Int,
    val label: String,
    val startSec: Int,
    val endSec: Int
)

@Composable
fun CameraAndStudioScreen(
    viewModel: BobiMainViewModel,
    initialModeStory: Boolean = false,
    onBack: () -> Unit,
    onStartLiveStream: (String) -> Unit,
    onPublished: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()
    val storageHelper = remember { MediaStorageHelper(context) }
    val currentUser by viewModel.currentPublicUser.collectAsStateWithLifecycle()

    var hasCameraAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCameraAudioPerm = (result[Manifest.permission.CAMERA] == true)
    }

    var capturedUri by remember { mutableStateOf<Uri?>(null) }
    var capturedIsVideo by remember { mutableStateOf(false) }
    var inStoryStudio by remember { mutableStateOf(initialModeStory) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var showGoLivePrompt by remember { mutableStateOf(false) }
    var liveTitleInput by remember { mutableStateOf("") }

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }

    val mediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            capturedIsVideo = mime.startsWith("video")
            capturedUri = uri
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0
            while (isRecording && recordingSeconds < 60) {
                delay(1000)
                recordingSeconds += 1
            }
            if (recordingSeconds >= 60 && isRecording) {
                activeRecording?.stop()
                isRecording = false
            }
        }
    }

    if (capturedUri == null) {
        // Camera Capture Mode
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            if (hasCameraAudioPerm) {
                AndroidView(
                    factory = { ctx -> PreviewView(ctx) },
                    update = { previewView ->
                        val providerFuture = ProcessCameraProvider.getInstance(context)
                        providerFuture.addListener({
                            try {
                                val provider = providerFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                                val imgCap = ImageCapture.Builder().build()
                                val recorder = Recorder.Builder()
                                    .setQualitySelector(QualitySelector.from(Quality.HD))
                                    .build()
                                val vidCap = VideoCapture.withOutput(recorder)
                                imageCapture = imgCap
                                videoCapture = vidCap
                                val selector = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                                provider.unbindAll()
                                provider.bindToLifecycle(lifecycleOwner, selector, preview, imgCap, vidCap)
                            } catch (_: Exception) {
                            }
                        }, ContextCompat.getMainExecutor(context))
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(strings.cameraTitle, color = BobiWhite, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            permLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso)
                    ) {
                        Text(strings.capturePhoto, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                        }
                    ) {
                        Text(strings.storyStudio, color = BobiYellow)
                    }
                }
            }

            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
                ) {
                    Icon(Icons.Default.Close, contentDescription = strings.cancel, tint = Color.White)
                }

                if (isRecording) {
                    Surface(color = BobiYellow, shape = RoundedCornerShape(16.dp)) {
                        Text(
                            text = "00:${recordingSeconds.toString().padStart(2, '0')} / 01:00",
                            color = BobiEspresso,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    Button(
                        onClick = { showGoLivePrompt = true },
                        colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("go_live_button")
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.goLive, fontWeight = FontWeight.Bold)
                    }
                }

                IconButton(
                    onClick = { useFrontCamera = !useFrontCamera },
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
                ) {
                    Icon(Icons.Default.Cameraswitch, contentDescription = "Switch Camera", tint = Color.White)
                }
            }

            // Bottom Capture Controls
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(bottom = 14.dp)
                ) {
                    Surface(
                        color = if (!inStoryStudio) BobiYellow else Color.Black.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.clickable { inStoryStudio = false }
                    ) {
                        Text(
                            text = strings.posts,
                            color = if (!inStoryStudio) BobiEspresso else Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    Surface(
                        color = if (inStoryStudio) BobiYellow else Color.Black.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.clickable { inStoryStudio = true }
                    ) {
                        Text(
                            text = strings.storiesTitle,
                            color = if (inStoryStudio) BobiEspresso else Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                        },
                        modifier = Modifier.size(52.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)).testTag("pick_gallery_media")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = "Gallery", tint = Color.White)
                    }

                    // Shutter Button (Photo)
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(BobiYellow)
                            .border(4.dp, Color.White, CircleShape)
                            .clickable {
                                SoundEffects.play(BobiSoundType.CAMERA)
                                val cap = imageCapture ?: return@clickable
                                val file = File(context.cacheDir, "bobi_photo_${System.currentTimeMillis()}.jpg")
                                val opts = ImageCapture.OutputFileOptions.Builder(file).build()
                                cap.takePicture(
                                    opts,
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageSavedCallback {
                                        override fun onImageSaved(res: ImageCapture.OutputFileResults) {
                                            capturedIsVideo = false
                                            capturedUri = Uri.fromFile(file)
                                        }
                                        override fun onError(exception: ImageCaptureException) {
                                            Toast.makeText(context, exception.localizedMessage, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                            }
                            .testTag("camera_shutter_button")
                    )

                    // Video Record Toggle Button (up to 60s)
                    IconButton(
                        onClick = {
                            if (isRecording) {
                                activeRecording?.stop()
                                isRecording = false
                            } else {
                                val vc = videoCapture ?: return@IconButton
                                val file = File(context.cacheDir, "bobi_vid_${System.currentTimeMillis()}.mp4")
                                val opts = FileOutputOptions.Builder(file).build()
                                val hasAudio = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                var pending = vc.output.prepareRecording(context, opts)
                                if (hasAudio) pending = pending.withAudioEnabled()
                                isRecording = true
                                activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                                    if (event is VideoRecordEvent.Finalize) {
                                        isRecording = false
                                        if (!event.hasError()) {
                                            capturedIsVideo = true
                                            capturedUri = Uri.fromFile(file)
                                        }
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(if (isRecording) BobiLatte else Color.White.copy(alpha = 0.2f))
                            .testTag("camera_video_record_button")
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Videocam,
                            contentDescription = strings.recordVideo,
                            tint = Color.White
                        )
                    }
                }
            }
        }
    } else if (!inStoryStudio) {
        // Post Publisher View
        var caption by remember { mutableStateOf("") }
        var isPublishing by remember { mutableStateOf(false) }
        var progress by remember { mutableFloatStateOf(0f) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { capturedUri = null }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(strings.publishPost, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextButton(onClick = { inStoryStudio = true }) {
                    Text(strings.storyStudio, color = BobiLatte, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(BobiBeige)
            ) {
                if (capturedIsVideo) {
                    BobiVideoPlayer(videoUrl = capturedUri.toString(), modifier = Modifier.fillMaxSize(), initialMuted = false)
                } else {
                    AsyncImage(model = capturedUri, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = caption,
                onValueChange = { caption = it },
                label = { Text(strings.writeComment) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                maxLines = 3
            )

            if (isPublishing) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(progress = { progress }, color = BobiYellow, modifier = Modifier.fillMaxWidth())
            }

            Spacer(Modifier.weight(1f))

            Button(
                onClick = {
                    SoundEffects.play(BobiSoundType.SEND)
                    isPublishing = true
                    scope.launch {
                        val uri = capturedUri!!
                        val uploadRes = if (capturedIsVideo) {
                            storageHelper.uploadFileUri(uri, "posts/${viewModel.currentUserId}", "mp4") { progress = it }
                        } else {
                            storageHelper.uploadImageUri(uri, "posts/${viewModel.currentUserId}") { progress = it }
                        }
                        val url = uploadRes.getOrNull()
                        if (url != null) {
                            val author = currentUser ?: PublicUser(userId = viewModel.currentUserId, fullName = "Bobi User", username = "bobi")
                            val res = viewModel.feedRepo.createPost(author, url, if (capturedIsVideo) "video" else "image", caption)
                            isPublishing = false
                            if (res.isSuccess) {
                                onPublished()
                            } else {
                                Toast.makeText(context, res.exceptionOrNull()?.localizedMessage ?: "Error", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            isPublishing = false
                            Toast.makeText(context, uploadRes.exceptionOrNull()?.localizedMessage ?: "Upload failed", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                enabled = !isPublishing,
                colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("publish_post_button")
            ) {
                if (isPublishing) CircularProgressIndicator(Modifier.size(22.dp), color = BobiEspresso)
                else Text(strings.publishPost, fontWeight = FontWeight.Bold)
            }
        }
    } else {
        // FULL STORY MONTAGE STUDIO
        StoryMontageStudioScreen(
            mediaUri = capturedUri!!,
            isVideo = capturedIsVideo,
            viewModel = viewModel,
            onBack = { capturedUri = null },
            onPublished = onPublished
        )
    }

    if (showGoLivePrompt) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showGoLivePrompt = false },
            title = { Text(strings.goLive, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = liveTitleInput,
                    onValueChange = { liveTitleInput = it },
                    label = { Text(strings.liveNow) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showGoLivePrompt = false
                        onStartLiveStream(liveTitleInput.ifBlank { "Bobi Live" })
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso)
                ) {
                    Text(strings.goLive, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showGoLivePrompt = false }) { Text(strings.cancel, color = BobiLatte) }
            }
        )
    }
}

// Helper alias avoidance for CameraX ImageCaptureCallback clean compilation
private typealias ImageCaptureException_unused = Nothing

@Composable
fun StoryMontageStudioScreen(
    mediaUri: Uri,
    isVideo: Boolean,
    viewModel: BobiMainViewModel,
    onBack: () -> Unit,
    onPublished: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()
    val storageHelper = remember { MediaStorageHelper(context) }
    val currentUser by viewModel.currentPublicUser.collectAsStateWithLifecycle()

    var activeTool by remember { mutableIntStateOf(0) } // 0=Filter, 1=Music, 2=Text, 3=Stickers/Poll, 4=Draw, 5=Montage
    var selectedFilter by remember { mutableStateOf("Original") }

    // Music state
    var musicTitle by remember { mutableStateOf("") }
    var musicUri by remember { mutableStateOf<Uri?>(null) }
    var musicTrimRange by remember { mutableStateOf(0f..15000f) }
    var musicVolume by remember { mutableFloatStateOf(0.8f) }
    var previewPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    // Text Overlays
    val textOverlays = remember { mutableStateListOf<TextOverlayItem>() }
    var newTextInput by remember { mutableStateOf("") }
    var newTextColor by remember { mutableStateOf(Color.White) }
    var newTextSize by remember { mutableFloatStateOf(24f) }
    var newTextSerif by remember { mutableStateOf(false) }

    // Stickers / GIF / Poll / Question
    val selectedStickers = remember { mutableStateListOf<String>() }
    var pollQuestion by remember { mutableStateOf("") }
    var pollOptionA by remember { mutableStateOf("") }
    var pollOptionB by remember { mutableStateOf("") }
    var questionPrompt by remember { mutableStateOf("") }

    // Freehand Pen Draw
    val strokes = remember { mutableStateListOf<DrawStroke>() }
    var currentStrokePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var penColor by remember { mutableStateOf(BobiYellow) }
    var penWidth by remember { mutableFloatStateOf(10f) }
    var eraserMode by remember { mutableStateOf(false) }

    // Video Montage Controls
    var videoSpeed by remember { mutableFloatStateOf(1f) }
    var rotationDeg by remember { mutableIntStateOf(0) }
    var cropRatio by remember { mutableStateOf("9:16") }
    var trimRangeSec by remember { mutableStateOf(0f..60f) }
    val clipSegments = remember {
        mutableStateListOf(
            VideoClipSegment(1, "Clip 1 (0s-20s)", 0, 20),
            VideoClipSegment(2, "Clip 2 (20s-40s)", 20, 40)
        )
    }
    var mergedClipCount by remember { mutableIntStateOf(1) }

    var isPreviewMode by remember { mutableStateOf(false) }
    var isPublishing by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            musicUri = uri
            musicTitle = uri.lastPathSegment?.substringAfterLast('/') ?: "Phone Song.mp3"
            previewPlayer?.release()
            previewPlayer = try {
                MediaPlayer.create(context, uri)?.apply {
                    setVolume(musicVolume, musicVolume)
                    isLooping = true
                    start()
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    val extraClipPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            mergedClipCount += 1
            clipSegments.add(VideoClipSegment(clipSegments.size + 1, "Merged Clip #$mergedClipCount", 0, 15))
        }
    }

    DisposableEffect(Unit) {
        onDispose { previewPlayer?.release() }
    }

    LaunchedEffect(musicVolume) {
        previewPlayer?.setVolume(musicVolume, musicVolume)
    }

    val aspect = when (cropRatio) {
        "1:1" -> 1f
        "4:5" -> 0.8f
        else -> 9f / 16f
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF140E0A))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BobiWhite)
            }
            Text(strings.storyStudio, color = BobiWhite, fontWeight = FontWeight.Bold)
            Button(
                onClick = { isPreviewMode = !isPreviewMode },
                colors = ButtonDefaults.buttonColors(containerColor = BobiBeige, contentColor = BobiEspresso),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(if (isPreviewMode) "Edit" else strings.previewPublish, fontWeight = FontWeight.Bold)
            }
        }

        // Story Canvas Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .aspectRatio(aspect)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.Black)
                    .then(
                        if (activeTool == 4 && !isPreviewMode) {
                            Modifier.pointerInput(penColor, penWidth, eraserMode) {
                                detectDragGestures(
                                    onDragStart = { pos -> currentStrokePoints = listOf(pos) },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        currentStrokePoints = currentStrokePoints + change.position
                                    },
                                    onDragEnd = {
                                        if (currentStrokePoints.isNotEmpty()) {
                                            strokes.add(DrawStroke(currentStrokePoints, penColor, penWidth, eraserMode))
                                            currentStrokePoints = emptyList()
                                        }
                                    }
                                )
                            }
                        } else Modifier
                    )
            ) {
                val filter = colorFilterForName(selectedFilter)
                if (isVideo) {
                    BobiVideoPlayer(
                        videoUrl = mediaUri.toString(),
                        playbackSpeed = videoSpeed,
                        initialMuted = false,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(rotationZ = rotationDeg.toFloat())
                    )
                } else {
                    AsyncImage(
                        model = mediaUri,
                        contentDescription = null,
                        colorFilter = filter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(rotationZ = rotationDeg.toFloat())
                    )
                }

                // Drawing Canvas Layer
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                ) {
                    fun drawOne(pts: List<Offset>, color: Color, width: Float, eraser: Boolean) {
                        if (pts.size < 2) return
                        val path = Path().apply {
                            moveTo(pts.first().x, pts.first().y)
                            pts.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        drawPath(
                            path = path,
                            color = if (eraser) Color.Transparent else color,
                            blendMode = if (eraser) BlendMode.Clear else BlendMode.SrcOver,
                            style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                    strokes.forEach { s -> drawOne(s.points, s.color, s.width, s.eraser) }
                    drawOne(currentStrokePoints, penColor, penWidth, eraserMode)
                }

                // Draggable Text Overlays
                textOverlays.forEachIndexed { idx, item ->
                    Text(
                        text = item.text,
                        color = item.color,
                        fontSize = item.sizeSp.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = if (item.serif) FontFamily.Serif else FontFamily.SansSerif,
                        modifier = Modifier
                            .offset { IntOffset(item.offsetX.roundToInt(), item.offsetY.roundToInt()) }
                            .pointerInput(item.id) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    val cur = textOverlays[idx]
                                    textOverlays[idx] = cur.copy(
                                        offsetX = cur.offsetX + drag.x,
                                        offsetY = cur.offsetY + drag.y
                                    )
                                }
                            }
                            .padding(8.dp)
                    )
                }

                // Stickers & Music Badge
                Column(
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (musicTitle.isNotBlank()) {
                        Surface(color = BobiEspresso.copy(alpha = 0.78f), shape = RoundedCornerShape(14.dp)) {
                            Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.MusicNote, contentDescription = null, tint = BobiYellow, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(musicTitle, color = BobiWhite, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    if (selectedStickers.isNotEmpty()) {
                        Text(selectedStickers.joinToString(" "), fontSize = 28.sp)
                    }
                }

                if (pollQuestion.isNotBlank()) {
                    Surface(
                        color = BobiWhite.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
                    ) {
                        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(pollQuestion, color = BobiEspresso, fontWeight = FontWeight.Bold)
                            Text("${pollOptionA.ifBlank { "Yes" }}  |  ${pollOptionB.ifBlank { "No" }}", color = BobiLatte, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        // Editor Tools Area
        if (!isPreviewMode) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StudioToolIcon(Icons.Default.FilterVintage, strings.filters, activeTool == 0) { activeTool = 0 }
                StudioToolIcon(Icons.Default.MusicNote, strings.music, activeTool == 1) { activeTool = 1 }
                StudioToolIcon(Icons.Default.TextFields, strings.textOverlay, activeTool == 2) { activeTool = 2 }
                StudioToolIcon(Icons.Default.EmojiEmotions, strings.stickers, activeTool == 3) { activeTool = 3 }
                StudioToolIcon(Icons.Default.Brush, strings.draw, activeTool == 4) { activeTool = 4 }
                StudioToolIcon(Icons.Default.ContentCut, strings.montage, activeTool == 5) { activeTool = 5 }
            }

            Surface(
                color = Color(0xFF241912),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                modifier = Modifier.fillMaxWidth().height(175.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp).verticalScroll(rememberScrollState())) {
                    when (activeTool) {
                        0 -> {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(BobiStoryFilters) { preset ->
                                    val sel = selectedFilter == preset.name
                                    Surface(
                                        color = if (sel) BobiYellow else BobiEspresso,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.clickable { selectedFilter = preset.name }
                                    ) {
                                        Text(
                                            preset.name,
                                            color = if (sel) BobiEspresso else BobiWhite,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                        1 -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { audioPicker.launch(arrayOf("audio/*")) },
                                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso)
                                ) {
                                    Text(if (musicTitle.isBlank()) strings.music else musicTitle.take(16), fontWeight = FontWeight.Bold)
                                }
                                Text("Vol ${(musicVolume * 100).toInt()}%", color = BobiWhite, style = MaterialTheme.typography.labelSmall)
                            }
                            Slider(value = musicVolume, onValueChange = { musicVolume = it })
                            Text("Trim Audio: ${musicTrimRange.start.toInt() / 1000}s - ${musicTrimRange.endInclusive.toInt() / 1000}s", color = BobiLatte, style = MaterialTheme.typography.labelSmall)
                            RangeSlider(value = musicTrimRange, onValueChange = { musicTrimRange = it }, valueRange = 0f..60000f)
                        }
                        2 -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newTextInput,
                                    onValueChange = { newTextInput = it },
                                    placeholder = { Text(strings.textOverlay, color = BobiLatte) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        if (newTextInput.isNotBlank()) {
                                            textOverlays.add(TextOverlayItem(System.currentTimeMillis(), newTextInput, newTextColor, newTextSize, newTextSerif, 80f, 160f))
                                            newTextInput = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso)
                                ) { Text("Add") }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(Color.White, BobiYellow, BobiLatte, BobiBlush, BobiEspresso).forEach { c ->
                                    Box(
                                        modifier = Modifier.size(26.dp).clip(CircleShape).background(c)
                                            .border(2.dp, if (newTextColor == c) BobiYellow else Color.Transparent, CircleShape)
                                            .clickable { newTextColor = c }
                                    )
                                }
                                TextButton(onClick = { newTextSerif = !newTextSerif }) {
                                    Text(if (newTextSerif) "Serif" else "Rounded", color = BobiYellow)
                                }
                            }
                            Slider(value = newTextSize, onValueChange = { newTextSize = it }, valueRange = 16f..48f)
                        }
                        3 -> {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf("☕", "✨", "💛", "🤎", "🔥", "🎉", "🌸", "GIF:☕Sparkle", "GIF:✨Vibe")) { st ->
                                    Surface(
                                        color = BobiEspresso,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.clickable { selectedStickers.add(st) }
                                    ) {
                                        Text(st, color = BobiWhite, modifier = Modifier.padding(8.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(value = pollQuestion, onValueChange = { pollQuestion = it }, label = { Text("Poll", color = BobiLatte) }, modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(value = questionPrompt, onValueChange = { questionPrompt = it }, label = { Text("Question", color = BobiLatte) }, modifier = Modifier.weight(1f), singleLine = true)
                            }
                            if (pollQuestion.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(value = pollOptionA, onValueChange = { pollOptionA = it }, label = { Text("Option A", color = BobiLatte) }, modifier = Modifier.weight(1f), singleLine = true)
                                    OutlinedTextField(value = pollOptionB, onValueChange = { pollOptionB = it }, label = { Text("Option B", color = BobiLatte) }, modifier = Modifier.weight(1f), singleLine = true)
                                }
                            }
                        }
                        4 -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(BobiYellow, BobiLatte, BobiWhite, BobiBlush, BobiEspresso).forEach { c ->
                                    Box(
                                        modifier = Modifier.size(28.dp).clip(CircleShape).background(c)
                                            .border(2.dp, if (!eraserMode && penColor == c) Color.White else Color.Transparent, CircleShape)
                                            .clickable { eraserMode = false; penColor = c }
                                    )
                                }
                                TextButton(onClick = { eraserMode = !eraserMode }) {
                                    Text(if (eraserMode) "Eraser ON" else "Eraser", color = BobiYellow)
                                }
                                IconButton(onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }) {
                                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = BobiWhite)
                                }
                            }
                            Slider(value = penWidth, onValueChange = { penWidth = it }, valueRange = 4f..28f)
                        }
                        5 -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(0.5f, 1f, 1.5f, 2f).forEach { spd ->
                                    Surface(
                                        color = if (videoSpeed == spd) BobiYellow else BobiEspresso,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.clickable { videoSpeed = spd }
                                    ) {
                                        Text("${spd}x", color = if (videoSpeed == spd) BobiEspresso else BobiWhite, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                IconButton(onClick = { rotationDeg = (rotationDeg + 90) % 360 }) {
                                    Icon(Icons.Default.RotateRight, contentDescription = "Rotate", tint = BobiYellow)
                                }
                                listOf("9:16", "1:1", "4:5").forEach { r ->
                                    Surface(
                                        color = if (cropRatio == r) BobiYellow else BobiEspresso,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.clickable { cropRatio = r }
                                    ) {
                                        Text(r, color = if (cropRatio == r) BobiEspresso else BobiWhite, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            Text("Trim: ${trimRangeSec.start.toInt()}s - ${trimRangeSec.endInclusive.toInt()}s", color = BobiLatte, style = MaterialTheme.typography.labelSmall)
                            RangeSlider(value = trimRangeSec, onValueChange = { trimRangeSec = it }, valueRange = 0f..60f)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = {
                                    val mid = ((trimRangeSec.start + trimRangeSec.endInclusive) / 2).toInt()
                                    clipSegments.add(VideoClipSegment(clipSegments.size + 1, "Split @ ${mid}s", mid, trimRangeSec.endInclusive.toInt()))
                                }) { Text("Split", color = BobiYellow) }
                                TextButton(onClick = { if (clipSegments.size > 1) clipSegments.removeAt(clipSegments.lastIndex) }) {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = BobiLatte, modifier = Modifier.size(16.dp))
                                    Text("Del Part", color = BobiLatte)
                                }
                                TextButton(onClick = {
                                    extraClipPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                }) { Text("+ Merge Clip", color = BobiYellow) }
                            }
                        }
                    }
                }
            }
        }

        if (isPublishing) {
            LinearProgressIndicator(progress = { uploadProgress }, color = BobiYellow, modifier = Modifier.fillMaxWidth())
        }

        Button(
            onClick = {
                SoundEffects.play(BobiSoundType.SEND)
                isPublishing = true
                scope.launch {
                    val uploadRes = if (isVideo) {
                        storageHelper.uploadFileUri(mediaUri, "stories/${viewModel.currentUserId}", "mp4") { uploadProgress = it }
                    } else {
                        storageHelper.uploadImageUri(mediaUri, "stories/${viewModel.currentUserId}") { uploadProgress = it }
                    }
                    val url = uploadRes.getOrNull()
                    if (url != null) {
                        val author = currentUser ?: PublicUser(userId = viewModel.currentUserId, fullName = "Bobi User", username = "bobi")
                        val res = viewModel.feedRepo.publishStory(
                            author = author,
                            mediaUrl = url,
                            mediaType = if (isVideo) "video" else "image",
                            filterName = selectedFilter,
                            musicTitle = musicTitle,
                            musicUri = musicUri?.toString().orEmpty(),
                            musicStartMs = musicTrimRange.start.toLong(),
                            musicEndMs = musicTrimRange.endInclusive.toLong(),
                            musicVolume = musicVolume.toDouble(),
                            speed = videoSpeed.toDouble(),
                            rotationDeg = rotationDeg.toLong(),
                            cropRatio = cropRatio,
                            caption = clipSegments.joinToString(" | ") { it.label },
                            overlayTexts = textOverlays.map { it.text },
                            stickers = selectedStickers.toList(),
                            pollQuestion = pollQuestion,
                            pollOptionA = pollOptionA.ifBlank { "Yes" },
                            pollOptionB = pollOptionB.ifBlank { "No" },
                            questionPrompt = questionPrompt
                        )
                        isPublishing = false
                        if (res.isSuccess) onPublished()
                        else Toast.makeText(context, res.exceptionOrNull()?.localizedMessage ?: "Error", Toast.LENGTH_SHORT).show()
                    } else {
                        isPublishing = false
                        Toast.makeText(context, uploadRes.exceptionOrNull()?.localizedMessage ?: "Upload failed", Toast.LENGTH_LONG).show()
                    }
                }
            },
            enabled = !isPublishing,
            colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso),
            shape = RoundedCornerShape(0.dp),
            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("publish_story_button")
        ) {
            if (isPublishing) CircularProgressIndicator(Modifier.size(22.dp), color = BobiEspresso)
            else Text(strings.publishStory, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StudioToolIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }.padding(horizontal = 4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) BobiYellow else BobiWhite, modifier = Modifier.size(22.dp))
        Text(label, color = if (selected) BobiYellow else BobiLatte, style = MaterialTheme.typography.labelSmall)
    }
}
