package com.mttakao.resimemo.util

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ReceiptWhiteRegionCropperTest {

    @Test
    fun verticalWhiteOnBlack_succeeds() {
        val bitmap = createFilledBitmap(400, 800, Color.BLACK)
        fillRect(bitmap, left = 120, top = 80, right = 279, bottom = 719, color = Color.WHITE)

        val result = ReceiptWhiteRegionCropper.detectAndCrop(bitmap)

        assertTrue(result.success)
        assertNotNull(result.croppedBitmap)
        assertNotNull(result.cropRect)
        assertTrue(result.score > 0f)
        assertTrue(result.croppedBitmap!!.height > result.croppedBitmap!!.width)
        bitmap.recycle()
        result.croppedBitmap?.recycle()
    }

    @Test
    fun horizontalWhiteOnBlack_fails() {
        val bitmap = createFilledBitmap(800, 400, Color.BLACK)
        fillRect(bitmap, left = 80, top = 140, right = 719, bottom = 259, color = Color.WHITE)

        val result = ReceiptWhiteRegionCropper.detectAndCrop(bitmap)

        assertFalse(result.success)
        assertNotNull(result.failureReason)
        bitmap.recycle()
    }

    @Test
    fun tooSmallWhiteRegion_fails() {
        val bitmap = createFilledBitmap(400, 800, Color.BLACK)
        fillRect(bitmap, left = 180, top = 360, right = 219, bottom = 439, color = Color.WHITE)

        val result = ReceiptWhiteRegionCropper.detectAndCrop(bitmap)

        assertFalse(result.success)
        bitmap.recycle()
    }

    @Test
    fun fullyWhiteImage_fails() {
        val bitmap = createFilledBitmap(400, 800, Color.WHITE)

        val result = ReceiptWhiteRegionCropper.detectAndCrop(bitmap)

        assertFalse(result.success)
        assertEquals(400, result.sourceWidth)
        assertEquals(800, result.sourceHeight)
        bitmap.recycle()
    }

    @Test
    fun offCenterWhiteRegion_fails() {
        val bitmap = createFilledBitmap(400, 800, Color.BLACK)
        fillRect(bitmap, left = 20, top = 80, right = 99, bottom = 719, color = Color.WHITE)

        val result = ReceiptWhiteRegionCropper.detectAndCrop(bitmap)

        assertFalse(result.success)
        assertNotNull(result.failureReason)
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
