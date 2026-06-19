package com.mttakao.resimemo.domain.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatsumotoKiyoshiReceiptOcrTest {

    private val hachimanyamaRaw = """
        マツモトキヨシ
        より良い品をより安く
        株式会社京王ストア
        親切なお店 八幡山駅前店
        電話番号 03-6379-6273
        いつもお買い上げ有難うございます
        またのお越しをお待ちしております
        店No: 4451
        レジNo: 0002
        2026年06月13日(土) 14時36分
        領収証
        400 クリニカADハブラシ ¥272
        クーポン値引 -30
        (クーポン値引後 ¥242)
        クーポン割引 10% -25
        423 Mトラミルコ12RS ¥393
        (08月限定ポイント対象商品)
        小計 2点 ¥610
        合計 ¥610
        (内、消費税等 ¥55)
        (10%対象 ¥610 税 ¥55)
        クレジット(他クレ) ¥610
        お釣り ¥0
        金種指定 クレジット
        会社名 ビザ/マスター1
        仕向先 2a996630000
        クレジット番号 408200XXXXXX6282
    """.trimIndent()

    private val misreadStoreRaw = hachimanyamaRaw
        .replace("マツモトキヨシ", "マツモトキヨシ")
        .replace("親切なお店 八幡山駅前店", "朝顔なお店 八幡山駅前店")

    @Test
    fun extract_matsumotoHachimanyama_parsesStoreDateTotalsAndItems() {
        val result = OcrExtractor.extract(hachimanyamaRaw)

        assertEquals("マツモトキヨシ 八幡山駅前店", result.storeName)
        assertNotNull(result.purchasedAt)
        assertTrue(result.dateDisplayText.orEmpty().contains("2026"))
        assertTrue(result.dateDisplayText.orEmpty().contains("14"))
        assertEquals(610, result.totalAmount)
        assertEquals(55, result.taxAmount)
        assertEquals(2, result.lineItems.size)
        assertEquals("クリニカADハブラシ", result.lineItems[0].name)
        assertEquals(217, result.lineItems[0].amount)
        assertEquals("Mトラミルコ12RS", result.lineItems[1].name)
        assertEquals(393, result.lineItems[1].amount)
        assertEquals(610, result.lineItems.sumOf { it.amount ?: 0 })
    }

    @Test
    fun extract_matsumotoHachimanyama_excludesMetadataFromLineItems() {
        val result = OcrExtractor.extract(hachimanyamaRaw)
        val names = result.lineItems.map { it.name }

        assertFalse(names.any { it.contains("京王ストア") })
        assertFalse(names.any { it.contains("クレジット") })
        assertFalse(names.any { it.contains("クーポン") })
        assertFalse(names.any { it.contains("レジ") })
        assertFalse(names.any { it.contains("店No") })
    }

    @Test
    fun extract_matsumotoMisreadKindStore_usesBrandAndBranch() {
        val result = OcrExtractor.extract(misreadStoreRaw)

        assertEquals("マツモトキヨシ 八幡山駅前店", result.storeName)
        assertFalse(result.storeName.contains("京王ストア"))
        assertEquals(2, result.lineItems.size)
        assertEquals(610, result.totalAmount)
    }

    @Test
    fun extract_matsumotoShapeWithoutBrandKeyword_detectsProfile() {
        val raw = hachimanyamaRaw.lines()
            .filterNot { it.trim() == "マツモトキヨシ" || it.trim() == "より良い品をより安く" }
            .joinToString("\n")

        val result = OcrExtractor.extract(raw)

        assertEquals("マツモトキヨシ 八幡山駅前店", result.storeName)
        assertEquals(610, result.totalAmount)
        assertEquals(2, result.lineItems.size)
    }

    @Test
    fun storeHeuristics_detectsMatsumotoBeforeKeioWhenBothKeywordsPresent() {
        val profile = StoreHeuristics.detectProfile(
            rawText = hachimanyamaRaw,
            lines = hachimanyamaRaw.lines().map { it.trim() }.filter { it.isNotBlank() }
        )
        assertEquals(StoreHeuristics.matsumotoKiyoshi.id, profile?.id)
    }

    private val hachimanyamaRealDeviceRaw = """
        マツモトキヨシ 八幡山駅前店
        より良い品をより安く
        電話番号 03-6379-6273
        店No: 4451
        レジNo: 0002
        2026年06月13日（土）
        14時6分
        領収証
        423MKラミルコ12RS ¥398
        小計 2点
        ¥610
        400クリニカADハブラシ272
        クーポン値引
        -30
        ¥242)
        クーポン割引
        -25
        ¥610
        ¥55
        クレジット（他クレ）
        ¥6104
        ¥55
        ¥610
        クジット番号
        408200XXXXXX6282
    """.trimIndent()

    @Test
    fun extract_matsumotoRealDeviceScrambledOcr_parsesTotalsItemsAndDiscounts() {
        val result = OcrExtractor.extract(hachimanyamaRealDeviceRaw)

        assertEquals("マツモトキヨシ 八幡山駅前店", result.storeName)
        assertEquals(610, result.totalAmount)
        assertEquals(55, result.taxAmount)
        assertEquals(2, result.lineItems.size)
        assertEquals(610, result.lineItems.sumOf { it.amount ?: 0 })

        val clinica = result.lineItems.first { it.name.contains("クリニカ") }
        val lamil = result.lineItems.first { it.name.contains("ラミルコ") }
        assertEquals("クリニカADハブラシ", clinica.name)
        assertEquals("400", clinica.storeItemCode)
        assertEquals(217, clinica.amount)
        assertEquals("MKラミルコ12RS", lamil.name)
        assertEquals("423", lamil.storeItemCode)
        assertEquals(393, lamil.amount)

        assertTrue(result.debug.matsumotoDetectedProductLines.any { it.contains("400クリニカ") })
        assertTrue(result.debug.matsumotoBareAmountAdoptions.any { it.contains("272") })
        assertTrue(result.debug.matsumotoExcludedTotalCandidates.any { it.contains("6104") })
        assertTrue(result.debug.matsumotoAmountCorrections.any { it.contains("393") })
        assertNotNull(result.debug.matsumotoTotalSource)
        assertEquals(result.totalAmount, result.lineItems.sumOf { it.amount ?: 0 })
    }

    @Test
    fun extract_matsumotoRealDeviceMkFirstWithCouponsAfterClinica_assignsDiscountsCorrectly() {
        val raw = """
            マツモトキヨシ 八幡山駅前店
            423MKラミルコ12RS ¥398
            400クリニカADハブラシ272
            クーポン値引
            -30
            ¥242)
            クーポン割引
            -25
            小計 2点
            ¥610
            ¥55
        """.trimIndent()

        val result = OcrExtractor.extract(raw)

        assertEquals(2, result.lineItems.size)
        assertEquals(610, result.lineItems.sumOf { it.amount ?: 0 })
        val clinica = result.lineItems.first { it.name.contains("クリニカ") }
        val lamil = result.lineItems.first { it.name.contains("ラミルコ") }
        assertEquals(217, clinica.amount)
        assertEquals(393, lamil.amount)
        assertEquals("400", clinica.storeItemCode)
        assertEquals("423", lamil.storeItemCode)
    }

    @Test
    fun extract_matsumotoRealDeviceMkNameOnly_recoversMissingItemFromTotalDeficit() {
        val raw = hachimanyamaRealDeviceRaw
            .replace("423MKラミルコ12RS ¥398", "423MKラミルコ12RS")

        val result = OcrExtractor.extract(raw)

        assertEquals(610, result.totalAmount)
        assertEquals(55, result.taxAmount)
        assertEquals(2, result.lineItems.size)
        assertEquals(610, result.lineItems.sumOf { it.amount ?: 0 })

        val clinica = result.lineItems.first { it.name.contains("クリニカ") }
        val lamil = result.lineItems.first { it.name.contains("ラミルコ") }
        assertEquals(217, clinica.amount)
        assertEquals(393, lamil.amount)
        assertTrue(result.debug.matsumotoRecoveredItems.any { it.contains("ラミルコ") })
        assertEquals(result.totalAmount, result.lineItems.sumOf { it.amount ?: 0 })
    }
}
