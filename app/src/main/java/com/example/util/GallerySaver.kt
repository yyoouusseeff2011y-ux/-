package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.net.URL

object GallerySaver {
    suspend fun saveBitmapToGallery(context: Context, bitmap: Bitmap, fileName: String): Result<Uri> =
        withContext(Dispatchers.IO) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "$fileName.png")
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Bobi")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to create MediaStore entry"))
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                Result.success(uri)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun saveMediaUrlToGallery(
        context: Context,
        mediaUrl: String,
        isVideo: Boolean,
        fileName: String = "bobi_${System.currentTimeMillis()}"
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            if (mediaUrl.startsWith("data:image")) {
                val base64Part = mediaUrl.substringAfter("base64,", "")
                val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: return@withContext Result.failure(IllegalStateException("Invalid image data"))
                return@withContext saveBitmapToGallery(context, bmp, fileName)
            }

            val collection = if (isVideo) {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val mime = if (isVideo) "video/mp4" else "image/jpeg"
            val ext = if (isVideo) "mp4" else "jpg"
            val dir = if (isVideo) Environment.DIRECTORY_MOVIES + "/Bobi" else Environment.DIRECTORY_PICTURES + "/Bobi"

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "$fileName.$ext")
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, dir)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val destUri = resolver.insert(collection, values)
                ?: return@withContext Result.failure(IllegalStateException("Cannot save to gallery"))

            val input: InputStream = when {
                mediaUrl.startsWith("content://") || mediaUrl.startsWith("file://") ->
                    resolver.openInputStream(Uri.parse(mediaUrl))
                        ?: return@withContext Result.failure(IllegalStateException("Cannot read media"))
                else -> URL(mediaUrl).openStream()
            }

            input.use { src ->
                resolver.openOutputStream(destUri)?.use { dst ->
                    src.copyTo(dst)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(destUri, values, null, null)
            }
            Result.success(destUri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
