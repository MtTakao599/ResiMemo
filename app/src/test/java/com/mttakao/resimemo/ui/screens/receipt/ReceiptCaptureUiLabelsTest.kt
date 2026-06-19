package com.mttakao.resimemo.ui.screens.receipt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ReceiptCaptureUiLabelsTest {

    @Test
    fun homeShowsAiReceiptLabel() {
        assertEquals("AIでレシート登録", ReceiptCaptureUiLabels.HOME_AI_RECEIPT)
    }

    @Test
    fun homeShowsCaptureLabel() {
        assertEquals("レシートを撮影", ReceiptCaptureUiLabels.HOME_CAPTURE)
    }

    @Test
    fun homeAiReceiptLabel_doesNotMentionJson() {
        assertFalse(ReceiptCaptureUiLabels.HOME_AI_RECEIPT.contains("JSON", ignoreCase = true))
    }

    @Test
    fun homeShowsPhotoImportLabel() {
        assertEquals("写真から読み込む", ReceiptCaptureUiLabels.HOME_FROM_PHOTO)
    }

    @Test
    fun captureScreenShowsSelectImageLabel() {
        assertEquals("画像を選択", ReceiptCaptureUiLabels.SELECT_IMAGE)
        assertEquals("レシート画像を選択", ReceiptCaptureUiLabels.SELECT_RECEIPT_IMAGE)
    }

    @Test
    fun labelsDoNotUseUploadWording() {
        val labels = listOf(
            ReceiptCaptureUiLabels.HOME_FROM_PHOTO,
            ReceiptCaptureUiLabels.SELECT_IMAGE,
            ReceiptCaptureUiLabels.SELECT_RECEIPT_IMAGE,
            ReceiptCaptureUiLabels.CAPTURE_RECEIPT
        )
        labels.forEach { label ->
            assertNotEquals("アップロード", label)
        }
    }
}
