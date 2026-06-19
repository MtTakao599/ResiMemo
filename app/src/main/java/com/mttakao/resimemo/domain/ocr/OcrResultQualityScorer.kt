package com.mttakao.resimemo.domain.ocr

import com.mttakao.resimemo.domain.receipt.ReceiptTotalChecker
import com.mttakao.resimemo.util.OcrImageCandidate

data class OcrQualityScore(
    val total: Int,
    val positives: List<String> = emptyList(),
    val penalties: List<String> = emptyList(),
    val totalCheckOk: Boolean = false,
    val metadataScore: Int = 0
)

object OcrResultQualityScorer {

    private val knownStores = StoreHeuristics.knownStoreDisplayNames.toSet()
    private val unnaturalItemAmounts = setOf(991, 999, 701, 1510, 4298, 4228, 4128)
    private val productNoiseKeywords = listOf(
        "〒", "TEL", "Tel", "tel", "電話", "レジ", "会員", "番号", "住所", "FAX"
    )
    private const val ABNORMAL_TOTAL_THRESHOLD = 100_000

    fun scoreDetailed(data: OcrExtractedData): OcrQualityScore {
        val positives = mutableListOf<String>()
        val penalties = mutableListOf<String>()
        var points = 0
        val profile = StoreHeuristics.detectProfile(data.rawText, data.rawText.lines())

        val store = data.storeName.trim()
        if (store.isNotBlank()) {
            points += 15
            positives.add("店舗名あり")
            if (profile != null || knownStores.any { store.contains(it) }) {
                points += 12
                positives.add("既知店舗")
            }
        }

        if (profile != null) {
            points += 10
            positives.add("店舗プロファイル確定")
        }

        if (data.purchasedAt != null || !data.dateDisplayText.isNullOrBlank()) {
            points += 20
            positives.add("日付あり")
        }

        when {
            data.totalAmount != null && profile?.qualityBonusTotals?.contains(data.totalAmount) == true -> {
                points += 18
                positives.add("合計${data.totalAmount}")
            }
            data.totalAmount != null -> {
                points += 12
                positives.add("合計あり")
            }
        }

        when {
            data.taxAmount != null && profile?.qualityBonusTaxes?.contains(data.taxAmount) == true -> {
                points += 12
                positives.add("税額${data.taxAmount}")
            }
            data.taxAmount != null -> {
                points += 6
                positives.add("税額あり")
            }
        }

        when {
            data.subtotalAmount != null &&
                profile?.qualityBonusSubtotals?.contains(data.subtotalAmount) == true -> {
                points += 15
                positives.add("小計${data.subtotalAmount}")
            }
            data.subtotalAmount != null -> {
                points += 8
                positives.add("小計あり")
            }
        }

        val productCount = data.debug.productNameCandidates.size
        if (productCount >= 5) {
            points += 12
            positives.add("商品名候補${productCount}件")
        } else if (productCount >= 3) {
            points += 6
        }

        val amountCount = data.debug.normalizedAmountCandidates.size
        if (amountCount >= 5) {
            points += 10
            positives.add("金額候補${amountCount}件")
        }

        val itemAmounts = data.lineItems.mapNotNull { it.amount }
        if (data.lineItems.isNotEmpty()) {
            points += 10
            positives.add("明細${data.lineItems.size}件")
        } else {
            penalties.add("明細0件")
            points -= 25
        }

        if (itemAmounts.size >= 5) {
            points += itemAmounts.size * 4
            positives.add("明細金額${itemAmounts.size}件")
        }

        if (profile != null && profile.qualityExpectedItemAmounts.isNotEmpty()) {
            val nearExpected = profile.qualityExpectedItemAmounts.count { expected ->
                itemAmounts.any { kotlin.math.abs(it - expected) <= 2 }
            }
            if (nearExpected >= 4) {
                points += nearExpected * 3
                positives.add("期待金額セットに近い: ${nearExpected}件")
            }
        }

        val itemsSum = itemAmounts.sum()
        val subtotal = data.subtotalAmount
        val tax = data.taxAmount ?: 0
        val total = data.totalAmount
        if (subtotal != null && itemsSum == subtotal) {
            points += 20
            positives.add("明細合計=小計")
        } else if (subtotal != null && kotlin.math.abs(itemsSum - subtotal) <= 5) {
            points += 8
        }
        if (subtotal != null && total != null && itemsSum + tax == total) {
            points += 15
            positives.add("明細+税=合計")
        }

        val totalCheckOk = isTotalCheckOk(data)
        if (totalCheckOk) {
            points += 30
            positives.add("合計チェックOK")
        } else if (data.lineItems.size >= 2 && total != null) {
            penalties.add("合計チェック不一致")
            points -= 20
        }

        if (data.debug.subtotalMatched == true && totalCheckOk) {
            points += 12
            positives.add("小計一致チェックOK")
        }

        data.lineItems.forEach { item ->
            if (KomedaLineItemExtractor.isAddressLine(item.name)) {
                penalties.add("住所行を明細に含む: ${item.name}")
                points -= 40
            }
            if (KomedaLineItemExtractor.isTaxSummaryLine(item.name)) {
                penalties.add("税対象行を明細に含む: ${item.name}")
                points -= 40
            }
        }
        val tenYenNoiseCount = data.lineItems.count { it.amount == 10 }
        if (tenYenNoiseCount >= 2) {
            penalties.add("10円明細が複数（税率行由来の可能性）")
            points -= tenYenNoiseCount * 20
        }
        if (total != null && itemsSum > 0 && itemsSum != total && kotlin.math.abs(itemsSum - total) > 100) {
            penalties.add("明細合計と合計が大きく不一致(itemSum=$itemsSum, total=$total)")
            points -= 35
        }

        when (data.debug.itemConfidence) {
            OcrLineItemConfidence.HIGH -> {
                points += 15
                positives.add("confidence=HIGH")
            }
            OcrLineItemConfidence.MEDIUM -> {
                points += 8
                positives.add("confidence=MEDIUM")
            }
            OcrLineItemConfidence.LOW, null -> Unit
        }

        val lineCount = data.rawText.lines().count { it.isNotBlank() }
        points += when {
            lineCount in 12..80 -> 10
            lineCount in 8..11 -> 4
            lineCount < 8 -> {
                penalties.add("OCR行数が少ない($lineCount)")
                -12
            }
            lineCount > 100 -> {
                penalties.add("OCR行数が多すぎる($lineCount)")
                -15
            }
            else -> 0
        }

        if (data.rawText.length < 50) {
            penalties.add("OCR文字数が極端に少ない(${data.rawText.length})")
            points -= 15
        }

        if (amountCount >= 8 && data.lineItems.isEmpty()) {
            penalties.add("金額候補が多いが明細0件")
            points -= 20
        }

        if (total != null && total >= ABNORMAL_TOTAL_THRESHOLD) {
            penalties.add("合計が異常に大きい($total)")
            points -= 25
        }

        if (total != null && data.debug.excludedNumberCandidates.contains(total)) {
            penalties.add("電話/会員番号を合計に誤認")
            points -= 30
        }

        val misreadKeywords = StoreHeuristics.productMisreadKeywords(profile)
        data.debug.productNameCandidates.forEach { name ->
            if (misreadKeywords.any { misread -> name.contains(misread) }) {
                penalties.add("商品名に店舗誤認識: $name")
                points -= 18
            }
            if (productNoiseKeywords.any { keyword -> name.contains(keyword) }) {
                penalties.add("商品名にメタ情報: $name")
                points -= 8
            }
        }

        itemAmounts.filter { it in unnaturalItemAmounts }.forEach { amount ->
            penalties.add("不自然な明細金額: $amount")
            points -= 20
        }
        data.debug.normalizedAmountCandidates.filter { it in unnaturalItemAmounts }.forEach { amount ->
            penalties.add("不自然な金額候補: $amount")
            points -= 8
        }

        if (subtotal != null && itemAmounts.isNotEmpty()) {
            val diff = kotlin.math.abs(itemsSum - subtotal)
            if (diff > 30) {
                penalties.add("明細合計が小計から大きく外れる(差$diff)")
                points -= 15
            }
        }

        val noiseLines = data.debug.excludedLines.size + data.debug.excludedProductNameLines.size
        if (noiseLines > 30) {
            penalties.add("背景ノイズ行が多い($noiseLines)")
            points -= 10
        }

        return OcrQualityScore(
            total = points,
            positives = positives,
            penalties = penalties,
            totalCheckOk = totalCheckOk,
            metadataScore = metadataScore(data)
        )
    }

