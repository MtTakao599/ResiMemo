package com.mttakao.resimemo.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CurrencyUtilsTest {

    @Test
    fun parseYen_parsesNegativeAmounts() {
        assertEquals(-40, CurrencyUtils.parseYen("-40"))
        assertEquals(-120, CurrencyUtils.parseYen("-120"))
        assertEquals(-40, CurrencyUtils.parseYen("－40"))
        assertEquals(-100, CurrencyUtils.parseYen("-¥100"))
    }

    @Test
    fun parseYen_parsesPositiveAmounts() {
        assertEquals(367, CurrencyUtils.parseYen("367"))
        assertEquals(2392, CurrencyUtils.parseYen("¥2,392"))
    }

    @Test
    fun parseYen_signedSum_matchesDiscountReceipt() {
        val amounts = listOf("367", "-40", "767", "-100", "393", "864", "-120", "261")
        val sum = amounts.sumOf { CurrencyUtils.parseYen(it) ?: 0 }
        assertEquals(2392, sum)
    }

    @Test
    fun parseYen_blankOrInvalid_returnsNull() {
        assertNull(CurrencyUtils.parseYen(""))
        assertNull(CurrencyUtils.parseYen("-"))
        assertNull(CurrencyUtils.parseYen("abc"))
    }

    @Test
    fun formatYen_rendersNegativeAmounts() {
        assertEquals("-¥40", CurrencyUtils.formatYen(-40))
        assertEquals("¥2,392", CurrencyUtils.formatYen(2392))
    }
}
