package com.mttakao.resimemo.domain.ai

import org.json.JSONObject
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
class AiReceiptParseResponseTest {

    @Test
    fun fromJsonString_parsesValidResponse() {
        val json = """
            {
              "storeName": "ダイソー 京王リトナード八幡山店",
              "purchasedAt": "2025-06-01",
              "subtotalAmount": 400,
              "taxAmount": 40,
              "totalAmount": 440,
              "paymentAmount": 440,
              "items": [
                {
                  "name": "商品A",
                  "amount": 100,
                  "quantity": 1,
                  "categoryPath": "食費 > 食材 > その他食材",
                  "confidence": "HIGH"
                }
              ],
              "confidence": "HIGH",
              "warnings": ["税込表記"]
            }
        """.trimIndent()

        val response = AiReceiptParseResponse.fromJsonString(json)

        assertEquals("ダイソー 京王リトナード八幡山店", response.storeName)
        assertEquals("2025-06-01", response.purchasedAt)
        assertEquals(400, response.subtotalAmount)
        assertEquals(40, response.taxAmount)
        assertEquals(440, response.totalAmount)
        assertEquals(440, response.paymentAmount)
        assertEquals(1, response.items.size)
        assertEquals("商品A", response.items[0].name)
        assertEquals(100, response.items[0].amount)
        assertEquals("食費 > 食材 > その他食材", response.items[0].categoryPath)
        assertEquals(AiConfidenceLevel.HIGH, response.confidenceLevel)
        assertEquals(listOf("税込表記"), response.warnings)
    }

    @Test
    fun fromJson_ignoresInvalidItems() {
        val json = JSONObject(
            """
            {
              "totalAmount": 100,
              "items": [
                {"name": "", "amount": 100},
                {"name": "OK", "amount": 0},
                {"name": "有効", "amount": 100}
              ],
              "confidence": "MEDIUM"
            }
            """.trimIndent()
        )
        val response = AiReceiptParseResponse.fromJson(json)
        assertEquals(2, response.items.size)
        assertEquals("OK", response.items[0].name)
        assertEquals(0, response.items[0].amount)
        assertEquals("有効", response.items[1].name)
    }

    @Test
    fun confidenceLevel_defaultsToLowForUnknown() {
        val response = AiReceiptParseResponse(
            storeName = null,
            purchasedAt = null,
            subtotalAmount = null,
            taxAmount = null,
            totalAmount = 100,
            paymentAmount = null,
            items = listOf(AiReceiptItem(name = "A", amount = 100)),
            confidence = "UNKNOWN",
            warnings = emptyList()
        )
        assertEquals(AiConfidenceLevel.LOW, response.confidenceLevel)
    }
}
