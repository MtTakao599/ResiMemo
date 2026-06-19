package com.mttakao.resimemo.util

import android.content.Context
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ReceiptOcrImagePreparer {

    data class PreparedOcrImage(
        val originalImagePath: String,
        val ocrImagePath: String,
        val guideOcrImagePath: String,
        val ocrCandidates: List<OcrImageCandidate>,
        val guideCropped: Boolean,
        val guideImageWidth: Int,
        val guideImageHeight: Int,
        val whiteRegionDetected: Boolean,
        val whiteRegionScore: Float?,
        val whiteRegionFailureReason: String?,
        val whiteCropRect: WhiteRegionCropRect?,
        val cropConfidence: CropConfidence?,
        val shadowCorrectionApplied: Boolean,
        val averageLuminance: Float?,
        val ocrImageWidth: Int,
        val ocrImageHeight: Int,
        val generatedVariantNames: List<String> = emptyList()
    ) {
        val ocrSizeLabel: String get() = "${ocrImageWidth}x${ocrImageHeight}"
        val originalSizeLabel: String
            get() = decodeSize(originalImagePath)?.let { "${it.first}x${it.second}" } ?: "-"
        val anyCropped: Boolean get() = guideCropped || whiteRegionDetected
        val guideImagePath: String?
            get() = ocrCandidates.firstOrNull { it.id == OcrImageCandidate.ID_ORIGINAL }?.path
                ?: guideOcrImagePath.takeIf { it.isNotBlank() }
        val whiteCropImagePath: String?
            get() = ocrCandidates.firstOrNull { it.id == OcrImageCandidate.ID_CROPPED_RECEIPT }?.path
    }

    suspend fun prepare(context: Context, originalImagePath: String): PreparedOcrImage? =
        withContext(Dispatchers.Default) {
            prepareInternal(context, originalImagePath)
        }

    suspend fun ensureCandidate(
        context: Context,
        guideOcrImagePath: String,
        candidateId: String
    ): OcrImageCandidate? = withContext(Dispatchers.Default) {
        ensureCandidateInternal(context, guideOcrImagePath, candidateId)
    }

    private fun prepareInternal(context: Context, originalImagePath: String): PreparedOcrImage? {
        val guide = ReceiptImageCropper.prepareOcrImage(context, originalImagePath) ?: return null
        val baseBitmap = BitmapFactory.decodeFile(guide.ocrImagePath) ?: return null
        val detection = ReceiptImagePreprocessor.prepareForDetection(baseBitmap)
        val workingBitmap = if (detection.bitmap !== baseBitmap) {
            baseBitmap.recycle()
            detection.bitmap
        } else {
            detection.bitmap
        }

        val originalSaved = saveVariantBitmap(
            context = context,
            source = workingBitmap,
            variantName = OcrImagePreprocessor.VARIANT_ORIGINAL,
            prefix = "ocr_original_"
        ) ?: run {
            workingBitmap.recycle()
            return null
        }

        val cropProbe = runCatching {
            ReceiptWhiteRegionCropper.detectAndCrop(workingBitmap)
        }.getOrNull()
        cropProbe?.croppedBitmap?.recycle()

        val candidates = listOf(
            OcrImageCandidate(
                id = OcrImageCandidate.ID_ORIGINAL,
                label = OcrImagePreprocessor.VARIANT_ORIGINAL,
                path = originalSaved.path,
                priority = OcrImageCandidate.priorityFor(OcrImageCandidate.ID_ORIGINAL),
                note = "元画像（補正なし）"
            )
        )

        workingBitmap.recycle()

        return PreparedOcrImage(
            originalImagePath = originalImagePath,
            ocrImagePath = originalSaved.path,
            guideOcrImagePath = originalSaved.path,
            ocrCandidates = candidates,
            guideCropped = guide.wasCropped,
            guideImageWidth = guide.ocrImageWidth,
            guideImageHeight = guide.ocrImageHeight,
            whiteRegionDetected = cropProbe?.success == true,
            whiteRegionScore = cropProbe?.score?.takeIf { it > 0f },
            whiteRegionFailureReason = if (cropProbe?.success == true) {
                null
            } else {
                cropProbe?.failureReason ?: "レシート範囲を自動検出できませんでした"
            },
            whiteCropRect = cropProbe?.cropRect,
            cropConfidence = cropProbe?.cropConfidence,
            shadowCorrectionApplied = detection.shadowCorrectionApplied,
            averageLuminance = detection.averageLuminance.takeIf { it > 0f },
            ocrImageWidth = originalSaved.width,
            ocrImageHeight = originalSaved.height,
            generatedVariantNames = OcrImagePreprocessor.allVariantNames
        )
    }

    private fun ensureCandidateInternal(
        context: Context,
        guideOcrImagePath: String,
        candidateId: String
    ): OcrImageCandidate? {
        if (candidateId == OcrImageCandidate.ID_ORIGINAL) {
            return OcrImageCandidate(
                id = OcrImageCandidate.ID_ORIGINAL,
                label = OcrImagePreprocessor.VARIANT_ORIGINAL,
                path = guideOcrImagePath,
                priority = OcrImageCandidate.priorityFor(OcrImageCandidate.ID_ORIGINAL),
                note = "元画像（補正なし）"
            )
        }

        val baseBitmap = loadPreparedBaseBitmap(guideOcrImagePath) ?: return null
        return try {
            val variant = OcrImagePreprocessor.buildVariant(baseBitmap, candidateId) ?: return null
            try {
                val saved = saveVariantBitmap(
                    context = context,
                    source = variant.bitmap,
                    variantName = variant.variantName,
                    prefix = "ocr_${variant.variantName}_"
                ) ?: return null
                OcrImageCandidate(
                    id = candidateId,
                    label = variant.variantName,
                    path = saved.path,
                    priority = OcrImageCandidate.priorityFor(candidateId),
                    note = variant.note
                )
            } finally {
                if (variant.bitmap !== baseBitmap) {
                    variant.bitmap.recycle()
                }
            }
        } finally {
            baseBitmap.recycle()
        }
    }

    private fun loadPreparedBaseBitmap(guideOcrImagePath: String): android.graphics.Bitmap? {
        val decoded = BitmapFactory.decodeFile(guideOcrImagePath) ?: return null
        val detection = ReceiptImagePreprocessor.prepareForDetection(decoded)
        return if (detection.bitmap !== decoded) {
            decoded.recycle()
            detection.bitmap
        } else {
            detection.bitmap
        }
    }

    private data class SavedImage(val path: String, val width: Int, val height: Int)

    private fun saveVariantBitmap(
        context: Context,
        source: android.graphics.Bitmap,
        variantName: String,
        prefix: String
    ): SavedImage? {
        val bitmap = if (variantName == OcrImagePreprocessor.VARIANT_ORIGINAL) {
            OcrImagePreprocessor.safeCopy(source)
        } else {
            OcrImagePreprocessor.buildVariant(source, variantName)?.bitmap ?: return null
        }
        return try {
            val path = ImageStorage.saveReceiptBitmap(context, bitmap, prefix = prefix)
            path?.let {
                SavedImage(
                    path = it,
                    width = bitmap.width,
                    height = bitmap.height
                )
            }
        } finally {
            if (bitmap !== source) {
                bitmap.recycle()
            }
        }
    }

    private fun decodeSize(path: String): Pair<Int, Int>? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) return null
        return options.outWidth to options.outHeight
    }
}
