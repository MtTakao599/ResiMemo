package com.mttakao.resimemo.domain.ai

import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.domain.ocr.OcrExtractionDebug
import com.mttakao.resimemo.domain.ocr.OcrLineItem
import com.mttakao.resimemo.domain.ocr.OcrLineItemConfidence
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * 開発者向け HTTP AI 解析（endpoint/token）のオーケストレーター単体テスト。
 * release ビルドでも [DeveloperAiParseTestSupport] で有効化して検証する。
 * ビルド設定による無効化は [AiParseFeatureTest] を参照。
 */
class AiReceiptParseOrchestratorTest {

    private val orchestrator = AiReceiptParseOrchestrator()
    private val authToken = "test-token"

    @Before
    fun enableDeveloperAiParse() {
        DeveloperAiParseTestSupport.enableDeveloperAiParse()
    }

    @After
    fun tearDown() {
        DeveloperAiParseTestSupport.reset()
    }

    private val localData = OcrExtractedData(
        rawText = "テストレシート\n合計 440",
        storeName = "ローカル店",
        purchasedAt = null,
        totalAmount = 440,
        subtotalAmount = 400,
        taxAmount = 40,
        lineItems = listOf(
            OcrLineItem(name = "ローカル商品", amount = 440)
        ),
        debug = OcrExtractionDebug()
    )

    @Test
    fun skipsWhenAiParseDisabled() = runTest {
        var factoryCalled = false
        val result = orchestrator.tryEnhanceWithAi(
            localData = localData,
            categoryPaths = emptyList(),
            appVersion = "0.5.0",
            aiParseMode = AiParseMode.OFF,
            endpointUrl = "https://example.com/parse",
            authToken = authToken,
            timeoutSeconds = 15,
            parserFactory = { _, _, _ ->
                factoryCalled = true
                error("parser must not be called when AI is OFF")
            }
        )
        assertFalse(factoryCalled)
        assertEquals("ローカル店", result.storeName)
        assertFalse(result.debug.aiParseAttempted)
        assertEquals("AI解析OFF", result.debug.aiParseRejectedReason)
    }

    @Test
    fun skipsWhenEndpointNotConfigured() = runTest {
        var factoryCalled = false
        val result = orchestrator.tryEnhanceWithAi(
            localData = localData,
            categoryPaths = emptyList(),
            appVersion = "0.5.0",
            aiParseMode = AiParseMode.ALWAYS,
            endpointUrl = "",
            timeoutSeconds = 15,
            parserFactory = { _, _, _ ->
                factoryCalled = true
                error("parser must not be called when endpoint is empty")
            }
        )
        assertFalse(factoryCalled)
        assertEquals("ローカル店", result.storeName)
        assertFalse(result.debug.aiParseAttempted)
        assertEquals("AI解析エンドポイント未設定", result.debug.aiParseRejectedReason)
    }

    @Test
    fun fallsBackOnInvalidEndpointWithoutCallingParser() = runTest {
        var factoryCalled = false
        val result = orchestrator.tryEnhanceWithAi(
            localData = localData,
            categoryPaths = emptyList(),
            appVersion = "0.5.0",
            aiParseMode = AiParseMode.ALWAYS,
            endpointUrl = "not-a-valid-url",
            authToken = authToken,
            timeoutSeconds = 15,
            parserFactory = { _, _, _ ->
                factoryCalled = true
                error("parser must not be called for invalid URL")
            }
        )
        assertFalse(factoryCalled)
        assertEquals("ローカル店", result.storeName)
        assertFalse(result.debug.aiParseAdopted)
        assertEquals("不正なエンドポイントURL", result.debug.aiParseRejectedReason)
    }

    @Test
    fun adoptsValidAiResponse() = runTest {
        val fakeParser = FakeReceiptAiParser(response = FakeReceiptAiParser.DEFAULT_RESPONSE)
        val result = orchestrator.tryEnhanceWithAi(
            localData = localData,
            categoryPaths = listOf("食費 > 食材 > 野菜"),
            appVersion = "0.5.0",
            aiParseMode = AiParseMode.ALWAYS,
            endpointUrl = "https://example.com/parse",
            authToken = authToken,
            timeoutSeconds = 15,
            parserFactory = { _, _, _ -> fakeParser }
        )
        assertTrue(result.debug.aiParseAdopted)
        assertEquals("テスト店", result.storeName)
        assertEquals(4, result.lineItems.size)
        assertEquals("テストレシート\n合計 440", result.rawText)
        assertNotNull(fakeParser.lastRequest)
        assertTrue(fakeParser.lastRequest!!.ocrText.contains("テストレシート"))
    }

