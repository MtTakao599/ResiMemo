package com.mttakao.resimemo.domain.ocr

internal data class LawsonCoordinateExtractionResult(
    val items: List<OcrLineItem>,
    val reason: String
)

/**
 * ローソン向け: visionLines の bounding box で商品名（左列）と金額（右列・軽付き）を Y 座標でペアリングする。
 * OCR 全文の出現順には依存しない。
 */
internal object LawsonCoordinateLineItemExtractor {

    private data class RankedProduct(
        val name: String,
        val centerY: Float,
        val top: Float,
        val rawText: String
    )

    private data class RankedAmount(
        val amount: Int,
        val centerY: Float,
        val hasLightTaxMark: Boolean,
        val rawText: String
    )

    fun extract(
        visionLines: List<OcrVisionLine>,
        textLines: List<String>,
        forbiddenAmounts: Set<Int>,
        expectedItemCount: Int?,
        total: Int?
    ): LawsonCoordinateExtractionResult? {
        if (visionLines.isEmpty()) return null

        val imageWidth = visionLines.maxOf { it.boundingBox.right }.coerceAtLeast(1f)
        val imageHeight = visionLines.maxOf { it.boundingBox.bottom }.coerceAtLeast(1f)
        val yRange = findDetailYRange(visionLines, textLines, imageHeight) ?: return null

        val avgHeight = visionLines.map { it.boundingBox.height }.average().toFloat().coerceIn(12f, 120f)
        val yTolerance = avgHeight * 0.9f

        val products = visionLines
            .mapNotNull { line -> toProduct(line, imageWidth, yRange) }
            .sortedBy { it.centerY }

        val amounts = visionLines
            .mapNotNull { line -> toAmount(line, imageWidth, yRange, forbiddenAmounts, textLines) }
            .sortedBy { it.centerY }

        if (products.isEmpty() || amounts.isEmpty()) return null

        val usedAmounts = mutableSetOf<Int>()
        val items = products.mapNotNull { product ->
            val matched = amounts
                .filter { it.amount !in usedAmounts }
                .minByOrNull { kotlin.math.abs(it.centerY - product.centerY) }
                ?.takeIf { kotlin.math.abs(it.centerY - product.centerY) <= yTolerance }
                ?: amounts
                    .filter { it.amount !in usedAmounts }
                    .minByOrNull { kotlin.math.abs(it.centerY - product.centerY) }

            val amount = matched?.amount ?: return@mapNotNull null
            usedAmounts.add(amount)

            OcrLineItem(
                name = OcrLineHeuristics.correctLawsonProductName(product.name),
                amount = amount,
                rawLine = "${product.rawText} / ¥$amount（座標Y）",
                taxType = ReceiptItemTaxType.REDUCED
            )
        }

        if (items.isEmpty()) return null

        val target = expectedItemCount ?: items.size
        val trimmed = if (items.size > target) items.take(target) else items
        val sum = trimmed.sumOf { it.amount ?: 0 }
        val reason = when {
            total != null && sum == total -> "ローソン座標Yペアリング（${trimmed.size}件・合計一致）"
            else -> "ローソン座標Yペアリング（${trimmed.size}件）"
        }
        return LawsonCoordinateExtractionResult(items = trimmed, reason = reason)
    }

    private fun findDetailYRange(
        visionLines: List<OcrVisionLine>,
        textLines: List<String>,
        imageHeight: Float
    ): Pair<Float, Float>? {
        val detailZone = ReceiptZoneDetector.detectLawsonDetailZone(textLines) ?: return null
        val zoneTexts = detailZone.sliceLines(textLines).map { it.trim() }.filter { it.isNotBlank() }.toSet()

        val zoneTops = visionLines
            .filter { line -> zoneTexts.any { token -> line.text.contains(token) || token.contains(line.text.trim()) } }
            .map { it.boundingBox.top }
        val zoneBottoms = visionLines
            .filter { line -> zoneTexts.any { token -> line.text.contains(token) || token.contains(line.text.trim()) } }
            .map { it.boundingBox.bottom }

        val top = zoneTops.minOrNull()
            ?: visionLines.firstOrNull { it.text.replace(" ", "").contains("お客様控え") }?.boundingBox?.bottom
            ?: imageHeight * 0.15f
        val bottom = visionLines
            .filter { ReceiptZoneDetector.isLawsonSummaryStartLine(it.text.trim()) }
            .minOfOrNull { it.boundingBox.top }
            ?: zoneBottoms.maxOrNull()?.plus(80f)
            ?: imageHeight * 0.85f

        if (bottom <= top) return null
        return top to bottom
    }

    private fun toProduct(
        line: OcrVisionLine,
        imageWidth: Float,
        yRange: Pair<Float, Float>
    ): RankedProduct? {
        val text = line.text.trim()
        if (text.isBlank()) return null
        if (line.boundingBox.centerY !in yRange.first..yRange.second) return null
        if (line.boundingBox.centerX >= imageWidth * 0.58f) return null
        if (OcrLineHeuristics.isLawsonNonProductLine(text)) return null
        if (OcrLineHeuristics.isLawsonStaffLine(text)) return null
        if (OcrLineHeuristics.isLawsonRegisterLine(text)) return null
        if (OcrLineHeuristics.isLawsonPollutedProductNameLine(text)) return null
        if (OcrLineHeuristics.parseLawsonVisionAmount(text) != null) return null

        val split = OcrLineHeuristics.splitLawsonItemLine(text, StoreHeuristics.lawson)
        val name = when {
            split?.name != null -> split.name
            OcrLineHeuristics.isLawsonProductNameOnlyLine(text, StoreHeuristics.lawson) ->
                OcrLineHeuristics.cleanProductName(text, StoreHeuristics.lawson)
            else -> return null
        }
        if (name.isBlank()) return null

        return RankedProduct(
            name = name,
            centerY = line.boundingBox.centerY,
            top = line.boundingBox.top,
            rawText = text
        )
    }

    private fun toAmount(
        line: OcrVisionLine,
        imageWidth: Float,
        yRange: Pair<Float, Float>,
        forbiddenAmounts: Set<Int>,
        textLines: List<String>
    ): RankedAmount? {
        val text = line.text.trim()
        if (text.isBlank()) return null
        if (line.boundingBox.centerY !in yRange.first..yRange.second) return null

        val isRightColumn = line.boundingBox.centerX >= imageWidth * 0.42f
        val hasLightMark = text.replace(" ", "").contains("軽")
        if (!isRightColumn && !hasLightMark) return null

        val amount = OcrLineHeuristics.parseLawsonVisionAmount(text) ?: return null
        if (!text.replace(" ", "").contains("軽") && !text.replace(" ", "").contains("けい")) return null
        if (!OcrLineHeuristics.isPlausibleLawsonProductAmount(amount, forbiddenAmounts, textLines)) return null

        return RankedAmount(
            amount = amount,
            centerY = line.boundingBox.centerY,
            hasLightTaxMark = hasLightMark,
            rawText = text
        )
    }
}
