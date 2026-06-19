package com.mttakao.resimemo.util

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object OcrImagePreprocessorThresholds {
    const val RESIZED_MIN_DIMENSION = 1200
    const val RESIZED_TARGET_MIN_DIMENSION = 1600
    const val CONTRAST_BRIGHTNESS = 12
    const val CONTRAST_FACTOR = 1.22f
    const val GRAYSCALE_CONTRAST_BRIGHTNESS = 8
    const val GRAYSCALE_CONTRAST_FACTOR = 1.28f
    const val MAX_OUTPUT_DIMENSION = 4096
}

object OcrImagePreprocessor {

    const val VARIANT_ORIGINAL = "original"
    const val VARIANT_CONTRAST = "contrast"
    const val VARIANT_GRAYSCALE_CONTRAST = "grayscale_contrast"
    const val VARIANT_RESIZED = "resized"
    const val VARIANT_CROPPED_RECEIPT = "cropped_receipt_optional"

    val allVariantNames: List<String> = listOf(
        VARIANT_ORIGINAL,
        VARIANT_CONTRAST,
        VARIANT_GRAYSCALE_CONTRAST,
        VARIANT_RESIZED,
        VARIANT_CROPPED_RECEIPT
    )

    fun buildVariants(
        source: Bitmap,
        includeOptionalCrop: Boolean = true
    ): List<OcrImageVariant> {
        val variants = mutableListOf<OcrImageVariant>()
        buildVariant(source, VARIANT_ORIGINAL)?.let(variants::add)

        for (name in listOf(VARIANT_CONTRAST, VARIANT_GRAYSCALE_CONTRAST, VARIANT_RESIZED)) {
            runCatching { buildVariant(source, name) }
                .getOrNull()
                ?.let(variants::add)
        }

        if (includeOptionalCrop) {
            runCatching { buildVariant(source, VARIANT_CROPPED_RECEIPT) }
                .getOrNull()
                ?.let(variants::add)
        }

        return variants.ifEmpty {
            listOf(
                OcrImageVariant(
                    variantName = VARIANT_ORIGINAL,
                    bitmap = safeCopy(source),
                    note = "フォールバック（補正生成失敗）",
                    debugInfo = sizeDebugInfo(source)
                )
            )
        }
    }

    fun buildVariant(source: Bitmap, variantName: String): OcrImageVariant? {
        return when (variantName) {
            VARIANT_ORIGINAL -> OcrImageVariant(
                variantName = variantName,
                bitmap = safeCopy(source),
                note = "元画像（補正なし）",
                debugInfo = sizeDebugInfo(source)
            )
            VARIANT_CONTRAST -> {
                val adjusted = ReceiptImagePreprocessor.applyGlobalAdjust(
                    source = source,
                    brightnessBoost = OcrImagePreprocessorThresholds.CONTRAST_BRIGHTNESS,
                    contrast = OcrImagePreprocessorThresholds.CONTRAST_FACTOR
                )
                OcrImageVariant(
                    variantName = variantName,
                    bitmap = adjusted,
                    note = "明るさ・コントラスト補正",
                    debugInfo = "brightness=${OcrImagePreprocessorThresholds.CONTRAST_BRIGHTNESS}, " +
                        "contrast=${OcrImagePreprocessorThresholds.CONTRAST_FACTOR}"
                )
            }
            VARIANT_GRAYSCALE_CONTRAST -> {
                val adjusted = applyGrayscaleContrast(
                    source = source,
                    brightnessBoost = OcrImagePreprocessorThresholds.GRAYSCALE_CONTRAST_BRIGHTNESS,
                    contrast = OcrImagePreprocessorThresholds.GRAYSCALE_CONTRAST_FACTOR
                )
                OcrImageVariant(
                    variantName = variantName,
                    bitmap = adjusted,
                    note = "グレースケール + コントラスト補正",
                    debugInfo = "brightness=${OcrImagePreprocessorThresholds.GRAYSCALE_CONTRAST_BRIGHTNESS}, " +
                        "contrast=${OcrImagePreprocessorThresholds.GRAYSCALE_CONTRAST_FACTOR}"
                )
            }
            VARIANT_RESIZED -> {
                val resized = resizeIfSmall(source) ?: return null
                OcrImageVariant(
                    variantName = variantName,
                    bitmap = resized,
                    note = "小さい文字向け拡大",
                    debugInfo = "${source.width}x${source.height} -> ${resized.width}x${resized.height}"
                )
            }
            VARIANT_CROPPED_RECEIPT -> {
                val crop = ReceiptWhiteRegionCropper.detectAndCrop(source)
                val cropped = crop.croppedBitmap ?: return null
                if (!crop.success) {
                    cropped.recycle()
                    return null
                }
                OcrImageVariant(
                    variantName = variantName,
                    bitmap = cropped,
                    note = "白いレシート領域をトリミング",
                    debugInfo = buildString {
                        append("score=${"%.2f".format(crop.score)}")
                        crop.cropConfidence?.let { append(", confidence=$it") }
                        crop.cropRect?.let { rect ->
                            append(", rect=${rect.left},${rect.top}-${rect.right},${rect.bottom}")
                        }
                    }
                )
            }
            else -> null
        }
    }

    internal fun applyGrayscaleContrast(
        source: Bitmap,
        brightnessBoost: Int,
        contrast: Float
    ): Bitmap {
        val w = source.width
        val h = source.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val pixel = source.getPixel(x, y)
                val lum = ReceiptImagePreprocessor.luminance(
                    Color.red(pixel),
                    Color.green(pixel),
                    Color.blue(pixel)
                ).roundToInt()
                val adjusted = adjustChannel(lum, brightnessBoost, contrast)
                out.setPixel(x, y, Color.rgb(adjusted, adjusted, adjusted))
            }
        }
        return out
    }

    internal fun resizeIfSmall(source: Bitmap): Bitmap? {
        val minDim = min(source.width, source.height)
        if (minDim >= OcrImagePreprocessorThresholds.RESIZED_MIN_DIMENSION) return null
        val scale = OcrImagePreprocessorThresholds.RESIZED_TARGET_MIN_DIMENSION.toFloat() / minDim
        val newW = (source.width * scale)
            .roundToInt()
            .coerceIn(1, OcrImagePreprocessorThresholds.MAX_OUTPUT_DIMENSION)
        val newH = (source.height * scale)
            .roundToInt()
            .coerceIn(1, OcrImagePreprocessorThresholds.MAX_OUTPUT_DIMENSION)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }

    internal fun safeCopy(source: Bitmap): Bitmap =
        source.copy(source.config ?: Bitmap.Config.ARGB_8888, false)

    private fun sizeDebugInfo(source: Bitmap): String =
        "${source.width}x${source.height}, avgLum=${"%.1f".format(ReceiptImagePreprocessor.averageLuminance(source))}"

    private fun adjustChannel(value: Int, brightnessBoost: Int, contrast: Float): Int {
        val centered = (value - 128f) * contrast + 128f + brightnessBoost
        return centered.roundToInt().coerceIn(0, 255)
    }
}
