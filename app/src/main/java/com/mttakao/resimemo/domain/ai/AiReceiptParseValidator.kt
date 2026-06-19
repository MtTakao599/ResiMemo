package com.mttakao.resimemo.domain.ai

import com.mttakao.resimemo.domain.category.DiscountCategoryRules

class AiReceiptParseValidator {

    fun validate(response: AiReceiptParseResponse): AiValidationResult {
        val reasons = mutableListOf<String>()
        var confidence = response.confidenceLevel

        val total = response.totalAmount
        if (total == null || total < 0) {
            return AiValidationResult(
                isAdoptable = false,
                effectiveConfidence = AiConfidenceLevel.LOW,
                reasons = listOf("totalAmountが0未満または未設定です")
            )
        }
        if (total > MAX_REASONABLE_TOTAL) {
            return AiValidationResult(
                isAdoptable = false,
                effectiveConfidence = AiConfidenceLevel.LOW,
                reasons = listOf("totalAmountが異常値（$total）")
            )
        }

        if (response.items.size > MAX_ITEMS) {
            return AiValidationResult(
                isAdoptable = false,
                effectiveConfidence = AiConfidenceLevel.LOW,
                reasons = listOf("明細件数が異常に多い（${response.items.size}件）")
            )
        }

        response.items.forEachIndexed { index, item ->
            when {
                item.amount < 0 && !DiscountCategoryRules.matchesDiscountLine(item.name, item.amount) ->
                    reasons.add("明細${index + 1}のamountが不正なマイナス値です")
                item.amount < -MAX_REASONABLE_TOTAL ->
                    reasons.add("明細${index + 1}のamountが異常値です")
            }
        }
        if (reasons.isNotEmpty()) {
            return AiValidationResult(
                isAdoptable = false,
                effectiveConfidence = AiConfidenceLevel.LOW,
                reasons = reasons
            )
        }

        val itemsTotal = response.items.sumOf { it.amount }
        if (response.items.isEmpty() && total > 0) {
            confidence = AiConfidenceLevel.LOW
            reasons.add("明細0件なのにtotalAmountがある")
        }

        val subtotal = response.subtotalAmount
        val tax = response.taxAmount ?: 0

        if (subtotal != null && response.items.isNotEmpty()) {
            val subtotalDiff = kotlin.math.abs(itemsTotal - subtotal)
            if (subtotalDiff > AMOUNT_TOLERANCE) {
                confidence = AiConfidenceLevel.LOW
                reasons.add("明細合計($itemsTotal)とsubtotal($subtotal)の差が大きい")
            }
        }

        if (response.taxAmount != null && subtotal != null) {
            val expectedTotal = subtotal + tax
            val taxDiff = kotlin.math.abs(expectedTotal - total)
            if (taxDiff > AMOUNT_TOLERANCE) {
                confidence = AiConfidenceLevel.LOW
                reasons.add("subtotal($subtotal)+tax($tax)とtotal($total)が一致しない")
            }
        } else if (response.items.isNotEmpty()) {
            val diffWithTax = kotlin.math.abs(itemsTotal + tax - total)
            if (diffWithTax > AMOUNT_TOLERANCE) {
                confidence = AiConfidenceLevel.LOW
                reasons.add("明細合計+税($itemsTotal+$tax)とtotal($total)の差が大きい")
            }
        }

        response.paymentAmount?.let { payment ->
            if (total > 0 && kotlin.math.abs(payment - total) > AMOUNT_TOLERANCE) {
                confidence = AiConfidenceLevel.LOW
                reasons.add("paymentAmount($payment)とtotalAmount($total)が一致しない")
            }
        }

        if (confidence == AiConfidenceLevel.LOW) {
            return AiValidationResult(
                isAdoptable = false,
                effectiveConfidence = confidence,
                reasons = reasons.ifEmpty { listOf("AI confidenceがLOW") }
            )
        }

        return AiValidationResult(
            isAdoptable = true,
            effectiveConfidence = confidence,
            reasons = reasons
        )
    }

    companion object {
        const val MAX_ITEMS = 200
        const val MAX_REASONABLE_TOTAL = 10_000_000
        const val AMOUNT_TOLERANCE = 5
    }
}
