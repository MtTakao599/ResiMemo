package com.mttakao.resimemo.ui.screens.receipt

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mttakao.resimemo.BuildConfig
import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.data.preferences.AppPreferences
import com.mttakao.resimemo.domain.ai.AiParseFeature
import com.mttakao.resimemo.domain.ai.AiParseMode
import com.mttakao.resimemo.domain.ai.AiReparseButtonVisibility
import com.mttakao.resimemo.domain.ai.AiReceiptParseOrchestrator
import com.mttakao.resimemo.domain.ai.AiReceiptResultMapper
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.ocr.OcrEngine
import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.domain.ocr.OcrProcessor
import com.mttakao.resimemo.domain.ocr.OcrQualityScore
import com.mttakao.resimemo.domain.ocr.OcrRecognizeResult
import com.mttakao.resimemo.domain.ocr.OcrResultQualityScorer
import com.mttakao.resimemo.util.CropConfidence
import com.mttakao.resimemo.util.OcrCandidateEvaluation
import com.mttakao.resimemo.util.OcrCandidateExtractionSummary
import com.mttakao.resimemo.domain.receipt.ReceiptTotalChecker
import com.mttakao.resimemo.util.OcrDebugAppInfo
import com.mttakao.resimemo.util.OcrDebugContext
import com.mttakao.resimemo.util.OcrDebugInputInfo
import com.mttakao.resimemo.util.OcrDebugTextFormatter
import com.mttakao.resimemo.util.OcrImageCandidate
import com.mttakao.resimemo.util.OcrImagePreprocessor
import com.mttakao.resimemo.util.ReceiptOcrImagePreparer
import com.mttakao.resimemo.util.WhiteRegionCropRect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.os.Build
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class OcrStatus {
    LOADING,
    SUCCESS,
    ERROR
}

data class ReceiptOcrUiState(
    val status: OcrStatus = OcrStatus.LOADING,
    val originalImagePath: String = "",
    val ocrImagePath: String = "",
    val guideImagePath: String = "",
    val whiteCropImagePath: String? = null,
    val ocrCandidates: List<OcrImageCandidate> = emptyList(),
    val ocrCandidateEvaluations: List<OcrCandidateEvaluation> = emptyList(),
    val ocrImageWasCropped: Boolean = false,
    val ocrImageSizeLabel: String = "",
    val originalImageSizeLabel: String = "",
    val guideCropped: Boolean = false,
    val whiteRegionDetected: Boolean = false,
    val whiteRegionScore: Float? = null,
    val whiteRegionFailureReason: String? = null,
    val whiteCropRect: WhiteRegionCropRect? = null,
    val cropConfidence: CropConfidence? = null,
    val shadowCorrectionApplied: Boolean = false,
    val averageLuminance: Float? = null,
    val selectedOcrSource: String = "",
    val selectedAdoptReason: String = "",
    val usedGuideFallback: Boolean = false,
    val extracted: OcrExtractedData? = null,
    val localOcrData: OcrExtractedData? = null,
    val errorMessage: String? = null,
    val progressLog: List<String> = emptyList(),
    val usedFallback: Boolean = false,
    val engine: OcrEngine? = null,
    val rawTextPreview: String = "",
    val snackbarMessage: String? = null,
    val isAiReparseRunning: Boolean = false,
    val showAiReparseButton: Boolean = false
)

