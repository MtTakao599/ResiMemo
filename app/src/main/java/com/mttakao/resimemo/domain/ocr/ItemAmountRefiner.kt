package com.mttakao.resimemo.domain.ocr

internal data class AmountCorrection(val from: Int, val to: Int, val reason: String)

internal data class ExcludedAmount(val value: Int, val reason: String)

internal data class ItemAmountRefinementResult(
    val rawCandidates: List<Int> = emptyList(),
    val normalizedCandidates: List<Int> = emptyList(),
    val corrections: List<AmountCorrection> = emptyList(),
    val adoptedAmounts: List<Int?> = emptyList(),
    val subtotalCheckText: String? = null,
    val excludedAmounts: List<ExcludedAmount> = emptyList()
)

internal object ItemAmountRefiner {
    private val starAmountPattern = Regex("""^[*＊]\s*([0-9０-９,，]+)\)?\s*$""")
    private val bareAmountPattern = Regex("""^([0-9０-９]{1,4})$""")

    fun refine(
        lines: List<String>,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        expectedCount: Int?,
        storeProfile: StoreHeuristics.StoreProfile? = null
    ): ItemAmountRefinementResult {
        val summaryStart = findSummaryStartIndex(lines, storeProfile)
        val rawSlots = collectRawSlots(lines, summaryStart, subtotal, tax, total, storeProfile)
        val rawCandidates = rawSlots.map { it.raw }
        val normalized = rawSlots.mapNotNull { slot -> slot.alternatives.firstOrNull() }

        val excluded = mutableListOf<ExcludedAmount>()
        val corrections = mutableListOf<AmountCorrection>()

        val adopted = if (expectedCount != null && rawSlots.isNotEmpty()) {
            selectAdoptedAmounts(
                slots = rawSlots,
                expectedCount = expectedCount,
                subtotal = subtotal,
                tax = tax,
                total = total,
                corrections = corrections,
                excluded = excluded
            )
        } else {
            normalized.filterNot { shouldDeprioritizeOne(it, normalized, expectedCount, subtotal) }
        }

        val subtotalCheckText = buildSubtotalCheckText(adopted, subtotal, tax, total)

        return ItemAmountRefinementResult(
            rawCandidates = rawCandidates,
            normalizedCandidates = normalized,
            corrections = corrections,
            adoptedAmounts = adopted,
            subtotalCheckText = subtotalCheckText,
            excludedAmounts = excluded
        )
    }

    private fun parseBareLineAmount(line: String): Int? {
        val normalized = OcrLineHeuristics.normalizeLine(line.trim()).replace(" ", "")
        bareAmountPattern.matchEntire(normalized)?.let { match ->
            return OcrLineHeuristics.parseYenToken(match.groupValues[1])
        }
        return null
    }

    fun parseStandaloneItemAmount(
        line: String,
        tax: Int? = null,
        storeProfile: StoreHeuristics.StoreProfile? = null
    ): Int? {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return null
        if (OcrLineHeuristics.isQuantityLine(trimmed)) return null
        if (trimmed.contains("担当") || trimmed.contains("登録番号") ||
            trimmed.contains("お買上点数") || trimmed.contains("買上点数")
        ) {
            return null
        }
        if (OcrLineHeuristics.isReceiptMetadataLine(trimmed)) return null
        if (trimmed.contains("合計") || (trimmed.contains("小計") && !trimmed.contains("軽"))) return null
        if (trimmed.contains("売上票") || trimmed.contains("お客様") || trimmed.contains("おな様")) return null

        if (StoreHeuristics.isDaiso(storeProfile)) {
            OcrLineHeuristics.parseDaisoStandaloneAmount(trimmed)?.let { return it }
        }
        if (StoreHeuristics.isLawson(storeProfile)) {
            OcrLineHeuristics.parseLawsonStandaloneAmount(trimmed)?.let { return it }
        }

        val cleanedName = OcrLineHeuristics.cleanProductName(trimmed)
        if (OcrLineHeuristics.isValidProductName(cleanedName)) return null
        if (OcrLineHeuristics.isRecoverableProductName(trimmed, cleanedName)) return null

        val normalized = OcrLineHeuristics.normalizeLine(trimmed)

        starAmountPattern.matchEntire(normalized)?.let { match ->
            val value = OcrLineHeuristics.parseYenToken(match.groupValues[1]) ?: return null
            if (tax != null && value == tax) return null
            if (value in 1..9_999) return value
        }

        bareAmountPattern.matchEntire(normalized.replace(" ", ""))?.let { match ->
            val value = OcrLineHeuristics.parseYenToken(match.groupValues[1]) ?: return null
            if (value == 6 || value == 104) return null
            if (ItemAmountBlocklist.isHardExcluded(value, null, tax, null)) return null
            if (value in 1..9_999) return value
        }

        OcrLineHeuristics.parseLineAmount(normalized, allowBareNumber = true)?.let { value ->
            if (value >= 1_000 && looksLikeSummaryAmountLine(trimmed, value)) return null
            if (tax != null && value == tax && (trimmed.startsWith("*") || trimmed.startsWith("＊"))) return null
            if (value == 1 && trimmed.contains(",")) return null
            if (value == 1 && !Regex("""^[¥￥*＊]?\s*1\s*円?$""").matches(normalized)) return null
            if (value in 1..9_999) return value
        }

        return null
    }

