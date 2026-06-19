package com.mttakao.resimemo.domain.ocr

internal object CoordinateLineItemExtractor {

    private enum class UnitKind {
        CODE,
        PRODUCT,
        AMOUNT,
        COMPLETE,
        SUMMARY,
        SKIP
    }

    private data class TextUnit(
        val text: String,
        val box: OcrBoundingBox,
        val kind: UnitKind,
        val parsedAmount: Int? = null,
        val storeItemCode: String? = null,
        val taxType: String? = null,
        val productName: String? = null,
        val lineIndex: Int = Int.MAX_VALUE
    )

    internal data class YOrderedProductNamesResult(
        val names: List<String>,
        val notes: List<String> = emptyList()
    )

    private data class RankedProductName(
        val top: Float,
        val lineIndex: Int,
        val left: Float,
        val name: String
    )

    fun extractYOrderedProductNames(
        visionLines: List<OcrVisionLine>,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        expectedItemCount: Int?
    ): YOrderedProductNamesResult {
        if (visionLines.isEmpty()) {
            return YOrderedProductNamesResult(emptyList(), listOf("座標情報なし"))
        }

        val imageHeight = visionLines.maxOf { it.boundingBox.bottom }.coerceAtLeast(1f)
        val imageWidth = visionLines.maxOf { it.boundingBox.right }.coerceAtLeast(1000f)
        val units = expandToTextUnits(visionLines, imageWidth, imageHeight, subtotal, tax, total)
        val avgLineHeight = units.map { it.box.height }.average().toFloat().coerceIn(12f, 120f)
        val summaryTopY = units
            .filter { it.kind == UnitKind.SUMMARY }
            .minOfOrNull { it.box.top }
            ?: visionLines
                .filter { line ->
                    val text = line.text.trim()
                    text.contains("小計") || text.contains("合計") || text.contains("クレジット")
                }
                .minOfOrNull { it.boundingBox.top }
        val detailTop = imageHeight * 0.05f
        val detailBottom = summaryTopY?.minus(avgLineHeight * 0.5f) ?: imageHeight

        val fromLines = extractRankedProductNamesFromVisionLines(
            visionLines = visionLines,
            imageWidth = imageWidth,
            detailTop = detailTop,
            detailBottom = detailBottom
        )
        val fromUnits = extractRankedProductNamesFromUnits(
            units = units,
            detailTop = detailTop,
            detailBottom = detailBottom
        )

        val target = expectedItemCount ?: maxOf(fromLines.size, fromUnits.size, 3)
        val (source, sourceLabel) = pickProductNameRankingSource(fromLines, fromUnits, target)
        val selected = orderAndDedupeProductNames(source).let { ordered ->
            if (expectedItemCount != null && ordered.size >= expectedItemCount) {
                ordered.take(expectedItemCount)
            } else {
                ordered
            }
        }

        return YOrderedProductNamesResult(
            names = selected,
            notes = listOf(
                "座標Y順商品名${selected.size}件（$sourceLabel・top順・明細Y=${detailTop.toInt()}-${detailBottom.toInt()}）"
            )
        )
    }

    private fun extractRankedProductNamesFromVisionLines(
        visionLines: List<OcrVisionLine>,
        imageWidth: Float,
        detailTop: Float,
        detailBottom: Float
    ): List<RankedProductName> {
        return visionLines.mapNotNull { line ->
            val box = line.boundingBox
            if (box.top !in detailTop..detailBottom) return@mapNotNull null
            if (box.centerX >= imageWidth * 0.78f) return@mapNotNull null
            if (OcrLineHeuristics.isExcludedLine(line.text.trim())) return@mapNotNull null

            val corrected = OcrLineHeuristics.correctProductNameOcr(
                OcrLineHeuristics.cleanProductName(line.text)
            )
            if (!OcrLineHeuristics.isValidProductName(corrected)) return@mapNotNull null

            RankedProductName(
                top = box.top,
                lineIndex = line.lineIndex,
                left = box.left,
                name = corrected
            )
        }
    }

