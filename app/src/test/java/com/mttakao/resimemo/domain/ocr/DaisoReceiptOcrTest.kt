package com.mttakao.resimemo.domain.ocr

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.domain.category.CategoryClassifier
import com.mttakao.resimemo.domain.category.CategoryIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DaisoReceiptOcrTest {

    private val daisoRaw = """
        DAISO
        だんぜん!ダイソー
        公式通販サイト
        ダイソー京王リトナード八幡山店
        2026年06月13日(土)14:31
        レジNo001
        領収証
        ダブルジップフリーザーバッグ ¥100外
        ダブルジップフリーザーバッグ ¥100外
        フローリングウェットシー ¥100外
        ドアストッパー（幅広タイ ¥100外
        小計 4点 ¥400
        10%税抜対象額 ¥400
        10%税額 ¥40
        合計 ¥440
        PayPay ¥440
    """.trimIndent()

    private val daisoRealDeviceSplitColumns = """
        DAISO
        だんぜん!ダイソー
        公式通販サイト
        ダイソー京王リトナード八幡山店
        2026年06月13日(土)14:31
        レジNo001
        領収証
        ダブルジップフリーザーバッグ
        ダブルジップフリーザーバッグ
        フローリングウェットシート
        ドアストッパー
        100外
        100外
        100外
        100外
        小計 4点 ¥400
        10%税抜対象額 ¥400
        10%税額 ¥40
        合計 ¥4440
        PayPay ¥440
    """.trimIndent()

    private val daisoRealDevicePartialSameLine = """
        DAISO
        ダイソー京王リトナード八幡山店
        2026年06月13日(土)14:31
        レジNo001
        領収証
        ダブルジップフリーザーバ ¥100外
        ダブルジップフリーザーバッグ
        フローリングウェットシート
        ドアストッパー
        100外
        100外
        100外
        小計 4点 ¥400
        10%税額 ¥40
        合計 ¥4,440
        PayPay ¥440
    """.trimIndent()

    /** 実物レシート写真相当: 商品名と ¥100外 が別行、合 計と ¥440 が別行 */
    private val daisoPhotoReceiptRaw = """
        だんぜん! ダイソー
        DAISO
        ダイソー 京王リトナード八幡山店
        TEL: 082-420-0100
        公式通販サイト「DAISOオンラインショップ」
        「ダイソーオンライン」で検索！
        ＜領 収 証＞
        2026年06月13日(土) 14:31
        レジ No. : 0004 責:99999992
        ダブルジップフリーザーバ
        ¥100外
        ダブルジップフリーザーバ
        ¥100外
        フローリングウェットシー
        ¥100外
        ドアストッパー（幅広タイ
        ¥100外
        小計 4点 ¥400
        10%税抜対象額 ¥400
        10%税額 ¥40
        合 計
        ¥440
        PayPay ¥440
        お釣り ¥0
        登録番号 T7240001022681
        だいそう
        LINEスタンプ
        ハッピープライス
        パラダイス楽曲
    """.trimIndent()

    @Test
    fun extract_daisoPhotoReceipt_truncatedNamesSplitAmounts() {
        val result = OcrExtractor.extract(daisoPhotoReceiptRaw)

        assertEquals("ダイソー 京王リトナード八幡山店", result.storeName)
        assertEquals(400, result.subtotalAmount)
        assertEquals(40, result.taxAmount)
        assertEquals(440, result.totalAmount)
        assertEquals(4, result.lineItems.size)
        assertEquals(400, result.lineItems.sumOf { it.amount ?: 0 })
        result.lineItems.forEach { assertEquals(100, it.amount) }
        assertTrue(result.lineItems.count { it.name.contains("ダブルジップ") } >= 2)
        assertTrue(result.lineItems.any { it.name.contains("フローリング") })
        assertTrue(result.lineItems.any { it.name.contains("ドアストッパー") })
        assertFalse(result.lineItems.any { it.name.contains("LINEスタンプ") })
        assertEquals(OcrLineItemConfidence.HIGH, result.debug.itemConfidence)
    }

    private val daisoRealDeviceDebugRaw = """
        ダイソー 京王リトナード八幡山店
        2026年06月13日(土) 14:31
        レジ No. : 0004
        ダブルジップフリーザーバ ¥100外外
        ダブルジップフリーザーバ¥100外
        ¥100外
        フローリングウェットシー
        ドアストッパー（幅広タイ
        小計
        4点
        10%税額
        40
        合計
        440
        PayPay
        440
    """.trimIndent()

    @Test
    fun extract_daisoRealDeviceDebug_malformedLinesAndSplitSummary() {
        val result = OcrExtractor.extract(daisoRealDeviceDebugRaw)

        assertEquals(440, result.totalAmount)
        assertEquals(40, result.taxAmount)
        assertEquals(400, result.subtotalAmount)
        assertEquals(4, result.lineItems.size)
        assertEquals(400, result.lineItems.sumOf { it.amount ?: 0 })
        result.lineItems.forEach { assertEquals(100, it.amount) }
        assertTrue(result.lineItems.count { it.name.contains("ダブルジップ") } >= 2)
        assertTrue(result.lineItems.any { it.name.contains("フローリング") })
        assertTrue(result.lineItems.any { it.name.contains("ドアストッパー") })
        assertEquals(OcrLineItemConfidence.HIGH, result.debug.itemConfidence)
    }

    @Test
    fun splitDaisoItemLine_malformedAmountSuffixes() {
        val profile = StoreHeuristics.daiso
        val split1 = OcrLineHeuristics.splitDaisoItemLine("ダブルジップフリーザーバ ¥100外外", profile)
        assertEquals("ダブルジップフリーザーバ", split1?.name)
        assertEquals(100, split1?.amount)

        val split2 = OcrLineHeuristics.splitDaisoItemLine("ダブルジップフリーザーバ¥100外", profile)
        assertEquals("ダブルジップフリーザーバ", split2?.name)
        assertEquals(100, split2?.amount)

        val split3 = OcrLineHeuristics.splitDaisoItemLine("¥100外", profile)
        assertEquals(null, split3?.name)
        assertEquals(100, split3?.amount)
    }

    @Test
    fun finalizeDaisoTotal_rejects4440When440Expected() {
        val total = ReceiptAmountClassifier.finalizeDaisoTotalCandidate(
            candidate = 4440,
            subtotal = 400,
            tax = 40,
            paymentAmount = 440,
            expectedTotal = 440
        )
        assertEquals(440, total)
    }

    @Test
    fun extract_daisoReceipt_parsesStoreDateAndTotals() {
        val result = OcrExtractor.extract(daisoRaw)

        assertEquals("ダイソー 京王リトナード八幡山店", result.storeName)
        assertNotNull(result.purchasedAt)
        assertTrue(result.dateDisplayText.orEmpty().contains("2026"))
        assertTrue(result.dateDisplayText.orEmpty().contains("14"))
        assertEquals(400, result.subtotalAmount)
        assertEquals(40, result.taxAmount)
        assertEquals(440, result.totalAmount)
    }

    @Test
    fun extract_daisoReceipt_parsesFourLineItems() {
        val result = OcrExtractor.extract(daisoRaw)

        assertEquals(4, result.lineItems.size)
        assertEquals(400, result.lineItems.sumOf { it.amount ?: 0 })
        result.lineItems.forEach { item ->
            assertEquals(100, item.amount)
        }
        assertTrue(result.lineItems.any { it.name.contains("ダブルジップフリーザーバッグ") })
        assertTrue(result.lineItems.any { it.name.contains("フローリングウェットシー") })
        assertTrue(result.lineItems.any { it.name.contains("ドアストッパー") })
    }

    @Test
    fun extract_daisoReceipt_excludesAdsFromLineItems() {
        val result = OcrExtractor.extract(daisoRaw)
        val names = result.lineItems.map { it.name }

        assertFalse(names.any { it.contains("だんぜん") })
        assertFalse(names.any { it.contains("公式通販") })
        assertFalse(names.any { it.contains("DAISO") })
        assertFalse(result.debug.productNameCandidates.any { it.contains("だんぜん") })
        assertFalse(result.debug.productNameCandidates.any { it.contains("公式通販") })
    }

    @Test
    fun extract_daisoReceipt_doesNotUseBranchOnlyStoreName() {
        val raw = """
            DAISO
            八幡山店
            2026年06月13日(土)14:31
            レジNo001
            ダブルジップフリーザーバッグ ¥100外
            小計 1点 ¥100
            合計 ¥110
        """.trimIndent()
        val result = OcrExtractor.extract(raw)

        assertFalse(result.storeName == "八幡山店")
        assertTrue(result.storeName.contains("ダイソー"))
    }

    @Test
    fun extract_daisoReceipt_fourItemsWithSubtotalMatchIsHighConfidence() {
        val result = OcrExtractor.extract(daisoRaw)

        assertEquals(OcrLineItemConfidence.HIGH, result.debug.itemConfidence)
    }

    @Test
    fun extract_daisoReceipt_doesNotMisreadTotalAs4440() {
        val raw = """
            ダイソー京王リトナード八幡山店
            ダブルジップフリーザーバッグ ¥100外
            ダブルジップフリーザーバッグ ¥100外
            フローリングウェットシー ¥100外
            ドアストッパー（幅広タイ ¥100外
            小計 4点 ¥400
            10%税額 ¥40
            合計 ¥4440
            PayPay ¥440
        """.trimIndent()
        val result = OcrExtractor.extract(raw)

        assertEquals(440, result.totalAmount)
    }

    @Test
    fun extract_daisoRealDevice_splitColumns_restoresFourItems() {
        val result = OcrExtractor.extract(daisoRealDeviceSplitColumns)

        assertEquals(400, result.subtotalAmount)
        assertEquals(40, result.taxAmount)
        assertEquals(440, result.totalAmount)
        assertEquals(4, result.lineItems.size)
        assertEquals(400, result.lineItems.sumOf { it.amount ?: 0 })
        result.lineItems.forEach { assertEquals(100, it.amount) }
        assertTrue(result.lineItems.count { it.name.contains("ダブルジップ") } >= 2)
        assertTrue(result.lineItems.any { it.name.contains("フローリング") })
        assertTrue(result.lineItems.any { it.name.contains("ドアストッパー") })
        assertEquals(OcrLineItemConfidence.HIGH, result.debug.itemConfidence)
    }

    @Test
    fun extract_daisoRealDevice_partialSameLine_restoresFourItemsAndRejects4440() {
        val result = OcrExtractor.extract(daisoRealDevicePartialSameLine)

        assertEquals(440, result.totalAmount)
        assertEquals(400, result.subtotalAmount)
        assertEquals(40, result.taxAmount)
        assertEquals(4, result.lineItems.size)
        assertEquals(400, result.lineItems.sumOf { it.amount ?: 0 })
    }

    @Test
    fun extract_daisoRealDevice_oneItemOnlyIsLowConfidence() {
        val raw = """
            ダイソー京王リトナード八幡山店
            レジNo001
            ダブルジップフリーザーバ ¥100外
            小計 4点 ¥400
            10%税額 ¥40
            合計 ¥4440
            PayPay ¥440
        """.trimIndent()
        val result = OcrExtractor.extract(raw)

        assertEquals(440, result.totalAmount)
        assertTrue(result.lineItems.size < 4)
        assertEquals(OcrLineItemConfidence.LOW, result.debug.itemConfidence)
    }

    @Test
    fun detectProfile_daisoFromFixture() {
        val lines = daisoRaw.lines()
        assertEquals(
            StoreHeuristics.daiso,
            StoreHeuristics.detectProfile(lines.joinToString("\n"), lines)
        )
    }

    @Test
    fun resolveDaisoStoreName_fromCombinedLine() {
        val resolved = StoreHeuristics.resolveDaisoStoreName(
            listOf("DAISO", "ダイソー京王リトナード八幡山店")
        )
        assertEquals("ダイソー 京王リトナード八幡山店", resolved)
    }

    @Test
    fun classify_daisoProducts() {
        val categories = seedDaisoCategories()
        val index = CategoryIndex(categories)

        val freezerBag = CategoryClassifier.classify(
            productName = "ダブルジップフリーザーバッグ",
            storeName = "ダイソー 京王リトナード八幡山店",
            index = index
        )
        assertNotNull(freezerBag)
        assertEquals("日用品 > 消耗品 > キッチン用品", index.pathLabel(freezerBag))

        val wetSheet = CategoryClassifier.classify(
            productName = "フローリングウェットシート",
            storeName = "ダイソー 京王リトナード八幡山店",
            index = index
        )
        assertNotNull(wetSheet)
        assertEquals("日用品 > 消耗品 > 掃除用品", index.pathLabel(wetSheet))

        val doorStopper = CategoryClassifier.classify(
            productName = "ドアストッパー",
            storeName = "ダイソー 京王リトナード八幡山店",
            index = index
        )
        assertNotNull(doorStopper)
        assertEquals("日用品 > 消耗品 > その他日用品", index.pathLabel(doorStopper))
    }

    private fun seedDaisoCategories(): List<CategoryEntity> = listOf(
        CategoryEntity(id = 1, name = "日用品", parentId = null, sortOrder = 0, isActive = true),
        CategoryEntity(id = 2, name = "消耗品", parentId = 1, sortOrder = 0, isActive = true),
        CategoryEntity(id = 3, name = "キッチン用品", parentId = 2, sortOrder = 0, isActive = true),
        CategoryEntity(id = 4, name = "掃除用品", parentId = 2, sortOrder = 1, isActive = true),
        CategoryEntity(id = 5, name = "その他日用品", parentId = 2, sortOrder = 2, isActive = true)
    )
}
