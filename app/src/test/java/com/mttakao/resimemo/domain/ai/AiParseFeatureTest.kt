package com.mttakao.resimemo.domain.ai

import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.domain.ocr.OcrExtractionDebug
import com.mttakao.resimemo.domain.ocr.OcrLineItem
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiParseFeatureTest {

    @After
    fun tearDown() {
        AiParseFeature.settingsEnabledOverride = null
    }

    @Test
    fun orchestratorSkipsAiWhenBuildFeatureDisabled() = runTest {
        var factoryCalled = false
        val orchestrator = AiReceiptParseOrchestrator()
        val localData = OcrExtractedData(
            rawText = "test",
            storeName = "店",
            purchasedAt = null,
            totalAmount = 100,
            lineItems = listOf(OcrLineItem(name = "商品", amount = 100)),
            debug = OcrExtractionDebug()
        )
        val result = orchestrator.tryEnhanceWithAi(
            localData = localData,
            categoryPaths = emptyList(),
            appVersion = "0.5.0",
            aiParseMode = AiParseMode.ALWAYS,
            endpointUrl = "https://example.com/parse",
            authToken = "token",
            timeoutSeconds = 15,
            aiParseSettingsEnabled = false,
            parserFactory = { _, _, _ ->
                factoryCalled = true
                error("must not call parser")
            }
        )
        assertFalse(factoryCalled)
        assertEquals("店", result.storeName)
        assertFalse(result.debug.aiParseAttempted)
    }

    @Test
    fun progressStepsFilterRemovesAiMessagesWhenFeatureDisabled() {
        AiParseFeature.settingsEnabledOverride = false
        val steps = listOf(
            "OCR候補を実行: default",
            "AI解析: 無効（release / 開発者向けβ OFF）",
            "採用: default（品質スコア最高）"
        )
        assertEquals(
            listOf("OCR候補を実行: default", "採用: default（品質スコア最高）"),
            AiParseFeature.filterProgressStepsForDisplay(steps)
        )
    }

    @Test
    fun progressStepsFilterKeepsAllWhenFeatureEnabled() {
        AiParseFeature.settingsEnabledOverride = true
        val steps = listOf("OCR開始", "AI解析開始")
        assertEquals(steps, AiParseFeature.filterProgressStepsForDisplay(steps))
    }

    @Test
    fun ocrDebugUiDisabledInReleaseEvenWhenPreferenceOn() {
        AiParseFeature.settingsEnabledOverride = false
        assertFalse(AiParseFeature.isOcrDebugUiEnabled(preferenceEnabled = true))
    }

    @Test
    fun ocrDebugUiEnabledInDebugWhenPreferenceOn() {
        AiParseFeature.settingsEnabledOverride = true
        assertTrue(AiParseFeature.isOcrDebugUiEnabled(preferenceEnabled = true))
        assertFalse(AiParseFeature.isOcrDebugUiEnabled(preferenceEnabled = false))
    }

    @Test
    fun editStatusMessageHiddenWhenFeatureDisabled() {
        val data = OcrExtractedData(
            rawText = "test",
            storeName = "店",
            purchasedAt = null,
            totalAmount = 100,
            lineItems = emptyList(),
            debug = OcrExtractionDebug(
                aiParseEnabled = true,
                aiParseAdopted = true,
                aiParseAttempted = true
            )
        )
        AiParseFeature.settingsEnabledOverride = false
        assertNull(
            com.mttakao.resimemo.ui.screens.receipt.ReceiptEditViewModel
                .resolveAiParseStatusMessage(data)
        )
    }

    @Test
    fun editStatusMessageShownWhenFeatureEnabled() {
        val data = OcrExtractedData(
            rawText = "test",
            storeName = "店",
            purchasedAt = null,
            totalAmount = 100,
            lineItems = emptyList(),
            debug = OcrExtractionDebug(
                aiParseEnabled = true,
                aiParseAdopted = true,
                aiParseAttempted = true
            )
        )
        AiParseFeature.settingsEnabledOverride = true
        assertEquals(
            "AI解析結果を使用しています（β）",
            com.mttakao.resimemo.ui.screens.receipt.ReceiptEditViewModel
                .resolveAiParseStatusMessage(data)
        )
    }
}
