package com.mttakao.resimemo.ui.screens.receipt

import android.content.Context
import com.mttakao.resimemo.util.ReceiptOcrImagePreparer

object ReceiptCaptureHelper {

    suspend fun prepareCaptureResult(
        context: Context,
        imagePath: String
    ): ReceiptCaptureResult? {
        val prepared = ReceiptOcrImagePreparer.prepare(context, imagePath) ?: return null
        return toCaptureResult(prepared)
    }

    fun toCaptureResult(prepared: ReceiptOcrImagePreparer.PreparedOcrImage): ReceiptCaptureResult =
        ReceiptCaptureResult(
            originalImagePath = prepared.originalImagePath,
            ocrImagePath = prepared.ocrImagePath,
            guideImagePath = prepared.guideImagePath.orEmpty(),
            whiteCropImagePath = prepared.whiteCropImagePath,
            wasCropped = prepared.anyCropped,
            ocrImageWidth = prepared.ocrImageWidth,
            ocrImageHeight = prepared.ocrImageHeight,
            guideCropped = prepared.guideCropped,
            whiteRegionDetected = prepared.whiteRegionDetected,
            whiteRegionScore = prepared.whiteRegionScore,
            whiteRegionFailureReason = prepared.whiteRegionFailureReason,
            whiteCropRect = prepared.whiteCropRect,
            cropConfidence = prepared.cropConfidence,
            shadowCorrectionApplied = prepared.shadowCorrectionApplied,
            averageLuminance = prepared.averageLuminance,
            ocrCandidates = prepared.ocrCandidates,
            originalImageSizeLabel = prepared.originalSizeLabel,
            guideOcrImagePath = prepared.guideOcrImagePath
        )
}
