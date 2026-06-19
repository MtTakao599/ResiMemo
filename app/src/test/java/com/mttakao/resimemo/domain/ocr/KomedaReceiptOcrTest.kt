package com.mttakao.resimemo.domain.ocr

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.domain.category.CategoryClassifier
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.receipt.ReceiptTotalChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KomedaReceiptOcrTest {

    private val idealRaw = """
        コメダ珈琲店
        コメダ珈琲店 調布仙川店
        登録番号: T6012401036112
        TEL: 03-6909-0727
        東京都調布市仙川町3-4-1
        2026/06/15 08:46
        担:00
        アイスミルクコーヒー ¥620
        9枚チケット値引 620 -¥620
        山食 玉子[1] ¥0
        ホットドッグ ¥540
        グラタン ¥1,020
        小計 4点 ¥1,560
        合計 ¥1,560
        (内)消費税等 ¥141
        (10%対象税込計 ¥1,560)
        (内)消費税等 ¥141
        ポイント支払 ¥100
        ハウスマネー支払 ¥1,460
        お釣 ¥0
    """.trimIndent()

    /** 実機OCR: 崩れた店名・チケット先行・[1]誤認・商品行欠落 */
    private val realDeviceFragmentRaw = """
        コメダ珈琲店
        コメダ鮮店調布仙店
        9枚チケット値引620
        山食 玉子[1] 1
        ホットドッグ 540
        グラタン 1020
        小計 4点 1560
        合 計 1560
        内消費税等 141
    """.trimIndent()

    /** コメダ文字が崩れてもチケット行で検出できること */
    private val garbledBrandOnlyRaw = """
        コメダ鮮店調布仙店
        9枚チケット 620
        山食 玉子[1] 1
        ホットドッグ 540
        グラタン 1020
        合 計 1560
        内消費税等 141
    """.trimIndent()

    /** 実機OCR相当: 店舗名+住所が明細化され、税額が商品金額に誤認されやすい並び */
    private val realDeviceRaw = """
        調布仙川店
        登録番号 T6012401036112
        TEL 03-6909-0727
        東京都調布市仙川町3-4-1
        2026/06/15 08:46
        コメダ珈琲店 調布仙川店 620
        東京都調布市仙川町3-4-1 620
        アイスミルクコーヒー 620
        9枚チケット値引620 -620
        山食 玉子[1] 0
        ホットドッグ 540
        グラタン 1020
        小計 4点 1560
        合 計 1560
        内消費税等 141
        10%対象税込計 1560
        ポイント支払 100
        ハウスマネー支払 1460
        お釣 0
    """.trimIndent()

    private val categoryIndex = CategoryIndex(
        listOf(
            CategoryEntity(id = 1, name = "外食", parentId = null, sortOrder = 0, isActive = true),
            CategoryEntity(id = 2, name = "外食", parentId = 1, sortOrder = 0, isActive = true),
            CategoryEntity(id = 3, name = "カフェ", parentId = 2, sortOrder = 0, isActive = true)
        )
    )

    @Test
    fun extract_komedaChofuSengawa_parsesStoreDateTotalsAndItems() {
        val result = OcrExtractor.extract(idealRaw)

        assertEquals("コメダ珈琲店 調布仙川店", result.storeName)
        assertNotNull(result.purchasedAt)
        assertTrue(result.dateDisplayText.orEmpty().contains("2026"))
        assertTrue(
            result.dateDisplayText.orEmpty().contains("08:46") ||
                result.dateDisplayText.orEmpty().contains("8:46")
        )
        assertEquals(1560, result.totalAmount)
        assertEquals(141, result.taxAmount)
        assertEquals(4, result.lineItems.size)
        assertEquals("アイスミルクコーヒー", result.lineItems[0].name)
        assertEquals(0, result.lineItems[0].amount)
        assertEquals("山食 玉子[1]", result.lineItems[1].name)
        assertEquals(0, result.lineItems[1].amount)
        assertEquals("ホットドッグ", result.lineItems[2].name)
        assertEquals(540, result.lineItems[2].amount)
        assertEquals("グラタン", result.lineItems[3].name)
        assertEquals(1020, result.lineItems[3].amount)
        assertEquals(1560, result.lineItems.sumOf { it.amount ?: 0 })
        assertEquals(true, result.debug.subtotalMatched)
    }

    @Test
    fun extract_komedaChofuSengawa_excludesMetadataAndTicketDiscountLine() {
        val result = OcrExtractor.extract(idealRaw)
        val names = result.lineItems.map { it.name }

        assertFalse(names.any { it.contains("チケット") })
        assertFalse(names.any { it.contains("東京都") })
        assertFalse(names.any { it.contains("登録番号") })
        assertFalse(names.any { it.contains("コメダ珈琲店 調布") })
        assertTrue(result.debug.komedaProfileDetected)
        assertTrue(result.debug.komedaAppliedTicketDiscounts.isNotEmpty())
    }

    @Test
    fun extract_komedaChofuSengawa_taxIsNotHotDogAmount() {
        val result = OcrExtractor.extract(idealRaw)

        assertEquals(141, result.taxAmount)
        assertNotEquals(540, result.taxAmount)
        assertTrue(result.debug.komedaExcludedTaxCandidates.any { it.contains("540") })
    }

    @Test
    fun extract_komedaRealDevice_scrambledOcr_recoversExpectedItems() {
        val result = OcrExtractor.extract(realDeviceRaw)

        assertEquals("コメダ珈琲店 調布仙川店", result.storeName)
        assertEquals(1560, result.totalAmount)
        assertEquals(141, result.taxAmount)
        assertEquals(4, result.lineItems.size)
        assertEquals(0, result.lineItems.first().amount)
        assertEquals(1560, result.lineItems.sumOf { it.amount ?: 0 })
        assertEquals(true, result.debug.subtotalMatched)
        assertEquals("komeda", result.debug.lineItemSource)
        assertEquals("komeda", result.debug.storeProfileId)
        assertTrue(result.debug.komedaProfileDetected)
    }

    @Test
    fun extract_komedaRealDeviceFragment_usesKomedaRoute_notGenericItems() {
        val result = OcrExtractor.extract(realDeviceFragmentRaw)

        assertEquals("komeda", result.debug.storeProfileId)
        assertEquals("komeda", result.debug.lineItemSource)
        assertTrue(result.debug.komedaProfileDetected)
        assertEquals("コメダ珈琲店 調布仙川店", result.storeName)
        assertEquals(1560, result.totalAmount)
        assertEquals(141, result.taxAmount)
        assertEquals(4, result.lineItems.size)
        assertFalse(result.lineItems.any { it.name.contains("チケット") })
        assertEquals(0, result.lineItems.first { it.name.contains("山食") }.amount)
        assertEquals(540, result.lineItems.first { it.name.contains("ホットドッグ") }.amount)
        assertEquals(1020, result.lineItems.first { it.name.contains("グラタン") }.amount)
        assertEquals(1560, result.lineItems.sumOf { it.amount ?: 0 })
    }

    @Test
    fun extract_komedaGarbledBrand_detectsProfileFromTicketLine() {
        val result = OcrExtractor.extract(garbledBrandOnlyRaw)

        assertTrue(result.debug.komedaProfileDetected)
        assertEquals("komeda", result.debug.storeProfileId)
        assertEquals("komeda", result.debug.lineItemSource)
        assertEquals("コメダ珈琲店 調布仙川店", result.storeName)
        assertFalse(result.lineItems.any { it.name.contains("チケット") })
        assertEquals(0, result.lineItems.first { it.name.contains("山食") }.amount)
    }

    /** 実機OCR: チケット→リット誤認、山食[ 11、金額のみ行 */
    private val realDeviceOcrGarbledRaw = """
        コメダ珈琲店 調布仙川店
        9枚リット値引 620
        山食 玉子[ 11
        540
        1,020
        合 計 1,560
        内消費税等 141
    """.trimIndent()

    /** 実機OCR TXT: 商品名/金額分離、住所・税対象行混入、¥141) 税額 */
    private val realDeviceTxtRaw = """
        コメダ珈琲店
        コメダ珈琲店 調布仙川店
        登録番号: T6012401036112
        TEL: 03-6909-0727
        東京都調布市仙川」34ー
        2026/06/15 08:46
        アイスミルクコーヒー
        9枚チケット値引620
        山食 玉子【11
        ホットドッグ
        グラタン
        小計 4点
        (内消費税等
        (10%対像税込計
        (内消費税等
        ポイント支払
        ハウスマネー支払、
        ¥540
        ¥1,020
        ¥1,560
        ¥1, 580
        41)
        41,560)
        ¥141)
        ¥100
        ¥1,460
    """.trimIndent()

    @Test
    fun extract_komedaRealDeviceTxt_separatedAmountsAndExclusions() {
        val result = OcrExtractor.extract(realDeviceTxtRaw)

        assertEquals("komeda", result.debug.storeProfileId)
        assertEquals("komeda", result.debug.lineItemSource)
        assertEquals(1560, result.totalAmount)
        assertEquals(141, result.taxAmount)
        assertEquals(4, result.lineItems.size)
        assertEquals(1560, result.lineItems.sumOf { it.amount ?: 0 })

        val names = result.lineItems.map { it.name }
        assertFalse(names.any { it.contains("東京都") || it.contains("仙川」") })
        assertFalse(names.any { it.contains("対像税込") || it.contains("税込計") })
        assertFalse(names.any { it.contains("チケット") || it.contains("値引") })

        assertEquals(0, result.lineItems.first { it.name.contains("アイスミルクコーヒー") }.amount)
        assertEquals("山食 玉子[1]", result.lineItems.first { it.name.contains("山食") }.name)
        assertEquals(0, result.lineItems.first { it.name.contains("山食") }.amount)
        assertEquals(540, result.lineItems.first { it.name.contains("ホットドッグ") }.amount)
        assertEquals(1020, result.lineItems.first { it.name.contains("グラタン") }.amount)

        val totalCheck = ReceiptTotalChecker.evaluate(
            itemSum = result.lineItems.sumOf { it.amount ?: 0 },
            itemCount = result.lineItems.size,
            taxAmount = result.taxAmount,
            totalAmount = result.totalAmount
        )
        assertTrue(totalCheck.isOk)
        assertTrue(OcrResultQualityScorer.isTotalCheckOk(result))
        assertTrue(result.debug.subtotalMatched == true)
    }

    @Test
    fun extract_komedaRealDeviceOcrGarbled_ritMisreadAndBracketEleven() {
        val result = OcrExtractor.extract(realDeviceOcrGarbledRaw)

        assertEquals("komeda", result.debug.storeProfileId)
        assertEquals("komeda", result.debug.lineItemSource)
        assertTrue(result.debug.komedaProfileDetected)
        assertEquals(1560, result.totalAmount)
        assertEquals(141, result.taxAmount)
        assertEquals(4, result.lineItems.size)
        assertFalse(result.lineItems.any { it.name.contains("リット") || it.name.contains("値引") })
        assertEquals(0, result.lineItems.first { it.name.contains("アイスミルクコーヒー") }.amount)
        assertEquals(0, result.lineItems.first { it.name.contains("山食") }.amount)
        assertEquals("山食 玉子[1]", result.lineItems.first { it.name.contains("山食") }.name)
        assertEquals(540, result.lineItems.first { it.name.contains("ホットドッグ") }.amount)
        assertEquals(1020, result.lineItems.first { it.name.contains("グラタン") }.amount)
        assertEquals(1560, result.lineItems.sumOf { it.amount ?: 0 })
        assertTrue(result.debug.komedaAppliedTicketDiscounts.isNotEmpty())
    }

    @Test
    fun extract_komedaTicketOcrGarbles_areNotFinalItems_andCoffeeBecomesZero() {
        val garbledTicketLines = listOf(
            "9枚クット",
            "9枚リット",
            "9枚ケット",
            "9枚チケ",
            "9枚クット620",
            "9枚リット値引",
            "9枚チケット値引620"
        )
        garbledTicketLines.forEach { ticketLine ->
            val raw = """
                コメダ珈琲店 調布仙川店
                アイスミルクコーヒー 620
                $ticketLine
                山食 玉子[1] 0
                ホットドッグ 540
                グラタン 1020
                合 計 1560
                内消費税等 141
            """.trimIndent()
            val result = OcrExtractor.extract(raw)
            assertEquals("failed for ticket line: $ticketLine", "komeda", result.debug.lineItemSource)
            assertFalse(
                "ticket line leaked into items: $ticketLine",
                result.lineItems.any {
                    it.name.contains("クット") ||
                        it.name.contains("リット") ||
                        it.name.contains("ケット") ||
                        it.name.contains("チケット") ||
                        it.name.contains("値引")
                }
            )
            val coffee = result.lineItems.firstOrNull { it.name.contains("アイスミルクコーヒー") }
            assertNotNull("coffee missing for: $ticketLine", coffee)
            assertEquals("coffee amount for: $ticketLine", 0, coffee!!.amount)
            assertTrue(
                "canonical ticket label missing for: $ticketLine",
                result.debug.komedaAppliedTicketDiscounts.any { it.contains("9枚チケット値引") }
            )
        }
    }

    @Test
    fun isTicketDiscountLine_acceptsKnownOcrGarbles() {
        val garbledLines = listOf(
            "9枚チケット値引",
            "9枚クット",
            "9枚リット",
            "9枚ケット",
            "9枚チケ",
            "9枚クット620",
            "9枚リット値引",
            "9枚チケット値引620"
        )
        garbledLines.forEach { line ->
            assertTrue("should detect ticket line: $line", KomedaLineItemExtractor.isTicketDiscountLine(line))
            assertEquals("9枚チケット値引", KomedaLineItemExtractor.canonicalTicketDiscountLabel(line))
        }
    }

    @Test
    fun isTicketDiscountLine_rejectsCorrectProductNames() {
        assertFalse(KomedaLineItemExtractor.isTicketDiscountLine("アイスミルクコーヒー 620"))
        assertFalse(KomedaLineItemExtractor.isTicketDiscountLine("ホットドッグ 540"))
        assertFalse(KomedaLineItemExtractor.isTicketDiscountLine("9枚コーヒーチケット"))
        assertTrue(KomedaLineItemExtractor.isCoffeeTicketProductLine("9枚コーヒーチケット"))
    }

    /** 実機OCR TXT: コーヒーチケット購入・複数チケット値引・金額分離 */
    private val realDeviceCoffeeTicketTxtRaw = """
        コメダ功非店調布仙川店
        <領収書>
        登録番号:T6012401036112
        TEL:03-6909-0727
        東京都調布市仙川町3-4-1
        2026/06/14 11:35
        アイスミルクコーヒー
        9枚チケット値直引1620
        山食 玉子【11
        メロンソーダ
        9枚チケット値引1600
        9枚コーヒーチケット
        小計 4点
        ロマ
        (内消費税等
        (10%対等税込計
        (内消費税等
        ハウスマネー支払
        お約
        担:00
        ¥620
        -¥620
        Y600
        -¥600
        4,500
        ¥4,500
        *4, 500
        4409)
        4,500)
        4409)
        4,500
        ¥0
    """.trimIndent()

    @Test
    fun extract_komedaRealDeviceTxt_coffeeTicketPurchase() {
        val result = OcrExtractor.extract(realDeviceCoffeeTicketTxtRaw)

        assertEquals("komeda", result.debug.storeProfileId)
        assertEquals("komeda", result.debug.lineItemSource)
        assertEquals("コメダ珈琲店 調布仙川店", result.storeName)
        assertTrue(result.dateDisplayText.orEmpty().contains("2026"))
        assertTrue(
            result.dateDisplayText.orEmpty().contains("11:35") ||
                result.dateDisplayText.orEmpty().contains("11：35")
        )
        assertEquals(4500, result.totalAmount)
        assertEquals(409, result.taxAmount)
        assertEquals(4, result.lineItems.size)
        assertEquals(4500, result.lineItems.sumOf { it.amount ?: 0 })

        val names = result.lineItems.map { it.name }
        assertFalse(names.any { it.contains("値引") || it.contains("値直引") })
        assertFalse(names.any { it.contains("ハウスマネー") || it.contains("お約") })
        assertTrue(names.any { it.contains("コーヒーチケット") && !it.contains("値引") })

        assertEquals(0, result.lineItems.first { it.name.contains("アイスミルクコーヒー") }.amount)
        assertEquals("山食 玉子[1]", result.lineItems.first { it.name.contains("山食") }.name)
        assertEquals(0, result.lineItems.first { it.name.contains("山食") }.amount)
        assertEquals(0, result.lineItems.first { it.name.contains("メロンソーダ") }.amount)
        assertEquals(4500, result.lineItems.first { it.name.contains("コーヒーチケット") }.amount)

        assertEquals(2, result.debug.komedaAppliedTicketDiscounts.size)
        assertTrue(result.debug.komedaAppliedTicketDiscounts.any { it.contains("アイスミルクコーヒー") && it.contains("620") })
        assertTrue(result.debug.komedaAppliedTicketDiscounts.any { it.contains("メロンソーダ") && it.contains("600") })

        val totalCheck = ReceiptTotalChecker.evaluate(
            itemSum = result.lineItems.sumOf { it.amount ?: 0 },
            itemCount = result.lineItems.size,
            taxAmount = result.taxAmount,
            totalAmount = result.totalAmount
        )
        assertTrue(totalCheck.isOk)
        assertTrue(OcrResultQualityScorer.isTotalCheckOk(result))
        assertTrue(result.debug.subtotalMatched == true)
    }

    @Test
    fun extract_komeda_totalCheckInternalTaxOk() {
        val result = OcrExtractor.extract(idealRaw)
        val check = ReceiptTotalChecker.evaluate(
            itemSum = result.lineItems.sumOf { it.amount ?: 0 },
            itemCount = result.lineItems.size,
            totalAmount = result.totalAmount,
            taxAmount = result.taxAmount
        )
        assertTrue(check.isOk)
    }

    @Test
    fun classify_komedaItems_useCafeCategory() {
        val store = "コメダ珈琲店 調布仙川店"
        listOf("アイスミルクコーヒー", "山食 玉子[1]", "ホットドッグ", "グラタン").forEach { name ->
            assertEquals(3L, CategoryClassifier.classify(name, store, categoryIndex))
        }
    }
}
