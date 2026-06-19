package com.mttakao.resimemo.domain.ocr



internal data class LawsonExtractionResult(

    val items: List<OcrLineItem>,

    val adoptedReason: String,

    val subtotalMatched: Boolean,

    val itemCountMatched: Boolean = false,

    val debug: LawsonExtractionDebug = LawsonExtractionDebug()

)



/**

 * ローソン向け: 座標Yペアリング → テキスト構造fallback → 同一行解析。

 * テキスト出現順の列 zip は行わない。generic parser は使わない。

 */

internal object LawsonLineItemExtractor {



    fun extract(

        lines: List<String>,

        detailZone: DetailZone?,

        subtotal: Int?,

        tax: Int?,

        total: Int?,

        storeProfile: StoreHeuristics.StoreProfile,

        expectedItemCount: Int? = null,

        visionLines: List<OcrVisionLine> = emptyList()

    ): LawsonExtractionResult? {

        if (!StoreHeuristics.isLawson(storeProfile)) return null



        val zone = detailZone ?: ReceiptZoneDetector.detectLawsonDetailZone(lines) ?: return null

        val itemCountHint = expectedItemCount ?: ReceiptAmountClassifier.pickLawsonItemCount(lines)

        val resolvedTotal = total ?: ReceiptAmountClassifier.pickLawsonTotal(lines)

        val resolvedTax = tax ?: ReceiptAmountClassifier.pickLawsonTax(lines, resolvedTotal)

        val rejectedLongNumberAmounts = OcrLineHeuristics.buildLawsonRejectedAmounts(lines).toList()

        val rejectedRegisterLines = lines.filter { OcrLineHeuristics.isLawsonRegisterLine(it.trim()) }

        val forbiddenAmounts = buildForbiddenAmounts(

            lines = lines,

            total = resolvedTotal,

            tax = resolvedTax,

            itemCountHint = itemCountHint,

            rejectedLongNumberAmounts = rejectedLongNumberAmounts

        )



        var coordinateItemCount = 0



        if (visionLines.isNotEmpty()) {

            LawsonCoordinateLineItemExtractor.extract(

                visionLines = visionLines,

                textLines = lines,

                forbiddenAmounts = forbiddenAmounts,

                expectedItemCount = itemCountHint,

                total = resolvedTotal

            )?.let { coordinate ->

                coordinateItemCount = coordinate.items.size

                val sanitized = sanitizeItems(coordinate.items, lines)

                if (sanitized.isNotEmpty()) {

                    val resolvedSubtotal = subtotal ?: resolvedTotal ?: sanitized.sumOf { it.amount ?: 0 }

                    return buildResult(

                        items = sanitized,

                        subtotal = resolvedSubtotal,

                        expectedItemCount = itemCountHint,

                        reason = coordinate.reason,

                        debug = baseDebug(

                            coordinateItemCount = coordinateItemCount,

                            rejectedRegisterLines = rejectedRegisterLines,

                            rejectedLongNumberAmounts = rejectedLongNumberAmounts

                        )

                    )

                }

            }

        }



        LawsonTextStructureFallback.extract(

            lines = lines,

            detailZone = zone,

            forbiddenAmounts = forbiddenAmounts,

            storeProfile = storeProfile

        )?.let { textFallback ->

            val sanitized = sanitizeItems(textFallback.items, lines)

            if (sanitized.size >= 2) {

                val resolvedSubtotal = subtotal ?: resolvedTotal ?: sanitized.sumOf { it.amount ?: 0 }

                return buildResult(

                    items = sanitized,

                    subtotal = resolvedSubtotal,

                    expectedItemCount = itemCountHint,

                    reason = textFallback.reason,

                    debug = baseDebug(

                        coordinateItemCount = coordinateItemCount,

                        rejectedRegisterLines = (rejectedRegisterLines + textFallback.rejectedRegisterLines).distinct(),

                        rejectedLongNumberAmounts = rejectedLongNumberAmounts,

                        lightTaxAmountCandidates = textFallback.lightTaxAmountCandidates,

                        acceptedProductNames = textFallback.acceptedProductNames,

                        rejectedProductNames = textFallback.rejectedProductNames,

                        textFallbackProductNames = textFallback.productNames,

                        textFallbackAmounts = textFallback.amounts,

                        textFallbackItems = sanitized

                    )

                )

            }

        }



        val inlineItems = sanitizeItems(

            parseInlineLinesInZone(

                lines = lines,

                zone = zone,

                profile = storeProfile,

                forbiddenAmounts = forbiddenAmounts

            ),

            lines

        )



        val reason = when {

            inlineItems.isEmpty() -> "ローソン: 商品行未検出"

            else -> "ローソン商品ゾーン解析（${inlineItems.size}件）"

        }



        val resolvedSubtotal = subtotal ?: resolvedTotal ?: inlineItems.sumOf { it.amount ?: 0 }.takeIf { it > 0 }



        return buildResult(

            items = inlineItems,

            subtotal = resolvedSubtotal,

            expectedItemCount = itemCountHint,

            reason = reason,

            debug = baseDebug(

                coordinateItemCount = coordinateItemCount,

                rejectedRegisterLines = rejectedRegisterLines,

                rejectedLongNumberAmounts = rejectedLongNumberAmounts,

                rejectedReason = if (inlineItems.isEmpty()) "座標・text fallback ともに失敗" else null

            )

        )

    }



