package com.example.data.firestore

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * Compresses an image selected via the zero-permission Android Photo Picker
 * into a compact Base64 data URI (<= ~150 KB) suitable for direct Firestore persistence
 * and seamless Coil AsyncImage rendering.
 */
object ImageEncoder {
    suspend fun encodePickerUriToDataUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected image"))
                val originalBitmap = inputStream.use { BitmapFactory.decodeStream(it) }
                    ?: return@withContext Result.failure(IllegalArgumentException("Invalid image format"))

                val maxDimension = 540
                val scale = maxDimension.toFloat() / max(originalBitmap.width, originalBitmap.height).toFloat()
                val scaledBitmap = if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        originalBitmap,
                        (originalBitmap.width * scale).toInt().coerceAtLeast(1),
                        (originalBitmap.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                } else {
                    originalBitmap
                }

                val out = ByteArrayOutputStream()
                var quality = 78
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                while (out.size() > 140_000 && quality > 40) {
                    out.reset()
                    quality -= 10
                    scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                }

                if (scaledBitmap != originalBitmap) {
                    scaledBitmap.recycle()
                }
                originalBitmap.recycle()

                val base64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                Result.success("data:image/jpeg;base64,$base64")
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
