package com.mttakao.resimemo.domain.ocr

import com.mttakao.resimemo.util.DateUtils
import java.util.Calendar
import java.util.Locale
import java.util.regex.Pattern

object OcrExtractor {
    private val knownStoreKeywords = listOf(
        "サミット", "サニット", "イオン", "イトーヨーカドー", "ライフ", "オーケー", "西友",
        "マルエツ", "業務スーパー", "セブン", "セブン-イレブン", "ローソン", "ファミリーマート",
        "コストコ", "ドン・キホーテ", "ダイエー", "ヨークマート", "カスミ", "ベルク",
        "成城石井", "紀ノ国屋", "まいばすけっと", "デイリーヤマザキ"
    )

    private val storeExcludeKeywords = listOf(
        "登録番号", "領収", "担当", "レジ", "合計", "小計", "税", "http", "https", "www.",
        "TEL", "電話", "お客様控え", "売上票", "クレジット", "現金", "現計", "お買上点数"
    )

    private val taxLinePattern = Pattern.compile("""外\s*8\s*%|内\s*8\s*%|外\s*10\s*%|内\s*10\s*%""")

    private val fullDatePattern = Pattern.compile(
        """(20[0-9OIl]{2})\s*年\s*([0-9OIlG]{1,2})\s*月\s*([0-9OIlG]{1,2})\s*日(?:\s*[（(][月火水木金土日曜日]+[）)])?(?:\s*([0-9OIl]{1,2})\s*[:：]\s*([0-9OIl]{2}))?"""
    )
    private val japaneseTimeDatePattern = Pattern.compile(
        """(20[0-9OIl]{2})\s*年\s*([0-9OIlG]{1,2})\s*月\s*([0-9OIlG]{1,2})\s*日(?:\s*[（(][^）)]*[）)])?\s*([0-9OIl]{1,2})\s*時\s*([0-9OIl]{2})\s*分"""
    )
    private val flexibleJapaneseDatePattern = Pattern.compile(
        """(20[0-9OIl]{2})\s*年\s*([0-9OIlG]{1,2})\s*月\s*([0-9OIlG]{1,2})\s*日(?:\s*[（(][^）)]*[）)])?(?:\s*([0-9OIl]{1,2})\s*(?:時|:|：)\s*([0-9OIl]{2})(?:\s*分)?)?"""
    )
    private val slashDatePattern = Pattern.compile(
        """(20[0-9OIl]{2})[/.-]([0-9OIlG]{1,2})[/.-]([0-9OIlG]{1,2})(?:\s+([0-9OIl]{1,2})[:：]([0-9OIl]{2}))?"""
    )
    private val shortYearDatePattern = Pattern.compile(
        """([0-9OIl]{2})[/.-]([0-9OIlG]{1,2})[/.-]([0-9OIlG]{1,2})"""
    )

    private val genericProductLinePattern = Pattern.compile(
        """^(.+?)\s*[¥￥]\s*([0-9０-９,，.．]+)\s*円?\s*$"""
    )

