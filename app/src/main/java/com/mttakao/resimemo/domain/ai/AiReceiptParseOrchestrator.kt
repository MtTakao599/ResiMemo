package com.mttakao.resimemo.domain.ai

import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.net.URL

class AiReceiptParseOrchestrator(
    private val validator: AiReceiptParseValidator = AiReceiptParseValidator()
) {

    /**
     * AI解析を試み、失敗時は必ずローカル解析結果を返す。CancellationException のみ再throw。
     */
    suspend fun tryEnhanceWithAi(
        localData: OcrExtractedData,
        categoryPaths: List<String>,
        appVersion: String,
        aiParseMode: AiParseMode,
        endpointUrl: String,
        timeoutSeconds: Int,
        authToken: String = "",
        forceRun: Boolean = false,
        aiParseSettingsEnabled: Boolean = AiParseFeature.isSettingsEnabled,
        parserFactory: (String, Int, String) -> ReceiptAiParser = { url, timeout, token ->
            HttpReceiptAiParser(url, timeout * 1000, authToken = token)
        },
        onStep: (String) -> Unit = {},
        onLog: (String) -> Unit = {}
    ): OcrExtractedData {
        return try {
            integrateInternal(
                localData = localData,
                categoryPaths = categoryPaths,
                appVersion = appVersion,
                aiParseMode = aiParseMode,
                endpointUrl = endpointUrl,
                timeoutSeconds = timeoutSeconds,
                authToken = authToken,
                forceRun = forceRun,
                aiParseSettingsEnabled = aiParseSettingsEnabled,
                parserFactory = parserFactory,
                onStep = onStep,
                onLog = onLog
            ).data
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val reason = "${e.javaClass.simpleName}: ${e.message ?: "不明なエラー"}"
            onLog("AI解析: 未処理例外 → fallback ($reason)")
            onStep("AI解析失敗(fallback): $reason")
            fallback(localData, reason, e.javaClass.simpleName, onLog)
        }
    }

    internal suspend fun integrateInternal(
        localData: OcrExtractedData,
        categoryPaths: List<String>,
        appVersion: String,
        aiParseMode: AiParseMode,
        endpointUrl: String,
        timeoutSeconds: Int,
        authToken: String,
        forceRun: Boolean,
        aiParseSettingsEnabled: Boolean,
        parserFactory: (String, Int, String) -> ReceiptAiParser,
        onStep: (String) -> Unit,
        onLog: (String) -> Unit
    ): AiIntegrationResult = withContext(Dispatchers.Default) {
        onLog(
            "AI解析開始 mode=$aiParseMode forceRun=$forceRun " +
                "endpointConfigured=${endpointUrl.isNotBlank()} timeout=${timeoutSeconds}s"
        )
        onStep("AI解析開始 (mode=${aiParseMode.label}, timeout=${timeoutSeconds}s)")

        if (!aiParseSettingsEnabled) {
            onLog("AI解析: ビルド設定で無効（ローカル解析のみ）")
            onStep("AI解析: 無効（release / 開発者向けβ OFF）")
            return@withContext AiIntegrationResult.Fallback(
                data = localData,
                reason = "AI解析無効（ビルド設定）"
            )
        }

        if (aiParseMode == AiParseMode.OFF && !forceRun) {
            onLog("AI解析: OFF → ローカル解析のみ")
            onStep("AI解析: OFF（ローカル解析のみ）")
            return@withContext AiIntegrationResult.Fallback(
                data = AiReceiptResultMapper.withAiDebugSkipped(
                    localData = localData,
                    enabled = false,
                    endpointConfigured = endpointUrl.isNotBlank(),
                    reason = "AI解析OFF"
                ),
                reason = "AI解析OFF"
            )
        }

        val trimmedEndpoint = endpointUrl.trim()
        if (trimmedEndpoint.isEmpty()) {
            onLog("AI解析: エンドポイント未設定 → fallback")
            onStep("AI解析エンドポイント未設定")
            return@withContext AiIntegrationResult.Fallback(
                data = AiReceiptResultMapper.withAiDebugSkipped(
                    localData = localData,
                    enabled = aiParseMode.isEnabled,
                    endpointConfigured = false,
                    reason = "AI解析エンドポイント未設定"
                ),
                reason = "AI解析エンドポイント未設定"
            )
        }

        val trimmedToken = authToken.trim()
        if (trimmedToken.isEmpty()) {
            onLog("AI解析: トークン未設定 → fallback")
            onStep("AI解析トークン未設定")
            return@withContext AiIntegrationResult.Fallback(
                data = AiReceiptResultMapper.withAiDebugSkipped(
                    localData = localData,
                    enabled = aiParseMode.isEnabled,
                    endpointConfigured = true,
                    reason = "AI解析トークン未設定"
                ),
                reason = "AI解析トークン未設定"
            )
        }

        if (!forceRun && aiParseMode == AiParseMode.WHEN_NEEDED) {
            val need = AiParseNeedEvaluator.evaluate(localData)
            if (!need.needed) {
                val reason = "ローカル解析で十分（${need.skipSummary}）"
                onLog("AI解析: 必要時モードでスキップ → $reason")
                onStep("AI解析: スキップ（$reason）")
                return@withContext AiIntegrationResult.Fallback(
                    data = AiReceiptResultMapper.withAiDebugSkipped(
                        localData = localData,
                        enabled = true,
                        endpointConfigured = true,
                        reason = reason,
                        skippedByPolicy = true,
                        skipReason = need.skipSummary,
                        triggerReason = null
                    ),
                    reason = reason
                )
            }
            onLog("AI解析: 必要時モードで実行（${need.triggerSummary}）")
            onStep("AI解析: 必要時モードで実行（${need.triggerSummary}）")
        }

        val dataForAi = when {
            forceRun -> localData.copy(
                debug = localData.debug.copy(aiParseTriggerReason = "手動再解析")
            )
            aiParseMode == AiParseMode.WHEN_NEEDED -> {
                val need = AiParseNeedEvaluator.evaluate(localData)
                localData.copy(
                    debug = localData.debug.copy(aiParseTriggerReason = need.triggerSummary)
                )
            }
            else -> localData
        }

        if (!EndpointUrlValidator.isValidHttpUrl(trimmedEndpoint)) {
            onLog("AI解析: 不正URL → fallback")
            onStep("AI解析: 不正なエンドポイントURL")
            return@withContext AiIntegrationResult.Fallback(
                data = AiReceiptResultMapper.withAiDebugFailed(
                    localData = dataForAi,
                    reason = "不正なエンドポイントURL",
                    exceptionClassName = "MalformedURLException"
                ),
                reason = "不正なエンドポイントURL",
                exceptionClass = "MalformedURLException"
            )
        }

        onLog("AI解析: リクエスト送信 endpoint=$trimmedEndpoint")
        onStep("AI解析: リクエスト送信中…")

        val request = runCatching {
            AiReceiptParseRequest(
                ocrText = dataForAi.rawText,
                localCandidate = AiReceiptResultMapper.toLocalCandidate(dataForAi),
                categoryPaths = categoryPaths,
                appVersion = appVersion
            )
        }.getOrElse { e ->
            onLog("AI解析: リクエスト構築失敗 → fallback (${e.javaClass.simpleName})")
            return@withContext AiIntegrationResult.Fallback(
                data = fallback(dataForAi, "リクエスト構築失敗: ${e.message}", e.javaClass.simpleName, onLog),
                reason = e.message ?: "リクエスト構築失敗",
                exceptionClass = e.javaClass.simpleName
            )
        }

        val parser = runCatching {
            parserFactory(trimmedEndpoint, timeoutSeconds, trimmedToken)
        }.getOrElse { e ->
            onLog("AI解析: パーサー生成失敗 → fallback (${e.javaClass.simpleName})")
            return@withContext AiIntegrationResult.Fallback(
                data = fallback(dataForAi, "パーサー生成失敗: ${e.message}", e.javaClass.simpleName, onLog),
                reason = e.message ?: "パーサー生成失敗",
                exceptionClass = e.javaClass.simpleName
            )
        }

        val timeoutMs = (timeoutSeconds.coerceAtLeast(1)) * 1000L
        val parseResult = runCatching {
            withTimeout(timeoutMs) {
                parser.parse(request)
            }
        }

        val response = when {
            parseResult.isSuccess -> parseResult.getOrThrow()
            parseResult.exceptionOrNull() is TimeoutCancellationException -> {
                onLog("AI解析: タイムアウト → fallback")
                onStep("AI解析失敗: タイムアウト（${timeoutSeconds}秒）")
                return@withContext AiIntegrationResult.Fallback(
                    data = fallback(
                        dataForAi,
                        "タイムアウト（${timeoutSeconds}秒）",
                        "TimeoutCancellationException",
                        onLog
                    ),
                    reason = "タイムアウト（${timeoutSeconds}秒）",
                    exceptionClass = "TimeoutCancellationException"
                )
            }
            parseResult.exceptionOrNull() is CancellationException -> {
                throw parseResult.exceptionOrNull() as CancellationException
            }
            else -> {
                val e = parseResult.exceptionOrNull()!!
                val reason = when (e) {
                    is ReceiptAiParserException -> e.message ?: "通信失敗"
                    else -> "${e.javaClass.simpleName}: ${e.message ?: "通信失敗"}"
                }
                onLog("AI解析失敗 → fallback ($reason)")
                onStep("AI解析失敗: $reason")
                return@withContext AiIntegrationResult.Fallback(
                    data = fallback(dataForAi, reason, e.javaClass.simpleName, onLog),
                    reason = reason,
                    exceptionClass = e.javaClass.simpleName
                )
            }
        }

        onLog("AI解析: レスポンス受信 confidence=${response.confidence}")
        onStep("AI解析: レスポンス受信（confidence=${response.confidence}）")

        val rawJsonPreview = runCatching { responseToJsonPreview(response) }.getOrDefault("")
        val validation = runCatching { validator.validate(response) }.getOrElse { e ->
            onLog("AI解析: 検証失敗 → fallback (${e.javaClass.simpleName})")
            return@withContext AiIntegrationResult.Fallback(
                data = fallback(dataForAi, "検証処理失敗: ${e.message}", e.javaClass.simpleName, onLog),
                reason = e.message ?: "検証処理失敗",
                exceptionClass = e.javaClass.simpleName
            )
        }

        if (!validation.isAdoptable) {
            val reason = validation.reasons.joinToString("; ")
            onLog("AI解析: 結果不採用 → fallback ($reason)")
            onStep("AI解析結果を不採用: $reason")
            return@withContext AiIntegrationResult.Fallback(
                data = AiReceiptResultMapper.withAiDebugRejected(
                    localData = dataForAi,
                    validation = validation,
                    rawJsonPreview = rawJsonPreview,
                    aiResponse = response
                ),
                reason = reason
            )
        }

        onLog("AI解析: 採用")
        onStep("AI解析を採用")
        AiIntegrationResult.Adopted(
            data = AiReceiptResultMapper.mergeAiResult(
                localData = dataForAi,
                aiResponse = response,
                validation = validation,
                rawJsonPreview = rawJsonPreview
            )
        )
    }

    private fun fallback(
        localData: OcrExtractedData,
        reason: String,
        exceptionClass: String?,
        onLog: (String) -> Unit
    ): OcrExtractedData {
        onLog("AI解析 fallback理由: $reason (exception=$exceptionClass)")
        return AiReceiptResultMapper.withAiDebugFailed(
            localData = localData,
            reason = reason,
            exceptionClassName = exceptionClass
        )
    }

    private fun responseToJsonPreview(response: AiReceiptParseResponse): String {
        val json = JSONObject().apply {
            put("storeName", response.storeName)
            put("purchasedAt", response.purchasedAt)
            put("subtotalAmount", response.subtotalAmount)
            put("taxAmount", response.taxAmount)
            put("totalAmount", response.totalAmount)
            put("paymentAmount", response.paymentAmount)
            put("confidence", response.confidence)
            put("warnings", org.json.JSONArray(response.warnings))
        }
        return json.toString()
    }
}

object EndpointUrlValidator {
    fun isValidHttpUrl(url: String): Boolean = runCatching {
        val parsed = URL(url.trim())
        parsed.protocol.lowercase() in setOf("http", "https") && parsed.host.isNotEmpty()
    }.getOrDefault(false)
}
