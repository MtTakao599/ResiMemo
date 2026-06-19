package com.mttakao.resimemo.domain.ocr

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.domain.category.CategoryClassifier
import com.mttakao.resimemo.domain.category.CategoryIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeioReceiptOcrTest {

    private val keioRaw = """
        京王ストア
        八幡山店
        登録番号 T4010001000000
        TEL 03-3328-0000
        2026年 6月13日 (金曜日) 14時41分
        レジ No: 001
        ※33 ブロッコリー ¥199
        小計
        ¥199
        外税 8%
        ¥15
        合計
        ¥214
        クレジット
        ¥214
        クレジット売上票
    """.trimIndent()

    private val keioSingleLineStore = """
        京王ストア八幡山店
        登録番号 T4010001000000
        TEL 03-3328-0000
        2026年 6月13日 (金曜日) 14時41分
        ※33 ブロッコリー ¥199
        小計 ¥199
        外税 8% ¥15
        合計 ¥214
        クレジット ¥214
    """.trimIndent()

    @Test
    fun extract_keioReceipt_parsesStoreDateAndTotals() {
        val result = OcrExtractor.extract(keioRaw)

        assertTrue(result.storeName.contains("京王ストア"))
        assertTrue(result.storeName.contains("八幡山店"))
        assertNotNull(result.purchasedAt)
        assertTrue(result.dateDisplayText.orEmpty().contains("2026"))
        assertTrue(result.dateDisplayText.orEmpty().contains("14"))
        assertEquals(199, result.subtotalAmount)
        assertEquals(15, result.taxAmount)
        assertEquals(214, result.totalAmount)
    }

    @Test
    fun extract_keioReceipt_parsesBroccoliLineItem() {
        val result = OcrExtractor.extract(keioRaw)

        assertEquals(1, result.lineItems.size)
        assertEquals("ブロッコリー", result.lineItems.single().name)
        assertEquals(199, result.lineItems.single().amount)
    }

    @Test
    fun extract_keioReceipt_excludesMetadataFromLineItems() {
        val result = OcrExtractor.extract(keioRaw)
        val names = result.lineItems.map { it.name }

        assertFalse(names.any { it.contains("登録番号") })
        assertFalse(names.any { it.contains("クレジット") })
        assertFalse(names.any { it.contains("TEL") })
        assertTrue(result.debug.productNameCandidates.none { it.contains("クレジット売上票") })
    }

    @Test
    fun extract_keioSingleLineStoreName() {
        val result = OcrExtractor.extract(keioSingleLineStore)

        assertEquals("京王ストア 八幡山店", result.storeName)
        assertEquals(1, result.lineItems.size)
        assertEquals("ブロッコリー", result.lineItems.single().name)
        assertEquals(199, result.lineItems.single().amount)
    }

    private val keioRealDeviceRaw = """
        京王ストア
        八幡山 店
        TEL 03-5316-3751
        領収証
        登録番号 T8013401001062
        パート・アルバイト募集!
        未経験の方・主婦（夫）・学生さん
        ブランクのある方でも大歓迎!!
        お気軽にお電話ください。
        2026年06月13日(土)14:41 レジ1003
        買No00000354
        ※33 ブロッコリー ¥199
        小計 ¥199
        (外8% 対象 ¥199)
        外8% ¥15
        (消費税等 ¥15)
        合計 ¥214
        クレジット ¥214
        お買上点数 1点
        クレジット売上票
        お客様控え
    """.trimIndent()

    @Test
    fun extract_keioRealDevice_excludesAdAndParsesBroccoli() {
        val result = OcrExtractor.extract(keioRealDeviceRaw)

        assertTrue(result.storeName.contains("京王ストア"))
        assertTrue(result.storeName.contains("八幡山"))
        assertEquals(199, result.subtotalAmount)
        assertEquals(15, result.taxAmount)
        assertEquals(214, result.totalAmount)

        assertEquals(1, result.lineItems.size)
        assertEquals("ブロッコリー", result.lineItems.single().name)
        assertEquals(199, result.lineItems.single().amount)
        assertEquals(199, result.lineItems.sumOf { it.amount ?: 0 })

        assertFalse(result.debug.productNameCandidates.any { it.contains("パート") })
        assertFalse(result.debug.productNameCandidates.any { it.contains("アルバイト") })
        assertFalse(result.lineItems.any { it.name.contains("パート") })
    }

    @Test
    fun extract_keioRealDevice_variantsWithoutYenSymbol() {
        val raw = """
            京王ストア 八幡山店
            買No00000354
            33 ブロッコリー 199
            小計 199
            外8% 15
            合計 214
        """.trimIndent()
        val result = OcrExtractor.extract(raw)

        assertEquals(1, result.lineItems.size)
        assertEquals("ブロッコリー", result.lineItems.single().name)
        assertEquals(199, result.lineItems.single().amount)
    }

    @Test
    fun extract_keioRealDevice_nameAmountOnlyBeforeSubtotal() {
        val raw = """
            京王ストア 八幡山店
            買No00000354
            ※33 ブロッコリー
            小計 ¥199
            合計 ¥214
        """.trimIndent()
        val result = OcrExtractor.extract(raw)

        assertEquals(1, result.lineItems.size)
        assertEquals("ブロッコリー", result.lineItems.single().name)
        assertEquals(199, result.lineItems.single().amount)
    }

    @Test
    fun extract_keioRealDevice_zeroItemSumIsLowConfidence() {
        val raw = """
            京王ストア 八幡山店
            買No00000354
            パート・アルバイト募集!
            小計 ¥199
            合計 ¥214
        """.trimIndent()
        val result = OcrExtractor.extract(raw)

        assertTrue(result.lineItems.isEmpty() || result.lineItems.sumOf { it.amount ?: 0 } == 0)
        assertEquals(OcrLineItemConfidence.LOW, result.debug.itemConfidence)
    }

    @Test
    fun extract_keioRealDevice_doesNotUseBranchNameAsProduct() {
        val raw = """
            京王ストア
            八幡山店
            TEL 03-5316-3751
            登録番号 T8013401001062
            2026年06月13日(土)14:41 レジ1003
            買No00000354
            ※33 ブロッコリー ¥199
            小計 ¥199
            外8% ¥15
            合計 ¥214
        """.trimIndent()
        val result = OcrExtractor.extract(raw)

        assertEquals("京王ストア 八幡山店", result.storeName)
        assertEquals(1, result.lineItems.size)
        assertEquals("ブロッコリー", result.lineItems.single().name)
        assertEquals(199, result.lineItems.single().amount)
        assertFalse(result.lineItems.any { it.name.contains("八幡山店") })
        assertFalse(result.lineItems.any { it.name.endsWith("店") })
    }

    @Test
    fun extract_keioRealDevice_branchLineWithoutProduct_isNotLineItem() {
        val raw = """
            京王ストア
            八幡山店
            買No00000354
            小計 ¥199
            合計 ¥214
        """.trimIndent()
        val result = OcrExtractor.extract(raw)

        assertFalse(result.lineItems.any { it.name.contains("八幡山") })
        assertTrue(result.lineItems.isEmpty() || result.lineItems.sumOf { it.amount ?: 0 } == 0)
    }

    @Test
    fun extract_keioRealDevice_nameOnlyBroccoliWithSeparateBranchLine() {
        val raw = """
            京王ストア
            八幡山 店
            買No00000354
            ※33 ブロッコリー
            小計 ¥199
            合計 ¥214
        """.trimIndent()
        val result = OcrExtractor.extract(raw)

        assertEquals(1, result.lineItems.size)
        assertEquals("ブロッコリー", result.lineItems.single().name)
        assertEquals(199, result.lineItems.single().amount)
    }

    @Test
    fun detectProfile_keioFromZeroItemFixture() {
        val lines = listOf(
            "京王ストア 八幡山店",
            "買No00000354",
            "パート・アルバイト募集!",
            "小計 ¥199",
            "合計 ¥214"
        )
        assertEquals(
            StoreHeuristics.keioStore,
            StoreHeuristics.detectProfile(lines.joinToString("\n"), lines)
        )
    }

    @Test
    fun classify_broccoli_asVegetableCategory() {
        val categories = seedCategories()
        val index = CategoryIndex(categories)
        listOf("ブロッコリー", "ﾌﾞﾛｯｺﾘｰ", "ブロツコリー").forEach { name ->
            val categoryId = CategoryClassifier.classify(
                productName = name,
                storeName = "京王ストア 八幡山店",
                index = index
            )
            assertNotNull("Expected category for $name", categoryId)
            assertEquals("食費 > 食材 > 野菜", index.pathLabel(categoryId))
        }
    }

    @Test
    fun extract_keioRealDevice_broccoliGetsVegetableCategory() {
        val extracted = OcrExtractor.extract(keioRealDeviceRaw)
        val categories = seedCategories()
        val index = CategoryIndex(categories)

        assertEquals(1, extracted.lineItems.size)
        assertEquals("ブロッコリー", extracted.lineItems.single().name)

        val categoryId = CategoryClassifier.classify(
            productName = extracted.lineItems.single().name,
            storeName = extracted.storeName,
            index = index
        )
        assertNotNull(categoryId)
        assertEquals("食費 > 食材 > 野菜", index.pathLabel(categoryId))
    }

    private fun seedCategories(): List<CategoryEntity> = listOf(
        CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true),
        CategoryEntity(id = 2, name = "食材", parentId = 1, sortOrder = 0, isActive = true),
        CategoryEntity(id = 3, name = "野菜", parentId = 2, sortOrder = 0, isActive = true)
    )
}
