package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

class ImageStorageManager(private val context: Context) {

    fun imagesDirectory(): File {
        val dir = File(context.filesDir, "POS/product_images")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun createCameraTempUri(): Uri {
        val tempDir = File(context.cacheDir, "camera_temp")
        if (!tempDir.exists()) tempDir.mkdirs()
        val tempFile = File(tempDir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
    }

    /**
     * Compresses a selected/captured photo to max 400x400px JPEG inside filesDir/POS/product_images/
     * and returns the relative path (e.g., "POS/product_images/img_xxxx.jpg") for SQLite storage.
     */
    fun saveCompressedProductImage(sourceUri: Uri): Result<String> {
        return try {
            val resolver = context.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, boundsOpts)
            }

            val maxDim = max(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
            var sampleSize = 1
            while (maxDim / sampleSize > 800) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: return Result.failure(IllegalStateException("Unable to read selected image"))

            val scale = minOf(400f / decoded.width, 400f / decoded.height, 1f)
            val targetW = (decoded.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (decoded.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val fileName = "img_${UUID.randomUUID().toString().take(10)}.jpg"
            val outFile = File(imagesDirectory(), fileName)
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            scaled.recycle()

            Result.success("POS/product_images/$fileName")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun resolveImageFile(relativePath: String?): File? = resolveImageFile(context, relativePath)

    companion object {
        fun resolveImageFile(context: Context, relativePath: String?): File? {
            if (relativePath.isNullOrBlank() || relativePath.startsWith("drawable:")) return null
            val candidates = listOf(
                File(context.filesDir, relativePath),
                File(context.filesDir, "POS/$relativePath"),
                File(context.filesDir, relativePath.removePrefix("POS/"))
            )
            return candidates.firstOrNull { it.exists() && it.isFile }
        }
    }
}
