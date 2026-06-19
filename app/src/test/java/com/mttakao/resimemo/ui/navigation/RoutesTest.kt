package com.mttakao.resimemo.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class RoutesTest {

    @Test
    fun receiptDetailRoute_containsReceiptId() {
        assertEquals("receipt_detail/42", Routes.receiptDetail(42))
    }

    @Test
    fun receiptEditExistingRoute_containsReceiptId() {
        assertEquals("receipt_edit/42", Routes.receiptEditExisting(42))
    }

    @Test
    fun incomeEditRoute_containsIncomeId() {
        assertEquals("income_edit/42", Routes.incomeEdit(42))
    }

    @Test
    fun calendarRoute_isDefined() {
        assertEquals("calendar", Routes.CALENDAR)
    }

    @Test
    fun receiptCaptureGalleryRoute_isDefined() {
        assertEquals("receipt_capture/gallery", Routes.RECEIPT_CAPTURE_GALLERY)
    }
}
