package com.mttakao.resimemo.util

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class OcrImagePreprocessorTest {

    @Test
    fun buildVariants_alwaysIncludesOriginal() {
        val bitmap = createFilledBitmap(800, 1200, Color.WHITE)
        val variants = OcrImagePreprocessor.buildVariants(bitmap, includeOptionalCrop = false)

        assertTrue(variants.any { it.variantName == OcrImagePreprocessor.VARIANT_ORIGINAL })
        variants.forEach { variant ->
            if (variant.bitmap !== bitmap) {
                variant.bitmap.recycle()
            }
        }
        bitmap.recycle()
    }

    @Test
    fun buildVariants_includesContrastAndGrayscale() {
        val bitmap = createFilledBitmap(800, 1200, Color.rgb(120, 125, 118))
        val variants = OcrImagePreprocessor.buildVariants(bitmap, includeOptionalCrop = false)
        val names = variants.map { it.variantName }.toSet()

        assertTrue(names.contains(OcrImagePreprocessor.VARIANT_ORIGINAL))
        assertTrue(names.contains(OcrImagePreprocessor.VARIANT_CONTRAST))
        assertTrue(names.contains(OcrImagePreprocessor.VARIANT_GRAYSCALE_CONTRAST))
        variants.forEach { variant ->
            if (variant.bitmap !== bitmap) {
                variant.bitmap.recycle()
            }
        }
        bitmap.recycle()
    }

    @Test
    fun buildVariants_resizedOnlyWhenSmall() {
        val small = createFilledBitmap(600, 900, Color.WHITE)
        val large = createFilledBitmap(1600, 2400, Color.WHITE)

        val smallNames = OcrImagePreprocessor.buildVariants(small, includeOptionalCrop = false)
            .map { it.variantName }
        val largeNames = OcrImagePreprocessor.buildVariants(large, includeOptionalCrop = false)
            .map { it.variantName }

        assertTrue(smallNames.contains(OcrImagePreprocessor.VARIANT_RESIZED))
        assertTrue(!largeNames.contains(OcrImagePreprocessor.VARIANT_RESIZED))

        OcrImagePreprocessor.buildVariants(small, includeOptionalCrop = false)
            .forEach { if (it.bitmap !== small) it.bitmap.recycle() }
        OcrImagePreprocessor.buildVariants(large, includeOptionalCrop = false)
            .forEach { if (it.bitmap !== large) it.bitmap.recycle() }
        small.recycle()
        large.recycle()
    }

    @Test
    fun buildVariant_croppedReceipt_optionalFallbackToNull() {
        val bitmap = createFilledBitmap(400, 400, Color.BLACK)
        val cropped = OcrImagePreprocessor.buildVariant(bitmap, OcrImagePreprocessor.VARIANT_CROPPED_RECEIPT)
        assertNull(cropped)
        bitmap.recycle()
    }

    @Test
    fun buildVariant_croppedReceipt_detectsWhiteRegion() {
        val bitmap = createFilledBitmap(400, 800, Color.BLACK)
        fillRect(bitmap, 120, 80, 279, 700, Color.WHITE)

        val cropped = OcrImagePreprocessor.buildVariant(bitmap, OcrImagePreprocessor.VARIANT_CROPPED_RECEIPT)

        assertNotNull(cropped)
        assertEquals(OcrImagePreprocessor.VARIANT_CROPPED_RECEIPT, cropped!!.variantName)
        cropped.bitmap.recycle()
        bitmap.recycle()
    }

    @Test
    fun buildVariants_doesNotCrashOnEmptyBitmap() {
        val bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        val variants = OcrImagePreprocessor.buildVariants(bitmap, includeOptionalCrop = true)
        assertTrue(variants.isNotEmpty())
        variants.forEach { variant ->
            if (variant.bitmap !== bitmap) {
                variant.bitmap.recycle()
            }
        }
        bitmap.recycle()
    }

    @Test
    fun resizeIfSmall_scalesUpSmallImage() {
        val bitmap = createFilledBitmap(600, 900, Color.WHITE)
        val resized = OcrImagePreprocessor.resizeIfSmall(bitmap)

        assertNotNull(resized)
        assertTrue(minOf(resized!!.width, resized.height) >= OcrImagePreprocessorThresholds.RESIZED_MIN_DIMENSION)

        resized.recycle()
        bitmap.recycle()
    }

    private fun createFilledBitmap(width: Int, height: Int, color: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        return bitmap
    }

    private fun fillRect(
        bitmap: Bitmap,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        color: Int
    ) {
        for (y in top..bottom) {
            for (x in left..right) {
                bitmap.setPixel(x, y, color)
            }
        }
    }
}