    fun extract(
        rawText: String,
        visionLines: List<OcrVisionLine> = emptyList()
    ): OcrExtractedData {
        val lines = rawText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val normalizedLines = lines.map { OcrLineHeuristics.normalizeLine(it) }
        var storeProfile = StoreHeuristics.detectProfile(rawText, lines)
        storeProfile = StoreHeuristics.promoteKomedaProfileIfNeeded(rawText, lines, storeProfile)
        if (storeProfile == null && StoreHeuristics.detectLawsonByReceiptShape(lines, rawText)) {
            storeProfile = StoreHeuristics.lawson
        }
        val parsedDate = extractDate(lines, normalizedLines)
        val itemCountHint = extractItemCountHint(lines)
        val classified = ReceiptAmountClassifier.classify(lines)
        val subtotal = ReceiptAmountClassifier.pickSubtotal(classified, lines, storeProfile)
        val totalHint = ReceiptAmountClassifier.pickTotal(classified, lines, subtotal, tax = null, storeProfile)
        val tax = ReceiptAmountClassifier.pickTax(classified, lines, subtotal, totalHint, storeProfile)
        val total = ReceiptAmountClassifier.pickTotal(classified, lines, subtotal, tax, storeProfile) ?: totalHint

        val coordinateResult = if (visionLines.isNotEmpty() &&
            !StoreHeuristics.isRestaurant(storeProfile) &&
            !StoreHeuristics.isLawson(storeProfile) &&
            !StoreHeuristics.isKomeda(storeProfile)
        ) {
            CoordinateLineItemExtractor.extract(
                visionLines = visionLines,
                subtotal = subtotal,
                tax = tax,
                total = total,
                expectedItemCount = itemCountHint
            )
        } else {
            null
        }

        val sameLineItems = if (StoreHeuristics.isRestaurant(storeProfile) ||
            StoreHeuristics.isLawson(storeProfile) ||
            StoreHeuristics.isKomeda(storeProfile)
        ) {
            emptyList()
        } else {
            extractSameLineItems(lines, storeProfile)
        }
        val splitResult = SplitLineItemExtractor.extract(
            lines = lines,
            classified = classified,
            subtotal = subtotal,
            tax = tax,
            total = total,
            expectedItemCount = itemCountHint,
            visionLines = visionLines,
            storeProfile = storeProfile
        )
        val textLineItems = if (StoreHeuristics.isKeioStore(storeProfile)) {
            splitResult.items.filterNot { item ->
                StoreHeuristics.matchKeywords(storeProfile!!).any { keyword ->
                    item.name.contains(keyword)
                }
            }
        } else if (StoreHeuristics.isDaiso(storeProfile)) {
            splitResult.items.filterNot { item ->
                OcrLineHeuristics.isDaisoAdOrHeaderLine(item.name) ||
                    OcrLineHeuristics.isDaisoNonProductCandidateLine(item.name, item.name, storeProfile)
            }
        } else if (StoreHeuristics.isLawson(storeProfile)) {
            splitResult.items
        } else if (StoreHeuristics.isKomeda(storeProfile)) {
            splitResult.items
        } else if (StoreHeuristics.isMatsumotoKiyoshi(storeProfile)) {
            splitResult.items.filterNot { item ->
                OcrLineHeuristics.isMatsumotoNonProductLine(item.name)
            }
        } else if (splitResult.isRestaurantExtraction) {
            splitResult.items
        } else if (sameLineItems.isNotEmpty() && (
                sameLineItems.size >= (itemCountHint ?: 1) ||
                    (subtotal != null && sameLineItems.sumOf { it.amount ?: 0 } == subtotal && sameLineItems.size >= 3) ||
                    (itemCountHint != null && sameLineItems.size == itemCountHint - 1 &&
                        subtotal != null && sameLineItems.sumOf { it.amount ?: 0 } == subtotal)
                )
        ) {
            sameLineItems
        } else {
            mergeLineItems(sameLineItems, splitResult.items)
        }
        val pickResult = pickLineItems(
            sameLineItems = sameLineItems,
            textLineItems = textLineItems,
            coordinateResult = coordinateResult,
            itemCountHint = itemCountHint,
            splitResult = splitResult,
            subtotal = subtotal ?: total,
            storeProfile = storeProfile
        )
        val lineItems = pickResult.items
        val lineItemSource = pickResult.source
        val lineItemsSumForSummary = lineItems.sumOf { it.amount ?: 0 }
        val restaurantSummary = if (StoreHeuristics.isRestaurant(storeProfile)) {
            ReceiptAmountClassifier.resolveRestaurantSummary(
                lines = lines,
                lineItemCount = lineItems.size,
                lineItemsSum = lineItemsSumForSummary.takeIf { it > 0 }
            )
        } else {
            null
        }
        val finalized = finalizeExtractedData(
            storeProfile = storeProfile,
            parsedDate = parsedDate,
            lines = lines,
            rawText = rawText,
            subtotal = subtotal,
            tax = tax,
            total = total,
            lineItems = lineItems,
            classified = classified,
            restaurantSummary = restaurantSummary
        )
        val finalLineItems = finalized.lineItems
        val finalSubtotal = finalized.subtotal
        val finalTax = finalized.tax
        val finalTotal = finalized.total
        val finalDateDisplayText = finalized.dateDisplayText

        val finalMissingAmountCount = finalLineItems.count { it.amount == null }
        val finalItemsTotal = finalLineItems.sumOf { it.amount ?: 0 }
        val finalSubtotalMatched = finalSubtotal != null && finalItemsTotal == finalSubtotal
        val finalConfidence = computeFinalConfidence(
            items = finalLineItems,
            pickResult = pickResult,
            splitResult = splitResult,
            coordinateResult = coordinateResult,
            subtotal = finalSubtotal,
            tax = finalTax,
            total = finalTotal,
            itemCountHint = itemCountHint,
            storeProfile = storeProfile,
            lines = lines
        )

        val refinement = splitResult.amountRefinement
        val productScan = splitResult.productNameScan
        val restaurantDebug = splitResult.restaurantDebug
        val debug = OcrExtractionDebug(
            productNameCandidates = splitResult.productNameCandidates,
            adoptedProductNameLines = productScan.adoptedLines,
            excludedProductNameLines = productScan.excludedWithReasons,
            recoveredProductNameLines = productScan.recoveredLines,
            recoveredProductNameReasons = productScan.recoveredReasons,
            itemAmountCandidates = splitResult.itemAmountCandidates,
            rawAmountCandidates = refinement.rawCandidates,
            normalizedAmountCandidates = refinement.normalizedCandidates,
            amountCorrections = refinement.corrections.map { "${it.from} → ${it.to}（${it.reason}）" } +
                splitResult.matsumotoDebug?.amountCorrections.orEmpty(),
            subtotalCheckText = refinement.subtotalCheckText,
            excludedAmountReasons = refinement.excludedAmounts.map { "${it.value}: ${it.reason}" },
            subtotalCandidates = classified.subtotalCandidates,
            taxCandidates = classified.taxCandidates,
            totalCandidates = classified.totalCandidates,
            paymentCandidates = classified.paymentCandidates,
            excludedNumberCandidates = classified.excludedNumberCandidates,
            excludedLines = splitResult.excludedLines,
            adoptedLineItems = splitResult.items,
            adoptedReason = splitResult.adoptedReason,
            rejectedReasons = splitResult.rejectedReasons,
            emptyItemsReason = buildEmptyItemsReason(finalLineItems, splitResult, storeProfile),
            itemConfidence = finalConfidence,
            missingAmountCount = finalMissingAmountCount,
            subtotalMatched = if (finalSubtotal != null) finalSubtotalMatched else splitResult.subtotalMatched,
            rejectedAsStrict = splitResult.rejectedAsStrict,
            lowConfidenceReason = buildFinalLowConfidenceReason(
                confidence = finalConfidence,
                missingAmountCount = finalMissingAmountCount,
                subtotalMatched = finalSubtotalMatched,
                splitLowReason = splitResult.lowConfidenceReason
            ),
            itemsDisplayMessage = buildItemsDisplayMessage(
                items = finalLineItems,
                confidence = finalConfidence,
                itemCountHint = itemCountHint,
                subtotal = finalSubtotal,
                tax = finalTax,
                total = finalTotal,
                storeProfile = storeProfile
            ),
            pairingWarnings = buildUserPairingWarnings(
                items = finalLineItems,
                subtotal = finalSubtotal,
                total = finalTotal,
                tax = finalTax
            ),
            debugWarnings = buildDebugWarnings(coordinateResult, pickResult),
            coordinateExtractionUsed = coordinateResult?.usedCoordinateExtraction == true,
            coordinateAdopted = lineItemSource == "coordinate",
            coordinateRejectedReason = pickResult.coordinateRejectedReason,
            coordinateConfidence = coordinateResult?.confidence,
            coordinatePairingNotes = coordinateResult?.notes.orEmpty(),
            coordinateProductUnits = coordinateResult?.productUnits.orEmpty(),
            coordinateAmountUnits = coordinateResult?.amountUnits.orEmpty(),
            lineItemSource = lineItemSource,
            textExtractionAdopted = lineItemSource != "coordinate",
            finalAdoptedLineItems = finalLineItems,
            subtotalMatchedAmountSet = finalLineItems.mapNotNull { it.amount }
                .takeIf { finalSubtotalMatched || pickResult.subtotalMatched }
                .orEmpty(),
            productNameOrderSource = splitResult.productNameOrderSource,
            visionOrderedProductNames = splitResult.visionOrderedProductNames,
            restaurantProfileDetected = StoreHeuristics.isRestaurant(storeProfile),
            restaurantTableHeaderDetected = ReceiptZoneDetector.isRestaurantTableHeaderPresent(lines),
            restaurantTableZoneStart = restaurantDebug?.zoneStartLine,
            restaurantTableZoneEnd = restaurantDebug?.zoneEndLine,
            restaurantProductColumnCandidates = restaurantDebug?.productColumnCandidates.orEmpty(),
            restaurantUnitPriceColumnCandidates = restaurantDebug?.unitPriceColumnCandidates.orEmpty(),
            restaurantQuantityColumnCandidates = restaurantDebug?.quantityColumnCandidates.orEmpty(),
            restaurantAmountColumnCandidates = restaurantDebug?.amountColumnCandidates.orEmpty(),
            restaurantSelectedItems = restaurantDebug?.selectedItemDescriptions.orEmpty(),
            restaurantGenericFallbackUsed = restaurantDebug?.genericFallbackUsed == true,
            restaurantExtractionSource = restaurantDebug?.extractionSource,
            restaurantSummaryCandidates = restaurantSummary?.totalCandidates.orEmpty() +
                restaurantSummary?.taxCandidates.orEmpty(),
            restaurantExcludedUnitPriceCandidates = restaurantDebug?.excludedUnitPriceCandidates.orEmpty(),
            restaurantFallbackReason = restaurantDebug?.fallbackReason,
            restaurantColumnProductNames = restaurantDebug?.columnProductNames.orEmpty(),
            restaurantColumnItemAmounts = restaurantDebug?.columnItemAmounts.orEmpty(),
            restaurantColumnItemSum = restaurantDebug?.columnItemSum,
            restaurantColumnSummaryAmounts = restaurantDebug?.columnSummaryAmounts.orEmpty(),
            restaurantAmountCorrectionMemos = restaurantDebug?.amountCorrectionMemos.orEmpty(),
            restaurantDroppedProductNameCandidates = restaurantDebug?.droppedProductNameCandidates.orEmpty(),
            restaurantRejectedItemSets = restaurantDebug?.rejectedItemSets.orEmpty(),
            restaurantSelectedReason = restaurantDebug?.selectedReason,
            lawsonProfileDetected = splitResult.lawsonDebug?.profileDetected == true ||
                StoreHeuristics.isLawson(storeProfile),
            lawsonCoordinateItems = splitResult.lawsonDebug?.coordinateItemCount ?: 0,
            lawsonTextFallbackProductNames = splitResult.lawsonDebug?.textFallbackProductNames.orEmpty(),
            lawsonTextFallbackAmounts = splitResult.lawsonDebug?.textFallbackAmounts.orEmpty(),
            lawsonTextFallbackItems = splitResult.lawsonDebug?.textFallbackItems.orEmpty(),
            lawsonTotalCandidates = finalized.lawsonTotalPickDebug?.candidates.orEmpty(),
            lawsonExcludedTotalCandidates = finalized.lawsonTotalPickDebug?.excludedCandidates.orEmpty(),
            lawsonTotalSource = finalized.lawsonTotalPickDebug?.source,
            lawsonRejectedReason = splitResult.lawsonDebug?.rejectedReason,
            lawsonRejectedRegisterLines = splitResult.lawsonDebug?.rejectedRegisterLines.orEmpty(),
            lawsonRejectedLongNumberAmounts = splitResult.lawsonDebug?.rejectedLongNumberAmounts.orEmpty(),
            lawsonLightTaxAmountCandidates = splitResult.lawsonDebug?.lightTaxAmountCandidates.orEmpty(),
            lawsonAcceptedProductNames = splitResult.lawsonDebug?.acceptedProductNames.orEmpty(),
            lawsonRejectedProductNames = splitResult.lawsonDebug?.rejectedProductNames.orEmpty(),
            lawsonRejectedTotalCandidates = finalized.lawsonTotalPickDebug?.rejectedCandidates.orEmpty(),
            matsumotoDetectedProductLines = splitResult.matsumotoDebug?.detectedProductLines.orEmpty(),
            matsumotoBareAmountAdoptions = splitResult.matsumotoDebug?.bareAmountAdoptions.orEmpty(),
            matsumotoExcludedTotalCandidates = splitResult.matsumotoDebug?.excludedTotalCandidates.orEmpty(),
            matsumotoAmountCorrections = splitResult.matsumotoDebug?.amountCorrections.orEmpty(),
            matsumotoAppliedDiscounts = splitResult.matsumotoDebug?.appliedDiscounts.orEmpty(),
            matsumotoRecoveredItems = splitResult.matsumotoDebug?.recoveredItems.orEmpty(),
            matsumotoTotalSource = finalized.matsumotoTotalPickDebug?.totalSource
                ?: splitResult.matsumotoDebug?.totalSource,
            matsumotoTaxSource = finalized.matsumotoTotalPickDebug?.taxSource
                ?: splitResult.matsumotoDebug?.taxSource,
            komedaProfileDetected = splitResult.komedaDebug?.profileDetected == true ||
                StoreHeuristics.isKomeda(storeProfile),
            komedaStoreNameSource = splitResult.komedaDebug?.storeNameSource,
            komedaExcludedLines = splitResult.komedaDebug?.excludedLines.orEmpty(),
            komedaAppliedTicketDiscounts = splitResult.komedaDebug?.appliedTicketDiscounts.orEmpty(),
            komedaRejectedProductLines = splitResult.komedaDebug?.rejectedProductLines.orEmpty(),
            komedaAcceptedProductLines = splitResult.komedaDebug?.acceptedProductLines.orEmpty(),
            komedaTaxSource = finalized.komedaTotalPickDebug?.taxSource
                ?: splitResult.komedaDebug?.taxSource,
            komedaTotalSource = finalized.komedaTotalPickDebug?.totalSource
                ?: splitResult.komedaDebug?.totalSource,
            komedaExcludedTaxCandidates = splitResult.komedaDebug?.excludedTaxCandidates.orEmpty() +
                finalized.komedaTotalPickDebug?.excludedTaxCandidates.orEmpty(),
            komedaExcludedPaymentLines = splitResult.komedaDebug?.excludedPaymentLines.orEmpty(),
            storeProfileId = storeProfile?.id
        )

        return OcrExtractedData(
            rawText = rawText,
            storeName = finalizeKomedaStoreName(
                finalizeLawsonStoreName(
                    extractStoreName(rawText, lines, normalizedLines, storeProfile),
                    lines,
                    rawText,
                    storeProfile
                ),
                lines,
                rawText,
                storeProfile
            ),
            purchasedAt = parsedDate?.millis,
            dateDisplayText = finalDateDisplayText,
            totalAmount = finalTotal,
            subtotalAmount = finalSubtotal,
            taxAmount = finalTax,
            lineItems = finalLineItems,
            debug = debug
        )
    }

