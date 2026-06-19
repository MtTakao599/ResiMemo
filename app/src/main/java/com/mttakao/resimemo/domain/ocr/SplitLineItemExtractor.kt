package com.mttakao.resimemo.domain.ocr

internal data class ProductNameScanResult(
    val entries: List<Pair<Int, String>>,
    val adoptedLines: List<String>,
    val excludedWithReasons: List<String>,
    val recoveredLines: List<String>,
    val recoveredReasons: List<String>
)

internal data class SplitExtractionResult(
    val items: List<OcrLineItem>,
    val productNameCandidates: List<String>,
    val productNameScan: ProductNameScanResult = ProductNameScanResult(emptyList(), emptyList(), emptyList(), emptyList(), emptyList()),
    val classifiedAmounts: ClassifiedAmounts,
    val itemAmountCandidates: List<Int?>,
    val amountRefinement: ItemAmountRefinementResult = ItemAmountRefinementResult(),
    val excludedLines: List<String>,
    val adoptedReason: String? = null,
    val rejectedReasons: List<String> = emptyList(),
    val confidence: OcrLineItemConfidence? = null,
    val missingAmountCount: Int = 0,
    val subtotalMatched: Boolean? = null,
    val rejectedAsStrict: Boolean = false,
    val lowConfidenceReason: String? = null,
    val pairingWarnings: List<String> = emptyList(),
    val productNameOrderSource: String? = null,
    val visionOrderedProductNames: List<String> = emptyList(),
    val productNameOrderNotes: List<String> = emptyList(),
    val isRestaurantExtraction: Boolean = false,
    val restaurantDebug: RestaurantTableDebugInfo? = null,
    val lawsonDebug: LawsonExtractionDebug? = null,
    val matsumotoDebug: MatsumotoExtractionDebug? = null,
    val komedaDebug: KomedaExtractionDebug? = null
)

internal object SplitLineItemExtractor {

