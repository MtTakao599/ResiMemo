package com.mttakao.resimemo.ui.screens.receipt

import com.mttakao.resimemo.domain.receipt.ReceiptSubtotalChecker
import com.mttakao.resimemo.domain.receipt.ReceiptTotalCheckPattern
import com.mttakao.resimemo.domain.receipt.ReceiptTotalChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptEditViewModelTest {

    @Test
    fun applyChecks_sevenEleven_wrongTaxIncludedHint_totalCheckOk() {
        val items = listOf(
            EditableLineItem(name = "ON1CHA ムギチャ 600ml", amountText = "138", quantityText = "1", categoryId = null),
            EditableLineItem(name = "明太子入り玉子焼き", amountText = "258", quantityText = "1", categoryId = null),
            EditableLineItem(name = "味付き煮玉子", amountText = "328", quantityText = "1", categoryId = null),
            EditableLineItem(name = "トマトイタリアンサラダ", amountText = "338", quantityText = "1", categoryId = null),
            EditableLineItem(name = "熟成だれの牛カルビ弁当", amountText = "598", quantityText = "1", categoryId = null),
            EditableLineItem(name = "手巻辛子明太子", amountText = "215", quantityText = "1", categoryId = null),
            EditableLineItem(name = "手巻おにぎり昆布", amountText = "182", quantityText = "1", categoryId = null),
            EditableLineItem(name = "寿司おむすび梅たくあん", amountText = "178", quantityText = "1", categoryId = null)
        )
        val state = ReceiptEditUiState(
            taxIncludedHint = true,
            totalAmountText = "2413",
            taxAmountText = "178",
            lineItems = items
        )

        val checked = ReceiptEditViewModel.applyChecks(state)

        assertEquals(false, checked.resolvedTaxIncluded)
        assertTrue(checked.subtotalCheck.isOkDisplay)
        assertTrue(checked.totalCheck.isOk)
        assertEquals(ReceiptTotalCheckPattern.EXTERNAL_TAX_OK, checked.totalCheck.pattern)
        assertEquals("明細合計 + 税額 = 合計 と一致しています", checked.totalCheck.message)
        assertNull(checked.totalCheck.difference)
        assertFalse(
            checked.totalCheck.message.contains("明細合計が合計と一致していません")
        )
    }

    @Test
    fun applyChecks_subtotalAndTotalUseSameResolvedTaxIncluded() {
        val items = listOf(
            EditableLineItem(name = "商品", amountText = "2235", quantityText = "1", categoryId = null)
        )
        val state = ReceiptEditUiState(
            taxIncludedHint = true,
            totalAmountText = "2413",
            taxAmountText = "178",
            lineItems = items
        )
        val checked = ReceiptEditViewModel.applyChecks(state)
        val amounts = ReceiptEditViewModel.resolveCheckAmounts(state)
        val expected = ReceiptEditViewModel.resolveTaxIncluded(state.taxIncludedHint, amounts)

        assertEquals(false, expected)
        assertEquals(expected, checked.resolvedTaxIncluded)
        assertTrue(checked.totalCheck.isOk)
    }

    @Test
    fun computeSubtotalCheck_sevenEleven_reconcilesWithoutSubtotal() {
        val items = listOf(
            EditableLineItem(name = "ON1CHA ムギチャ 600ml", amountText = "138", quantityText = "1", categoryId = null),
            EditableLineItem(name = "明太子入り玉子焼き", amountText = "258", quantityText = "1", categoryId = null),
            EditableLineItem(name = "味付き煮玉子", amountText = "328", quantityText = "1", categoryId = null),
            EditableLineItem(name = "トマトイタリアンサラダ", amountText = "338", quantityText = "1", categoryId = null),
            EditableLineItem(name = "熟成だれの牛カルビ弁当", amountText = "598", quantityText = "1", categoryId = null),
            EditableLineItem(name = "手巻辛子明太子", amountText = "215", quantityText = "1", categoryId = null),
            EditableLineItem(name = "手巻おにぎり昆布", amountText = "182", quantityText = "1", categoryId = null),
            EditableLineItem(name = "寿司おむすび梅たくあん", amountText = "178", quantityText = "1", categoryId = null)
        )

        val subtotalCheck = ReceiptEditViewModel.computeSubtotalCheck(
            lineItems = items,
            ocrSubtotal = null,
            receiptTotal = 2413,
            taxAmount = 178
        )
        val totalCheck = ReceiptTotalChecker.evaluate(
            itemSum = 2235,
            itemCount = 8,
            taxAmount = 178,
            totalAmount = 2413,
            taxIncluded = false
        )

        assertTrue(subtotalCheck.isOkDisplay)
        assertEquals(
            ReceiptSubtotalChecker.TOTAL_RECONCILED_WITH_TAX_MESSAGE,
            subtotalCheck.statusMessage
        )
        assertTrue(totalCheck.isOk)
        assertNull(totalCheck.difference)
        assertEquals("明細合計 + 税額 = 合計 と一致しています", totalCheck.message)
    }

    @Test
    fun computeSubtotalCheck_matchesWhenItemsEqualOcrSubtotal() {
        val items = listOf(
            EditableLineItem(name = "A", amountText = "615", quantityText = "1", categoryId = null),
            EditableLineItem(name = "B", amountText = "566", quantityText = "1", categoryId = null),
            EditableLineItem(name = "C", amountText = "806", quantityText = "1", categoryId = null)
        )

        val result = ReceiptEditViewModel.computeSubtotalCheck(items, ocrSubtotal = 1987)

        assertEquals(1987, result.itemsTotal)
        assertEquals(1987, result.ocrSubtotal)
        assertEquals(0, result.difference)
        assertTrue(result.isMatched)
    }

    @Test
    fun computeSubtotalCheck_warnsWhenDifferenceExists() {
        val items = listOf(
            EditableLineItem(name = "A", amountText = "615", quantityText = "1", categoryId = null)
        )

        val result = ReceiptEditViewModel.computeSubtotalCheck(items, ocrSubtotal = 1987)

        assertEquals(615, result.itemsTotal)
        assertEquals(-1372, result.difference)
        assertFalse(result.isMatched)
    }

    @Test
    fun computeSubtotalCheck_notMatchedWhenAmountMissing() {
        val items = listOf(
            EditableLineItem(name = "A", amountText = "", quantityText = "1", categoryId = null),
            EditableLineItem(name = "B", amountText = "1987", quantityText = "1", categoryId = null)
        )

        val result = ReceiptEditViewModel.computeSubtotalCheck(items, ocrSubtotal = 1987)

        assertTrue(result.hasMissingItemAmounts)
        assertFalse(result.isMatched)
    }

    @Test
    fun computeSubtotalCheck_sumsNegativeDiscountLines() {
        val items = listOf(
            EditableLineItem(name = "キュキュットつめかえ用", amountText = "367", quantityText = "1", categoryId = null),
            EditableLineItem(name = "値引 キュキュットつめかえ用", amountText = "-40", quantityText = "1", categoryId = null),
            EditableLineItem(name = "ハイドロシェービング", amountText = "767", quantityText = "1", categoryId = null),
            EditableLineItem(name = "値引 ハイドロシェービング", amountText = "-100", quantityText = "1", categoryId = null),
            EditableLineItem(name = "mk ボディ用", amountText = "393", quantityText = "1", categoryId = null),
            EditableLineItem(name = "メリットシャンプー詰替", amountText = "864", quantityText = "1", categoryId = null),
            EditableLineItem(name = "値引 メリットシャンプー詰替", amountText = "-120", quantityText = "1", categoryId = null),
            EditableLineItem(name = "ピアニィ まゆ用", amountText = "261", quantityText = "1", categoryId = null)
        )

        val result = ReceiptEditViewModel.computeSubtotalCheck(items, ocrSubtotal = 2392)

        assertEquals(2392, result.itemsTotal)
        assertEquals(0, result.difference)
        assertTrue(result.isMatched)
    }

    @Test
    fun computeSubtotalCheck_cocokaraDepartmentDiscount_reconcilesWithTotal() {
        val items = listOf(
            EditableLineItem(name = "キュキュットつめかえ用", amountText = "327", quantityText = "1", categoryId = null),
            EditableLineItem(name = "ハイドロシェービング", amountText = "667", quantityText = "1", categoryId = null),
            EditableLineItem(name = "mk ボディ用", amountText = "393", quantityText = "1", categoryId = null),
            EditableLineItem(name = "メリットシャンプー詰替", amountText = "744", quantityText = "1", categoryId = null),
            EditableLineItem(name = "ピアニィ まゆ用", amountText = "261", quantityText = "1", categoryId = null),
            EditableLineItem(name = "部門割引", amountText = "-207", quantityText = "1", categoryId = null)
        )

        val subtotalCheck = ReceiptEditViewModel.computeSubtotalCheck(
            lineItems = items,
            ocrSubtotal = 2392,
            receiptTotal = 2185
        )

        assertEquals(2185, subtotalCheck.itemsTotal)
        assertEquals(-207, subtotalCheck.difference)
        assertFalse(subtotalCheck.isMatched)
        assertTrue(subtotalCheck.isAdjustmentReconciled)
        assertTrue(subtotalCheck.isOkDisplay)
        assertEquals(
            ReceiptSubtotalChecker.ADJUSTMENT_RECONCILED_MESSAGE,
            subtotalCheck.statusMessage
        )

        val totalCheck = ReceiptTotalChecker.evaluate(
            itemSum = 2185,
            itemCount = 6,
            taxAmount = null,
            totalAmount = 2185,
            taxIncluded = true
        )
        assertTrue(totalCheck.isOk)
    }

    @Test
    fun computeSubtotalCheck_zeroTotalWithoutOcrSubtotal_isOkDisplay() {
        val items = listOf(
            EditableLineItem(name = "アイスミルクコーヒー", amountText = "620", quantityText = "1", categoryId = null),
            EditableLineItem(name = "9枚チケット値引", amountText = "-620", quantityText = "1", categoryId = null),
            EditableLineItem(name = "ローブ 玉子【4】", amountText = "0", quantityText = "1", categoryId = null)
        )

        val result = ReceiptEditViewModel.computeSubtotalCheck(
            lineItems = items,
            ocrSubtotal = null,
            receiptTotal = 0
        )

        assertEquals(0, result.itemsTotal)
        assertTrue(result.isTotalReconciled)
        assertTrue(result.isOkDisplay)
    }
}
