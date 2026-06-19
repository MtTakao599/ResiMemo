package com.mttakao.resimemo.domain.ocr

/**
 * ML Kit OCR が表を列単位（注文内容列→単価列→金額列）で返した場合の復元。
 */
internal object RestaurantColumnOrderExtractor {

    internal data class ColumnOrderParse(
        val productNames: List<String>,
        val uchiItemAmounts: List<Int>,
        val summaryAmounts: List<Int>,
        val unitPriceColumnAmounts: List<Int>,
        val productScan: ProductNameScanResult = ProductNameScanResult()
    )

    internal data class ProductNameScanResult(
        val adopted: List<String> = emptyList(),
        val dropped: List<String> = emptyList(),
        val allSeen: List<String> = emptyList()
    )

    internal data class CorrectedItemAmounts(
        val amounts: List<Int>,
        val memos: List<String>
    )

    internal data class ColumnItemPairing(
        val productNames: List<String>,
        val itemAmounts: List<Int>,
        val itemSum: Int,
        val confirmedTotal: Int,
        val correction: CorrectedItemAmounts,
        val rejectedItemSets: List<String>,
        val selectedReason: String
    )

    private val columnBoundaryHeaders = setOf(
        "単価", "数", "数量", "金額", "合計", "内税", "お預かり", "お預り", "カード", "お釣り"
    )

    private val productNameRegionEndKeywords = listOf(
        "合計(消費税込)", "合計(税込)", "合計（消費税込）", "合計（税込）",
        "内税10%", "内税109", "内税[軽税8%]",
        "お預かり", "お預り", "カード", "お釣り",
        "登録番号", "TEL", "BUILDING"
    )

    fun detectColumnOrderLayout(lines: List<String>): Boolean {
        val hasProductHeader = lines.any { isProductColumnHeader(it) }
        val hasAmountHeader = lines.indexOfFirst { isAmountColumnHeader(it) } >= 0
        val hasUnitPriceHeader = lines.any { isUnitPriceColumnHeader(it) }
        if (!hasProductHeader || !hasAmountHeader) return false
        if (!hasUnitPriceHeader) return false

        val products = extractProductNameColumn(lines).adopted
        val amounts = extractUchiAmountColumn(lines)
        return products.size >= 3 && amounts.size >= 3
    }

    fun parse(lines: List<String>): ColumnOrderParse? {
        val productScan = extractProductNameColumn(lines)
        if (productScan.adopted.isEmpty()) return null

        val uchiAmounts = extractUchiAmountColumn(lines)
        if (uchiAmounts.isEmpty()) return null

        val amountHeaderIndex = lines.indexOfFirst { isAmountColumnHeader(it) }
        val summaryAmounts = if (amountHeaderIndex >= 0) {
            extractSummaryAmountsAfterAmountHeader(lines, amountHeaderIndex + 1)
        } else {
            emptyList()
        }
        val unitPrices = extractUnitPriceColumnAmounts(lines)

        return ColumnOrderParse(
            productNames = productScan.adopted,
            uchiItemAmounts = uchiAmounts,
            summaryAmounts = summaryAmounts,
            unitPriceColumnAmounts = unitPrices,
            productScan = productScan
        )
    }

    internal fun resolveColumnItemAmounts(lines: List<String>): CorrectedItemAmounts? {
        val parsed = parse(lines) ?: return null
        val rawAmounts = parsed.uchiItemAmounts.take(parsed.productNames.size)
        if (rawAmounts.isEmpty()) return null
        val totalCandidates = resolveTrustedTotalCandidates(parsed, lines, hintedTotal = null)
        return correctQuantityPrefixedItemAmounts(rawAmounts, totalCandidates)
    }

