package com.mttakao.resimemo.domain.ai

import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.domain.ocr.OcrExtractionDebug
import com.mttakao.resimemo.domain.ocr.OcrLineItem
import com.mttakao.resimemo.domain.ocr.OcrLineItemConfidence
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiParseNeedEvaluatorTest {

    private fun baseData(
        confidence: OcrLineItemConfidence? = OcrLineItemConfidence.HIGH,
        storeName: String = "テスト店",
        totalAmount: Int? = 440,
        taxAmount: Int? = 40,
        lineItems: List<OcrLineItem> = listOf(OcrLineItem(name = "商品", amount = 400))
    ) = OcrExtractedData(
        rawText = "test",
        storeName = storeName,
        purchasedAt = 1_700_000_000_000L,
        totalAmount = totalAmount,
        taxAmount = taxAmount,
        lineItems = lineItems,
        debug = OcrExtractionDebug(itemConfidence = confidence)
    )

    @Test
    fun notNeeded_whenHighConfidenceAndAllFieldsPresent() {
        val evaluation = AiParseNeedEvaluator.evaluate(baseData())
        assertFalse(evaluation.needed)
        assertTrue(evaluation.skipReasons.contains("confidence=HIGH"))
        assertTrue(evaluation.skipReasons.contains("店舗名あり"))
        assertTrue(evaluation.skipReasons.contains("合計チェックOK"))
    }

    @Test
    fun needed_whenConfidenceLow() {
        val evaluation = AiParseNeedEvaluator.evaluate(
            baseData(confidence = OcrLineItemConfidence.LOW)
        )
        assertTrue(evaluation.needed)
        assertTrue(evaluation.triggerReasons.any { it.contains("confidence=LOW") })
    }

    @Test
    fun needed_whenNoLineItems() {
        val evaluation = AiParseNeedEvaluator.evaluate(
            baseData(lineItems = emptyList())
        )
        assertTrue(evaluation.needed)
        assertTrue(evaluation.triggerReasons.contains("明細0件"))
    }

    @Test
    fun needed_whenStoreMissing() {
        val evaluation = AiParseNeedEvaluator.evaluate(
            baseData(storeName = "")
        )
        assertTrue(evaluation.needed)
        assertTrue(evaluation.triggerReasons.contains("店舗名未検出"))
    }

    @Test
    fun needed_whenTotalMismatch() {
        val evaluation = AiParseNeedEvaluator.evaluate(
            baseData(
                totalAmount = 999,
                lineItems = listOf(OcrLineItem(name = "商品", amount = 400))
            )
        )
        assertTrue(evaluation.needed)
        assertTrue(evaluation.triggerReasons.contains("合計チェック不一致"))
    }
}