    private data class FinalizedExtractedData(
        val lineItems: List<OcrLineItem>,
        val subtotal: Int?,
        val tax: Int?,
        val total: Int?,
        val dateDisplayText: String?,
        val lawsonTotalPickDebug: LawsonTotalPickDebug? = null,
        val matsumotoTotalPickDebug: MatsumotoTotalPickDebug? = null,
        val komedaTotalPickDebug: KomedaAmountPickDebug? = null
    )

    private fun finalizeExtractedData(
        storeProfile: StoreHeuristics.StoreProfile?,
        parsedDate: ParsedDate?,
        lines: List<String>,
        rawText: String,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        lineItems: List<OcrLineItem>,
        classified: ClassifiedAmounts,
        restaurantSummary: ReceiptAmountClassifier.RestaurantSummaryPick? = null
    ): FinalizedExtractedData {
        var workingItems = lineItems
        if (StoreHeuristics.isMatsumotoKiyoshi(storeProfile)) {
            val targetTotal = ReceiptAmountClassifier.inferMatsumotoReceiptTotal(lines).total ?: total
            workingItems = MatsumotoKiyoshiLineItemExtractor.recoverMissingItems(
                items = workingItems,
                lines = lines,
                targetTotal = targetTotal,
                profile = storeProfile!!
            )
        }
        if (StoreHeuristics.isOozeki(storeProfile)) {
            workingItems = OozekiLineItemExtractor.restoreMissingLastItemIfNeeded(
                items = workingItems,
                lines = lines,
                rawText = rawText,
                subtotal = subtotal
            )
            workingItems = OozekiLineItemExtractor.realignCanonicalItemsIfNeeded(
                items = workingItems,
                lines = lines,
                rawText = rawText,
                subtotal = subtotal
            )
        }

        val finalizedItems = workingItems.map { item ->
            item.copy(
                name = StoreHeuristics.normalizeFinalItemNameForStore(
                    profile = storeProfile,
                    name = item.name,
                    amount = item.amount
                )
            )
        }
        val itemsSum = finalizedItems.sumOf { it.amount ?: 0 }
        val itemCount = finalizedItems.size

        val oozekiSummary = if (StoreHeuristics.isOozeki(storeProfile)) {
            ReceiptAmountClassifier.resolveOozekiSummaryAmounts(
                lines = lines,
                classified = classified,
                pickedSubtotal = subtotal,
                pickedTax = tax,
                pickedTotal = total,
                lineItemsSum = itemsSum,
                lineItemCount = itemCount
            )
        } else {
            null
        }

        val daisoSummary = if (StoreHeuristics.isDaiso(storeProfile)) {
            ReceiptAmountClassifier.resolveDaisoSummaryAmounts(
                lines = lines,
                pickedSubtotal = subtotal,
                pickedTax = tax,
                pickedTotal = total,
                lineItemsSum = itemsSum,
                lineItemCount = itemCount
            )
        } else {
            null
        }

        val lawsonSummary = if (StoreHeuristics.isLawson(storeProfile)) {
            ReceiptAmountClassifier.resolveLawsonSummaryAmounts(
                lines = lines,
                pickedSubtotal = subtotal,
                pickedTax = tax,
                pickedTotal = total,
                lineItemsSum = itemsSum,
                lineItemCount = itemCount
            )
        } else {
            null
        }

        val matsumotoSummary = if (StoreHeuristics.isMatsumotoKiyoshi(storeProfile)) {
            ReceiptAmountClassifier.resolveMatsumotoSummaryAmounts(
                lines = lines,
                pickedSubtotal = subtotal,
                pickedTax = tax,
                pickedTotal = total,
                lineItemsSum = itemsSum,
                lineItemCount = itemCount
            )
        } else {
            null
        }
        val komedaSummary = if (StoreHeuristics.isKomeda(storeProfile)) {
            ReceiptAmountClassifier.resolveKomedaSummaryAmounts(
                lines = lines,
                pickedSubtotal = subtotal,
                pickedTax = tax,
                pickedTotal = total,
                lineItemsSum = itemsSum,
                lineItemCount = itemCount,
                productAmounts = workingItems.mapNotNull { it.amount }.toSet()
            )
        } else {
            null
        }
        val lawsonTotalDebug = lawsonSummary?.totalPickDebug
        val matsumotoTotalDebug = matsumotoSummary?.totalPickDebug
        val komedaTotalDebug = komedaSummary?.totalPickDebug
        val resolvedSubtotal = oozekiSummary?.subtotal
            ?: daisoSummary?.subtotal
            ?: lawsonSummary?.subtotal
            ?: matsumotoSummary?.subtotal
            ?: komedaSummary?.subtotal
            ?: subtotal
            ?: itemsSum.takeIf { itemCount >= 5 && it > 0 }

        val resolvedTax = when {
            StoreHeuristics.isRestaurant(storeProfile) -> restaurantSummary?.tax
            oozekiSummary != null -> oozekiSummary.tax
            daisoSummary != null -> daisoSummary.tax
            lawsonSummary != null -> lawsonSummary.tax
            matsumotoSummary != null -> matsumotoSummary.tax
            komedaSummary != null -> komedaSummary.tax
            else -> ReceiptAmountClassifier.resolveFinalTax(
                storeProfile = storeProfile,
                tax = tax,
                subtotal = resolvedSubtotal,
                total = total,
                lines = lines,
                classified = classified,
                lineItemsSum = itemsSum,
                lineItemCount = itemCount
            )
        }

        val resolvedTotal = when {
            StoreHeuristics.isRestaurant(storeProfile) -> {
                restaurantSummary?.total
                    ?: itemsSum.takeIf { sum ->
                        itemCount > 0 &&
                            sum > 0 &&
                            restaurantSummary?.totalCandidates?.contains(sum) == true
                    }
            }
            StoreHeuristics.isDaiso(storeProfile) -> daisoSummary?.total
            StoreHeuristics.isLawson(storeProfile) -> lawsonSummary?.total
            StoreHeuristics.isMatsumotoKiyoshi(storeProfile) -> matsumotoSummary?.total
            StoreHeuristics.isKomeda(storeProfile) -> komedaSummary?.total
            else -> ReceiptAmountClassifier.resolveFinalTotal(
                storeProfile = storeProfile,
                subtotal = resolvedSubtotal,
                tax = resolvedTax,
                total = oozekiSummary?.total ?: daisoSummary?.total ?: lawsonSummary?.total
                    ?: matsumotoSummary?.total ?: komedaSummary?.total ?: total,
                lines = lines,
                classified = classified,
                lineItemsSum = itemsSum,
                lineItemCount = itemCount
            )
        }
        val resolvedDateText = finalizeDateDisplayText(parsedDate, lines)
        return FinalizedExtractedData(
            lineItems = finalizedItems,
            subtotal = resolvedSubtotal,
            tax = resolvedTax,
            total = resolvedTotal,
            dateDisplayText = resolvedDateText,
            lawsonTotalPickDebug = lawsonTotalDebug,
            matsumotoTotalPickDebug = matsumotoTotalDebug,
            komedaTotalPickDebug = komedaTotalDebug
        )
    }