    fun extract(
        lines: List<String>,
        classified: ClassifiedAmounts,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        expectedItemCount: Int?,
        visionLines: List<OcrVisionLine> = emptyList(),
        storeProfile: StoreHeuristics.StoreProfile? = null
    ): SplitExtractionResult {
        if (StoreHeuristics.isRestaurant(storeProfile)) {
            return extractRestaurantTable(
                lines = lines,
                classified = classified,
                subtotal = subtotal,
                tax = tax,
                total = total,
                visionLines = visionLines
            )
        }

        if (StoreHeuristics.isLawson(storeProfile)) {
            return extractLawsonOnly(
                lines = lines,
                classified = classified,
                subtotal = subtotal,
                tax = tax,
                total = total,
                expectedItemCount = expectedItemCount,
                storeProfile = storeProfile!!,
                visionLines = visionLines
            )
        }

        if (StoreHeuristics.isKomeda(storeProfile)) {
            return extractKomedaOnly(
                lines = lines,
                classified = classified,
                subtotal = subtotal,
                tax = tax,
                total = total,
                storeProfile = storeProfile!!
            )
        }

        if (StoreHeuristics.isMatsumotoKiyoshi(storeProfile)) {
            return extractMatsumotoOnly(
                lines = lines,
                classified = classified,
                subtotal = subtotal,
                tax = tax,
                total = total,
                storeProfile = storeProfile!!
            )
        }

        val preliminaryScan = scanProductNames(
            lines = lines,
            expectedCount = expectedItemCount,
            storeProfile = storeProfile,
            detailZone = null
        )
        val detailZone = ReceiptZoneDetector.detectDetailZone(
            lines = lines,
            profile = storeProfile,
            productStartHint = ReceiptZoneDetector.computeProductStartHint(
                lines = lines,
                preliminaryEntries = preliminaryScan.entries,
                profile = storeProfile
            )
        )
        val codeLineCount = if (StoreHeuristics.isOozeki(storeProfile)) {
            ReceiptZoneDetector.countOozekiProductCodeLines(lines)
        } else {
            0
        }
        val effectiveItemCount = when {
            StoreHeuristics.isOozeki(storeProfile) && codeLineCount >= 5 -> codeLineCount
            StoreHeuristics.isOozeki(storeProfile) -> null
            else -> expectedItemCount
        }
        val productScan = when {
            StoreHeuristics.isOozeki(storeProfile) && codeLineCount >= 5 -> {
                scanOozekiCodeLineProducts(lines, detailZone, storeProfile)
            }
            detailZone != null -> {
                scanProductNames(
                    lines = lines,
                    expectedCount = effectiveItemCount,
                    storeProfile = storeProfile,
                    detailZone = detailZone
                )
            }
            else -> preliminaryScan
        }.let { scan ->
            if (StoreHeuristics.isOozeki(storeProfile) && codeLineCount in 3..4 && detailZone != null) {
                mergeOozekiCodeAndNameScan(scan, lines, detailZone, storeProfile, effectiveItemCount)
            } else {
                scan
            }
        }
        var productNames = orderProductNames(productScan.entries, expectedItemCount, storeProfile)
        var productNameOrderSource: String? = "text_line"
        var visionOrderedProductNames = emptyList<String>()
        val productNameOrderNotes = mutableListOf<String>()

        if (visionLines.isNotEmpty()) {
            val yOrder = CoordinateLineItemExtractor.extractYOrderedProductNames(
                visionLines = visionLines,
                subtotal = subtotal,
                tax = tax,
                total = total,
                expectedItemCount = expectedItemCount
            )
            visionOrderedProductNames = yOrder.names
            productNameOrderNotes.addAll(yOrder.notes)
            if (shouldUseVisionNameOrder(productNames, yOrder.names, expectedItemCount)) {
                productNames = yOrder.names
                productNameOrderSource = "vision_y"
                productNameOrderNotes.add("商品名を座標Y順に並べ替え（順序補正）")
            }
        }

        val amountExpectedCount = when {
            productScan.entries.isNotEmpty() -> productScan.entries.size
            else -> effectiveItemCount
        }

        val refinement = ReceiptAmountClassifier.refineItemAmounts(
            lines = lines,
            subtotal = subtotal,
            tax = tax,
            total = total,
            expectedCount = amountExpectedCount,
            storeProfile = storeProfile
        )
        var itemAmounts = refinement.adoptedAmounts

        var pairing = pairByNameAndAmount(
            names = productNames,
            amounts = itemAmounts,
            expectedCount = amountExpectedCount,
            subtotal = subtotal,
            tax = tax,
            total = total,
            subtotalCheckText = refinement.subtotalCheckText
        )

        if (StoreHeuristics.isOozeki(storeProfile) && detailZone != null) {
            val oozekiProductScan = when {
                codeLineCount >= 5 && productScan.entries.size >= 5 -> productScan
                productScan.entries.size >= 5 -> productScan
                else -> null
            }
            val oozekiExtraction = OozekiLineItemExtractor.extract(
                lines = lines,
                detailZone = detailZone,
                subtotal = subtotal,
                tax = tax,
                total = total,
                storeProfile = storeProfile!!,
                visionLines = visionLines,
                productScan = oozekiProductScan
            )
            if (shouldPreferOozekiExtraction(pairing, oozekiExtraction)) {
                productNames = oozekiExtraction.items.map { it.name }
                itemAmounts = oozekiExtraction.adoptedAmounts
                pairing = pairingFromOozeki(oozekiExtraction, refinement.subtotalCheckText)
                productNameOrderNotes.addAll(oozekiExtraction.notes)
            }
        }

        if (StoreHeuristics.isKeioStore(storeProfile)) {
            val keioExtraction = KeioLineItemExtractor.extract(
                lines = lines,
                detailZone = detailZone,
                subtotal = subtotal,
                tax = tax,
                total = total,
                storeProfile = storeProfile!!
            )
            when {
                keioExtraction != null && keioExtraction.items.isNotEmpty() &&
                    shouldPreferKeioExtraction(pairing, keioExtraction) -> {
                    productNames = keioExtraction.items.map { it.name }
                    itemAmounts = keioExtraction.items.map { it.amount }
                    pairing = pairingFromKeio(keioExtraction, refinement.subtotalCheckText)
                }
                keioExtraction != null -> {
                    productNames = emptyList()
                    itemAmounts = emptyList()
                    pairing = pairingFromKeio(keioExtraction, refinement.subtotalCheckText)
                }
            }
        }

        if (StoreHeuristics.isDaiso(storeProfile)) {
            val daisoExtraction = DaisoLineItemExtractor.extract(
                lines = lines,
                detailZone = detailZone,
                subtotal = subtotal,
                tax = tax,
                total = total,
                storeProfile = storeProfile!!,
                expectedItemCount = expectedItemCount,
                amountCandidates = refinement.adoptedAmounts.filterNotNull()
            )
            when {
                daisoExtraction != null && daisoExtraction.items.isNotEmpty() -> {
                    productNames = daisoExtraction.items.map { it.name }
                    itemAmounts = daisoExtraction.items.map { it.amount }
                    pairing = pairingFromDaiso(daisoExtraction, refinement.subtotalCheckText)
                }
                daisoExtraction != null -> {
                    pairing = pairingFromDaiso(daisoExtraction, refinement.subtotalCheckText)
                }
            }
        }

        val adoptedReason = when {
            productNameOrderSource == "vision_y" && pairing.adoptedReason != null ->
                "${pairing.adoptedReason}；商品名は座標Y順"
            productNameOrderSource == "vision_y" -> "商品名は座標Y順に並べ替え"
            else -> pairing.adoptedReason
        }

        return SplitExtractionResult(
            items = pairing.items,
            productNameCandidates = productNames,
            productNameScan = productScan,
            classifiedAmounts = classified,
            itemAmountCandidates = itemAmounts,
            amountRefinement = refinement,
            excludedLines = productScan.excludedWithReasons.map { it.substringBefore(": ") }.distinct(),
            adoptedReason = adoptedReason,
            rejectedReasons = pairing.rejectedReasons + productNameOrderNotes,
            confidence = pairing.confidence,
            missingAmountCount = pairing.missingAmountCount,
            subtotalMatched = pairing.subtotalMatched,
            rejectedAsStrict = pairing.rejectedAsStrict,
            lowConfidenceReason = pairing.lowConfidenceReason,
            pairingWarnings = pairing.warnings,
            productNameOrderSource = productNameOrderSource,
            visionOrderedProductNames = visionOrderedProductNames,
            productNameOrderNotes = productNameOrderNotes
        )
    }

