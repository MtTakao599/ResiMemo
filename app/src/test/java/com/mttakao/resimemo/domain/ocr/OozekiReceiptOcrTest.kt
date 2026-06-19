package com.mttakao.resimemo.domain.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OozekiReceiptOcrTest {

    private val oozekiRaw = """
        株式会社オオゼキ
        登録番号 T3010901002207
        八幡山店
        TEL: 03-5316-3188
        領収証
        ★ おいしい夏の贈り物! オオゼキのお中元ギフト ★
        お中元のご予約ははがき・折込の他
        店No: 000000027
        レジ No: 000208
        2026年 6月 7日 (日曜日) 14時09分
        000027208精算8
        レシートNo: 0786
        お会計券 #000304 R8317 14:09
        000027046 4 6
        ン# 0011 *ロースショウガヤキヨウ ¥615
        ン# 0012 若鶏ささみ ¥566
        ン# 0022 シンタマネギ ブクロ ¥259
        ン# 0042 オオゼキ ギュウニュウ1000 ¥418
        ( 2個 x @209 )
        ン# 0045 Mコクサンダ イズ キヌ3P ¥129
        小計
        ¥1,987
        外税額 8%
        ¥158
        買上点数
        6点
        合計
        ¥2,145
        (税率 8%対象額 ¥2,145)
        (内消費税等 8% ¥158)
        ICクレジット
        ¥2,145
        「#」は軽減税率対象商品です。
    """.trimIndent()

    private val oozekiRealDevice = """
        株式会社オオゼキ
        八幡山店
        特別価格でGETできます!
        シールを集めて手に入れよう
        人気のンジパンやミキサー
        特許取得のフライパンなど
        ドブトの準絡備はお早めにどうぞ!
        店No: 000000027
        レジ No: 000208
        2026年 6月 7日 (日曜日) 14時09分
        ソ井#0011 *ローズショウガヤキヨウ ¥615
        ソ#0012 若楽鶏ささみ ¥566
        ン# 0022 ジンタマネギフクロ ¥259
        ン# 0042 オオゼキキコウニュウ1000 ¥418
        ( 2個 x @209 )
        ン# 0045 Mコクサンダイズキヌ3P ¥129
        小試。
        (税8%文対象額
        小計
        ¥1,987
        外税額 8%
        ¥158
        買上点数
        6点
        合計
        ¥2,145
        ICクレジット
        ¥2,145
    """.trimIndent()

    private val oozekiRealDeviceZoomed = """
        株式会社オオゼキ
        八幡山店
        特別価格でGETできます!
        シールを集めて手に入れよう
        2026年 6月 7日 (日曜日) 14時09分
        ソ井#0011 *ローズショウガヤキヨウ ¥615
        ソ井#0012 若鶏ささみ ¥566
        ソ井#0022 シンタマネギ フクロ ¥259
        ソ井#0042 オオゼキ ギュウニュウ1000 ¥418
        ( 2個 x @209 )
        ソ井#0045 Mコクサンダ イズ キヌ3P ¥129
        小計
        ¥1,987
        外税額 8%
        ¥158
        買上点数
        6点
        合計
        ¥2,145
        ICクレジット
        ¥2,145
    """.trimIndent()

    @Test
    fun extract_oozekiReceipt_parsesStoreDateAndTotals() {
        val result = OcrExtractor.extract(oozekiRaw)

        assertTrue(result.storeName.contains("オオゼキ"))
        assertTrue(result.storeName.contains("八幡山店"))
        assertNotNull(result.purchasedAt)
        assertTrue(result.dateDisplayText.orEmpty().contains("2026"))
        assertEquals(1987, result.subtotalAmount)
        assertEquals(158, result.taxAmount)
        assertEquals(2145, result.totalAmount)
    }

    @Test
    fun extract_oozekiReceipt_parsesFiveLineItemsMatchingSubtotal() {
        val result = OcrExtractor.extract(oozekiRaw)

        assertEquals(5, result.lineItems.size)
        assertEquals(1987, result.lineItems.mapNotNull { it.amount }.sum())
        assertEquals(true, result.debug.subtotalMatched)
        assertEquals(listOf(615, 566, 259, 418, 129), result.lineItems.map { it.amount })
    }

    @Test
    fun extract_oozekiReceipt_excludesCampaignAndMetadataFromProductNames() {
        val result = OcrExtractor.extract(oozekiRaw)

        assertTrue(result.debug.productNameCandidates.none { it.contains("お中元") })
        assertTrue(result.debug.productNameCandidates.none { it.contains("ギフト") })
        assertTrue(result.debug.productNameCandidates.none { it.contains("株式会社") })
        assertTrue(result.debug.productNameCandidates.none { it.contains("登録番号") })
        assertTrue(result.debug.productNameCandidates.none { it.contains("レジ") })
    }

    @Test
    fun extract_oozekiReceipt_doesNotAdoptQuantityUnitPriceAsItemAmount() {
        val result = OcrExtractor.extract(oozekiRaw)

        assertFalse(result.debug.itemAmountCandidates.filterNotNull().contains(209))
        assertFalse(result.lineItems.mapNotNull { it.amount }.contains(209))
    }

    @Test
    fun extract_oozekiReceipt_excludesPhoneAndRegisterNumbersFromItemAmounts() {
        val result = OcrExtractor.extract(oozekiRaw)

        assertFalse(result.debug.itemAmountCandidates.filterNotNull().contains(3188))
        assertFalse(result.debug.itemAmountCandidates.filterNotNull().contains(208))
        assertFalse(result.debug.itemAmountCandidates.filterNotNull().contains(786))
    }

    @Test
    fun extract_oozekiReceipt_parsesHashCodeProductLines() {
        val result = OcrExtractor.extract(oozekiRaw)

        val pork = result.lineItems.first { it.name.contains("ロース") }
        assertEquals("0011", pork.storeItemCode)
        assertEquals(615, pork.amount)
        val milk = result.lineItems.first { it.name.contains("ギュウニュウ") }
        assertEquals("0042", milk.storeItemCode)
        assertEquals(418, milk.amount)
    }

    @Test
    fun score_oozekiReceipt_doesNotUseSummitExpectedAmountBonus() {
        val result = OcrExtractor.extract(oozekiRaw)
        val quality = OcrResultQualityScorer.scoreDetailed(result)

        assertFalse(quality.positives.any { it.contains("期待金額セット") })
        assertFalse(quality.positives.any { it.contains("合計1580") })
        assertFalse(quality.positives.any { it.contains("小計1463") })
    }

    @Test
    fun receiptLineParser_parsesOozekiHashCodeLine() {
        val profile = StoreHeuristics.oozeki
        val parsed = ReceiptLineParser.parse("ン# 0011 *ロースショウガヤキヨウ ¥615", {
            OcrLineHeuristics.parseYenToken(it)
        }, profile)
        requireNotNull(parsed)
        assertEquals("0011", parsed.storeItemCode)
        assertEquals("ロースショウガヤキヨウ", parsed.nameRaw)
        assertEquals(615, parsed.amount)
    }

    @Test
    fun extract_oozekiRealDevice_excludesCampaignBeforeFirstCodeLine() {
        val result = OcrExtractor.extract(oozekiRealDevice)

        val noise = listOf("特別価格", "GET", "シール", "集めて", "人気の", "ミキサー", "フライパン", "特許取得")
        noise.forEach { keyword ->
            assertTrue(
                "商品候補に $keyword が含まれています: ${result.debug.productNameCandidates}",
                result.debug.productNameCandidates.none { it.contains(keyword) }
            )
        }
    }

    @Test
    fun extract_oozekiRealDevice_excludesTaxTargetRows() {
        val result = OcrExtractor.extract(oozekiRealDevice)

        assertTrue(result.debug.productNameCandidates.none { it.contains("対象額") })
        assertTrue(result.debug.productNameCandidates.none { it.contains("税8") })
        assertTrue(result.debug.productNameCandidates.none { it.contains("小試") })
    }

    @Test
    fun extract_oozekiRealDevice_parsesNoisyCodePrefix() {
        val profile = StoreHeuristics.oozeki
        val parsed = ReceiptLineParser.parse("ソ井#0011 *和-スショウがヤキョウ ¥615", {
            OcrLineHeuristics.parseYenToken(it)
        }, profile)
        requireNotNull(parsed)
        assertEquals("0011", parsed.storeItemCode)
        assertEquals("ロースショウガヤキヨウ", parsed.nameRaw)
        assertEquals(615, parsed.amount)
    }

    @Test
    fun extract_oozekiRealDevice_matchesSubtotalWithFiveLinesSixItems() {
        val result = OcrExtractor.extract(oozekiRealDevice)

        assertEquals(5, result.lineItems.size)
        assertEquals(1987, result.lineItems.mapNotNull { it.amount }.sum())
        assertEquals(true, result.debug.subtotalMatched)
        assertEquals(1987, result.subtotalAmount)
        assertEquals(158, result.taxAmount)
        assertEquals(2145, result.totalAmount)
        assertEquals(OcrLineItemConfidence.HIGH, result.debug.itemConfidence)
        assertEquals(listOf(615, 566, 259, 418, 129), result.lineItems.map { it.amount })
    }

    @Test
    fun extract_oozekiRealDevice_keepsOozekiBrandProductName() {
        val result = OcrExtractor.extract(oozekiRealDevice)

        val milk = result.lineItems.first { it.storeItemCode == "0042" }
        assertTrue(milk.name.contains("オオゼキ"))
        assertTrue(milk.name.contains("ギュウニュウ"))
        assertEquals(418, milk.amount)
    }

    @Test
    fun extract_oozekiRealDevice_expectedDisplayNames() {
        val result = OcrExtractor.extract(oozekiRealDevice)

        assertEquals("ロースショウガヤキヨウ", result.lineItems[0].name)
        assertEquals("若鶏ささみ", result.lineItems[1].name)
        assertEquals("シンタマネギ フクロ", result.lineItems[2].name)
        assertEquals("オオゼキ ギュウニュウ1000", result.lineItems[3].name)
        assertEquals("Mコクサンダイズ キヌ3P", result.lineItems[4].name)
    }

    @Test
    fun oozekiRealDevice_zoomedReceipt_extractsFiveItems() {
        val result = OcrExtractor.extract(oozekiRealDeviceZoomed)

        assertEquals(5, result.lineItems.size)
        assertEquals(true, result.debug.subtotalMatched)
        assertEquals(OcrLineItemConfidence.HIGH, result.debug.itemConfidence)
        assertEquals(listOf(615, 566, 259, 418, 129), result.lineItems.map { it.amount })
        assertEquals("ロースショウガヤキヨウ", result.lineItems[0].name)
        assertEquals("若鶏ささみ", result.lineItems[1].name)
        assertEquals("シンタマネギ フクロ", result.lineItems[2].name)
        assertEquals("オオゼキ ギュウニュウ1000", result.lineItems[3].name)
        assertEquals("Mコクサンダイズ キヌ3P", result.lineItems[4].name)
        assertFalse(result.lineItems.mapNotNull { it.amount }.contains(209))
    }

    @Test
    fun oozeki_acceptsMkokusanDaIzuKinu3pSpacing() {
        val profile = StoreHeuristics.oozeki
        val parsed = ReceiptLineParser.parse("ソ井#0045 Mコクサンダ イズ キヌ3P ¥129", {
            OcrLineHeuristics.parseYenToken(it)
        }, profile)
        requireNotNull(parsed)
        assertEquals("0045", parsed.storeItemCode)
        assertEquals("Mコクサンダイズ キヌ3P", parsed.nameRaw)
        assertEquals(129, parsed.amount)

        val corrected = StoreHeuristics.correctOozekiProductName("Mコクサンダイズキヌ3P")
        assertEquals("Mコクサンダイズ キヌ3P", corrected)
    }

    @Test
    fun oozeki_wakadoriSasamiCanonicalName() {
        assertEquals(
            "若鶏ささみ",
            StoreHeuristics.correctOozekiProductName("若楽鶏ささみ")
        )

        val profile = StoreHeuristics.oozeki
        val parsed = ReceiptLineParser.parse("ソ#0012 若楽鶏ささみ ¥566", {
            OcrLineHeuristics.parseYenToken(it)
        }, profile)
        requireNotNull(parsed)
        assertEquals("若鶏ささみ", parsed.nameRaw)
    }

    @Test
    fun oozeki_correctsRoseToRosePorkName() {
        assertEquals(
            "ロースショウガヤキヨウ",
            StoreHeuristics.correctOozekiProductName("*ローズショウガヤキヨウ")
        )
        assertEquals(
            "ロースショウガヤキヨウ",
            StoreHeuristics.correctOozekiProductName("口ーズショウガヤキヨウ")
        )
        assertEquals(
            "ロースショウガヤキヨウ",
            StoreHeuristics.correctOozekiProductName("ローズショウガヤキヨウ")
        )
    }

    private val oozekiAmountsSplit = """
        株式会社オオゼキ
        八幡山店
        2026年 6月 7日 (日曜日) 14時09分
        和-スショウがヤキヨウ
        615
        若鶏ささみ
        566
        シンタマネギフク加
        259
        井0042 社抹コウーユウ1000
        418
        ( 2個 x @209 )
        井0045 Mコクサンダイズズキヌ3P
        129
        小計
        ¥1,987
        外税額 8%
        ¥158
        買上点数
        6点
        合計
        ¥2,145
    """.trimIndent()

    @Test
    fun oozekiRealDevice_amountsMissing_pairsByYOrder() {
        val result = OcrExtractor.extract(oozekiAmountsSplit)

        assertEquals(5, result.lineItems.size)
        assertEquals(true, result.debug.subtotalMatched)
        assertEquals(OcrLineItemConfidence.HIGH, result.debug.itemConfidence)
        assertEquals(listOf(615, 566, 259, 418, 129), result.lineItems.map { it.amount })
        assertFalse(result.lineItems.mapNotNull { it.amount }.contains(209))
    }

    @Test
    fun oozeki_correctsRealDeviceMisreadProductNames() {
        assertEquals("ロースショウガヤキヨウ", StoreHeuristics.correctOozekiProductName("和-スショウがヤキヨウ"))
        assertEquals("シンタマネギ フクロ", StoreHeuristics.correctOozekiProductName("シンタマネギフク加"))
        assertEquals("オオゼキ ギュウニュウ1000", StoreHeuristics.correctOozekiProductName("社抹コウーユウ1000"))
        assertEquals("Mコクサンダイズ キヌ3P", StoreHeuristics.correctOozekiProductName("Mコクサンダイズズキヌ3P"))

        val result = OcrExtractor.extract(oozekiAmountsSplit)
        assertEquals("ロースショウガヤキヨウ", result.lineItems[0].name)
        assertEquals("若鶏ささみ", result.lineItems[1].name)
        assertEquals("シンタマネギ フクロ", result.lineItems[2].name)
        assertEquals("オオゼキ ギュウニュウ1000", result.lineItems[3].name)
        assertEquals("Mコクサンダイズ キヌ3P", result.lineItems[4].name)
    }

    private val oozekiAmountsSplitWithDenTensu = """
        株式会社オオゼキ
        八幡山店
        2026年6月7日（曜日）14時09分
        和-スショウがヤキヨウ
        615
        若鶏ささみ
        566
        シンタマネギフク加
        259
        井0042 オオゼキギュウニュウ1000
        418
        ( 2個 x @209 )
        井0045 Mコクサンダイズキヌ3P
        129
        電上点数
        6点
        小計
        ¥1,987
        外税額 8%
        ¥158
        買上点数
        6点
        合計
        ¥2,145
    """.trimIndent()

    @Test
    fun oozeki_excludesMisreadPurchasePointAsItem() {
        val result = OcrExtractor.extract(oozekiAmountsSplitWithDenTensu)

        assertEquals(5, result.lineItems.size)
        assertTrue(result.debug.productNameCandidates.none { it.contains("電上点数") })
        assertEquals("Mコクサンダイズ キヌ3P", result.lineItems[4].name)
        assertEquals(129, result.lineItems[4].amount)
        assertEquals(listOf(615, 566, 259, 418, 129), result.lineItems.map { it.amount })
        assertEquals(true, result.debug.subtotalMatched)
    }

    @Test
    fun oozeki_correctsShintamanegiFukuKa() {
        assertEquals("シンタマネギ フクロ", StoreHeuristics.correctOozekiProductName("シンタマネギフク加"))
        assertEquals("シンタマネギ フクロ", StoreHeuristics.correctOozekiProductName("シンタマネギフク力"))
        assertEquals("シンタマネギ フクロ", StoreHeuristics.correctOozekiProductName("シンタマネギブク加"))
        assertEquals("シンタマネギ フクロ", StoreHeuristics.correctOozekiProductName("ジンタマネギフク加"))
    }

    @Test
    fun oozeki_pairsLastIsolatedAmountToLastProduct() {
        val result = OcrExtractor.extract(oozekiAmountsSplit)

        assertEquals(5, result.lineItems.size)
        assertEquals(129, result.lineItems[4].amount)
        assertEquals("Mコクサンダイズ キヌ3P", result.lineItems[4].name)
    }

    @Test
    fun oozeki_complementsWeekdayFromDate() {
        val result = OcrExtractor.extract(oozekiAmountsSplitWithDenTensu)

        assertEquals("2026年6月7日（日曜日）14時09分", result.dateDisplayText)
    }

    private val oozekiRealDeviceGougenkei = """
        株式会社オオゼキ
        八幡山店
        2026年6月7日（曜日）14時09分
        ソ#0011 ロースショウガヤキヨウ
        615
        ソ#0012 若鶏ささみ
        566
        ン#0022 シンタマネギフク加
        259
        井0042 オオゼキギュウニュウ1000
        418
        ( 2個 x @209 )
        井0045 Mコクサンダイズキヌ3P
        129
        合言計
        158
        ット
        (内)消費税等
        小計
        1987
        外税額 8%
        158
        買上点数
        6点
        合計
        2145
        ICクレジット
        2145
    """.trimIndent()

    @Test
    fun oozeki_doesNotUseItemAmountAsTax() {
        val result = OcrExtractor.extract(oozekiRealDeviceGougenkei)

        assertEquals(158, result.taxAmount)
        assertFalse("615 should not be tax", result.taxAmount == 615)
    }

    @Test
    fun oozeki_excludesGougenkeiAsItem() {
        val result = OcrExtractor.extract(oozekiRealDeviceGougenkei)

        assertTrue(result.debug.productNameCandidates.none { it.contains("合言計") })
        assertTrue(result.lineItems.none { it.name.contains("合言計") })
        assertEquals(129, result.lineItems[4].amount)
    }

    @Test
    fun oozeki_excludesFooterTaxAndPaymentRows() {
        val result = OcrExtractor.extract(oozekiRealDeviceGougenkei)
        val names = result.debug.productNameCandidates

        assertTrue(names.none { it.contains("ット") })
        assertTrue(names.none { it.contains("消費税") })
        assertTrue(names.none { it.contains("合言計") })
        assertTrue(names.none { it.contains("ICクレジット") })
    }

    @Test
    fun oozeki_pairs129ToLastItem() {
        val result = OcrExtractor.extract(oozekiRealDeviceGougenkei)

        assertEquals("Mコクサンダイズ キヌ3P", result.lineItems[4].name)
        assertEquals(129, result.lineItems[4].amount)
        assertEquals(listOf(615, 566, 259, 418, 129), result.lineItems.map { it.amount })
    }

    @Test
    fun oozeki_extractsHeaderSummaryFromFullText() {
        val result = OcrExtractor.extract(oozekiRealDeviceGougenkei)

        assertTrue(result.storeName.contains("オオゼキ"))
        assertTrue(result.storeName.contains("八幡山店"))
        assertEquals("2026年6月7日（日曜日）14時09分", result.dateDisplayText)
        assertEquals(1987, result.subtotalAmount)
        assertEquals(158, result.taxAmount)
        assertEquals(2145, result.totalAmount)
    }

    private val oozekiTwoCodeLines42145 = """
        株式会社オオゼキ
        八幡山店
        2026年6月7日（曜日）14時09分
        和-スショウがヤキヨウ
        615
        ソ#0012 若鶏ささみ
        566
        シンタマネギフク
        259
        井0042 オオゼキギュウニュウ1000
        418
        ( 2個 x @209 )
        井0045 Mコクサンダイズキヌ3P
        129
        小計
        1987
        外税額 8%
        158
        合計
        42145
        ICクレジット
        2145
    """.trimIndent()

    private val oozekiOnlyTwoCodeLinesInline = """
        株式会社オオゼキ
        八幡山店
        2026年6月7日（曜日）14時09分
        615
        566
        259
        418
        129
        和-スショウがヤキヨウ
        ソ#0012 若鶏ささみ
        シンタマネギフク
        ン#0022 シンタマネギフク
        オオゼキギュウニュウ1000
        Mコクサンダイズキヌ3P
        小計
        1987
        外税額 8%
        158
        合計
        42145
    """.trimIndent()

    @Test
    fun oozeki_corrects42145To2145WhenSubtotalAndTaxMatch() {
        assertEquals(2145, ReceiptAmountClassifier.correctTotalMisread(42145, 2145))
        assertEquals(2145, ReceiptAmountClassifier.correctTotalMisread(21450, 2145))

        val result = OcrExtractor.extract(oozekiTwoCodeLines42145)
        assertEquals(2145, result.totalAmount)
    }

    @Test
    fun oozeki_doesNotFinalizeWithOnlyTwoCodeLines() {
        val result = OcrExtractor.extract(oozekiOnlyTwoCodeLinesInline)

        assertTrue("2件だけで確定しない", result.lineItems.size > 2)
        assertEquals(5, result.lineItems.size)
        assertEquals(1987, result.lineItems.mapNotNull { it.amount }.sum())
        assertEquals(true, result.debug.subtotalMatched)
    }

    @Test
    fun oozeki_fallsBackToZoneProductsWhenCodeLinesLessThanFive() {
        val result = OcrExtractor.extract(oozekiTwoCodeLines42145)

        assertEquals(5, result.lineItems.size)
        assertEquals("ロースショウガヤキヨウ", result.lineItems[0].name)
        assertEquals("若鶏ささみ", result.lineItems[1].name)
        assertEquals("シンタマネギ フクロ", result.lineItems[2].name)
    }

    @Test
    fun oozeki_restoresFirstItemRoseShogayakiWith615() {
        val result = OcrExtractor.extract(oozekiTwoCodeLines42145)

        assertEquals("ロースショウガヤキヨウ", result.lineItems[0].name)
        assertEquals(615, result.lineItems[0].amount)
        assertEquals("ロースショウガヤキヨウ", StoreHeuristics.correctOozekiProductName("口ースショウガヤキヨウ"))
    }

    @Test
    fun oozeki_pairsFiveAmountsByYOrderWhenSubtotalMatches() {
        val result = OcrExtractor.extract(oozekiTwoCodeLines42145)

        assertEquals(listOf(615, 566, 259, 418, 129), result.lineItems.map { it.amount })
        assertEquals(1987, result.subtotalAmount)
        assertEquals(158, result.taxAmount)
        assertEquals(2145, result.totalAmount)
        assertEquals(true, result.debug.subtotalMatched)
        assertEquals("Mコクサンダイズ キヌ3P", result.lineItems[4].name)
    }

    @Test
    fun oozeki_correctsRoseShogaHiraganaGa() {
        assertEquals("ロースショウガヤキヨウ", StoreHeuristics.correctOozekiProductName("ロースショウがヤキヨウ"))
        assertEquals("ロースショウガヤキヨウ", StoreHeuristics.correctOozekiProductName("ロースショウカヤキヨウ"))
        assertEquals("ロースショウガヤキヨウ", StoreHeuristics.correctOozekiProductName("ロースショウガヤキョウ"))
    }

    @Test
    fun oozeki_correctsShintamanegiFukuWithoutRo() {
        assertEquals("シンタマネギ フクロ", StoreHeuristics.correctOozekiProductName("シンタヤマネギフク"))
        assertEquals("シンタマネギ フクロ", StoreHeuristics.correctOozekiProductName("シンタマネギフク"))
        assertEquals("シンタマネギ フクロ", StoreHeuristics.correctOozekiProductName("シンタマネギフク加"))
        assertEquals("シンタマネギ フクロ", StoreHeuristics.correctOozekiProductName("シンタマネギブクロ"))
        assertEquals("シンタマネギ フクロ", StoreHeuristics.correctOozekiProductName("シンタマネギﾌクロ"))
    }

    @Test
    fun oozeki_correctsMkokusanDaisuCommaKinu3p() {
        assertEquals("Mコクサンダイズ キヌ3P", StoreHeuristics.correctOozekiProductName("Mコクサンダイス、キヌ3P"))
        assertEquals("Mコクサンダイズ キヌ3P", StoreHeuristics.correctOozekiProductName("Mコクサンダイス キヌ3P"))
        assertEquals("Mコクサンダイズ キヌ3P", StoreHeuristics.correctOozekiProductName("Mコクサンダイズ、キヌ3P"))
        assertEquals("Mコクサンダイズ キヌ3P", StoreHeuristics.correctOozekiProductName("Mコクサンダイズキヌ3P"))
    }

    private val oozekiRealDeviceFinalDisplay = """
        株式会社オオゼキ
        八幡山店
        2026年6月7日（日日）14時09分
        ソ#0011 ロースショウガヤキヨウ
        615
        ソ#0012 若鶏ささみ
        566
        ン#0022 シンタマネギフク
        259
        井0042 オオゼキ ギュウニュウ1000
        418
        ( 2個 x @209 )
        井0045 Mコクサンダイス、キマ3P
        129
        小計
        1987
        外税額 8%
        158
        合計
        42145
        ICクレジット
        2145
    """.trimIndent()

    @Test
    fun oozeki_finalDisplay_correctsTotal42145To2145() {
        val result = OcrExtractor.extract(oozekiRealDeviceFinalDisplay)

        assertEquals(2145, result.totalAmount)
        assertEquals(158, result.taxAmount)
        assertEquals(1987, result.subtotalAmount)
    }

    @Test
    fun oozeki_finalDisplay_correctsNichinichiToSunday() {
        val result = OcrExtractor.extract(oozekiRealDeviceFinalDisplay)

        assertEquals("2026年6月7日（日曜日）14時09分", result.dateDisplayText)
    }

    @Test
    fun oozeki_finalDisplay_appliesProductNameNormalization() {
        val result = OcrExtractor.extract(oozekiRealDeviceFinalDisplay)

        assertEquals(5, result.lineItems.size)
        assertEquals("ロースショウガヤキヨウ", result.lineItems[0].name)
        assertEquals("若鶏ささみ", result.lineItems[1].name)
        assertEquals("シンタマネギ フクロ", result.lineItems[2].name)
        assertEquals("オオゼキ ギュウニュウ1000", result.lineItems[3].name)
        assertEquals("Mコクサンダイズ キヌ3P", result.lineItems[4].name)
    }

    private val oozekiRealDevicePartialFourItems = """
        株式会社オオゼキ
        八幡山店
        2026年6月7日（日日）14時09分
        ロースショウガヤキヨウ
        615
        若鶏ささみ
        566
        ジッマキフ加
        259
        オオゼキ ギュウニュウ1000
        418
        129
        小計
        1987
        外税額 8%
        158
        合計
        42145
        Mコクサンダイス、キマ3P
        ICクレジット
        2145
    """.trimIndent()

    @Test
    fun oozeki_doesNotUseTaxRate8AsTaxAmount() {
        val lines = listOf("外税額 8%", "158", "小計", "1987", "合計", "2145")
        val classified = ReceiptAmountClassifier.classify(lines)

        assertTrue(ReceiptAmountClassifier.isTaxRateAmount(8, "外税額 8%"))
        assertEquals(158, ReceiptAmountClassifier.pickTax(classified, lines, subtotal = 1987, total = 2145))
    }

    @Test
    fun oozeki_restoresTax158WhenTotal2145AndSubtotal1987() {
        val result = OcrExtractor.extract(oozekiRealDevicePartialFourItems)

        assertEquals(1987, result.subtotalAmount)
        assertEquals(158, result.taxAmount)
        assertEquals(2145, result.totalAmount)
    }

    @Test
    fun oozeki_doesNotComputeTotalFromPartialItemSumPlusTaxRate() {
        val result = OcrExtractor.extract(oozekiRealDevicePartialFourItems)

        assertNotEquals(1866, result.totalAmount)
        assertEquals(2145, result.totalAmount)
    }

    @Test
    fun oozeki_restoresMissingLastItem129() {
        val result = OcrExtractor.extract(oozekiRealDevicePartialFourItems)

        assertEquals(5, result.lineItems.size)
        val mkokusan = result.lineItems.first { it.amount == 129 }
        assertEquals("Mコクサンダイズ キヌ3P", mkokusan.name)
        assertEquals(1987, result.lineItems.mapNotNull { it.amount }.sum())
    }

    @Test
    fun oozeki_finalDisplayCorrectsJittamakiFukaToShintamanegiFukuro() {
        val result = OcrExtractor.extract(oozekiRealDevicePartialFourItems)

        assertEquals("シンタマネギ フクロ", result.lineItems.first { it.amount == 259 }.name)
        assertEquals("2026年6月7日（日曜日）14時09分", result.dateDisplayText)
    }

    private val oozekiRealDeviceNameNormalization = """
        株式会社オオゼキ
        八幡山店
        2026年6月7日（日曜日）14時09分
        ソ 0011*ロースショウガヤキヨウ
        615
        ソ#0012 若鶏ささみ
        566
        ジャキフク加
        259
        井0042 オオゼキ ギュウニュウ1000
        418
        井0045 Mコクサンダイズ キR3P
        129
        小計
        1987
        外税額 8%
        158
        合計
        2145
    """.trimIndent()

    @Test
    fun oozeki_finalDisplay_removesCodePrefixFromFirstItem() {
        assertEquals(
            "ロースショウガヤキヨウ",
            StoreHeuristics.normalizeFinalItemNameForStore(StoreHeuristics.oozeki, "ソ 0011*ロースショウガヤキヨウ", 615)
        )

        val result = OcrExtractor.extract(oozekiRealDeviceNameNormalization)
        assertEquals("ロースショウガヤキヨウ", result.lineItems[0].name)
    }

    @Test
    fun oozeki_finalDisplay_correctsJakiFukukaToShintamanegiFukuro() {
        assertEquals(
            "シンタマネギ フクロ",
            StoreHeuristics.normalizeFinalItemNameForStore(StoreHeuristics.oozeki, "ジャキフク加", 259)
        )

        val result = OcrExtractor.extract(oozekiRealDeviceNameNormalization)
        assertEquals("シンタマネギ フクロ", result.lineItems.first { it.amount == 259 }.name)
    }

    @Test
    fun oozeki_finalDisplay_correctsKokuSanDaizuKR3pToKinu3p() {
        assertEquals(
            "Mコクサンダイズ キヌ3P",
            StoreHeuristics.normalizeFinalItemNameForStore(StoreHeuristics.oozeki, "Mコクサンダイズ キR3P", 129)
        )

        val result = OcrExtractor.extract(oozekiRealDeviceNameNormalization)
        assertEquals("Mコクサンダイズ キヌ3P", result.lineItems.first { it.amount == 129 }.name)
    }
}