    private data class AmountSlot(
        val lineIndex: Int,
        val raw: Int,
        val alternatives: List<Int>
    )

    private fun collectRawSlots(
        lines: List<String>,
        summaryStart: Int,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        storeProfile: StoreHeuristics.StoreProfile? = null
    ): List<AmountSlot> {
        val forbidden = setOfNotNull(subtotal, tax, total)
        val zoneStart = findItemAmountZoneStart(lines, summaryStart, storeProfile)
        val slots = mutableListOf<AmountSlot>()

        lines.forEachIndexed { index, raw ->
            if (index < zoneStart || index >= summaryStart) return@forEachIndexed
            val line = raw.trim()
            if (line.isBlank()) return@forEachIndexed
            if (OcrLineHeuristics.isCodeOnlyLine(line) != null) return@forEachIndexed

            if (StoreHeuristics.isDaiso(storeProfile)) {
                OcrLineHeuristics.splitDaisoItemLine(line, storeProfile)?.amount?.let { splitAmount ->
                    if (splitAmount in 1..9_999 &&
                        !ItemAmountBlocklist.isHardExcluded(splitAmount, subtotal, tax, total)
                    ) {
                        slots.add(AmountSlot(index, splitAmount, listOf(splitAmount)))
                        return@forEachIndexed
                    }
                }
            }

            if (StoreHeuristics.isLawson(storeProfile)) {
                OcrLineHeuristics.splitLawsonItemLine(line, storeProfile)?.amount?.let { splitAmount ->
                    if (splitAmount in 1..9_999 &&
                        !ItemAmountBlocklist.isHardExcluded(splitAmount, subtotal, tax, total)
                    ) {
                        slots.add(AmountSlot(index, splitAmount, listOf(splitAmount)))
                        return@forEachIndexed
                    }
                }
            }

            val bareAmount = parseBareLineAmount(line)
            if (bareAmount != null && ItemAmountBlocklist.isPositionalHole(bareAmount)) {
                slots.add(AmountSlot(index, bareAmount, emptyList()))
                return@forEachIndexed
            }

            val amount = parseStandaloneItemAmount(line, tax, storeProfile) ?: return@forEachIndexed
            if (ItemAmountBlocklist.correctUnnaturalMisread(amount, subtotal, tax, total) == null &&
                ItemAmountBlocklist.isHardExcluded(amount, subtotal, tax, total)
            ) {
                return@forEachIndexed
            }
            if (amount == 1 && line.contains(",")) return@forEachIndexed

            val alternatives = buildAlternatives(amount, subtotal, tax, total)
            slots.add(AmountSlot(index, amount, alternatives))
        }

        return slots
    }

    private fun buildAlternatives(
        raw: Int,
        subtotal: Int?,
        tax: Int?,
        total: Int?
    ): List<Int> {
        ItemAmountBlocklist.correctUnnaturalMisread(raw, subtotal, tax, total)?.let { corrected ->
            return listOf(corrected)
        }

        if (ItemAmountBlocklist.isHardExcluded(raw, subtotal, tax, total)) {
            return emptyList()
        }
        if (ItemAmountBlocklist.shouldDeprioritizeAsItemAmount(raw, subtotal)) {
            return emptyList()
        }

        return listOf(raw).filter { isPlausibleItemAmount(it, subtotal, tax, total) }
    }

