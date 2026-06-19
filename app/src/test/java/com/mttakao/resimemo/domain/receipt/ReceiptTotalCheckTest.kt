package com.mttakao.resimemo.domain.receipt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptTotalCheckTest {

    @Test
    fun summit_internalTaxOk_withTaxIncludedTrue() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 1580,
            itemCount = 3,
            taxAmount = 117,
            totalAmount = 1580,
            taxIncluded = true
        )
        assertEquals(ReceiptTotalCheckPattern.INTERNAL_TAX_OK, result.pattern)
        assertTrue(result.isOk)
        assertEquals("明細合計 = 合計 と一致しています", result.message)
        assertNull(result.difference)
    }

    @Test
    fun sevenEleven_externalTaxOk() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 2235,
            itemCount = 8,
            taxAmount = 178,
            totalAmount = 2413,
            taxIncluded = false
        )
        assertEquals(ReceiptTotalCheckPattern.EXTERNAL_TAX_OK, result.pattern)
        assertTrue(result.isOk)
        assertEquals("明細合計 + 税額 = 合計 と一致しています", result.message)
        assertNull(result.difference)
    }

    @Test
    fun sevenEleven_wrongTaxIncludedTrue_showsMismatchWith178Difference() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 2235,
            itemCount = 8,
            taxAmount = 178,
            totalAmount = 2413,
            taxIncluded = true
        )
        assertEquals(ReceiptTotalCheckPattern.MISMATCH, result.pattern)
        assertFalse(result.isOk)
        assertEquals(178, result.difference)
    }

    @Test
    fun externalTax_mismatchDifferenceUsesItemSumPlusTax() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 2235,
            itemCount = 8,
            taxAmount = 178,
            totalAmount = 2500,
            taxIncluded = false
        )
        assertEquals(ReceiptTotalCheckPattern.MISMATCH, result.pattern)
        assertEquals(87, result.difference)
    }

    @Test
    fun taxIncluded_null_itemSumEqualsTotal_ok() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 1580,
            itemCount = 3,
            taxAmount = 117,
            totalAmount = 1580,
            taxIncluded = null
        )
        assertEquals(ReceiptTotalCheckPattern.INTERNAL_TAX_OK, result.pattern)
        assertTrue(result.isOk)
    }

    @Test
    fun taxIncluded_null_itemSumPlusTaxEqualsTotal_ok() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 2235,
            itemCount = 8,
            taxAmount = 178,
            totalAmount = 2413,
            taxIncluded = null
        )
        assertEquals(ReceiptTotalCheckPattern.EXTERNAL_TAX_OK, result.pattern)
        assertTrue(result.isOk)
    }

    @Test
    fun taxIncluded_null_neitherMatches_warns() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 1000,
            itemCount = 2,
            taxAmount = 100,
            totalAmount = 2000,
            taxIncluded = null
        )
        assertEquals(ReceiptTotalCheckPattern.MISMATCH, result.pattern)
        assertFalse(result.isOk)
        assertEquals(900, result.difference)
    }

    @Test
    fun cocokara_internalTaxOk() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 2185,
            itemCount = 6,
            taxAmount = 198,
            totalAmount = 2185,
            taxIncluded = true
        )
        assertEquals(ReceiptTotalCheckPattern.INTERNAL_TAX_OK, result.pattern)
        assertTrue(result.isOk)
    }

    @Test
    fun daiso_externalTaxOk() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 400,
            itemCount = 4,
            taxAmount = 40,
            totalAmount = 440
        )
        assertEquals(ReceiptTotalCheckPattern.EXTERNAL_TAX_OK, result.pattern)
        assertTrue(result.isOk)
        assertEquals("明細合計 + 税額 = 合計 と一致しています", result.message)
        assertNull(result.difference)
    }

    @Test
    fun keio_externalTaxOk() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 199,
            itemCount = 1,
            taxAmount = 15,
            totalAmount = 214
        )
        assertEquals(ReceiptTotalCheckPattern.EXTERNAL_TAX_OK, result.pattern)
        assertTrue(result.isOk)
    }

    @Test
    fun summit_externalTaxOk() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 1463,
            itemCount = 3,
            taxAmount = 117,
            totalAmount = 1580
        )
        assertEquals(ReceiptTotalCheckPattern.EXTERNAL_TAX_OK, result.pattern)
        assertTrue(result.isOk)
    }

    @Test
    fun restaurant_internalTaxOk() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 8514,
            itemCount = 5,
            taxAmount = 774,
            totalAmount = 8514
        )
        assertEquals(ReceiptTotalCheckPattern.INTERNAL_TAX_OK, result.pattern)
        assertTrue(result.isOk)
        assertEquals("内税", result.taxLabel)
        assertEquals("明細合計 = 合計 と一致しています", result.message)
    }

    @Test
    fun mismatch_showsDifference100() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 300,
            itemCount = 3,
            taxAmount = 40,
            totalAmount = 440
        )
        assertEquals(ReceiptTotalCheckPattern.MISMATCH, result.pattern)
        assertFalse(result.isOk)
        assertEquals(100, result.difference)
    }

    @Test
    fun taxIncluded_true_mismatch_usesItemSumMinusTotalOnly() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 2599,
            itemCount = 7,
            taxAmount = 409,
            totalAmount = 2392,
            taxIncluded = true
        )
        assertEquals(ReceiptTotalCheckPattern.MISMATCH, result.pattern)
        assertEquals(-207, result.difference)
    }

    @Test
    fun taxIncluded_true_okWhenItemSumEqualsTotal() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 4500,
            itemCount = 1,
            taxAmount = 409,
            totalAmount = 4500,
            taxIncluded = true
        )
        assertEquals(ReceiptTotalCheckPattern.INTERNAL_TAX_OK, result.pattern)
        assertTrue(result.isOk)
    }

    @Test
    fun taxIncluded_true_doesNotTreatItemSumPlusTaxAsOk() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 400,
            itemCount = 4,
            taxAmount = 40,
            totalAmount = 440,
            taxIncluded = true
        )
        assertEquals(ReceiptTotalCheckPattern.MISMATCH, result.pattern)
        assertFalse(result.isOk)
    }

    @Test
    fun noItems_warning() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 0,
            itemCount = 0,
            taxAmount = 40,
            totalAmount = 440
        )
        assertEquals(ReceiptTotalCheckPattern.NO_ITEMS, result.pattern)
        assertFalse(result.isOk)
        assertEquals(
            "明細を検出できませんでした。次の画面で手入力できます。",
            result.message
        )
    }

    @Test
    fun missingAmounts_notOkEvenWhenMathMatches() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 400,
            itemCount = 4,
            taxAmount = 40,
            totalAmount = 440,
            missingItemAmountCount = 1
        )
        assertEquals(ReceiptTotalCheckPattern.EXTERNAL_TAX_OK, result.pattern)
        assertFalse(result.isOk)
        assertTrue(result.hasMissingItemAmounts)
    }

    @Test
    fun evaluate_zeroTotalInternalTax_ok() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 0,
            itemCount = 2,
            taxAmount = 0,
            totalAmount = 0,
            taxIncluded = true
        )
        assertEquals(ReceiptTotalCheckPattern.INTERNAL_TAX_OK, result.pattern)
        assertTrue(result.isOk)
        assertEquals("明細合計 = 合計 と一致しています", result.message)
    }
}
