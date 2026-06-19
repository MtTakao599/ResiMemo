package com.mttakao.resimemo.util

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class OcrEnhanceMode {
    NONE,
    LIGHT,
    ENHANCED
}

object ReceiptImagePreprocessorThresholds {
    const val DARK_IMAGE_AVG_LUMINANCE = 160f
    const val GLOBAL_BRIGHTNESS_BOOST_MIN = 20
    const val GLOBAL_BRIGHTNESS_BOOST_MAX = 40
    const val GLOBAL_CONTRAST_MIN = 1.15f
    const val GLOBAL_CONTRAST_MAX = 1.35f
    const val LOCAL_BLOCK_SIZE = 48
    const val LOCAL_DARK_DELTA = 22f
    const val LOCAL_LIFT_FACTOR = 0.65f
    const val LOCAL_LIFT_MAX = 45
    const val OCR_LIGHT_BRIGHTNESS = 8
    const val OCR_LIGHT_CONTRAST = 1.08f
    const val OCR_ENHANCED_BRIGHTNESS = 12
    const val OCR_ENHANCED_CONTRAST = 1.22f
    const val OCR_SHARPEN_AMOUNT = 0.35f
}

data class PreprocessResult(
    val bitmap: Bitmap,
    val averageLuminance: Float,
    val shadowCorrectionApplied: Boolean,
    val brightnessBoost: Int = 0,
    val contrastFactor: Float = 1f
)

object ReceiptImagePreprocessor {

    fun luminance(red: Int, green: Int, blue: Int): Float =
        0.299f * red + 0.587f * green + 0.114f * blue

    fun averageLuminance(bitmap: Bitmap): Float {
        val w = bitmap.width
        val h = bitmap.height
        if (w == 0 || h == 0) return 0f
        val stepX = max(1, w / 80)
        val stepY = max(1, h / 80)
        var sum = 0f
        var count = 0
        for (y in 0 until h step stepY) {
            for (x in 0 until w step stepX) {
                val pixel = bitmap.getPixel(x, y)
                sum += luminance(Color.red(pixel), Color.green(pixel), Color.blue(pixel))
                count++
            }
        }
        return if (count > 0) sum / count else 0f
    }

    fun prepareForDetection(source: Bitmap): PreprocessResult {
        val avg = averageLuminance(source)
        val needsCorrection = avg < ReceiptImagePreprocessorThresholds.DARK_IMAGE_AVG_LUMINANCE
        if (!needsCorrection) {
            return PreprocessResult(
                bitmap = source.copy(source.config ?: Bitmap.Config.ARGB_8888, false),
                averageLuminance = avg,
                shadowCorrectionApplied = false
            )
        }

        val darkness = (
            ReceiptImagePreprocessorThresholds.DARK_IMAGE_AVG_LUMINANCE - avg
            ).coerceIn(0f, 80f)
        val boost = (
            ReceiptImagePreprocessorThresholds.GLOBAL_BRIGHTNESS_BOOST_MIN +
                darkness * 0.25f
            ).roundToInt().coerceIn(
            ReceiptImagePreprocessorThresholds.GLOBAL_BRIGHTNESS_BOOST_MIN,
            ReceiptImagePreprocessorThresholds.GLOBAL_BRIGHTNESS_BOOST_MAX
        )
        val contrast = (
            ReceiptImagePreprocessorThresholds.GLOBAL_CONTRAST_MIN +
                darkness * 0.0025f
            ).coerceIn(
            ReceiptImagePreprocessorThresholds.GLOBAL_CONTRAST_MIN,
            ReceiptImagePreprocessorThresholds.GLOBAL_CONTRAST_MAX
        )

        val global = applyGlobalAdjust(source, brightnessBoost = boost, contrast = contrast)
        val corrected = applyLocalShadowLift(global)
        if (global !== source && global !== corrected) global.recycle()

        return PreprocessResult(
            bitmap = corrected,
            averageLuminance = avg,
            shadowCorrectionApplied = true,
            brightnessBoost = boost,
            contrastFactor = contrast
        )
    }

    fun prepareForOcr(source: Bitmap, mode: OcrEnhanceMode = OcrEnhanceMode.LIGHT): Bitmap {
        if (mode == OcrEnhanceMode.NONE) {
            return source.copy(source.config ?: Bitmap.Config.ARGB_8888, false)
        }
        val brightness = when (mode) {
            OcrEnhanceMode.LIGHT -> ReceiptImagePreprocessorThresholds.OCR_LIGHT_BRIGHTNESS
            OcrEnhanceMode.ENHANCED -> ReceiptImagePreprocessorThresholds.OCR_ENHANCED_BRIGHTNESS
            OcrEnhanceMode.NONE -> 0
        }
        val contrast = when (mode) {
            OcrEnhanceMode.LIGHT -> ReceiptImagePreprocessorThresholds.OCR_LIGHT_CONTRAST
            OcrEnhanceMode.ENHANCED -> ReceiptImagePreprocessorThresholds.OCR_ENHANCED_CONTRAST
            OcrEnhanceMode.NONE -> 1f
        }
        val sharpen = mode == OcrEnhanceMode.ENHANCED
        return applyOcrAdjust(source, brightnessBoost = brightness, contrast = contrast, sharpen = sharpen)
    }

