package com.mttakao.resimemo.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.min

enum class CropConfidence {
    HIGH,
    MEDIUM,
    LOW
}

object ReceiptWhiteRegionThresholds {
    const val PAPER_MIN_RGB = 145
    const val PAPER_MAX_CHANNEL_DIFF = 75
    const val PAPER_SCORE_THRESHOLD = 0.42f
    const val PROCESS_MAX_WIDTH = 600
    const val MIN_WIDTH_RATIO = 0.15f
    const val MAX_WIDTH_RATIO = 0.90f
    const val MIN_HEIGHT_RATIO = 0.25f
    const val MIN_HEIGHT_TO_WIDTH_RATIO = 1.5f
    const val MIN_AREA_RATIO = 0.08f
    const val MAX_AREA_RATIO = 0.92f
    const val MAX_CENTER_X_OFFSET_RATIO = 0.25f
    const val PADDING_X_RATIO = 0.07f
    const val PADDING_TOP_RATIO = 0.09f
    const val PADDING_BOTTOM_RATIO = 0.20f
    const val COLUMN_PAPER_ROW_FRACTION = 0.15f
    const val ROW_PAPER_COLUMN_FRACTION = 0.12f
    const val MIN_INNER_PAPER_DENSITY = 0.30f
    const val MAX_INNER_PAPER_DENSITY_FOR_SCATTER = 0.98f
    const val ROW_GAP_BRIDGE_RATIO = 0.10f
    const val CENTER_COLUMN_START_RATIO = 0.20f
    const val CENTER_COLUMN_END_RATIO = 0.80f
    const val CONFIDENCE_HIGH = 0.58f
    const val CONFIDENCE_MEDIUM = 0.38f
    const val MEDIUM_EXPAND_X_RATIO = 0.08f
    const val MEDIUM_EXPAND_TOP_RATIO = 0.10f
    const val MEDIUM_EXPAND_BOTTOM_RATIO = 0.18f
}

data class WhiteRegionCropRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

data class WhiteRegionCropResult(
    val success: Boolean,
    val croppedBitmap: Bitmap? = null,
    val cropRect: WhiteRegionCropRect? = null,
    val sourceWidth: Int = 0,
    val sourceHeight: Int = 0,
    val score: Float = 0f,
    val cropConfidence: CropConfidence? = null,
    val averageLuminance: Float = 0f,
    val shadowCorrectionApplied: Boolean = false,
    val failureReason: String? = null
)

internal object ReceiptWhiteRegionLogic {

    fun paperScore(red: Int, green: Int, blue: Int): Float {
        if (red < ReceiptWhiteRegionThresholds.PAPER_MIN_RGB) return 0f
        if (green < ReceiptWhiteRegionThresholds.PAPER_MIN_RGB) return 0f
        if (blue < ReceiptWhiteRegionThresholds.PAPER_MIN_RGB) return 0f
        val maxC = maxOf(red, green, blue)
        val minC = minOf(red, green, blue)
        if (maxC - minC >= ReceiptWhiteRegionThresholds.PAPER_MAX_CHANNEL_DIFF) return 0f

        val brightness = ReceiptImagePreprocessor.luminance(red, green, blue) / 255f
        val saturation = (maxC - minC).toFloat() / ReceiptWhiteRegionThresholds.PAPER_MAX_CHANNEL_DIFF
        val saturationScore = 1f - saturation.coerceIn(0f, 1f)
        return (brightness * 0.62f + saturationScore * 0.38f).coerceIn(0f, 1f)
    }

    fun isPaperPixel(red: Int, green: Int, blue: Int): Boolean =
        paperScore(red, green, blue) >= ReceiptWhiteRegionThresholds.PAPER_SCORE_THRESHOLD

