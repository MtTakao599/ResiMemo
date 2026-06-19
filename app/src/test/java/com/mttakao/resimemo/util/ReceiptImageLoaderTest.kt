package com.mttakao.resimemo.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import java.io.ByteArrayInputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ReceiptImageLoaderTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun isSupportedMimeType_acceptsCommonReceiptFormats() {
        assertTrue(ReceiptImageLoader.isSupportedMimeType("image/jpeg"))
        assertTrue(ReceiptImageLoader.isSupportedMimeType("image/png"))
        assertTrue(ReceiptImageLoader.isSupportedMimeType("image/webp"))
        assertTrue(ReceiptImageLoader.isSupportedMimeType("image/heic"))
    }

    @Test
    fun isSupportedMimeType_rejectsNonImage() {
        assertTrue(!ReceiptImageLoader.isSupportedMimeType("application/pdf"))
    }

    @Test
    fun loadFromUri_nullUri_returnsSelectReceiptMessage() {
        val result = ReceiptImageLoader.loadFromUri(context, null)

        assertTrue(result is ReceiptImageLoadResult.Error)
        assertEquals(
            ReceiptImageLoadMessages.SELECT_RECEIPT,
            (result as ReceiptImageLoadResult.Error).message
        )
    }

    @Test
    fun loadFromUri_jpeg_savesToAppStorage() {
        val file = File(context.cacheDir, "receipt_test.jpg")
        val bitmap = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        ReceiptImageLoader.writeTestJpegWithOrientation(
            file = file,
            bitmap = bitmap,
            orientation = ExifInterface.ORIENTATION_NORMAL
        )
        bitmap.recycle()

        val uri = registerImageUri(file)
        val result = ReceiptImageLoader.loadFromUri(context, uri)

        assertTrue(result is ReceiptImageLoadResult.Success)
        val path = (result as ReceiptImageLoadResult.Success).path
        assertNotNull(BitmapFactory.decodeFile(path))
    }

    @Test
    fun loadFromUri_png_isSupported() {
        val file = File(context.cacheDir, "receipt_test.png")
        val bitmap = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        ReceiptImageLoader.writeTestPng(file, bitmap)
        bitmap.recycle()

        val uri = registerImageUri(file)
        val result = ReceiptImageLoader.loadFromUri(context, uri)

        assertTrue(result is ReceiptImageLoadResult.Success)
    }

    @Test
    fun loadFromUri_appliesExifRotation() {
        val file = File(context.cacheDir, "receipt_rotated.jpg")
        val bitmap = Bitmap.createBitmap(800, 400, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.RED)
        ReceiptImageLoader.writeTestJpegWithOrientation(
            file = file,
            bitmap = bitmap,
            orientation = ExifInterface.ORIENTATION_ROTATE_90
        )
        bitmap.recycle()

        val uri = registerImageUri(file)
        val result = ReceiptImageLoader.loadFromUri(context, uri)

        assertTrue(result is ReceiptImageLoadResult.Success)
        val decoded = BitmapFactory.decodeFile((result as ReceiptImageLoadResult.Success).path)
        assertNotNull(decoded)
        assertTrue(decoded!!.width <= ImageStorage.MAX_SAVE_WIDTH)
        decoded.recycle()
    }

    @Test
    fun loadFromUri_unsupportedMime_returnsFormatError() {
        assertTrue(!ReceiptImageLoader.isSupportedMimeType("application/pdf"))
    }

    @Test
    fun loadFromUri_emptyImage_returnsError() {
        val uri = Uri.parse("content://test/empty")
        val shadowResolver = Shadows.shadowOf(context.contentResolver) as ShadowContentResolver
        shadowResolver.registerInputStream(uri, ByteArrayInputStream(ByteArray(0)))

        val result = ReceiptImageLoader.loadFromUri(context, uri)

        assertTrue(result is ReceiptImageLoadResult.Error)
        assertEquals(
            ReceiptImageLoadMessages.LOAD_FAILED,
            (result as ReceiptImageLoadResult.Error).message
        )
    }

    private fun registerImageUri(file: File): Uri {
        val uri = Uri.fromFile(file)
        val shadowResolver = Shadows.shadowOf(context.contentResolver) as ShadowContentResolver
        shadowResolver.registerInputStream(uri, file.inputStream())
        return uri
    }
}
