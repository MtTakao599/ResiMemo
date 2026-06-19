package com.mttakao.resimemo.domain.ai

import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.domain.ocr.OcrLineItemConfidence
import com.mttakao.resimemo.domain.receipt.ReceiptTotalChecker

/**
 * 「必要時のみ」モードで AI 解析を実行すべきか判定する。
 * いずれか1つでも該当すれば AI 実行が必要。
 */
data class AiParseNeedEvaluation(
    val needed: Boolean,
    val triggerReasons: List<String>,
    val skipReasons: List<String>
) {
    val triggerSummary: String get() = triggerReasons.joinToString("; ")
    val skipSummary: String get() = skipReasons.joinToString("; ")
}

object AiParseNeedEvaluator {

    fun evaluate(localData: OcrExtractedData): AiParseNeedEvaluation {
        val triggers = mutableListOf<String>()

        val confidence = localData.debug.itemConfidence
        when (confidence) {
            OcrLineItemConfidence.LOW, OcrLineItemConfidence.MEDIUM ->
                triggers.add("confidence=$confidence")
            OcrLineItemConfidence.HIGH -> Unit
            null -> triggers.add("confidence=未設定")
        }

        if (localData.lineItems.isEmpty()) {
            triggers.add("明細0件")
        }

        val missingAmounts = localData.lineItems.count { it.amount == null }
        if (missingAmounts > 0) {
            triggers.add("金額未入力${missingAmounts}件")
        } else if (localData.debug.missingAmountCount > 0) {
            triggers.add("金額未入力${localData.debug.missingAmountCount}件")
        }

        if (localData.storeName.isBlank()) {
            triggers.add("店舗名未検出")
        }

        if (localData.purchasedAt == null && localData.dateDisplayText.isNullOrBlank()) {
            triggers.add("日付未検出")
        }

        if (localData.totalAmount == null) {
            triggers.add("合計未検出")
        }

        val itemSum = localData.itemsTotal()
        val itemCount = localData.lineItems.size
        val totalCheck = ReceiptTotalChecker.evaluate(
            itemSum = itemSum,
            itemCount = itemCount,
            taxAmount = localData.taxAmount,
            totalAmount = localData.totalAmount,
            missingItemAmountCount = missingAmounts.coerceAtLeast(localData.debug.missingAmountCount)
        )
        if (itemCount > 0 && localData.totalAmount != null && !totalCheck.isOk) {
            triggers.add("合計チェック不一致")
        }

        val skipReasons = buildList {
            if (confidence == OcrLineItemConfidence.HIGH) add("confidence=HIGH")
            if (localData.storeName.isNotBlank()) add("店舗名あり")
            if (localData.purchasedAt != null || !localData.dateDisplayText.isNullOrBlank()) add("日付あり")
            if (localData.totalAmount != null) add("合計あり")
            if (localData.lineItems.isNotEmpty()) add("明細あり")
            if (itemCount > 0 && localData.totalAmount != null && totalCheck.isOk) {
                add("合計チェックOK")
            }
        }

        return AiParseNeedEvaluation(
            needed = triggers.isNotEmpty(),
            triggerReasons = triggers,
            skipReasons = skipReasons
        )
    }
}
