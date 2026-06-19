package com.mttakao.resimemo.domain.ocr

import kotlin.math.abs

internal data class MatsumotoExtractionResult(
    val items: List<OcrLineItem>,
    val adoptedReason: String,
    val subtotalMatched: Boolean,
    val debug: MatsumotoExtractionDebug = MatsumotoExtractionDebug()
)

/**
 * マツモトキヨシ向け: 3桁商品コード行とクーポン割引を商品単位で処理する。
 * 実機OCRの行順崩れにも対応するため、全文から商品候補を収集する。
 */
internal object MatsumotoKiyoshiLineItemExtractor {

    private data class MatsumotoParsedProduct(
        val lineIndex: Int,
        val nameRaw: String,
        val name: String,
        val storeItemCode: String?,
        val baseAmount: Int,
        var amount: Int,
        var discountApplied: Int = 0
    )

    fun extract(
        lines: List<String>,
        detailZone: DetailZone?,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        storeProfile: StoreHeuristics.StoreProfile
    ): MatsumotoExtractionResult {
        if (!StoreHeuristics.isMatsumotoKiyoshi(storeProfile)) {
            return MatsumotoExtractionResult(
                items = emptyList(),
                adoptedReason = "マツモトキヨシ以外",
                subtotalMatched = false
            )
        }

        val debugNotes = MatsumotoDebugNotes()
        val totalInference = ReceiptAmountClassifier.inferMatsumotoReceiptTotal(lines)
        val targetTotal = total ?: totalInference.total ?: subtotal
        debugNotes.totalSource = totalInference.totalSource
        debugNotes.taxSource = totalInference.taxSource
        debugNotes.excludedTotalCandidates.addAll(totalInference.excludedCandidates)

        val products = parseProductsWithIndices(
            lines = lines,
            profile = storeProfile,
            debugNotes = debugNotes
        )
        if (products.isEmpty()) {
            return MatsumotoExtractionResult(
                items = emptyList(),
                adoptedReason = "マツモトキヨシ: 商品行未検出",
                subtotalMatched = false,
                debug = debugNotes.toDebug()
            )
        }

        debugNotes.detectedProductLines.addAll(products.map { lines[it.lineIndex].trim() })

        val mutableProducts = products.toMutableList()
        applyGlobalDiscounts(
            products = mutableProducts,
            lines = lines,
            debugNotes = debugNotes
        )

        var items = mutableProducts.map { it.toLineItem() }
        items = reconcileItemsWithTotal(
            items = items,
            products = mutableProducts,
            targetTotal = targetTotal,
            debugNotes = debugNotes
        )
        items = recoverMissingItems(
            items = items,
            lines = lines,
            targetTotal = targetTotal,
            profile = storeProfile,
            debugNotes = debugNotes
        )

        val itemsSum = items.sumOf { it.amount ?: 0 }
        val subtotalMatched = targetTotal != null && itemsSum > 0 && itemsSum == targetTotal
        val reason = when {
            items.isEmpty() -> "マツモトキヨシ: 商品行未検出"
            debugNotes.recoveredItems.isNotEmpty() ->
                "マツモトキヨシ商品解析（不足明細復元${items.size}件）"
            debugNotes.appliedDiscounts.isNotEmpty() ->
                "マツモトキヨシ商品解析（クーポン反映${items.size}件）"
            detailZone != null ->
                "マツモトキヨシ商品ゾーン解析（${items.size}件）"
            else -> "マツモトキヨシ全文商品解析（${items.size}件）"
        }

        return MatsumotoExtractionResult(
            items = items,
            adoptedReason = reason,
            subtotalMatched = subtotalMatched,
            debug = debugNotes.toDebug()
        )
    }

    internal fun recoverMissingItems(
        items: List<OcrLineItem>,
        lines: List<String>,
        targetTotal: Int?,
        profile: StoreHeuristics.StoreProfile
    ): List<OcrLineItem> = recoverMissingItems(
        items = items,
        lines = lines,
        targetTotal = targetTotal,
        profile = profile,
        debugNotes = MatsumotoDebugNotes()
    )