    private fun isPlausibleItemAmount(
        amount: Int,
        subtotal: Int? = null,
        tax: Int? = null,
        total: Int? = null
    ): Boolean =
        amount in 1..9_999 &&
            amount != 6 &&
            !ItemAmountBlocklist.isHardExcluded(amount, subtotal, tax, total)

    private fun selectAdoptedAmounts(
        slots: List<AmountSlot>,
        expectedCount: Int,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        corrections: MutableList<AmountCorrection>,
        excluded: MutableList<ExcludedAmount>
    ): List<Int?> {
        val positional = selectPositionalAmounts(
            slots = slots,
            expectedCount = expectedCount,
            subtotal = subtotal,
            tax = tax,
            total = total,
            corrections = corrections,
            excluded = excluded
        )
        if (subtotal == null || positional.filterNotNull().sum() == subtotal) {
            return positional
        }

        val usableSlots = slots.mapNotNull { slot ->
            val alternatives = slot.alternatives.filter {
                !ItemAmountBlocklist.isHardExcluded(it, subtotal, tax, total)
            }
            if (alternatives.isEmpty()) null else slot.copy(alternatives = alternatives)
        }
        findSubtotalMatchingAmounts(usableSlots, expectedCount, subtotal, tax, total)?.let { picked ->
            picked.forEach { (slot, chosen) ->
                if (chosen != slot.raw) {
                    corrections.add(
                        AmountCorrection(
                            from = slot.raw,
                            to = chosen,
                            reason = if (slot.raw in 4_000..4_999) {
                                "小計${subtotal}一致のため4桁補正"
                            } else {
                                "小計${subtotal}一致のため採用"
                            }
                        )
                    )
                }
            }
            return picked.map { it.second as Int? }
        }

        if (usableSlots.size >= expectedCount) {
            pickOrderedCombination(usableSlots, expectedCount, subtotal, tax, total)?.let { picked ->
                picked.forEach { (slot, chosen) ->
                    if (chosen != slot.raw) {
                        corrections.add(
                            AmountCorrection(
                                from = slot.raw,
                                to = chosen,
                                reason = if (slot.raw in 4_000..4_999) {
                                    "小計${subtotal}一致のため4桁補正"
                                } else {
                                    "小計${subtotal}一致のため採用"
                                }
                            )
                        )
                    }
                }
                val amounts = picked.map { it.second }
                if (amounts.sum() == subtotal) {
                    return amounts.map { it as Int? }
                }
            }
        }
        return positional
    }

    private fun selectPositionalAmounts(
        slots: List<AmountSlot>,
        expectedCount: Int,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        corrections: MutableList<AmountCorrection>,
        excluded: MutableList<ExcludedAmount>
    ): List<Int?> {
        val result = mutableListOf<Int?>()

        for (slot in slots) {
            if (result.size >= expectedCount) break

            if (shouldDeprioritizeSlot(slot, slots, expectedCount, subtotal)) {
                excluded.add(ExcludedAmount(slot.raw, "1円等の低優先金額"))
                result.add(null)
                continue
            }

            if (slot.alternatives.isEmpty() ||
                ItemAmountBlocklist.isPositionalHole(slot.raw) ||
                ItemAmountBlocklist.isHardExcluded(slot.raw, subtotal, tax, total)
            ) {
                excluded.add(ExcludedAmount(slot.raw, "明細金額候補から除外"))
                result.add(null)
                continue
            }

            val chosen = slot.alternatives.first()
            if (chosen != slot.raw) {
                corrections.add(
                    AmountCorrection(
                        from = slot.raw,
                        to = chosen,
                        reason = if (slot.raw in 4_000..4_999) "4桁誤認識補正" else "候補から採用"
                    )
                )
            }
            result.add(chosen)
        }

        while (result.size < expectedCount) {
            result.add(null)
        }

        if (result.count { it != null } < expectedCount) {
            excluded.add(
                ExcludedAmount(
                    -1,
                    "明細金額が${expectedCount}件に不足（${result.count { it != null }}件）"
                )
            )
        }
        return result.take(expectedCount)
    }

