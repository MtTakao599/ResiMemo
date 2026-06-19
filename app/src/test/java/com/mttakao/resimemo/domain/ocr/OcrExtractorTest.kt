package com.mttakao.resimemo.domain.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrExtractorTest {

    private val summitSameLineRaw = """
        ぐSSSSSSSSSSSSSSSSS
        サミット 上北沢店
        2026年4月2日(木)
        2026年06月10日(水) 15:10
        1580軽　特濃調製豆乳　¥228
        1100軽　にんじん　　　¥178
        1100軽　豆苗　　　　　¥99
        1300軽　豚ひき肉　　　¥532
        1580軽　鮮度たまご白１０　¥298
        1100軽　トマト　　　　¥128
        小計     ¥1,463
        外8%     ¥117
        合計     ¥1,580
        クレジット  ¥1,580
        担当 00642831
        年月日(水):レジ ¥2,026
        お買上点数 6点
    """.trimIndent()

    private val summitSplitLineRaw = """
        上北沢店 03-3329-2311
        登録番号
        https://www summitstor ro
        d co jp/
        ＜領 収 証＞
        担当00642831
        1580軽
        2026年06月10日（水）15:10 レジ0701
        1100軽
        1100軽
        サミット
        1300軽
        1580軽
        1100軽
        特濃調製豆乳
        にんじん
        豆苗
        豚ひき肉
        鮮度たまご白10
        トマト
        ¥228
        ¥178
        ¥99
        ¥532
        ¥298
        ¥128
        小計
        ¥1,463
        外8%
        ¥117
        合計
        ¥1,580
        クレジット
        ¥1,580
        お買上点数
        6点
    """.trimIndent()

    @Test
    fun extract_summitSameLineReceipt_parsesCoreFields() {
        val result = OcrExtractor.extract(summitSameLineRaw)

        assertTrue(result.storeName.contains("サミット"))
        assertEquals(1580, result.totalAmount)
        assertEquals(1463, result.subtotalAmount)
        assertEquals(117, result.taxAmount)
        assertEquals(6, result.lineItems.size)
        assertEquals("特濃調製豆乳", result.lineItems[0].name)
        assertEquals(228, result.lineItems[0].amount)
        assertEquals("1580", result.lineItems[0].storeItemCode)
        assertEquals(ReceiptItemTaxType.REDUCED, result.lineItems[0].taxType)
        assertEquals(0, result.totalDifference())
    }

    @Test
    fun extract_summitSplitLineReceipt_parsesCoreFields() {
        val result = OcrExtractor.extract(summitSplitLineRaw)

        assertEquals("サミット 上北沢店", result.storeName)
        assertTrue(result.dateDisplayText?.contains("2026") == true)
        assertEquals(1580, result.totalAmount)
        assertEquals(1463, result.subtotalAmount)
        assertEquals(117, result.taxAmount)
        assertEquals(6, result.lineItems.size)

        val names = result.lineItems.map { it.name }
        assertTrue(names.contains("特濃調製豆乳"))
        assertTrue(names.contains("にんじん"))
        assertTrue(names.contains("トマト"))

        val first = result.lineItems.first { it.name == "特濃調製豆乳" }
        assertEquals(228, first.amount)

        assertEquals(listOf(228, 178, 99, 532, 298, 128), result.debug.itemAmountCandidates)
        assertEquals(0, result.totalDifference())
    }

    private val summitMessyDeviceRaw = """
        上北沢店 歌03-33292311
        https:/iwww Summitstoro co jp/
        登録番号
        ＜領 収 証＞
        2026年06月10日(水)15:10 レジ0701
        担当00642831
        1580軽
        1100軽
        1100軽
        でサミッ止
        1300軽
        1580軽
        1100軽
        小計
        (外88
        特濃調製豆乳
        にんじん
        豆苗
        T3011301002747
        豚ひき肉
        鮮度たまご白10
        トマト
        クレジット
        お買上点数
        税対象
        6点
        104
        おな様え
        4228
        クレジット売上票
        178
        532
        298
        *128
        1,463
        1,463)
        117
        *117)
        1,580
        1,580
        1,580
    """.trimIndent()

    @Test
    fun extract_summitMessyDeviceOcr_parsesSummaryAndExcludesForbiddenItemAmounts() {
        val result = OcrExtractor.extract(summitMessyDeviceRaw)

        assertEquals("サミット 上北沢店", result.storeName)
        assertTrue(result.dateDisplayText?.contains("2026") == true)
        assertEquals(1580, result.totalAmount)
        assertEquals(1463, result.subtotalAmount)
        assertEquals(117, result.taxAmount)

        val forbidden = setOf(1463, 117, 1580, 104, 4228)
        assertTrue(result.lineItems.none { it.amount in forbidden })
        assertTrue(result.debug.itemAmountCandidates.none { it in forbidden })

        val names = result.debug.productNameCandidates
        assertTrue(names.contains("特濃調製豆乳"))
        assertTrue(names.contains("にんじん"))
        assertTrue(names.contains("豆苗"))
        assertTrue(names.contains("豚ひき肉"))
        assertTrue(names.contains("鮮度たまご白10"))
        assertTrue(names.contains("トマト"))
        assertTrue(names.none { it.contains("おな様") })
        assertTrue(names.none { it.contains("1,463") })

        assertTrue(result.lineItems.isNotEmpty())
        if (result.debug.subtotalMatched == true) {
            assertEquals(0, result.totalDifference())
        }
    }

    private val summitRealDeviceRaw = """
        変換
        カタカナ
        ひらがな
        ローマ字
        登録番号
        上北沢店で) 03-3329 2311
        https://www /summitstoro co jp/
        1580軽
        2026年06月10日(水)15:10 レジ0701
        担当00642831
        1100軽
        1100軽
        ＜領収証＞
        1300軽
        1580軽
        Ctrl
        1100軽
        小計
        (外88
        外88
        (税合計
        合計
        サミット
        小計+税
        クレジット
        特濃調製豆乳
        にんじん
        豆苗
        豚ひき肉
        トマト
        お買上点数
        T3011301002747
        鮮度たまご白10
        税対象
        6点
        104
        お客様後え
        ¥228
        クレジット売上票
        178
        ¥99
        ¥532
        4298
        *128
        ¥1,463
        ¥1,463)
        *117
        *117)
        1,580
        1,580
        ¥1,580
    """.trimIndent()

    @Test
    fun extract_summitRealDeviceOcr_parsesItemAmountsWithCorrections() {
        val result = OcrExtractor.extract(summitRealDeviceRaw)

        assertEquals("サミット 上北沢店", result.storeName)
        assertEquals(1580, result.totalAmount)
        assertEquals(1463, result.subtotalAmount)
        assertEquals(117, result.taxAmount)

        val forbidden = setOf(1463, 117, 1580, 1)
        assertTrue(result.lineItems.none { it.amount in forbidden })
        assertTrue(result.debug.itemAmountCandidates.none { it in forbidden })

        assertEquals(listOf(228, 178, 99, 532, 298, 128), result.debug.itemAmountCandidates)
        assertTrue(result.debug.amountCorrections.any { it.contains("4298") && it.contains("298") })

        assertEquals(6, result.lineItems.size)
        assertTrue(result.debug.productNameCandidates.contains("豆苗"))
        assertEquals("特濃調製豆乳", result.lineItems[0].name)
        assertEquals(228, result.lineItems[0].amount)
        assertEquals("豆苗", result.lineItems[2].name)
        assertEquals(99, result.lineItems[2].amount)
        assertEquals("鮮度たまご白10", result.lineItems[4].name)
        assertEquals(298, result.lineItems[4].amount)
        assertEquals("トマト", result.lineItems[5].name)
        assertEquals(128, result.lineItems[5].amount)
        assertEquals(0, result.totalDifference())
    }

    private val summitMamekoPairingRaw = """
        サミット 上北沢店
        2026年06月10日(水)15:10
        特濃調製豆乳
        にんじん
        豆苗
        豚ひき肉
        鮮度たまご白10
        トマト
        ¥228
        ¥178
        ¥99
        ¥532
        4298
        *128
        小計
        ¥1,463
        外8%
        ¥117
        合計
        ¥1,580
        お買上点数
        6点
    """.trimIndent()

    @Test
    fun extract_summitMamekoPairing_keepsTwoCharProductName() {
        val result = OcrExtractor.extract(summitMamekoPairingRaw)

        assertTrue(result.debug.productNameCandidates.contains("豆苗"))
        assertEquals(6, result.debug.productNameCandidates.size)
        assertEquals(6, result.lineItems.size)
        assertEquals(1463, result.subtotalAmount)
        assertEquals(117, result.taxAmount)
        assertEquals(1580, result.totalAmount)
        assertEquals(0, result.totalDifference())

        assertEquals("特濃調製豆乳", result.lineItems[0].name)
        assertEquals(228, result.lineItems[0].amount)
        assertEquals("にんじん", result.lineItems[1].name)
        assertEquals(178, result.lineItems[1].amount)
        assertEquals("豆苗", result.lineItems[2].name)
        assertEquals(99, result.lineItems[2].amount)
        assertEquals("豚ひき肉", result.lineItems[3].name)
        assertEquals(532, result.lineItems[3].amount)
        assertEquals("鮮度たまご白10", result.lineItems[4].name)
        assertEquals(298, result.lineItems[4].amount)
        assertEquals("トマト", result.lineItems[5].name)
        assertEquals(128, result.lineItems[5].amount)
    }

    private fun summitSixNamesRaw(amountLines: List<String>): String {
        val names = listOf(
            "特濃調製豆乳",
            "にんじん",
            "豆苗",
            "豚ひき肉",
            "鮮度たまご白10",
            "トマト"
        )
        return buildString {
            appendLine("サミット 上北沢店")
            appendLine("2026年06月10日(水)15:10")
            names.forEach { appendLine(it) }
            amountLines.forEach { appendLine(it) }
            appendLine("小計")
            appendLine("¥1,463")
            appendLine("外8%")
            appendLine("¥117")
            appendLine("合計")
            appendLine("¥1,580")
            appendLine("お買上点数")
            appendLine("6点")
        }.trimEnd()
    }

    @Test
    fun extract_caseA_sixNamesSixAmountsSubtotalMatch_highConfidence() {
        val result = OcrExtractor.extract(
            summitSixNamesRaw(listOf("¥228", "¥178", "¥99", "¥532", "¥298", "¥128"))
        )

        assertEquals(6, result.lineItems.size)
        assertEquals(OcrLineItemConfidence.HIGH, result.debug.itemConfidence)
        assertEquals(true, result.debug.subtotalMatched)
        assertEquals(0, result.debug.missingAmountCount)
        assertEquals(false, result.debug.rejectedAsStrict)
        assertEquals(0, result.totalDifference())
        assertEquals(listOf(228, 178, 99, 532, 298, 128), result.lineItems.map { it.amount })
    }

    @Test
    fun extract_caseB_sixNamesFiveAmountsSubtotalMismatch_showsSixWithOneMissing() {
        val result = OcrExtractor.extract(
            summitSixNamesRaw(listOf("¥228", "¥178", "¥99", "¥532", "¥298"))
        )

        assertEquals(6, result.lineItems.size)
        assertEquals(1, result.debug.missingAmountCount)
        assertEquals(false, result.debug.subtotalMatched)
        assertTrue(
            result.debug.itemConfidence == OcrLineItemConfidence.MEDIUM ||
                result.debug.itemConfidence == OcrLineItemConfidence.LOW
        )
        assertEquals(false, result.debug.rejectedAsStrict)
        assertEquals("トマト", result.lineItems[5].name)
        assertEquals(null, result.lineItems[5].amount)
        assertTrue(
            result.debug.pairingWarnings.any {
                it.contains("小計") || it.contains("合計") || it.contains("差額")
            }
        )
    }

    @Test
    fun extract_caseC_sixNamesThreeAmounts_showsSixWithThreeMissing() {
        val result = OcrExtractor.extract(
            summitSixNamesRaw(listOf("¥228", "¥178", "¥99"))
        )

        assertEquals(6, result.lineItems.size)
        assertEquals(3, result.debug.missingAmountCount)
        assertEquals(OcrLineItemConfidence.LOW, result.debug.itemConfidence)
        assertEquals(false, result.debug.rejectedAsStrict)
        assertEquals(228, result.lineItems[0].amount)
        assertEquals(null, result.lineItems[3].amount)
        assertEquals(null, result.lineItems[5].amount)
    }

    @Test
    fun extract_caseD_sixNamesZeroAmounts_showsSixNamesOnly() {
        val result = OcrExtractor.extract(summitSixNamesRaw(emptyList()))

        assertEquals(6, result.lineItems.size)
        assertEquals(6, result.debug.missingAmountCount)
        assertEquals(OcrLineItemConfidence.LOW, result.debug.itemConfidence)
        assertEquals(false, result.debug.rejectedAsStrict)
        assertTrue(result.lineItems.all { it.amount == null })
        assertTrue(result.debug.productNameCandidates.size >= 6)
        assertTrue(result.debug.lowConfidenceReason?.contains("金額") == true)
    }

    @Test
    fun extract_summitSplitLine_neverReturnsZeroItemsWhenNamesPresent() {
        val result = OcrExtractor.extract(summitSplitLineRaw)

        assertEquals(6, result.debug.productNameCandidates.size)
        assertTrue(result.lineItems.isNotEmpty())
        assertEquals(6, result.lineItems.size)
        assertEquals(false, result.debug.rejectedAsStrict)
    }

    private val summitRealDeviceLikeRaw = """
        サミット 上北沢店
        2026年06月10日(水)15:10
        特濃調製豆乳
        にんじん
        豆苗
        豚ひき肉
        鮮度たまご白10
        トマト
        228
        178
        499
        532
        4298
        4128
        463
        11
        小計
        1,463
        外8%
        117
        合計
        1,580
        お買上点数 6点
    """.trimIndent()

    @Test
    fun extract_summitRealDeviceLikeOcr_pairsSixNamesWithCorrectedAmounts() {
        val result = OcrExtractor.extract(summitRealDeviceLikeRaw)

        assertEquals(6, result.debug.productNameCandidates.size)
        assertEquals(6, result.lineItems.size)
        assertEquals(1463, result.subtotalAmount)
        assertEquals(117, result.taxAmount)
        assertEquals(1580, result.totalAmount)
        assertFalse(result.debug.coordinateAdopted)

        assertEquals("特濃調製豆乳", result.lineItems[0].name)
        assertEquals(228, result.lineItems[0].amount)
        assertEquals("にんじん", result.lineItems[1].name)
        assertEquals(178, result.lineItems[1].amount)
        assertEquals("豆苗", result.lineItems[2].name)
        assertEquals(null, result.lineItems[2].amount)
        assertEquals("豚ひき肉", result.lineItems[3].name)
        assertEquals(532, result.lineItems[3].amount)
        assertEquals("鮮度たまご白10", result.lineItems[4].name)
        assertEquals(298, result.lineItems[4].amount)
        assertEquals("トマト", result.lineItems[5].name)
        assertEquals(128, result.lineItems[5].amount)

        assertTrue(result.debug.amountCorrections.any { it.contains("4298") && it.contains("298") })
        assertTrue(result.debug.amountCorrections.any { it.contains("4128") && it.contains("128") })
        assertTrue(result.lineItems.none { it.amount in setOf(499, 463, 11, 1463, 117, 1580) })
        assertTrue(
            result.debug.itemConfidence == OcrLineItemConfidence.MEDIUM ||
                result.debug.itemConfidence == OcrLineItemConfidence.HIGH
        )
    }

    private val summitWithPcBackgroundRaw = """
        NVIDIA
        GEFORCE GTX
        intel CORE
        Ctrl Shift Enter
        サミット 上北沢店
        2026年06月10日(水)15:10
        特濃調製豆乳
        にんじん
        豆苗
        豚ひき肉
        鮮度たまご白10
        トマト
        228
        178
        99
        532
        298
        128
        小計
        1,463
        外8%
        117
        合計
        1,580
        4298
        お買上点数 6点
    """.trimIndent()

    @Test
    fun extract_withPcBackgroundNoise_excludesFromCandidates() {
        val result = OcrExtractor.extract(summitWithPcBackgroundRaw)

        assertTrue(result.debug.productNameCandidates.none { it.contains("NVIDIA", ignoreCase = true) })
        assertTrue(result.debug.productNameCandidates.none { it.contains("GEFORCE", ignoreCase = true) })
        assertTrue(result.debug.productNameCandidates.none { it.contains("intel", ignoreCase = true) })
        assertTrue(result.debug.productNameCandidates.none { it.contains("CORE", ignoreCase = true) })
        assertTrue(result.debug.productNameCandidates.none { it.contains("Ctrl", ignoreCase = true) })
        assertTrue(result.debug.productNameCandidates.none { it.contains("Shift", ignoreCase = true) })
        assertTrue(result.debug.itemAmountCandidates.filterNotNull().none { it == 4298 })
        assertEquals(1580, result.totalAmount)
        assertEquals(6, result.lineItems.size)
    }

    @Test
    fun pickTotal_excludes4298Misread() {
        val lines = """
            合計
            4298
            1,580
            クレジット
            1,580
        """.trimIndent().lines()
        val classified = ReceiptAmountClassifier.classify(lines)
        val total = ReceiptAmountClassifier.pickTotal(classified, lines, 1463, 117)
        assertEquals(1580, total)
    }

    private val summitWith991Raw = """
        サニッ止 上北沢店
        2026年06月10日(水)15:10
        特濃調製豆乳
        にんじん
        豆苗
        豚ひき肉
        鮮度たまご白10
        トマト
        228
        178
        991
        532
        298
        128
        小計
        1,463
        外8%
        117
        合計
        1,580
        お買上点数 6点
    """.trimIndent()

    @Test
    fun extract_summitPerfectMatch_noUserWarning() {
        val result = OcrExtractor.extract(summitWithPcBackgroundRaw)

        assertEquals(OcrLineItemConfidence.HIGH, result.debug.itemConfidence)
        assertEquals(true, result.debug.subtotalMatched)
        assertNull(result.debug.itemsDisplayMessage)
        assertTrue(result.debug.pairingWarnings.isEmpty())
        assertEquals("text_split", result.debug.lineItemSource)
    }

    @Test
    fun extract_withCoordinateRejected_warningOnlyInDebug() {
        val visionLines = listOf(
            OcrVisionLine("特濃調製豆乳", OcrBoundingBox(80f, 100f, 420f, 150f), blockIndex = 0, lineIndex = 0),
            OcrVisionLine("228", OcrBoundingBox(850f, 100f, 960f, 150f), blockIndex = 0, lineIndex = 1)
        )
        val result = OcrExtractor.extract(summitWithPcBackgroundRaw, visionLines)

        assertEquals(OcrLineItemConfidence.HIGH, result.debug.itemConfidence)
        assertNull(result.debug.itemsDisplayMessage)
        assertTrue(result.debug.pairingWarnings.isEmpty())
        assertTrue(result.debug.debugWarnings.any { it.contains("座標解析") })
        assertEquals("text_split", result.debug.lineItemSource)
    }

    @Test
    fun extract_summitWith991_correctsTo99AndMatchesSubtotal() {
        val result = OcrExtractor.extract(summitWith991Raw)

        assertTrue(result.storeName.contains("サミット"))
        assertTrue(result.debug.productNameCandidates.none { it.contains("サニッ止") })
        assertTrue(result.debug.productNameCandidates.none { it.contains("サミット") })
        assertTrue(result.debug.itemAmountCandidates.filterNotNull().none { it == 991 })
        assertEquals(1463, result.subtotalAmount)
        assertEquals(6, result.lineItems.size)
        val amounts = result.lineItems.mapNotNull { it.amount }
        assertEquals(1463, amounts.sum())
        assertTrue(amounts.contains(99))
        assertTrue(
            result.debug.amountCorrections.any { it.contains("991") && it.contains("99") } ||
                result.debug.subtotalMatched == true
        )
    }

    @Test
    fun extract_summitStoreMisread_mapsStoreAndExcludesFromProducts() {
        val result = OcrExtractor.extract(
            """
            フサミット 上北沢店
            2026年06月10日(水)15:10
            特濃調製豆乳
            にんじん
            228
            178
            小計
            406
            """.trimIndent()
        )

        assertTrue(result.storeName.contains("サミット"))
        assertTrue(result.debug.productNameCandidates.none { it.contains("フサミット") })
    }

    @Test
    fun extract_subtotal1463_prefersExpectedAmountSet() {
        val result = OcrExtractor.extract(
            """
            サミット
            特濃調製豆乳
            にんじん
            豆苗
            豚ひき肉
            鮮度たまご白10
            トマト
            228
            178
            99
            532
            298
            128
            小計
            1,463
            外8%
            117
            合計
            1,580
            お買上点数 6点
            """.trimIndent()
        )

        assertEquals(1463, result.subtotalAmount)
        assertEquals(6, result.lineItems.size)
        assertEquals(1463, result.lineItems.mapNotNull { it.amount }.sum())
        assertEquals(true, result.debug.subtotalMatched)
    }

    @Test
    fun receiptLineParser_parsesSummitFormat() {
        val parsed = ReceiptLineParser.parse("1580軽 特濃調製豆乳 ¥228") { token ->
            OcrLineHeuristics.parseYenToken(token)
        }
        requireNotNull(parsed)
        assertEquals("1580", parsed.storeItemCode)
        assertEquals(ReceiptItemTaxType.REDUCED, parsed.taxType)
        assertEquals("特濃調製豆乳", parsed.nameRaw)
        assertEquals(228, parsed.amount)
    }

    private val summitScrambledNameOrderRaw = """
        サミット 上北沢店
        2026年06月10日(水)15:10
        にんじん
        豆苗
        特濃調製豆乳
        隊ひき肉
        鮮度たまご曲10
        トマト
        228
        178
        99
        532
        298
        128
        小計
        1,463
        外8%
        117
        合計
        1,580
        お買上点数 6点
    """.trimIndent()

    private val summitMisorderedTextNameOrderRaw = """
        サミット 上北沢店
        2026年06月10日(水)15:10
        特濃調製豆乳
        豆苗
        にんじん
        豚ひき肉
        鮮度たまご白10
        トマト
        228
        178
        99
        532
        298
        128
        小計
        1,463
        外8%
        117
        合計
        1,580
        お買上点数 6点
    """.trimIndent()

    @Test
    fun extract_misorderedTextNames_usesVisionTopOrderForNinjinAndMameko() {
        val result = OcrExtractor.extract(
            summitMisorderedTextNameOrderRaw,
            buildSummitSplitColumnVisionLines()
        )

        assertEquals("vision_y", result.debug.productNameOrderSource)
        assertEquals(true, result.debug.subtotalMatched)
        assertEquals(listOf(228, 178, 99, 532, 298, 128), result.lineItems.map { it.amount })
        assertEquals("特濃調製豆乳", result.lineItems[0].name)
        assertEquals("にんじん", result.lineItems[1].name)
        assertEquals(178, result.lineItems[1].amount)
        assertEquals("豆苗", result.lineItems[2].name)
        assertEquals(99, result.lineItems[2].amount)
    }

    @Test
    fun extract_scrambledTextNames_usesVisionYOrderWithTextAmounts() {
        val result = OcrExtractor.extract(
            summitScrambledNameOrderRaw,
            buildSummitSplitColumnVisionLines()
        )

        assertEquals("vision_y", result.debug.productNameOrderSource)
        assertEquals(6, result.lineItems.size)
        assertEquals(true, result.debug.subtotalMatched)
        assertEquals(listOf(228, 178, 99, 532, 298, 128), result.lineItems.map { it.amount })
        assertEquals("特濃調製豆乳", result.lineItems[0].name)
        assertEquals(228, result.lineItems[0].amount)
        assertEquals("にんじん", result.lineItems[1].name)
        assertEquals(178, result.lineItems[1].amount)
        assertEquals("豆苗", result.lineItems[2].name)
        assertEquals(99, result.lineItems[2].amount)
        assertEquals("豚ひき肉", result.lineItems[3].name)
        assertEquals(532, result.lineItems[3].amount)
        assertEquals("鮮度たまご白10", result.lineItems[4].name)
        assertEquals(298, result.lineItems[4].amount)
        assertEquals("トマト", result.lineItems[5].name)
        assertEquals(128, result.lineItems[5].amount)
    }

    @Test
    fun extract_scrambledTextNames_visionLowStillCorrectsNameOrder() {
        val result = OcrExtractor.extract(
            summitScrambledNameOrderRaw,
            buildSummitProductNameOnlyVisionLines()
        )

        assertEquals("vision_y", result.debug.productNameOrderSource)
        assertEquals(OcrLineItemConfidence.LOW, result.debug.coordinateConfidence)
        assertEquals(false, result.debug.coordinateAdopted)
        assertEquals("text_split", result.debug.lineItemSource)
        assertEquals(true, result.debug.subtotalMatched)
        assertEquals("特濃調製豆乳", result.lineItems[0].name)
        assertEquals("鮮度たまご白10", result.lineItems[4].name)
        assertEquals(listOf(228, 178, 99, 532, 298, 128), result.lineItems.map { it.amount })
    }

    private data class SummitVisionRow(
        val name: String,
        val amount: String
    )

    private val summitVisionRows = listOf(
        SummitVisionRow("特濃調製豆乳", "¥228"),
        SummitVisionRow("にんじん", "¥178"),
        SummitVisionRow("豆苗", "¥99"),
        SummitVisionRow("豚ひき肉", "¥532"),
        SummitVisionRow("鮮度たまご白10", "¥298"),
        SummitVisionRow("トマト", "¥128")
    )

    private fun buildSummitSplitColumnVisionLines(): List<OcrVisionLine> {
        val imageWidth = 1000f
        val y = 500f
        val rowHeight = 52f
        val lines = mutableListOf<OcrVisionLine>()
        var lineIndex = 0
        summitVisionRows.forEachIndexed { index, row ->
            val top = y + index * rowHeight
            val bottom = top + rowHeight - 6f
            lines.add(
                OcrVisionLine(
                    text = row.name,
                    boundingBox = OcrBoundingBox(80f, top, 420f, bottom),
                    blockIndex = 0,
                    lineIndex = lineIndex++
                )
            )
            lines.add(
                OcrVisionLine(
                    text = row.amount,
                    boundingBox = OcrBoundingBox(imageWidth - 150f, top, imageWidth - 40f, bottom),
                    blockIndex = 0,
                    lineIndex = lineIndex++
                )
            )
        }
        return lines
    }

    private fun buildSummitProductNameOnlyVisionLines(): List<OcrVisionLine> {
        val y = 500f
        val rowHeight = 52f
        return summitVisionRows.mapIndexed { index, row ->
            val top = y + index * rowHeight
            val bottom = top + rowHeight - 6f
            OcrVisionLine(
                text = row.name,
                boundingBox = OcrBoundingBox(80f, top, 420f, bottom),
                blockIndex = 0,
                lineIndex = index
            )
        }
    }
}