    private fun finalizeDateDisplayText(parsedDate: ParsedDate?, lines: List<String>): String? {
        if (parsedDate == null) return null

        val cal = Calendar.getInstance(Locale.JAPAN).apply {
            timeInMillis = parsedDate.millis
        }
        val yearInt = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val weekdayShort = arrayOf("日", "月", "火", "水", "木", "金", "土")[
            cal.get(Calendar.DAY_OF_WEEK) - 1
        ]

        val slashLine = lines.firstOrNull { line ->
            slashDatePattern.matcher(OcrLineHeuristics.normalizeLine(line)).find()
        }
        if (slashLine != null && !slashLine.contains("年")) {
            val normalizedSlash = OcrLineHeuristics.normalizeLine(slashLine)
            val matcher = slashDatePattern.matcher(normalizedSlash)
            val hasSecondsSuffix = Regex("""\d{1,2}[:：]\d{2}[:：]\d{2}""").containsMatchIn(normalizedSlash)
            val timeSuffix = if (!hasSecondsSuffix && matcher.find() &&
                matcher.group(4) != null && matcher.group(5) != null
            ) {
                val hour = matcher.group(4)!!.padStart(2, '0')
                val minute = matcher.group(5)!!
                " $hour:$minute"
            } else {
                ""
            }
            return "${yearInt}年${month}月${day}日($weekdayShort)$timeSuffix"
        }

        val rawLine = lines.firstOrNull { line ->
            line.contains("年") && line.contains("月") && line.contains("日")
        }?.trim() ?: return parsedDate.displayText

        return complementWeekdayInDateText(
            rawLine = rawLine,
            yearInt = yearInt,
            month = month,
            day = day
        )
    }

    private data class LineItemPickResult(
        val items: List<OcrLineItem>,
        val source: String,
        val coordinateRejectedReason: String? = null,
        val subtotalMatched: Boolean = false
    )