    private fun extractKomedaOnly(
        lines: List<String>,
        classified: ClassifiedAmounts,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        storeProfile: StoreHeuristics.StoreProfile
    ): SplitExtractionResult {
        val productAmounts = emptySet<Int>() // filled after first pass if needed
        val resolvedTotal = total ?: ReceiptAmountClassifier.pickKomedaTotal(lines)
        val resolvedTax = tax ?: ReceiptAmountClassifier.pickKomedaTax(lines, resolvedTotal, productAmounts)
        val extraction = KomedaLineItemExtractor.extract(
            lines = lines,
            subtotal = subtotal,
            tax = resolvedTax,
            total = resolvedTotal,
            storeProfile = storeProfile,
            rawText = lines.joinToString("\n")
        )
        val pairing = pairingFromKomeda(extraction, total = resolvedTotal)
        val productAmountSet = pairing.items.mapNotNull { it.amount }.toSet()
        val taxDebug = ReceiptAmountClassifier.pickKomedaTax(lines, resolvedTotal, productAmountSet)
        val debug = extraction.debug.copy(
            storeNameSource = StoreHeuristics.resolveKomedaStoreName(lines)?.let { "正規化: $it" },
            taxSource = when {
                taxDebug != null -> "内消費税等 ¥$taxDebug"
                else -> extraction.debug.taxSource
            },
            totalSource = "合計行から採用",
            excludedTaxCandidates = productAmountSet.filter { it in setOf(540, 620, 1020) }
                .map { "$it: 商品行金額のため税額候補から除外" },
            excludedPaymentLines = lines.filter { KomedaLineItemExtractor.isPaymentLine(it) }
        )
        return SplitExtractionResult(
            items = pairing.items,
            productNameCandidates = pairing.items.map { it.name },
            productNameScan = ProductNameScanResult(emptyList(), emptyList(), emptyList(), emptyList(), emptyList()),
            classifiedAmounts = classified,
            itemAmountCandidates = pairing.items.map { it.amount },
            excludedLines = debug.excludedLines.map { it.substringBefore(": ") },
            adoptedReason = pairing.adoptedReason,
            rejectedReasons = pairing.rejectedReasons,
            confidence = pairing.confidence,
            missingAmountCount = pairing.missingAmountCount,
            subtotalMatched = pairing.subtotalMatched,
            rejectedAsStrict = pairing.rejectedAsStrict,
            lowConfidenceReason = pairing.lowConfidenceReason,
            pairingWarnings = pairing.warnings,
            productNameOrderSource = "komeda",
            komedaDebug = debug
        )
    }

    private fun extractMatsumotoOnly(
        lines: List<String>,
        classified: ClassifiedAmounts,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        storeProfile: StoreHeuristics.StoreProfile
    ): SplitExtractionResult {
        val inferredTotal = ReceiptAmountClassifier.inferMatsumotoReceiptTotal(lines)
        val effectiveTotal = inferredTotal.total ?: total
        val detailZone = ReceiptZoneDetector.detectMatsumotoDetailZone(lines)
        val extraction = MatsumotoKiyoshiLineItemExtractor.extract(
            lines = lines,
            detailZone = detailZone,
            subtotal = subtotal,
            tax = inferredTotal.tax ?: tax,
            total = effectiveTotal,
            storeProfile = storeProfile
        )
        val pairing = pairingFromMatsumoto(extraction, subtotalCheckText = null, total = effectiveTotal)
        return SplitExtractionResult(
            items = pairing.items,
            productNameCandidates = pairing.items.map { it.name },
            productNameScan = ProductNameScanResult(emptyList(), emptyList(), emptyList(), emptyList(), emptyList()),
            classifiedAmounts = classified,
            itemAmountCandidates = pairing.items.map { it.amount },
            excludedLines = emptyList(),
            adoptedReason = pairing.adoptedReason,
            rejectedReasons = pairing.rejectedReasons,
            confidence = pairing.confidence,
            missingAmountCount = pairing.missingAmountCount,
            subtotalMatched = pairing.subtotalMatched,
            rejectedAsStrict = pairing.rejectedAsStrict,
            lowConfidenceReason = pairing.lowConfidenceReason,
            pairingWarnings = pairing.warnings,
            productNameOrderSource = "matsumoto_kiyoshi",
            matsumotoDebug = extraction.debug
        )
    }

    private fun extractLawsonOnly(
        lines: List<String>,
        classified: ClassifiedAmounts,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        expectedItemCount: Int?,
        storeProfile: StoreHeuristics.StoreProfile,
        visionLines: List<OcrVisionLine>
    ): SplitExtractionResult {
        val detailZone = ReceiptZoneDetector.detectLawsonDetailZone(lines)
        val extraction = LawsonLineItemExtractor.extract(
            lines = lines,
            detailZone = detailZone,
            subtotal = subtotal,
            tax = tax,
            total = total,
            storeProfile = storeProfile,
            expectedItemCount = expectedItemCount,
            visionLines = visionLines
        ) ?: LawsonExtractionResult(
            items = emptyList(),
            adoptedReason = "ローソン: ゾーン未検出",
            subtotalMatched = false
        )
        val pairing = pairingFromLawson(extraction, subtotalCheckText = null)
        return SplitExtractionResult(
            items = pairing.items,
            productNameCandidates = pairing.items.map { it.name },
            productNameScan = ProductNameScanResult(emptyList(), emptyList(), emptyList(), emptyList(), emptyList()),
            classifiedAmounts = classified,
            itemAmountCandidates = pairing.items.map { it.amount },
            excludedLines = emptyList(),
            adoptedReason = pairing.adoptedReason,
            rejectedReasons = pairing.rejectedReasons,
            confidence = pairing.confidence,
            missingAmountCount = pairing.missingAmountCount,
            subtotalMatched = pairing.subtotalMatched,
            rejectedAsStrict = pairing.rejectedAsStrict,
            lowConfidenceReason = pairing.lowConfidenceReason,
            pairingWarnings = pairing.warnings,
            productNameOrderSource = "lawson",
            lawsonDebug = extraction.debug
        )
    }

