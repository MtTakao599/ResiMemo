package com.mttakao.resimemo.domain.ocr

import com.mttakao.resimemo.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class RestaurantReceiptOcrTest {

    private val tonchanRaw = """
        担当 No. : 006
        会計明細
        販売 2026-06-09 19:30:24
        No. 23 (3名様)
        注文内容 単価 数 金額
        お通し ¥330 3 ¥990内
        ジムビームハイボール ¥583 1 ¥583内
        カシスオレンジ ¥715 1 ¥715内
        ペアセット ¥2,948 2 ¥5,896内
        とうもろこしのひげ茶 ¥330 1 ¥330内
        合計(消費税込) ¥8,514
        (内税10% ¥774)
        (内税[軽税8%] ¥0)
        お預かり ¥8,514
        カード ¥8,514
        お釣り ¥0
        登録番号 T1011102025180
        東京都新宿区大久保1-17-5
        TONCHANG BUILDING 1F
        とんちゃんとんちゃん
        TEL 03-6821-5191/2
        22450260609193024
        いつも御利用有難うございます。またのご来店お待ちしております。
    """.trimIndent()

    private fun extract(): OcrExtractedData = OcrExtractor.extract(tonchanRaw)

    @Test
    fun restaurantTable_extractsFiveItems() {
        val result = extract()
        assertEquals(5, result.lineItems.size)
        assertEquals(
            listOf(
                "お通し",
                "ジムビームハイボール",
                "カシスオレンジ",
                "ペアセット",
                "とうもろこしのひげ茶"
            ),
            result.lineItems.map { it.name }
        )
    }

    @Test
    fun restaurantTable_usesAmountColumnNotUnitPrice() {
        val result = extract()
        val amounts = result.lineItems.mapNotNull { it.amount }
        assertEquals(listOf(990, 583, 715, 5896, 330), amounts)
        assertFalse(amounts.contains(330) && amounts.count { it == 330 } > 1)
        assertFalse(amounts.contains(2948))
    }

    @Test
    fun restaurantTable_quantityAndAmountMatch() {
        val result = extract()
        val otoshi = result.lineItems.first { it.name == "お通し" }
        val pairSet = result.lineItems.first { it.name == "ペアセット" }

        assertEquals(3.0, otoshi.quantity!!, 0.001)
        assertEquals(990, otoshi.amount)
        assertEquals(2.0, pairSet.quantity!!, 0.001)
        assertEquals(5896, pairSet.amount)

        result.lineItems.forEach { item ->
            assertNotNull(item.quantity)
            assertTrue(item.quantity!! >= 1.0)
        }
    }

    @Test
    fun restaurantTable_sumMatchesTaxIncludedTotal() {
        val result = extract()
        val itemsTotal = result.lineItems.sumOf { it.amount ?: 0 }
        assertEquals(8514, itemsTotal)
        assertEquals(8514, result.totalAmount)
    }

    @Test
    fun restaurantTable_extractsTaxIncludedTotal8514() {
        val result = extract()
        assertEquals(8514, result.totalAmount)
    }

    @Test
    fun restaurantTable_extractsIncludedTax774() {
        val result = extract()
        assertEquals(774, result.taxAmount)
    }

    @Test
    fun restaurantTable_excludesPaymentAndChangeRows() {
        val result = extract()
        val names = result.lineItems.map { it.name }
        assertFalse(names.any { it.contains("お預") })
        assertFalse(names.any { it.contains("お釣") })
        assertFalse(names.any { it.contains("カード") })
        assertFalse(names.any { it.contains("合計") })
    }

    @Test
    fun restaurantTable_extractsStoreNameFromFooter() {
        val result = extract()
        assertEquals("とんちゃんとんちゃん", result.storeName)
    }

    @Test
    fun restaurantTable_extractsDateTime20260609() {
        val result = extract()
        assertNotNull(result.purchasedAt)

        val expectedDayStart = Calendar.getInstance(Locale.JAPAN).apply {
            set(2026, Calendar.JUNE, 9, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(expectedDayStart, DateUtils.startOfDay(result.purchasedAt!!))

        assertEquals("2026年6月9日(火)", result.dateDisplayText)
    }

    private val tonchanRealDevice = """
        会計明細
        販売
        2026-06-09 19:30:24
        No.23 (3名様)
        注文内容
        単価 数 金額
        単価 数数
        金額
        お通し
        330
        3
        990
        ジムビームハイボール
        583
        1
        583
        カシスオレンジ
        715
        1
        715
        ペアセット
        2948
        2
        5896
        とうもろこしのひげ茶
        330
        1
        330
        合計(消費税込)
        8514
        内税109
        774
        内税[軽税8%]
        0
        お預かり
        8514
        カード
        8514
        お釣り
        0
        登録番号 T1011102025180
        東京都新宿区大久保1-17-5
        TONCHANG BUILDING 1F
        とんちゃんとんちゃん
        TEL 03-6821-5191/2
        22450260609193024
        いつも御利用有難うございます
    """.trimIndent()

    private fun extractRealDevice(): OcrExtractedData = OcrExtractor.extract(tonchanRealDevice)

    @Test
    fun restaurant_realDevice_doesNotUseTitleAsStore() {
        val result = extractRealDevice()
        assertFalse(result.storeName.contains("会計明細"))
        assertEquals("とんちゃんとんちゃん", result.storeName)
        assertTrue(result.debug.restaurantProfileDetected)
    }

    @Test
    fun restaurant_realDevice_doesNotUseUnitPrice2948AsTotal() {
        val result = extractRealDevice()
        assertEquals(8514, result.totalAmount)
        assertNotEquals(2948, result.totalAmount)
    }

    @Test
    fun restaurant_realDevice_excludesHeaderAndFooterRows() {
        val result = extractRealDevice()
        val names = result.lineItems.map { it.name }
        assertFalse(names.any { it.contains("会計明細") })
        assertFalse(names.any { it.contains("注文内容") })
        assertFalse(names.any { it.contains("単価") })
        assertFalse(names.any { it.contains("お預") })
        assertFalse(names.any { it.contains("カード") })
        assertFalse(names.any { it.contains("東京都") })
        assertFalse(names.any { it.contains("内税") })
    }

    @Test
    fun restaurant_realDevice_usesRightAmountColumn() {
        val result = extractRealDevice()
        assertEquals(listOf(990, 583, 715, 5896, 330), result.lineItems.mapNotNull { it.amount })
    }

    @Test
    fun restaurant_realDevice_pairsFiveItemsToAmountsByYOrder() {
        val result = extractRealDevice()
        assertEquals(5, result.lineItems.size)
        assertEquals("お通し", result.lineItems[0].name)
        assertEquals(990, result.lineItems[0].amount)
        assertEquals("ペアセット", result.lineItems[3].name)
        assertEquals(5896, result.lineItems[3].amount)
    }

    @Test
    fun restaurant_realDevice_total8514Tax774() {
        val result = extractRealDevice()
        assertEquals(8514, result.totalAmount)
        assertEquals(774, result.taxAmount)
        assertEquals(8514, result.lineItems.sumOf { it.amount ?: 0 })
    }

    @Test
    fun restaurant_realDevice_doesNotUseQuantityAsAmount() {
        val result = extractRealDevice()
        val amounts = result.lineItems.mapNotNull { it.amount }
        assertFalse(amounts.contains(2))
        assertFalse(amounts.contains(3))
        assertFalse(amounts.any { it < 100 })
    }

    private val tonchanBrokenItemsSummaryOnly = """
        会計明細
        販売 2026-06-09 19:30:24
        注文内容 単価 数 金額
        330
        3
        990
        2948
        583
        715
        5896
        合計(消費税込)
        8514
        内税109
        774
        お預かり
        8514
        カード
        8514
    """.trimIndent()

    private val tonchanVisionFailTextOnly = """
        会計明細
        2026-06-09 19:30:24
        お通し
        330
        3
        990
        ジムビームハイボール
        583
        1
        583
        カシスオレンジ
        715
        1
        715
        ペアセット
        2948
        2
        5896
        とうもろこしのひげ茶
        330
        1
        330
        合計(消費税込)
        8514
        (内税10% 774)
        お預かり 8514
    """.trimIndent()

    @Test
    fun restaurant_doesNotUseUnitPrice2948AsTotalWhenNoItems() {
        val result = OcrExtractor.extract(tonchanBrokenItemsSummaryOnly)
        assertTrue(result.lineItems.isEmpty())
        assertEquals(8514, result.totalAmount)
        assertNotEquals(2948, result.totalAmount)
    }

    @Test
    fun restaurant_doesNotUseUnitPrice583AsTaxWhenNoItems() {
        val result = OcrExtractor.extract(tonchanBrokenItemsSummaryOnly)
        assertTrue(result.lineItems.isEmpty())
        assertEquals(774, result.taxAmount)
        assertNotEquals(583, result.taxAmount)
    }

    @Test
    fun restaurant_textFallbackRestoresItemsWhenVisionColumnsFail() {
        val result = OcrExtractor.extract(tonchanVisionFailTextOnly)
        assertEquals(5, result.lineItems.size)
        assertTrue(
            result.debug.restaurantExtractionSource == "text_multiline_blocks" ||
                result.debug.restaurantExtractionSource == "text_structure_fallback"
        )
    }

    @Test
    fun restaurant_textFallbackUsesAmountsThatSumTo8514() {
        val result = OcrExtractor.extract(tonchanVisionFailTextOnly)
        assertEquals(8514, result.lineItems.sumOf { it.amount ?: 0 })
        assertEquals(listOf(990, 583, 715, 5896, 330), result.lineItems.mapNotNull { it.amount })
    }

    @Test
    fun restaurant_summaryUses8514And774FromFooter() {
        val result = OcrExtractor.extract(tonchanVisionFailTextOnly)
        assertEquals(8514, result.totalAmount)
        assertEquals(774, result.taxAmount)
        assertTrue(result.debug.restaurantSummaryCandidates.contains(8514))
    }

    private val tonchanColumnOrder = """
        会計明細
        販売
        2026-06-09 19:30:24
        No.23 (3名様)
        注文内容
        お通し
        ジムビームハイボール
        カシスオレンジ
        ペアセット
        とうもろこしのひげ茶
        単価
        330
        583
        715
        2948
        330
        合計(消費税込)
        715
        2948
        330
        数
        3
        1
        1
        2
        1
        金額
        ¥990内
        ¥583内
        ¥715内
        ¥5,896内
        ¥330内
        ¥8,514
        774)
        ¥0)
        内税10%
        内税[軽税8%]
        0
        お預かり
        8514
        カード
        8514
        お釣り
        0
        登録番号 T1011102025180
        とんちゃんとんちゃん
    """.trimIndent()

    private fun extractColumnOrder(): OcrExtractedData = OcrExtractor.extract(tonchanColumnOrder)

    @Test
    fun restaurant_columnOrderFallback_extractsProductsAndAmounts() {
        val result = extractColumnOrder()
        assertEquals(5, result.lineItems.size)
        assertEquals(
            listOf(
                "お通し",
                "ジムビームハイボール",
                "カシスオレンジ",
                "ペアセット",
                "とうもろこしのひげ茶"
            ),
            result.lineItems.map { it.name }
        )
        assertEquals(listOf(990, 583, 715, 5896, 330), result.lineItems.mapNotNull { it.amount })
        assertEquals("text_column_order_fallback", result.debug.restaurantExtractionSource)
    }

    @Test
    fun restaurant_columnOrderFallback_usesFirstFiveUchiAmountsAsItems() {
        val result = extractColumnOrder()
        assertEquals(listOf(990, 583, 715, 5896, 330), result.debug.restaurantColumnItemAmounts)
        assertEquals(8514, result.debug.restaurantColumnItemSum)
    }

    @Test
    fun restaurant_columnOrderFallback_doesNotUse2948AsTotal() {
        val result = extractColumnOrder()
        assertEquals(8514, result.totalAmount)
        assertNotEquals(2948, result.totalAmount)
        assertTrue(result.debug.restaurantExcludedUnitPriceCandidates.contains(2948))
    }

    @Test
    fun restaurant_columnOrderFallback_doesNotUse715AsTax() {
        val result = extractColumnOrder()
        assertEquals(774, result.taxAmount)
        assertNotEquals(715, result.taxAmount)
    }

    @Test
    fun restaurant_columnOrderFallback_calculatesTax774FromTotal8514() {
        val result = extractColumnOrder()
        assertEquals(8514, result.totalAmount)
        assertEquals(774, result.taxAmount)
        assertTrue(result.debug.restaurantColumnSummaryAmounts.contains(8514))
        assertTrue(
            result.debug.restaurantColumnSummaryAmounts.contains(774) ||
                result.debug.restaurantSummaryCandidates.contains(774)
        )
    }

    private val tonchanColumnOrderMerged25896 = """
        会計明細
        販売
        2026-06-09 19:30:24
        No.23 (3名様)
        注文内容
        お通し
        ジムビームハイボール
        カシスオレンジ
        ペアセット
        とうもろこしのひげ茶
        単価
        330
        583
        715
        2948
        330
        合計(消費税込)
        715
        2948
        330
        数
        3
        1
        1
        2
        1
        金額
        ¥990内
        ¥583内
        ¥715内
        25896内
        ¥330内
        ¥8,514
        774)
        ¥0)
        内税10%
        内税[軽税8%]
        0
        お預かり
        8514
        カード
        8514
        お釣り
        0
        登録番号 T1011102025180
        とんちゃんとんちゃん
    """.trimIndent()

    private fun extractColumnOrderMerged25896(): OcrExtractedData =
        OcrExtractor.extract(tonchanColumnOrderMerged25896)

    @Test
    fun restaurant_correctsQuantityPrefixedAmount25896To5896() {
        val correction = RestaurantColumnOrderExtractor.tryCorrectQuantityPrefixedAmount(
            amount = 25896,
            allAmounts = listOf(990, 583, 715, 25896, 330),
            replaceIndex = 3,
            totalCandidates = listOf(8514)
        )
        assertNotNull(correction)
        assertEquals(5896, correction!!.correctedAmount)
        assertTrue(correction.memo.contains("25896 -> 5896"))
    }

    @Test
    fun restaurant_doesNotAcceptItemSum28184AsTotal() {
        val uncorrectedSum = listOf(990, 583, 715, 25896).sum()
        assertEquals(28184, uncorrectedSum)

        val result = extractColumnOrderMerged25896()
        assertNotEquals(28184, result.totalAmount)
        assertEquals(8514, result.totalAmount)
    }

    @Test
    fun restaurant_keepsFifthItemAfterAmountCorrection() {
        val result = extractColumnOrderMerged25896()
        assertEquals(5, result.lineItems.size)
        assertEquals("とうもろこしのひげ茶", result.lineItems.last().name)
        assertEquals(330, result.lineItems.last().amount)
        assertEquals(5896, result.lineItems[3].amount)
    }

    @Test
    fun restaurant_columnFallbackMatchesTotal8514AfterCorrection() {
        val result = extractColumnOrderMerged25896()
        assertEquals("text_column_order_fallback", result.debug.restaurantExtractionSource)
        assertEquals(listOf(990, 583, 715, 5896, 330), result.lineItems.mapNotNull { it.amount })
        assertEquals(8514, result.lineItems.sumOf { it.amount ?: 0 })
        assertEquals(8514, result.totalAmount)
        assertEquals(774, result.taxAmount)
        assertTrue(
            result.debug.restaurantAmountCorrectionMemos.any {
                it.contains("25896 -> 5896") && it.contains("8514")
            }
        )
    }

    private val tonchanColumnOrderScatteredNames = """
        会計明細
        販売
        2026-06-09 19:30:24
        No.23 (3名様)
        注文内容
        お通し
        単価
        330
        ジムビームハイボール
        583
        カシスオレンジ
        715
        ペアセット
        2948
        とうもろこしのひげ茶
        330
        合計(消費税込)
        715
        2948
        330
        数
        3
        1
        1
        2
        1
        金額
        ¥990内
        ¥583内
        ¥715内
        25896内
        ¥330内
        ¥8,514
        774)
        内税10%
        内税[軽税8%]
        0
        お預かり
        8514
        カード
        8514
        とんちゃんとんちゃん
    """.trimIndent()

    private fun extractColumnOrderScatteredNames(): OcrExtractedData =
        OcrExtractor.extract(tonchanColumnOrderScatteredNames)

    @Test
    fun restaurant_restoresMissingJimBeamAndCornTeaFromOcrText() {
        val scan = RestaurantColumnOrderExtractor.extractProductNameColumn(
            tonchanColumnOrderScatteredNames.lines()
        )
        assertTrue(scan.adopted.contains("ジムビームハイボール"))
        assertTrue(scan.adopted.contains("とうもろこしのひげ茶"))
        assertEquals(5, scan.adopted.size)

        val result = extractColumnOrderScatteredNames()
        assertEquals(5, result.lineItems.size)
        assertEquals("ジムビームハイボール", result.lineItems[1].name)
        assertEquals("とうもろこしのひげ茶", result.lineItems.last().name)
    }

    @Test
    fun restaurant_rejectsThreeItemSetWhenItemSumDoesNotMatchTotal() {
        val pairing = RestaurantColumnOrderExtractor.resolveColumnItemPairing(
            productNames = listOf("お通し", "カシスオレンジ", "ペアセット"),
            uchiAmounts = listOf(990, 583, 715, 25896, 330),
            totalCandidates = listOf(8514)
        )
        assertEquals(null, pairing)

        val rejected = RestaurantColumnOrderExtractor.buildRejectedItemSetNotes(
            productNames = listOf("お通し", "カシスオレンジ", "ペアセット"),
            uchiAmounts = listOf(990, 583, 715, 25896, 330),
            totalCandidates = listOf(8514)
        )
        assertTrue(rejected.any { it.contains("7601") && it.contains("8514") })
    }

    @Test
    fun restaurant_acceptsFiveItemSetWhenItemSumMatches8514() {
        val pairing = RestaurantColumnOrderExtractor.resolveColumnItemPairing(
            productNames = listOf(
                "お通し",
                "ジムビームハイボール",
                "カシスオレンジ",
                "ペアセット",
                "とうもろこしのひげ茶"
            ),
            uchiAmounts = listOf(990, 583, 715, 25896, 330),
            totalCandidates = listOf(8514)
        )
        assertNotNull(pairing)
        assertEquals(8514, pairing!!.itemSum)
        assertEquals(listOf(990, 583, 715, 5896, 330), pairing.itemAmounts)
    }

    @Test
    fun restaurant_pairsFiveRestaurantItemsInColumnOrder() {
        val result = extractColumnOrderScatteredNames()
        assertEquals("text_column_order_fallback", result.debug.restaurantExtractionSource)
        assertEquals(
            listOf(
                "お通し",
                "ジムビームハイボール",
                "カシスオレンジ",
                "ペアセット",
                "とうもろこしのひげ茶"
            ),
            result.lineItems.map { it.name }
        )
        assertEquals(listOf(990, 583, 715, 5896, 330), result.lineItems.mapNotNull { it.amount })
        assertEquals(8514, result.totalAmount)
        assertEquals(774, result.taxAmount)
        assertEquals(
            "productNames=5, amounts=5, itemSum=8514 matched total 8514",
            result.debug.restaurantSelectedReason
        )
    }

    @Test
    fun restaurant_correctsTsumJimBeamToJimBeam() {
        val corrected = StoreHeuristics.correctRestaurantProductName("ツムビームハイボール")
        assertEquals("ジムビームハイボール", corrected)
    }

    @Test
    fun restaurant_extractsTonchanStoreNameFromFooterWithSpacing() {
        val raw = tonchanColumnOrderMerged25896.replace(
            "とんちゃんとんちゃん",
            "とんちゃん とんちゃん"
        )
        val result = OcrExtractor.extract(raw)
        assertEquals("とんちゃんとんちゃん", result.storeName)
    }

    @Test
    fun restaurant_showsMildWarningWhenItemSumMatchesTotal() {
        val result = extractColumnOrderMerged25896()
        assertEquals(8514, result.lineItems.sumOf { it.amount ?: 0 })
        assertEquals(8514, result.totalAmount)
        assertEquals(
            "一部の文字は読み取りが不確実です。必要に応じて確認してください。",
            result.debug.itemsDisplayMessage
        )
        assertNotEquals(OcrLineItemConfidence.LOW, result.debug.itemConfidence)
    }

    @Test
    fun restaurant_missingStoreNameDoesNotForceLowConfidence() {
        val raw = tonchanColumnOrderMerged25896.lines()
            .filterNot { it.contains("とんちゃん") }
            .joinToString("\n")
        val result = OcrExtractor.extract(raw)
        assertTrue(result.storeName.isBlank())
        assertEquals(5, result.lineItems.size)
        assertNotEquals(OcrLineItemConfidence.LOW, result.debug.itemConfidence)
    }
}
