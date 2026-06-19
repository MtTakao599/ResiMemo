package com.mttakao.resimemo.ui.screens.receipt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptCameraUiLabelsTest {

    @Test
    fun guideLabels_areNonBlank() {
        listOf(
            ReceiptCameraUiLabels.GUIDE_MAIN,
            ReceiptCameraUiLabels.GUIDE_SHADOW,
            ReceiptCameraUiLabels.GUIDE_FOCUS,
            ReceiptCameraUiLabels.CAPTURE_BUTTON,
            ReceiptCameraUiLabels.PERMISSION_REQUIRED
        ).forEach { label ->
            assertTrue(label.isNotBlank())
        }
    }

    @Test
    fun captureButtonLabels_differWhileCapturing() {
        assertEquals("撮影する", ReceiptCameraUiLabels.CAPTURE_BUTTON)
        assertEquals("撮影中…", ReceiptCameraUiLabels.CAPTURING)
        assertTrue(ReceiptCameraUiLabels.CAPTURE_BUTTON != ReceiptCameraUiLabels.CAPTURING)
    }
}
