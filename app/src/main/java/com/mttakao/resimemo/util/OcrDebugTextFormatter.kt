package com.mttakao.resimemo.util

import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.domain.ocr.OcrExtractionDebug
import com.mttakao.resimemo.domain.ocr.OcrLineItem
import com.mttakao.resimemo.domain.receipt.ReceiptTotalCheckResult

object OcrDebugTextFormatter {

    private const val SEPARATOR = "================================================================================"

    fun format(context: OcrDebugContext): String = buildString {
        appendSectionTitle("ResiMemo OCR Debug Export")
        appendAppInfo(context.appInfo)
        appendInputInfo(context.inputInfo)
        appendOcrFullText(context.extracted)
        appendExtractionSummary(context.extracted, context.totalCheck)
        appendStoreDetection(context.extracted)
        appendLineItems(context.extracted)
        appendAmountCandidates(context.extracted.debug)
        appendExcludedLines(context.extracted.debug)
        appendStoreSpecificDebug(context.extracted.debug)
        appendScoringInfo(context)
        appendProgressLog(context.progressLog)
        appendLine(SEPARATOR)
        appendLine("End of OCR debug export")
    }.trimEnd()

    fun formatEmpty(appInfo: OcrDebugAppInfo): String = buildString {
        appendSectionTitle("ResiMemo OCR Debug Export")
        appendAppInfo(appInfo)
        appendLine("(OCR result not available)")
    }

    private fun StringBuilder.appendSectionTitle(title: String) {
        appendLine(SEPARATOR)
        appendLine(title)
        appendLine(SEPARATOR)
        appendLine()
    }

    private fun StringBuilder.appendAppInfo(info: OcrDebugAppInfo) {
        appendLine("## 1. 基本情報")
        appendLine("appName: ${info.appName}")
        appendLine("versionName: ${info.versionName}")
        appendLine("versionCode: ${info.versionCode}")
        appendLine("buildType: ${info.buildType}")
        appendLine("debugBuild: ${info.isDebugBuild}")
        appendLine("timestamp: ${info.timestamp}")
        appendLine("device.manufacturer: ${info.manufacturer}")
        appendLine("device.model: ${info.model}")
        appendLine("device.androidVersion: ${info.androidVersion}")
        appendLine()
    }

    private fun StringBuilder.appendInputInfo(info: OcrDebugInputInfo) {
        appendLine("## 2. OCR入力情報")
        appendLine("captureSource: ${info.captureSource}")
        appendLine("usedCameraX: ${info.usedCameraX}")
        appendLine("originalImagePath: ${info.originalImagePath}")
        appendLine("ocrImagePath: ${info.ocrImagePath}")
        appendLine("guideImagePath: ${info.guideImagePath}")
        appendLine("whiteCropImagePath: ${info.whiteCropImagePath ?: "-"}")
        appendLine("originalImageSize: ${info.originalImageSizeLabel}")
        appendLine("ocrImageSize: ${info.ocrImageSizeLabel}")
        appendLine("ocrImageWasCropped: ${info.ocrImageWasCropped}")
        appendLine("guideCropped: ${info.guideCropped}")
        appendLine("whiteRegionDetected: ${info.whiteRegionDetected}")
        appendLine("whiteRegionScore: ${info.whiteRegionScore?.let { "%.2f".format(it) } ?: "-"}")
        appendLine("whiteRegionFailureReason: ${info.whiteRegionFailureReason ?: "-"}")
        appendLine("shadowCorrectionApplied: ${info.shadowCorrectionApplied}")
        appendLine("averageLuminance: ${info.averageLuminance?.let { "%.1f".format(it) } ?: "-"}")
        appendLine("cropConfidence: ${info.cropConfidence ?: "-"}")
        appendLine("whiteCropRect: ${info.whiteCropRect ?: "-"}")
        appendLine("selectedOcrVariant: ${info.selectedOcrVariant}")
        appendLine("ocrVariantCandidates: ${info.ocrVariantCandidates.joinToString()}")
        appendLine("usedGuideFallback: ${info.usedGuideFallback}")
        appendLine("ocrEngine: ${info.ocrEngine?.name ?: "-"}")
        appendLine("usedLatinFallback: ${info.usedLatinFallback}")
        appendLine("ocrPreprocessorVariants: ${OcrImagePreprocessor.allVariantNames.joinToString()}")
        appendLine("imageBinaryIncluded: false")
        appendLine("base64ImageIncluded: false")
        appendLine()
    }