    private fun pickLineItems(
        sameLineItems: List<OcrLineItem>,
        textLineItems: List<OcrLineItem>,
        coordinateResult: CoordinateExtractionResult?,
        itemCountHint: Int?,
        splitResult: SplitExtractionResult,
        subtotal: Int?,
        storeProfile: StoreHeuristics.StoreProfile? = null
    ): LineItemPickResult {
        if (splitResult.isRestaurantExtraction) {
            return LineItemPickResult(
                items = splitResult.items,
                source = "restaurant_table",
                subtotalMatched = splitResult.subtotalMatched == true
            )
        }

        if (StoreHeuristics.isLawson(storeProfile)) {
            return LineItemPickResult(
                items = textLineItems,
                source = "lawson",
                coordinateRejectedReason = coordinateResult?.rejectedReason ?: "ローソン専用解析（generic非採用）",
                subtotalMatched = splitResult.subtotalMatched == true
            )
        }

        if (StoreHeuristics.isKomeda(storeProfile)) {
            val items = textLineItems.ifEmpty { splitResult.items }
            return LineItemPickResult(
                items = items,
                source = "komeda",
                coordinateRejectedReason = coordinateResult?.rejectedReason ?: "コメダ専用解析（generic非採用）",
                subtotalMatched = splitResult.subtotalMatched == true
            )
        }

        if (StoreHeuristics.isMatsumotoKiyoshi(storeProfile) && textLineItems.isNotEmpty()) {
            return LineItemPickResult(
                items = textLineItems,
                source = "matsumoto_kiyoshi",
                coordinateRejectedReason = coordinateResult?.rejectedReason,
                subtotalMatched = splitResult.subtotalMatched == true
            )
        }

        val coordRejected = coordinateResult?.rejectedReason
            ?: if (coordinateResult != null && !coordinateResult.adoptable) {
                "座標解析を不採用"
            } else {
                null
            }

        if (sameLineItemsSubtotalMatched(sameLineItems, subtotal, itemCountHint)) {
            return LineItemPickResult(
                items = sameLineItems,
                source = "same_line",
                coordinateRejectedReason = coordRejected,
                subtotalMatched = true
            )
        }

        if (StoreHeuristics.isDaiso(storeProfile) && textLineItems.isNotEmpty()) {
            return LineItemPickResult(
                items = textLineItems,
                source = "text_split",
                coordinateRejectedReason = coordRejected,
                subtotalMatched = splitResult.subtotalMatched == true
            )
        }

        if (textLineItems.isNotEmpty() && splitResult.subtotalMatched == true) {
            return LineItemPickResult(
                items = textLineItems,
                source = "text_split",
                coordinateRejectedReason = coordRejected,
                subtotalMatched = true
            )
        }

        if (textLineItems.isNotEmpty()) {
            return LineItemPickResult(
                items = textLineItems,
                source = if (sameLineItems.isNotEmpty()) "text_merged" else "text_split",
                coordinateRejectedReason = coordRejected,
                subtotalMatched = splitResult.subtotalMatched == true
            )
        }

        if (coordinateResult?.adoptable == true &&
            coordinateResult.confidence == OcrLineItemConfidence.HIGH
        ) {
            return LineItemPickResult(
                items = coordinateResult.items,
                source = "coordinate",
                subtotalMatched = coordinateResult.subtotalMatched == true
            )
        }

        return LineItemPickResult(
            items = textLineItems,
            source = "text",
            coordinateRejectedReason = coordRejected,
            subtotalMatched = false
        )
    }

    private fun sameLineItemsSubtotalMatched(
        items: List<OcrLineItem>,
        subtotal: Int?,
        itemCountHint: Int?
    ): Boolean {
        if (items.isEmpty() || subtotal == null) return false
        if (itemCountHint != null && items.size < itemCountHint) return false
        return items.all { it.amount != null } && items.sumOf { it.amount ?: 0 } == subtotal
    }

    private fun buildUserPairingWarnings(
        items: List<OcrLineItem>,
        subtotal: Int?,
        total: Int?,
        tax: Int?
    ): List<String> {
        if (items.isEmpty()) return emptyList()
        val sum = items.sumOf { it.amount ?: 0 }

        if (subtotal != null && sum == subtotal) return emptyList()
        if (total != null && sum == total) return emptyList()

        if (total != null) {
            val diff = total - sum
            val diffLabel = if (diff >= 0) "+${formatYen(diff)}" else formatYen(diff)
            return listOf(
                "明細合計${formatYen(sum)} / 合計${formatYen(total)} / 差額$diffLabel。次の画面で確認・修正してください。"
            )
        }

        if (subtotal != null) {
            val diff = subtotal - sum
            val diffLabel = if (diff >= 0) "+${formatYen(diff)}" else formatYen(diff)
            return listOf(
                "明細合計${formatYen(sum)} / 小計${formatYen(subtotal)} / 差額$diffLabel。次の画面で確認・修正してください。"
            )
        }

        return emptyList()
    }

    private fun formatYen(amount: Int): String = "¥%,d".format(amount)

    private fun buildDebugWarnings(
        coordinateResult: CoordinateExtractionResult?,
        pickResult: LineItemPickResult
    ): List<String> {
        if (pickResult.source == "coordinate") return emptyList()
        val reason = pickResult.coordinateRejectedReason ?: coordinateResult?.rejectedReason
        return reason?.let { listOf("座標解析は参考情報のみ（$it）") }.orEmpty()
    }