class ReceiptOcrViewModel(
    private val appContext: Context,
    private val captureResult: ReceiptCaptureResult,
    private val runAllOcrCandidates: Boolean = false,
    private val aiParseMode: AiParseMode = AiParseMode.OFF,
    private val aiParseEndpoint: String = "",
    private val aiParseToken: String = "",
    private val aiParseTimeoutSeconds: Int = AppPreferences.DEFAULT_AI_PARSE_TIMEOUT_SECONDS,
    private val categoryRepository: CategoryRepository? = null
) : ViewModel() {

    private val aiOrchestrator = AiReceiptParseOrchestrator()

    private val showAiReparseButton = AiReparseButtonVisibility.shouldShow(
        mode = aiParseMode,
        endpointUrl = aiParseEndpoint,
        authToken = aiParseToken
    )

    private val ocrProcessor = OcrProcessor(appContext)
    private val _uiState = MutableStateFlow(
        ReceiptOcrUiState(
            originalImagePath = captureResult.originalImagePath,
            ocrImagePath = captureResult.ocrImagePath,
            guideImagePath = captureResult.guideImagePath,
            whiteCropImagePath = captureResult.whiteCropImagePath,
            ocrCandidates = captureResult.ocrCandidates,
            ocrImageWasCropped = captureResult.wasCropped,
            ocrImageSizeLabel = "${captureResult.ocrImageWidth}x${captureResult.ocrImageHeight}",
            originalImageSizeLabel = captureResult.originalImageSizeLabel,
            guideCropped = captureResult.guideCropped,
            whiteRegionDetected = captureResult.whiteRegionDetected,
            whiteRegionScore = captureResult.whiteRegionScore,
            whiteRegionFailureReason = captureResult.whiteRegionFailureReason,
            whiteCropRect = captureResult.whiteCropRect,
            cropConfidence = captureResult.cropConfidence,
            shadowCorrectionApplied = captureResult.shadowCorrectionApplied,
            averageLuminance = captureResult.averageLuminance,
            showAiReparseButton = showAiReparseButton
        )
    )
    val uiState: StateFlow<ReceiptOcrUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.Default) {
            val steps = mutableListOf<String>()
            fun appendStep(message: String) {
                steps.add(message)
                _uiState.update { it.copy(progressLog = steps.toList()) }
            }

            try {
                logPreprocessSteps(captureResult, ::appendStep)
                val selection = selectBestOcrCandidate(::appendStep)
                val localData = selection.selectedResult.data
                val enhanced = if (AiParseFeature.isSettingsEnabled) {
                    enhanceWithAiSafely(localData, ::appendStep)
                } else {
                    localData
                }
                _uiState.update {
                    it.copy(
                        status = OcrStatus.SUCCESS,
                        ocrImagePath = selection.selectedPath,
                        extracted = enhanced,
                        localOcrData = localData,
                        usedFallback = selection.selectedResult.usedFallback,
                        engine = selection.selectedResult.engine,
                        selectedOcrSource = selection.selectedLabel,
                        selectedAdoptReason = selection.adoptReason,
                        usedGuideFallback = selection.usedGuideFallback,
                        ocrCandidateEvaluations = selection.evaluations,
                        progressLog = steps,
                        snackbarMessage = resolveAiSnackbarMessage(enhanced)
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "OCR failed", e)
                _uiState.update {
                    it.copy(
                        status = OcrStatus.ERROR,
                        errorMessage = buildErrorMessage(e),
                        progressLog = steps
                    )
                }
            }
        }
    }

    private data class OcrSelection(
        val selectedResult: OcrRecognizeResult,
        val selectedPath: String,
        val selectedLabel: String,
        val adoptReason: String,
        val usedGuideFallback: Boolean,
        val evaluations: List<OcrCandidateEvaluation>
    )

    private suspend fun enhanceWithAiSafely(
        localData: OcrExtractedData,
        appendStep: (String) -> Unit,
        forceRun: Boolean = false
    ): OcrExtractedData {
        if (!AiParseFeature.isSettingsEnabled) return localData
        return try {
            enhanceWithAi(localData, appendStep, forceRun)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI解析: ViewModelで未捕捉例外 → fallback", e)
            appendStep("AI解析失敗(fallback): ${e.javaClass.simpleName}: ${e.message}")
            AiReceiptResultMapper.withAiDebugFailed(
                localData = localData,
                reason = e.message ?: "AI解析失敗",
                exceptionClassName = e.javaClass.simpleName
            )
        }
    }

    private suspend fun enhanceWithAi(
        localData: OcrExtractedData,
        appendStep: (String) -> Unit,
        forceRun: Boolean = false
    ): OcrExtractedData {
        val categoryPaths = runCatching {
            val categories = categoryRepository?.getAllActiveCategories().orEmpty()
            if (categories.isNotEmpty()) {
                CategoryIndex(categories).allSelectablePathLabels()
            } else {
                emptyList()
            }
        }.getOrElse { e ->
            Log.w(TAG, "AI解析: カテゴリ取得失敗（空リストで続行）", e)
            appendStep("AI解析: カテゴリ一覧取得失敗（続行）")
            emptyList()
        }
        val appVersion = runCatching {
            appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName
        }.getOrNull() ?: "unknown"

        return aiOrchestrator.tryEnhanceWithAi(
            localData = localData,
            categoryPaths = categoryPaths,
            appVersion = appVersion,
            aiParseMode = aiParseMode,
            endpointUrl = aiParseEndpoint,
            authToken = aiParseToken,
            timeoutSeconds = aiParseTimeoutSeconds,
            forceRun = forceRun,
            onStep = appendStep,
            onLog = { message -> Log.d(TAG, message) }
        )
    }

    private fun resolveAiSnackbarMessage(enhanced: OcrExtractedData): String? {
        if (!showAiReparseButton) return null
        return null
    }

    fun consumeSnackbarMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun buildOcrDebugText(): String? {
        val extracted = _uiState.value.extracted ?: return null
        return OcrDebugTextFormatter.format(buildOcrDebugContext(extracted))
    }

    private fun buildOcrDebugContext(extracted: OcrExtractedData): OcrDebugContext {
        val state = _uiState.value
        val packageInfo = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        @Suppress("DEPRECATION")
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode
        } else {
            packageInfo.versionCode.toLong()
        }
        val timestamp = LocalDateTime.now().format(
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.JAPAN)
        )
        val totalCheck = ReceiptTotalChecker.evaluate(
            itemSum = extracted.lineItems.sumOf { it.amount ?: 0 },
            itemCount = extracted.lineItems.size,
            taxAmount = extracted.taxAmount,
            totalAmount = extracted.totalAmount,
            missingItemAmountCount = extracted.debug.missingAmountCount
        )
        return OcrDebugContext(
            appInfo = OcrDebugAppInfo(
                appName = appContext.applicationInfo.loadLabel(appContext.packageManager).toString(),
                versionName = packageInfo.versionName.orEmpty(),
                versionCode = versionCode,
                buildType = if (BuildConfig.DEBUG) "debug" else "release",
                isDebugBuild = BuildConfig.DEBUG,
                manufacturer = Build.MANUFACTURER,
                model = Build.MODEL,
                androidVersion = Build.VERSION.RELEASE,
                timestamp = timestamp
            ),
            inputInfo = OcrDebugInputInfo(
                captureSource = captureResult.captureSource,
                usedCameraX = captureResult.captureSource == "camera",
                originalImagePath = state.originalImagePath,
                ocrImagePath = state.ocrImagePath,
                guideImagePath = state.guideImagePath,
                whiteCropImagePath = state.whiteCropImagePath,
                originalImageSizeLabel = state.originalImageSizeLabel,
                ocrImageSizeLabel = state.ocrImageSizeLabel,
                ocrImageWasCropped = state.ocrImageWasCropped,
                guideCropped = state.guideCropped,
                whiteRegionDetected = state.whiteRegionDetected,
                whiteRegionScore = state.whiteRegionScore,
                whiteRegionFailureReason = state.whiteRegionFailureReason,
                shadowCorrectionApplied = state.shadowCorrectionApplied,
                averageLuminance = state.averageLuminance,
                cropConfidence = state.cropConfidence?.name,
                whiteCropRect = state.whiteCropRect?.let { rect ->
                    "left=${rect.left},top=${rect.top},right=${rect.right},bottom=${rect.bottom}"
                },
                selectedOcrVariant = state.selectedOcrSource,
                ocrVariantCandidates = state.ocrCandidates.map { "${it.label}(${it.id})" },
                usedGuideFallback = state.usedGuideFallback,
                ocrEngine = state.engine,
                usedLatinFallback = state.usedFallback
            ),
            extracted = extracted,
            progressLog = state.progressLog,
            totalCheck = totalCheck,
            ocrCandidateEvaluations = state.ocrCandidateEvaluations,
            selectedAdoptReason = state.selectedAdoptReason
        )
    }

    fun requestAiReparse() {
        if (!AiParseFeature.isSettingsEnabled || !showAiReparseButton) return
        val local = _uiState.value.localOcrData ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val steps = _uiState.value.progressLog.toMutableList()
            fun appendStep(message: String) {
                steps.add(message)
                _uiState.update { it.copy(progressLog = steps.toList()) }
            }
            _uiState.update { it.copy(isAiReparseRunning = true) }
            appendStep("AI再解析: 手動実行")
            try {
                val enhanced = enhanceWithAiSafely(local, ::appendStep, forceRun = true)
                _uiState.update {
                    it.copy(
                        extracted = enhanced,
                        isAiReparseRunning = false,
                        progressLog = steps,
                        snackbarMessage = resolveAiReparseSnackbarMessage(enhanced)
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                _uiState.update { it.copy(isAiReparseRunning = false) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI再解析失敗", e)
                appendStep("AI再解析失敗: ${e.message}")
                _uiState.update {
                    it.copy(
                        isAiReparseRunning = false,
                        progressLog = steps,
                        snackbarMessage = "AI再解析に失敗しました"
                    )
                }
            }
        }
    }

    private fun resolveAiReparseSnackbarMessage(enhanced: OcrExtractedData): String? =
        when {
            enhanced.debug.aiParseAdopted -> "AI解析結果を反映しました"
            enhanced.debug.aiParseAttempted && !enhanced.debug.aiParseAdopted ->
                "AI解析結果は不整合のため、ローカル解析結果のままです"
            else -> null
        }

    private suspend fun selectBestOcrCandidate(appendStep: (String) -> Unit): OcrSelection {
        val primary = captureResult.ocrCandidates.firstOrNull()
            ?: OcrImageCandidate(
                id = "fallback",
                label = "default",
                path = captureResult.ocrImagePath,
                priority = 1
            )

        val results = mutableListOf<Pair<OcrImageCandidate, OcrRecognizeResult>>()

        appendStep("OCR候補を実行: ${primary.label}")
        val primaryResult = ocrProcessor.recognize(primary.path, onStep = appendStep)
        results.add(primary to primaryResult)
        appendStep("${primary.label} スコア=${OcrResultQualityScorer.score(primaryResult.data)}")

        val additionalIds = resolveAdditionalCandidateIds(
            primary = primary,
            primaryResult = primaryResult
        )
        for (candidateId in additionalIds) {
            if (results.any { it.first.id == candidateId }) continue
            val candidate = ReceiptOcrImagePreparer.ensureCandidate(
                context = appContext,
                guideOcrImagePath = captureResult.guideOcrImagePath,
                candidateId = candidateId
            ) ?: continue
            appendStep("追加OCR候補を実行: ${candidate.label}")
            val result = ocrProcessor.recognize(candidate.path, onStep = appendStep)
            results.add(candidate to result)
            appendStep("${candidate.label} スコア=${OcrResultQualityScorer.score(result.data)}")
        }

        var bestCandidate = results.first().first
        var bestResult = results.first().second
        var bestQuality = OcrResultQualityScorer.scoreDetailed(bestResult.data)

        results.drop(1).forEach { (candidate, result) ->
            val quality = OcrResultQualityScorer.scoreDetailed(result.data)
            if (OcrResultQualityScorer.isPreferred(
                    candidateQuality = quality,
                    candidateData = result.data,
                    candidate = candidate,
                    incumbentQuality = bestQuality,
                    incumbentData = bestResult.data,
                    incumbentCandidate = bestCandidate
                )
            ) {
                bestQuality = quality
                bestCandidate = candidate
                bestResult = result
            }
        }

        var selectedCandidate = bestCandidate
        var selectedResult = bestResult
        var usedGuideFallback = false
        var adoptReason = buildAdoptReason(
            runAllOcrCandidates = runAllOcrCandidates,
            additionalCount = additionalIds.size,
            bestLabel = bestCandidate.label,
            bestScore = bestQuality.total,
            bestPriority = bestCandidate.priority,
            totalCheckOk = bestQuality.totalCheckOk
        )

        if (selectedCandidate.id != OcrImageCandidate.ID_ORIGINAL &&
            OcrResultQualityScorer.suggestsNarrowCrop(selectedResult.data)
        ) {
            val originalCandidate = results.firstOrNull { it.first.id == OcrImageCandidate.ID_ORIGINAL }?.first
                ?: ReceiptOcrImagePreparer.ensureCandidate(
                    context = appContext,
                    guideOcrImagePath = captureResult.guideOcrImagePath,
                    candidateId = OcrImageCandidate.ID_ORIGINAL
                )
            if (originalCandidate != null) {
                appendStep("狭cropを疑い original で再比較")
                val originalPair = results.firstOrNull { it.first.id == originalCandidate.id }
                    ?: run {
                        appendStep("追加OCR候補を実行: ${originalCandidate.label}")
                        val originalResult = ocrProcessor.recognize(originalCandidate.path, onStep = appendStep)
                        results.add(originalCandidate to originalResult)
                        originalCandidate to originalResult
                    }
                val originalQuality = OcrResultQualityScorer.scoreDetailed(originalPair.second.data)
                if (OcrResultQualityScorer.isPreferred(
                        candidateQuality = originalQuality,
                        candidateData = originalPair.second.data,
                        candidate = originalPair.first,
                        incumbentQuality = bestQuality,
                        incumbentData = selectedResult.data,
                        incumbentCandidate = selectedCandidate
                    ) || originalQuality.total >= bestQuality.total
                ) {
                    selectedCandidate = originalPair.first
                    selectedResult = originalPair.second
                    usedGuideFallback = true
                    adoptReason = "狭cropフォールバック（original=${originalQuality.total}点 >= ${bestQuality.total}点）"
                }
            }
        }

        appendStep("採用: ${selectedCandidate.label}（$adoptReason）")

        val evaluations = results.map { (candidate, result) ->
            val quality = OcrResultQualityScorer.scoreDetailed(result.data)
            val adopted = candidate.id == selectedCandidate.id
            OcrCandidateEvaluation(
                candidate = candidate,
                score = quality.total,
                positives = quality.positives,
                penalties = quality.penalties,
                adopted = adopted,
                rejectReason = if (adopted) null else buildRejectReason(quality, bestQuality.total),
                ocrCharCount = result.data.rawText.length,
                extractionSummary = buildExtractionSummary(result.data, quality.totalCheckOk)
            )
        }

        return OcrSelection(
            selectedResult = selectedResult,
            selectedPath = selectedCandidate.path,
            selectedLabel = selectedCandidate.label,
            adoptReason = adoptReason,
            usedGuideFallback = usedGuideFallback,
            evaluations = evaluations
        )
    }

    private fun resolveAdditionalCandidateIds(
        primary: OcrImageCandidate,
        primaryResult: OcrRecognizeResult
    ): List<String> {
        if (runAllOcrCandidates) {
            return OcrImageCandidate.ALL_VARIANT_IDS.filter { it != primary.id }
        }

        val quality = OcrResultQualityScorer.scoreDetailed(primaryResult.data)
        if (!OcrResultQualityScorer.needsAdditionalCandidates(quality, primaryResult.data)) {
            return emptyList()
        }

        return OcrImageCandidate.ALL_VARIANT_IDS.filter { it != primary.id }
    }

    private fun buildExtractionSummary(
        data: OcrExtractedData,
        totalCheckOk: Boolean
    ): OcrCandidateExtractionSummary =
        OcrCandidateExtractionSummary(
            storeName = data.storeName,
            dateDisplay = data.dateDisplayText,
            totalAmount = data.totalAmount,
            taxAmount = data.taxAmount,
            itemCount = data.lineItems.size,
            totalCheckOk = totalCheckOk,
            confidence = data.debug.itemConfidence
        )

    private fun buildAdoptReason(
        runAllOcrCandidates: Boolean,
        additionalCount: Int,
        bestLabel: String,
        bestScore: Int,
        bestPriority: Int,
        totalCheckOk: Boolean
    ): String {
        val totalCheckNote = if (totalCheckOk) "、合計チェックOK" else ""
        return when {
            runAllOcrCandidates ->
                "デバッグ比較モード（${bestLabel}が最高${bestScore}点$totalCheckNote）"
            additionalCount > 0 ->
                "画像補正候補${additionalCount}件を比較（${bestLabel}が最高${bestScore}点$totalCheckNote）"
            else -> "品質スコア最高（${bestScore}点、優先順位${bestPriority}$totalCheckNote）"
        }
    }

    private fun buildRejectReason(quality: OcrQualityScore, bestScore: Int): String {
        val diff = bestScore - quality.total
        return when {
            diff > 0 -> "スコア差${diff}点"
            quality.penalties.isNotEmpty() -> quality.penalties.first()
            else -> "同点で優先順位が低い"
        }
    }

    private suspend fun logPreprocessSteps(
        captureResult: ReceiptCaptureResult,
        onStep: (String) -> Unit
    ) = withContext(Dispatchers.Default) {
        if (captureResult.shadowCorrectionApplied) {
            onStep("影補正を適用（平均輝度=${"%.1f".format(captureResult.averageLuminance ?: 0f)}）")
        } else {
            captureResult.averageLuminance?.let {
                onStep("平均輝度=${"%.1f".format(it)}（影補正なし）")
            }
        }
        if (captureResult.guideCropped) onStep("ガイド枠内をトリミング")
        if (captureResult.whiteRegionDetected) {
            onStep(
                "白色領域を検出（スコア=${"%.2f".format(captureResult.whiteRegionScore ?: 0f)}、" +
                    "信頼度=${captureResult.cropConfidence ?: "-"}）"
            )
        } else {
            captureResult.whiteRegionFailureReason?.let(onStep)
        }
        onStep("OCR候補画像: ${captureResult.ocrCandidates.firstOrNull()?.label ?: "original"}（優先実行）")
        onStep("画像補正variant: ${OcrImagePreprocessor.allVariantNames.joinToString()}")
        if (!runAllOcrCandidates) {
            onStep("品質が低い場合のみ追加variantのOCRを実行")
        } else {
            onStep("デバッグ比較のため全variant OCRを実行")
        }
    }

    private fun buildErrorMessage(e: Exception): String =
        """
        読み取りに失敗しました。
        別の画像で試すか、照明やピントを調整して再度お試しください。
        
        詳細: ${e.message}
        """.trimIndent()

    companion object {
        private const val TAG = "ResiMemoOcr"
    }
}

class ReceiptOcrViewModelFactory(
    private val context: Context,
    private val captureResult: ReceiptCaptureResult,
    private val runAllOcrCandidates: Boolean = false,
    private val aiParseMode: AiParseMode = AiParseMode.OFF,
    private val aiParseEndpoint: String = "",
    private val aiParseToken: String = "",
    private val aiParseTimeoutSeconds: Int = AppPreferences.DEFAULT_AI_PARSE_TIMEOUT_SECONDS,
    private val categoryRepository: CategoryRepository? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return ReceiptOcrViewModel(
            appContext = context.applicationContext,
            captureResult = captureResult,
            runAllOcrCandidates = runAllOcrCandidates,
            aiParseMode = aiParseMode,
            aiParseEndpoint = aiParseEndpoint,
            aiParseToken = aiParseToken,
            aiParseTimeoutSeconds = aiParseTimeoutSeconds,
            categoryRepository = categoryRepository
        ) as T
    }
}