    @Test
    fun fallsBackOnInvalidAiResponse() = runTest {
        val invalidResponse = AiReceiptParseResponse(
            storeName = "AI店",
            purchasedAt = null,
            subtotalAmount = 100,
            taxAmount = 10,
            totalAmount = 999,
            paymentAmount = null,
            items = listOf(AiReceiptItem(name = "A", amount = 100)),
            confidence = "HIGH",
            warnings = emptyList()
        )
        val fakeParser = FakeReceiptAiParser(response = invalidResponse)
        val result = orchestrator.tryEnhanceWithAi(
            localData = localData,
            categoryPaths = emptyList(),
            appVersion = "0.5.0",
            aiParseMode = AiParseMode.ALWAYS,
            endpointUrl = "https://example.com/parse",
            authToken = authToken,
            timeoutSeconds = 15,
            parserFactory = { _, _, _ -> fakeParser }
        )
        assertFalse(result.debug.aiParseAdopted)
        assertEquals("ローカル店", result.storeName)
        assertTrue(result.debug.aiParseRejectedReason?.isNotBlank() == true)
    }

    @Test
    fun fallsBackOnParserIOException() = runTest {
        val fakeParser = FakeReceiptAiParser(
            error = ReceiptAiParserException("通信失敗", IOException("network down"))
        )
        val result = orchestrator.tryEnhanceWithAi(
            localData = localData,
            categoryPaths = emptyList(),
            appVersion = "0.5.0",
            aiParseMode = AiParseMode.ALWAYS,
            endpointUrl = "https://example.com/parse",
            authToken = authToken,
            timeoutSeconds = 15,
            parserFactory = { _, _, _ -> fakeParser }
        )
        assertFalse(result.debug.aiParseAdopted)
        assertEquals("ローカル店", result.storeName)
        assertEquals("通信失敗", result.debug.aiParseRejectedReason)
        assertEquals("ReceiptAiParserException", result.debug.aiParseFailureException)
    }

    @Test
    fun fallsBackOnTimeout() = runTest {
        val hangingParser = object : ReceiptAiParser {
            override suspend fun parse(request: AiReceiptParseRequest): AiReceiptParseResponse {
                delay(Long.MAX_VALUE)
                error("unreachable")
            }
        }
        val result = orchestrator.tryEnhanceWithAi(
            localData = localData,
            categoryPaths = emptyList(),
            appVersion = "0.5.0",
            aiParseMode = AiParseMode.ALWAYS,
            endpointUrl = "https://example.com/parse",
            authToken = authToken,
            timeoutSeconds = 1,
            parserFactory = { _, _, _ -> hangingParser }
        )
        assertFalse(result.debug.aiParseAdopted)
        assertEquals("ローカル店", result.storeName)
        assertEquals("タイムアウト（1秒）", result.debug.aiParseRejectedReason)
        assertEquals("TimeoutCancellationException", result.debug.aiParseFailureException)
    }

    @Test
    fun fallsBackOnHttp500() = runTest {
        val fakeParser = FakeReceiptAiParser(
            error = ReceiptAiParserException("HTTP 500: Internal Server Error")
        )
        val result = orchestrator.tryEnhanceWithAi(
            localData = localData,
            categoryPaths = emptyList(),
            appVersion = "0.5.0",
            aiParseMode = AiParseMode.ALWAYS,
            endpointUrl = "https://example.com/parse",
            authToken = authToken,
            timeoutSeconds = 15,
            parserFactory = { _, _, _ -> fakeParser }
        )
        assertFalse(result.debug.aiParseAdopted)
        assertEquals("ローカル店", result.storeName)
        assertTrue(result.debug.aiParseRejectedReason?.contains("HTTP 500") == true)
    }

    @Test
    fun fallsBackOnInvalidJson() = runTest {
        val fakeParser = FakeReceiptAiParser(
            error = ReceiptAiParserException("JSON parse失敗")
        )
        val result = orchestrator.tryEnhanceWithAi(
            localData = localData,
            categoryPaths = emptyList(),
            appVersion = "0.5.0",
            aiParseMode = AiParseMode.ALWAYS,
            endpointUrl = "https://example.com/parse",
            authToken = authToken,
            timeoutSeconds = 15,
            parserFactory = { _, _, _ -> fakeParser }
        )
        assertFalse(result.debug.aiParseAdopted)
        assertEquals("ローカル店", result.storeName)
    }

