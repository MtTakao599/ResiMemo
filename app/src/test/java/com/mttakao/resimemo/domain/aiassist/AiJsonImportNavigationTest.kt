package com.mttakao.resimemo.domain.aiassist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * AI取り込み後は確認画面（RECEIPT_EDIT）へ遷移するためのデータが生成されることを検証する。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class AiJsonImportNavigationTest {

    @Test
    fun import_success_producesEditableConfirmScreenState() {
        val json = """
            {
              "schemaVersion": 1,
              "storeName": "サミット 上北沢店",
              "purchasedAt": "2020-06-10",
              "total": 178,
              "taxIncluded": true,
              "items": [
                {
                  "name": "にんじん",
                  "amount": 178,
                  "categoryLarge": "食費",
                  "categoryMiddle": "食材",
                  "categorySmall": "野菜"
                }
              ],
              "warnings": []
            }
        """.trimIndent()

        val result = ResiMemoAiJsonImporter.import(json, listOf("食費 > 食材 > 野菜"))
        assertTrue(result is AiJsonImportResult.Success)
        val data = (result as AiJsonImportResult.Success).data
        assertEquals("ai_assist_json", data.debug.lineItemSource)
        assertTrue(data.debug.itemsDisplayMessage?.contains("確認") == true)
    }
}
