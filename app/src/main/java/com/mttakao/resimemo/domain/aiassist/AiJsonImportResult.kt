package com.mttakao.resimemo.domain.aiassist

import com.mttakao.resimemo.domain.ocr.OcrExtractedData

data class AiJsonValidationReport(
    val errors: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    val isImportable: Boolean = false
)

sealed class AiJsonImportResult {
    data class Success(
        val data: OcrExtractedData,
        val document: ResiMemoAiImportDocument,
        val validation: AiJsonValidationReport,
        val extractedJson: String
    ) : AiJsonImportResult()

    data class Failure(
        val message: String,
        val debugDetail: String? = null,
        val validation: AiJsonValidationReport? = null
    ) : AiJsonImportResult()
}