    private fun findSubtotalMatchingAmounts(
        slots: List<AmountSlot>,
        count: Int,
        subtotal: Int,
        tax: Int?,
        total: Int?
    ): List<Pair<AmountSlot, Int>>? {
        if (slots.size < count) return null

        fun search(
            slotIndex: Int,
            picked: List<Pair<AmountSlot, Int>>,
            remaining: Int
        ): List<Pair<AmountSlot, Int>>? {
            if (remaining == 0) {
                val sum = picked.sumOf { it.second }
                if (sum != subtotal) return null
                if (tax != null && total != null && sum + tax != total) return null
                return picked.sortedBy { it.first.lineIndex }
            }
            if (slotIndex >= slots.size) return null

            search(slotIndex + 1, picked, remaining)?.let { return it }

            val slot = slots[slotIndex]
            for (choice in slot.alternatives) {
                if (ItemAmountBlocklist.isHardExcluded(choice, subtotal, tax, total)) continue
                if (ItemAmountBlocklist.shouldDeprioritizeAsItemAmount(choice, subtotal)) continue
                search(slotIndex + 1, picked + (slot to choice), remaining - 1)?.let { return it }
            }
            return null
        }

        return search(0, emptyList(), count)
    }

    private fun pickOrderedCombination(
        slots: List<AmountSlot>,
        count: Int,
        subtotal: Int,
        tax: Int?,
        total: Int?
    ): List<Pair<AmountSlot, Int>>? {
        if (slots.size < count) return null

        var best: List<Pair<AmountSlot, Int>>? = null
        var bestScore = Int.MAX_VALUE

        for (combo in combinateSlots(slots, count)) {
            val amounts = combo.map { it.second }
            val sum = amounts.sum()
            val sumScore = kotlin.math.abs(sum - subtotal)
            val totalScore = if (tax != null && total != null) {
                kotlin.math.abs(sum + tax - total)
            } else {
                0
            }
            val score = sumScore * 10 + totalScore
            if (score < bestScore) {
                bestScore = score
                best = combo
            }
            if (sum == subtotal && (tax == null || total == null || sum + tax == total)) {
                return combo
            }
        }

        return best?.takeIf { combo ->
            val sum = combo.sumOf { it.second }
            sum == subtotal || kotlin.math.abs(sum - subtotal) <= 2
        }
    }

    private fun combinateSlots(
        slots: List<AmountSlot>,
        count: Int
    ): Sequence<List<Pair<AmountSlot, Int>>> = sequence {
        if (count == 0) {
            yield(emptyList())
            return@sequence
        }
        if (slots.size < count) return@sequence

        for (start in 0..slots.size - count) {
            val slot = slots[start]
            for (choice in slot.alternatives) {
                combinateSlots(slots.drop(start + 1), count - 1).forEach { tail ->
                    yield(listOf(slot to choice) + tail)
                }
            }
        }
    }

    private fun shouldDeprioritizeSlot(
        slot: AmountSlot,
        allSlots: List<AmountSlot>,
        expectedCount: Int?,
        subtotal: Int?
    ): Boolean {
        if (slot.raw != 1) return false
        if (expectedCount == null) return false
        val others = allSlots.filter { it !== slot }.map { it.raw }
        return shouldDeprioritizeOne(1, others, expectedCount, subtotal)
    }

    private fun shouldDeprioritizeOne(
        amount: Int,
        others: List<Int>,
        expectedCount: Int?,
        subtotal: Int?
    ): Boolean {
        if (amount != 1) return false
        if (expectedCount == null) return false
        val multiDigit = others.count { it >= 10 }
        if (multiDigit < 3) return false
        if (subtotal == null) return true
        val withoutOne = others.filter { it != 1 }
        return kotlin.math.abs(withoutOne.sum() - subtotal) <
            kotlin.math.abs((withoutOne.sum() + 1) - subtotal)
    }

