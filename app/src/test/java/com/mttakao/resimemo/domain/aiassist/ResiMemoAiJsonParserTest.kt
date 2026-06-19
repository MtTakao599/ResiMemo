package com.mttakao.resimemo.domain.aiassist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ResiMemoAiJsonParserTest {

    private val validJson = """
        {
          "schemaVersion": 1,
          "storeName": "コメダ珈琲店",
          "purchasedAt": "2026-06-14 11:35",
          "subtotal": 4500,
          "tax": 409,
          "total": 4500,
          "taxIncluded": true,
          "items": [
            {
              "name": "アイスミルクコーヒー",
              "amount": 0,
              "categoryLarge": "食費",
              "categoryMiddle": "外食",
              "categorySmall": "カフェ"
            }
          ],
          "payments": [],
          "warnings": [],
          "confidence": "medium"
        }
    """.trimIndent()

    @Test
    fun extractJsonText_plainJson() {
        val extracted = ResiMemoAiJsonParser.extractJsonText(validJson)
        assertNotNull(extracted)
        assertTrue(extracted!!.contains("\"schemaVersion\": 1"))
    }

    @Test
    fun extractJsonText_withMarkers() {
        val wrapped = """
            説明文
            RESIMEMO_JSON_START
            $validJson
            RESIMEMO_JSON_END
            末尾
        """.trimIndent()
        val extracted = ResiMemoAiJsonParser.extractJsonText(wrapped)
        assertNotNull(extracted)
        assertEquals(validJson.replace("\n", "").replace(" ", ""),
            extracted!!.replace("\n", "").replace(" ", ""))
    }

    @Test
    fun extractJsonText_fencedCodeBlock() {
        val wrapped = """
            以下が結果です。
            ```json
            $validJson
            ```
        """.trimIndent()
        val extracted = ResiMemoAiJsonParser.extractJsonText(wrapped)
        assertNotNull(extracted)
        assertTrue(extracted!!.contains("コメダ珈琲店"))
    }

    @Test
    fun parseDocument_readsFields() {
        val doc = ResiMemoAiJsonParser.parseDocument(validJson)
        assertEquals(1, doc.schemaVersion)
        assertEquals("コメダ珈琲店", doc.storeName)
        assertEquals(4500, doc.total)
        assertEquals(1, doc.items.size)
        assertEquals(0, doc.items.first().amount)
        assertEquals("食費 > 外食 > カフェ", doc.items.first().categoryPathLabel())
    }

    @Test
    fun parseDocument_taxIncludedNullWhenMissing() {
        val json = """
            {
              "storeName": "セブン-イレブン",
              "total": 2413,
              "tax": {"amount": 178},
              "items": [{"name": "商品", "amount": 2235}]
            }
        """.trimIndent()
        val doc = ResiMemoAiJsonParser.parseDocument(json)
        assertEquals(178, doc.tax)
        assertNull(doc.taxIncluded)
    }

    @Test
    fun parseDocument_readsTaxObject() {
        val json = """
            {
              "storeName": "店舗",
              "total": 1000,
              "items": [],
              "tax": {"amount": 90, "taxIncluded": false}
            }
        """.trimIndent()
        val doc = ResiMemoAiJsonParser.parseDocument(json)
        assertEquals(90, doc.tax)
        assertEquals(false, doc.taxIncluded)
    }

    @Test
    fun parseDocument_defaultsSchemaVersionWhenMissing() {
        val json = """
            {
              "storeName": "店舗",
              "total": 1000,
              "items": []
            }
        """.trimIndent()
        val doc = ResiMemoAiJsonParser.parseDocument(json)
        assertEquals(1, doc.schemaVersion)
    }

    @Test
    fun extractJsonText_invalid_returnsNull() {
        assertNull(ResiMemoAiJsonParser.extractJsonText("これはJSONではありません"))
    }
}
