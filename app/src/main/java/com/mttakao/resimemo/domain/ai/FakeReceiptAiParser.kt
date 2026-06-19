package com.mttakao.resimemo.domain.ai

import kotlinx.coroutines.delay

class FakeReceiptAiParser(
    private val response: AiReceiptParseResponse? = null,
    private val error: Throwable? = null,
    private val delayMillis: Long = 0
) : ReceiptAiParser {

    var lastRequest: AiReceiptParseRequest? = null
        private set

    override suspend fun parse(request: AiReceiptParseRequest): AiReceiptParseResponse {
        lastRequest = request
        if (delayMillis > 0) delay(delayMillis)
        error?.let { throw it }
        return response ?: DEFAULT_RESPONSE
    }

    companion object {
        val DEFAULT_RESPONSE = AiReceiptParseResponse(
            storeName = "テスト店",
            purchasedAt = "2025-01-15",
            subtotalAmount = 400,
            taxAmount = 40,
            totalAmount = 440,
            paymentAmount = 440,
            items = listOf(
                AiReceiptItem(name = "商品A", amount = 100, quantity = 1.0, categoryPath = "食費 > 食材 > 野菜"),
                AiReceiptItem(name = "商品B", amount = 100, quantity = 1.0),
                AiReceiptItem(name = "商品C", amount = 100, quantity = 1.0),
                AiReceiptItem(name = "商品D", amount = 100, quantity = 1.0)
            ),
            confidence = "HIGH",
            warnings = emptyList()
        )
    }
}
