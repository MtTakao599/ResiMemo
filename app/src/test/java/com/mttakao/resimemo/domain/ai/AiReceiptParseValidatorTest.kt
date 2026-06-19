package com.mttakao.resimemo.domain.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiReceiptParseValidatorTest {

    private val validator = AiReceiptParseValidator()

    @Test
    fun validate_acceptsConsistentHighConfidenceResponse() {
        val response = AiReceiptParseResponse(
            storeName = "テスト店",
            purchasedAt = "2025-01-01",
            subtotalAmount = 400,
            taxAmount = 40,
            totalAmount = 440,
            paymentAmount = 440,
            items = listOf(
                AiReceiptItem(name = "A", amount = 100),
                AiReceiptItem(name = "B", amount = 100),
                AiReceiptItem(name = "C", amount = 100),
                AiReceiptItem(name = "D", amount = 100)
            ),
            confidence = "HIGH",
            warnings = emptyList()
        )

        val result = validator.validate(response)
        assertTrue(result.isAdoptable)
        assertTrue(result.reasons.isEmpty())
    }

    @Test
    fun validate_rejectsMissingTotal() {
        val response = AiReceiptParseResponse(
            storeName = "テスト店",
            purchasedAt = null,
            subtotalAmount = null,
            taxAmount = null,
            totalAmount = null,
            paymentAmount = null,
            items = emptyList(),
            confidence = "HIGH",
            warnings = emptyList()
        )
        assertFalse(validator.validate(response).isAdoptable)
    }

    @Test
    fun validate_rejectsTotalMismatch() {
        val response = AiReceiptParseResponse(
            storeName = "テスト店",
            purchasedAt = null,
            subtotalAmount = 400,
            taxAmount = 40,
            totalAmount = 500,
            paymentAmount = null,
            items = listOf(
                AiReceiptItem(name = "A", amount = 100),
                AiReceiptItem(name = "B", amount = 100),
                AiReceiptItem(name = "C", amount = 100),
                AiReceiptItem(name = "D", amount = 100)
            ),
            confidence = "HIGH",
            warnings = emptyList()
        )
        val result = validator.validate(response)
        assertFalse(result.isAdoptable)
        assertTrue(result.reasons.any { it.contains("一致しない") })
    }

    @Test
    fun validate_rejectsEmptyItemsWithTotal() {
        val response = AiReceiptParseResponse(
            storeName = "テスト店",
            purchasedAt = null,
            subtotalAmount = null,
            taxAmount = null,
            totalAmount = 440,
            paymentAmount = null,
            items = emptyList(),
            confidence = "HIGH",
            warnings = emptyList()
        )
        assertFalse(validator.validate(response).isAdoptable)
    }

    @Test
    fun validate_rejectsAbnormalTotal() {
        val response = AiReceiptParseResponse(
            storeName = "テスト店",
            purchasedAt = null,
            subtotalAmount = null,
            taxAmount = null,
            totalAmount = 20_000_000,
            paymentAmount = null,
            items = listOf(AiReceiptItem(name = "A", amount = 20_000_000)),
            confidence = "HIGH",
            warnings = emptyList()
        )
        assertFalse(validator.validate(response).isAdoptable)
    }

    @Test
    fun validate_acceptsZeroTotalWithDiscountItems() {
        val response = AiReceiptParseResponse(
            storeName = "コメダ珈琲店",
            purchasedAt = "2026-06-17",
            subtotalAmount = null,
            taxAmount = 0,
            totalAmount = 0,
            paymentAmount = null,
            items = listOf(
                AiReceiptItem(name = "アイスミルクコーヒー", amount = 620),
                AiReceiptItem(name = "9枚チケット値引", amount = -620),
                AiReceiptItem(name = "ローブ 玉子【4】", amount = 0)
            ),
            confidence = "HIGH",
            warnings = emptyList()
        )
        assertTrue(validator.validate(response).isAdoptable)
    }

    @Test
    fun validate_rejectsLowConfidenceFromAi() {
        val response = AiReceiptParseResponse(
            storeName = "テスト店",
            purchasedAt = null,
            subtotalAmount = 100,
            taxAmount = null,
            totalAmount = 100,
            paymentAmount = null,
            items = listOf(AiReceiptItem(name = "A", amount = 100)),
            confidence = "LOW",
            warnings = emptyList()
        )
        assertFalse(validator.validate(response).isAdoptable)
    }
}
