package com.mttakao.resimemo.util

import com.mttakao.resimemo.domain.ocr.OcrEngine
import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.domain.receipt.ReceiptTotalCheckResult

data class OcrDebugAppInfo(
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val buildType: String,
    val isDebugBuild: Boolean,
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val timestamp: String
)

data class OcrDebugInputInfo(
    val captureSource: String,
    val usedCameraX: Boolean,
    val originalImagePath: String,
    val ocrImagePath: String,
    val guideImagePath: String,
    val whiteCropImagePath: String?,
    val originalImageSizeLabel: String,
    val ocrImageSizeLabel: String,
    val ocrImageWasCropped: Boolean,
    val guideCropped: Boolean,
    val whiteRegionDetected: Boolean,
    val whiteRegionScore: Float?,
    val whiteRegionFailureReason: String?,
    val shadowCorrectionApplied: Boolean,
    val averageLuminance: Float?,
    val cropConfidence: String?,
    val whiteCropRect: String?,
    val selectedOcrVariant: String,
    val ocrVariantCandidates: List<String>,
    val usedGuideFallback: Boolean,
    val ocrEngine: OcrEngine?,
    val usedLatinFallback: Boolean
)

data class OcrDebugContext(
    val appInfo: OcrDebugAppInfo,
    val inputInfo: OcrDebugInputInfo,
    val extracted: OcrExtractedData,
    val progressLog: List<String>,
    val totalCheck: ReceiptTotalCheckResult?,
    val ocrCandidateEvaluations: List<OcrCandidateEvaluation>,
    val selectedAdoptReason: String
)