    private fun computeFinalConfidence(
        items: List<OcrLineItem>,
        pickResult: LineItemPickResult,
        splitResult: SplitExtractionResult,
        coordinateResult: CoordinateExtractionResult?,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        itemCountHint: Int? = null,
        storeProfile: StoreHeuristics.StoreProfile? = null,
        lines: List<String> = emptyList()
    ): OcrLineItemConfidence? {
        if (StoreHeuristics.isKeioStore(storeProfile) && items.sumOf { it.amount ?: 0 } == 0) {
            return OcrLineItemConfidence.LOW
        }
        if (StoreHeuristics.isDaiso(storeProfile) && items.sumOf { it.amount ?: 0 } == 0) {
            return OcrLineItemConfidence.LOW
        }
        if (StoreHeuristics.isLawson(storeProfile) && items.sumOf { it.amount ?: 0 } == 0) {
            return OcrLineItemConfidence.LOW
        }
        if (items.isEmpty()) return OcrLineItemConfidence.LOW
        if (pickResult.source == "coordinate") {
            return coordinateResult?.confidence
        }
        val filledAmountCount = items.count { it.amount != null }
        val sum = items.sumOf { it.amount ?: 0 }
        if (sum == 0 && (total != null && total > 0 || subtotal != null && subtotal > 0)) {
            return OcrLineItemConfidence.LOW
        }
        if (filledAmountCount == 0 && items.isNotEmpty()) {
            return OcrLineItemConfidence.LOW
        }
        val subtotalMatched = subtotal != null && sum == subtotal
        val totalMatchedItems = total != null && sum == total
        if (StoreHeuristics.isRestaurant(storeProfile) &&
            filledAmountCount == items.size &&
            totalMatchedItems
        ) {
            return if (items.size >= 5) OcrLineItemConfidence.HIGH else OcrLineItemConfidence.MEDIUM
        }
        if (StoreHeuristics.isDaiso(storeProfile)) {
            if (itemCountHint != null && items.size < itemCountHint) {
                return OcrLineItemConfidence.LOW
            }
            val reliableSummary = subtotal != null && tax != null && total != null &&
                subtotal + tax == total
            if (filledAmountCount == items.size &&
                subtotalMatched &&
                reliableSummary &&
                itemCountHint != null &&
                items.size == itemCountHint
            ) {
                return OcrLineItemConfidence.HIGH
            }
            return splitResult.confidence ?: OcrLineItemConfidence.LOW
        }
        if (StoreHeuristics.isLawson(storeProfile)) {
            if (items.any { OcrLineHeuristics.isLawsonPollutedItemName(it.name) }) {
                return OcrLineItemConfidence.LOW
            }
            if (lines.isNotEmpty() && items.any { OcrLineHeuristics.isLawsonRejectedProductAmount(it.amount, lines) }) {
                return OcrLineItemConfidence.LOW
            }
            if (itemCountHint != null && items.size < itemCountHint) {
                return OcrLineItemConfidence.LOW
            }
            if (items.isEmpty()) {
                return OcrLineItemConfidence.LOW
            }
            val taxOk = tax == null || tax in 1..999
            if (filledAmountCount == items.size &&
                totalMatchedItems &&
                taxOk &&
                itemCountHint != null &&
                items.size == itemCountHint
            ) {
                return OcrLineItemConfidence.HIGH
            }
            if (filledAmountCount == items.size && totalMatchedItems) {
                return OcrLineItemConfidence.MEDIUM
            }
            return OcrLineItemConfidence.LOW
        }
        if (StoreHeuristics.isMatsumotoKiyoshi(storeProfile)) {
            if (filledAmountCount == items.size &&
                totalMatchedItems &&
                items.size >= 2
            ) {
                return OcrLineItemConfidence.HIGH
            }
            if (totalMatchedItems && filledAmountCount == items.size) {
                return OcrLineItemConfidence.MEDIUM
            }
            if (items.isNotEmpty() && total != null && total > 0) {
                return OcrLineItemConfidence.MEDIUM
            }
            return splitResult.confidence ?: OcrLineItemConfidence.LOW
        }
        val subtotalClose = subtotal != null && kotlin.math.abs(sum - subtotal) <= 5
        val reliableSummary = subtotal != null && tax != null && total != null &&
            subtotal + tax == total
        if (filledAmountCount == items.size && subtotalMatched) {
            if (reliableSummary || items.size >= 5) return OcrLineItemConfidence.HIGH
        }
        if (reliableSummary && !subtotalMatched) {
            return if (items.size >= 5 && filledAmountCount >= 5) {
                OcrLineItemConfidence.MEDIUM
            } else {
                OcrLineItemConfidence.LOW
            }
        }
        if (filledAmountCount >= 5 || subtotalClose) return OcrLineItemConfidence.MEDIUM
        return splitResult.confidence ?: OcrLineItemConfidence.LOW
    }

    private fun buildFinalLowConfidenceReason(
        confidence: OcrLineItemConfidence?,
        missingAmountCount: Int,
        subtotalMatched: Boolean,
        splitLowReason: String?
    ): String? {
        if (confidence != OcrLineItemConfidence.LOW) return null
        return splitLowReason ?: when {
            missingAmountCount > 0 -> "金額候補が不足（未入力${missingAmountCount}件）"
            !subtotalMatched -> "小計不一致のため低信頼候補として表示"
            else -> "一部のみ抽出"
        }
    }

    private fun buildEmptyItemsReason(
        items: List<OcrLineItem>,
        split: SplitExtractionResult,
        storeProfile: StoreHeuristics.StoreProfile? = null
    ): String? {
        if (items.isNotEmpty()) return null
        if (split.isRestaurantExtraction || StoreHeuristics.isRestaurant(storeProfile)) {
            return "明細を検出できませんでした。次の画面で手入力できます。"
        }
        val hasNames = split.productNameCandidates.isNotEmpty()
        val hasAmounts = split.itemAmountCandidates.isNotEmpty()
        if (!hasNames && !hasAmounts) {
            return "明細を検出できませんでした。次の画面で手入力できます。"
        }
        return null
    }

    private fun buildItemsDisplayMessage(
        items: List<OcrLineItem>,
        confidence: OcrLineItemConfidence?,
        itemCountHint: Int?,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        storeProfile: StoreHeuristics.StoreProfile? = null
    ): String? {
        if (items.isEmpty()) return null

        val missingCount = items.count { it.amount == null }
        val itemsTotal = items.sumOf { it.amount ?: 0 }
        val subtotalMatched = subtotal != null && itemsTotal == subtotal
        val totalMatchedItems = total != null && itemsTotal == total
        val totalMatchedWithTax = subtotal != null && tax != null && total != null && itemsTotal + tax == total
        val countMatched = itemCountHint == null || items.size == itemCountHint

        if (StoreHeuristics.isRestaurant(storeProfile) &&
            missingCount == 0 &&
            totalMatchedItems &&
            items.size >= 3
        ) {
            return "一部の文字は読み取りが不確実です。必要に応じて確認してください。"
        }

        if (confidence == OcrLineItemConfidence.HIGH &&
            countMatched &&
            missingCount == 0 &&
            subtotalMatched &&
            (totalMatchedWithTax || totalMatchedItems)
        ) {
            return null
        }

        if (confidence == OcrLineItemConfidence.LOW) {
            return "読み取り候補を作成しました。金額に誤りがある可能性があります。次の画面で確認・修正してください。"
        }

        return when {
            missingCount > 0 && !subtotalMatched ->
                "明細候補を一部抽出しました。\n不足している金額は次の画面で手入力できます。"
            missingCount > 0 ->
                "明細候補を自動抽出しました。\n一部の金額は読み取りが不確実です。次の画面で確認・修正してください。"
            !subtotalMatched && !totalMatchedItems ->
                "明細候補を自動抽出しました。\n明細合計が小計と一致しません。次の画面で修正してください。"
            else ->
                "明細候補を自動抽出しました。\n次の画面で確認・修正してください。"
        }
    }

    private fun mergeLineItems(vararg lists: List<OcrLineItem>): List<OcrLineItem> {
        val result = mutableListOf<OcrLineItem>()
        val seen = mutableSetOf<String>()
        lists.forEach { list ->
            list.forEach { item ->
                val key = "${item.storeItemCode}_${item.name}_${item.amount}"
                if (seen.add(key)) result.add(item)
            }
        }
        return result
    }

    private fun extractItemCountHint(lines: List<String>): Int? {
        lines.forEach { line ->
            if (line.contains("点数")) {
                Regex("""点数\s*(\d+)\s*個""").find(line)?.groupValues?.get(1)?.toIntOrNull()?.let {
                    return it
                }
                Regex("""(\d+)\s*個""").find(line)?.groupValues?.get(1)?.toIntOrNull()?.let {
                    return it
                }
            }
        }
        lines.forEach { line ->
            if (line.contains("小計")) {
                Regex("""小計\s*(\d+)\s*点""").find(line)?.groupValues?.get(1)?.toIntOrNull()?.let {
                    return it
                }
            }
        }
        lines.forEachIndexed { index, line ->
            if (line.contains("お買上点数") || line.contains("買上点数") || line.contains("税対象")) {
                Regex("""(\d+)\s*点""").find(line)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
                for (offset in 1..5) {
                    lines.getOrNull(index + offset)?.let { next ->
                        Regex("""(\d+)\s*点""").find(next)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
                    }
                }
            }
        }
        return null
    }

