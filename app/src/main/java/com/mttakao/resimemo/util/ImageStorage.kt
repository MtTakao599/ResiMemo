package com.mttakao.resimemo.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ImageStorage {
    private const val TAG = "ResiMemoOcr"
    internal const val MAX_SAVE_WIDTH = 1600
    private const val JPEG_QUALITY = 80

    @Deprecated(
        message = "Use ReceiptImageLoader.loadFromUri for gallery images",
        replaceWith = ReplaceWith("ReceiptImageLoader.loadFromUri(context, sourceUri)")
    )
    fun saveReceiptImage(context: Context, sourceUri: Uri): String? =
        when (val result = ReceiptImageLoader.loadFromUri(context, sourceUri)) {
            is ReceiptImageLoadResult.Success -> result.path
            is ReceiptImageLoadResult.Error -> null
        }

    fun saveReceiptBitmap(
        context: Context,
        bitmap: Bitmap,
        prefix: String = ""
    ): String? = runCatching {
        val dir = File(context.filesDir, "receipt_images").apply { mkdirs() }
        val dest = File(dir, "${prefix}${UUID.randomUUID()}.jpg")
        val scaled = scaleDown(bitmap)
        FileOutputStream(dest).use { output ->
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
            output.flush()
        }
        if (scaled !== bitmap) scaled.recycle()
        verifySavedFile(dest)
    }.getOrNull()

    internal fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> {
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.postScale(1f, -1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun verifySavedFile(file: File): String {
        if (!file.exists() || file.length() == 0L) {
            Log.e(TAG, "Saved image invalid: path=${file.absolutePath}")
            throw IllegalStateException("画像の保存に失敗しました")
        }
        Log.i(
            TAG,
            "Saved image OK: path=${file.absolutePath} uri=${file.toUri()} size=${file.length()}"
        )
        return file.absolutePath
    }

    private fun scaleDown(bitmap: Bitmap): Bitmap {
        if (bitmap.width <= MAX_SAVE_WIDTH) return bitmap
        val ratio = MAX_SAVE_WIDTH.toFloat() / bitmap.width
        val height = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, MAX_SAVE_WIDTH, height, true)
    }
}