    fun score(data: OcrExtractedData): Int = scoreDetailed(data).total

    fun isTotalCheckOk(data: OcrExtractedData): Boolean {
        return ReceiptTotalChecker.evaluate(
            itemSum = data.lineItems.sumOf { it.amount ?: 0 },
            itemCount = data.lineItems.size,
            taxAmount = data.taxAmount,
            totalAmount = data.totalAmount,
            missingItemAmountCount = data.debug.missingAmountCount
        ).isOk
    }

    fun metadataScore(data: OcrExtractedData): Int {
        var score = 0
        if (data.storeName.isNotBlank()) score += 3
        if (data.purchasedAt != null || !data.dateDisplayText.isNullOrBlank()) score += 3
        if (data.totalAmount != null) score += 2
        if (data.taxAmount != null) score += 2
        score += data.lineItems.size
        return score
    }

    fun isPreferred(
        candidateQuality: OcrQualityScore,
        candidateData: OcrExtractedData,
        candidate: OcrImageCandidate,
        incumbentQuality: OcrQualityScore,
        incumbentData: OcrExtractedData,
        incumbentCandidate: OcrImageCandidate
    ): Boolean {
        if (candidateQuality.totalCheckOk != incumbentQuality.totalCheckOk) {
            return candidateQuality.totalCheckOk
        }
        if (candidateQuality.total != incumbentQuality.total) {
            return candidateQuality.total > incumbentQuality.total
        }
        if (candidateQuality.metadataScore != incumbentQuality.metadataScore) {
            return candidateQuality.metadataScore > incumbentQuality.metadataScore
        }

        val candidateLow = candidateData.debug.itemConfidence == OcrLineItemConfidence.LOW ||
            candidateData.debug.itemConfidence == null
        val incumbentLow = incumbentData.debug.itemConfidence == OcrLineItemConfidence.LOW ||
            incumbentData.debug.itemConfidence == null
        if (candidateLow && incumbentLow) {
            if (candidate.id == OcrImageCandidate.ID_ORIGINAL) return true
            if (incumbentCandidate.id == OcrImageCandidate.ID_ORIGINAL) return false
        }

        return candidate.priority < incumbentCandidate.priority
    }