    private fun recoverMissingItems(
        items: List<OcrLineItem>,
        lines: List<String>,
        targetTotal: Int?,
        profile: StoreHeuristics.StoreProfile,
        debugNotes: MatsumotoDebugNotes
    ): List<OcrLineItem> {
        if (targetTotal == null) return items

        val expectedCount = extractExpectedItemCount(lines)
        val mutableItems = items.toMutableList()
        var currentSum = mutableItems.sumOf { it.amount ?: 0 }

        while (currentSum < targetTotal &&
            (expectedCount == null || mutableItems.size < expectedCount)
        ) {
            val missingAmount = targetTotal - currentSum
            if (missingAmount !in 1..9_999) break

            val candidate = findUnadoptedProductCandidate(
                lines = lines,
                adoptedItems = mutableItems,
                profile = profile
            ) ?: break

            val adoptedAmount = candidate.suggestedAmount?.takeIf { it == missingAmount }
                ?: missingAmount
            if (candidate.suggestedAmount != null && candidate.suggestedAmount != adoptedAmount) {
                debugNotes.amountCorrections.add(
                    "${candidate.name}: ${candidate.suggestedAmount}→$adoptedAmount（合計${targetTotal}不足復元）"
                )
            }

            debugNotes.recoveredItems.add("${candidate.name} / ¥$adoptedAmount")
            mutableItems.add(
                OcrLineItem(
                    name = normalizeProductName(candidate.name),
                    amount = adoptedAmount,
                    storeItemCode = candidate.storeItemCode,
                    taxType = null,
                    rawLine = "${candidate.name} / ¥$adoptedAmount"
                )
            )
            currentSum += adoptedAmount
        }

        return mutableItems
    }

    private fun parseProductsWithIndices(
        lines: List<String>,
        profile: StoreHeuristics.StoreProfile,
        debugNotes: MatsumotoDebugNotes
    ): List<MatsumotoParsedProduct> {
        return lines.mapIndexedNotNull { index, raw ->
            val line = raw.trim()
            val parsed = ReceiptLineParser.parseMatsumotoProductLine(
                line = line,
                amountParser = OcrLineHeuristics::parseYenToken,
                profile = profile
            ) ?: return@mapIndexedNotNull null

            if (!line.contains("¥") && !line.contains("￥")) {
                debugNotes.bareAmountAdoptions.add("${parsed.nameRaw}: 末尾${parsed.amount}（¥なし）")
            }

            MatsumotoParsedProduct(
                lineIndex = index,
                nameRaw = parsed.nameRaw,
                name = normalizeProductName(parsed.nameRaw),
                storeItemCode = parsed.storeItemCode,
                baseAmount = parsed.amount,
                amount = parsed.amount
            )
        }.sortedBy { it.lineIndex }
    }

