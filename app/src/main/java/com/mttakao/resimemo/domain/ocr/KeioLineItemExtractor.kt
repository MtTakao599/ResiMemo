package com.mttakao.resimemo.domain.ocr

internal data class KeioExtractionResult(
    val items: List<OcrLineItem>,
    val adoptedReason: String,
    val subtotalMatched: Boolean
)

/**
 * 京王ストア向け: 買No以降〜小計前の商品ゾーンから明細を抽出する。
 */
internal object KeioLineItemExtractor {

    private data class ScoredCandidate(
        val index: Int,
        val line: String,
        val name: String,
        val amount: Int,
        val score: Int
    )

    fun extract(
        lines: List<String>,
        detailZone: DetailZone?,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        storeProfile: StoreHeuristics.StoreProfile
    ): KeioExtractionResult? {
        if (!StoreHeuristics.isKeioStore(storeProfile)) return null

        val zone = detailZone ?: ReceiptZoneDetector.detectKeioDetailZone(lines) ?: return null
        val parsed = parseLinesInZone(lines, zone, storeProfile)
        if (parsed.isNotEmpty()) {
            return buildResult(parsed, subtotal, "京王ストア商品ゾーン解析")
        }

        fallbackFromZone(lines, zone, subtotal, storeProfile)?.let { return it }

        return KeioExtractionResult(
            items = emptyList(),
            adoptedReason = "京王ストア: 商品行未検出",
            subtotalMatched = false
        )
    }

    private fun parseLinesInZone(
        lines: List<String>,
        zone: DetailZone,
        profile: StoreHeuristics.StoreProfile
    ): List<OcrLineItem> {
        val items = mutableListOf<OcrLineItem>()
        zone.sliceLines(lines).forEachIndexed { offset, raw ->
            val index = zone.startLineIndex + offset
            val line = raw.trim()
            if (line.isBlank()) return@forEachIndexed
            if (isExcludedKeioProductLine(line, profile)) return@forEachIndexed
            parseProductLine(line, profile)?.let { items.add(it) }
        }
        return items
    }

    private fun fallbackFromZone(
        lines: List<String>,
        zone: DetailZone,
        subtotal: Int?,
        profile: StoreHeuristics.StoreProfile
    ): KeioExtractionResult? {
        if (subtotal == null) return null

        val subtotalIndex = lines.indexOfFirst { line ->
            val trimmed = line.trim()
            trimmed.contains("小計") && !trimmed.contains("軽")
        }.takeIf { it >= 0 } ?: lines.size

        val candidates = buildList {
            for (index in zone.startLineIndex until zone.endLineIndex) {
                collectCandidate(lines, index, subtotal, subtotalIndex, zone, profile)?.let { add(it) }
            }
        }.filter { it.score > 0 }

        val best = candidates.maxWithOrNull(
            compareBy<ScoredCandidate> { it.score }
                .thenBy { kotlin.math.abs(subtotalIndex - it.index) }
        ) ?: return null

        val item = OcrLineItem(
            name = best.name,
            amount = best.amount,
            rawLine = "${best.name} / ¥${best.amount}"
        )
        return buildResult(
            items = listOf(item),
            subtotal = subtotal,
            reason = "京王ストア商品ゾーンフォールバック（score=${best.score}）"
        )
    }

    private fun collectCandidate(
        lines: List<String>,
        index: Int,
        subtotal: Int,
        subtotalIndex: Int,
        zone: DetailZone,
        profile: StoreHeuristics.StoreProfile
    ): ScoredCandidate? {
        val line = lines.getOrNull(index)?.trim().orEmpty()
        if (line.isBlank() || isExcludedKeioProductLine(line, profile)) return null

        parseProductLine(line, profile)?.let { item ->
            val score = scoreCandidate(
                index = index,
                line = line,
                name = item.name,
                amount = item.amount ?: subtotal,
                subtotal = subtotal,
                subtotalIndex = subtotalIndex,
                zone = zone,
                parsed = true
            )
            if (score <= 0) return null
            return ScoredCandidate(
                index = index,
                line = line,
                name = item.name,
                amount = item.amount ?: subtotal,
                score = score
            )
        }

        val name = nameFromKeioProductLine(line, profile) ?: return null
        if (isExcludedKeioProductLine(line, profile, name)) return null
        if (!OcrLineHeuristics.isValidProductName(name)) return null

        val amount = resolveFallbackAmount(line, subtotal)
        val score = scoreCandidate(
            index = index,
            line = line,
            name = name,
            amount = amount,
            subtotal = subtotal,
            subtotalIndex = subtotalIndex,
            zone = zone,
            parsed = false
        )
        if (score <= 0) return null
        return ScoredCandidate(
            index = index,
            line = line,
            name = name,
            amount = amount,
            score = score
        )
    }

