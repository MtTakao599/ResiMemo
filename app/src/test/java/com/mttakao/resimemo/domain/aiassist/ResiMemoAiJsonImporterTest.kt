package com.mttakao.resimemo.domain.aiassist

import com.mttakao.resimemo.ui.screens.receipt.EditableLineItem
import com.mttakao.resimemo.ui.screens.receipt.ReceiptEditViewModel
import com.mttakao.resimemo.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ResiMemoAiJsonImporterTest {

    private val categoryPaths = listOf("食費 > 外食 > カフェ")

    private val validWrapped = """
        RESIMEMO_JSON_START
        {
          "schemaVersion": 1,
          "storeName": "コメダ珈琲店 調布仙川店",
          "purchasedAt": "2026-06-14 11:35",
          "subtotal": 4500,
          "tax": 409,
          "total": 4500,
          "taxIncluded": true,
          "items": [
            {
              "name": "9枚コーヒーチケット",
              "amount": 4500,
              "categoryLarge": "食費",
              "categoryMiddle": "外食",
              "categorySmall": "カフェ"
            }
          ],
          "payments": [
            {"method": "ハウスマネー支払", "amount": 4500}
          ],
          "warnings": ["チケット購入"],
          "confidence": "medium"
        }
        RESIMEMO_JSON_END
    """.trimIndent()

    @Test
    fun import_success_mapsToOcrExtractedData() {
        val result = ResiMemoAiJsonImporter.import(validWrapped, categoryPaths)
        assertTrue(result is AiJsonImportResult.Success)
        val success = result as AiJsonImportResult.Success
        assertEquals("コメダ珈琲店 調布仙川店", success.data.storeName)
        assertEquals(4500, success.data.totalAmount)
        assertEquals(409, success.data.taxAmount)
        assertEquals(true, success.data.taxIncluded)
        assertEquals(1, success.data.lineItems.size)
        assertEquals(4500, success.data.lineItems.first().amount)
        assertEquals("食費 > 外食 > カフェ", success.data.lineItems.first().aiCategoryPath)
        assertEquals("ai_assist_json", success.data.debug.lineItemSource)
    }

    @Test
    fun import_invalidJson_returnsFailure() {
        val result = ResiMemoAiJsonImporter.import("not json", categoryPaths)
        assertTrue(result is AiJsonImportResult.Failure)
        assertEquals(ResiMemoAiJsonParser.JSON_EXTRACT_ERROR, (result as AiJsonImportResult.Failure).message)
    }

    @Test
    fun import_fencedJsonBlock_extractsAndImports() {
        val json = """
            以下が結果です。
            ```json
            {
              "schemaVersion": 1,
              "storeName": "ココカラファイン 上北沢店",
              "purchasedAt": "2026-06-15 16:26",
              "total": 2185,
              "taxIncluded": true,
              "items": [{"name": "商品", "amount": 2185}]
            }
            ```
        """.trimIndent()
        val result = ResiMemoAiJsonImporter.import(json, categoryPaths)
        assertTrue(result is AiJsonImportResult.Success)
        assertEquals("ココカラファイン 上北沢店", (result as AiJsonImportResult.Success).data.storeName)
    }

    @Test
    fun import_surroundingText_extractsJsonOnly() {
        val json = """
            解析しました。内容は以下です。
            {
              "schemaVersion": 1,
              "storeName": "店舗A",
              "total": 500,
              "taxIncluded": true,
              "items": [{"name": "商品", "amount": 500}]
            }
            以上です。
        """.trimIndent()
        val result = ResiMemoAiJsonImporter.import(json, categoryPaths)
        assertTrue(result is AiJsonImportResult.Success)
    }

    @Test
    fun import_sevenEleven_overridesWrongTaxIncludedTrue() {
        val json = """
            {
              "schemaVersion": 1,
              "storeName": "セブン-イレブン 那須池田店",
              "purchasedAt": "2026-06-19",
              "total": 2413,
              "taxIncluded": true,
              "tax": {"amount": 178},
              "items": [
                {"name": "ON1CHA ムギチャ 600ml", "amount": 138},
                {"name": "明太子入り玉子焼き", "amount": 258},
                {"name": "味付き煮玉子", "amount": 328},
                {"name": "トマトイタリアンサラダ", "amount": 338},
                {"name": "熟成だれの牛カルビ弁当", "amount": 598},
                {"name": "手巻辛子明太子", "amount": 215},
                {"name": "手巻おにぎり昆布", "amount": 182},
                {"name": "寿司おむすび梅たくあん", "amount": 178}
              ]
            }
        """.trimIndent()
        val result = ResiMemoAiJsonImporter.import(json, categoryPaths) as AiJsonImportResult.Success
        assertEquals(false, result.data.taxIncluded)
    }

    @Test
    fun import_sevenEleven_infersExternalTaxWhenTaxIncludedMissing() {
        val json = """
            {
              "schemaVersion": 1,
              "storeName": "セブン-イレブン 那須池田店",
              "purchasedAt": "2026-06-19",
              "total": 2413,
              "tax": {"amount": 178},
              "items": [
                {"name": "ON1CHA ムギチャ 600ml", "amount": 138},
                {"name": "明太子入り玉子焼き", "amount": 258},
                {"name": "味付き煮玉子", "amount": 328},
                {"name": "トマトイタリアンサラダ", "amount": 338},
                {"name": "熟成だれの牛カルビ弁当", "amount": 598},
                {"name": "手巻辛子明太子", "amount": 215},
                {"name": "手巻おにぎり昆布", "amount": 182},
                {"name": "寿司おむすび梅たくあん", "amount": 178}
              ]
            }
        """.trimIndent()
        val result = ResiMemoAiJsonImporter.import(json, categoryPaths) as AiJsonImportResult.Success
        assertEquals(false, result.data.taxIncluded)
        assertEquals(2413, result.data.totalAmount)
        assertEquals(178, result.data.taxAmount)
        assertFalse(
            result.validation.warnings.any { it.contains("一致しません") }
        )
    }

    @Test
    fun import_taxObjectFormat_readsTaxAndTaxIncluded() {
        val json = """
            {
              "storeName": "店舗",
              "total": 2185,
              "items": [{"name": "商品", "amount": 2185}],
              "tax": {"amount": 198, "taxIncluded": true}
            }
        """.trimIndent()
        val result = ResiMemoAiJsonImporter.import(json, categoryPaths) as AiJsonImportResult.Success
        assertEquals(198, result.data.taxAmount)
        assertEquals(true, result.data.taxIncluded)
    }

    @Test
    fun import_discountLine_setsDiscountCategoryPath() {
        val json = """
            {
              "storeName": "ココカラファイン 上北沢店",
              "total": 1978,
              "taxIncluded": true,
              "items": [
                {"name": "商品", "amount": 2185},
                {"name": "部門割引", "amount": -207}
              ]
            }
        """.trimIndent()
        val categories = listOf("調整 > 値引・割引 > 値引・割引")
        val result = ResiMemoAiJsonImporter.import(json, categories) as AiJsonImportResult.Success
        assertEquals(-207, result.data.lineItems.last().amount)
        assertEquals("調整 > 値引・割引 > 値引・割引", result.data.lineItems.last().aiCategoryPath)
    }

    @Test
    fun import_missingTotal_returnsUserFriendlyFailure() {
        val json = """
            {
              "storeName": "店舗",
              "items": [{"name": "商品", "amount": 500}]
            }
        """.trimIndent()
        val result = ResiMemoAiJsonImporter.import(json, categoryPaths)
        assertTrue(result is AiJsonImportResult.Failure)
        assertEquals(
            ResiMemoAiJsonImporter.MISSING_TOTAL_MESSAGE,
            (result as AiJsonImportResult.Failure).message
        )
    }

    @Test
    fun import_debugDetail_onlyWhenRequested() {
        val result = ResiMemoAiJsonImporter.import("invalid", categoryPaths, showDebugDetail = false)
        assertTrue(result is AiJsonImportResult.Failure)
        assertEquals(null, (result as AiJsonImportResult.Failure).debugDetail)

        val debugResult = ResiMemoAiJsonImporter.import("invalid", categoryPaths, showDebugDetail = true)
        assertTrue(debugResult is AiJsonImportResult.Failure)
        assertTrue((debugResult as AiJsonImportResult.Failure).debugDetail?.isNotBlank() == true)
    }

    @Test
    fun import_futurePurchasedAt_warnsAndClearsDate() {
        val json = validWrapped.replace(
            """"purchasedAt": "2026-06-14 11:35"""",
            """"purchasedAt": "2030-06-14 11:35""""
        )
        val result = ResiMemoAiJsonImporter.import(json, categoryPaths) as AiJsonImportResult.Success
        assertTrue(
            result.validation.warnings.any {
                it.contains(ResiMemoAiJsonValidator.FUTURE_DATE_WARNING)
            }
        )
        assertEquals(null, result.data.purchasedAt)
        assertEquals(null, result.data.dateDisplayText)
    }

    @Test
    fun import_unknownCategory_setsNullCategoryPath() {
        val json = """
            {
              "schemaVersion": 1,
              "storeName": "店舗",
              "purchasedAt": null,
              "total": 500,
              "taxIncluded": true,
              "items": [{"name": "商品", "amount": 500, "categoryLarge": "存在しない"}]
            }
        """.trimIndent()
        val result = ResiMemoAiJsonImporter.import(json, categoryPaths) as AiJsonImportResult.Success
        assertEquals(null, result.data.lineItems.first().aiCategoryPath)
    }

    @Test
    fun import_nullPurchasedAt_allowsEditOnConfirmScreen() {
        val json = """
            {
              "schemaVersion": 1,
              "storeName": "店舗",
              "purchasedAt": null,
              "total": 500,
              "taxIncluded": true,
              "items": [{"name": "商品", "amount": 500}]
            }
        """.trimIndent()
        val result = ResiMemoAiJsonImporter.import(json, categoryPaths) as AiJsonImportResult.Success
        assertEquals(null, result.data.purchasedAt)
        assertEquals(
            "",
            DateUtils.initialDateTextForAiImport(result.data.purchasedAt, result.data.dateDisplayText)
        )
    }

    @Test
    fun import_negativeDiscountLines_preservesSignedAmountsAndItemSum() {
        val json = """
            {
              "schemaVersion": 1,
              "storeName": "ドラッグストア",
              "purchasedAt": "2026-06-15 12:00",
              "subtotal": 2392,
              "total": 2392,
              "taxIncluded": true,
              "items": [
                {"name": "キュキュットつめかえ用", "amount": 367},
                {"name": "値引 キュキュットつめかえ用", "amount": -40},
                {"name": "ハイドロシェービング", "amount": 767},
                {"name": "値引 ハイドロシェービング", "amount": -100},
                {"name": "mk ボディ用", "amount": 393},
                {"name": "メリットシャンプー詰替", "amount": 864},
                {"name": "値引 メリットシャンプー詰替", "amount": -120},
                {"name": "ピアニィ まゆ用", "amount": 261}
              ],
              "warnings": [],
              "confidence": "medium"
            }
        """.trimIndent()

        val result = ResiMemoAiJsonImporter.import(json, categoryPaths) as AiJsonImportResult.Success

        assertEquals(8, result.data.lineItems.size)
        assertEquals(-40, result.data.lineItems[1].amount)
        assertEquals(-100, result.data.lineItems[3].amount)
        assertEquals(-120, result.data.lineItems[6].amount)
        assertEquals(2392, result.data.lineItems.sumOf { it.amount ?: 0 })
        assertEquals(2392, result.data.subtotalAmount)
        assertEquals(2392, result.data.totalAmount)

        val items = result.data.lineItems.map {
            EditableLineItem(
                name = it.name,
                amountText = it.amount?.toString().orEmpty(),
                quantityText = "1",
                categoryId = null
            )
        }
        val subtotalCheck = ReceiptEditViewModel.computeSubtotalCheck(items, ocrSubtotal = 2392)
        assertEquals(2392, subtotalCheck.itemsTotal)
        assertEquals(0, subtotalCheck.difference)
        assertTrue(subtotalCheck.isMatched)
    }
}