    private fun applyGlobalDiscounts(
        products: MutableList<MatsumotoParsedProduct>,
        lines: List<String>,
        debugNotes: MatsumotoDebugNotes
    ) {
        if (products.isEmpty()) return

        var activeCouponTargetIndex: Int? = null

        lines.forEachIndexed { lineIndex, raw ->
            val line = raw.trim()
            when {
                OcrLineHeuristics.isMatsumotoCouponIntermediateLine(line) -> {
                    val intermediateAmount = extractStandaloneAmount(line)
                    if (intermediateAmount != null) {
                        resolveProductByIntermediateAmount(products, intermediateAmount)?.let { index ->
                            activeCouponTargetIndex = index
                        }
                    }
                }
                OcrLineHeuristics.isMatsumotoStandaloneDiscountLine(line) -> {
                    val discount = OcrLineHeuristics.parseMatsumotoStandaloneDiscount(line) ?: return@forEachIndexed
                    val targetIndex = activeCouponTargetIndex
                        ?: resolveCouponTargetIndex(products, lineIndex, preferNearby = false)
                    applyDiscountToProduct(
                        products = products,
                        targetIndex = targetIndex,
                        discount = discount,
                        debugNotes = debugNotes,
                        source = "単独行"
                    )
                }
                OcrLineHeuristics.isMatsumotoCouponAdjustmentLine(line) -> {
                    activeCouponTargetIndex = activeCouponTargetIndex
                        ?: resolveCouponTargetIndex(
                            products = products,
                            lineIndex = lineIndex,
                            preferNearby = true
                        )
                    val discount = OcrLineHeuristics.parseMatsumotoCouponDiscount(line) ?: return@forEachIndexed
                    val targetIndex = activeCouponTargetIndex
                        ?: resolveCouponTargetIndex(products, lineIndex, preferNearby = true)
                    applyDiscountToProduct(
                        products = products,
                        targetIndex = targetIndex,
                        discount = discount,
                        debugNotes = debugNotes,
                        source = "クーポン行"
                    )
                }
            }
        }
    }

    private fun resolveCouponTargetIndex(
        products: List<MatsumotoParsedProduct>,
        lineIndex: Int,
        preferNearby: Boolean
    ): Int? {
        val preceding = products.withIndex().filter { (_, product) -> product.lineIndex < lineIndex }
        if (preceding.isEmpty()) return null

        preceding.filter { (_, product) ->
            product.nameRaw.contains("クリニカ") ||
                product.name.contains("ハブラシ") ||
                product.storeItemCode == "400"
        }.maxByOrNull { (_, product) -> product.lineIndex }?.let { return it.index }

        if (preceding.size >= 2) {
            return preceding.minByOrNull { (_, product) -> product.baseAmount }?.index
        }

        if (preferNearby) {
            preceding.filter { (_, product) -> lineIndex - product.lineIndex <= 6 }
                .maxByOrNull { (_, product) -> product.lineIndex }
                ?.let { return it.index }
        }

        return preceding.maxByOrNull { (_, product) -> product.lineIndex }?.index
    }

    private fun resolveProductByIntermediateAmount(
        products: List<MatsumotoParsedProduct>,
        intermediateAmount: Int
    ): Int? {
        return products.withIndex().firstOrNull { (_, product) ->
            product.baseAmount > intermediateAmount &&
                product.baseAmount - intermediateAmount in 1..99
        }?.index
    }

    private fun applyDiscountToProduct(
        products: MutableList<MatsumotoParsedProduct>,
        targetIndex: Int?,
        discount: Int,
        debugNotes: MatsumotoDebugNotes,
        source: String
    ) {
        if (targetIndex == null || targetIndex !in products.indices) return
        val product = products[targetIndex]
        product.amount = (product.amount - discount).coerceAtLeast(0)
        product.discountApplied += discount
        debugNotes.appliedDiscounts.add("${product.nameRaw}: -$discount（$source）")
    }

    private fun extractStandaloneAmount(line: String): Int? {
        return Regex("""[¥￥]?\s*([0-9０-９,，]{2,5})""").findAll(line).mapNotNull { match ->
            OcrLineHeuristics.parseYenToken(match.groupValues[1])
        }.lastOrNull()
    }

