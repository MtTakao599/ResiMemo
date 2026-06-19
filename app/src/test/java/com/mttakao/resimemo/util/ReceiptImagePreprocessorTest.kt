package com.mttakao.resimemo.util

import android.graphics.Bitmap
import android.graphics.Color
import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.domain.ocr.OcrExtractionDebug
import com.mttakao.resimemo.domain.ocr.OcrResultQualityScorer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ReceiptImagePreprocessorTest {

    @Test
    fun darkWhiteBackground_becomesBrighter() {
        val bitmap = createFilledBitmap(200, 300, Color.rgb(120, 125, 118))
        val before = ReceiptImagePreprocessor.averageLuminance(bitmap)

        val result = ReceiptImagePreprocessor.prepareForDetection(bitmap)
        val after = ReceiptImagePreprocessor.averageLuminance(result.bitmap)

        assertTrue(result.shadowCorrectionApplied)
        assertTrue(after > before)
        bitmap.recycle()
        result.bitmap.recycle()
    }

    @Test
    fun shadowedVerticalReceipt_detectedAsPaperRegion() {
        val bitmap = createFilledBitmap(400, 800, Color.BLACK)
        fillRect(bitmap, 120, 60, 279, 280, Color.WHITE)
        fillRect(bitmap, 120, 320, 279, 740, Color.WHITE)
        fillRect(bitmap, 120, 281, 279, 319, Color.rgb(95, 98, 92))

        val result = ReceiptWhiteRegionCropper.detectAndCrop(bitmap)

        assertTrue(result.success)
        assertTrue(result.shadowCorrectionApplied)
        bitmap.recycle()
        result.croppedBitmap?.recycle()
    }

    @Test
    fun splitWhiteRegions_mergedIntoSingleCrop() {
        val bitmap = createFilledBitmap(400, 800, Color.BLACK)
        fillRect(bitmap, 130, 70, 269, 280, Color.WHITE)
        fillRect(bitmap, 130, 350, 269, 730, Color.WHITE)

        val result = ReceiptWhiteRegionCropper.detectAndCrop(bitmap)

        assertTrue(result.success)
        val rect = result.cropRect
        assertTrue(rect != null)
        assertTrue(rect!!.height > bitmap.height * 0.55f)
        bitmap.recycle()
        result.croppedBitmap?.recycle()
    }

    @Test
    fun crop_keepsGenerousBottomPadding() {
        val bitmap = createFilledBitmap(400, 800, Color.BLACK)
        fillRect(bitmap, 120, 80, 279, 700, Color.WHITE)

        val result = ReceiptWhiteRegionCropper.detectAndCrop(bitmap)

        assertTrue(result.success)
        val rect = result.cropRect!!
        assertTrue(rect.bottom >= 720)
        assertTrue(rect.height > rect.width * 1.5f)
        bitmap.recycle()
        result.croppedBitmap?.recycle()
    }

    @Test
    fun narrowCropResult_triggersGuideFallbackHeuristic() {
        val narrow = OcrExtractedData(
            rawText = "サミット\n商品A\n商品B",
            storeName = "サミット",
            purchasedAt = null,
            totalAmount = null,
            lineItems = emptyList(),
            debug = OcrExtractionDebug(productNameCandidates = listOf("商品A", "商品B"))
        )
        val wide = OcrExtractedData(
            rawText = "サミット\n2024/01/02\n合計 1234\n商品A 100\n商品B 200",
            storeName = "サミット",
            purchasedAt = 1L,
            totalAmount = 1234,
            lineItems = emptyList(),
            debug = OcrExtractionDebug(
                productNameCandidates = listOf("商品A", "商品B", "商品C", "商品D")
            )
        )

        assertTrue(OcrResultQualityScorer.suggestsNarrowCrop(narrow))
        assertFalse(OcrResultQualityScorer.suggestsNarrowCrop(wide))
        assertTrue(OcrResultQualityScorer.score(wide) > OcrResultQualityScorer.score(narrow))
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