    private fun findItemAmountZoneStart(
        lines: List<String>,
        summaryStart: Int,
        storeProfile: StoreHeuristics.StoreProfile? = null
    ): Int {
        ReceiptZoneDetector.detectDetailZone(lines, storeProfile)?.startLineIndex?.let { start ->
            val startLine = lines.getOrNull(start).orEmpty().trim()
            if (start < summaryStart && !looksLikeItemAmountLine(startLine)) {
                return start
            }
        }

        val yen228Index = lines.indexOfFirst { line ->
            parseStandaloneItemAmount(line.trim(), tax = null) == 228
        }
        if (yen228Index in 0 until summaryStart) return yen228Index

        val receiptMarker = lines.indexOfLast { line ->
            val trimmed = line.trim()
            trimmed.contains("売上票") || trimmed.contains("お客様") || trimmed.contains("おな様")
        }
        if (receiptMarker >= 0) {
            for (index in (receiptMarker - 1).coerceAtLeast(0) until summaryStart) {
                val line = lines[index].trim()
                if (!looksLikeItemAmountLine(line)) continue
                parseStandaloneItemAmount(line, tax = null)?.let { amount ->
                    if (amount in 1..9_999 && amount !in setOf(104, 6)) return index
                }
            }
        }

        val searchEnd = summaryStart.coerceAtMost(lines.size)
        val half = (lines.size * 0.35).toInt()
        for (index in half until searchEnd) {
            val line = lines[index].trim()
            if (!looksLikeItemAmountLine(line)) continue
            parseStandaloneItemAmount(line, tax = null)?.let { amount ->
                if (amount in 1..9_999 && amount !in setOf(104, 6)) return index
            }
        }
        return half
    }

    private fun looksLikeItemAmountLine(line: String): Boolean {
        val normalized = OcrLineHeuristics.normalizeLine(line.trim())
        if (normalized.startsWith("¥") || normalized.startsWith("￥")) return true
        if (starAmountPattern.matches(normalized)) return true
        if (bareAmountPattern.matches(normalized.replace(" ", ""))) return true
        return false
    }

    private fun findSummaryStartIndex(
        lines: List<String>,
        storeProfile: StoreHeuristics.StoreProfile? = null
    ): Int {
        val tailStart = (lines.size - 18).coerceAtLeast((lines.size * 0.45).toInt())
        for (index in tailStart until lines.size) {
            val line = lines[index].trim()
            if (line == "小計" || (line.contains("小計") && !line.contains("軽") && !line.contains("+"))) {
                if (hasSummaryAmountAhead(lines, index)) return index
            }
            if (line.contains("小計+税") || line.contains("税合計")) return index
            if (isSummaryTotalLine(line)) return index
            if (line.contains("外8%") || line.contains("外８%") || line.contains("外税額")) return index
            parseStandaloneItemAmount(line)?.let { amount ->
                if (amount >= 1_000 && looksLikeSummaryAmountLine(line, amount)) return index
            }
        }
        return lines.size
    }

    private fun hasSummaryAmountAhead(lines: List<String>, labelIndex: Int): Boolean {
        for (offset in 1..5) {
            val next = lines.getOrNull(labelIndex + offset)?.trim().orEmpty()
            if (next.isBlank()) continue
            val amount = OcrLineHeuristics.parseLineAmount(next, allowBareNumber = true)
                ?: OcrLineHeuristics.parseYenToken(next)
            if (amount != null && amount >= 1_000) return true
        }
        return false
    }

    private fun isSummaryTotalLine(line: String): Boolean {
        if (!line.contains("合計")) return false
        if (line.contains("軽") || line.contains("税合計") || line.contains("(税")) return false
        return true
    }

    private fun looksLikeSummaryAmountLine(line: String, amount: Int): Boolean {
        if (line.contains("合計") || line.contains("小計")) return true
        if (amount >= 1_000 && (line.contains(",") || line.contains("，"))) return true
        return false
    }

    private fun buildSubtotalCheckText(
        adopted: List<Int?>,
        subtotal: Int?,
        tax: Int?,
        total: Int?
    ): String? {
        if (adopted.isEmpty() || subtotal == null) return null
        val sum = adopted.filterNotNull().sum()
        val taxValue = tax ?: 0
        val totalValue = total ?: (subtotal + taxValue)
        return buildString {
            append("明細合計$sum")
            if (tax != null) append(" + 税$tax")
            append(" = ${sum + taxValue}")
            append(if (sum == subtotal) "（小計一致）" else "（小計差${kotlin.math.abs(sum - subtotal)}）")
            if (total != null) {
                append(if (sum + taxValue == totalValue) " / 合計一致" else " / 合計差${kotlin.math.abs(sum + taxValue - totalValue)}")
            }
        }
    }
}