    data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val width: Int get() = right - left + 1
        val height: Int get() = bottom - top + 1
        val centerX: Float get() = (left + right) / 2f
        val area: Int get() = width * height
    }

    data class ValidationResult(
        val accepted: Boolean,
        val score: Float,
        val confidence: CropConfidence,
        val reason: String?
    )

    fun findBoundsFromMergedRows(
        paperMask: BooleanArray,
        scaledWidth: Int,
        scaledHeight: Int
    ): Bounds? {
        val centerLeft = (scaledWidth * ReceiptWhiteRegionThresholds.CENTER_COLUMN_START_RATIO).toInt()
        val centerRight = (scaledWidth * ReceiptWhiteRegionThresholds.CENTER_COLUMN_END_RATIO).toInt()
        val centerWidth = centerRight - centerLeft + 1
        val rowThreshold = (centerWidth * ReceiptWhiteRegionThresholds.ROW_PAPER_COLUMN_FRACTION)
            .toInt().coerceAtLeast(2)
        val maxGap = (scaledHeight * ReceiptWhiteRegionThresholds.ROW_GAP_BRIDGE_RATIO)
            .toInt().coerceAtLeast(3)

        val paperRows = BooleanArray(scaledHeight)
        for (y in 0 until scaledHeight) {
            var count = 0
            for (x in centerLeft..centerRight) {
                if (paperMask[y * scaledWidth + x]) count++
            }
            paperRows[y] = count >= rowThreshold
        }

        val segments = mutableListOf<IntRange>()
        var start = -1
        var gap = 0
        for (y in 0 until scaledHeight) {
            if (paperRows[y]) {
                if (start < 0) start = y
                gap = 0
            } else if (start >= 0) {
                gap++
                if (gap > maxGap) {
                    segments.add(start..(y - gap))
                    start = -1
                    gap = 0
                }
            }
        }
        if (start >= 0) {
            val end = scaledHeight - 1
            segments.add(start..end)
        }
        if (segments.isEmpty()) return null

        val mergedTop = segments.minOf { it.first }
        val mergedBottom = segments.maxOf { it.last }

        val colPaper = IntArray(scaledWidth)
        for (y in mergedTop..mergedBottom) {
            for (x in 0 until scaledWidth) {
                if (paperMask[y * scaledWidth + x]) colPaper[x]++
            }
        }
        val colThreshold = ((mergedBottom - mergedTop + 1) *
            ReceiptWhiteRegionThresholds.COLUMN_PAPER_ROW_FRACTION).toInt().coerceAtLeast(2)

        var left = -1
        var right = -1
        for (x in 0 until scaledWidth) {
            if (colPaper[x] >= colThreshold) {
                if (left < 0) left = x
                right = x
            }
        }
        if (left < 0 || right < 0) return null
        return Bounds(left, mergedTop, right, mergedBottom)
    }

    fun validateBounds(
        bounds: Bounds,
        imageWidth: Int,
        imageHeight: Int,
        innerPaperCount: Int,
        totalInnerPixels: Int
    ): ValidationResult {
        val w = bounds.width
        val h = bounds.height
        val imageArea = imageWidth * imageHeight

        if (w < imageWidth * ReceiptWhiteRegionThresholds.MIN_WIDTH_RATIO) {
            return reject("幅が小さすぎる")
        }
        if (w > imageWidth * ReceiptWhiteRegionThresholds.MAX_WIDTH_RATIO) {
            return reject("幅が広すぎる")
        }
        if (h < imageHeight * ReceiptWhiteRegionThresholds.MIN_HEIGHT_RATIO) {
            return reject("高さが小さすぎる")
        }
        if (h <= w * ReceiptWhiteRegionThresholds.MIN_HEIGHT_TO_WIDTH_RATIO) {
            return reject("横長または縦横比不足")
        }
        val areaRatio = bounds.area.toFloat() / imageArea
        if (areaRatio < ReceiptWhiteRegionThresholds.MIN_AREA_RATIO) {
            return reject("面積が小さすぎる")
        }
        if (areaRatio > ReceiptWhiteRegionThresholds.MAX_AREA_RATIO) {
            return reject("画像全体に近すぎる")
        }

        val imageCenterX = imageWidth / 2f
        val centerOffset = abs(bounds.centerX - imageCenterX) / imageWidth
        if (centerOffset > ReceiptWhiteRegionThresholds.MAX_CENTER_X_OFFSET_RATIO) {
            return reject("中心が端に寄りすぎ")
        }

        val density = if (totalInnerPixels > 0) {
            innerPaperCount.toFloat() / totalInnerPixels
        } else {
            0f
        }
        if (density < ReceiptWhiteRegionThresholds.MIN_INNER_PAPER_DENSITY) {
            return reject("紙領域が分散しすぎ")
        }

        val aspectScore = (h.toFloat() / w).coerceAtMost(4f) / 4f
        val centerScore = 1f - (centerOffset / ReceiptWhiteRegionThresholds.MAX_CENTER_X_OFFSET_RATIO)
        val densityScore = when {
            density > ReceiptWhiteRegionThresholds.MAX_INNER_PAPER_DENSITY_FOR_SCATTER -> 0.7f
            else -> density.coerceIn(0f, 1f)
        }
        val areaScore = when {
            areaRatio in 0.15f..0.75f -> 1f
            else -> 0.6f
        }
        val heightCoverage = h.toFloat() / imageHeight
        val heightScore = when {
            heightCoverage >= 0.55f -> 1f
            heightCoverage >= 0.40f -> 0.75f
            else -> 0.45f
        }
        val score = (
            aspectScore * 0.28f +
                centerScore * 0.22f +
                densityScore * 0.20f +
                areaScore * 0.12f +
                heightScore * 0.18f
            ).coerceIn(0f, 1f)

        val confidence = when {
            score >= ReceiptWhiteRegionThresholds.CONFIDENCE_HIGH -> CropConfidence.HIGH
            score >= ReceiptWhiteRegionThresholds.CONFIDENCE_MEDIUM -> CropConfidence.MEDIUM
            else -> CropConfidence.LOW
        }

        if (confidence == CropConfidence.LOW) {
            return ValidationResult(false, score, confidence, "信頼度が低い（広めcrop推奨）")
        }

        return ValidationResult(true, score, confidence, null)
    }

    fun expandForMediumConfidence(
        bounds: Bounds,
        imageWidth: Int,
        imageHeight: Int
    ): Bounds {
        val expandX = (imageWidth * ReceiptWhiteRegionThresholds.MEDIUM_EXPAND_X_RATIO).toInt()
        val expandTop = (imageHeight * ReceiptWhiteRegionThresholds.MEDIUM_EXPAND_TOP_RATIO).toInt()
        val expandBottom = (imageHeight * ReceiptWhiteRegionThresholds.MEDIUM_EXPAND_BOTTOM_RATIO).toInt()
        return Bounds(
            left = (bounds.left - expandX).coerceAtLeast(0),
            top = (bounds.top - expandTop).coerceAtLeast(0),
            right = (bounds.right + expandX).coerceAtMost(imageWidth - 1),
            bottom = (bounds.bottom + expandBottom).coerceAtMost(imageHeight - 1)
        )
    }

    fun applyPadding(
        bounds: Bounds,
        imageWidth: Int,
        imageHeight: Int
    ): WhiteRegionCropRect {
        val padX = (imageWidth * ReceiptWhiteRegionThresholds.PADDING_X_RATIO).toInt()
        val padTop = (imageHeight * ReceiptWhiteRegionThresholds.PADDING_TOP_RATIO).toInt()
        val padBottom = (imageHeight * ReceiptWhiteRegionThresholds.PADDING_BOTTOM_RATIO).toInt()
        val left = (bounds.left - padX).coerceAtLeast(0)
        val top = (bounds.top - padTop).coerceAtLeast(0)
        val right = (bounds.right + padX).coerceAtMost(imageWidth - 1)
        val bottom = (bounds.bottom + padBottom).coerceAtMost(imageHeight - 1)
        return WhiteRegionCropRect(left, top, right + 1, bottom + 1)
    }

    private fun reject(reason: String): ValidationResult =
        ValidationResult(false, 0f, CropConfidence.LOW, reason)
}

