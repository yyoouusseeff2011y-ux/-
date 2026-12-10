package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

class MediaStorageHelper(private val context: Context) {
    private val storage: FirebaseStorage? by lazy {
        try {
            FirebaseStorage.getInstance()
        } catch (e: Exception) {
            Log.w("MediaStorage", "FirebaseStorage unavailable: ${e.message}")
            null
        }
    }

    suspend fun uploadImageUri(
        uri: Uri,
        folder: String,
        maxDimension: Int = 1080,
        allowCompactFallback: Boolean = true,
        onProgress: (Float) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            onProgress(0.15f)
            val jpegBytes = compressImageUri(uri, maxDimension, quality = 82)
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected image"))

            val ref = storage?.reference?.child("$folder/${UUID.randomUUID()}.jpg")
            if (ref != null) {
                try {
                    val uploadTask = ref.putBytes(jpegBytes)
                    uploadTask.addOnProgressListener { snap ->
                        val total = snap.totalByteCount.coerceAtLeast(1L)
                        onProgress((snap.bytesTransferred.toFloat() / total.toFloat()).coerceIn(0.1f, 0.95f))
                    }
                    uploadTask.await()
                    val url = ref.downloadUrl.await().toString()
                    onProgress(1f)
                    return@withContext Result.success(url)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("MediaStorage", "Storage upload failed, checking compact fallback: ${e.message}")
                    if (!allowCompactFallback) {
                        return@withContext Result.failure(e)
                    }
                }
            }

            if (allowCompactFallback) {
                val compactBytes = compressImageUri(uri, maxDimension = 640, quality = 65) ?: jpegBytes
                if (compactBytes.size <= 320_000) {
                    val b64 = Base64.encodeToString(compactBytes, Base64.NO_WRAP)
                    onProgress(1f)
                    return@withContext Result.success("data:image/jpeg;base64,$b64")
                }
            }
            Result.failure(IllegalStateException("Firebase Storage is not enabled yet in Firebase Console."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadFileUri(
        uri: Uri,
        folder: String,
        extension: String,
        onProgress: (Float) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val ref = storage?.reference?.child("$folder/${UUID.randomUUID()}.$extension")
                ?: return@withContext Result.failure(IllegalStateException("Firebase Storage unavailable"))
            val task = ref.putFile(uri)
            task.addOnProgressListener { snap ->
                val total = snap.totalByteCount.coerceAtLeast(1L)
                onProgress((snap.bytesTransferred.toFloat() / total.toFloat()).coerceIn(0.05f, 0.98f))
            }
            task.await()
            val url = ref.downloadUrl.await().toString()
            onProgress(1f)
            Result.success(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("MediaStorage", "File upload failed", e)
            Result.failure(e)
        }
    }

    suspend fun uploadLocalFile(
        file: File,
        folder: String,
        extension: String,
        onProgress: (Float) -> Unit = {}
    ): Result<String> = uploadFileUri(Uri.fromFile(file), folder, extension, onProgress)

    private fun compressImageUri(uri: Uri, maxDimension: Int, quality: Int): ByteArray? {
        val stream = context.contentResolver.openInputStream(uri) ?: return null
        val original = stream.use { BitmapFactory.decodeStream(it) } ?: return null
        val scale = minOf(
            1f,
            maxDimension.toFloat() / original.width.coerceAtLeast(1),
            maxDimension.toFloat() / original.height.coerceAtLeast(1)
        )
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                original,
                (original.width * scale).toInt().coerceAtLeast(1),
                (original.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            original
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        if (scaled != original) scaled.recycle()
        original.recycle()
        return out.toByteArray()
    }
}