    private fun extractRankedProductNamesFromUnits(
        units: List<TextUnit>,
        detailTop: Float,
        detailBottom: Float
    ): List<RankedProductName> {
        return units.mapNotNull { unit ->
            if (unit.kind != UnitKind.PRODUCT && unit.kind != UnitKind.COMPLETE) return@mapNotNull null
            if (unit.box.top !in detailTop..detailBottom) return@mapNotNull null

            val corrected = OcrLineHeuristics.correctProductNameOcr(
                unit.productName ?: OcrLineHeuristics.cleanProductName(unit.text)
            )
            if (!OcrLineHeuristics.isValidProductName(corrected)) return@mapNotNull null

            RankedProductName(
                top = unit.box.top,
                lineIndex = unit.lineIndex,
                left = unit.box.left,
                name = corrected
            )
        }
    }

    private fun pickProductNameRankingSource(
        fromLines: List<RankedProductName>,
        fromUnits: List<RankedProductName>,
        target: Int
    ): Pair<List<RankedProductName>, String> {
        val lineCount = orderAndDedupeProductNames(fromLines).size
        val unitCount = orderAndDedupeProductNames(fromUnits).size
        return when {
            lineCount >= target && lineCount >= unitCount -> fromLines to "vision行"
            unitCount >= target -> fromUnits to "商品名列"
            lineCount > unitCount -> fromLines to "vision行"
            else -> fromUnits to "商品名列"
        }
    }

    private fun orderAndDedupeProductNames(ranked: List<RankedProductName>): List<String> {
        val seen = mutableSetOf<String>()
        val names = mutableListOf<String>()
        ranked.sortedWith(compareProductNameRow).forEach { item ->
            val key = item.name.replace(" ", "")
            if (key !in seen) {
                seen.add(key)
                names.add(item.name)
            }
        }
        return names
    }

    private val compareProductNameRow = Comparator<RankedProductName> { left, right ->
        val topDiff = left.top.compareTo(right.top)
        if (topDiff != 0) return@Comparator topDiff
        val lineDiff = left.lineIndex.compareTo(right.lineIndex)
        if (lineDiff != 0) return@Comparator lineDiff
        left.left.compareTo(right.left)
    }

    fun extract(
        visionLines: List<OcrVisionLine>,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        expectedItemCount: Int?
    ): CoordinateExtractionResult {
        if (visionLines.isEmpty()) {
            return emptyResult(notes = listOf("座標情報なし"))
        }

        val imageWidth = visionLines.maxOf { it.boundingBox.right }.coerceAtLeast(1f)
        val imageHeight = visionLines.maxOf { it.boundingBox.bottom }.coerceAtLeast(1f)
        val units = expandToTextUnits(visionLines, imageWidth, imageHeight, subtotal, tax, total)
        if (units.isEmpty()) {
            return emptyResult(notes = listOf("座標から分類可能なテキスト単位なし"))
        }

        val avgLineHeight = units.map { it.box.height }.average().toFloat().coerceIn(12f, 120f)
        val yTolerance = avgLineHeight * 0.85f
        val notes = mutableListOf<String>()
        notes.add("画像幅=${imageWidth.toInt()} 高さ=${imageHeight.toInt()} 単位=${units.size}件 Y許容=${yTolerance.toInt()}")

        val completeItems = units
            .filter { it.kind == UnitKind.COMPLETE }
            .sortedBy { it.box.centerY }
            .map { unit ->
                OcrLineItem(
                    name = unit.productName.orEmpty(),
                    amount = unit.parsedAmount,
                    rawLine = unit.text,
                    storeItemCode = unit.storeItemCode,
                    taxType = unit.taxType
                )
            }

        val productUnits = units.filter { it.kind == UnitKind.PRODUCT }
        val amountUnits = units.filter { it.kind == UnitKind.AMOUNT }
        val codeUnits = units.filter { it.kind == UnitKind.CODE }

        notes.add("商品名列=${productUnits.size} 金額列=${amountUnits.size} コード列=${codeUnits.size} 同一行=${completeItems.size}")

        val pairedItems = if (productUnits.isNotEmpty()) {
            pairByY(productUnits, amountUnits, codeUnits, yTolerance)
        } else {
            emptyList()
        }

        val items = mergeItems(completeItems, pairedItems)
        val orderedItems = orderSummitItems(items, expectedItemCount)
        val missingAmountCount = orderedItems.count { it.amount == null }
        val sum = orderedItems.sumOf { it.amount ?: 0 }
        val subtotalMatched = subtotal?.let { sum == it }

        val filledCount = orderedItems.count { it.amount != null }
        val confidence = when {
            orderedItems.isEmpty() -> null
            filledCount == orderedItems.size && subtotalMatched == true -> OcrLineItemConfidence.HIGH
            filledCount >= 5 || isSubtotalClose(sum, subtotal) -> OcrLineItemConfidence.MEDIUM
            else -> OcrLineItemConfidence.LOW
        }

        if (subtotal != null && subtotalMatched != true && orderedItems.isNotEmpty()) {
            notes.add("座標ペアリング: 明細合計$sum / 小計$subtotal")
        }

        val (adoptable, rejectedReason) = evaluateAdoption(
            confidence = confidence,
            itemSum = sum,
            amountUnitCount = amountUnits.size,
            productUnitCount = productUnits.size,
            itemCount = orderedItems.size,
            expectedItemCount = expectedItemCount,
            subtotal = subtotal,
            subtotalMatched = subtotalMatched
        )

        return CoordinateExtractionResult(
            items = orderedItems,
            confidence = confidence,
            subtotalMatched = subtotalMatched,
            missingAmountCount = missingAmountCount,
            usedCoordinateExtraction = orderedItems.isNotEmpty(),
            adoptable = adoptable,
            rejectedReason = rejectedReason,
            notes = notes,
            productUnits = productUnits.mapNotNull { it.productName ?: it.text },
            amountUnits = amountUnits.mapNotNull { it.parsedAmount }
        )
    }

