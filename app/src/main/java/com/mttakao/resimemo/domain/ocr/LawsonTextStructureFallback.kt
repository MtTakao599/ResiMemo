package com.mttakao.resimemo.domain.ocr



internal data class LawsonTextFallbackResult(

    val items: List<OcrLineItem>,

    val productNames: List<String>,

    val amounts: List<Int>,

    val acceptedProductNames: List<String>,

    val rejectedProductNames: List<String>,

    val lightTaxAmountCandidates: List<Int>,

    val rejectedRegisterLines: List<String>,

    val rejectedLongNumberAmounts: List<Int>,

    val reason: String

)



/**

 * 座標ペアリング失敗時: OCR全文の商品名候補と「270軽」形式の金額候補を

 * 行インデックス近傍でペアリングする。

 */

internal object LawsonTextStructureFallback {



    private val lightTaxAmountPattern = Regex(

        """^[¥￥]?\s*([0-9０-９,，]{2,4})\s*(軽|けい)\s*\)?\s*$"""

    )



    fun extract(

        lines: List<String>,

        detailZone: DetailZone?,

        forbiddenAmounts: Set<Int>,

        storeProfile: StoreHeuristics.StoreProfile

    ): LawsonTextFallbackResult? {

        val zone = detailZone ?: ReceiptZoneDetector.detectLawsonDetailZone(lines) ?: return null

        val rejectedRegisterLines = mutableListOf<String>()

        val rejectedProductNames = mutableListOf<String>()

        val rejectedLongNumberAmounts = mutableSetOf<Int>()

        rejectedLongNumberAmounts.addAll(OcrLineHeuristics.buildLawsonRejectedAmounts(lines))



        val products = mutableListOf<Pair<Int, String>>()

        val amounts = mutableListOf<Pair<Int, Int>>()

        val lightTaxAmountCandidates = mutableListOf<Int>()



        for (idx in zone.startLineIndex until zone.endExclusive) {

            val line = lines.getOrNull(idx)?.trim().orEmpty()

            if (line.isBlank()) continue



            if (OcrLineHeuristics.isLawsonRegisterLine(line)) {

                rejectedRegisterLines.add(line)

                OcrLineHeuristics.collectLawsonLongNumberTailAmounts(line)

                    .forEach { rejectedLongNumberAmounts.add(it) }

                continue

            }

            if (OcrLineHeuristics.isLawsonNonProductLine(line)) continue



            val lightAmount = parseLightTaxAmount(line)

            if (lightAmount != null) {

                lightTaxAmountCandidates.add(lightAmount)

                if (OcrLineHeuristics.isPlausibleLawsonProductAmount(

                        lightAmount,

                        forbiddenAmounts,

                        lines

                    ) && lightAmount !in rejectedLongNumberAmounts

                ) {

                    amounts.add(idx to lightAmount)

                }

                continue

            }



            if (OcrLineHeuristics.isLawsonProductNameOnlyLine(line, storeProfile)) {

                val name = OcrLineHeuristics.correctLawsonProductName(

                    OcrLineHeuristics.cleanProductName(line, storeProfile)

                )

                if (name.isNotBlank() && !OcrLineHeuristics.isLawsonPollutedProductNameLine(line)) {

                    products.add(idx to name)

                } else {

                    rejectedProductNames.add(line)

                }

            } else if (!OcrLineHeuristics.isLawsonLightTaxAmountLine(line)) {

                if (OcrLineHeuristics.countJapaneseChars(line) >= 2 &&

                    !OcrLineHeuristics.isLawsonPollutedProductNameLine(line)

                ) {

                    // no-op: not a product candidate

                }

            }

        }



        if (products.size < 2 || amounts.size < 2) return null

        if (products.any { (_, name) -> OcrLineHeuristics.isLawsonPollutedItemName(name) }) return null

        if (amounts.any { (_, amount) -> amount in rejectedLongNumberAmounts }) return null



        val usedAmountIndices = mutableSetOf<Int>()

        val items = products

            .sortedBy { it.first }

            .mapNotNull { (productIndex, name) ->

                val matched = amounts

                    .filter { (amountIndex, amount) ->

                        amountIndex !in usedAmountIndices && amount !in rejectedLongNumberAmounts

                    }

                    .minByOrNull { kotlin.math.abs(it.first - productIndex) }

                    ?: return@mapNotNull null

                usedAmountIndices.add(matched.first)

                OcrLineItem(

                    name = name,

                    amount = matched.second,

                    rawLine = "$name / ¥${matched.second}（text fallback）",

                    taxType = ReceiptItemTaxType.REDUCED

                )

            }



        if (items.size < 2) return null



        val acceptedProductNames = products.map { it.second }

        return LawsonTextFallbackResult(

            items = items,

            productNames = acceptedProductNames,

            amounts = amounts.map { it.second },

            acceptedProductNames = acceptedProductNames,

            rejectedProductNames = rejectedProductNames,

            lightTaxAmountCandidates = lightTaxAmountCandidates,

            rejectedRegisterLines = rejectedRegisterLines,

            rejectedLongNumberAmounts = rejectedLongNumberAmounts.toList(),

            reason = "ローソンテキスト構造fallback（${items.size}件）"

        )

    }



    private fun parseLightTaxAmount(line: String): Int? {

        if (!OcrLineHeuristics.isLawsonLightTaxAmountLine(line)) return null

        val normalized = OcrLineHeuristics.normalizeLine(line.trim())

        val match = lightTaxAmountPattern.matchEntire(normalized) ?: return null

        val amount = OcrLineHeuristics.parseLawsonAmountToken(match.groupValues[1]) ?: return null

        if (OcrLineHeuristics.isLawsonAmountFromLongNumber(line, amount)) return null

        return amount

    }

}