    @Test
    fun neverThrowsOnUnexpectedParserFailure() = runTest {
        val throwingParser = object : ReceiptAiParser {
            override suspend fun parse(request: AiReceiptParseRequest): AiReceiptParseResponse {
                throw RuntimeException("unexpected crash")
            }
        }
        val result = orchestrator.tryEnhanceWithAi(
            localData = localData,
            categoryPaths = emptyList(),
            appVersion = "0.5.0",
            aiParseMode = AiParseMode.ALWAYS,
            endpointUrl = "https://example.com/parse",
            authToken = authToken,
            timeoutSeconds = 15,
            parserFactory = { _, _, _ -> throwingParser }
        )
        assertEquals("ローカル店", result.storeName)
        assertFalse(result.debug.aiParseAdopted)
        assertEquals("RuntimeException", result.debug.aiParseFailureException)
    }

    @Test
    fun skipsWhenTokenNotConfigured() = runTest {
        var factoryCalled = false
        val result = orchestrator.tryEnhanceWithAi(
            localData = localData,
            categoryPaths = emptyList(),
            appVersion = "0.5.0",
            aiParseMode = AiParseMode.ALWAYS,
            endpointUrl = "https://example.com/parse",
            authToken = "",
            timeoutSeconds = 15,
            parserFactory = { _, _, _ ->
                factoryCalled = true
                error("parser must not be called when token is empty")
            }
        )
        assertFalse(factoryCalled)
        assertEquals("AI解析トークン未設定", result.debug.aiParseRejectedReason)
    }

    @Test
    fun fallsBackOnHttp401() = runTest {
        val fakeParser = FakeReceiptAiParser(
            error = ReceiptAiParserException("HTTP 401: {\"error\":\"unauthorized\"}")
        )
        val result = orchestrator.tryEnhanceWithAi(
            localData = localData,
            categoryPaths = emptyList(),
            appVersion = "0.5.0",
            aiParseMode = AiParseMode.ALWAYS,
            endpointUrl = "https://example.com/parse",
            authToken = authToken,
            timeoutSeconds = 15,
            parserFactory = { _, _, _ -> fakeParser }
        )
        assertFalse(result.debug.aiParseAdopted)
        assertEquals("ローカル店", result.storeName)
        assertTrue(result.debug.aiParseRejectedReason?.contains("HTTP 401") == true)
    }

    @Test
    fun skipsWhenWhenNeededAndLocalSufficient() = runTest {
        var factoryCalled = false
        val sufficientLocal = OcrExtractedData(
            rawText = "テストレシート\n合計 440",
            storeName = "ローカル店",
            purchasedAt = 1_700_000_000_000L,
            totalAmount = 440,
            subtotalAmount = 400,
            taxAmount = 40,
            lineItems = listOf(OcrLineItem(name = "ローカル商品", amount = 400)),
            debug = OcrExtractionDebug(itemConfidence = OcrLineItemConfidence.HIGH)
        )
        val result = orchestrator.tryEnhanceWithAi(
            localData = sufficientLocal,
            categoryPaths = emptyList(),
            appVersion = "0.5.0",
            aiParseMode = AiParseMode.WHEN_NEEDED,
            endpointUrl = "https://example.com/parse",
            authToken = authToken,
            timeoutSeconds = 15,
            parserFactory = { _, _, _ ->
                factoryCalled = true
                error("parser must not be called when local is sufficient")
            }
        )
        assertFalse(factoryCalled)
        assertTrue(result.debug.aiParseSkippedByPolicy)
        assertEquals("ローカル店", result.storeName)
    }

    @Test
    fun runsWhenWhenNeededAndStoreMissing() = runTest {
        var factoryCalled = false
        val insufficientLocal = localData.copy(storeName = "")
        val fakeParser = FakeReceiptAiParser(response = FakeReceiptAiParser.DEFAULT_RESPONSE)
        val result = orchestrator.tryEnhanceWithAi(
            localData = insufficientLocal,
            categoryPaths = emptyList(),
            appVersion = "0.5.0",
            aiParseMode = AiParseMode.WHEN_NEEDED,
            endpointUrl = "https://example.com/parse",
            authToken = authToken,
            timeoutSeconds = 15,
            parserFactory = { _, _, _ ->
                factoryCalled = true
                fakeParser
            }
        )
        assertTrue(factoryCalled)
        assertTrue(result.debug.aiParseAttempted)
    }
}