    fun extract(
        lines: List<String>,
        hintedTotal: Int?,
        hintedTax: Int?
    ): RestaurantTableExtraction? {
        val parsed = parse(lines) ?: return null
        val totalCandidates = resolveTrustedTotalCandidates(parsed, lines, hintedTotal)
        if (totalCandidates.isEmpty()) return null

        val pairing = resolveColumnItemPairing(
            productNames = parsed.productNames,
            uchiAmounts = parsed.uchiItemAmounts,
            totalCandidates = totalCandidates
        ) ?: return null

        val rows = pairing.productNames.mapIndexed { index, name ->
            val amount = pairing.itemAmounts[index]
            val unitPrice = parsed.unitPriceColumnAmounts.getOrNull(index) ?: amount
            RestaurantTableRow(
                name = name,
                unitPrice = unitPrice,
                quantity = RestaurantTableLineItemExtractor.inferQuantityFromAmount(amount, unitPrice) ?: 1.0,
                amount = amount,
                rawLine = "$name / ¥$amount"
            )
        }

        val notes = mutableListOf(
            "列順OCRフォールバック: 商品${rows.size}件 / 内付き金額${pairing.itemAmounts.size}件",
            "明細合計${pairing.itemSum} = 合計${pairing.confirmedTotal}",
            pairing.selectedReason
        )
        pairing.correction.memos.forEach { notes.add(it) }

        return RestaurantTableLineItemExtractor.buildColumnOrderExtraction(
            rows = rows,
            targetTotal = pairing.confirmedTotal,
            notes = notes,
            debug = RestaurantTableDebugInfo(
                extractionSource = "text_column_order_fallback",
                productColumnCandidates = parsed.productScan.allSeen,
                unitPriceColumnCandidates = parsed.unitPriceColumnAmounts,
                amountColumnCandidates = pairing.itemAmounts,
                columnProductNames = pairing.productNames,
                columnItemAmounts = pairing.itemAmounts,
                columnItemSum = pairing.itemSum,
                columnSummaryAmounts = parsed.summaryAmounts,
                excludedUnitPriceCandidates = parsed.unitPriceColumnAmounts,
                summaryCandidates = totalCandidates,
                amountCorrectionMemos = pairing.correction.memos,
                droppedProductNameCandidates = parsed.productScan.dropped,
                rejectedItemSets = pairing.rejectedItemSets,
                selectedReason = pairing.selectedReason
            )
        )
    }

    internal fun resolveColumnItemPairing(
        productNames: List<String>,
        uchiAmounts: List<Int>,
        totalCandidates: List<Int>
    ): ColumnItemPairing? {
        if (productNames.size < 3) return null
        if (uchiAmounts.size < productNames.size) return null

        val rejectedItemSets = buildRejectedItemSetNotes(
            productNames = productNames,
            uchiAmounts = uchiAmounts,
            totalCandidates = totalCandidates
        )

        val rawItemAmounts = uchiAmounts.take(productNames.size)
        val correction = correctQuantityPrefixedItemAmounts(rawItemAmounts, totalCandidates)
        val itemAmounts = correction.amounts
        val itemSum = itemAmounts.sum()
        val confirmedTotal = totalCandidates.firstOrNull { it == itemSum } ?: return null

        val selectedReason =
            "productNames=${productNames.size}, amounts=${itemAmounts.size}, itemSum=$itemSum matched total $confirmedTotal"

        return ColumnItemPairing(
            productNames = productNames,
            itemAmounts = itemAmounts,
            itemSum = itemSum,
            confirmedTotal = confirmedTotal,
            correction = correction,
            rejectedItemSets = rejectedItemSets,
            selectedReason = selectedReason
        )
    }

    internal fun buildRejectedItemSetNotes(
        productNames: List<String>,
        uchiAmounts: List<Int>,
        totalCandidates: List<Int>
    ): List<String> {
        val targetTotal = totalCandidates.firstOrNull() ?: return emptyList()
        val rejected = mutableListOf<String>()

        if (productNames.size < uchiAmounts.size) {
            val partialRaw = uchiAmounts.take(productNames.size)
            val partialSum = partialRaw.sum()
            if (partialSum != targetTotal) {
                rejected.add(
                    "${partialRaw.joinToString(" + ")} = $partialSum != $targetTotal"
                )
            }
        }

        if (uchiAmounts.size >= 5) {
            val suspiciousThree = listOf(uchiAmounts[0], uchiAmounts[2], uchiAmounts[3])
            if (suspiciousThree.size == 3) {
                val correctedThree = correctQuantityPrefixedItemAmounts(suspiciousThree, totalCandidates).amounts
                val suspiciousSum = correctedThree.sum()
                if (suspiciousSum != targetTotal) {
                    rejected.add(
                        "${correctedThree.joinToString(" + ")} = $suspiciousSum != $targetTotal"
                    )
                }
            }
        }

        return rejected
    }

