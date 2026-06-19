package com.mttakao.resimemo.domain.ai

interface ReceiptAiParser {
    suspend fun parse(request: AiReceiptParseRequest): AiReceiptParseResponse
}

class ReceiptAiParserException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)