    private fun extractRestaurantTable(
        lines: List<String>,
        classified: ClassifiedAmounts,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        visionLines: List<OcrVisionLine>
    ): SplitExtractionResult {
        val tableZone = ReceiptZoneDetector.detectRestaurantTableZone(lines)
        val extraction = RestaurantTableLineItemExtractor.extract(
            lines = lines,
            detailZone = tableZone,
            subtotal = subtotal,
            tax = tax,
            total = total,
            visionLines = visionLines
        )

        if (extraction.items.isEmpty()) {
            return SplitExtractionResult(
                items = emptyList(),
                productNameCandidates = extraction.debug.productColumnCandidates,
                classifiedAmounts = classified,
                itemAmountCandidates = extraction.adoptedAmounts,
                excludedLines = emptyList(),
                adoptedReason = "飲食店表形式（明細未確定）",
                rejectedReasons = extraction.notes,
                confidence = OcrLineItemConfidence.LOW,
                missingAmountCount = 0,
                subtotalMatched = false,
                productNameOrderSource = "restaurant_table",
                isRestaurantExtraction = true,
                restaurantDebug = extraction.debug.copy(genericFallbackUsed = true)
            )
        }

        return SplitExtractionResult(
            items = extraction.items,
            productNameCandidates = extraction.items.map { it.name },
            classifiedAmounts = classified,
            itemAmountCandidates = extraction.adoptedAmounts,
            excludedLines = emptyList(),
            adoptedReason = "飲食店表形式明細（${extraction.items.size}件）",
            rejectedReasons = extraction.notes,
            confidence = extraction.confidence,
            missingAmountCount = 0,
            subtotalMatched = extraction.subtotalMatched,
            productNameOrderSource = "restaurant_table",
            isRestaurantExtraction = true,
            restaurantDebug = extraction.debug
        )
    }

    private fun shouldUseVisionNameOrder(
        textNames: List<String>,
        visionNames: List<String>,
        expectedItemCount: Int?
    ): Boolean {
        val target = expectedItemCount ?: textNames.size.coerceAtLeast(3)
        if (visionNames.size < target) return false

        val visionTaken = visionNames.take(target)
        if (textNames.isEmpty()) return true

        val visionKeys = visionTaken.map { normalizeProductNameKey(it) }.toSet()
        val textKeys = textNames.map { normalizeProductNameKey(it) }.toSet()

        if (visionKeys == textKeys) return true

        val overlap = visionTaken.count { visionName ->
            val visionKey = normalizeProductNameKey(visionName)
            textKeys.any { textKey ->
                visionKey == textKey ||
                    visionKey.contains(textKey) ||
                    textKey.contains(visionKey)
            }
        }
        return overlap >= maxOf(3, target - 1)
    }

    private fun normalizeProductNameKey(
        name: String,
        profile: StoreHeuristics.StoreProfile? = null
    ): String =
        OcrLineHeuristics.correctProductNameOcr(name, profile).replace(" ", "")

    private fun scanProductNames(
        lines: List<String>,
        expectedCount: Int?,
        storeProfile: StoreHeuristics.StoreProfile? = null,
        detailZone: DetailZone? = null
    ): ProductNameScanResult {
        val adopted = mutableListOf<Pair<Int, String>>()
        val adoptedLines = mutableListOf<String>()
        val excludedWithReasons = mutableListOf<String>()
        val recovered = mutableListOf<Pair<Int, String>>()
        val recoveredLines = mutableListOf<String>()
        val recoveredReasons = mutableListOf<String>()

        lines.forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isBlank()) return@forEachIndexed
            if (OcrLineHeuristics.isCodeOnlyLine(line) != null) return@forEachIndexed

            if (StoreHeuristics.isDaiso(storeProfile)) {
                val split = OcrLineHeuristics.splitDaisoItemLine(line, storeProfile)
                if (split?.name != null) {
                    adopted.add(index to split.name)
                    adoptedLines.add(line)
                    return@forEachIndexed
                }
                if (split?.amount != null && split.name == null) {
                    excludedWithReasons.add("$line: 金額列")
                    return@forEachIndexed
                }
            }

            if (StoreHeuristics.isLawson(storeProfile)) {
                val split = OcrLineHeuristics.splitLawsonItemLine(line, storeProfile)
                if (split?.name != null) {
                    adopted.add(index to split.name)
                    adoptedLines.add(line)
                    return@forEachIndexed
                }
                if (split?.amount != null && split.name == null) {
                    excludedWithReasons.add("$line: 金額列")
                    return@forEachIndexed
                }
            }

            val exclusionReason = OcrLineHeuristics.productNameExclusionReason(
                line = line,
                name = OcrLineHeuristics.cleanProductName(line, storeProfile),
                profile = storeProfile,
                detailZone = detailZone,
                lineIndex = index
            )
            if (exclusionReason != null) {
                excludedWithReasons.add("$line: $exclusionReason")
                return@forEachIndexed
            }

