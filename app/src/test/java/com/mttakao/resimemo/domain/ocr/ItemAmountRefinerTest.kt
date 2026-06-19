package com.mttakao.resimemo.domain.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemAmountRefinerTest {

    @Test
    fun parseStandaloneItemAmount_readsCommonFormats() {
        assertEquals(228, ItemAmountRefiner.parseStandaloneItemAmount("¥228"))
        assertEquals(178, ItemAmountRefiner.parseStandaloneItemAmount("178"))
        assertEquals(99, ItemAmountRefiner.parseStandaloneItemAmount("¥99"))
        assertEquals(128, ItemAmountRefiner.parseStandaloneItemAmount("*128"))
        assertEquals(4298, ItemAmountRefiner.parseStandaloneItemAmount("4298"))
    }

    @Test
    fun refine_realDeviceFooter_extractsSixAmountsWithCorrection() {
        val lines = """
            お客様後え
            ¥228
            クレジット売上票
            178
            ¥99
            ¥532
            4298
            *128
            ¥1,463
            *117
            ¥1,580
        """.trimIndent().lines()

        val result = ItemAmountRefiner.refine(
            lines = lines,
            subtotal = 1463,
            tax = 117,
            total = 1580,
            expectedCount = 6
        )

        assertEquals(listOf(228, 178, 99, 532, 4298, 128), result.rawCandidates)
        assertEquals(listOf(228, 178, 99, 532, 298, 128), result.adoptedAmounts.filterNotNull())
        assertTrue(result.corrections.any { it.from == 4298 && it.to == 298 })
    }
}