    private fun StringBuilder.appendOcrFullText(extracted: OcrExtractedData) {
        appendLine("## 3. OCR全文")
        val lines = extracted.rawText.lines()
        appendLine("lineCount: ${lines.size}")
        appendLine("charCount: ${extracted.rawText.length}")
        appendLine("---")
        lines.forEachIndexed { index, line ->
            appendLine("[${(index + 1).toString().padStart(3, '0')}] $line")
        }
        appendLine("---")
        appendLine()
    }

    private fun StringBuilder.appendExtractionSummary(
        extracted: OcrExtractedData,
        totalCheck: ReceiptTotalCheckResult?
    ) {
        appendLine("## 4. 抽出サマリー")
        appendLine("storeName: ${extracted.storeName}")
        appendLine("dateDisplayText: ${extracted.dateDisplayText ?: "-"}")
        appendLine("purchasedAt: ${extracted.purchasedAt ?: "-"}")
        appendLine("total: ${extracted.totalAmount ?: "-"}")
        appendLine("subtotal: ${extracted.subtotalAmount ?: "-"}")
        appendLine("tax: ${extracted.taxAmount ?: "-"}")
        appendLine("itemSum: ${extracted.itemsTotal()}")
        appendLine("itemCount: ${extracted.lineItems.size}")
        totalCheck?.let { check ->
            appendLine("totalCheck.pattern: ${check.pattern}")
            appendLine("totalCheck.isOk: ${check.isOk}")
            appendLine("totalCheck.message: ${check.message}")
            appendLine("totalCheck.difference: ${check.difference ?: "-"}")
            appendLine("totalCheck.missingItemAmountCount: ${check.missingItemAmountCount}")
        }
        appendLine("confidence: ${extracted.debug.itemConfidence ?: "-"}")
        appendLine("missingAmountCount: ${extracted.debug.missingAmountCount}")
        appendLine("subtotalMatched: ${extracted.debug.subtotalMatched ?: "-"}")
        appendLine("lowConfidenceReason: ${extracted.debug.lowConfidenceReason ?: "-"}")
        appendLine("emptyItemsReason: ${extracted.debug.emptyItemsReason ?: "-"}")
        appendLine("itemsDisplayMessage: ${extracted.debug.itemsDisplayMessage ?: "-"}")
        if (extracted.debug.pairingWarnings.isNotEmpty()) {
            appendLine("pairingWarnings:")
            extracted.debug.pairingWarnings.forEach { appendLine("  - $it") }
        }
        if (extracted.debug.debugWarnings.isNotEmpty()) {
            appendLine("debugWarnings:")
            extracted.debug.debugWarnings.forEach { appendLine("  - $it") }
        }
        appendLine()
    }

    private fun StringBuilder.appendStoreDetection(extracted: OcrExtractedData) {
        val debug = extracted.debug
        appendLine("## 5. 店舗判定")
        appendLine("storeProfileId: ${debug.storeProfileId ?: "-"}")
        appendLine("lineItemSource: ${debug.lineItemSource ?: "-"}")
        appendLine("textExtractionAdopted: ${debug.textExtractionAdopted}")
        appendLine("coordinateExtractionUsed: ${debug.coordinateExtractionUsed}")
        appendLine("coordinateAdopted: ${debug.coordinateAdopted}")
        appendLine("coordinateRejectedReason: ${debug.coordinateRejectedReason ?: "-"}")
        appendLine("coordinateConfidence: ${debug.coordinateConfidence ?: "-"}")
        appendLine("adoptedReason: ${debug.adoptedReason ?: "-"}")
        appendLine("productNameOrderSource: ${debug.productNameOrderSource ?: "-"}")
        appendLine("restaurantProfileDetected: ${debug.restaurantProfileDetected}")
        appendLine("lawsonProfileDetected: ${debug.lawsonProfileDetected}")
        appendLine("komedaProfileDetected: ${debug.komedaProfileDetected}")
        appendLine("komedaStoreNameSource: ${debug.komedaStoreNameSource ?: "-"}")
        appendLine()
    }