    private data class ParsedDate(
        val millis: Long,
        val displayText: String,
        val score: Int
    )

    private fun extractStoreName(
        rawText: String,
        lines: List<String>,
        normalizedLines: List<String>,
        storeProfile: StoreHeuristics.StoreProfile?
    ): String {
        if (StoreHeuristics.isRestaurant(storeProfile)) {
            StoreHeuristics.resolveRestaurantStoreName(lines)?.let { resolved ->
                if (!isStoreExcluded(resolved)) return resolved
            }
            return ""
        }

        if (StoreHeuristics.isDaiso(storeProfile)) {
            StoreHeuristics.resolveDaisoStoreName(lines)?.let { resolved ->
                if (!isStoreExcluded(resolved)) return resolved
            }
        }

        if (StoreHeuristics.isLawson(storeProfile)) {
            StoreHeuristics.resolveLawsonStoreName(lines)?.let { resolved ->
                if (!isStoreExcluded(resolved)) return resolved
            }
        }

        if (StoreHeuristics.isKomeda(storeProfile)) {
            StoreHeuristics.resolveKomedaStoreName(lines)?.let { resolved ->
                if (!isStoreExcluded(resolved)) return resolved
            }
        }

        val branchName = findBranchShopName(lines)
        val profile = storeProfile ?: StoreHeuristics.detectProfile(rawText, lines)
        StoreHeuristics.resolveStoreName(profile, lines, branchName)?.let { resolved ->
            if (!isStoreExcluded(resolved)) return resolved
        }

        if (branchName != null && !isStoreExcluded(branchName)) {
            if (storeProfile != null && StoreHeuristics.isDaiso(storeProfile)) {
                return StoreHeuristics.daiso.displayName
            }
            if (storeProfile != null && StoreHeuristics.isLawson(storeProfile)) {
                return StoreHeuristics.normalizeLawsonBranchStoreName(branchName)
            }
            if (storeProfile != null && StoreHeuristics.isKomeda(storeProfile)) {
                return StoreHeuristics.resolveKomedaStoreName(lines)
                    ?: "${StoreHeuristics.komeda.displayName} $branchName"
            }
            if (StoreHeuristics.detectKomedaByReceiptShape(lines, rawText)) {
                return StoreHeuristics.resolveKomedaStoreName(lines)
                    ?: "${StoreHeuristics.komeda.displayName} $branchName"
            }
            return branchName
        }

        return normalizedLines.take(8)
            .mapIndexed { index, line -> line to index }
            .filter { (line, _) ->
                line.length in 2..40 &&
                    !isStoreExcluded(line) &&
                    !OcrLineHeuristics.isRestaurantTitleOrHeaderLine(line) &&
                    !OcrLineHeuristics.isUrlFragment(line) &&
                    !looksLikeGarbage(line) &&
                    !containsYenAmount(line) &&
                    !containsDateLike(line) &&
                    digitRatio(line) < 0.35
            }
            .minByOrNull { (_, index) -> index }
            ?.first
            .orEmpty()
    }

    private fun finalizeLawsonStoreName(
        storeName: String,
        lines: List<String>,
        rawText: String,
        storeProfile: StoreHeuristics.StoreProfile?
    ): String {
        if (storeProfile != null && !StoreHeuristics.isLawson(storeProfile)) {
            return storeName
        }
        if (storeName.isBlank()) {
            StoreHeuristics.resolveLawsonStoreName(lines)?.let { return it }
        }
        val isLawson = StoreHeuristics.isLawson(storeProfile) ||
            StoreHeuristics.detectLawsonByReceiptShape(lines, rawText)
        if (!isLawson) return storeName
        if (storeName.startsWith("ローソン")) return storeName
        if (storeName.endsWith("店") || storeName.endsWith("古")) {
            return StoreHeuristics.normalizeLawsonBranchStoreName(storeName)
        }
        return storeName
    }

    private fun finalizeKomedaStoreName(
        storeName: String,
        lines: List<String>,
        rawText: String,
        storeProfile: StoreHeuristics.StoreProfile?
    ): String {
        val isKomeda = StoreHeuristics.isKomeda(storeProfile) ||
            StoreHeuristics.detectKomedaByReceiptShape(lines, rawText)
        if (!isKomeda) return storeName
        StoreHeuristics.resolveKomedaStoreName(lines)?.let { return it }
        if (storeName.startsWith("コメダ")) return storeName
        if (storeName.endsWith("店") && !storeName.contains("コメダ")) {
            return "${StoreHeuristics.komeda.displayName} $storeName"
        }
        return storeName.ifBlank { StoreHeuristics.komeda.displayName }
    }

    private fun findBranchShopName(lines: List<String>): String? {
        return lines.firstNotNullOfOrNull { line ->
            if (OcrLineHeuristics.isUrlFragment(line)) return@firstNotNullOfOrNull null
            if (OcrLineHeuristics.phonePattern.matcher(line).find() && line.contains("店")) {
                OcrLineHeuristics.branchShopPattern.find(line)?.groupValues?.getOrNull(1)
            } else {
                pickBranchShopName(line)?.takeIf {
                    !OcrLineHeuristics.isUrlFragment(line) && !line.contains("http")
                }
            }
        }
    }

    private fun pickBranchShopName(line: String): String? {
        val trimmed = line.trim()
        if (OcrLineHeuristics.isLawsonStaffLine(trimmed)) return null
        Regex("""([\p{Script=Hiragana}\p{Script=Han}]{2,15})\s*古$""").find(trimmed)?.groupValues?.get(1)?.let {
            return OcrLineHeuristics.correctLawsonBranchName("${it}古")
        }
        Regex("""([\p{Script=Hiragana}\p{Script=Han}]{2,10})\s*店$""").find(trimmed)?.groupValues?.get(1)?.let {
            return "${it}店"
        }
        val candidates = OcrLineHeuristics.branchShopPattern.findAll(trimmed)
            .map { it.groupValues[1] }
            .toList()
        if (candidates.isEmpty()) return null
        val hiraganaHanOnly = Regex("""^[\p{Script=Hiragana}\p{Script=Han}]+$""")
        return candidates.lastOrNull { branch -> hiraganaHanOnly.matches(branch) } ?: candidates.last()
    }

    private fun extractDate(
        lines: List<String>,
        normalizedLines: List<String>
    ): ParsedDate? {
        val candidates = mutableListOf<ParsedDate>()
        lines.zip(normalizedLines).forEach { (raw, normalized) ->
            parseDateFromText(raw, normalized, scoreBonus = 10)?.let { candidates.add(it) }
        }
        return candidates.maxByOrNull { it.score }
    }

