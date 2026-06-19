package com.mttakao.resimemo.domain.receipt

import com.mttakao.resimemo.domain.category.DiscountCategoryRules

data class ReceiptSubtotalLineItem(
    val name: String,
    val amount: Int?
)

data class ReceiptSubtotalCheckResult(
    val itemsTotal: Int,
    val ocrSubtotal: Int?,
    val difference: Int?,
    val isMatched: Boolean,
    val isAdjustmentReconciled: Boolean = false,
    val isTotalReconciled: Boolean = false,
    val missingItemAmountCount: Int = 0,
    val hasMissingItemAmounts: Boolean = false,
    val message: String = ""
) {
    val isOkDisplay: Boolean get() = isMatched || isAdjustmentReconciled || isTotalReconciled
}

object ReceiptSubtotalChecker {

    const val ADJUSTMENT_RECONCILED_MESSAGE = "小計差額は割引・調整額と一致しています"
    const val TOTAL_RECONCILED_WITHOUT_SUBTOTAL_MESSAGE =
        "小計は読み取れませんでしたが、明細合計と合計は一致しています"
    const val TOTAL_RECONCILED_WITH_TAX_MESSAGE =
        "小計は未取得ですが、明細合計と税額から合計を確認できました"

    fun evaluate(
        lineItems: List<ReceiptSubtotalLineItem>,
        ocrSubtotal: Int?,
        receiptTotal: Int? = null,
        taxAmount: Int? = null
    ): ReceiptSubtotalCheckResult {
        val missingCount = lineItems.count { line ->
            line.name.isNotBlank() && line.amount == null
        }
        val itemsTotal = lineItems.sumOf { it.amount ?: 0 }
        val difference = ocrSubtotal?.let { itemsTotal - it }
        val isMatched = difference == 0 && missingCount == 0

        if (isMatched) {
            return ReceiptSubtotalCheckResult(
                itemsTotal = itemsTotal,
                ocrSubtotal = ocrSubtotal,
                difference = difference,
                isMatched = true,
                missingItemAmountCount = missingCount,
                hasMissingItemAmounts = missingCount > 0,
                message = "小計一致"
            )
        }

        val isTotalReconciled = isTotalReconciledWithoutSubtotal(
            itemsTotal = itemsTotal,
            ocrSubtotal = ocrSubtotal,
            receiptTotal = receiptTotal,
            taxAmount = taxAmount,
            missingCount = missingCount
        )
        if (isTotalReconciled) {
            val total = receiptTotal ?: 0
            val tax = taxAmount ?: 0
            val message = if (tax > 0 && itemsTotal + tax == total) {
                TOTAL_RECONCILED_WITH_TAX_MESSAGE
            } else {
                TOTAL_RECONCILED_WITHOUT_SUBTOTAL_MESSAGE
            }
            return ReceiptSubtotalCheckResult(
                itemsTotal = itemsTotal,
                ocrSubtotal = ocrSubtotal,
                difference = difference,
                isMatched = false,
                isTotalReconciled = true,
                missingItemAmountCount = missingCount,
                hasMissingItemAmounts = missingCount > 0,
                message = message
            )
        }

        val isAdjustmentReconciled = isAdjustmentReconciled(
            itemsTotal = itemsTotal,
            ocrSubtotal = ocrSubtotal,
            receiptTotal = receiptTotal,
            lineItems = lineItems,
            missingCount = missingCount
        )

        val message = when {
            missingCount > 0 -> "未入力の明細は合計に含まれていません"
            isAdjustmentReconciled -> ADJUSTMENT_RECONCILED_MESSAGE
            ocrSubtotal == null -> "読み取った小計が取得できませんでした"
            else -> "小計に差があります。明細を確認してください"
        }

        return ReceiptSubtotalCheckResult(
            itemsTotal = itemsTotal,
            ocrSubtotal = ocrSubtotal,
            difference = difference,
            isMatched = false,
            isAdjustmentReconciled = isAdjustmentReconciled,
            missingItemAmountCount = missingCount,
            hasMissingItemAmounts = missingCount > 0,
            message = message
        )
    }

    internal fun isNegativeAdjustmentLine(name: String): Boolean =
        DiscountCategoryRules.isDiscountLineName(name)

    internal fun negativeAdjustmentSum(lineItems: List<ReceiptSubtotalLineItem>): Int =
        lineItems
            .filter { it.name.isNotBlank() && isNegativeAdjustmentLine(it.name) }
            .mapNotNull { it.amount }
            .filter { it < 0 }
            .sum()

    private fun isTotalReconciledWithoutSubtotal(
        itemsTotal: Int,
        ocrSubtotal: Int?,
        receiptTotal: Int?,
        taxAmount: Int?,
        missingCount: Int
    ): Boolean {
        if (missingCount > 0) return false
        if (ocrSubtotal != null) return false
        val total = receiptTotal ?: return false
        val tax = taxAmount ?: 0
        return itemsTotal == total || (tax > 0 && itemsTotal + tax == total)
    }

    private fun isAdjustmentReconciled(
        itemsTotal: Int,
        ocrSubtotal: Int?,
        receiptTotal: Int?,
        lineItems: List<ReceiptSubtotalLineItem>,
        missingCount: Int
    ): Boolean {
        if (missingCount > 0) return false
        val subtotal = ocrSubtotal ?: return false
        if (itemsTotal == subtotal) return false
        val total = receiptTotal ?: return false
        if (itemsTotal != total) return false

        val adjustmentSum = negativeAdjustmentSum(lineItems)
        if (adjustmentSum >= 0) return false

        return subtotal + adjustmentSum == itemsTotal
    }
}
