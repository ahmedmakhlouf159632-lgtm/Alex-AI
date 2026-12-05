package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

data class ProcessedSolutionImage(
    val bitmap: Bitmap,
    val compressedBytesCount: Int,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int = 0,
)

object ImageProcessor {
    private const val MAX_DIMENSION_PX = 1600
    private const val JPEG_QUALITY = 84

    fun createTempCaptureUri(context: Context): Uri {
        val dir = File(context.cacheDir, "solutions").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
    }

    suspend fun loadAndCompress(
        context: Context,
        uri: Uri,
        extraRotationDegrees: Int = 0,
    ): Result<ProcessedSolutionImage> = withContext(Dispatchers.IO) {
        try {
            val exifRotation = context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return@withContext Result.failure(IllegalArgumentException("Unable to read image dimensions."))
            }

            var sampleSize = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / sampleSize > MAX_DIMENSION_PX * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext Result.failure(IllegalArgumentException("Unable to decode selected image."))

            val totalRotation = (exifRotation + extraRotationDegrees) % 360
            val rotated = if (totalRotation != 0) {
                val matrix = Matrix().apply { postRotate(totalRotation.toFloat()) }
                val r = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                if (r != decoded) decoded.recycle()
                r
            } else {
                decoded
            }

            val maxSide = max(rotated.width, rotated.height)
            val scaled = if (maxSide > MAX_DIMENSION_PX) {
                val ratio = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
                val newW = (rotated.width * ratio).toInt().coerceAtLeast(1)
                val newH = (rotated.height * ratio).toInt().coerceAtLeast(1)
                val s = Bitmap.createScaledBitmap(rotated, newW, newH, true)
                if (s != rotated) rotated.recycle()
                s
            } else {
                rotated
            }

            // Re-encode to JPEG in memory to compress cleanly & strip EXIF metadata
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            val bytes = out.toByteArray()
            val cleanBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: scaled
            if (cleanBitmap != scaled) scaled.recycle()

            Result.success(
                ProcessedSolutionImage(
                    bitmap = cleanBitmap,
                    compressedBytesCount = bytes.size,
                    width = cleanBitmap.width,
                    height = cleanBitmap.height,
                    rotationDegrees = extraRotationDegrees,
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun rotateBitmap(source: ProcessedSolutionImage, deltaDegrees: Int = 90): ProcessedSolutionImage {
        val matrix = Matrix().apply { postRotate(deltaDegrees.toFloat()) }
        val rotated = Bitmap.createBitmap(source.bitmap, 0, 0, source.bitmap.width, source.bitmap.height, matrix, true)
        val out = ByteArrayOutputStream()
        rotated.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        val bytes = out.toByteArray()
        return ProcessedSolutionImage(
            bitmap = rotated,
            compressedBytesCount = bytes.size,
            width = rotated.width,
            height = rotated.height,
            rotationDegrees = (source.rotationDegrees + deltaDegrees) % 360,
        )
    }
}