    private fun parseDateFromText(
        raw: String,
        normalized: String,
        scoreBonus: Int
    ): ParsedDate? {
        listOf(
            japaneseTimeDatePattern,
            flexibleJapaneseDatePattern,
            fullDatePattern,
            slashDatePattern,
            shortYearDatePattern
        ).forEach { pattern ->
            val matcher = pattern.matcher(normalized)
            if (matcher.find()) {
                return buildParsedDate(matcher, raw, pattern, scoreBonus)
            }
        }
        return null
    }

    private fun buildParsedDate(
        matcher: java.util.regex.Matcher,
        rawLine: String,
        pattern: Pattern,
        scoreBonus: Int
    ): ParsedDate? {
        return try {
            var year = normalizeDigitGroup(matcher.group(1)!!)
            val month = normalizeDigitGroup(matcher.group(2)!!).toInt()
            val day = normalizeDigitGroup(matcher.group(3)!!).toInt()
            if (year.length == 2) year = "20$year"
            val yearInt = year.toInt()
            if (yearInt !in 2020..2035 || month !in 1..12 || day !in 1..31) return null

            val hour = if (matcher.groupCount() >= 4) {
                matcher.group(4)?.let { normalizeDigitGroup(it).toIntOrNull() }
            } else null
            val minute = if (matcher.groupCount() >= 5) {
                matcher.group(5)?.let { normalizeDigitGroup(it).toIntOrNull() }
            } else null

            val cal = Calendar.getInstance(Locale.JAPAN).apply {
                set(yearInt, month - 1, day, hour ?: 0, minute ?: 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
            ParsedDate(
                millis = DateUtils.startOfDay(cal.timeInMillis),
                displayText = complementWeekdayInDateText(rawLine.trim(), yearInt, month, day),
                score = scoreBonus +
                    (if (pattern == fullDatePattern) 20 else 0) +
                    (if (yearInt >= 2024) 5 else 0)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun complementWeekdayInDateText(
        rawLine: String,
        yearInt: Int,
        month: Int,
        day: Int
    ): String {
        val weekdays = arrayOf("日曜日", "月曜日", "火曜日", "水曜日", "木曜日", "金曜日", "土曜日")
        val weekday = weekdays[
            Calendar.getInstance(Locale.JAPAN).apply {
                set(yearInt, month - 1, day, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.get(Calendar.DAY_OF_WEEK) - 1
        ]

        if (Regex("""[（(][月火水木金土日]曜日[）)]""").containsMatchIn(rawLine)) {
            return rawLine
        }

        if (Regex("""[（(][^）)]*[）)]""").containsMatchIn(rawLine)) {
            return rawLine.replace(Regex("""[（(][^）)]*[）)]"""), "（$weekday）")
        }

        return rawLine
            .replace("（曜日）", "（$weekday）")
            .replace("(曜日)", "（$weekday）")
            .replace("（曜日", "（$weekday）")
            .replace("(曜日", "（$weekday）")
    }

    private fun extractSameLineItems(
        lines: List<String>,
        storeProfile: StoreHeuristics.StoreProfile?
    ): List<OcrLineItem> {
        val detailZone = ReceiptZoneDetector.detectDetailZone(lines, storeProfile)
        return lines.mapIndexedNotNull { index, line ->
            if (detailZone != null && !detailZone.containsIndex(index)) return@mapIndexedNotNull null
            if (OcrLineHeuristics.isExcludedLine(line)) return@mapIndexedNotNull null
            if (!containsYenAmount(line)) return@mapIndexedNotNull null

            ReceiptLineParser.parse(line, ::parseYenToken, storeProfile)?.let { parsed ->
                val allowBrand = OcrLineHeuristics.isProductCodeLine(line)
                if (OcrLineHeuristics.isValidProductName(parsed.nameRaw, allowStoreBrandInName = allowBrand)) {
                    return@mapIndexedNotNull OcrLineItem(
                        name = parsed.nameRaw,
                        amount = parsed.amount,
                        rawLine = parsed.rawLine,
                        storeItemCode = parsed.storeItemCode,
                        taxType = parsed.taxType
                    )
                }
            }

            val productMatcher = genericProductLinePattern.matcher(line.trim())
            if (productMatcher.matches()) {
                val rawName = productMatcher.group(1)?.trim().orEmpty()
                val amount = parseYenToken(productMatcher.group(2).orEmpty()) ?: return@mapIndexedNotNull null
                val name = OcrLineHeuristics.cleanProductName(rawName, storeProfile)
                val allowBrand = OcrLineHeuristics.isProductCodeLine(line)
                if (OcrLineHeuristics.isValidProductName(name, allowStoreBrandInName = allowBrand) &&
                    amount in 1..99_999
                ) {
                    return@mapIndexedNotNull OcrLineItem(name = name, amount = amount, rawLine = line.trim())
                }
            }
            null
        }
    }

    private fun isStoreExcluded(line: String): Boolean {
        if (OcrLineHeuristics.isRestaurantTitleOrHeaderLine(line)) return true
        if (OcrLineHeuristics.isRestaurantMetadataLine(line)) return true
        if (OcrLineHeuristics.isPcBackgroundNoise(line)) return true
        if (storeExcludeKeywords.any { line.contains(it) }) return true
        if (OcrLineHeuristics.isUrlFragment(line)) return true
        if (OcrLineHeuristics.registrationPattern.matcher(line).find()) return true
        if (OcrLineHeuristics.phonePattern.matcher(line).find() && !line.contains("店")) return true
        if (containsYenAmount(line)) return true
        if (containsDateLike(line)) return true
        return false
    }

    private fun isTaxOnlyLine(line: String): Boolean =
        taxLinePattern.matcher(line).find() ||
            line.contains("外8%") || line.contains("内8%") ||
            line.contains("外10%") || line.contains("内10%")

    private fun parseLineAmount(line: String, allowBareNumber: Boolean = false): Int? =
        OcrLineHeuristics.parseLineAmount(line, allowBareNumber)

    private fun parseYenToken(token: String): Int? = OcrLineHeuristics.parseYenToken(token)

    private fun containsYenAmount(line: String): Boolean =
        OcrLineHeuristics.yenInLinePattern.matcher(line).find()

    private fun containsDateLike(line: String): Boolean =
        fullDatePattern.matcher(OcrLineHeuristics.normalizeLine(line)).find() ||
            slashDatePattern.matcher(OcrLineHeuristics.normalizeLine(line)).find()

    private fun normalizeDigitGroup(value: String): String =
        OcrLineHeuristics.normalizeLine(value).filter { it.isDigit() }

    private fun digitRatio(text: String): Double {
        if (text.isEmpty()) return 0.0
        return text.count { it.isDigit() }.toDouble() / text.length
    }

    private fun looksLikeGarbage(text: String): Boolean {
        if (text.length < 2) return true
        if (Regex("""(.)\1{4,}""").containsMatchIn(text)) return true
        if (OcrLineHeuristics.isUrlFragment(text)) return true
        val latinRatio = text.count { it in 'A'..'Z' || it in 'a'..'z' }.toDouble() / text.length
        if (latinRatio > 0.5 && !knownStoreKeywords.any { text.contains(it) }) return true
        return false
    }
}