    fun needsAdditionalCandidates(quality: OcrQualityScore, data: OcrExtractedData): Boolean {
        if (quality.totalCheckOk) return false
        if (quality.total < 55) return true
        if (data.totalAmount == null) return true
        if (data.purchasedAt == null && data.dateDisplayText.isNullOrBlank()) return true
        if (data.lineItems.size <= 2) return true
        if (data.debug.productNameCandidates.size <= 2) return true
        if (data.debug.subtotalMatched != true && data.lineItems.size >= 3) return true
        if (quality.penalties.any { it.contains("OCR行数が少ない") }) return true
        if (quality.penalties.any { it.contains("OCR文字数が極端に少ない") }) return true
        return false
    }

    fun suggestsNarrowCrop(data: OcrExtractedData): Boolean {
        val hasStore = data.storeName.isNotBlank()
        val missingDate = data.purchasedAt == null && data.dateDisplayText.isNullOrBlank()
        val missingTotal = data.totalAmount == null
        val fewItems = data.lineItems.size <= 2
        val fewProductCandidates = data.debug.productNameCandidates.size <= 2
        val fewLines = data.rawText.lines().count { it.isNotBlank() } < 12

        return hasStore &&
            (missingDate || missingTotal) &&
            (fewItems || fewProductCandidates || fewLines)
    }
}