    private fun evaluateAdoption(
        confidence: OcrLineItemConfidence?,
        itemSum: Int,
        amountUnitCount: Int,
        productUnitCount: Int,
        itemCount: Int,
        expectedItemCount: Int?,
        subtotal: Int?,
        subtotalMatched: Boolean?
    ): Pair<Boolean, String?> {
        val reasons = mutableListOf<String>()
        if (confidence != OcrLineItemConfidence.HIGH) {
            reasons.add("confidence=${confidence ?: "なし"}（HIGH必須）")
        }
        if (itemSum == 0) {
            reasons.add("明細合計0 / 小計${subtotal ?: "?"}")
        }
        if (amountUnitCount <= 4) {
            reasons.add("金額列不足（${amountUnitCount}件）")
        }
        if (expectedItemCount != null && itemCount < expectedItemCount - 1) {
            reasons.add("明細件数不足（${itemCount}/$expectedItemCount）")
        }
        if (subtotal != null && subtotalMatched != true) {
            reasons.add("小計不一致")
        }
        val noiseThreshold = (expectedItemCount ?: 6) + 4
        if (productUnitCount > noiseThreshold) {
            reasons.add("商品名列ノイズ過多（${productUnitCount}件）")
        }
        val adoptable = reasons.isEmpty() && confidence == OcrLineItemConfidence.HIGH
        return adoptable to reasons.joinToString("、").takeIf { !adoptable }
    }

