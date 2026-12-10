package com.example.ui.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.ui.theme.BobiBeige
import com.example.ui.theme.BobiEspresso
import com.example.ui.theme.BobiLatte
import com.example.ui.theme.BobiYellow
import com.example.util.BobiSoundType
import com.example.util.LocalBobiStrings
import com.example.util.SoundEffects
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.UUID

data class NearbyBluetoothDevice(
    val name: String,
    val address: String,
    val rssi: Int,
    val device: BluetoothDevice?
)

@SuppressLint("MissingPermission")
@Composable
fun BluetoothShareDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()

    val btManager = remember { context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager }
    val adapter: BluetoothAdapter? = btManager?.adapter

    val requiredPerms = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    var hasBtPerms by remember {
        mutableStateOf(
            requiredPerms.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val devices = remember { mutableStateListOf<NearbyBluetoothDevice>() }
    var isScanning by remember { mutableStateOf(false) }
    var selectedDevice by remember { mutableStateOf<NearbyBluetoothDevice?>(null) }
    var isSending by remember { mutableStateOf(false) }
    var sendProgress by remember { mutableFloatStateOf(0f) }
    var sendSuccess by remember { mutableStateOf(false) }

    val startScan: () -> Unit = {
        devices.clear()
        try {
            adapter?.bondedDevices?.forEach { dev ->
                devices.add(
                    NearbyBluetoothDevice(
                        name = dev.name ?: "Bluetooth Device",
                        address = dev.address,
                        rssi = -52,
                        device = dev
                    )
                )
            }
            if (adapter?.isEnabled == true) {
                adapter.cancelDiscovery()
                adapter.startDiscovery()
                isScanning = true
            } else {
                Toast.makeText(context, "Please enable Bluetooth", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, e.localizedMessage, Toast.LENGTH_SHORT).show()
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { res ->
        hasBtPerms = res.values.all { it }
        if (hasBtPerms) startScan()
    }

    DisposableEffect(hasBtPerms) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val dev = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        }
                        val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, (-65).toShort()).toInt()
                        if (dev != null && devices.none { it.address == dev.address }) {
                            devices.add(
                                NearbyBluetoothDevice(
                                    name = dev.name ?: dev.address,
                                    address = dev.address,
                                    rssi = rssi,
                                    device = dev
                                )
                            )
                        }
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        isScanning = false
                    }
                }
            }
        }
        if (hasBtPerms) {
            val filter = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            }
            context.registerReceiver(receiver, filter)
        }
        onDispose {
            try {
                if (hasBtPerms) {
                    adapter?.cancelDiscovery()
                    context.unregisterReceiver(receiver)
                }
            } catch (_: Exception) {
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Bluetooth, contentDescription = null, tint = BobiLatte)
                Spacer(Modifier.width(8.dp))
                Text(strings.bluetoothTitle, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        SoundEffects.play(BobiSoundType.CLICK)
                        if (hasBtPerms) startScan() else permLauncher.launch(requiredPerms)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().testTag("bt_scan_button")
                ) {
                    Text(if (isScanning) "${strings.scanDevices}..." else strings.scanDevices, fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(10.dp))

                if (isSending) {
                    Text("${(sendProgress * 100).toInt()}%", fontWeight = FontWeight.Bold, color = BobiLatte)
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { sendProgress },
                        color = BobiYellow,
                        trackColor = BobiBeige,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (sendSuccess) {
                    Surface(color = BobiYellow.copy(alpha = 0.25f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = BobiLatte)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.appSentSuccess, fontWeight = FontWeight.Bold, color = BobiEspresso)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                LazyColumn(modifier = Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(devices, key = { it.address }) { dev ->
                        Surface(
                            color = BobiBeige.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    SoundEffects.play(BobiSoundType.CLICK)
                                    selectedDevice = dev
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(dev.name, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    Text(dev.address, style = MaterialTheme.typography.labelSmall, color = BobiLatte)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.SignalCellularAlt, contentDescription = null, tint = BobiLatte, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("${dev.rssi} dBm", style = MaterialTheme.typography.labelSmall, color = BobiLatte)
                                }
                            }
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

    selectedDevice?.let { target ->
        AlertDialog(
            onDismissRequest = { selectedDevice = null },
            title = { Text("${strings.connectedTo} ${target.name}", fontWeight = FontWeight.Bold) },
            text = { Text("Bobi APK (${target.address})") },
            confirmButton = {
                Button(
                    onClick = {
                        selectedDevice = null
                        isSending = true
                        sendProgress = 0.05f
                        sendSuccess = false
                        scope.launch {
                            val sentDirect = sendApkViaBluetoothSocket(
                                context = context,
                                target = target.device,
                                onProgress = { sendProgress = it }
                            )
                            isSending = false
                            if (sentDirect) {
                                SoundEffects.play(BobiSoundType.SEND)
                                sendSuccess = true
                            } else {
                                // Fallback to Android Bluetooth OPP FileProvider share
                                try {
                                    val apkSource = File(context.applicationInfo.sourceDir)
                                    val cacheApk = File(context.cacheDir, "Bobi.apk")
                                    apkSource.copyTo(cacheApk, overwrite = true)
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cacheApk)
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/vnd.android.package-archive"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        setPackage("com.android.bluetooth")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(shareIntent)
                                    sendProgress = 1f
                                    sendSuccess = true
                                } catch (e: Exception) {
                                    Toast.makeText(context, e.localizedMessage ?: "Bluetooth share unavailable", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiEspresso)
                ) {
                    Text(strings.confirmSend, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedDevice = null }) {
                    Text(strings.cancel, color = BobiLatte)
                }
            }
        )
    }
}

@SuppressLint("MissingPermission")
private suspend fun sendApkViaBluetoothSocket(
    context: Context,
    target: BluetoothDevice?,
    onProgress: (Float) -> Unit
): Boolean = withContext(Dispatchers.IO) {
    if (target == null) return@withContext false
    val oppUuid = UUID.fromString("00001105-0000-1000-8000-00805F9B34FB")
    return@withContext try {
        val apkFile = File(context.applicationInfo.sourceDir)
        val total = apkFile.length().coerceAtLeast(1L)
        val socket = target.createRfcommSocketToServiceRecord(oppUuid)
        socket.connect()
        socket.use { s ->
            val out = s.outputStream
            FileInputStream(apkFile).use { input ->
                val buf = ByteArray(16 * 1024)
                var sent = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    out.write(buf, 0, read)
                    sent += read
                    val pct = (sent.toFloat() / total.toFloat()).coerceIn(0.05f, 1f)
                    withContext(Dispatchers.Main) { onProgress(pct) }
                }
                out.flush()
            }
        }
        withContext(Dispatchers.Main) { onProgress(1f) }
        true
    } catch (_: Exception) {
        false
    }
}
