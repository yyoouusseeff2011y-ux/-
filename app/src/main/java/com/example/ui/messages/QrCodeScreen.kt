package com.example.ui.messages

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.BobiMainViewModel
import com.example.ui.components.BobiAvatar
import com.example.ui.theme.BobiBeige
import com.example.ui.theme.BobiEspresso
import com.example.ui.theme.BobiLatte
import com.example.ui.theme.BobiWhite
import com.example.ui.theme.BobiYellow
import com.example.util.BobiSoundType
import com.example.util.GallerySaver
import com.example.util.LocalBobiStrings
import com.example.util.QrCodeUtils
import com.example.util.SoundEffects
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

@Composable
fun QrCodeScreen(
    viewModel: BobiMainViewModel,
    onBack: () -> Unit,
    onUserScannedOpenChat: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()
    val currentUser by viewModel.currentPublicUser.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var useCameraScanner by remember { mutableStateOf(false) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) useCameraScanner = true
    }

    val handleDecodedUserId: (String) -> Unit = { targetUid ->
        scope.launch {
            val found = viewModel.userRepo.getPublicUser(targetUid).getOrNull()
            if (found != null) {
                SoundEffects.play(BobiSoundType.OPEN_CHAT)
                val chatRes = viewModel.chatRepo.getOrCreateDirectChat(found.userId)
                val chatId = chatRes.getOrNull()
                if (chatId != null) {
                    onUserScannedOpenChat(chatId)
                }
            } else {
                Toast.makeText(context, "User not found in Bobi", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val galleryQrPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val decodedUid = QrCodeUtils.scanQrFromImageUri(context, uri)
                if (decodedUid != null) {
                    handleDecodedUserId(decodedUid)
                } else {
                    Toast.makeText(context, "No valid Bobi QR code found in image", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val qrBitmap = remember(viewModel.currentUserId) {
        QrCodeUtils.generateQrBitmap(QrCodeUtils.encodeUserPayload(viewModel.currentUserId), 600)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.width(8.dp))
            Text(strings.qrCodeTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = BobiEspresso,
            indicator = { pos ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(pos[selectedTab]),
                    color = BobiLatte
                )
            }
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0; useCameraScanner = false }, text = { Text(strings.myQr, fontWeight = FontWeight.Bold) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(strings.scanQr, fontWeight = FontWeight.Bold) })
        }

        if (selectedTab == 0) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = BobiWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                    modifier = Modifier.border(2.dp, BobiBeige, RoundedCornerShape(28.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        BobiAvatar(
                            avatarUrl = currentUser?.avatarUrl.orEmpty(),
                            name = currentUser?.fullName ?: "Bobi",
                            size = 64.dp,
                            ringColor = BobiLatte
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = currentUser?.fullName ?: "Bobi User",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = BobiEspresso
                        )
                        Text(
                            text = "@${currentUser?.username ?: viewModel.currentUserId.take(8)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BobiLatte
                        )
                        Spacer(Modifier.height(16.dp))
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "My Bobi QR Code",
                            modifier = Modifier.size(220.dp).clip(RoundedCornerShape(16.dp))
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "ID: ${viewModel.currentUserId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BobiLatte
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            SoundEffects.play(BobiSoundType.SHARE)
                            try {
                                val file = File(context.cacheDir, "bobi_my_qr.png")
                                FileOutputStream(file).use { out ->
                                    qrBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                                }
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, strings.shareQr))
                            } catch (e: Exception) {
                                Toast.makeText(context, e.localizedMessage, Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.weight(1f).testTag("share_my_qr")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.shareQr, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            SoundEffects.play(BobiSoundType.CLICK)
                            scope.launch {
                                val res = GallerySaver.saveBitmapToGallery(context, qrBitmap, "bobi_qr_${viewModel.currentUserId}")
                                Toast.makeText(
                                    context,
                                    if (res.isSuccess) strings.savedToGallery else "Error",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.weight(1f).testTag("download_my_qr")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = BobiLatte, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.download, color = BobiLatte, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            if (hasCameraPermission) useCameraScanner = true
                            else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.weight(1f).testTag("scan_qr_camera_btn")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.scanWithCamera, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            galleryQrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.weight(1f).testTag("scan_qr_gallery_btn")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = BobiLatte, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.scanFromGallery, color = BobiLatte, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(16.dp))

                if (useCameraScanner && hasCameraPermission) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .border(3.dp, BobiYellow, RoundedCornerShape(24.dp))
                    ) {
                        QrCameraScannerPreview(
                            lifecycleOwner = lifecycleOwner,
                            onQrDetected = { uid ->
                                useCameraScanner = false
                                handleDecodedUserId(uid)
                            }
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(BobiBeige.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${strings.scanWithCamera} / ${strings.scanFromGallery}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QrCameraScannerPreview(
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    onQrDetected: (String) -> Unit
) {
    val context = LocalContext.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val detectedOnce = remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { executor.shutdown() }
    }

    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val scanner = BarcodeScanning.getClient()
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    analysis.setAnalyzer(executor) { imageProxy ->
                        val mediaImage = imageProxy.image
                        if (mediaImage != null && !detectedOnce.value) {
                            val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                            scanner.process(inputImage)
                                .addOnSuccessListener { barcodes ->
                                    val uid = barcodes.firstNotNullOfOrNull { b ->
                                        b.rawValue?.let { QrCodeUtils.parseUserId(it) }
                                    }
                                    if (uid != null && !detectedOnce.value) {
                                        detectedOnce.value = true
                                        onQrDetected(uid)
                                    }
                                }
                                .addOnCompleteListener { imageProxy.close() }
                        } else {
                            imageProxy.close()
                        }
                    }
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                } catch (_: Exception) {
                }
            }, ContextCompat.getMainExecutor(context))
            previewView
        },
        modifier = Modifier.fillMaxSize()
    )
}
