package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object PhotoUtils {
    private const val MAX_DIMENSION = 384
    private const val DATA_URI_PREFIX = "data:image/jpeg;base64,"
    private const val MAX_BASE64_LENGTH = 140_000

    suspend fun encodePickedPhoto(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val appContext = context.applicationContext
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                } ?: return@withContext Result.failure(IllegalStateException("Unable to read image"))

                val rawWidth = boundsOpts.outWidth.coerceAtLeast(1)
                val rawHeight = boundsOpts.outHeight.coerceAtLeast(1)
                var sampleSize = 1
                while (max(rawWidth / sampleSize, rawHeight / sampleSize) > MAX_DIMENSION * 2) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext Result.failure(IllegalStateException("Unable to decode image"))

                val scale = MAX_DIMENSION.toFloat() / max(decoded.width, decoded.height).coerceAtLeast(1)
                val targetW = (decoded.width * scale).roundToInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).roundToInt().coerceAtLeast(1)
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                        if (it != decoded) decoded.recycle()
                    }
                } else {
                    decoded
                }

                var quality = 70
                var encoded = ""
                val out = ByteArrayOutputStream()
                while (quality >= 35) {
                    out.reset()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                    encoded = DATA_URI_PREFIX + b64
                    if (encoded.length <= MAX_BASE64_LENGTH) break
                    quality -= 10
                }
                scaled.recycle()

                if (encoded.length > MAX_BASE64_LENGTH) {
                    Result.failure(IllegalArgumentException("Image is too large even after compression"))
                } else {
                    Result.success(encoded)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun decodeDataUriToBitmap(dataUri: String): Bitmap? {
        if (!dataUri.startsWith("data:image/")) return null
        val commaIndex = dataUri.indexOf(',')
        if (commaIndex == -1 || commaIndex >= dataUri.lastIndex) return null
        return try {
            val base64 = dataUri.substring(commaIndex + 1)
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
