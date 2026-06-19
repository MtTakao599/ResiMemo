package com.mttakao.resimemo.domain.ai

import com.mttakao.resimemo.domain.ocr.OcrExtractedData

/**
 * AI解析の結果。例外は外に漏らさず、常に [Fallback] または [Adopted] を返す。
 */
sealed class AiIntegrationResult {
    abstract val data: OcrExtractedData

    data class Adopted(override val data: OcrExtractedData) : AiIntegrationResult()

    data class Fallback(
        override val data: OcrExtractedData,
        val reason: String,
        val exceptionClass: String? = null
    ) : AiIntegrationResult()
}
