package com.mttakao.resimemo.domain.ocr

internal data class DaisoExtractionResult(
    val items: List<OcrLineItem>,
    val adoptedReason: String,
    val subtotalMatched: Boolean,
    val itemCountMatched: Boolean = false
)

/**
 * ダイソー向け: 商品ゾーン内の各行を itemLine/amount に分離し、
 * 商品名リストと金額リストを順序ペアリングして明細を復元する。
 */
internal object DaisoLineItemExtractor {

    fun extract(
        lines: List<String>,
        detailZone: DetailZone?,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        storeProfile: StoreHeuristics.StoreProfile,
        expectedItemCount: Int? = null,
        amountCandidates: List<Int> = emptyList()
    ): DaisoExtractionResult? {
        if (!StoreHeuristics.isDaiso(storeProfile)) return null

        val zone = detailZone ?: ReceiptZoneDetector.detectDaisoDetailZone(lines) ?: return null
        val itemCountHint = expectedItemCount ?: ReceiptAmountClassifier.pickDaisoItemCount(lines)
        val resolvedSubtotal = subtotal ?: ReceiptAmountClassifier.pickDaisoSubtotal(lines)

        val parsed = parseLinesInZone(
            lines = lines,
            zone = zone,
            profile = storeProfile,
            expectedItemCount = itemCountHint,
            amountCandidates = amountCandidates,
            subtotal = resolvedSubtotal
        )

        val reason = when {
            parsed.isEmpty() -> "ダイソー: 商品行未検出"
            parsed.any { it.rawLine.orEmpty().contains(" / ¥") } ->
                "ダイソー列分割復元（${parsed.size}件）"
            else -> "ダイソー商品ゾーン解析（${parsed.size}件）"
        }

        return buildResult(
            items = parsed,
            subtotal = resolvedSubtotal,
            expectedItemCount = itemCountHint,
            reason = reason
        )
    }

    private fun parseLinesInZone(
        lines: List<String>,
        zone: DetailZone,
        profile: StoreHeuristics.StoreProfile,
        expectedItemCount: Int?,
        amountCandidates: List<Int>,
        subtotal: Int?
    ): List<OcrLineItem> {
        val names = mutableListOf<String>()
        val amounts = mutableListOf<Int>()

        zone.sliceLines(lines).forEach { raw ->
            val line = raw.trim()
            if (line.isBlank()) return@forEach
            if (isExcludedDaisoProductLine(line, profile)) return@forEach

            when (val split = OcrLineHeuristics.splitDaisoItemLine(line, profile)) {
                null -> {
                    if (OcrLineHeuristics.isDaisoProductNameOnlyLine(line, profile)) {
                        names.add(OcrLineHeuristics.cleanProductName(line, profile))
                    }
                }
                else -> {
                    split.name?.let { names.add(it) }
                    split.amount?.let { amounts.add(it) }
                }
            }
        }

        return pairNameAndAmountLists(
            names = names,
            amounts = amounts,
            amountCandidates = amountCandidates,
            expectedItemCount = expectedItemCount,
            subtotal = subtotal
        )
    }

    internal fun pairNameAndAmountLists(
        names: List<String>,
        amounts: List<Int>,
        amountCandidates: List<Int>,
        expectedItemCount: Int?,
        subtotal: Int?
    ): List<OcrLineItem> {
        val resolvedAmounts = when {
            names.isEmpty() -> emptyList()
            names.size == amounts.size -> amounts
            expectedItemCount != null &&
                names.size == expectedItemCount &&
                amounts.all { it == 100 } &&
                subtotal == expectedItemCount * 100 &&
                amounts.size < expectedItemCount ->
                List(expectedItemCount) { 100 }
            expectedItemCount != null &&
                names.size == expectedItemCount &&
                amountCandidates.size >= expectedItemCount ->
                amountCandidates.take(expectedItemCount)
            names.size <= amountCandidates.size && amountCandidates.size >= 2 ->
                amountCandidates.take(names.size)
            amounts.size >= names.size && names.isNotEmpty() ->
                amounts.take(names.size)
            else -> amounts
        }

        if (names.isEmpty() || resolvedAmounts.size != names.size) return emptyList()

        return names.zip(resolvedAmounts) { name, amount ->
            OcrLineItem(
                name = name,
                amount = amount,
                rawLine = "$name / ¥$amount",
                taxType = ReceiptItemTaxType.EXTERNAL
            )
        }
    }

    private fun isExcludedDaisoProductLine(
        line: String,
        profile: StoreHeuristics.StoreProfile
    ): Boolean {
        if (OcrLineHeuristics.isDaisoAdOrHeaderLine(line)) return true
        val split = OcrLineHeuristics.splitDaisoItemLine(line, profile)
        val candidateName = split?.name.orEmpty()
        return OcrLineHeuristics.isDaisoNonProductCandidateLine(line, candidateName, profile)
    }

    private fun buildResult(
        items: List<OcrLineItem>,
        subtotal: Int?,
        expectedItemCount: Int?,
        reason: String
    ): DaisoExtractionResult {
        val sum = items.sumOf { it.amount ?: 0 }
        val subtotalMatched = subtotal != null && sum == subtotal
        val itemCountMatched = expectedItemCount != null && items.size == expectedItemCount
        return DaisoExtractionResult(
            items = items,
            adoptedReason = reason,
            subtotalMatched = subtotalMatched,
            itemCountMatched = itemCountMatched
        )
    }
}
