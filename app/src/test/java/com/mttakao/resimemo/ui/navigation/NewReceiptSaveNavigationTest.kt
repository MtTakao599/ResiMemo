package com.mttakao.resimemo.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewReceiptSaveNavigationTest {

    @Test
    fun continueCapture_navigatesToCameraAndPopsAboveHome() {
        val request = newReceiptSaveNavRequest(NewReceiptSaveAction.CONTINUE_CAPTURE)
        assertEquals(Routes.RECEIPT_CAPTURE, request.route)
        assertEquals(Routes.HOME, request.popUpToRoute)
        assertFalse(request.popUpToInclusive)
    }

    @Test
    fun continueGallery_navigatesToGalleryRoute() {
        val request = newReceiptSaveNavRequest(NewReceiptSaveAction.CONTINUE_GALLERY)
        assertEquals(Routes.RECEIPT_CAPTURE_GALLERY, request.route)
        assertEquals(Routes.HOME, request.popUpToRoute)
        assertFalse(request.popUpToInclusive)
    }

    @Test
    fun goHome_navigatesToHomeInclusive() {
        val request = newReceiptSaveNavRequest(NewReceiptSaveAction.GO_HOME)
        assertEquals(Routes.HOME, request.route)
        assertEquals(Routes.HOME, request.popUpToRoute)
        assertTrue(request.popUpToInclusive)
    }

    @Test
    fun navigateAfterNewReceiptSave_clearsOcrHolder() {
        val holder = OcrResultHolder()
        holder.captureResult = com.mttakao.resimemo.ui.screens.receipt.ReceiptCaptureResult(
            originalImagePath = "/tmp/original.jpg",
            ocrImagePath = "/tmp/ocr.jpg",
            guideImagePath = "/tmp/guide.jpg",
            whiteCropImagePath = null,
            wasCropped = false,
            ocrImageWidth = 100,
            ocrImageHeight = 100
        )
        holder.clear()
        assertNull(holder.captureResult)
        assertNull(holder.data)
        assertNull(holder.localOcrData)
    }
}