    private fun sanitizeItems(items: List<OcrLineItem>, lines: List<String>): List<OcrLineItem> =

        items.filter { item ->

            !OcrLineHeuristics.isLawsonPollutedItemName(item.name) &&

                !OcrLineHeuristics.isLawsonRejectedProductAmount(item.amount, lines)

        }



    private fun baseDebug(

        coordinateItemCount: Int = 0,

        rejectedRegisterLines: List<String> = emptyList(),

        rejectedLongNumberAmounts: List<Int> = emptyList(),

        lightTaxAmountCandidates: List<Int> = emptyList(),

        acceptedProductNames: List<String> = emptyList(),

        rejectedProductNames: List<String> = emptyList(),

        textFallbackProductNames: List<String> = emptyList(),

        textFallbackAmounts: List<Int> = emptyList(),

        textFallbackItems: List<OcrLineItem> = emptyList(),

        rejectedReason: String? = null

    ): LawsonExtractionDebug = LawsonExtractionDebug(

        profileDetected = true,

        coordinateItemCount = coordinateItemCount,

        textFallbackProductNames = textFallbackProductNames,

        textFallbackAmounts = textFallbackAmounts,

        textFallbackItems = textFallbackItems,

        rejectedRegisterLines = rejectedRegisterLines,

        rejectedLongNumberAmounts = rejectedLongNumberAmounts,

        lightTaxAmountCandidates = lightTaxAmountCandidates,

        acceptedProductNames = acceptedProductNames,

        rejectedProductNames = rejectedProductNames,

        rejectedReason = rejectedReason

    )



    private fun buildForbiddenAmounts(

        lines: List<String>,

        total: Int?,

        tax: Int?,

        itemCountHint: Int?,

        rejectedLongNumberAmounts: List<Int>

    ): Set<Int> {

        val forbidden = mutableSetOf<Int>()

        total?.let { forbidden.add(it) }

        tax?.let { forbidden.add(it) }

        itemCountHint?.let { forbidden.add(it) }

        forbidden.addAll(rejectedLongNumberAmounts)



        lines.forEach { raw ->

            val line = raw.trim()

            if (OcrLineHeuristics.isLawsonRegisterLine(line) || OcrLineHeuristics.isLawsonExcludedTotalLine(line)) {

                Regex("""[0-9０-９,，]+""").findAll(line).forEach { match ->

                    OcrLineHeuristics.parseYenToken(match.value)?.let { forbidden.add(it) }

                }

                OcrLineHeuristics.collectLawsonLongNumberTailAmounts(line).forEach { forbidden.add(it) }

            }

        }

        forbidden.add(2)

        return forbidden

    }



    private fun parseInlineLinesInZone(

        lines: List<String>,

        zone: DetailZone,

        profile: StoreHeuristics.StoreProfile,

        forbiddenAmounts: Set<Int>

    ): List<OcrLineItem> {

        val items = mutableListOf<OcrLineItem>()



        zone.sliceLines(lines).forEach { raw ->

            val line = raw.trim()

            if (line.isBlank()) return@forEach

            if (OcrLineHeuristics.isLawsonNonProductLine(line)) return@forEach

            if (OcrLineHeuristics.isLawsonRegisterLine(line)) return@forEach



            val split = OcrLineHeuristics.splitLawsonItemLine(line, profile) ?: return@forEach

            val name = split.name ?: return@forEach

            val amount = split.amount ?: return@forEach

            if (!OcrLineHeuristics.isPlausibleLawsonProductAmount(amount, forbiddenAmounts, lines)) return@forEach



            items.add(

                OcrLineItem(

                    name = OcrLineHeuristics.correctLawsonProductName(name),

                    amount = amount,

                    rawLine = "$name / ¥$amount",

                    taxType = ReceiptItemTaxType.REDUCED

                )

            )

        }



        return items

    }



    private fun buildResult(

        items: List<OcrLineItem>,

        subtotal: Int?,

        expectedItemCount: Int?,

        reason: String,

        debug: LawsonExtractionDebug

    ): LawsonExtractionResult {

        val sum = items.sumOf { it.amount ?: 0 }

        val subtotalMatched = subtotal != null && sum == subtotal

        val itemCountMatched = expectedItemCount != null && items.size == expectedItemCount

        return LawsonExtractionResult(

            items = items,

            adoptedReason = reason,

            subtotalMatched = subtotalMatched,

            itemCountMatched = itemCountMatched,

            debug = debug

        )

    }

}


