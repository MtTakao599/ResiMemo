package com.mttakao.resimemo.domain.receipt

object ReceiptTaxIncludedResolver {

    /**
     * 明細合計・税額・合計から内税/外税を推定する。
     * 金額から推定できる場合は推定を優先し、AI 等の明示値と矛盾する場合は金額を信頼する。
     */
    fun resolve(
        explicit: Boolean?,
        itemSum: Int,
        taxAmount: Int?,
        totalAmount: Int?
    ): Boolean? {
        val inferred = infer(itemSum, taxAmount, totalAmount)
        return when {
            inferred != null && (explicit == null || explicit == inferred) -> inferred
            inferred != null -> inferred
            else -> explicit
        }
    }

    fun infer(itemSum: Int, taxAmount: Int?, totalAmount: Int?): Boolean? {
        val total = totalAmount ?: return null
        val tax = taxAmount ?: 0
        return when {
            itemSum == total -> true
            tax > 0 && itemSum + tax == total -> false
            else -> null
        }
    }

    fun totalsMatch(
        itemSum: Int,
        taxAmount: Int?,
        totalAmount: Int?,
        taxIncluded: Boolean?,
        tolerance: Int = 0
    ): Boolean {
        val total = totalAmount ?: return false
        val tax = taxAmount ?: 0
        fun near(a: Int, b: Int) = kotlin.math.abs(a - b) <= tolerance
        return when (taxIncluded) {
            true -> near(itemSum, total)
            false -> near(itemSum + tax, total)
            null -> near(itemSum, total) || (tax > 0 && near(itemSum + tax, total))
        }
    }
}
