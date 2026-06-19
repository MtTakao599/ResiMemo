package com.mttakao.resimemo.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ReceiptCameraImageSaverTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun saveFromCaptureFile_appliesExifRotation() {
        val temp = File(context.cacheDir, "capture_rotated.jpg")
        val source = Bitmap.createBitmap(800, 400, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.RED)
        ReceiptImageLoader.writeTestJpegWithOrientation(
            file = temp,
            bitmap = source,
            orientation = ExifInterface.ORIENTATION_ROTATE_90
        )
        source.recycle()

        val result = ReceiptCameraImageSaver.saveFromCaptureFile(context, temp, prefix = "camera_")

        assertTrue(result.isSuccess)
        assertFalse(temp.exists())
        val saved = BitmapFactory.decodeFile(result.getOrThrow())
        assertNotNull(saved)
        assertTrue(saved!!.height > saved.width)
        saved.recycle()
    }

    @Test
    fun saveFromCaptureFile_deletesTempFileWhenInvalid() {
        val temp = File(context.cacheDir, "capture_empty.jpg")
        assertTrue(temp.createNewFile())

        val result = ReceiptCameraImageSaver.saveFromCaptureFile(context, temp, prefix = "camera_")

        assertTrue(result.isFailure)
        assertFalse(temp.exists())
    }

    @Test
    fun saveFromCaptureFile_savesUnderReceiptImagesLikeGallery() {
        val temp = File(context.cacheDir, "capture_normal.jpg")
        val source = Bitmap.createBitmap(600, 900, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.WHITE)
        ReceiptImageLoader.writeTestJpegWithOrientation(
            file = temp,
            bitmap = source,
            orientation = ExifInterface.ORIENTATION_NORMAL
        )
        source.recycle()

        val result = ReceiptCameraImageSaver.saveFromCaptureFile(context, temp, prefix = "camera_")

        assertTrue(result.isSuccess)
        val path = result.getOrThrow()
        assertTrue(path.contains("receipt_images"))
        assertTrue(path.contains("camera_"))
        val decoded = BitmapFactory.decodeFile(path)
        assertNotNull(decoded)
        assertEquals(600, decoded!!.width)
        assertEquals(900, decoded.height)
        decoded.recycle()
    }
}
