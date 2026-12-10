package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.tasks.await

object QrCodeUtils {
    private const val PREFIX = "bobi://user/"

    fun encodeUserPayload(uid: String): String = "$PREFIX$uid"

    fun parseUserId(raw: String): String? {
        val trimmed = raw.trim()
        return when {
            trimmed.startsWith(PREFIX) -> trimmed.removePrefix(PREFIX).takeIf { it.isNotBlank() }
            trimmed.matches(Regex("^[a-zA-Z0-9_\\-]{8,128}$")) -> trimmed
            else -> null
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap {
        val hints = mapOf(
            EncodeHintType.MARGIN to 1,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val espressoColor = Color.rgb(0x4A, 0x2F, 0x1D)
        val whiteColor = Color.WHITE
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bitmap.setPixel(x, y, if (matrix.get(x, y)) espressoColor else whiteColor)
            }
        }
        return bitmap
    }

    suspend fun scanQrFromImageUri(context: Context, uri: Uri): String? {
        return try {
            val image = InputImage.fromFilePath(context, uri)
            val scanner = BarcodeScanning.getClient()
            val barcodes = scanner.process(image).await()
            barcodes.firstNotNullOfOrNull { barcode ->
                barcode.rawValue?.let { parseUserId(it) }
            }
        } catch (_: Exception) {
            null
        }
    }
}
