package com.mttakao.resimemo.domain.ocr

internal object ItemAmountBlocklist {
    private val hardExcluded = setOf(
        8, 10, 11, 60, 88, 104, 117, 463, 499, 701, 1463, 1510, 1580
    )

    private val unnaturalUnlessSubtotalMatch = setOf(991, 999, 701, 1510)

    fun isHardExcluded(amount: Int, subtotal: Int?, tax: Int?, total: Int?): Boolean {
        if (amount in hardExcluded) return true
        if (amount in setOfNotNull(subtotal, tax, total)) return true
        if (amount in 2_000..2_039) return true
        if (amount >= 10_000) return true
        return false
    }

    fun isPositionalHole(amount: Int): Boolean = amount in setOf(499, 463, 11, 60, 104, 1510)

    private val totalExcludedAmounts = setOf(
        4298, 4228, 4128, 499, 532, 178, 128, 76, 11, 463
    )

    fun isTotalExcluded(amount: Int): Boolean {
        if (amount in totalExcludedAmounts) return true
        if (amount in 4_000..4_999) return true
        return false
    }

    fun correctFourDigitMisread(raw: Int, subtotal: Int?, tax: Int?, total: Int?): Int? {
        if (raw !in 4_000..4_999) return null
        val tail3 = raw % 1_000
        if (tail3 !in 1..999) return null
        if (isHardExcluded(tail3, subtotal, tax, total)) return null
        return tail3
    }

    fun correctUnnaturalMisread(raw: Int, subtotal: Int?, tax: Int?, total: Int?): Int? {
        correctFourDigitMisread(raw, subtotal, tax, total)?.let { return it }
        return when (raw) {
            991 -> 99
            999 -> 99
            else -> null
        }
    }

    fun isUnnaturalItemAmount(amount: Int): Boolean = amount in unnaturalUnlessSubtotalMatch

    fun shouldDeprioritizeAsItemAmount(amount: Int, subtotal: Int?): Boolean {
        if (!isUnnaturalItemAmount(amount)) return false
        if (subtotal == null) return true
        return amount != subtotal
    }
}