    private fun StringBuilder.appendLineItems(extracted: OcrExtractedData) {
        appendLine("## 6. 明細")
        val items = extracted.debug.finalAdoptedLineItems.ifEmpty { extracted.lineItems }
        appendLine("finalAdoptedItemCount: ${items.size}")
        items.forEachIndexed { index, item ->
            appendLineItem(index + 1, item)
        }
        if (extracted.debug.adoptedLineItems.isNotEmpty() &&
            extracted.debug.adoptedLineItems != items
        ) {
            appendLine("adoptedLineItems (pre-final):")
            extracted.debug.adoptedLineItems.forEachIndexed { index, item ->
                appendLineItem(index + 1, item, prefix = "  ")
            }
        }
        appendNamedList("rejectedReasons", extracted.debug.rejectedReasons)
        appendNamedList("recoveredProductNameLines", extracted.debug.recoveredProductNameLines)
        appendNamedList("recoveredProductNameReasons", extracted.debug.recoveredProductNameReasons)
        appendNamedList("productNameCandidates", extracted.debug.productNameCandidates)
        appendNamedList("excludedProductNameLines", extracted.debug.excludedProductNameLines)
        appendLine()
    }

    private fun StringBuilder.appendLineItem(index: Int, item: OcrLineItem, prefix: String = "") {
        appendLine("${prefix}item[$index].name: ${item.name}")
        appendLine("${prefix}item[$index].amount: ${item.amount ?: "-"}")
        appendLine("${prefix}item[$index].code: ${item.storeItemCode ?: "-"}")
        appendLine("${prefix}item[$index].taxType: ${item.taxType ?: "-"}")
        appendLine("${prefix}item[$index].quantity: ${item.quantity ?: "-"}")
        appendLine("${prefix}item[$index].rawLine: ${item.rawLine ?: "-"}")
        appendLine("${prefix}item[$index].aiCategoryPath: ${item.aiCategoryPath ?: "-"}")
    }

    private fun StringBuilder.appendAmountCandidates(debug: OcrExtractionDebug) {
        appendLine("## 7. 金額候補")
        appendNamedList("rawAmountCandidates", debug.rawAmountCandidates.map { it.toString() })
        appendNamedList("normalizedAmountCandidates", debug.normalizedAmountCandidates.map { it.toString() })
        appendNamedList("itemAmountCandidates", debug.itemAmountCandidates.map { it?.toString() ?: "null" })
        appendNamedList("subtotalMatchedAmountSet", debug.subtotalMatchedAmountSet.map { it.toString() })
        appendNamedList("excludedAmountReasons", debug.excludedAmountReasons)
        appendNamedList("amountCorrections", debug.amountCorrections)
        appendNamedList("subtotalCandidates", debug.subtotalCandidates.map { it.toString() })
        appendNamedList("taxCandidates", debug.taxCandidates.map { it.toString() })
        appendNamedList("totalCandidates", debug.totalCandidates.map { it.toString() })
        appendNamedList("paymentCandidates", debug.paymentCandidates.map { it.toString() })
        appendNamedList("excludedNumberCandidates", debug.excludedNumberCandidates.map { it.toString() })
        debug.subtotalCheckText?.let { appendLine("subtotalCheckText: $it") }
        appendLine()
    }

    private fun StringBuilder.appendExcludedLines(debug: OcrExtractionDebug) {
        appendLine("## 8. 除外行")
        appendNamedList("excludedLines", debug.excludedLines)
        appendLine()
    }

