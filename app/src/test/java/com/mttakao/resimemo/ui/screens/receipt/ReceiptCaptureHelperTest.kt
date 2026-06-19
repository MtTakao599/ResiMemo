package com.mttakao.resimemo.ui.screens.receipt

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.mttakao.resimemo.util.ReceiptImageLoader
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ReceiptCaptureHelperTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun prepareCaptureResult_buildsOcrReadyCaptureResultFromSavedImage() = runBlocking {
        val file = File(context.cacheDir, "capture_helper.jpg")
        val bitmap = Bitmap.createBitmap(900, 1200, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        ReceiptImageLoader.writeTestJpegWithOrientation(
            file = file,
            bitmap = bitmap,
            orientation = androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL
        )
        bitmap.recycle()

        val uri = Uri.fromFile(file)
        val shadowResolver = Shadows.shadowOf(context.contentResolver) as ShadowContentResolver
        shadowResolver.registerInputStream(uri, file.inputStream())

        val loaded = ReceiptImageLoader.loadFromUri(context, uri)
        assertTrue(loaded is com.mttakao.resimemo.util.ReceiptImageLoadResult.Success)
        val path = (loaded as com.mttakao.resimemo.util.ReceiptImageLoadResult.Success).path

        val captureResult = ReceiptCaptureHelper.prepareCaptureResult(context, path)

        assertNotNull(captureResult)
        assertNotNull(captureResult!!.ocrImagePath)
        assertTrue(captureResult.ocrCandidates.isNotEmpty())
    }
}
