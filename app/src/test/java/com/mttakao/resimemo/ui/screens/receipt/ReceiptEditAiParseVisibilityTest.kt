package com.mttakao.resimemo.ui.screens.receipt

import com.mttakao.resimemo.domain.ai.AiParseFeature
import com.mttakao.resimemo.domain.ai.AiParseMode
import com.mttakao.resimemo.domain.ai.AiParseRuntimeConfig
import com.mttakao.resimemo.domain.ai.AiReparseButtonVisibility
import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.domain.ocr.OcrExtractionDebug
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptEditAiParseVisibilityTest {

    @After
    fun tearDown() {
        AiParseFeature.settingsEnabledOverride = null
    }

    @Test
    fun editViewModelShowFlag_falseWhenFeatureDisabled() {
        AiParseFeature.settingsEnabledOverride = false
        val config = AiParseRuntimeConfig(
            mode = AiParseMode.WHEN_NEEDED,
            endpointUrl = "https://example.com/parse",
            authToken = "token",
            timeoutSeconds = 15,
            appVersion = "0.5.0"
        )
        assertFalse(
            AiReparseButtonVisibility.shouldShow(config) &&
                config.endpointUrl.isNotBlank()
        )
    }

    @Test
    fun editViewModelShowFlag_trueWhenFullyConfigured() {
        AiParseFeature.settingsEnabledOverride = true
        val config = AiParseRuntimeConfig(
            mode = AiParseMode.WHEN_NEEDED,
            endpointUrl = "https://example.com/parse",
            authToken = "token",
            timeoutSeconds = 15,
            appVersion = "0.5.0"
        )
        assertTrue(AiReparseButtonVisibility.shouldShow(config))
    }

    @Test
    fun aiStatusMessage_hiddenWhenFeatureDisabled() {
        AiParseFeature.settingsEnabledOverride = false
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
        assertNull(ReceiptEditViewModel.resolveAiParseStatusMessage(data))
    }
}