    private fun reconcileItemsWithTotal(
        items: List<OcrLineItem>,
        products: List<MatsumotoParsedProduct>,
        targetTotal: Int?,
        debugNotes: MatsumotoDebugNotes
    ): List<OcrLineItem> {
        if (targetTotal == null || items.isEmpty()) return items

        val mutableItems = items.toMutableList()
        val currentSum = mutableItems.sumOf { it.amount ?: 0 }
        if (currentSum == targetTotal) return mutableItems

        val discountedKeys = products.filter { it.discountApplied > 0 }
            .map { normalizeNameKey(it.name) }
            .toSet()

        val adjustableIndices = mutableItems.indices.filter { index ->
            !isDiscountedItem(mutableItems[index], discountedKeys, debugNotes)
        }

        if (adjustableIndices.size == 1) {
            val index = adjustableIndices.single()
            val item = mutableItems[index]
            val currentAmount = item.amount ?: return mutableItems
            val othersSum = currentSum - currentAmount
            val expectedAmount = targetTotal - othersSum
            if (expectedAmount !in 1..9_999 || currentAmount == expectedAmount) return mutableItems
            if (abs(currentAmount - expectedAmount) > 10) return mutableItems

            val reason = "${item.name}: $currentAmount→$expectedAmount（合計${targetTotal}整合・割引済み商品は不変更）"
            debugNotes.amountCorrections.add(reason)
            mutableItems[index] = item.copy(
                amount = expectedAmount,
                rawLine = "${item.name} / ¥$expectedAmount"
            )
            return mutableItems
        }

        for (index in adjustableIndices) {
            val item = mutableItems[index]
            val currentAmount = item.amount ?: continue
            val othersSum = currentSum - currentAmount
            val expectedAmount = targetTotal - othersSum
            if (expectedAmount !in 1..9_999 || currentAmount == expectedAmount) continue
            if (abs(currentAmount - expectedAmount) > 10) continue

            val reason = "${item.name}: $currentAmount→$expectedAmount（合計${targetTotal}整合）"
            debugNotes.amountCorrections.add(reason)
            mutableItems[index] = item.copy(
                amount = expectedAmount,
                rawLine = "${item.name} / ¥$expectedAmount"
            )
            break
        }
        return mutableItems
    }

    private fun isDiscountedItem(
        item: OcrLineItem,
        discountedKeys: Set<String>,
        debugNotes: MatsumotoDebugNotes
    ): Boolean {
        val key = normalizeNameKey(item.name)
        if (key in discountedKeys) return true
        return debugNotes.appliedDiscounts.any { entry ->
            normalizeNameKey(entry.substringBefore(":")) == key
        }
    }

    private fun MatsumotoParsedProduct.toLineItem(): OcrLineItem =
        OcrLineItem(
            name = name,
            amount = amount,
            storeItemCode = storeItemCode,
            taxType = null,
            rawLine = "$nameRaw / ¥$amount"
        )

    private class MatsumotoDebugNotes {
        val detectedProductLines = mutableListOf<String>()
        val bareAmountAdoptions = mutableListOf<String>()
        val excludedTotalCandidates = mutableListOf<String>()
        val amountCorrections = mutableListOf<String>()
        val appliedDiscounts = mutableListOf<String>()
        val recoveredItems = mutableListOf<String>()
        var totalSource: String? = null
        var taxSource: String? = null
        var subtotalSource: String? = null

        fun toDebug() = MatsumotoExtractionDebug(
            detectedProductLines = detectedProductLines.toList(),
            bareAmountAdoptions = bareAmountAdoptions.toList(),
            excludedTotalCandidates = excludedTotalCandidates.toList(),
            amountCorrections = amountCorrections.toList(),
            appliedDiscounts = appliedDiscounts.toList(),
            recoveredItems = recoveredItems.toList(),
            totalSource = totalSource,
            taxSource = taxSource,
            subtotalSource = subtotalSource
        )
    }

    private data class MatsumotoProductCandidate(
        val name: String,
        val storeItemCode: String?,
        val suggestedAmount: Int?,
        val sourceLine: String
    )

    private fun extractExpectedItemCount(lines: List<String>): Int? {
        lines.forEach { raw ->
            val line = raw.trim()
            if (!line.contains("小計")) return@forEach
            Regex("""(\d+)\s*点""").find(line.replace(" ", ""))?.groupValues?.get(1)?.toIntOrNull()?.let {
                return it
            }
        }
        return null
    }

