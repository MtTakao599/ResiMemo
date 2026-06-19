package com.mttakao.resimemo.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

object ReceiptImageCropper {

    data class CropResult(
        val bitmap: Bitmap,
        val wasCropped: Boolean,
        val sourceWidth: Int,
        val sourceHeight: Int,
        val cropWidth: Int,
        val cropHeight: Int
    )

    fun cropForOcr(sourcePath: String): CropResult? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourcePath, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) return null

        val decodeOptions = BitmapFactory.Options()
        val source = BitmapFactory.decodeFile(sourcePath, decodeOptions) ?: return null
        return try {
            cropBitmap(source)
        } finally {
            source.recycle()
        }
    }

    fun cropBitmap(source: Bitmap): CropResult {
        val rect = ReceiptGuideSpec.cropRect(source.width, source.height)
        val coversFullImage = rect.width >= source.width && rect.height >= source.height
        if (coversFullImage) {
            return CropResult(
                bitmap = source.copy(source.config ?: Bitmap.Config.ARGB_8888, false),
                wasCropped = false,
                sourceWidth = source.width,
                sourceHeight = source.height,
                cropWidth = source.width,
                cropHeight = source.height
            )
        }
        val cropped = Bitmap.createBitmap(source, rect.left, rect.top, rect.width, rect.height)
        return CropResult(
            bitmap = cropped,
            wasCropped = true,
            sourceWidth = source.width,
            sourceHeight = source.height,
            cropWidth = rect.width,
            cropHeight = rect.height
        )
    }

    fun prepareOcrImage(context: android.content.Context, originalPath: String): PreparedOcrImage? {
        val crop = cropForOcr(originalPath) ?: return null
        val ocrPath = if (crop.wasCropped) {
            ImageStorage.saveReceiptBitmap(context, crop.bitmap, prefix = "ocr_")
        } else {
            originalPath
        }
        if (crop.wasCropped) {
            crop.bitmap.recycle()
        }
        return ocrPath?.let {
            PreparedOcrImage(
                originalImagePath = originalPath,
                ocrImagePath = it,
                wasCropped = crop.wasCropped,
                ocrImageWidth = crop.cropWidth,
                ocrImageHeight = crop.cropHeight
            )
        }
    }

    data class PreparedOcrImage(
        val originalImagePath: String,
        val ocrImagePath: String,
        val wasCropped: Boolean,
        val ocrImageWidth: Int,
        val ocrImageHeight: Int
    ) {
        val sizeLabel: String get() = "${ocrImageWidth}x${ocrImageHeight}"
    }

    fun deleteIfTemporary(path: String) {
        runCatching {
            val file = File(path)
            if (file.name.startsWith("capture_") && file.parentFile?.name == "cache") {
                file.delete()
            }
        }
    }
}
