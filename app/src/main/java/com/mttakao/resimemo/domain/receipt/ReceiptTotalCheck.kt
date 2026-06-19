package com.mttakao.resimemo.domain.receipt

enum class ReceiptTotalCheckPattern {
    /** 外税型: 明細合計 + 税額 = 合計 */
    EXTERNAL_TAX_OK,
    /** 内税型: 明細合計 = 合計（税額は加算しない） */
    INTERNAL_TAX_OK,
    /** 明細合計と合計が一致しない */
    MISMATCH,
    /** 明細0件 */
    NO_ITEMS,
    /** 合計未取得など、判定に必要な情報が不足 */
    INCOMPLETE
}

data class ReceiptTotalCheckResult(
    val itemSum: Int,
    val itemCount: Int,
    val taxAmount: Int?,
    val totalAmount: Int?,
    val pattern: ReceiptTotalCheckPattern,
    /** 不一致時のみ。total - itemSum - (tax ?: 0) */
    val difference: Int? = null,
    val missingItemAmountCount: Int = 0,
    val taxLabel: String = "税額",
    val message: String = "",
    val isOk: Boolean = false
) {
    val hasMissingItemAmounts: Boolean get() = missingItemAmountCount > 0
}

object ReceiptTotalChecker {

    fun evaluate(
        itemSum: Int,
        itemCount: Int,
        taxAmount: Int?,
        totalAmount: Int?,
        missingItemAmountCount: Int = 0,
        taxIncluded: Boolean? = null
    ): ReceiptTotalCheckResult {
        if (itemCount == 0) {
            return ReceiptTotalCheckResult(
                itemSum = itemSum,
                itemCount = itemCount,
                taxAmount = taxAmount,
                totalAmount = totalAmount,
                pattern = ReceiptTotalCheckPattern.NO_ITEMS,
                message = "明細を検出できませんでした。次の画面で手入力できます。",
                isOk = false
            )
        }

        if (totalAmount == null) {
            return ReceiptTotalCheckResult(
                itemSum = itemSum,
                itemCount = itemCount,
                taxAmount = taxAmount,
                totalAmount = null,
                pattern = ReceiptTotalCheckPattern.INCOMPLETE,
                message = "合計金額を入力するとチェックできます",
                isOk = false,
                missingItemAmountCount = missingItemAmountCount
            )
        }

        val tax = taxAmount ?: 0
        val mathOk = when (taxIncluded) {
            true -> when {
                itemSum == totalAmount -> ReceiptTotalCheckPattern.INTERNAL_TAX_OK
                else -> ReceiptTotalCheckPattern.MISMATCH
            }
            false -> when {
                itemSum + tax == totalAmount -> ReceiptTotalCheckPattern.EXTERNAL_TAX_OK
                else -> ReceiptTotalCheckPattern.MISMATCH
            }
            null -> when {
                itemSum == totalAmount -> ReceiptTotalCheckPattern.INTERNAL_TAX_OK
                itemSum + tax == totalAmount -> ReceiptTotalCheckPattern.EXTERNAL_TAX_OK
                else -> ReceiptTotalCheckPattern.MISMATCH
            }
        }

        return when (mathOk) {
            ReceiptTotalCheckPattern.INTERNAL_TAX_OK -> {
                val taxLabel = if (taxAmount != null && taxAmount > 0) "内税" else "税額"
                ReceiptTotalCheckResult(
                    itemSum = itemSum,
                    itemCount = itemCount,
                    taxAmount = taxAmount,
                    totalAmount = totalAmount,
                    pattern = ReceiptTotalCheckPattern.INTERNAL_TAX_OK,
                    taxLabel = taxLabel,
                    message = "明細合計 = 合計 と一致しています",
                    isOk = missingItemAmountCount == 0,
                    missingItemAmountCount = missingItemAmountCount
                )
            }
            ReceiptTotalCheckPattern.EXTERNAL_TAX_OK -> ReceiptTotalCheckResult(
                itemSum = itemSum,
                itemCount = itemCount,
                taxAmount = taxAmount,
                totalAmount = totalAmount,
                pattern = ReceiptTotalCheckPattern.EXTERNAL_TAX_OK,
                taxLabel = "税額",
                message = "明細合計 + 税額 = 合計 と一致しています",
                isOk = missingItemAmountCount == 0,
                missingItemAmountCount = missingItemAmountCount
            )
            ReceiptTotalCheckPattern.MISMATCH -> {
                val diff = when (taxIncluded) {
                    true -> totalAmount - itemSum
                    false -> totalAmount - itemSum - tax
                    null -> totalAmount - itemSum - tax
                }
                ReceiptTotalCheckResult(
                    itemSum = itemSum,
                    itemCount = itemCount,
                    taxAmount = taxAmount,
                    totalAmount = totalAmount,
                    pattern = ReceiptTotalCheckPattern.MISMATCH,
                    difference = diff,
                    taxLabel = "税額",
                    message = "明細合計が合計と一致していません。入力漏れや金額違いがないか確認してください",
                    isOk = false,
                    missingItemAmountCount = missingItemAmountCount
                )
            }
            else -> error("unreachable")
        }
    }
}
