package com.mttakao.resimemo.ui.screens.receipt

import android.content.Context
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import com.mttakao.resimemo.util.ReceiptCameraImageSaver
import java.io.File
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean

object ReceiptCameraCapture {

    fun captureToReceiptPath(
        context: Context,
        imageCapture: ImageCapture,
        executor: Executor,
        onResult: (Result<String>) -> Unit
    ) {
        captureToReceiptPath(
            context = context,
            imageCapture = imageCapture,
            executor = executor,
            captureInProgress = AtomicBoolean(false),
            onResult = onResult
        )
    }

    internal fun captureToReceiptPath(
        context: Context,
        imageCapture: ImageCapture,
        executor: Executor,
        captureInProgress: AtomicBoolean,
        onResult: (Result<String>) -> Unit
    ) {
        if (!captureInProgress.compareAndSet(false, true)) {
            onResult(Result.failure(IllegalStateException("capture already in progress")))
            return
        }

        val tempFile = File(context.cacheDir, "capture_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()
        imageCapture.takePicture(
            outputOptions,
            executor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    val result = ReceiptCameraImageSaver.saveFromCaptureFile(
                        context = context,
                        captureFile = tempFile,
                        prefix = "camera_"
                    )
                    captureInProgress.set(false)
                    onResult(result)
                }

                override fun onError(exception: ImageCaptureException) {
                    tempFile.delete()
                    captureInProgress.set(false)
                    onResult(Result.failure(exception))
                }
            }
        )
    }
}
