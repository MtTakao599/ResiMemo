package com.mttakao.resimemo.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream

sealed class ReceiptImageLoadResult {
    data class Success(val path: String) : ReceiptImageLoadResult()

    data class Error(
        val message: String,
        val reason: Reason
    ) : ReceiptImageLoadResult()

    enum class Reason {
        NOT_SELECTED,
        UNSUPPORTED_FORMAT,
        LOAD_FAILED
    }
}

object ReceiptImageLoader {
    private const val TAG = "ResiMemoOcr"

    private val SUPPORTED_MIME_TYPES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/pjpeg",
        "image/png",
        "image/webp",
        "image/heic",
        "image/heif",
        "image/heic-sequence",
        "image/heif-sequence"
    )

    fun loadFromUri(context: Context, uri: Uri?): ReceiptImageLoadResult {
        if (uri == null) {
            return ReceiptImageLoadResult.Error(
                message = ReceiptImageLoadMessages.SELECT_RECEIPT,
                reason = ReceiptImageLoadResult.Reason.NOT_SELECTED
            )
        }

        val mimeType = context.contentResolver.getType(uri)
        if (mimeType != null && !isSupportedMimeType(mimeType)) {
            Log.w(TAG, "Unsupported MIME type: $mimeType uri=$uri")
            return ReceiptImageLoadResult.Error(
                message = ReceiptImageLoadMessages.UNSUPPORTED_FORMAT,
                reason = ReceiptImageLoadResult.Reason.UNSUPPORTED_FORMAT
            )
        }

        return runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes()
            } ?: return ReceiptImageLoadResult.Error(
                message = ReceiptImageLoadMessages.LOAD_FAILED,
                reason = ReceiptImageLoadResult.Reason.LOAD_FAILED
            )

            if (bytes.isEmpty()) {
                return ReceiptImageLoadResult.Error(
                    message = ReceiptImageLoadMessages.LOAD_FAILED,
                    reason = ReceiptImageLoadResult.Reason.LOAD_FAILED
                )
            }

            val decoded = decodeSampledBitmap(bytes) ?: return ReceiptImageLoadResult.Error(
                message = if (mimeType != null) {
                    ReceiptImageLoadMessages.UNSUPPORTED_FORMAT
                } else {
                    ReceiptImageLoadMessages.LOAD_FAILED
                },
                reason = if (mimeType != null) {
                    ReceiptImageLoadResult.Reason.UNSUPPORTED_FORMAT
                } else {
                    ReceiptImageLoadResult.Reason.LOAD_FAILED
                }
            )

            val orientation = readExifOrientation(bytes)
            val oriented = ImageStorage.applyExifOrientation(decoded, orientation)
            if (oriented !== decoded) {
                decoded.recycle()
            }

            val path = ImageStorage.saveReceiptBitmap(context, oriented)
            oriented.recycle()
            if (path == null) {
                ReceiptImageLoadResult.Error(
                    message = ReceiptImageLoadMessages.LOAD_FAILED,
                    reason = ReceiptImageLoadResult.Reason.LOAD_FAILED
                )
            } else {
                ReceiptImageLoadResult.Success(path)
            }
        }.getOrElse { error ->
            Log.e(TAG, "Failed to load receipt image uri=$uri", error)
            ReceiptImageLoadResult.Error(
                message = ReceiptImageLoadMessages.LOAD_FAILED,
                reason = ReceiptImageLoadResult.Reason.LOAD_FAILED
            )
        }
    }

    internal fun isSupportedMimeType(mimeType: String): Boolean {
        val normalized = mimeType.lowercase()
        if (normalized.startsWith("image/")) {
            if (normalized == "image/*") return true
            return normalized in SUPPORTED_MIME_TYPES
        }
        return false
    }

    private fun decodeSampledBitmap(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val sampleSize = calculateInSampleSize(
            width = bounds.outWidth,
            height = bounds.outHeight,
            maxWidth = ImageStorage.MAX_SAVE_WIDTH
        )
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxWidth: Int): Int {
        var sampleSize = 1
        if (width > maxWidth) {
            var halfWidth = width / 2
            var halfHeight = height / 2
            while (halfWidth / sampleSize >= maxWidth && halfHeight / sampleSize >= 1) {
                sampleSize *= 2
            }
        }
        return sampleSize.coerceAtLeast(1)
    }

    private fun readExifOrientation(bytes: ByteArray): Int = runCatching {
        ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    internal fun writeTestJpegWithOrientation(
        file: File,
        bitmap: Bitmap,
        orientation: Int
    ) {
        FileOutputStream(file).use { output ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)
        }
        val exif = ExifInterface(file.absolutePath)
        exif.setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
        exif.saveAttributes()
    }

    internal fun writeTestPng(file: File, bitmap: Bitmap) {
        FileOutputStream(file).use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        }
    }
}