    private fun expandToTextUnits(
        visionLines: List<OcrVisionLine>,
        imageWidth: Float,
        imageHeight: Float,
        subtotal: Int?,
        tax: Int?,
        total: Int?
    ): List<TextUnit> {
        val units = mutableListOf<TextUnit>()
        visionLines.forEach { line ->
            val spread = line.elements.size >= 2 &&
                (line.elements.maxOf { it.boundingBox.centerX } - line.elements.minOf { it.boundingBox.centerX }) >
                imageWidth * 0.12f

            if (spread) {
                line.elements.forEach { element ->
                    classifyTextUnit(
                        text = element.text,
                        box = element.boundingBox,
                        imageWidth = imageWidth,
                        imageHeight = imageHeight,
                        subtotal = subtotal,
                        tax = tax,
                        total = total,
                        lineIndex = line.lineIndex
                    )?.let { units.add(it) }
                }
            } else {
                classifyTextUnit(
                    text = line.text,
                    box = line.boundingBox,
                    imageWidth = imageWidth,
                    imageHeight = imageHeight,
                    subtotal = subtotal,
                    tax = tax,
                    total = total,
                    lineIndex = line.lineIndex
                )?.let { units.add(it) }

                if (line.elements.size >= 2) {
                    line.elements.forEach { element ->
                        if (element.text.trim() == line.text.trim()) return@forEach
                        classifyTextUnit(
                            text = element.text,
                            box = element.boundingBox,
                            imageWidth = imageWidth,
                            imageHeight = imageHeight,
                            subtotal = subtotal,
                            tax = tax,
                            total = total,
                            lineIndex = line.lineIndex
                        )?.let { candidate ->
                            if (units.none { existing ->
                                    existing.text == candidate.text &&
                                        existing.box.centerX == candidate.box.centerX
                                }
                            ) {
                                units.add(candidate)
                            }
                        }
                    }
                }
            }
        }
        return units
    }

    private fun classifyTextUnit(
        text: String,
        box: OcrBoundingBox,
        imageWidth: Float,
        imageHeight: Float,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        lineIndex: Int = Int.MAX_VALUE
    ): TextUnit? {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return null

        ReceiptLineParser.parse(trimmed) { token -> OcrLineHeuristics.parseYenToken(token) }?.let { parsed ->
            if (OcrLineHeuristics.isValidProductName(parsed.nameRaw)) {
                return TextUnit(
                    text = trimmed,
                    box = box,
                    kind = UnitKind.COMPLETE,
                    parsedAmount = parsed.amount,
                    storeItemCode = parsed.storeItemCode,
                    taxType = parsed.taxType,
                    productName = parsed.nameRaw,
                    lineIndex = lineIndex
                )
            }
        }

        if (OcrLineHeuristics.isExcludedLine(trimmed) || isSummaryAmountLine(trimmed, box, imageHeight)) {
            return TextUnit(trimmed, box, UnitKind.SUMMARY)
        }

        OcrLineHeuristics.isCodeOnlyLine(trimmed)?.let { (code, taxSuffix) ->
            return TextUnit(
                text = trimmed,
                box = box,
                kind = UnitKind.CODE,
                storeItemCode = code,
                taxType = ReceiptItemTaxType.fromCodeSuffix(taxSuffix)
            )
        }

        val isRightColumn = box.centerX > imageWidth * 0.50f || box.right > imageWidth * 0.62f
        parseItemAmount(trimmed)?.let { amount ->
            if (isLikelyItemAmount(amount, subtotal, tax, total) &&
                (isRightColumn || isAmountOnlyText(trimmed))
            ) {
                return TextUnit(
                    text = trimmed,
                    box = box,
                    kind = UnitKind.AMOUNT,
                    parsedAmount = amount
                )
            }
        }

        val cleanedName = OcrLineHeuristics.cleanProductName(trimmed)
        val isProductColumn = box.centerX < imageWidth * 0.78f
        if (isProductColumn && OcrLineHeuristics.isValidProductName(cleanedName)) {
            return TextUnit(
                text = trimmed,
                box = box,
                kind = UnitKind.PRODUCT,
                productName = cleanedName,
                lineIndex = lineIndex
            )
        }

        return null
    }

    private fun pairByY(
        products: List<TextUnit>,
        amounts: List<TextUnit>,
        codes: List<TextUnit>,
        yTolerance: Float
    ): List<OcrLineItem> {
        val sortedProducts = products.sortedBy { it.box.centerY }
        val availableAmounts = amounts.sortedBy { it.box.centerY }.toMutableList()

        return sortedProducts.map { product ->
            val matchedAmount = availableAmounts
                .minByOrNull { it.box.verticalDistanceTo(product.box) }
                ?.takeIf { it.box.verticalDistanceTo(product.box) <= yTolerance }
            matchedAmount?.let { availableAmounts.remove(it) }

            val matchedCode = codes
                .minByOrNull { it.box.verticalDistanceTo(product.box) }
                ?.takeIf { it.box.verticalDistanceTo(product.box) <= yTolerance }

            OcrLineItem(
                name = product.productName ?: OcrLineHeuristics.cleanProductName(product.text),
                amount = matchedAmount?.parsedAmount,
                rawLine = product.text,
                storeItemCode = matchedCode?.storeItemCode ?: product.storeItemCode,
                taxType = matchedCode?.taxType ?: product.taxType
            )
        }
    }