object ReceiptWhiteRegionCropper {

    fun detectAndCrop(bitmap: Bitmap): WhiteRegionCropResult {
        val sourceWidth = bitmap.width
        val sourceHeight = bitmap.height
        if (sourceWidth < 32 || sourceHeight < 32) {
            return failure(sourceWidth, sourceHeight, "画像が小さすぎる")
        }

        val scale = min(
            1f,
            ReceiptWhiteRegionThresholds.PROCESS_MAX_WIDTH.toFloat() / sourceWidth
        )
        val scaledW = (sourceWidth * scale).toInt().coerceAtLeast(1)
        val scaledH = (sourceHeight * scale).toInt().coerceAtLeast(1)
        val scaled = if (scaledW == sourceWidth && scaledH == sourceHeight) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, scaledW, scaledH, true)
        }
        val shouldRecycleScaled = scaled !== bitmap

        return try {
            val detection = detectOnScaled(scaled, scale)
            if (!detection.success) {
                return failure(
                    sourceWidth,
                    sourceHeight,
                    detection.failureReason ?: "検出失敗",
                    detection.averageLuminance,
                    detection.shadowCorrectionApplied,
                    detection.score
                )
            }
            val rect = detection.cropRect ?: return failure(sourceWidth, sourceHeight, "crop矩形なし")
            if (rect.width < 16 || rect.height < 16) {
                return failure(sourceWidth, sourceHeight, "crop矩形が小さすぎる")
            }
            val cropped = Bitmap.createBitmap(bitmap, rect.left, rect.top, rect.width, rect.height)
            WhiteRegionCropResult(
                success = true,
                croppedBitmap = cropped,
                cropRect = rect,
                sourceWidth = sourceWidth,
                sourceHeight = sourceHeight,
                score = detection.score,
                cropConfidence = detection.cropConfidence,
                averageLuminance = detection.averageLuminance,
                shadowCorrectionApplied = detection.shadowCorrectionApplied
            )
        } finally {
            if (shouldRecycleScaled) scaled.recycle()
        }
    }

    fun detectAndCrop(sourcePath: String): WhiteRegionCropResult {
        val bitmap = BitmapFactory.decodeFile(sourcePath)
            ?: return failure(0, 0, "画像を読み込めない")
        return try {
            detectAndCrop(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private fun detectOnScaled(
        scaled: Bitmap,
        scale: Float
    ): WhiteRegionCropResult {
        val scaledW = scaled.width
        val scaledH = scaled.height

        val preprocess = ReceiptImagePreprocessor.prepareForDetection(scaled)
        val working = preprocess.bitmap
        val shouldRecycleWorking = working !== scaled

        return try {
            val paperMask = BooleanArray(scaledW * scaledH)
            for (y in 0 until scaledH) {
                for (x in 0 until scaledW) {
                    val pixel = working.getPixel(x, y)
                    paperMask[y * scaledW + x] = ReceiptWhiteRegionLogic.isPaperPixel(
                        Color.red(pixel),
                        Color.green(pixel),
                        Color.blue(pixel)
                    )
                }
            }

            val bounds = ReceiptWhiteRegionLogic.findBoundsFromMergedRows(paperMask, scaledW, scaledH)
                ?: return failure(
                    scaledW,
                    scaledH,
                    "紙領域が不足",
                    preprocess.averageLuminance,
                    preprocess.shadowCorrectionApplied
                )

            var innerPaper = 0
            val innerTotal = bounds.area
            for (y in bounds.top..bounds.bottom) {
                for (x in bounds.left..bounds.right) {
                    if (paperMask[y * scaledW + x]) innerPaper++
                }
            }

            val validation = ReceiptWhiteRegionLogic.validateBounds(
                bounds = bounds,
                imageWidth = scaledW,
                imageHeight = scaledH,
                innerPaperCount = innerPaper,
                totalInnerPixels = innerTotal
            )
            if (!validation.accepted) {
                return failure(
                    scaledW,
                    scaledH,
                    validation.reason ?: "候補矩形が不適切",
                    preprocess.averageLuminance,
                    preprocess.shadowCorrectionApplied,
                    validation.score
                )
            }

            val sourceWidth = if (scale > 0f) (scaledW / scale).toInt() else scaledW
            val sourceHeight = if (scale > 0f) (scaledH / scale).toInt() else scaledH
            val invScale = if (scale > 0f) 1f / scale else 1f
            var mapped = ReceiptWhiteRegionLogic.Bounds(
                left = (bounds.left * invScale).toInt().coerceIn(0, sourceWidth - 1),
                top = (bounds.top * invScale).toInt().coerceIn(0, sourceHeight - 1),
                right = (bounds.right * invScale).toInt().coerceIn(0, sourceWidth - 1),
                bottom = (bounds.bottom * invScale).toInt().coerceIn(0, sourceHeight - 1)
            )
            if (validation.confidence == CropConfidence.MEDIUM) {
                mapped = ReceiptWhiteRegionLogic.expandForMediumConfidence(
                    mapped,
                    sourceWidth,
                    sourceHeight
                )
            }
            val padded = ReceiptWhiteRegionLogic.applyPadding(mapped, sourceWidth, sourceHeight)

            WhiteRegionCropResult(
                success = true,
                cropRect = padded,
                sourceWidth = sourceWidth,
                sourceHeight = sourceHeight,
                score = validation.score,
                cropConfidence = validation.confidence,
                averageLuminance = preprocess.averageLuminance,
                shadowCorrectionApplied = preprocess.shadowCorrectionApplied
            )
        } finally {
            if (shouldRecycleWorking) working.recycle()
        }
    }

    private fun failure(
        sourceWidth: Int,
        sourceHeight: Int,
        reason: String,
        averageLuminance: Float = 0f,
        shadowCorrectionApplied: Boolean = false,
        score: Float = 0f
    ): WhiteRegionCropResult = WhiteRegionCropResult(
        success = false,
        sourceWidth = sourceWidth,
        sourceHeight = sourceHeight,
        score = score,
        cropConfidence = CropConfidence.LOW,
        averageLuminance = averageLuminance,
        shadowCorrectionApplied = shadowCorrectionApplied,
        failureReason = reason
    )
}
