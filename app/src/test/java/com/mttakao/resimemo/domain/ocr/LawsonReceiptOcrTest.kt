package com.mttakao.resimemo.domain.ocr

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.domain.category.CategoryClassifier
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.receipt.ReceiptTotalCheckPattern
import com.mttakao.resimemo.domain.receipt.ReceiptTotalChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class LawsonReceiptOcrTest {

    private fun visionLine(
        text: String,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        lineIndex: Int
    ): OcrVisionLine =
        OcrVisionLine(
            text = text,
            boundingBox = OcrBoundingBox.fromRect(left, top, right, bottom),
            blockIndex = 0,
            lineIndex = lineIndex
        )

    /** 実機: 商品名左列・金額右列。OCR全文の金額順(270,297,390)はY順と異なる */
    private fun lawsonSplitColumnVisionLines(): List<OcrVisionLine> = listOf(
        visionLine("ピザロール MA&チーズ", 40, 400, 380, 428, 10),
        visionLine("270軽", 520, 398, 620, 426, 10),
        visionLine("MACHIアイスカフェラテ(メカ)", 40, 438, 380, 466, 11),
        visionLine("390軽", 520, 436, 620, 464, 11),
        visionLine("たまごサンド", 40, 476, 380, 504, 12),
        visionLine("297軽", 520, 474, 620, 502, 12)
    )

    private val lawsonRaw = """
        LAWSON
        横浜新山下三丁目店
        2026年 6月14日(日) 03:21
        レジ:#2 62154
        お客様控え
        ピザロール ハム&チーズ 270軽
        MACHIアイスカフェラテ(メガ) 390軽
        たまごサンド 297軽
        合計 ¥957
        (内)消費税等 ¥70
        8%対象 ¥957
        点数 3個
        軽印は軽減税率対象商品です
        ポイント会員ID
        買上金額 ¥957
        クレジット取扱合計 ¥957
        CL VISA
        会員No
        お取扱日
        支払方法
        承認番号
        処理通番
    """.trimIndent()

    private val lawsonWithAddressRaw = """
        LAWSON
        横浜新山下三丁目店
        神奈川県横浜市中区新山下3-1
        2026年 6月14日(日) 03:21
        レジ:#2 62154
        お客様控え
        ピザロール ハム&チーズ 270軽
        MACHIアイスカフェラテ(メガ) 390軽
        たまごサンド 297軽
        合計 ¥957
        (内)消費税等 ¥70
        8%対象 ¥957
        点数 3個
        買上金額 ¥957
        クレジット取扱合計 ¥957
        CL VISA
    """.trimIndent()

    /** 実機OCR: 商品名と金額が列分割、ノイズ行が混在、合計が「言士」に崩れているケース */
    private val lawsonRealDeviceSplitColumns = """
        横浜新山下三丁目店
        神奈川県横浜市中区新山下3-1
        2026年 6月14日(日) 03:21
        レジ:#2 62154
        貴:井上
        お客様控え
        ピザロール hA&チーズ
        MACHIアイスカフェラテ(メカ)
        たまごサンド
        270
        390
        297
        言士
        957
        (内)消費税等
        70
        (8%対象
        957
        点数
        3個
        利用可能ポイント
        2
        クレジット売上票
        買上金額
        957
        クレジット取扱合計
        957
        CL VISA
        会員No
        お取扱日
        支払方法
        承認番号
        処理通番
    """.trimIndent()

    @Test
    fun extract_lawsonRealDeviceSplitColumns_excludesNoiseAndPairsAmounts() {
        val result = OcrExtractor.extract(
            lawsonRealDeviceSplitColumns,
            visionLines = lawsonSplitColumnVisionLines()
        )

        assertEquals("ローソン 横浜新山下三丁目店", result.storeName)
        assertEquals(957, result.totalAmount)
        assertEquals(70, result.taxAmount)
        assertEquals(957, result.subtotalAmount)
        assertEquals(3, result.lineItems.size)
        assertEquals(957, result.lineItems.sumOf { it.amount ?: 0 })

        val pizza = result.lineItems.first { it.name.contains("ピザロール") }
        assertEquals(270, pizza.amount)
        assertEquals("ピザロール ハム&チーズ", pizza.name)

        val latte = result.lineItems.first { it.name.contains("MACHI") }
        assertEquals(390, latte.amount)
        assertTrue(latte.name.contains("メガ"))

        val sand = result.lineItems.first { it.name.contains("たまごサンド") }
        assertEquals(297, sand.amount)

        val names = result.lineItems.map { it.name }
        assertFalse(names.any { it.contains("神奈川") })
        assertFalse(names.any { it.contains("井上") })
        assertFalse(names.any { it.contains("レジ") })
        assertFalse(names.any { it.contains("クレジット") })
        assertFalse(names.any { it.contains("8%対象") })
        assertFalse(names.any { it.contains("ポイント") })

        val check = ReceiptTotalChecker.evaluate(
            itemSum = result.lineItems.sumOf { it.amount ?: 0 },
            itemCount = result.lineItems.size,
            taxAmount = result.taxAmount,
            totalAmount = result.totalAmount
        )
        assertEquals(ReceiptTotalCheckPattern.INTERNAL_TAX_OK, check.pattern)
        assertTrue(check.isOk)

        assertTrue(
            result.debug.itemConfidence == OcrLineItemConfidence.HIGH ||
                result.debug.itemConfidence == OcrLineItemConfidence.MEDIUM
        )
    }

    /** 実機OCR全文: LAW□N崩れ・店舗名古・列分割・合のみ・summary行ノイズ */
    private val lawsonRealDeviceOcrFull = """
        LAW□N
        横浜新山下三丁目古
        神奈川県横浜市中区新山下3-1
        2026年 6月14日(日) 03:21
        レジ:#2 62154
        貴:井上
        お客様控え
        ピザロール MA&チーズ
        MACHIアイスカフェラテ(メカ)
        たまごサンド
        270軽
        297軽
        390軽
        合
        ¥957
        (内)消費税等
        ¥70
        (8%対象
        ¥957
        点数
        3個
        利用可能ポイント
        2
        クレジット売上票
        買上金額
        ¥957
        クレジット取扱合計
        ¥957
        CL VISA
        会員NO
        お取扱日
        支払方法
        承認番号
        処理通番
        買上ポイント 4P
        軽印は軽減税率対象商品です
        ポイント会員ID
    """.trimIndent()

    /** 実機OCR: 会員ID8800ノイズ・座標失敗時のtext fallback */
    private val lawsonRealDeviceMemberId8800 = """
        LAW□N
        横浜新山下三丁目店
        神奈川県横浜市中区新山下3-1
        2026年 6月14日(日) 03:21
        レジ:#2 62154
        貴:井上
        お客様控え
        ピザロール A&チーズ
        MACHIアイスカフェラテ(メカ)
        たまごサンド
        270軽
        390軽
        297軽
        合
        ¥957)
        (内)消費税等
        ¥70)
        (8%対象
        ¥957
        点数
        3個
        利用可能ポイント
        2
        クレジット売上票
        買上金額
        ¥957
        クレジット取扱合計
        ¥957
        CL VISA
        会員NO
        お取扱日
        支払方法
        承認番号
        処理通番
        買上ポイント 4P
        11P
        0760616
        67863
        B750
        ポイント会員ID ********8800
        有効期限
        軽印は軽減税率対象商品です
    """.trimIndent()

    /** 実機OCR: レジ→レグ誤認識・62154→2154誤抽出 */
    private val lawsonRealDeviceRegMisread62154 = """
        LAWE□N
        横浜新山下三丁目店
        神奈川県横浜市中区新山下3-1
        2026年 6月14日(日) 03:21
        レグ:#2 62154
        貴:井上
        お客様控え
        ピザロール A&チーズ
        MACHIアイスカフェラテ(メカ)
        たまごサンド
        270軽
        390軽
        297軽
        合
        957
        ¥957)
        (内)消費税等
        ¥70)
        (8%対象
        ¥957
        点数
        3個
        利用可能ポイント
        2
        クレジット売上票
        買上金額
        ¥957
        クレジット取扱合計
        ¥957
        CL VISA
        会員NO
        お取扱日
        支払方法
        承認番号
        処理通番
        買上ポイント 4P
        11P
        0760616
        67863
        B750
        ポイント会員ID ********8800
        有効期限
        軽印は軽減税率対象商品です
    """.trimIndent()

    @Test
    fun extract_lawsonRealDeviceRegMisread62154_rejects2154AndParsesThreeItems() {
        val result = OcrExtractor.extract(lawsonRealDeviceRegMisread62154)

        assertEquals("ローソン 横浜新山下三丁目店", result.storeName)
        assertEquals(957, result.totalAmount)
        assertEquals(70, result.taxAmount)
        assertEquals(957, result.subtotalAmount)
        assertEquals(3, result.lineItems.size)
        assertEquals(957, result.lineItems.sumOf { it.amount ?: 0 })

        assertFalse(result.lineItems.any { it.name.contains("レグ") || it.name.contains("レジ") })
        assertNotEquals(2154, result.totalAmount)
        assertNotEquals(2154, result.lineItems.sumOf { it.amount ?: 0 })

        assertEquals(270, result.lineItems.first { it.name.contains("ピザロール") }.amount)
        assertEquals("ピザロール ハム&チーズ", result.lineItems.first { it.name.contains("ピザロール") }.name)
        assertEquals(390, result.lineItems.first { it.name.contains("MACHI") }.amount)
        assertEquals(297, result.lineItems.first { it.name.contains("たまごサンド") }.amount)

        assertTrue(result.debug.lawsonRejectedRegisterLines.any { it.contains("レグ") })
        assertTrue(result.debug.lawsonRejectedLongNumberAmounts.contains(2154))
        assertTrue(result.debug.lawsonLightTaxAmountCandidates.containsAll(listOf(270, 390, 297)))
        assertTrue(
            result.debug.lawsonTotalSource?.contains("itemSum") == true ||
                result.debug.lawsonTotalSource?.contains("合計") == true ||
                result.debug.lawsonTotalSource?.contains("買上") == true
        )

        val check = ReceiptTotalChecker.evaluate(
            itemSum = 957,
            itemCount = 3,
            taxAmount = 70,
            totalAmount = 957
        )
        assertEquals(ReceiptTotalCheckPattern.INTERNAL_TAX_OK, check.pattern)
        assertTrue(check.isOk)
        assertTrue(
            result.debug.itemConfidence == OcrLineItemConfidence.HIGH ||
                result.debug.itemConfidence == OcrLineItemConfidence.MEDIUM
        )
    }

    @Test
    fun extract_lawsonRealDeviceMemberId8800_textFallbackAndExcludes8800Total() {
        val result = OcrExtractor.extract(lawsonRealDeviceMemberId8800)

        assertEquals("ローソン 横浜新山下三丁目店", result.storeName)
        assertEquals(957, result.totalAmount)
        assertEquals(70, result.taxAmount)
        assertEquals(957, result.subtotalAmount)
        assertEquals(3, result.lineItems.size)
        assertEquals(957, result.lineItems.sumOf { it.amount ?: 0 })

        assertEquals(270, result.lineItems.first { it.name.contains("ピザロール") }.amount)
        assertEquals("ピザロール ハム&チーズ", result.lineItems.first { it.name.contains("ピザロール") }.name)
        assertEquals(390, result.lineItems.first { it.name.contains("MACHI") }.amount)
        assertTrue(result.lineItems.first { it.name.contains("MACHI") }.name.contains("メガ"))
        assertEquals(297, result.lineItems.first { it.name.contains("たまごサンド") }.amount)

        assertNotEquals(8800, result.totalAmount)
        assertTrue(result.debug.lawsonExcludedTotalCandidates.contains(8800))
        assertTrue(result.debug.lawsonTextFallbackAmounts.containsAll(listOf(270, 390, 297)))
        assertEquals(3, result.debug.lawsonTextFallbackItems.size)
        assertTrue(
            result.debug.lawsonTotalSource?.contains("itemSum") == true ||
                result.debug.lawsonTotalSource?.contains("合計") == true ||
                result.debug.lawsonTotalSource?.contains("買上") == true
        )

        val check = ReceiptTotalChecker.evaluate(
            itemSum = 957,
            itemCount = 3,
            taxAmount = 70,
            totalAmount = 957
        )
        assertEquals(ReceiptTotalCheckPattern.INTERNAL_TAX_OK, check.pattern)
        assertTrue(check.isOk)
    }

    @Test
    fun extract_lawsonRealDeviceOcrFull_coordinatePairingAndFallbackTotal() {
        val result = OcrExtractor.extract(
            lawsonRealDeviceOcrFull,
            visionLines = lawsonSplitColumnVisionLines()
        )

        assertEquals("ローソン 横浜新山下三丁目店", result.storeName)
        assertEquals(957, result.totalAmount)
        assertEquals(70, result.taxAmount)
        assertEquals(957, result.subtotalAmount)
        assertEquals(3, result.lineItems.size)
        assertEquals(957, result.lineItems.sumOf { it.amount ?: 0 })

        assertEquals(270, result.lineItems.first { it.name.contains("ピザロール") }.amount)
        assertEquals("ピザロール ハム&チーズ", result.lineItems.first { it.name.contains("ピザロール") }.name)
        assertEquals(390, result.lineItems.first { it.name.contains("MACHI") }.amount)
        assertTrue(result.lineItems.first { it.name.contains("MACHI") }.name.contains("メガ"))
        assertEquals(297, result.lineItems.first { it.name.contains("たまごサンド") }.amount)

        val names = result.lineItems.map { it.name }
        assertFalse(names.any { it.contains("神奈川") })
        assertFalse(names.any { it.contains("井上") })
        assertFalse(names.any { it.contains("会員") })
        assertFalse(names.any { it.contains("クレジット") })
        assertFalse(names.any { it.contains("消費税") })

        val check = ReceiptTotalChecker.evaluate(
            itemSum = 957,
            itemCount = 3,
            taxAmount = 70,
            totalAmount = 957
        )
        assertEquals(ReceiptTotalCheckPattern.INTERNAL_TAX_OK, check.pattern)
        assertTrue(check.isOk)
    }

    @Test
    fun detectLawsonProfile_lawsonBrandMisread() {
        assertTrue(StoreHeuristics.detectLawsonByReceiptShape(listOf("LAW□N", "お客様控え"), "LAW□N\nお客様控え"))
        assertTrue(OcrLineHeuristics.isLawsonBrandMisreadLine("LA WSON"))
        assertTrue(OcrLineHeuristics.isLawsonBrandMisreadLine("LAVVSON"))
    }

    @Test
    fun correctLawsonBranchName_fixesKoToTen() {
        assertEquals("横浜新山下三丁目店", OcrLineHeuristics.correctLawsonBranchName("横浜新山下三丁目古"))
    }

    @Test
    fun extract_lawsonReceipt_parsesStoreDateAndTotals() {
        val result = OcrExtractor.extract(lawsonRaw)

        assertEquals("ローソン 横浜新山下三丁目店", result.storeName)
        assertNotNull(result.purchasedAt)
        val cal = Calendar.getInstance(Locale.JAPAN).apply { timeInMillis = result.purchasedAt!! }
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(6, cal.get(Calendar.MONTH) + 1)
        assertEquals(14, cal.get(Calendar.DAY_OF_MONTH))
        assertTrue(result.dateDisplayText.orEmpty().contains("03:21") || result.dateDisplayText.orEmpty().contains("3:21"))
        assertEquals(957, result.subtotalAmount)
        assertEquals(70, result.taxAmount)
        assertEquals(957, result.totalAmount)
    }

    @Test
    fun extract_lawsonReceipt_parsesThreeLineItems() {
        val result = OcrExtractor.extract(lawsonRaw)

        assertEquals(3, result.lineItems.size)
        assertEquals(957, result.lineItems.sumOf { it.amount ?: 0 })

        val pizza = result.lineItems.first { it.name.contains("ピザロール") }
        assertEquals(270, pizza.amount)
        assertEquals("ピザロール ハム&チーズ", pizza.name)

        val latte = result.lineItems.first { it.name.contains("MACHI") || it.name.contains("カフェラテ") }
        assertEquals(390, latte.amount)

        val sand = result.lineItems.first { it.name.contains("たまごサンド") || it.name.contains("サンド") }
        assertEquals(297, sand.amount)

        val names = result.lineItems.map { it.name }
        assertFalse(names.any { it.contains("神奈川") })
        assertFalse(names.any { it.contains("VISA") })
        assertFalse(names.any { it.contains("会員") })
        assertFalse(names.any { it.contains("クレジット") })
    }

    @Test
    fun extract_lawsonReceipt_internalTaxTotalCheckOk() {
        val result = OcrExtractor.extract(lawsonRaw)
        val itemSum = result.lineItems.sumOf { it.amount ?: 0 }

        val check = ReceiptTotalChecker.evaluate(
            itemSum = itemSum,
            itemCount = result.lineItems.size,
            taxAmount = result.taxAmount,
            totalAmount = result.totalAmount
        )

        assertEquals(ReceiptTotalCheckPattern.INTERNAL_TAX_OK, check.pattern)
        assertTrue(check.isOk)
        assertEquals("明細合計 = 合計 と一致しています", check.message)
    }

    @Test
    fun extract_lawsonReceipt_confidenceHighOrMedium() {
        val result = OcrExtractor.extract(lawsonRaw)
        assertTrue(
            result.debug.itemConfidence == OcrLineItemConfidence.HIGH ||
                result.debug.itemConfidence == OcrLineItemConfidence.MEDIUM
        )
    }

    @Test
    fun extract_lawsonWithAddress_excludesAddressFromLineItems() {
        val result = OcrExtractor.extract(lawsonWithAddressRaw)

        assertEquals("ローソン 横浜新山下三丁目店", result.storeName)
        assertEquals(3, result.lineItems.size)
        assertFalse(result.lineItems.any { it.name.contains("神奈川") })
    }

    @Test
    fun splitLawsonItemLine_parsesAmountWithLightTaxMark() {
        val profile = StoreHeuristics.lawson
        val split1 = OcrLineHeuristics.splitLawsonItemLine("ピザロール ハム&チーズ 270軽", profile)
        assertEquals("ピザロール ハム&チーズ", split1?.name)
        assertEquals(270, split1?.amount)

        val split2 = OcrLineHeuristics.splitLawsonItemLine("MACHIアイスカフェラテ(メガ) ¥390 軽", profile)
        assertEquals(390, split2?.amount)
        assertNotNull(split2?.name)

        val split3 = OcrLineHeuristics.splitLawsonItemLine("たまごサンド 297軽", profile)
        assertEquals(297, split3?.amount)
    }

    @Test
    fun classify_lawsonProducts_mapsToFoodCategories() {
        val index = CategoryIndex(
            listOf(
                CategoryEntity(1, "食費", null, 0, true),
                CategoryEntity(2, "食材", 1, 0, true),
                CategoryEntity(3, "惣菜", 2, 0, true),
                CategoryEntity(4, "飲料", 2, 1, true)
            )
        )

        assertEquals(
            3L,
            CategoryClassifier.inferFromProductName("ピザロール ハム&チーズ", index)
        )
        assertEquals(
            4L,
            CategoryClassifier.inferFromProductName("MACHIアイスカフェラテ(メガ)", index)
        )
        assertEquals(
            3L,
            CategoryClassifier.inferFromProductName("たまごサンド", index)
        )
    }
}