    internal fun resolveTrustedTotalCandidates(
        parsed: ColumnOrderParse,
        lines: List<String>,
        hintedTotal: Int?
    ): List<Int> {
        val excluded = parsed.unitPriceColumnAmounts.toSet()
        val candidates = linkedSetOf<Int>()

        parsed.summaryAmounts
            .filter { amount -> amount >= 1000 && amount !in excluded }
            .forEach { candidates.add(it) }

        lines.forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isBlank()) return@forEach
            val isPaymentOrTotal = line.contains("合計") ||
                line.contains("お預") ||
                line.contains("カード")
            if (!isPaymentOrTotal) return@forEach
            extractAllAmountTokens(line)
                .filter { amount -> amount >= 1000 && amount !in excluded }
                .forEach { candidates.add(it) }
        }

        hintedTotal?.takeIf { it >= 1000 && it !in excluded }?.let { candidates.add(it) }
        return candidates.toList()
    }

    internal fun correctQuantityPrefixedItemAmounts(
        rawAmounts: List<Int>,
        totalCandidates: List<Int>
    ): CorrectedItemAmounts {
        if (totalCandidates.isEmpty()) {
            return CorrectedItemAmounts(amounts = rawAmounts, memos = emptyList())
        }

        val corrected = rawAmounts.toMutableList()
        val memos = mutableListOf<String>()

        for (index in corrected.indices) {
            val amount = corrected[index]
            val leadingQuantityCorrection = tryCorrectQuantityPrefixedAmount(
                amount = amount,
                allAmounts = corrected,
                replaceIndex = index,
                totalCandidates = totalCandidates
            ) ?: continue

            corrected[index] = leadingQuantityCorrection.correctedAmount
            memos.add(leadingQuantityCorrection.memo)
        }

        return CorrectedItemAmounts(amounts = corrected, memos = memos)
    }

    internal data class QuantityPrefixCorrection(
        val correctedAmount: Int,
        val memo: String
    )

    internal fun tryCorrectQuantityPrefixedAmount(
        amount: Int,
        allAmounts: List<Int>,
        replaceIndex: Int,
        totalCandidates: List<Int>
    ): QuantityPrefixCorrection? {
        if (amount < 10_000) return null

        val digits = amount.toString()
        val leadingDigit = digits.first().digitToIntOrNull() ?: return null
        if (leadingDigit !in 1..9) return null

        val suffix = digits.substring(1).toIntOrNull() ?: return null
        if (suffix !in 100..9_999) return null

        val correctedAmounts = allAmounts.toMutableList().also { it[replaceIndex] = suffix }
        val correctedSum = correctedAmounts.sum()
        val matchedTotal = totalCandidates.firstOrNull { it == correctedSum } ?: return null

        return QuantityPrefixCorrection(
            correctedAmount = suffix,
            memo = "$amount -> $suffix because leading quantity digit removed and item sum matched total $matchedTotal"
        )
    }

    internal fun extractProductNameColumn(lines: List<String>): ProductNameScanResult {
        val headerIndex = lines.indexOfFirst { isProductColumnHeader(it) }
        if (headerIndex < 0) return ProductNameScanResult()

        val adopted = mutableListOf<String>()
        val dropped = mutableListOf<String>()
        val allSeen = mutableListOf<String>()
        val seen = linkedSetOf<String>()

        for (index in headerIndex + 1 until lines.size) {
            val line = lines[index].trim()
            if (line.isBlank()) continue
            if (isProductNameRegionEndBoundary(line)) break
            if (isRestaurantColumnSkipLine(line)) continue
            if (!isBroadColumnProductNameCandidate(line)) continue

            val name = OcrLineHeuristics.cleanProductName(line, StoreHeuristics.restaurant)
            if (name.isBlank()) continue

            val dedupeKey = name.replace(" ", "").replace("　", "")
            if (dedupeKey in seen) continue
            allSeen.add(name)

            val accepted = when {
                OcrLineHeuristics.isValidRestaurantProductName(name) -> true
                OcrLineHeuristics.isRestaurantColumnOrderProductName(name) -> true
                OcrLineHeuristics.isRecoverableProductName(line, name) -> true
                else -> false
            }

            if (accepted) {
                adopted.add(name)
                seen.add(dedupeKey)
            } else {
                dropped.add(name)
            }
        }

        return ProductNameScanResult(
            adopted = adopted,
            dropped = dropped,
            allSeen = allSeen
        )
    }

    internal fun extractUchiAmountColumn(lines: List<String>): List<Int> {
        val headerIndex = lines.indexOfFirst { isAmountColumnHeader(it) }
        if (headerIndex < 0) return emptyList()

        val amounts = mutableListOf<Int>()
        for (index in headerIndex + 1 until lines.size) {
            val line = lines[index].trim()
            if (line.isBlank()) continue
            if (OcrLineHeuristics.isRestaurantFooterMetadataLine(line)) break
            if (isProductColumnEndBoundary(line) && !isUchiAmountLine(line)) break

            if (isUchiAmountLine(line)) {
                parseAmountFromLine(line)?.let { amounts.add(it) }
                continue
            }

            if (amounts.isNotEmpty() && !isUchiAmountLine(line)) {
                break
            }
        }
        return amounts
    }

    internal fun extractUnitPriceColumnAmounts(lines: List<String>): List<Int> {
        val headerIndex = lines.indexOfFirst { isUnitPriceColumnHeader(it) }
        if (headerIndex < 0) return emptyList()

        val endIndex = lines.indices.firstOrNull { index ->
            index > headerIndex && (
                isAmountColumnHeader(lines[index]) ||
                    isQuantityColumnHeader(lines[index]) ||
                    lines[index].trim().contains("合計(消費税込)") ||
                    (lines[index].trim().contains("合計") && lines[index].trim().contains("税"))
                )
        } ?: lines.size

        val amounts = mutableListOf<Int>()
        for (index in headerIndex + 1 until endIndex) {
            val line = lines[index].trim()
            if (line.isBlank()) continue
            if (isColumnBoundaryHeaderLine(line)) break
            parseAmountFromLine(line)?.let { amount ->
                if (amount in 50..999_999) amounts.add(amount)
            }
        }
        return amounts
    }

    internal fun extractSummaryAmountsAfterAmountHeader(
        lines: List<String>,
        startIndex: Int
    ): List<Int> {
        val amounts = mutableListOf<Int>()

        for (index in startIndex until lines.size) {
            val line = lines[index].trim()
            if (line.isBlank()) continue
            if (OcrLineHeuristics.isRestaurantFooterMetadataLine(line)) break
            if (line.contains("お預") || line.contains("カード") || line.contains("お釣")) break

            if (isUchiAmountLine(line)) {
                continue
            }

            extractAllAmountTokens(line).forEach { amount ->
                if (amount >= 0) amounts.add(amount)
            }
        }
        return amounts.distinct()
    }

    private fun isProductNameRegionEndBoundary(line: String): Boolean {
        if (OcrLineHeuristics.isRestaurantFooterMetadataLine(line)) return true
        val compact = line.trim().replace(" ", "").replace("　", "")
        if (productNameRegionEndKeywords.any { keyword ->
                compact.contains(keyword.replace(" ", "")) || line.contains(keyword)
            }
        ) {
            return true
        }
        if (compact.contains("合計") && compact.contains("税")) return true
        if (line.contains("いつも御利用") || line.contains("またのご来店")) return true
        return false
    }

    private fun isRestaurantColumnSkipLine(line: String): Boolean {
        if (isUnitPriceColumnHeader(line)) return true
        if (isQuantityColumnHeader(line)) return true
        if (isAmountColumnHeader(line)) return true
        if (isColumnBoundaryHeaderLine(line)) return true
        if (parseAmountFromLine(line) != null && line.replace(" ", "").length <= 8) return true
        if (Regex("""^[0-9０-９.,¥￥内)\s]+$""").matches(line.trim())) return true
        if (OcrLineHeuristics.isNumericNoiseLine(line)) return true
        return false
    }

    internal fun isProductColumnHeader(line: String): Boolean {
        val compact = line.trim().replace(" ", "").replace("　", "")
        return compact == "注文内容" || compact.startsWith("注文内容")
    }

    internal fun isAmountColumnHeader(line: String): Boolean {
        val compact = line.trim().replace(" ", "").replace("　", "")
        return compact == "金額" || (compact.startsWith("金額") && compact.length <= 4)
    }

    internal fun isUnitPriceColumnHeader(line: String): Boolean {
        val compact = line.trim().replace(" ", "").replace("　", "")
        return compact == "単価" || (compact.startsWith("単価") && compact.length <= 6)
    }

    private fun isQuantityColumnHeader(line: String): Boolean {
        val compact = line.trim().replace(" ", "").replace("　", "")
        return compact == "数" || compact == "数量" || compact == "数数"
    }

    private fun isProductColumnEndBoundary(line: String): Boolean {
        if (isUnitPriceColumnHeader(line)) return true
        if (isQuantityColumnHeader(line)) return true
        if (isAmountColumnHeader(line)) return true
        if (isColumnBoundaryHeaderLine(line)) return true
        val compact = line.trim().replace(" ", "")
        if (compact.contains("合計(消費税込)")) return true
        if (compact.contains("合計") && compact.contains("税")) return true
        return false
    }

    private fun isColumnBoundaryHeaderLine(line: String): Boolean {
        val compact = line.trim().replace(" ", "").replace("　", "")
        if (compact in columnBoundaryHeaders) return true
        if (OcrLineHeuristics.isRestaurantTitleOrHeaderLine(line)) return true
        if (OcrLineHeuristics.isRestaurantMetadataLine(line)) return true
        if (Regex("""(?i)^No\.?\s*\d+""").containsMatchIn(compact)) return true
        if (line.contains("担当") && line.contains("No")) return true
        if (compact == "販売" || line.startsWith("販売 ")) return true
        return false
    }

    private fun isBroadColumnProductNameCandidate(line: String): Boolean {
        if (line.isBlank()) return false
        if (isColumnBoundaryHeaderLine(line)) return false
        if (OcrLineHeuristics.isRestaurantFooterMetadataLine(line)) return false
        if (line.contains("BUILDING") || line.contains("TEL")) return false
        if (Regex("""^[0-9０-９.,¥￥内)\s]+$""").matches(line.trim())) return false
        return OcrLineHeuristics.countJapaneseChars(line) >= 2 ||
            OcrLineHeuristics.isRestaurantColumnOrderProductName(line)
    }

    internal fun isUchiAmountLine(line: String): Boolean {
        val normalized = OcrLineHeuristics.normalizeLine(line.trim())
        return normalized.contains("内") &&
            (normalized.contains("¥") || normalized.contains("￥") || Regex("""[0-9]{2,}""").containsMatchIn(normalized))
    }

    internal fun parseAmountFromLine(line: String): Int? {
        val normalized = OcrLineHeuristics.normalizeLine(line.trim())
            .replace("内", "")
            .replace(")", "")
            .replace("）", "")
            .trim()
        return OcrLineHeuristics.parseYenToken(normalized.replace(" ", ""))
            ?: OcrLineHeuristics.normalizeDigits(normalized)
                .replace(",", "")
                .replace(" ", "")
                .toIntOrNull()
    }

    internal fun extractAllAmountTokens(line: String): List<Int> {
        val normalized = OcrLineHeuristics.normalizeLine(line)
        return Regex("""[0-9][0-9,，]*""")
            .findAll(normalized)
            .mapNotNull { match ->
                OcrLineHeuristics.parseYenToken(match.value.replace(")", ""))
            }
            .toList()
    }
}
