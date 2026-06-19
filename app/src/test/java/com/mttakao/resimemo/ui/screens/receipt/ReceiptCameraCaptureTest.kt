package com.mttakao.resimemo.ui.screens.receipt

import android.content.Context
import androidx.camera.core.ImageCapture
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ReceiptCameraCaptureTest {

    @Test
    fun captureToReceiptPath_rejectsConcurrentCapture() {
        val inProgress = AtomicBoolean(true)
        var result: Result<String>? = null

        ReceiptCameraCapture.captureToReceiptPath(
            context = ApplicationProvider.getApplicationContext(),
            imageCapture = ImageCapture.Builder().build(),
            executor = Executor { it.run() },
            captureInProgress = inProgress,
            onResult = { result = it }
        )

        assertTrue(result!!.isFailure)
        assertEquals("capture already in progress", result!!.exceptionOrNull()?.message)
    }
}