    internal fun applyOcrAdjust(
        source: Bitmap,
        brightnessBoost: Int,
        contrast: Float,
        sharpen: Boolean
    ): Bitmap {
        val adjusted = applyGlobalAdjust(source, brightnessBoost = brightnessBoost, contrast = contrast)
        if (!sharpen) return adjusted
        val sharpened = applyLightSharpen(adjusted)
        if (sharpened !== adjusted) adjusted.recycle()
        return sharpened
    }

    internal fun applyGlobalAdjust(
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
                val r = adjustChannel(Color.red(pixel), brightnessBoost, contrast)
                val g = adjustChannel(Color.green(pixel), brightnessBoost, contrast)
                val b = adjustChannel(Color.blue(pixel), brightnessBoost, contrast)
                out.setPixel(x, y, Color.rgb(r, g, b))
            }
        }
        return out
    }

    internal fun applyLocalShadowLift(source: Bitmap): Bitmap {
        val blockSize = ReceiptImagePreprocessorThresholds.LOCAL_BLOCK_SIZE
        val w = source.width
        val h = source.height
        val blocksX = (w + blockSize - 1) / blockSize
        val blocksY = (h + blockSize - 1) / blockSize
        val blockAvg = Array(blocksY) { FloatArray(blocksX) }
        var globalSum = 0f
        var globalCount = 0

        for (by in 0 until blocksY) {
            for (bx in 0 until blocksX) {
                val x0 = bx * blockSize
                val y0 = by * blockSize
                val x1 = min(w, x0 + blockSize)
                val y1 = min(h, y0 + blockSize)
                var sum = 0f
                var count = 0
                for (y in y0 until y1) {
                    for (x in x0 until x1) {
                        val pixel = source.getPixel(x, y)
                        sum += luminance(Color.red(pixel), Color.green(pixel), Color.blue(pixel))
                        count++
                    }
                }
                val avg = if (count > 0) sum / count else 0f
                blockAvg[by][bx] = avg
                globalSum += avg
                globalCount++
            }
        }
        val globalAvg = if (globalCount > 0) globalSum / globalCount else 0f

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val pixel = source.getPixel(x, y)
                val r = Color.red(pixel)
                val g = Color.green(pixel)
                val b = Color.blue(pixel)
                val bx = x / blockSize
                val by = y / blockSize
                val localAvg = blockAvg[by][bx]
                val lift = if (localAvg < globalAvg - ReceiptImagePreprocessorThresholds.LOCAL_DARK_DELTA) {
                    ((globalAvg - localAvg) * ReceiptImagePreprocessorThresholds.LOCAL_LIFT_FACTOR)
                        .roundToInt()
                        .coerceAtMost(ReceiptImagePreprocessorThresholds.LOCAL_LIFT_MAX)
                } else {
                    0
                }
                out.setPixel(
                    x,
                    y,
                    Color.rgb(
                        (r + lift).coerceIn(0, 255),
                        (g + lift).coerceIn(0, 255),
                        (b + lift).coerceIn(0, 255)
                    )
                )
            }
        }
        return out
    }

    private fun applyLightSharpen(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        if (w < 3 || h < 3) return source.copy(source.config ?: Bitmap.Config.ARGB_8888, false)

        val amount = ReceiptImagePreprocessorThresholds.OCR_SHARPEN_AMOUNT
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val center = source.getPixel(x, y)
                val neighbors = listOf(
                    source.getPixel(x - 1, y),
                    source.getPixel(x + 1, y),
                    source.getPixel(x, y - 1),
                    source.getPixel(x, y + 1)
                )
                out.setPixel(x, y, sharpenPixel(center, neighbors, amount))
            }
        }
        for (x in 0 until w) {
            out.setPixel(x, 0, source.getPixel(x, 0))
            out.setPixel(x, h - 1, source.getPixel(x, h - 1))
        }
        for (y in 0 until h) {
            out.setPixel(0, y, source.getPixel(0, y))
            out.setPixel(w - 1, y, source.getPixel(w - 1, y))
        }
        return out
    }

    private fun sharpenPixel(center: Int, neighbors: List<Int>, amount: Float): Int {
        fun avgChannel(channel: (Int) -> Int): Int {
            val c = channel(center).toFloat()
            val n = neighbors.sumOf { channel(it) } / neighbors.size.toFloat()
            return (c + amount * (c - n)).roundToInt().coerceIn(0, 255)
        }
        return Color.rgb(
            avgChannel(Color::red),
            avgChannel(Color::green),
            avgChannel(Color::blue)
        )
    }

    private fun adjustChannel(value: Int, brightnessBoost: Int, contrast: Float): Int {
        val centered = (value - 128f) * contrast + 128f + brightnessBoost
        return centered.roundToInt().coerceIn(0, 255)
    }
}