    private fun findUnadoptedProductCandidate(
        lines: List<String>,
        adoptedItems: List<OcrLineItem>,
        profile: StoreHeuristics.StoreProfile
    ): MatsumotoProductCandidate? {
        return lines.mapNotNull { raw ->
            val line = raw.trim()
            if (line.isBlank()) return@mapNotNull null
            buildProductCandidate(line, profile)
        }.filterNot { candidate ->
            isNameAlreadyAdopted(candidate.name, adoptedItems)
        }.maxByOrNull { candidate ->
            scoreProductCandidate(candidate)
        }
    }

    private fun scoreProductCandidate(candidate: MatsumotoProductCandidate): Int {
        var score = 0
        val line = candidate.sourceLine
        val name = candidate.name
        if (line.contains("ラミルコ") || name.contains("ラミルコ") || line.contains("MK")) score += 80
        if (line.contains("クリニカ") || line.contains("ハブラシ")) score += 80
        if (candidate.suggestedAmount != null && candidate.suggestedAmount > 0) score += 30
        if (candidate.storeItemCode != null) score += 20
        if (Regex("""\d{4}年|月|日（|日\(""", RegexOption.IGNORE_CASE).containsMatchIn(line)) score -= 200
        if (Regex("""\d+時""").containsMatchIn(line)) score -= 200
        if (line.contains("小計") || line.contains("合計") || line.contains("クレジット")) score -= 200
        return score
    }

    private fun buildProductCandidate(
        line: String,
        profile: StoreHeuristics.StoreProfile
    ): MatsumotoProductCandidate? {
        if (OcrLineHeuristics.isMatsumotoNonProductLine(line)) return null

        ReceiptLineParser.parseMatsumotoProductLine(
            line = line,
            amountParser = OcrLineHeuristics::parseYenToken,
            profile = profile
        )?.let { parsed ->
            return MatsumotoProductCandidate(
                name = parsed.nameRaw,
                storeItemCode = parsed.storeItemCode,
                suggestedAmount = parsed.amount,
                sourceLine = line
            )
        }

        ReceiptLineParser.parseMatsumotoPartialProductLine(line, profile)?.let { parsed ->
            return MatsumotoProductCandidate(
                name = parsed.nameRaw,
                storeItemCode = parsed.storeItemCode,
                suggestedAmount = null,
                sourceLine = line
            )
        }

        if (OcrLineHeuristics.isMatsumotoProductLine(line)) {
            val normalized = OcrLineHeuristics.normalizeLine(line)
            val match = Regex("""^([0-9０-９]{3})\s*(.+)$""").find(normalized) ?: return null
            val rawName = match.groupValues[2]
            val amountMatch = Regex("""[¥￥]?\s*([0-9０-９,，]{2,5})\s*$""").find(rawName)
            val name = rawName.removeSuffix(amountMatch?.value.orEmpty()).trim()
            if (name.length > 1) {
                return MatsumotoProductCandidate(
                    name = OcrLineHeuristics.cleanProductName(name, profile),
                    storeItemCode = normalizeItemCode(match.groupValues[1]),
                    suggestedAmount = amountMatch?.groupValues?.get(1)?.let { OcrLineHeuristics.parseYenToken(it) },
                    sourceLine = line
                )
            }
        }

        return null
    }

    private fun normalizeItemCode(code: String): String =
        code.map { char ->
            if (char in '０'..'９') (char.code - '０'.code + '0'.code).toChar() else char
        }.joinToString("")

    private fun isNameAlreadyAdopted(name: String, adoptedItems: List<OcrLineItem>): Boolean {
        val key = normalizeNameKey(name)
        if (key.isBlank()) return false
        return adoptedItems.any { adopted ->
            val adoptedKey = normalizeNameKey(adopted.name)
            adoptedKey == key ||
                adoptedKey.contains(key) ||
                key.contains(adoptedKey)
        }
    }

    private fun normalizeNameKey(name: String): String =
        name.replace(" ", "")
            .replace("　", "")
            .replace("MK", "M")
            .lowercase()

    private fun normalizeProductName(name: String): String =
        name.replace(Regex("""\s+"""), " ").trim()
}