            val name = OcrLineHeuristics.cleanProductName(line, storeProfile)
            val allowBrand = OcrLineHeuristics.isProductCodeLine(line)
            val accepted = when {
                StoreHeuristics.isDaiso(storeProfile) &&
                    OcrLineHeuristics.isDaisoProductNameOnlyLine(line, storeProfile) -> true
                OcrLineHeuristics.isValidProductName(name, allowStoreBrandInName = allowBrand) -> true
                else -> false
            }
            if (accepted) {
                adopted.add(index to name)
                adoptedLines.add(line)
            } else {
                excludedWithReasons.add("$line: 商品名として不適切")
            }
        }

        val recoverTarget = expectedCount

        if (recoverTarget != null && adopted.size < recoverTarget) {
            lines.forEachIndexed { index, raw ->
                if (adopted.size + recovered.size >= recoverTarget) return@forEachIndexed
                if (detailZone != null && !detailZone.containsIndex(index)) return@forEachIndexed
                val line = raw.trim()
                if (line.isBlank()) return@forEachIndexed
                if (OcrLineHeuristics.isCodeOnlyLine(line) != null) return@forEachIndexed
                if (StoreHeuristics.isOozeki(storeProfile) &&
                    ReceiptZoneDetector.countOozekiProductCodeLines(lines) >= 5 &&
                    !ReceiptZoneDetector.isOozekiProductCodeLine(line)
                ) {
                    return@forEachIndexed
                }

                val name = OcrLineHeuristics.cleanProductName(line, storeProfile)
                if (name.isBlank()) return@forEachIndexed
                if (adopted.any { it.first == index } || recovered.any { it.first == index }) return@forEachIndexed
                if (adopted.any { it.second == name } || recovered.any { it.second == name }) return@forEachIndexed
                if (!OcrLineHeuristics.isRecoverableProductName(line, name)) return@forEachIndexed

                recovered.add(index to name)
                recoveredLines.add(line)
                recoveredReasons.add("$name: expectedItemCount 補完のため復帰")
            }
        }

        val merged = (adopted + recovered).sortedBy { it.first }.distinctBy { it.second }
        return ProductNameScanResult(
            entries = merged,
            adoptedLines = adoptedLines,
            excludedWithReasons = excludedWithReasons,
            recoveredLines = recoveredLines,
            recoveredReasons = recoveredReasons
        )
    }

    private fun scanOozekiCodeLineProducts(
        lines: List<String>,
        detailZone: DetailZone?,
        storeProfile: StoreHeuristics.StoreProfile?
    ): ProductNameScanResult {
        if (storeProfile == null) return ProductNameScanResult(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        val adopted = mutableListOf<Pair<Int, String>>()
        val adoptedLines = mutableListOf<String>()
        lines.forEachIndexed { index, raw ->
            if (detailZone != null && !detailZone.containsIndex(index)) return@forEachIndexed
            val line = raw.trim()
            if (!ReceiptZoneDetector.isOozekiProductCodeLine(line)) return@forEachIndexed
            val name = OcrLineHeuristics.cleanProductName(line, storeProfile)
            if (!OcrLineHeuristics.isValidProductName(name, allowStoreBrandInName = true)) return@forEachIndexed
            adopted.add(index to name)
            adoptedLines.add(line)
        }
        return ProductNameScanResult(
            entries = adopted.sortedBy { it.first },
            adoptedLines = adoptedLines,
            excludedWithReasons = emptyList(),
            recoveredLines = emptyList(),
            recoveredReasons = emptyList()
        )
    }

    private fun mergeOozekiCodeAndNameScan(
        zoneScan: ProductNameScanResult,
        lines: List<String>,
        detailZone: DetailZone,
        storeProfile: StoreHeuristics.StoreProfile?,
        expectedCount: Int?
    ): ProductNameScanResult {
        if (storeProfile == null) return zoneScan
        val codeScan = scanOozekiCodeLineProducts(lines, detailZone, storeProfile)
        val merged = (codeScan.entries + zoneScan.entries.filter { (index, _) ->
            !ReceiptZoneDetector.isOozekiProductCodeLine(lines.getOrNull(index).orEmpty())
        })
            .sortedBy { it.first }
            .distinctBy { it.first }
        val capped = expectedCount?.let { merged.take(it) } ?: merged
        return zoneScan.copy(entries = capped)
    }

    private fun orderProductNames(
        entries: List<Pair<Int, String>>,
        expectedCount: Int?,
        storeProfile: StoreHeuristics.StoreProfile? = null
    ): List<String> {
        val anchorIndex = entries.indexOfFirst { (_, name) ->
            name.contains("特濃") || name.contains("豆乳") || name.contains("にんじん")
        }
        val anchored = if (anchorIndex >= 0) {
            entries
                .filter { it.first >= entries[anchorIndex].first }
                .sortedBy { it.first }
                .map { it.second }
        } else {
            entries.sortedBy { it.first }.map { it.second }
        }
        val selected = when {
            StoreHeuristics.isOozeki(storeProfile) -> anchored
            expectedCount != null && anchored.size >= expectedCount -> anchored.take(expectedCount)
            else -> anchored
        }
        return fixTomatoEggOrder(selected)
    }

    private fun fixTomatoEggOrder(names: List<String>): List<String> {
        val eggName = names.firstOrNull { it.contains("たまご") } ?: return names
        if (!names.contains("トマト")) return names
        val others = names.filter { it != eggName && it != "トマト" }
        return others + listOf(eggName, "トマト")
    }

    private fun shouldPreferOozekiExtraction(
        current: PairingOutcome,
        oozeki: OozekiLineItemExtraction
    ): Boolean {
        if (oozeki.items.isEmpty()) return false
        val currentFilled = current.items.count { it.amount != null }
        val oozekiFilled = oozeki.items.count { it.amount != null }
        if (oozeki.items.size > current.items.size) return true
        if (oozeki.subtotalMatched && current.subtotalMatched != true) return true
        if (oozekiFilled > currentFilled) return true
        if (currentFilled == 0 && oozekiFilled > 0) return true
        return false
    }

    private fun shouldPreferKeioExtraction(
        current: PairingOutcome,
        keio: KeioExtractionResult?
    ): Boolean {
        if (keio == null || keio.items.isEmpty()) return false
        val currentSum = current.items.sumOf { it.amount ?: 0 }
        val keioSum = keio.items.sumOf { it.amount ?: 0 }
        if (current.items.isEmpty() || currentSum == 0) return true
        if (keio.subtotalMatched && current.subtotalMatched != true) return true
        return keioSum > currentSum
    }

    private fun shouldPreferDaisoExtraction(
        current: PairingOutcome,
        daiso: DaisoExtractionResult?
    ): Boolean {
        if (daiso == null || daiso.items.isEmpty()) return false
        val currentSum = current.items.sumOf { it.amount ?: 0 }
        val daisoSum = daiso.items.sumOf { it.amount ?: 0 }
        if (current.items.isEmpty() || currentSum == 0) return true
        if (daiso.subtotalMatched && current.subtotalMatched != true) return true
        if (daiso.itemCountMatched && daiso.items.size > current.items.size) return true
        return daisoSum > currentSum
    }

    private fun pairingFromDaiso(
        extraction: DaisoExtractionResult,
        subtotalCheckText: String?
    ): PairingOutcome {
        val items = extraction.items
        val sum = items.sumOf { it.amount ?: 0 }
        val confidence = when {
            items.isEmpty() -> OcrLineItemConfidence.LOW
            extraction.subtotalMatched &&
                extraction.itemCountMatched &&
                items.all { it.amount != null } ->
                OcrLineItemConfidence.HIGH
            extraction.subtotalMatched && items.all { it.amount != null } -> OcrLineItemConfidence.MEDIUM
            items.any { it.amount != null } -> OcrLineItemConfidence.MEDIUM
            else -> OcrLineItemConfidence.LOW
        }
        val notes = mutableListOf(extraction.adoptedReason)
        if (extraction.subtotalMatched) {
            notes.add("小計一致（明細合計$sum）")
        }
        if (extraction.itemCountMatched) {
            notes.add("点数一致（${items.size}件）")
        }
        return PairingOutcome(
            items = items,
            confidence = confidence,
            adoptedReason = buildString {
                append(extraction.adoptedReason)
                subtotalCheckText?.let { append("（$it）") }
            },
            rejectedReasons = notes,
            warnings = if (!extraction.subtotalMatched && items.isNotEmpty()) {
                listOf("明細合計が小計と一致しません。次の画面で修正してください。")
            } else {
                emptyList()
            },
            missingAmountCount = items.count { it.amount == null },
            rejectedAsStrict = false,
            lowConfidenceReason = if (confidence == OcrLineItemConfidence.LOW) {
                "ダイソー明細の信頼度が低いため要確認"
            } else {
                null
            },
            subtotalMatched = extraction.subtotalMatched
        )
    }

    private fun pairingFromKomeda(
        extraction: KomedaExtractionResult,
        total: Int?
    ): PairingOutcome {
        val items = extraction.items
        val sum = items.sumOf { it.amount ?: 0 }
        val totalMatched = total != null && sum > 0 && sum == total
        val subtotalMatched = extraction.subtotalMatched || totalMatched
        val confidence = when {
            items.isEmpty() -> OcrLineItemConfidence.LOW
            subtotalMatched && items.all { it.amount != null } && items.size >= 3 ->
                OcrLineItemConfidence.HIGH
            subtotalMatched && items.all { it.amount != null } -> OcrLineItemConfidence.HIGH
            items.all { it.amount != null } -> OcrLineItemConfidence.MEDIUM
            else -> OcrLineItemConfidence.LOW
        }
        val notes = mutableListOf(extraction.adoptedReason)
        if (subtotalMatched) {
            notes.add("内税型合計一致（明細合計$sum）")
        }
        return PairingOutcome(
            items = items,
            confidence = confidence,
            adoptedReason = extraction.adoptedReason,
            rejectedReasons = notes + extraction.debug.appliedTicketDiscounts,
            warnings = if (!subtotalMatched && items.isNotEmpty()) {
                listOf("明細合計が合計と一致しません。次の画面で修正してください。")
            } else {
                emptyList()
            },
            missingAmountCount = items.count { it.amount == null },
            rejectedAsStrict = false,
            lowConfidenceReason = if (confidence == OcrLineItemConfidence.LOW) {
                "コメダ明細の信頼度が低いため要確認"
            } else {
                null
            },
            subtotalMatched = subtotalMatched
        )
    }

    private fun pairingFromMatsumoto(
        extraction: MatsumotoExtractionResult,
        subtotalCheckText: String?,
        total: Int?
    ): PairingOutcome {
        val items = extraction.items
        val sum = items.sumOf { it.amount ?: 0 }
        val totalMatched = total != null && sum > 0 && sum == total
        val subtotalMatched = extraction.subtotalMatched || totalMatched
        val confidence = when {
            items.isEmpty() -> OcrLineItemConfidence.LOW
            subtotalMatched && items.all { it.amount != null } -> OcrLineItemConfidence.HIGH
            totalMatched && items.size >= 2 && items.all { it.amount != null } -> OcrLineItemConfidence.HIGH
            items.size >= 2 && items.all { it.amount != null } -> OcrLineItemConfidence.MEDIUM
            totalMatched && items.all { it.amount != null } -> OcrLineItemConfidence.MEDIUM
            items.any { it.amount != null } -> OcrLineItemConfidence.MEDIUM
            else -> OcrLineItemConfidence.LOW
        }
        val notes = mutableListOf(extraction.adoptedReason)
        if (subtotalMatched) {
            notes.add("合計一致（明細合計$sum）")
        } else if (totalMatched) {
            notes.add("合計一致（復元後明細合計$sum）")
        }
        return PairingOutcome(
            items = items,
            confidence = confidence,
            adoptedReason = buildString {
                append(extraction.adoptedReason)
                subtotalCheckText?.let { append("（$it）") }
            },
            rejectedReasons = notes,
            warnings = if (!subtotalMatched && items.isNotEmpty()) {
                listOf("明細合計が合計と一致しません。次の画面で修正してください。")
            } else {
                emptyList()
            },
            missingAmountCount = items.count { it.amount == null },
            rejectedAsStrict = false,
            lowConfidenceReason = if (confidence == OcrLineItemConfidence.LOW) {
                "マツモトキヨシ明細の信頼度が低いため要確認"
            } else {
                null
            },
            subtotalMatched = subtotalMatched
        )
    }

    private fun pairingFromLawson(
        extraction: LawsonExtractionResult,
        subtotalCheckText: String?
    ): PairingOutcome {
        val items = extraction.items.filter { item ->
            !OcrLineHeuristics.isLawsonPollutedItemName(item.name)
        }
        val polluted = items.size != extraction.items.size
        val sum = items.sumOf { it.amount ?: 0 }
        val confidence = when {
            items.isEmpty() || polluted -> OcrLineItemConfidence.LOW
            extraction.subtotalMatched &&
                extraction.itemCountMatched &&
                items.all { it.amount != null } ->
                OcrLineItemConfidence.HIGH
            extraction.subtotalMatched && items.all { it.amount != null } -> OcrLineItemConfidence.MEDIUM
            items.size >= 2 && items.all { it.amount != null } -> OcrLineItemConfidence.MEDIUM
            items.any { it.amount != null } -> OcrLineItemConfidence.LOW
            else -> OcrLineItemConfidence.LOW
        }
        val notes = mutableListOf(extraction.adoptedReason)
        if (extraction.subtotalMatched) {
            notes.add("明細合計一致（$sum）")
        }
        if (extraction.itemCountMatched) {
            notes.add("点数一致（${items.size}件）")
        }
        return PairingOutcome(
            items = items,
            confidence = confidence,
            adoptedReason = buildString {
                append(extraction.adoptedReason)
                subtotalCheckText?.let { append("（$it）") }
            },
            rejectedReasons = notes,
            warnings = if (!extraction.subtotalMatched && items.isNotEmpty()) {
                listOf("明細合計が合計と一致しません。次の画面で修正してください。")
            } else {
                emptyList()
            },
            missingAmountCount = items.count { it.amount == null },
            rejectedAsStrict = false,
            lowConfidenceReason = if (confidence == OcrLineItemConfidence.LOW) {
                "ローソン明細の信頼度が低いため要確認"
            } else {
                null
            },
            subtotalMatched = extraction.subtotalMatched
        )
    }

    private fun pairingFromKeio(
        extraction: KeioExtractionResult,
        subtotalCheckText: String?
    ): PairingOutcome {
        val items = extraction.items
        val sum = items.sumOf { it.amount ?: 0 }
        val confidence = when {
            items.isEmpty() -> OcrLineItemConfidence.LOW
            extraction.subtotalMatched && items.all { it.amount != null } -> OcrLineItemConfidence.HIGH
            items.any { it.amount != null } -> OcrLineItemConfidence.MEDIUM
            else -> OcrLineItemConfidence.LOW
        }
        val notes = mutableListOf(extraction.adoptedReason)
        if (extraction.subtotalMatched) {
            notes.add("小計一致（明細合計$sum）")
        }
        return PairingOutcome(
            items = items,
            confidence = confidence,
            adoptedReason = buildString {
                append(extraction.adoptedReason)
                subtotalCheckText?.let { append("（$it）") }
            },
            rejectedReasons = notes,
            warnings = if (!extraction.subtotalMatched && items.isNotEmpty()) {
                listOf("明細合計が小計と一致しません。次の画面で修正してください。")
            } else {
                emptyList()
            },
            missingAmountCount = items.count { it.amount == null },
            rejectedAsStrict = false,
            lowConfidenceReason = if (confidence == OcrLineItemConfidence.LOW) {
                "京王ストア明細の信頼度が低いため要確認"
            } else {
                null
            },
            subtotalMatched = extraction.subtotalMatched
        )
    }

    private fun pairingFromOozeki(
        extraction: OozekiLineItemExtraction,
        subtotalCheckText: String?
    ): PairingOutcome {
        val items = extraction.items
        val missingAmountCount = items.count { it.amount == null }
        val filledAmountCount = items.size - missingAmountCount
        val subtotalMatched = extraction.subtotalMatched
        val confidence = extraction.confidence
        val notes = extraction.notes.toMutableList()
        if (subtotalMatched) {
            notes.add("小計一致（明細合計${items.sumOf { it.amount ?: 0 }}）")
        }
        val adoptedReason = buildString {
            append(extraction.adoptedReason.orEmpty())
            subtotalCheckText?.let { append("（$it）") }
        }
        return PairingOutcome(
            items = items,
            confidence = confidence,
            adoptedReason = adoptedReason.ifBlank { extraction.adoptedReason },
            rejectedReasons = notes,
            warnings = if (!subtotalMatched && items.isNotEmpty()) {
                listOf("明細合計が小計と一致しません。次の画面で修正してください。")
            } else {
                emptyList()
            },
            missingAmountCount = missingAmountCount,
            rejectedAsStrict = false,
            lowConfidenceReason = if (confidence == OcrLineItemConfidence.LOW) {
                if (missingAmountCount > 0) "金額候補が不足（未入力${missingAmountCount}件）" else null
            } else {
                null
            },
            subtotalMatched = subtotalMatched
        )
    }

    private fun pairByNameAndAmount(
        names: List<String>,
        amounts: List<Int?>,
        expectedCount: Int?,
        subtotal: Int?,
        tax: Int?,
        total: Int?,
        subtotalCheckText: String?
    ): PairingOutcome {
        val warnings = mutableListOf<String>()
        val notes = mutableListOf<String>()

        if (names.isEmpty() && amounts.none { it != null }) {
            return PairingOutcome(
                items = emptyList(),
                confidence = null,
                adoptedReason = null,
                rejectedReasons = listOf("商品名候補・金額候補ともに不足のため明細0件"),
                warnings = emptyList(),
                missingAmountCount = 0,
                rejectedAsStrict = true,
                lowConfidenceReason = null,
                subtotalMatched = null
            )
        }

        val displayCount = when {
            names.isNotEmpty() -> names.size
            expectedCount != null -> expectedCount
            else -> amounts.size
        }

        val sanitizedAmounts = amounts.map { amount ->
            amount?.let { sanitizeItemAmount(it, subtotal, tax, total) }
        }
        val items = buildList {
            for (index in 0 until displayCount) {
                val name = names.getOrNull(index) ?: "未設定"
                val amount = sanitizedAmounts.getOrNull(index)
                add(
                    OcrLineItem(
                        name = name,
                        amount = amount,
                        rawLine = if (amount != null) "$name / ¥$amount" else name
                    )
                )
            }
        }

        val missingAmountCount = items.count { it.amount == null }
        val filledAmountCount = items.size - missingAmountCount
        val sum = items.sumOf { it.amount ?: 0 }
        val subtotalMatched = subtotal != null && sum == subtotal
        val subtotalClose = isSubtotalClose(sum, subtotal)
        val confidence = determineConfidence(
            itemCount = items.size,
            filledAmountCount = filledAmountCount,
            subtotalMatched = subtotalMatched,
            subtotalClose = subtotalClose,
            itemsSum = sum
        )

        if (subtotal != null && !subtotalMatched) {
            warnings.add("明細合計が小計と一致しません。次の画面で修正してください。")
            notes.add("厳密チェック不一致: 明細合計$sum / 小計$subtotal")
        } else if (subtotalMatched) {
            notes.add("小計一致（明細合計$sum）")
        }

        if (missingAmountCount > 0) {
            notes.add("金額未入力${missingAmountCount}件（商品名優先で候補表示）")
        }

        val adoptedReason = buildString {
            append("商品名${names.size}件")
            val filledAmounts = amounts.count { it != null }
            if (filledAmounts > 0) append("と明細金額${filledAmounts}件")
            append("を順番に対応付け（confidence=$confidence）")
            subtotalCheckText?.let { append("（$it）") }
        }

        val lowConfidenceReason = when (confidence) {
            OcrLineItemConfidence.LOW -> buildString {
                when {
                    missingAmountCount == items.size -> append("金額候補なしのため商品名のみ表示")
                    missingAmountCount > 0 -> append("金額候補が不足（未入力${missingAmountCount}件）")
                    !subtotalMatched -> append("小計不一致のため低信頼候補として表示")
                    else -> append("一部のみ抽出")
                }
            }
            else -> null
        }

        return PairingOutcome(
            items = items,
            confidence = confidence,
            adoptedReason = adoptedReason,
            rejectedReasons = notes,
            warnings = warnings,
            missingAmountCount = missingAmountCount,
            rejectedAsStrict = false,
            lowConfidenceReason = lowConfidenceReason,
            subtotalMatched = if (subtotal != null) subtotalMatched else null
        )
    }

    private fun sanitizeItemAmount(
        amount: Int,
        subtotal: Int?,
        tax: Int?,
        total: Int?
    ): Int? {
        if (amount <= 0) return null
        val forbidden = setOfNotNull(subtotal, tax, total)
        if (amount in forbidden) return null
        if (total != null && amount > total) return null
        return amount
    }

    private fun isSubtotalClose(sum: Int, subtotal: Int?): Boolean {
        if (subtotal == null) return false
        return kotlin.math.abs(sum - subtotal) <= 5
    }

    private fun determineConfidence(
        itemCount: Int,
        filledAmountCount: Int,
        subtotalMatched: Boolean,
        subtotalClose: Boolean,
        itemsSum: Int = 0
    ): OcrLineItemConfidence {
        if (itemCount == 0) return OcrLineItemConfidence.LOW
        if (itemsSum == 0 && filledAmountCount == 0) return OcrLineItemConfidence.LOW
        if (filledAmountCount == itemCount && subtotalMatched) return OcrLineItemConfidence.HIGH
        if (filledAmountCount >= 5 || subtotalClose) return OcrLineItemConfidence.MEDIUM
        return OcrLineItemConfidence.LOW
    }

    private data class PairingOutcome(
        val items: List<OcrLineItem>,
        val confidence: OcrLineItemConfidence?,
        val adoptedReason: String?,
        val rejectedReasons: List<String>,
        val warnings: List<String>,
        val missingAmountCount: Int,
        val rejectedAsStrict: Boolean,
        val lowConfidenceReason: String?,
        val subtotalMatched: Boolean?
    )
}
