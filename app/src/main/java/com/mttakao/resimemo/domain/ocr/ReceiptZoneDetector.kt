package com.mttakao.resimemo.domain.ocr

internal enum class ZoneConfidence {
    HIGH,
    MEDIUM,
    LOW
}

internal data class DetailZone(
    val startLineIndex: Int,
    val endLineIndex: Int,
    val confidence: ZoneConfidence,
    val reason: String
) {
    val endExclusive: Int get() = endLineIndex

    fun containsIndex(index: Int): Boolean = index in startLineIndex until endLineIndex

    fun sliceLines(lines: List<String>): List<String> {
        if (startLineIndex < 0 || startLineIndex >= lines.size) return emptyList()
        val end = endLineIndex.coerceIn(startLineIndex, lines.size)
        return lines.subList(startLineIndex, end)
    }
}

/**
 * 点線・空白・小計行などのレシート構造から明細ゾーンを検出する。
 * 店舗別キーワード除外よりゾーン境界を優先する。
 */
internal object ReceiptZoneDetector {

    val oozekiProductCodeLinePattern = Regex(
        """^(?:[ソンﾝゾン]?\s*井\s*[#＃]?\s*[0-9０-９]{4}|[ンソンﾝゾ]?[#＃]\s*[0-9０-９]{4}|井[0-9０-９]{4}|[#＃]\s*[0-9０-９]{4}|[0-9０-９]{4}\s+\S)"""
    )

    private val separatorCharPattern = Regex("""^[\-－—ー=＝_*・．.…‥\s]{4,}$""")
    private val separatorRunPattern = Regex("""^(.)\1{3,}$""")

    private val summaryKeywords = listOf(
        "小計", "外税額", "外税", "外8%", "外８%", "内8%", "内８%",
        "買上点数", "お買上点数", "電上点数", "賞上点数", "合計", "税率", "対象額", "税対象",
        "外税額", "内消費税", "消費税", "ICクレジット", "クレジット", "現金", "現計",
        "税込", "税合計", "小計+税", "小計＋税",
        "合言計", "合言十", "合言十税", "レジット", "売上票"
    )

    fun isOozekiDetailEndLine(line: String): Boolean {
        if (isSummaryStartLine(line)) return true
        return OcrLineHeuristics.isOozekiSummaryFooterLine(line)
    }

    fun countOozekiProductCodeLines(lines: List<String>): Int =
        lines.count { isOozekiProductCodeLine(it) }

