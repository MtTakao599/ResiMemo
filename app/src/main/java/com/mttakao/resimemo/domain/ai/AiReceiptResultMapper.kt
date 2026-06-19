package com.mttakao.resimemo.domain.ai

import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.domain.ocr.OcrExtractionDebug
import com.mttakao.resimemo.domain.ocr.OcrLineItem
import com.mttakao.resimemo.util.DateUtils

object AiReceiptResultMapper {

    fun toLocalCandidate(data: OcrExtractedData): LocalReceiptCandidate =
        LocalReceiptCandidate(
            storeName = data.storeName.takeIf { it.isNotBlank() },
            purchasedAt = data.dateDisplayText ?: data.purchasedAt?.let { DateUtils.formatInputDate(it) },
            subtotalAmount = data.subtotalAmount,
            taxAmount = data.taxAmount,
            totalAmount = data.totalAmount,
            items = data.lineItems.map { item ->
                LocalReceiptCandidateItem(
                    name = item.name,
                    amount = item.amount,
                    quantity = item.quantity
                )
            }
        )

    fun mergeAiResult(
        localData: OcrExtractedData,
        aiResponse: AiReceiptParseResponse,
        validation: AiValidationResult,
        rawJsonPreview: String
    ): OcrExtractedData {
        val purchasedAt = aiResponse.purchasedAt?.let { DateUtils.parseJapaneseReceiptDate(it) }
            ?: aiResponse.purchasedAt?.let { DateUtils.parseInputDate(it) }
            ?: localData.purchasedAt

        val lineItems = aiResponse.items.map { item ->
            OcrLineItem(
                name = item.name,
                amount = item.amount,
                quantity = item.quantity,
                rawLine = null,
                aiCategoryPath = item.categoryPath
            )
        }

        return OcrExtractedData(
            rawText = localData.rawText,
            storeName = aiResponse.storeName?.takeIf { it.isNotBlank() } ?: localData.storeName,
            purchasedAt = purchasedAt,
            dateDisplayText = aiResponse.purchasedAt ?: localData.dateDisplayText,
            totalAmount = aiResponse.totalAmount ?: localData.totalAmount,
            subtotalAmount = aiResponse.subtotalAmount ?: localData.subtotalAmount,
            taxAmount = aiResponse.taxAmount ?: localData.taxAmount,
            lineItems = lineItems.ifEmpty { localData.lineItems },
            debug = localData.debug.copy(
                aiParseEnabled = true,
                aiParseEndpointConfigured = true,
                aiParseAttempted = true,
                aiParseSucceeded = true,
                aiParseAdopted = true,
                aiParseRejectedReason = null,
                aiParseConfidence = validation.effectiveConfidence.name,
                aiParseWarnings = aiResponse.warnings,
                aiRawJsonPreview = rawJsonPreview.take(2000),
                aiValidationResult = validation.reasons.joinToString("; ").ifBlank { "OK" },
                adoptedReason = "AI解析を採用"
            )
        )
    }

    fun withAiDebugSkipped(
        localData: OcrExtractedData,
        enabled: Boolean,
        endpointConfigured: Boolean,
        reason: String,
        skippedByPolicy: Boolean = false,
        skipReason: String? = null,
        triggerReason: String? = null
    ): OcrExtractedData =
        localData.copy(
            debug = localData.debug.copy(
                aiParseEnabled = enabled,
                aiParseEndpointConfigured = endpointConfigured,
                aiParseAttempted = false,
                aiParseSucceeded = false,
                aiParseAdopted = false,
                aiParseRejectedReason = reason,
                aiValidationResult = reason,
                aiParseSkippedByPolicy = skippedByPolicy,
                aiParseSkipReason = skipReason,
                aiParseTriggerReason = triggerReason
            )
        )

    fun withAiDebugFailed(
        localData: OcrExtractedData,
        reason: String,
        rawJsonPreview: String? = null,
        confidence: String? = null,
        warnings: List<String> = emptyList(),
        exceptionClassName: String? = null
    ): OcrExtractedData =
        localData.copy(
            debug = localData.debug.copy(
                aiParseEnabled = true,
                aiParseEndpointConfigured = true,
                aiParseAttempted = true,
                aiParseSucceeded = false,
                aiParseAdopted = false,
                aiParseRejectedReason = reason,
                aiParseConfidence = confidence,
                aiParseWarnings = warnings,
                aiRawJsonPreview = rawJsonPreview?.take(2000),
                aiValidationResult = reason,
                aiParseFailureException = exceptionClassName,
                debugWarnings = localData.debug.debugWarnings + "AI解析結果を不採用: $reason"
            )
        )

    fun withAiDebugRejected(
        localData: OcrExtractedData,
        validation: AiValidationResult,
        rawJsonPreview: String,
        aiResponse: AiReceiptParseResponse
    ): OcrExtractedData {
        val reason = validation.reasons.joinToString("; ")
        return localData.copy(
            debug = localData.debug.copy(
                aiParseEnabled = true,
                aiParseEndpointConfigured = true,
                aiParseAttempted = true,
                aiParseSucceeded = true,
                aiParseAdopted = false,
                aiParseRejectedReason = reason,
                aiParseConfidence = validation.effectiveConfidence.name,
                aiParseWarnings = aiResponse.warnings,
                aiRawJsonPreview = rawJsonPreview.take(2000),
                aiValidationResult = reason,
                debugWarnings = localData.debug.debugWarnings + "AI解析結果を不採用: $reason"
            )
        )
    }
}
