package com.mttakao.resimemo.ui.screens.receipt

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mttakao.resimemo.domain.ai.AiParseFeature
import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.ui.components.AiReparseDevButton
import com.mttakao.resimemo.ui.components.OcrRawTextCard
import com.mttakao.resimemo.ui.components.ResiMemoScaffold
import com.mttakao.resimemo.domain.receipt.ReceiptTotalChecker
import com.mttakao.resimemo.ui.components.ReceiptTotalCheckSummary
import com.mttakao.resimemo.util.CurrencyUtils
import com.mttakao.resimemo.util.DateUtils
import com.mttakao.resimemo.util.CropConfidence
import com.mttakao.resimemo.util.OcrCandidateEvaluation
import com.mttakao.resimemo.util.OcrDebugShareHelper
import com.mttakao.resimemo.util.OcrImageCandidate
import com.mttakao.resimemo.util.BitmapThumbnailUtils
import com.mttakao.resimemo.util.WhiteRegionCropRect
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.CircularProgressIndicator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ReceiptOcrScreen(
    viewModel: ReceiptOcrViewModel,
    showOcrDebug: Boolean,
    enableAiParseSettings: Boolean = AiParseFeature.isSettingsEnabled,
    onNavigateUp: () -> Unit,
    onProceedToEdit: (OcrExtractedData) -> Unit,
    categoryPaths: List<String> = emptyList(),
    onAiJsonImportConfirmed: (OcrExtractedData) -> Unit = onProceedToEdit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saveDebugLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = viewModel.buildOcrDebugText()
        if (text != null && OcrDebugShareHelper.writeToUri(context, uri, text)) {
            scope.launch {
                snackbarHostState.showSnackbar("デバッグ情報を保存しました")
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("デバッグ情報の保存に失敗しました")
            }
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        val message = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeSnackbarMessage()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
    ResiMemoScaffold(
        title = "読み取り結果",
        onNavigateUp = onNavigateUp,
        bottomBar = run {
            val extracted = state.extracted
            if (state.status == OcrStatus.SUCCESS && extracted != null) {
                {
                    Button(
                        onClick = { onProceedToEdit(extracted) },
                        enabled = !state.isAiReparseRunning,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("内容を確認・修正する")
                    }
                }
            } else {
                null
            }
        }
    ) { paddingModifier ->
        when (state.status) {
            OcrStatus.LOADING -> {
                androidx.compose.foundation.layout.Box(
                    modifier = paddingModifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = "レシートを読み取っています…",
                            modifier = Modifier.padding(top = 16.dp),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        val visibleProgress = if (showOcrDebug) {
                            AiParseFeature.filterProgressStepsForDisplay(state.progressLog)
                        } else {
                            emptyList()
                        }
                        if (visibleProgress.isNotEmpty()) {
                            Text(
                                text = visibleProgress.last(),
                                modifier = Modifier.padding(top = 8.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            OcrStatus.ERROR -> {
                Column(
                    modifier = paddingModifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (state.rawTextPreview.isNotBlank()) {
                        CollapsibleSection(title = "OCR全文", initiallyExpanded = true) {
                            OcrRawTextCard(rawText = state.rawTextPreview)
                        }
                    }
                }
            }
            OcrStatus.SUCCESS -> {
                val extracted = state.extracted ?: return@ResiMemoScaffold
                OcrSuccessContent(
                    paddingModifier = paddingModifier,
                    extracted = extracted,
                    showOcrDebug = showOcrDebug,
                    showAiParseDebug = enableAiParseSettings && showOcrDebug,
                    showAiReparseButton = enableAiParseSettings && state.showAiReparseButton,
                    isAiReparseRunning = state.isAiReparseRunning,
                    onAiReparse = viewModel::requestAiReparse,
                    progressLog = state.progressLog,
                    usedFallback = state.usedFallback,
                    originalImagePath = state.originalImagePath,
                    ocrImagePath = state.ocrImagePath,
                    ocrImageWasCropped = state.ocrImageWasCropped,
                    ocrImageSizeLabel = state.ocrImageSizeLabel,
                    originalImageSizeLabel = state.originalImageSizeLabel,
                    guideCropped = state.guideCropped,
                    whiteRegionDetected = state.whiteRegionDetected,
                    whiteRegionScore = state.whiteRegionScore,
                    whiteRegionFailureReason = state.whiteRegionFailureReason,
                    whiteCropRect = state.whiteCropRect,
                    guideImagePath = state.guideImagePath,
                    whiteCropImagePath = state.whiteCropImagePath,
                    cropConfidence = state.cropConfidence,
                    shadowCorrectionApplied = state.shadowCorrectionApplied,
                    averageLuminance = state.averageLuminance,
                    ocrCandidateEvaluations = state.ocrCandidateEvaluations,
                    selectedOcrSource = state.selectedOcrSource,
                    selectedAdoptReason = state.selectedAdoptReason,
                    usedGuideFallback = state.usedGuideFallback,
                    onCopyOcrDebug = {
                        val text = viewModel.buildOcrDebugText() ?: return@OcrSuccessContent
                        if (OcrDebugShareHelper.copyToClipboard(context, text)) {
                            scope.launch {
                                snackbarHostState.showSnackbar("デバッグ情報をコピーしました")
                            }
                        }
                    },
                    onShareOcrDebug = {
                        val text = viewModel.buildOcrDebugText() ?: return@OcrSuccessContent
                        val shared = OcrDebugShareHelper.shareAsTextFile(context, text)
                        if (!shared) {
                            scope.launch {
                                snackbarHostState.showSnackbar("デバッグ情報の共有に失敗しました")
                            }
                        }
                    },
                    onSaveOcrDebug = {
                        val text = viewModel.buildOcrDebugText() ?: return@OcrSuccessContent
                        saveDebugLauncher.launch(OcrDebugShareHelper.buildFileName())
                    },
                    onShareTextBodyOcrDebug = {
                        val text = viewModel.buildOcrDebugText() ?: return@OcrSuccessContent
                        val shared = OcrDebugShareHelper.shareTextBody(context, text)
                        if (!shared) {
                            scope.launch {
                                snackbarHostState.showSnackbar("デバッグ情報の共有に失敗しました")
                            }
                        }
                    },
                    categoryPaths = categoryPaths,
                    onAiJsonImportConfirmed = onAiJsonImportConfirmed,
                    snackbarHostState = snackbarHostState
                )
            }
        }
    }
    }
}

@Composable
private fun OcrSuccessContent(
    paddingModifier: Modifier,
    extracted: OcrExtractedData,
    showOcrDebug: Boolean,
    showAiParseDebug: Boolean = false,
    showAiReparseButton: Boolean = false,
    isAiReparseRunning: Boolean = false,
    onAiReparse: () -> Unit = {},
    progressLog: List<String>,
    usedFallback: Boolean,
    originalImagePath: String,
    ocrImagePath: String,
    ocrImageWasCropped: Boolean,
    ocrImageSizeLabel: String,
    originalImageSizeLabel: String,
    guideCropped: Boolean,
    whiteRegionDetected: Boolean,
    whiteRegionScore: Float?,
    whiteRegionFailureReason: String?,
    whiteCropRect: WhiteRegionCropRect?,
    guideImagePath: String,
    whiteCropImagePath: String?,
    cropConfidence: CropConfidence?,
    shadowCorrectionApplied: Boolean,
    averageLuminance: Float?,
    ocrCandidateEvaluations: List<OcrCandidateEvaluation>,
    selectedOcrSource: String,
    selectedAdoptReason: String,
    usedGuideFallback: Boolean,
    onCopyOcrDebug: () -> Unit = {},
    onShareOcrDebug: () -> Unit = {},
    onSaveOcrDebug: () -> Unit = {},
    onShareTextBodyOcrDebug: () -> Unit = {},
    categoryPaths: List<String> = emptyList(),
    onAiJsonImportConfirmed: (OcrExtractedData) -> Unit = {},
    snackbarHostState: SnackbarHostState? = null
) {
    LazyColumn(
        modifier = paddingModifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (usedFallback) {
            item {
                Text(
                    text = "読み取り方式を切り替えて読み取りました。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!whiteRegionDetected) {
            item {
                Text(
                    text = whiteRegionFailureReason ?: "レシート範囲を自動検出できませんでした",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (usedGuideFallback) {
            item {
                Text(
                    text = "読み取り範囲を調整して再読み取りしました",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }

        item {
            CompactCandidateCard(extracted = extracted)
        }

        if (showAiReparseButton && !showOcrDebug) {
            item {
                AiReparseDevButton(
                    onClick = onAiReparse,
                    isRunning = isAiReparseRunning,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (extracted.debug.pairingWarnings.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    extracted.debug.pairingWarnings.forEach { warning ->
                        Text(
                            text = warning,
                            color = MaterialTheme.colorScheme.tertiary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        item {
            Text("明細", style = MaterialTheme.typography.titleMedium)
        }

        extracted.debug.itemsDisplayMessage?.let { message ->
            item {
                val isLow = extracted.debug.itemConfidence == com.mttakao.resimemo.domain.ocr.OcrLineItemConfidence.LOW
                Text(
                    text = message,
                    color = if (isLow) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        if (extracted.lineItems.isEmpty()) {
            item {
                Text(
                    text = extracted.debug.emptyItemsReason
                        ?: "明細は検出されませんでした。次の画面で手入力できます。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            itemsIndexed(
                items = extracted.lineItems,
                key = { index, _ -> LineItemLazyKeys.forOcrPreview(index) }
            ) { _, item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(item.name, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = buildString {
                                item.storeItemCode?.let { append("コード $it  ") }
                                item.taxType?.let { append("$it  ") }
                                append(item.amount?.let(CurrencyUtils::formatYen) ?: "金額未入力")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (showOcrDebug && progressLog.isNotEmpty()) {
            item {
                CollapsibleSection(title = "処理状況", initiallyExpanded = false) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        progressLog.takeLast(40).forEach { step ->
                            Text(
                                text = "・$step",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (showOcrDebug) {
            item {
                CollapsibleSection(title = "デバッグ出力", initiallyExpanded = false) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "OCRデバッグにはレシート内容が含まれます。画像バイナリは含みません。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onCopyOcrDebug,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("デバッグTXTをコピー")
                            }
                            OutlinedButton(
                                onClick = onShareOcrDebug,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("デバッグTXTを共有")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onSaveOcrDebug,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("デバッグTXTを保存")
                            }
                            OutlinedButton(
                                onClick = onShareTextBodyOcrDebug,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("デバッグTXT本文を共有")
                            }
                        }
                        Text(
                            text = "「共有」はTXTファイル、「本文を共有」はテキストのみです。スマートフォン連携でファイル共有できない場合は本文共有をお試しください。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (showOcrDebug) {
            item {
                CollapsibleSection(title = "抽出デバッグ", initiallyExpanded = false) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (showAiReparseButton) {
                            AiReparseDevButton(
                                onClick = onAiReparse,
                                isRunning = isAiReparseRunning,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        DebugListSection("商品名候補", extracted.debug.productNameCandidates)
                        if (extracted.debug.adoptedProductNameLines.isNotEmpty()) {
                            DebugListSection("採用した商品名行", extracted.debug.adoptedProductNameLines)
                        }
                        if (extracted.debug.excludedProductNameLines.isNotEmpty()) {
                            DebugListSection("除外した商品名行", extracted.debug.excludedProductNameLines)
                        }
                        if (extracted.debug.recoveredProductNameLines.isNotEmpty()) {
                            DebugListSection("復帰採用した商品名行", extracted.debug.recoveredProductNameLines)
                        }
                        if (extracted.debug.recoveredProductNameReasons.isNotEmpty()) {
                            DebugListSection("商品名復帰理由", extracted.debug.recoveredProductNameReasons)
                        }
                        DebugListSection(
                            "生の数字候補",
                            extracted.debug.rawAmountCandidates.map { it.toString() }
                        )
                        DebugListSection(
                            "正規化後の金額候補",
                            extracted.debug.normalizedAmountCandidates.map { CurrencyUtils.formatYen(it) }
                        )
                        if (extracted.debug.amountCorrections.isNotEmpty()) {
                            DebugListSection("補正した金額候補", extracted.debug.amountCorrections)
                        }
                        extracted.debug.subtotalCheckText?.let { check ->
                            Text(
                                text = "小計一致チェック: $check",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        DebugListSection(
                            "採用した金額セット",
                            extracted.debug.itemAmountCandidates.map { amount ->
                                amount?.let(CurrencyUtils::formatYen) ?: "未入力"
                            }
                        )
                        if (extracted.debug.subtotalMatchedAmountSet.isNotEmpty()) {
                            DebugListSection(
                                "小計一致した組み合わせ",
                                extracted.debug.subtotalMatchedAmountSet.map { it.toString() }
                            )
                        }
                        if (extracted.debug.finalAdoptedLineItems.isNotEmpty()) {
                            DebugListSection(
                                "最終採用明細セット",
                                extracted.debug.finalAdoptedLineItems.map { item ->
                                    "${item.name} / ${item.amount?.let(CurrencyUtils::formatYen) ?: "未入力"}"
                                }
                            )
                        }
                        if (extracted.debug.excludedAmountReasons.isNotEmpty()) {
                            DebugListSection("除外した金額と理由", extracted.debug.excludedAmountReasons)
                        }
                        DebugListSection(
                            "小計候補",
                            extracted.debug.subtotalCandidates.map { CurrencyUtils.formatYen(it) }
                        )
                        DebugListSection(
                            "税額候補",
                            extracted.debug.taxCandidates.map { CurrencyUtils.formatYen(it) }
                        )
                        DebugListSection(
                            "合計候補",
                            extracted.debug.totalCandidates.map { CurrencyUtils.formatYen(it) }
                        )
                        DebugListSection(
                            "支払い候補",
                            extracted.debug.paymentCandidates.map { CurrencyUtils.formatYen(it) }
                        )
                        DebugListSection(
                            "除外数字",
                            extracted.debug.excludedNumberCandidates.map { it.toString() }
                        )
                        extracted.debug.adoptedReason?.let { reason ->
                            Text(
                                text = "採用理由: $reason",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (extracted.debug.adoptedLineItems.isNotEmpty()) {
                            DebugListSection(
                                "採用した明細セット",
                                extracted.debug.adoptedLineItems.map { item ->
                                    "${item.name} / ${item.amount?.let(CurrencyUtils::formatYen) ?: "—"}"
                                }
                            )
                        }
                        extracted.debug.lineItemSource?.let { source ->
                            Text(
                                text = "明細抽出方式: $source",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            text = if (extracted.debug.coordinateAdopted) {
                                "座標解析: 採用"
                            } else {
                                "座標解析: 不採用"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (extracted.debug.coordinateAdopted) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        extracted.debug.coordinateRejectedReason?.let { reason ->
                            Text(
                                text = "座標不採用理由: $reason",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            text = if (extracted.debug.textExtractionAdopted) {
                                "文字列解析: 採用"
                            } else {
                                "文字列解析: 不採用"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        extracted.debug.coordinateConfidence?.let { confidence ->
                            Text(
                                text = "座標confidence: $confidence",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (extracted.debug.coordinatePairingNotes.isNotEmpty()) {
                            DebugListSection("座標ペアリング", extracted.debug.coordinatePairingNotes)
                        }
                        if (extracted.debug.coordinateProductUnits.isNotEmpty()) {
                            DebugListSection("座標・商品名列", extracted.debug.coordinateProductUnits)
                        }
                        if (extracted.debug.coordinateAmountUnits.isNotEmpty()) {
                            DebugListSection(
                                "座標・金額列",
                                extracted.debug.coordinateAmountUnits.map { it.toString() }
                            )
                        }
                        extracted.debug.itemConfidence?.let { confidence ->
                            Text(
                                text = "confidence: $confidence",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            text = "明細候補を不採用にしたか: ${if (extracted.debug.rejectedAsStrict) "はい" else "いいえ（低信頼候補として表示）"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        extracted.debug.lowConfidenceReason?.let { reason ->
                            Text(
                                text = "低信頼候補の理由: $reason",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            text = "未入力金額の件数: ${extracted.debug.missingAmountCount}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        extracted.debug.subtotalMatched?.let { matched ->
                            Text(
                                text = "小計一致チェック結果: ${if (matched) "一致" else "不一致"}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (extracted.debug.rejectedReasons.isNotEmpty()) {
                            DebugListSection("ペアリングメモ", extracted.debug.rejectedReasons)
                        }
                        if (extracted.debug.pairingWarnings.isNotEmpty()) {
                            DebugListSection("警告", extracted.debug.pairingWarnings)
                        }
                        if (extracted.debug.debugWarnings.isNotEmpty()) {
                            DebugListSection("デバッグ警告", extracted.debug.debugWarnings)
                        }
                        val showKomedaDebug = extracted.debug.komedaProfileDetected ||
                            extracted.debug.storeProfileId == "komeda" ||
                            extracted.storeName.contains("コメダ")
                        if (showKomedaDebug) {
                            Text(
                                text = if (extracted.debug.komedaProfileDetected) {
                                    "komeda profile detected"
                                } else {
                                    "komeda profile NOT detected（要確認）"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (extracted.debug.komedaProfileDetected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                            )
                            Text(
                                text = "storeProfileId: ${extracted.debug.storeProfileId ?: "null"}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "lineItemSource: ${extracted.debug.lineItemSource ?: "null"}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (extracted.debug.finalAdoptedLineItems.isNotEmpty()) {
                                DebugListSection(
                                    "final adopted items",
                                    extracted.debug.finalAdoptedLineItems.map { item ->
                                        "${item.name} / ${item.amount?.let(CurrencyUtils::formatYen) ?: "未入力"}"
                                    }
                                )
                            }
                            extracted.debug.komedaStoreNameSource?.let { source ->
                                Text(
                                    text = "店舗名採用: $source",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (extracted.debug.komedaAppliedTicketDiscounts.isNotEmpty()) {
                                DebugListSection("komedaTicketDiscountApplied", extracted.debug.komedaAppliedTicketDiscounts)
                            }
                            DebugListSection(
                                "komeda excluded lines",
                                extracted.debug.komedaExcludedLines.ifEmpty { listOf("（なし）") }
                            )
                            extracted.debug.komedaTaxSource?.let { source ->
                                Text(
                                    text = "税額採用: $source",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (extracted.debug.komedaExcludedTaxCandidates.isNotEmpty()) {
                                DebugListSection("税額除外候補", extracted.debug.komedaExcludedTaxCandidates)
                            }
                            extracted.debug.komedaTotalSource?.let { source ->
                                Text(
                                    text = "合計採用: $source",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        if (showAiParseDebug) {
                        Text(
                            text = "AI解析: ${if (extracted.debug.aiParseSkippedByPolicy) "スキップ（必要時）" else if (extracted.debug.aiParseEnabled) "ON" else "OFF"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        extracted.debug.aiParseSkipReason?.let { reason ->
                            Text(
                                text = "AIスキップ理由: $reason",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        extracted.debug.aiParseTriggerReason?.let { reason ->
                            Text(
                                text = "AI実行理由: $reason",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            text = "AIエンドポイント設定: ${if (extracted.debug.aiParseEndpointConfigured) "あり" else "なし"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "AI解析試行: ${if (extracted.debug.aiParseAttempted) "はい" else "いいえ"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "AI解析成功: ${if (extracted.debug.aiParseSucceeded) "はい" else "いいえ"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "AI解析採用: ${if (extracted.debug.aiParseAdopted) "はい" else "いいえ"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        extracted.debug.aiParseRejectedReason?.let { reason ->
                            Text(
                                text = "AI不採用理由: $reason",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        extracted.debug.aiParseConfidence?.let { confidence ->
                            Text(
                                text = "AI confidence: $confidence",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (extracted.debug.aiParseWarnings.isNotEmpty()) {
                            DebugListSection("AI warnings", extracted.debug.aiParseWarnings)
                        }
                        extracted.debug.aiValidationResult?.let { result ->
                            Text(
                                text = "AI検証結果: $result",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        extracted.debug.aiParseFailureException?.let { exception ->
                            Text(
                                text = "AI例外: $exception",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        extracted.debug.aiRawJsonPreview?.let { preview ->
                            Text(
                                text = "AI raw JSON: ${preview.take(500)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        }
                        DebugListSection("除外された行", extracted.debug.excludedLines)
                    }
                }
            }
        }

        if (showOcrDebug) {
            item {
                CollapsibleSection(title = "OCR対象画像", initiallyExpanded = false) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "影補正: ${if (shadowCorrectionApplied) "あり" else "なし"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        averageLuminance?.let { lum ->
                            Text(
                                text = "平均輝度: ${"%.1f".format(lum)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            text = "ガイド枠トリミング: ${if (guideCropped) "あり" else "なし"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "画像補正variant一覧: ${com.mttakao.resimemo.util.OcrImagePreprocessor.allVariantNames.joinToString()}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        ocrCandidateEvaluations.forEach { eval ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = buildString {
                                        append("${eval.candidate.label}: スコア=${eval.score}")
                                        append(" / OCR文字数=${eval.ocrCharCount}")
                                        append(if (eval.adopted) " [採用]" else " [不採用]")
                                        eval.rejectReason?.let { append(" ($it)") }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (eval.adopted) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                eval.extractionSummary?.let { summary ->
                                    Text(
                                        text = buildString {
                                            append("店舗=${summary.storeName.ifBlank { "-" }}")
                                            append(" / 日付=${summary.dateDisplay ?: "-"}")
                                            append(" / 合計=${summary.totalAmount ?: "-"}")
                                            append(" / 税=${summary.taxAmount ?: "-"}")
                                            append(" / 明細=${summary.itemCount}件")
                                            append(" / 合計チェック=${if (summary.totalCheckOk) "OK" else "NG"}")
                                            append(" / confidence=${summary.confidence ?: "-"}")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                eval.candidate.note?.let { note ->
                                    Text(
                                        text = "補正: $note",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (selectedOcrSource.isNotBlank()) {
                            Text(
                                text = "最終採用variant: $selectedOcrSource",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (selectedAdoptReason.isNotBlank()) {
                            Text(
                                text = "採用理由: $selectedAdoptReason",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "レシート範囲検出: ${if (whiteRegionDetected) "成功" else "失敗"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        cropConfidence?.let { confidence ->
                            Text(
                                text = "crop信頼度: $confidence",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        whiteRegionScore?.let { score ->
                            Text(
                                text = "紙領域スコア: ${"%.2f".format(score)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        whiteCropRect?.let { rect ->
                            Text(
                                text = "crop矩形: left=${rect.left} top=${rect.top} right=${rect.right} bottom=${rect.bottom}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        whiteRegionFailureReason?.takeIf { !whiteRegionDetected }?.let { reason ->
                            Text(
                                text = "失敗理由: $reason",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            text = "元画像サイズ: $originalImageSizeLabel",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "OCR最終対象サイズ: $ocrImageSizeLabel",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (selectedOcrSource.isNotBlank()) {
                            Text(
                                text = "採用OCR画像: $selectedOcrSource",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text("元画像", style = MaterialTheme.typography.labelMedium)
                        ReceiptImagePreview(originalImagePath)
                        ocrCandidateEvaluations.forEach { eval ->
                            Text(eval.candidate.label, style = MaterialTheme.typography.labelMedium)
                            ReceiptImagePreview(eval.candidate.path)
                        }
                        Text("OCR最終対象画像", style = MaterialTheme.typography.labelMedium)
                        ReceiptImagePreview(ocrImagePath)
                        extracted.debug.subtotalCheckText?.let { check ->
                            Text(
                                text = "小計一致チェック: $check",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (extracted.debug.excludedAmountReasons.isNotEmpty()) {
                            DebugListSection("不自然金額の除外", extracted.debug.excludedAmountReasons)
                        }
                    }
                }
            }
        } else {
            item {
                CollapsibleSection(title = "撮影画像", initiallyExpanded = false) {
                    ReceiptImagePreview(originalImagePath)
                }
            }
        }

        if (snackbarHostState != null) {
            item {
                AiAssistJsonImportPanel(
                    categoryPaths = categoryPaths,
                    localOcrHint = extracted,
                    onImportConfirmed = onAiJsonImportConfirmed,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        item {
            CollapsibleSection(title = "OCR全文", initiallyExpanded = false) {
                OcrRawTextCard(rawText = extracted.rawText)
            }
        }
    }
}

@Composable
private fun ReceiptImagePreview(path: String) {
    var previewBitmap by remember(path) { mutableStateOf<ImageBitmap?>(null) }
    var isLoading by remember(path) { mutableStateOf(true) }

    LaunchedEffect(path) {
        isLoading = true
        previewBitmap = withContext(Dispatchers.IO) {
            BitmapThumbnailUtils.decodeThumbnail(path, maxSizePx = 512)?.asImageBitmap()
        }
        isLoading = false
    }

    when {
        previewBitmap != null -> {
            Image(
                bitmap = previewBitmap!!,
                contentDescription = "レシート画像",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentScale = ContentScale.Fit
            )
        }
        isLoading -> {
            CircularProgressIndicator(modifier = Modifier.padding(8.dp))
        }
    }
}

@Composable
private fun CompactCandidateCard(extracted: OcrExtractedData) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CandidateRow("店舗", extracted.storeName.ifBlank { "（未検出）" })
            CandidateRow(
                "日付",
                extracted.dateDisplayText
                    ?: extracted.purchasedAt?.let(DateUtils::formatDate)
                    ?: "（未検出）"
            )
            CandidateRow(
                "合計",
                extracted.totalAmount?.let(CurrencyUtils::formatYen) ?: "（未検出）"
            )
            ReceiptTotalCheckSummary(
                result = ReceiptTotalChecker.evaluate(
                    itemSum = extracted.itemsTotal(),
                    itemCount = extracted.lineItems.size,
                    taxAmount = extracted.taxAmount,
                    totalAmount = extracted.totalAmount
                ),
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun CandidateRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun DebugListSection(title: String, items: List<String>, maxLines: Int = 20) {
    Text(title, style = MaterialTheme.typography.labelLarge)
    if (items.isEmpty()) {
        Text("（なし）", style = MaterialTheme.typography.bodySmall)
    } else {
        val visible = items.take(maxLines)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            visible.forEach { line ->
                Text("・$line", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (items.size > maxLines) {
            Text(
                text = "… 他${items.size - maxLines}件",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CollapsibleSection(
    title: String,
    initiallyExpanded: Boolean,
    content: @Composable () -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp)
                )
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "折りたたむ" else "展開する"
                    )
                }
            }
            if (expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                ) {
                    content()
                }
            }
        }
    }
}
