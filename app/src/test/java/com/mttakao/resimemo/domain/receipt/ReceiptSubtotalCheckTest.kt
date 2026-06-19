package com.mttakao.resimemo.domain.receipt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptSubtotalCheckTest {

    private fun cocokaraItems() = listOf(
        ReceiptSubtotalLineItem(name = "キュキュットつめかえ用", amount = 327),
        ReceiptSubtotalLineItem(name = "ハイドロシェービング", amount = 667),
        ReceiptSubtotalLineItem(name = "mk ボディ用", amount = 393),
        ReceiptSubtotalLineItem(name = "メリットシャンプー詰替", amount = 744),
        ReceiptSubtotalLineItem(name = "ピアニィ まゆ用", amount = 261),
        ReceiptSubtotalLineItem(name = "部門割引", amount = -207)
    )

    @Test
    fun missingSubtotal_reconcilesWithTaxAndTotal() {
        val result = ReceiptSubtotalChecker.evaluate(
            lineItems = listOf(
                ReceiptSubtotalLineItem(name = "商品A", amount = 138),
                ReceiptSubtotalLineItem(name = "商品B", amount = 2097)
            ),
            ocrSubtotal = null,
            receiptTotal = 2413,
            taxAmount = 178
        )

        assertTrue(result.isTotalReconciled)
        assertTrue(result.isOkDisplay)
        assertEquals(
            ReceiptSubtotalChecker.TOTAL_RECONCILED_WITH_TAX_MESSAGE,
            result.message
        )
    }

    @Test
    fun missingSubtotal_reconcilesWithTotalOnly() {
        val result = ReceiptSubtotalChecker.evaluate(
            lineItems = listOf(
                ReceiptSubtotalLineItem(name = "商品A", amount = 1580)
            ),
            ocrSubtotal = null,
            receiptTotal = 1580,
            taxAmount = 117
        )

        assertTrue(result.isTotalReconciled)
        assertTrue(result.isOkDisplay)
        assertEquals(
            ReceiptSubtotalChecker.TOTAL_RECONCILED_WITHOUT_SUBTOTAL_MESSAGE,
            result.message
        )
    }

    @Test
    fun cocokara_departmentDiscount_reconcilesSubtotalDifference() {
        val result = ReceiptSubtotalChecker.evaluate(
            lineItems = cocokaraItems(),
            ocrSubtotal = 2392,
            receiptTotal = 2185
        )

        assertEquals(2185, result.itemsTotal)
        assertEquals(-207, result.difference)
        assertFalse(result.isMatched)
        assertTrue(result.isAdjustmentReconciled)
        assertTrue(result.isOkDisplay)
        assertEquals(
            ReceiptSubtotalChecker.ADJUSTMENT_RECONCILED_MESSAGE,
            result.message
        )
    }

    @Test
    fun exactSubtotalMatch_stillMatched() {
        val items = listOf(
            ReceiptSubtotalLineItem(name = "商品A", amount = 1000),
            ReceiptSubtotalLineItem(name = "値引", amount = -100)
        )
        val result = ReceiptSubtotalChecker.evaluate(
            lineItems = items,
            ocrSubtotal = 900,
            receiptTotal = 900
        )

        assertTrue(result.isMatched)
        assertFalse(result.isAdjustmentReconciled)
        assertEquals("小計一致", result.message)
    }

    @Test
    fun differenceWithoutMatchingAdjustment_stillWarns() {
        val items = listOf(
            ReceiptSubtotalLineItem(name = "商品A", amount = 615)
        )
        val result = ReceiptSubtotalChecker.evaluate(
            lineItems = items,
            ocrSubtotal = 1987,
            receiptTotal = 615
        )

        assertFalse(result.isOkDisplay)
        assertTrue(result.message.contains("小計に差があります"))
    }

    @Test
    fun isNegativeAdjustmentLine_matchesExpectedKeywords() {
        assertTrue(ReceiptSubtotalChecker.isNegativeAdjustmentLine("部門割引"))
        assertTrue(ReceiptSubtotalChecker.isNegativeAdjustmentLine("値引 キュキュット"))
        assertTrue(ReceiptSubtotalChecker.isNegativeAdjustmentLine("チケット値引"))
        assertFalse(ReceiptSubtotalChecker.isNegativeAdjustmentLine("キュキュットつめかえ用"))
    }
}