    private fun scoreCandidate(
        index: Int,
        line: String,
        name: String,
        amount: Int,
        subtotal: Int,
        subtotalIndex: Int,
        zone: DetailZone,
        parsed: Boolean
    ): Int {
        if (OcrLineHeuristics.isKeioNonProductCandidateLine(line, name, StoreHeuristics.keioStore)) {
            return Int.MIN_VALUE / 2
        }

        var score = 0
        if (zone.containsIndex(index)) score += 30
        if (parsed) score += 100
        if (ReceiptZoneDetector.isStarMarkProductLine(line)) score += 80
        if (ReceiptZoneDetector.isKeioProductLine(line)) score += 80
        if (Regex("""^[※＊#＃]?\s*[0-9０-９]{1,3}\b""").containsMatchIn(line)) score += 60
        if (amount == subtotal) score += 50
        if (OcrLineHeuristics.parseLineAmount(line, allowBareNumber = true) == subtotal) score += 40
        if (OcrLineHeuristics.isKnownShortFoodName(name)) score += 40
        if (OcrLineHeuristics.looksLikeFoodProductName(name)) score += 25
        if (subtotalIndex > index) {
            score += (20 - (subtotalIndex - index).coerceAtMost(4) * 4).coerceAtLeast(0)
        }
        if (name.endsWith("店")) score -= 200
        return score
    }

    private fun resolveFallbackAmount(line: String, subtotal: Int): Int {
        if (line.contains("¥") || line.contains("￥")) {
            OcrLineHeuristics.parseLineAmount(line, allowBareNumber = false)?.let { amount ->
                if (amount == subtotal || amount >= 50) return amount
            }
        }
        val trailingAmount = Regex("""[¥￥]?\s*([0-9０-９,，]{2,5})\s*円?\s*$""")
            .find(OcrLineHeuristics.normalizeLine(line))
            ?.groupValues
            ?.get(1)
            ?.let(OcrLineHeuristics::parseYenToken)
        if (trailingAmount != null && (trailingAmount == subtotal || trailingAmount >= 50)) {
            return trailingAmount
        }
        return subtotal
    }

    private fun isExcludedKeioProductLine(
        line: String,
        profile: StoreHeuristics.StoreProfile,
        name: String = OcrLineHeuristics.cleanProductName(line, profile)
    ): Boolean {
        if (OcrLineHeuristics.isKeioAdOrHeaderLine(line)) return true
        return OcrLineHeuristics.isKeioNonProductCandidateLine(line, name, profile)
    }

    private fun parseProductLine(
        line: String,
        profile: StoreHeuristics.StoreProfile
    ): OcrLineItem? {
        val parsed = ReceiptLineParser.parseKeioProductLine(
            line = line,
            amountParser = OcrLineHeuristics::parseYenToken,
            profile = profile
        ) ?: return null
        if (isExcludedKeioProductLine(line, profile, parsed.nameRaw)) return null
        return OcrLineItem(
            name = parsed.nameRaw,
            amount = parsed.amount,
            rawLine = parsed.rawLine
        )
    }

    private fun nameFromKeioProductLine(
        line: String,
        profile: StoreHeuristics.StoreProfile
    ): String? {
        if (ReceiptZoneDetector.isKeioProductLine(line) || ReceiptZoneDetector.isStarMarkProductLine(line)) {
            return OcrLineHeuristics.cleanProductName(line, profile)
                .replace(Regex("""[¥￥].*$"""), "")
                .trim()
                .takeIf { it.isNotBlank() }
        }
        if (Regex("""^[※＊#＃]?\s*[0-9０-９]{1,3}\s*\S+""").containsMatchIn(line)) {
            return OcrLineHeuristics.cleanProductName(line, profile)
                .replace(Regex("""[¥￥].*$"""), "")
                .trim()
                .takeIf { it.isNotBlank() }
        }
        val cleaned = OcrLineHeuristics.cleanProductName(line, profile)
        return cleaned.takeIf {
            OcrLineHeuristics.countJapaneseChars(it) >= 2 &&
                OcrLineHeuristics.looksLikeFoodProductName(it)
        }
    }

    private fun buildResult(
        items: List<OcrLineItem>,
        subtotal: Int?,
        reason: String
    ): KeioExtractionResult {
        val sum = items.sumOf { it.amount ?: 0 }
        val subtotalMatched = subtotal != null && sum == subtotal
        return KeioExtractionResult(
            items = items,
            adoptedReason = reason,
            subtotalMatched = subtotalMatched
        )
    }
}