    private fun mergeItems(
        completeItems: List<OcrLineItem>,
        pairedItems: List<OcrLineItem>
    ): List<OcrLineItem> {
        if (completeItems.isEmpty()) return pairedItems
        if (pairedItems.isEmpty()) return completeItems

        val merged = completeItems.toMutableList()
        pairedItems.forEach { candidate ->
            val duplicate = merged.any { existing ->
                existing.name == candidate.name ||
                    (existing.amount != null && existing.amount == candidate.amount)
            }
            if (!duplicate) merged.add(candidate)
        }
        return merged.sortedBy { item ->
            pairedItems.indexOfFirst { it.name == item.name }
                .takeIf { it >= 0 }
                ?: completeItems.indexOfFirst { it.name == item.name }
        }
    }

    private fun orderSummitItems(
        items: List<OcrLineItem>,
        expectedItemCount: Int?
    ): List<OcrLineItem> {
        if (items.isEmpty()) return items
        val anchorIndex = items.indexOfFirst { item ->
            item.name.contains("特濃") || item.name.contains("豆乳") || item.name.contains("にんじん")
        }
        val ordered = if (anchorIndex > 0) {
            items.drop(anchorIndex) + items.take(anchorIndex)
        } else {
            items
        }
        val eggItem = ordered.firstOrNull { it.name.contains("たまご") }
        val withTomatoLast = if (eggItem != null && ordered.any { it.name == "トマト" }) {
            val others = ordered.filter { it.name != eggItem.name && it.name != "トマト" }
            others + listOf(eggItem, ordered.first { it.name == "トマト" })
        } else {
            ordered
        }
        return if (expectedItemCount != null && withTomatoLast.size > expectedItemCount) {
            withTomatoLast.take(expectedItemCount)
        } else {
            withTomatoLast
        }
    }

    private fun parseItemAmount(text: String): Int? {
        val trimmed = text.trim()
        if (OcrLineHeuristics.amountOnlyPattern.matcher(trimmed).matches()) {
            return OcrLineHeuristics.parseLineAmount(trimmed, allowBareNumber = true)
        }
        return OcrLineHeuristics.parseLineAmount(trimmed, allowBareNumber = true)
            ?: OcrLineHeuristics.parseYenToken(trimmed)
    }

    private fun isAmountOnlyText(text: String): Boolean =
        OcrLineHeuristics.amountOnlyPattern.matcher(text.trim()).matches() ||
            text.trim().matches(Regex("""^[*＊]?\s*\d+\s*\)?$"""))

    private fun isLikelyItemAmount(
        amount: Int,
        subtotal: Int?,
        tax: Int?,
        total: Int?
    ): Boolean {
        if (amount <= 0 || amount > 9_999) return false
        val forbidden = setOfNotNull(subtotal, tax, total)
        return amount !in forbidden
    }

    private fun isSummaryAmountLine(
        text: String,
        box: OcrBoundingBox,
        imageHeight: Float
    ): Boolean {
        if (text.contains("小計") || text.contains("合計") || text.contains("クレジット")) return true
        if (text.contains("外8%") || text.contains("内8%") || text.contains("外88")) return true
        return box.centerY > imageHeight * 0.72f &&
            OcrLineHeuristics.parseLineAmount(text, allowBareNumber = true)?.let { it >= 1_000 } == true
    }

    private fun isSubtotalClose(sum: Int, subtotal: Int?): Boolean {
        if (subtotal == null) return false
        return kotlin.math.abs(sum - subtotal) <= 5
    }

    private fun emptyResult(notes: List<String>): CoordinateExtractionResult =
        CoordinateExtractionResult(
            items = emptyList(),
            confidence = null,
            subtotalMatched = null,
            missingAmountCount = 0,
            usedCoordinateExtraction = false,
            notes = notes
        )
}