    fun isSeparatorLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return true
        if (separatorCharPattern.matches(trimmed)) return true
        if (trimmed.length >= 4 && separatorRunPattern.matches(trimmed)) return true
        val symbolCount = trimmed.count { it in "-－—ー=＝_*・．.…‥" }
        return trimmed.length >= 5 && symbolCount.toDouble() / trimmed.length >= 0.7
    }

    fun isSummaryStartLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        if (isOozekiProductCodeLine(trimmed)) return false
        if (OcrLineHeuristics.isQuantityLine(trimmed)) return false
        if (OcrLineHeuristics.isTaxTargetFragmentLine(trimmed)) return true
        if (OcrLineHeuristics.isPurchasePointSummaryLine(trimmed)) return true
        if (summaryKeywords.any { keyword -> trimmed.contains(keyword) }) return true
        if (trimmed.contains("ポイント") && trimmed.contains("点")) return true
        return false
    }

    fun isOozekiProductCodeLine(line: String): Boolean {
        val normalized = OcrLineHeuristics.normalizeLine(line.trim())
        if (normalized.isBlank()) return false
        return oozekiProductCodeLinePattern.containsMatchIn(normalized)
    }

    fun isStarMarkProductLine(line: String): Boolean {
        val normalized = OcrLineHeuristics.normalizeLine(line.trim())
        if (normalized.isBlank()) return false
        return starMarkProductLinePattern.containsMatchIn(normalized)
    }

    private val starMarkProductLinePattern = Regex(
        """^[※＊]\s*[0-9０-９]{1,3}\s*\S.+?(?:[¥￥]\s*[0-9０-９]|\s+[0-9０-９]{2,4}\s*$)"""
    )

    private val keioPurchaseNoPattern = Regex(
        """(?:買|購)\s*No\s*[0-9０-９]+""",
        RegexOption.IGNORE_CASE
    )

    fun isKeioProductLine(line: String): Boolean {
        val normalized = OcrLineHeuristics.normalizeLine(line.trim())
        if (normalized.isBlank()) return false
        if (isStarMarkProductLine(line)) return true
        return keioProductLinePattern.matches(normalized)
    }

    private val keioProductLinePattern = Regex(
        """^(?:[※＊#＃]?\s*[0-9０-９]{1,3}\s*)?[^\d¥￥]{2,30}?\s+[¥￥]?\s*[0-9０-９,，]{2,5}\s*円?\s*$"""
    )

    private val daisoRegisterNoPattern = Regex(
        """レジ\s*No""",
        RegexOption.IGNORE_CASE
    )

    private val daisoProductLinePattern = Regex(
        """^.+?\s*[¥￥]?\s*[0-9０-９,，]{2,4}\s*(外|内|軽)?\s*$"""
    )

    fun matchesDaisoProductAmountPattern(line: String): Boolean {
        val normalized = OcrLineHeuristics.normalizeLine(line.trim())
        if (normalized.isBlank()) return false
        if (!daisoProductLinePattern.matches(normalized)) return false
        return OcrLineHeuristics.countJapaneseChars(
            normalized.replace(Regex("""[¥￥]?\s*[0-9,，.．]+(外|内|軽)?\s*$"""), "")
        ) >= 2
    }

    fun isDaisoProductLine(line: String): Boolean {
        val normalized = OcrLineHeuristics.normalizeLine(line.trim())
        if (normalized.isBlank()) return false
        if (isDaisoSummaryStartLine(normalized)) return false
        val compact = normalized.replace(" ", "").replace("　", "")
        if (compact.equals("DAISO", ignoreCase = true)) return false
        if (normalized.contains("検索") && normalized.contains("ダイソー")) return false
        if (OcrLineHeuristics.isKeioAdOrHeaderLine(normalized)) return false
        if (OcrLineHeuristics.daisoAdExcludeKeywords.any { keyword ->
                compact.contains(keyword, ignoreCase = true)
            } && !matchesDaisoProductAmountPattern(normalized)
        ) {
            return false
        }
        return matchesDaisoProductAmountPattern(normalized)
    }

    fun isDaisoSummaryStartLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        val normalized = OcrLineHeuristics.normalizeLine(trimmed)
        if (isSummaryStartLine(normalized) || isSummaryStartLine(trimmed)) return true
        if (normalized.contains("10%税抜対象額") || normalized.contains("10%税額")) return true
        if (normalized.contains("PayPay") || normalized.contains("ペイペイ")) return true
        if (normalized.contains("QRコード")) return true
        if (normalized.contains("お釣り")) return true
        if (normalized.contains("登録番号")) return true
        return false
    }

    private fun isDaisoReceiptTitleLine(line: String): Boolean {
        val compact = line.trim().replace(" ", "").replace("　", "")
        return compact.contains("領収証") &&
            (line.contains("＜") || line.contains("＞") || line.contains("<") || line.contains(">"))
    }

    fun detectDaisoDetailZone(lines: List<String>): DetailZone? {
        if (lines.isEmpty()) return null

        val registerIndex = lines.indices.firstOrNull { index ->
            val compact = lines[index].replace(" ", "").replace("　", "")
            daisoRegisterNoPattern.containsMatchIn(compact)
        }
        val receiptIndex = lines.indices.firstOrNull { index ->
            val compact = lines[index].replace(" ", "").replace("　", "")
            compact.contains("領収証") &&
                !isDaisoReceiptTitleLine(lines[index]) &&
                index > (registerIndex ?: -1)
        }

        var start = registerIndex?.plus(1) ?: receiptIndex?.plus(1) ?: -1
        if (start < 0) {
            start = lines.indices.firstOrNull { isDaisoProductLine(lines[it]) } ?: return null
        }

        val end = lines.indices.firstOrNull { index ->
            index > start && isDaisoSummaryStartLine(lines[index].trim())
        } ?: lines.size

        if (start < 0 || start >= end) return null

        val runLength = lines.subList(start, end).count { line ->
            isDaisoProductLine(line) ||
                OcrLineHeuristics.isDaisoProductNameOnlyLine(line, StoreHeuristics.daiso) ||
                OcrLineHeuristics.parseDaisoStandaloneAmount(line) != null ||
                ReceiptLineParser.parseDaisoProductLine(
                    line = line,
                    amountParser = OcrLineHeuristics::parseDaisoAmountToken,
                    profile = StoreHeuristics.daiso
                ) != null
        }
        val confidence = when {
            runLength >= 4 -> ZoneConfidence.HIGH
            runLength >= 2 -> ZoneConfidence.MEDIUM
            runLength >= 1 -> ZoneConfidence.LOW
            else -> ZoneConfidence.LOW
        }
        return DetailZone(
            startLineIndex = start,
            endLineIndex = end,
            confidence = confidence,
            reason = "ダイソー商品ゾーン"
        )
    }

    private val lawsonRegisterPattern = Regex(
        """レ[ジグシ]?\s*[:#：＃]|レ\s*[:#：＃]|レジ\s*[:#：＃]|レジ\s*[0-9０-９]|レジNo|レジNo\.|レシートNo|レシート番号""",
        RegexOption.IGNORE_CASE
    )

    fun isLawsonSummaryStartLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        val normalized = OcrLineHeuristics.normalizeLine(trimmed)
        if (isSummaryStartLine(normalized) || isSummaryStartLine(trimmed)) return true
        val compact = normalized.replace(" ", "").replace("　", "")
        if (compact.contains("合計") && !isLawsonProductLine(trimmed)) return true
        if (compact.contains("言士") || compact.contains("合言十") || compact.contains("合置十")) return true
        if (compact.contains("内消費税") || compact.contains("内消費税額") ||
            compact.contains("消費税等") || compact.contains("(内)消費税")
        ) {
            return true
        }
        if (compact.contains("8%対象") || compact.contains("8％対象") ||
            trimmed.startsWith("(8%対象") || compact.startsWith("(8%対象")
        ) {
            return true
        }
        if (compact.contains("点数")) return true
        if (compact.contains("軽印は軽減税率")) return true
        if (compact.contains("ポイント会員ID")) return true
        if (compact.contains("利用可能ポイント")) return true
        if (compact.contains("買上金額")) return true
        if (compact.contains("クレジット取扱合計") || compact.contains("クレジット売上")) return true
        if (compact.contains("CLVISA") || compact.contains("CL VISA")) return true
        if (compact.contains("会員No") || compact.contains("会員NO")) return true
        if (compact.contains("お取扱日")) return true
        if (compact.contains("支払方法")) return true
        if (compact.contains("承認番号")) return true
        if (compact.contains("処理通番")) return true
        if (compact.contains("買上ポイント")) return true
        if (compact.equals("AID", ignoreCase = true) || compact.startsWith("AID")) return true
        return false
    }

    fun isLawsonProductLine(line: String): Boolean {
        val normalized = OcrLineHeuristics.normalizeLine(line.trim())
        if (normalized.isBlank()) return false
        if (isLawsonSummaryStartLine(normalized)) return false
        if (OcrLineHeuristics.isLawsonNonProductLine(normalized)) return false
        return OcrLineHeuristics.matchesLawsonProductAmountPattern(normalized) ||
            OcrLineHeuristics.splitLawsonItemLine(normalized, StoreHeuristics.lawson) != null
    }

    fun detectLawsonDetailZone(lines: List<String>): DetailZone? {
        if (lines.isEmpty()) return null

        val registerIndex = lines.indices.firstOrNull { index ->
            lawsonRegisterPattern.containsMatchIn(lines[index])
        }
        val customerCopyIndex = lines.indices.firstOrNull { index ->
            lines[index].replace(" ", "").contains("お客様控え")
        }

        var start = when {
            customerCopyIndex != null -> customerCopyIndex + 1
            registerIndex != null -> registerIndex + 1
            else -> -1
        }

        if (start >= 0) {
            while (start < lines.size && shouldSkipLawsonZoneStartLine(lines[start].trim())) {
                start++
            }
        }

        if (start < 0) {
            start = lines.indices.firstOrNull { isLawsonProductLine(lines[it]) } ?: return null
        }

        val end = lines.indices.firstOrNull { index ->
            index > start && isLawsonSummaryStartLine(lines[index].trim())
        } ?: lines.size

        if (start < 0 || start >= end) return null

        val runLength = lines.subList(start, end).count { line ->
            isLawsonProductLine(line)
        }
        val confidence = when {
            runLength >= 3 -> ZoneConfidence.HIGH
            runLength >= 2 -> ZoneConfidence.MEDIUM
            runLength >= 1 -> ZoneConfidence.LOW
            else -> ZoneConfidence.LOW
        }
        return DetailZone(
            startLineIndex = start,
            endLineIndex = end,
            confidence = confidence,
            reason = "ローソン商品ゾーン"
        )
    }

    private fun shouldSkipLawsonZoneStartLine(line: String): Boolean {
        if (line.isBlank()) return true
        if (line.contains("お客様控え")) return true
        if (OcrLineHeuristics.isLawsonExcludedStoreLine(line)) return true
        if (OcrLineHeuristics.isLawsonAddressLine(line)) return true
        if (OcrLineHeuristics.isLawsonStaffLine(line)) return true
        if (OcrLineHeuristics.isLawsonRegisterLine(line)) return true
        return false
    }

    fun isMatsumotoProductLine(line: String): Boolean = OcrLineHeuristics.isMatsumotoProductLine(line)

    fun detectMatsumotoDetailZone(lines: List<String>): DetailZone? {
        if (lines.isEmpty()) return null

        val start = lines.indices.firstOrNull { index ->
            isMatsumotoProductLine(lines[index])
        } ?: return null

        var end = lines.size
        for (index in start until lines.size) {
            if (isMatsumotoDetailEndLine(lines[index])) {
                end = index
                break
            }
        }
        if (end <= start) return null

        return DetailZone(
            startLineIndex = start,
            endLineIndex = end,
            confidence = ZoneConfidence.HIGH,
            reason = "マツモトキヨシ商品行"
        )
    }

    private fun isMatsumotoDetailEndLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        if (isMatsumotoProductLine(trimmed)) return false
        if (Regex("""小計\s*\d+点""").containsMatchIn(trimmed.replace(" ", ""))) return true
        if (trimmed.startsWith("小計") && trimmed.contains("点")) return true
        if (trimmed.contains("合計") && !isMatsumotoProductLine(trimmed)) return true
        return false
    }

    fun detectKeioDetailZone(lines: List<String>): DetailZone? {
        if (lines.isEmpty()) return null

        var start = lines.indices.firstOrNull { index ->
            val line = lines[index]
            val compact = line.replace(" ", "").replace("　", "")
            keioPurchaseNoPattern.containsMatchIn(line) ||
                compact.contains("買No", ignoreCase = true) ||
                compact.contains("購No", ignoreCase = true)
        }?.plus(1) ?: -1

        if (start < 0) {
            start = lines.indices.firstOrNull { index ->
                isKeioProductLine(lines[index]) || isStarMarkProductLine(lines[index])
            } ?: return null
        }
        if (start >= lines.size) return null

        var end = lines.size
        for (index in start until lines.size) {
            if (isKeioDetailEndLine(lines[index])) {
                end = index
                break
            }
        }
        if (start >= end) return null

        return DetailZone(
            startLineIndex = start,
            endLineIndex = end,
            confidence = ZoneConfidence.HIGH,
            reason = "京王ストア買上No以降"
        )
    }

    private fun isKeioDetailEndLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        if (isStarMarkProductLine(trimmed) || isKeioProductLine(trimmed)) return false
        return isSummaryStartLine(trimmed)
    }

    fun isLikelyDetailStartLine(
        line: String,
        profile: StoreHeuristics.StoreProfile?
    ): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        if (isSeparatorLine(trimmed)) return false
        if (isSummaryStartLine(trimmed)) return false
        if (OcrLineHeuristics.isReceiptMetadataLine(trimmed)) return false
        if (OcrLineHeuristics.isUrlFragment(trimmed)) return false
        if (isStoreBranchLine(trimmed)) return false

        if (StoreHeuristics.isOozeki(profile)) {
            return isOozekiProductCodeLine(trimmed) || isLikelyOozekiProductBody(trimmed, profile)
        }

        if (isStarMarkProductLine(trimmed)) return true
        if (StoreHeuristics.isKeioStore(profile) && isKeioProductLine(trimmed)) return true

        if (containsYenAmount(trimmed)) return true
        if (OcrLineHeuristics.isCodeOnlyLine(trimmed) != null) return true
        if (ReceiptLineParser.parse(trimmed, OcrLineHeuristics::parseYenToken, profile) != null) {
            return true
        }
        val name = OcrLineHeuristics.cleanProductName(trimmed, profile)
        return OcrLineHeuristics.isValidProductName(name, allowStoreBrandInName = false)
    }

    fun isLikelyDetailLine(
        line: String,
        profile: StoreHeuristics.StoreProfile?
    ): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        if (isSeparatorLine(trimmed)) return false
        if (isSummaryStartLine(trimmed)) return false
        if (isStoreBranchLine(trimmed)) return false
        if (OcrLineHeuristics.isQuantityLine(trimmed)) return true
        if (isLikelyDetailStartLine(trimmed, profile)) return true
        if (isOrphanItemAmountLine(trimmed)) return true
        if (OcrLineHeuristics.isCodeOnlyLine(trimmed) != null) return true
        val name = OcrLineHeuristics.cleanProductName(trimmed, profile)
        if (OcrLineHeuristics.isKnownShortFoodName(name)) return true
        if (OcrLineHeuristics.countJapaneseChars(name) >= 2 &&
            !OcrLineHeuristics.isReceiptMetadataLine(trimmed)
        ) {
            return OcrLineHeuristics.isRecoverableProductName(trimmed, name) ||
                OcrLineHeuristics.isValidProductName(name, allowStoreBrandInName = isOozekiProductCodeLine(trimmed))
        }
        return false
    }

    fun isWithinDetailZone(index: Int, zone: DetailZone?): Boolean {
        if (zone == null) return true
        return zone.containsIndex(index)
    }

    fun exclusionReasonOutsideZone(index: Int, zone: DetailZone?): String? {
        if (zone == null) return null
        if (index < zone.startLineIndex) return "明細ゾーン外（開始より前）"
        if (index >= zone.endLineIndex) return "明細ゾーン外（集計・支払い欄）"
        return null
    }

    fun isRestaurantTableHeaderLine(line: String): Boolean {
        val compact = line.trim().replace(" ", "").replace("　", "")
        return compact.contains("注文内容") &&
            compact.contains("単価") &&
            compact.contains("金額") &&
            (compact.contains("数") || compact.contains("数量"))
    }

    fun isRestaurantTableHeaderCombined(text: String): Boolean {
        val compact = text.replace(" ", "").replace("　", "")
        return compact.contains("注文内容") &&
            compact.contains("単価") &&
            compact.contains("金額")
    }

    fun isRestaurantHeaderFragment(line: String): Boolean {
        val compact = line.trim().replace(" ", "").replace("　", "")
        if (compact.isBlank()) return false
        if (OcrLineHeuristics.isRestaurantTitleOrHeaderLine(line)) return true
        if (compact in setOf("注文内容", "単価", "数", "金額", "単価数数", "数数")) return true
        if (Regex("""^単価.*数.*金""").containsMatchIn(compact)) return true
        return compact.length <= 8 && (compact.contains("単価") || compact == "金額" || compact == "数")
    }

    fun isRestaurantTableHeaderPresent(lines: List<String>): Boolean {
        if (lines.any { isRestaurantTableHeaderLine(it) }) return true
        for (index in lines.indices) {
            val window = lines.subList(index, (index + 4).coerceAtMost(lines.size)).joinToString(" ")
            if (isRestaurantTableHeaderCombined(window)) return true
        }
        return false
    }

    fun findRestaurantTableStartIndex(lines: List<String>): Int {
        for (index in lines.indices) {
            if (isRestaurantTableHeaderLine(lines[index])) return index + 1
            val windowEnd = (index + 4).coerceAtMost(lines.size)
            if (isRestaurantTableHeaderCombined(lines.subList(index, windowEnd).joinToString(" "))) {
                var cursor = index
                while (cursor < lines.size && isRestaurantHeaderFragment(lines[cursor])) {
                    cursor++
                }
                return cursor
            }
        }

        val accountingIndex = lines.indexOfFirst { it.contains("会計明") }
        if (accountingIndex >= 0) {
            for (index in accountingIndex + 1 until lines.size) {
                val line = lines[index].trim()
                if (isRestaurantHeaderFragment(line) || OcrLineHeuristics.isRestaurantMetadataLine(line)) continue
                if (OcrLineHeuristics.isValidRestaurantProductName(
                        OcrLineHeuristics.cleanProductName(line, StoreHeuristics.restaurant)
                    )
                ) {
                    return index
                }
            }
        }
        return -1
    }

    fun isRestaurantDetailEndLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        if (trimmed.contains("合計") && (trimmed.contains("税込") || trimmed.contains("消費税"))) return true
        if (trimmed.contains("内税")) return true
        if (trimmed.contains("お預かり") || trimmed.contains("お預り")) return true
        if (trimmed.contains("お釣り")) return true
        if (trimmed.contains("登録番号")) return true
        if (trimmed.contains("TEL")) return true
        if (OcrLineHeuristics.isRestaurantFooterMetadataLine(trimmed)) return true
        if (Regex("""^\d{15,}$""").matches(trimmed.replace(" ", ""))) return true
        return false
    }

    fun detectRestaurantTableZone(lines: List<String>): DetailZone? {
        val start = findRestaurantTableStartIndex(lines)
        if (start < 0) return null

        var end = lines.size
        for (index in start until lines.size) {
            if (isRestaurantDetailEndLine(lines[index])) {
                end = index
                break
            }
        }
        if (start >= end) return null

        val rowCount = lines.subList(start, end).count { line ->
            RestaurantTableLineItemExtractor.parseTableRow(line) != null ||
                OcrLineHeuristics.isValidRestaurantProductName(
                    OcrLineHeuristics.cleanProductName(line.trim(), StoreHeuristics.restaurant)
                )
        }
        val confidence = when {
            rowCount >= 5 -> ZoneConfidence.HIGH
            rowCount >= 2 -> ZoneConfidence.MEDIUM
            else -> ZoneConfidence.LOW
        }
        return DetailZone(
            startLineIndex = start,
            endLineIndex = end,
            confidence = confidence,
            reason = "飲食店表ヘッダー直後"
        )
    }

    fun detectDetailZone(
        lines: List<String>,
        profile: StoreHeuristics.StoreProfile? = null,
        productStartHint: Int? = null
    ): DetailZone? {
        if (StoreHeuristics.isRestaurant(profile)) {
            detectRestaurantTableZone(lines)?.let { return it }
        }
        if (StoreHeuristics.isMatsumotoKiyoshi(profile)) {
            detectMatsumotoDetailZone(lines)?.let { return it }
        }
        if (StoreHeuristics.isKeioStore(profile)) {
            detectKeioDetailZone(lines)?.let { return it }
        }
        if (StoreHeuristics.isDaiso(profile)) {
            detectDaisoDetailZone(lines)?.let { return it }
        }
        if (StoreHeuristics.isLawson(profile)) {
            detectLawsonDetailZone(lines)?.let { return it }
        }
        if (lines.isEmpty()) return null

        val endExclusive = findDetailEndIndex(lines, profile)
        if (endExclusive <= 0) return null

        val codeStart = if (StoreHeuristics.isOozeki(profile)) {
            lines.indices.firstOrNull { index ->
                index < endExclusive && isOozekiProductCodeLine(lines[index])
            } ?: -1
        } else {
            -1
        }
        val starMarkStart = lines.indices.firstOrNull { index ->
            index < endExclusive && isStarMarkProductLine(lines[index])
        } ?: -1

        val hintedStart = productStartHint?.takeIf { hint ->
            hint in 0 until endExclusive &&
                !(StoreHeuristics.isOozeki(profile) && codeStart >= 0 && hint < codeStart)
        }
        val separatorStart = findStartAfterSeparator(lines, endExclusive, profile)
        val runStart = findLongestDetailRunStart(lines, endExclusive, profile)

        val candidates = listOfNotNull(
            starMarkStart.takeIf { it >= 0 }?.let { it to "※付き商品行" },
            hintedStart?.let { it to "商品行ヒント" },
            separatorStart?.let { it to "区切り線後の明細開始" },
            runStart?.let { it.first to it.second },
            codeStart.takeIf { it >= 0 }?.let { it to "商品コード行" }
        )

        val chosen = candidates.minByOrNull { it.first } ?: return null
        val start = chosen.first
        if (start < 0 || start >= endExclusive) return null

        val runLength = countDetailRun(lines, start, endExclusive, profile)
        val confidence = when {
            runLength >= 5 && (separatorStart != null || codeStart >= 0) -> ZoneConfidence.HIGH
            runLength >= 3 -> ZoneConfidence.MEDIUM
            runLength >= 1 && (starMarkStart >= 0 || ReceiptLineParser.parse(
                lines[start],
                OcrLineHeuristics::parseYenToken,
                profile
            ) != null) -> ZoneConfidence.MEDIUM
            else -> ZoneConfidence.LOW
        }

        return DetailZone(
            startLineIndex = start,
            endLineIndex = endExclusive,
            confidence = confidence,
            reason = chosen.second
        )
    }

    fun computeProductStartHint(
        lines: List<String>,
        preliminaryEntries: List<Pair<Int, String>>,
        profile: StoreHeuristics.StoreProfile?
    ): Int? {
        if (StoreHeuristics.isOozeki(profile)) {
            lines.indices.firstOrNull { isOozekiProductCodeLine(lines[it]) }?.let { return it }
        }

        val scanStart = preliminaryEntries
            .filter { (index, name) ->
                val line = lines.getOrNull(index).orEmpty()
                isLikelyDetailStartLine(line, profile) ||
                    (isLikelyDetailLine(line, profile) && !name.endsWith("店"))
            }
            .minOfOrNull { it.first }
        return scanStart
    }

    private fun findDetailEndIndex(
        lines: List<String>,
        profile: StoreHeuristics.StoreProfile?
    ): Int {
        if (StoreHeuristics.isOozeki(profile)) {
            val start = lines.indexOfFirst { isOozekiProductCodeLine(it) }.coerceAtLeast(0)
            for (index in start until lines.size) {
                if (isOozekiDetailEndLine(lines[index])) {
                    return index.coerceAtLeast(1)
                }
            }
        }

        val tailStart = (lines.size * 0.35).toInt().coerceAtLeast(0)
        val tailSummaryIndex = findTailSummaryIndex(lines, tailStart)
        var summaryIndex = tailSummaryIndex

        if (summaryIndex < 0) {
            summaryIndex = lines.indexOfLast { line ->
                val trimmed = line.trim()
                trimmed == "小計" ||
                    trimmed.contains("お買上点数") ||
                    trimmed.contains("買上点数") ||
                    (trimmed.contains("合計") && !trimmed.contains("軽") && trimmed.length <= 10)
            }.takeIf { it >= 0 } ?: lines.size
        }

        val lastDetailIndex = lines.indices
            .filter { index ->
                index < lines.size &&
                    !isOrphanItemAmountLine(lines[index]) &&
                    isLikelyDetailLine(lines[index], profile)
            }
            .maxOrNull() ?: -1

        var end = summaryIndex
        if (!StoreHeuristics.isOozeki(profile) &&
            lastDetailIndex >= 0 &&
            lastDetailIndex >= summaryIndex
        ) {
            end = (lastDetailIndex + 1).coerceAtMost(lines.size)
        }

        if (tailSummaryIndex >= 0 && !StoreHeuristics.isOozeki(profile)) {
            end = if (lastDetailIndex > tailSummaryIndex) {
                (lastDetailIndex + 1).coerceAtMost(lines.size)
            } else {
                end.coerceAtMost(tailSummaryIndex)
            }
        }

        var cursor = end - 1
        while (cursor >= 0 && isSeparatorLine(lines[cursor])) {
            end = cursor
            cursor--
        }
        return end.coerceAtLeast(1).coerceAtMost(lines.size)
    }

    private fun isStrongSummaryLine(line: String): Boolean {
        val trimmed = line.trim()
        return trimmed == "小計" ||
            trimmed.contains("お買上点数") ||
            trimmed.contains("買上点数") ||
            trimmed.contains("外税額") ||
            OcrLineHeuristics.isTotalMisreadLine(trimmed) ||
            (trimmed.contains("合計") && !trimmed.contains("軽") && trimmed.length <= 10)
    }

    private fun hasSummaryAmountAhead(lines: List<String>, labelIndex: Int): Boolean {
        for (offset in 1..5) {
            val next = lines.getOrNull(labelIndex + offset)?.trim().orEmpty()
            if (next.isBlank() || isSeparatorLine(next)) continue
            if (next.startsWith("¥") || next.startsWith("￥")) return true
            val amount = OcrLineHeuristics.parseLineAmount(next, allowBareNumber = true)
            if (amount != null && amount >= 100) return true
        }
        return false
    }

    private fun findTailSummaryIndex(lines: List<String>, tailStart: Int): Int {
        for (index in tailStart until lines.size) {
            if (!isSummaryStartLine(lines[index])) continue
            if (isStrongSummaryLine(lines[index]) || hasSummaryAmountAhead(lines, index)) {
                return index
            }
        }
        return -1
    }

    private fun findStartAfterSeparator(
        lines: List<String>,
        endExclusive: Int,
        profile: StoreHeuristics.StoreProfile?
    ): Int? {
        for (index in 0 until endExclusive - 1) {
            if (!isSeparatorLine(lines[index])) continue
            val next = nextNonSeparatorIndex(lines, index + 1, endExclusive) ?: continue
            if (isLikelyDetailStartLine(lines[next], profile) && countDetailRun(lines, next, endExclusive, profile) >= 2) {
                return next
            }
        }
        return null
    }

    private fun findLongestDetailRunStart(
        lines: List<String>,
        endExclusive: Int,
        profile: StoreHeuristics.StoreProfile?
    ): Pair<Int, String>? {
        var bestStart = -1
        var bestLength = 0
        var index = 0
        while (index < endExclusive) {
            if (!isLikelyDetailStartLine(lines[index], profile)) {
                index++
                continue
            }
            val length = countDetailRun(lines, index, endExclusive, profile)
            if (length > bestLength) {
                bestLength = length
                bestStart = index
            }
            index++
        }
        if (bestStart < 0 || bestLength < 2) {
            val singleStarMark = lines.indices.firstOrNull { index ->
                index < endExclusive && isStarMarkProductLine(lines[index])
            }
            if (singleStarMark != null) {
                return singleStarMark to "※付き商品行"
            }
            return null
        }
        return bestStart to "明細行連続(${bestLength}行)"
    }

    private fun countDetailRun(
        lines: List<String>,
        start: Int,
        endExclusive: Int,
        profile: StoreHeuristics.StoreProfile?
    ): Int {
        var count = 0
        for (index in start until endExclusive) {
            if (isSummaryStartLine(lines[index])) break
            if (isSeparatorLine(lines[index])) break
            if (isLikelyDetailLine(lines[index], profile)) {
                count++
            } else if (count > 0) {
                break
            }
        }
        return count
    }

    private fun nextNonSeparatorIndex(
        lines: List<String>,
        start: Int,
        endExclusive: Int
    ): Int? {
        for (index in start until endExclusive) {
            if (!isSeparatorLine(lines[index])) return index
        }
        return null
    }

    private fun isStoreBranchLine(line: String): Boolean {
        val trimmed = line.trim()
        return trimmed.endsWith("店") &&
            trimmed.length <= 10 &&
            !isOozekiProductCodeLine(trimmed)
    }

    private fun isLikelyOozekiProductBody(
        line: String,
        profile: StoreHeuristics.StoreProfile?
    ): Boolean {
        if (isStoreBranchLine(line)) return false
        val name = OcrLineHeuristics.cleanProductName(line, profile)
        return OcrLineHeuristics.isValidProductName(name, allowStoreBrandInName = true)
    }

    private fun containsYenAmount(line: String): Boolean =
        OcrLineHeuristics.yenInLinePattern.matcher(line).find()

    private fun isOrphanItemAmountLine(line: String): Boolean {
        val trimmed = line.trim()
        if (OcrLineHeuristics.isQuantityLine(trimmed)) return false
        val normalized = OcrLineHeuristics.normalizeLine(trimmed)
        if (!Regex("""^[¥￥*＊]?\s*[0-9０-９,，]+\s*円?\s*$""").matches(normalized)) return false
        val amount = OcrLineHeuristics.parseYenToken(normalized) ?: return false
        return amount in 1..999 && amount != 209 && amount != 6
    }
}