    private fun StringBuilder.appendStoreSpecificDebug(debug: OcrExtractionDebug) {
        appendLine("## 9. 店舗別デバッグ")
        if (debug.komedaProfileDetected || debug.storeProfileId == "komeda") {
            appendLine("[Komeda]")
            appendLine("komedaProfileDetected: ${debug.komedaProfileDetected}")
            appendNamedList("komedaTicketDiscountApplied", debug.komedaAppliedTicketDiscounts)
            appendNamedList("komedaExcludedLines", debug.komedaExcludedLines)
            appendNamedList("komedaAcceptedProductLines", debug.komedaAcceptedProductLines)
            appendNamedList("komedaRejectedProductLines", debug.komedaRejectedProductLines)
            appendLine("komedaTotalSource: ${debug.komedaTotalSource ?: "-"}")
            appendLine("komedaTaxSource: ${debug.komedaTaxSource ?: "-"}")
            appendNamedList("komedaExcludedTaxCandidates", debug.komedaExcludedTaxCandidates)
            appendNamedList("komedaExcludedPaymentLines", debug.komedaExcludedPaymentLines)
            appendLine("lineItemSource: ${debug.lineItemSource ?: "-"}")
        }
        if (debug.matsumotoDetectedProductLines.isNotEmpty() || debug.storeProfileId == "matsumoto_kiyoshi") {
            appendLine("[Matsumoto Kiyoshi]")
            appendNamedList("matsumotoDetectedProductLines", debug.matsumotoDetectedProductLines)
            appendNamedList("matsumotoAppliedDiscounts", debug.matsumotoAppliedDiscounts)
            appendNamedList("matsumotoRecoveredItems", debug.matsumotoRecoveredItems)
            appendNamedList("matsumotoAmountCorrections", debug.matsumotoAmountCorrections)
            appendNamedList("matsumotoBareAmountAdoptions", debug.matsumotoBareAmountAdoptions)
            appendNamedList("matsumotoExcludedTotalCandidates", debug.matsumotoExcludedTotalCandidates)
            appendLine("matsumotoTotalSource: ${debug.matsumotoTotalSource ?: "-"}")
            appendLine("matsumotoTaxSource: ${debug.matsumotoTaxSource ?: "-"}")
        }
        if (debug.lawsonProfileDetected || debug.storeProfileId == "lawson") {
            appendLine("[Lawson]")
            appendLine("lawsonProfileDetected: ${debug.lawsonProfileDetected}")
            appendNamedList("lawsonAcceptedProductNames", debug.lawsonAcceptedProductNames)
            appendNamedList("lawsonRejectedProductNames", debug.lawsonRejectedProductNames)
            appendNamedList("lawsonRejectedRegisterLines", debug.lawsonRejectedRegisterLines)
            appendNamedList("lawsonTotalCandidates", debug.lawsonTotalCandidates.map { it.toString() })
            appendNamedList("lawsonExcludedTotalCandidates", debug.lawsonExcludedTotalCandidates.map { it.toString() })
            appendLine("lawsonTotalSource: ${debug.lawsonTotalSource ?: "-"}")
            appendLine("lawsonRejectedReason: ${debug.lawsonRejectedReason ?: "-"}")
        }
        if (debug.restaurantProfileDetected || debug.storeProfileId == "restaurant") {
            appendLine("[Restaurant]")
            appendLine("restaurantProfileDetected: ${debug.restaurantProfileDetected}")
            appendLine("restaurantTableHeaderDetected: ${debug.restaurantTableHeaderDetected}")
            appendLine("restaurantExtractionSource: ${debug.restaurantExtractionSource ?: "-"}")
            appendLine("restaurantSelectedReason: ${debug.restaurantSelectedReason ?: "-"}")
            appendNamedList("restaurantSelectedItems", debug.restaurantSelectedItems)
            appendNamedList("restaurantRejectedItemSets", debug.restaurantRejectedItemSets)
        }
        appendLine()
    }

    private fun StringBuilder.appendScoringInfo(context: OcrDebugContext) {
        appendLine("## 10. スコアリング情報")
        appendLine("selectedOcrVariant: ${context.inputInfo.selectedOcrVariant}")
        appendLine("selectedAdoptReason: ${context.selectedAdoptReason}")
        if (context.ocrCandidateEvaluations.isEmpty()) {
            appendLine("(variant evaluations not available)")
        } else {
            context.ocrCandidateEvaluations.forEach { eval ->
                appendLine("- variant: ${eval.candidate.label} (${eval.candidate.id})")
                appendLine("  score: ${eval.score}")
                appendLine("  adopted: ${eval.adopted}")
                appendLine("  rejectReason: ${eval.rejectReason ?: "-"}")
                appendLine("  ocrCharCount: ${eval.ocrCharCount}")
                eval.candidate.note?.let { appendLine("  note: $it") }
                if (eval.positives.isNotEmpty()) {
                    appendLine("  positives: ${eval.positives.joinToString()}")
                }
                if (eval.penalties.isNotEmpty()) {
                    appendLine("  penalties: ${eval.penalties.joinToString()}")
                }
                eval.extractionSummary?.let { summary ->
                    appendLine("  summary.storeName: ${summary.storeName}")
                    appendLine("  summary.total: ${summary.totalAmount ?: "-"}")
                    appendLine("  summary.tax: ${summary.taxAmount ?: "-"}")
                    appendLine("  summary.itemCount: ${summary.itemCount}")
                    appendLine("  summary.totalCheckOk: ${summary.totalCheckOk}")
                    appendLine("  summary.confidence: ${summary.confidence ?: "-"}")
                }
            }
        }
        appendLine()
    }

    private fun StringBuilder.appendProgressLog(progressLog: List<String>) {
        if (progressLog.isEmpty()) return
        appendLine("## 11. 処理ログ")
        progressLog.forEach { appendLine("- $it") }
        appendLine()
    }

    private fun StringBuilder.appendNamedList(name: String, values: List<String>) {
        if (values.isEmpty()) {
            appendLine("$name: (none)")
            return
        }
        appendLine("$name:")
        values.forEach { appendLine("  - $it") }
    }
}
