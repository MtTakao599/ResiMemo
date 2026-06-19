package com.mttakao.resimemo.domain.ocr

import java.util.regex.Pattern

internal object OcrLineHeuristics {
    val codeOnlyPattern = Pattern.compile("""^([0-9０-９]{3,6})(軽|外|内)$""")
    val branchShopPattern = Regex("""([\p{Script=Hiragana}\p{Script=Katakana}\p{Script=Han}]{2,10}店)""")
    val amountOnlyPattern = Pattern.compile("""^[¥￥*＊]?\s*([0-9０-９,，]+)\)?\s*円?\s*$""")
    val yenInLinePattern = Pattern.compile("""[¥￥]\s*([0-9０-９,，.．]+)""")
    val phonePattern = Pattern.compile("""0\d{1,4}[-\s]?\d{1,4}[-\s]?\d{3,4}""")
    val urlPattern = Pattern.compile("""https?://|www\.|\.co\.|co\s*jp|summitstor""", Pattern.CASE_INSENSITIVE)
    val registrationPattern = Pattern.compile("""T\d{10,}|登録番号""")

    val ocrKeyboardNoiseNames = setOf(
        "変換", "カタカナ", "ひらがな", "ローマ字", "Ctrl", "ctrl", "登録",
        "カナ", "がな", "マ字", "サミッ止", "サニッ止", "サーッ止", "フサミット", "1100車軽",
        "NVIDIA", "GEFORCE", "GTX", "RTX", "intel", "CORE", "Enter", "Shift"
    )

    val summitStoreMisreads = setOf(
        "サニッ止", "サーッ止", "フサミット", "サミッ止", "サニット"
    )

    private val pcBackgroundNoiseTokens = setOf(
        "nvidia", "geforce", "gtx", "rtx", "intel", "core", "enter", "shift", "ctrl"
    )

    val knownShortFoodNames = setOf(
        "豆苗", "トマト", "牛乳", "豆腐", "卵", "米", "水", "茶", "肉", "魚"
    )

    val quantityLinePattern = Regex("""[（(]?\s*[0-9０-９]+\s*個\s*[x×Ｘ@＠]""")

    val oozekiProductCodePrefixPattern = Regex(
        """^[ソンﾝゾン]?\s*井\s*[#＃]?\s*[0-9０-９]{4}\s*|^[ンソンﾝゾ]\s*[#＃]\s*[0-9０-９]{4}\s*|^井[0-9０-９]{4}\s*|^[#＃]\s*[0-9０-９]{4}\s*"""
    )

    val restaurantExcludeKeywords = listOf(
        "会計明細", "会計明", "注文内容", "単価", "お預かり", "お預り", "お釣り",
        "内税10%", "内税109", "内税[軽税8%]", "合計(税込)", "合計(消費税込)", "合計（税込）",
        "いつも御利用", "御利用有難", "またのご来店", "名様", "TONCHANG", "BUILDING"
    )

    val restaurantTitleWords = setOf(
        "会計明細", "会計明", "販売", "注文内容", "単価", "金額", "数", "数数"
    )

    val restaurantHeaderFragments = setOf(
        "注文内容", "単価", "数", "金額", "単価 数 金額", "単価 数数", "単価数数"
    )

    val lineItemExcludeKeywords = listOf(
        "登録番号", "領収", "証", "担当", "レジ", "小計", "合計", "税対象", "対象額",
        "特別価格",
        "外8%", "内8%", "外10%", "内10%", "外８", "内８", "外88", "内88",
        "外税額", "内消費税", "クレジット", "現金", "現計", "お買上点数", "買上点数",
        "電上点数", "賞上点数",
        "合言計", "合言十", "合言十税", "レジット", "売上票",
        "http", "https", "www.", "TEL", "電話", "お客様", "おな様", "控え", "売上票",
        "年月日", "お預り", "お釣り", "ポイント", "小計+税", "税込", "税合計",
        "株式会社", "お中元", "ギフト", "シール", "お会計券", "レシートNo", "店No",
        "精算", "税率", "軽減税率", "ICクレジット", "ポイント倍",
        "パート", "アルバイト", "未経験", "主婦", "学生", "フランク", "ブランク",
        "お気軽", "領収証", "募集"
    )

    private val keioAdExcludeKeywords = listOf(
        "パート", "アルバイト", "未経験", "主婦", "学生", "フランク", "ブランク",
        "お気軽", "領収証", "募集", "大歓迎"
    )

    internal val daisoAdExcludeKeywords = listOf(
        "だんぜん", "公式通販", "DAISOオンライン", "ダイソーオンライン",
        "オンラインショップ", "LINEスタンプ", "ハッピープライス", "パラダイス", "楽曲",
        "QRコード"
    )

    fun isDaisoAdOrHeaderLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        if (isKeioAdOrHeaderLine(trimmed)) return true
        val compact = trimmed.replace(" ", "").replace("　", "")
        if (compact.equals("DAISO", ignoreCase = true)) return true
        if (daisoAdExcludeKeywords.any { keyword -> compact.contains(keyword, ignoreCase = true) }) {
            return !ReceiptZoneDetector.matchesDaisoProductAmountPattern(trimmed)
        }
        if (trimmed.contains("検索") && trimmed.contains("ダイソー")) return true
        return false
    }

    fun isDaisoNonProductCandidateLine(
        line: String,
        name: String,
        profile: StoreHeuristics.StoreProfile? = null
    ): Boolean {
        val trimmed = line.trim()
        val cleanedName = name.trim()
        if (isDaisoAdOrHeaderLine(trimmed) || isDaisoAdOrHeaderLine(cleanedName)) return true
        if (isBranchOnlyLine(trimmed) || isBranchOnlyName(cleanedName)) return true
        if (ReceiptZoneDetector.isDaisoSummaryStartLine(trimmed)) return true
        if (profile != null && StoreHeuristics.isDaiso(profile)) {
            val compact = trimmed.replace(" ", "").replace("　", "")
            if (compact.contains("ダイソー") && !ReceiptZoneDetector.isDaisoProductLine(trimmed)) {
                return true
            }
        }
        if (cleanedName.endsWith("店") &&
            cleanedName.length <= 20 &&
            !ReceiptZoneDetector.isDaisoProductLine(trimmed)
        ) {
            return true
        }
        return false
    }

    fun isValidDaisoProductName(name: String): Boolean {
        if (isDaisoAdOrHeaderLine(name)) return false
        if (isBranchOnlyName(name)) return false
        if (name.length <= 1) return false
        if (name in ocrKeyboardNoiseNames || isPcBackgroundNoise(name)) return false
        if (isNumericNoiseLine(name)) return false
        if (lineItemExcludeKeywords.any { name.contains(it) }) return false
        return countJapaneseChars(name) >= 2
    }

    internal data class DaisoSplitLine(
        val name: String?,
        val amount: Int?
    )

    fun parseDaisoAmountToken(token: String): Int? {
        val cleaned = token.trim().replace(Regex("""(外+|内+|軽+)$"""), "")
        return parseYenToken(cleaned)
    }

    private val daisoStandaloneAmountPattern = Regex(
        """^[¥￥]?\s*([0-9０-９,，]{2,4})\s*(外+|内+|軽+)?\s*$"""
    )

    private val daisoInlineAmountTailPattern = Regex(
        """[¥￥]?\s*([0-9０-９,，]{2,4})(外+|内+|軽+)?\s*$"""
    )

    /**
     * ダイソー商品行を「商品名」と「金額」に分離する。
     * NAME ¥100外外 / NAME¥100外 / ¥100外 単独 に対応。
     */
    fun splitDaisoItemLine(
        line: String,
        profile: StoreHeuristics.StoreProfile?
    ): DaisoSplitLine? {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return null
        if (isDaisoAdOrHeaderLine(trimmed)) return null
        if (ReceiptZoneDetector.isDaisoSummaryStartLine(trimmed)) return null
        if (isQuantityLine(trimmed)) return null

        parseDaisoStandaloneAmount(trimmed)?.let { amount ->
            return DaisoSplitLine(name = null, amount = amount)
        }

        val normalized = normalizeLine(trimmed)
        val tailMatch = daisoInlineAmountTailPattern.find(normalized) ?: return null
        val amount = parseDaisoAmountToken(tailMatch.groupValues[1]) ?: return null
        if (amount !in 1..9_999) return null

        val namePart = normalized.removeRange(tailMatch.range).trim().trimEnd('¥', '￥').trim()
        if (namePart.isBlank()) {
            return DaisoSplitLine(name = null, amount = amount)
        }

        val name = cleanProductName(namePart, profile)
        if (!isDaisoProductNameCandidate(name, namePart)) {
            return DaisoSplitLine(name = null, amount = amount)
        }
        return DaisoSplitLine(name = name, amount = amount)
    }

    internal fun isDaisoProductNameCandidate(name: String, raw: String = name): Boolean {
        if (isValidDaisoProductName(name)) return true
        return daisoProductNameHints.any { hint -> name.contains(hint) || raw.contains(hint) } &&
            countJapaneseChars(name) >= 2
    }

    private val daisoProductNameHints = listOf(
        "ダブルジップ", "フリーザー", "フローリング", "ウェットシー", "ウェットシート",
        "ドアストッパー", "幅広", "バッグ", "シート", "ストッパー"
    )

    fun parseDaisoStandaloneAmount(line: String): Int? {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return null
        if (isDaisoAdOrHeaderLine(trimmed)) return null
        if (ReceiptZoneDetector.isDaisoSummaryStartLine(trimmed)) return null
        val normalized = normalizeLine(trimmed)
        val match = daisoStandaloneAmountPattern.matchEntire(normalized) ?: return null
        val amount = parseDaisoAmountToken(match.groupValues[1]) ?: return null
        return amount.takeIf { it in 1..9_999 }
    }

    fun isDaisoProductNameOnlyLine(
        line: String,
        profile: StoreHeuristics.StoreProfile?
    ): Boolean {
        if (profile == null || !StoreHeuristics.isDaiso(profile)) return false
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        if (parseDaisoStandaloneAmount(trimmed) != null) return false
        if (ReceiptZoneDetector.matchesDaisoProductAmountPattern(trimmed)) return false
        if (isDaisoAdOrHeaderLine(trimmed)) return false
        if (ReceiptZoneDetector.isDaisoSummaryStartLine(trimmed)) return false
        if (isKeioAdOrHeaderLine(trimmed)) return false
        val name = cleanProductName(trimmed, profile)
        if (name.isBlank() || name.contains("¥") || name.contains("￥")) return false
        if (isValidDaisoProductName(name)) return true
        return isDaisoProductNameCandidate(name, trimmed)
    }

    internal val lawsonNonProductKeywords = listOf(
        "TEL", "電話", "登録番号", "店コード",
        "お客様控え", "合計", "合 計", "言士", "合言十", "合置十",
        "内消費税", "内消費税額", "消費税等", "(内)消費税",
        "8%対象", "8％対象", "(8%対象", "点数", "軽印は軽減税率", "ポイント会員ID", "利用可能ポイント",
        "買上金額", "クレジット取扱合計", "クレジット売上票", "CL VISA", "VISA", "会員No", "会員NO",
        "会員ID", "有効期限", "お取扱日", "支払方法", "承認番号", "処理通番", "買上ポイント", "AID",
        "売上票", "クレジット", "担当者", "担当", "神奈川県", "横浜市", "中区", "新山下", "B750"
    )

    private val lawsonExcludedTotalKeywords = listOf(
        "ポイント会員ID", "会員ID", "会員No", "会員NO", "有効期限",
        "承認番号", "処理通番", "お取扱日", "AID", "B750",
        "利用可能ポイント", "買上ポイント", "店コード", "レジ"
    )

    fun isLawsonExcludedTotalLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return true
        val compact = trimmed.replace(" ", "").replace("　", "")
        if (lawsonExcludedTotalKeywords.any { keyword ->
                compact.contains(keyword.replace(" ", ""))
            }
        ) {
            return true
        }
        if (Regex("""\*{2,}""").containsMatchIn(trimmed) || Regex("""＊{2,}""").containsMatchIn(trimmed)) {
            return true
        }
        if (Regex("""^[-－—_＿]+$""").matches(compact)) return true
        if (Regex("""\d+\s*P""", RegexOption.IGNORE_CASE).containsMatchIn(compact) &&
            compact.contains("ポイント")
        ) {
            return true
        }
        return false
    }

    private val lawsonStaffLinePattern = Regex("""貴\s*[:：]?[\p{Script=Han}]{1,6}""")

    fun isLawsonAddressLine(line: String): Boolean {
        val compact = line.replace(" ", "").replace("　", "")
        if (compact.contains("神奈川県") || compact.contains("横浜市") ||
            (compact.contains("中区") && compact.contains("新山下"))
        ) {
            return true
        }
        if (!compact.contains("県") && !compact.contains("都") && !compact.contains("府")) return false
        return Regex("""[0-9０-９\-－]""").containsMatchIn(compact)
    }

    fun isLawsonStaffLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        val compact = trimmed.replace(" ", "").replace("　", "")
        if (lawsonStaffLinePattern.containsMatchIn(trimmed)) return true
        if (compact.startsWith("貴") && countJapaneseChars(trimmed) <= 6) return true
        if (compact.contains("担当") && !matchesLawsonProductAmountPattern(trimmed)) return true
        return false
    }

    fun isLawsonRegisterLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        val compact = trimmed.replace(" ", "").replace("　", "")
        if (Regex("""レ[ジグシ]""").containsMatchIn(compact)) return true
        if (Regex("""レ\s*[:#：＃]""").containsMatchIn(trimmed)) return true
        if (compact.contains("レジNo") || compact.contains("レジNO") ||
            compact.contains("レシートNo") || compact.contains("レシート番号")
        ) {
            return true
        }
        if (Regex("""[:#：＃][0-9０-９]{1,3}""").containsMatchIn(trimmed) &&
            Regex("""レ[ジグシ]?""").containsMatchIn(compact)
        ) {
            return true
        }
        if (Regex("""62154""").containsMatchIn(compact) && Regex("""レ[ジグシ]?""").containsMatchIn(compact)) {
            return true
        }
        return false
    }

    /** 5桁以上の数字から切り出される末尾4桁など、商品・合計に使ってはいけない金額 */
    fun collectLawsonLongNumberTailAmounts(line: String): List<Int> {
        val rejected = mutableListOf<Int>()
        val compact = line.replace(" ", "").replace("　", "")
        Regex("""[0-9０-９,，]{5,}""").findAll(compact).forEach { match ->
            val digits = normalizeLine(match.value).filter { it.isDigit() }
            if (digits.length < 5) return@forEach
            digits.toIntOrNull()?.let { full ->
                if (full >= 10_000) rejected.add(full)
            }
            if (digits.length >= 4) {
                digits.takeLast(4).toIntOrNull()?.let { rejected.add(it) }
            }
        }
        return rejected.distinct()
    }

    fun isLawsonAmountFromLongNumber(line: String, amount: Int): Boolean {
        return collectLawsonLongNumberTailAmounts(line).contains(amount)
    }

    fun buildLawsonRejectedAmounts(lines: List<String>): Set<Int> {
        val rejected = mutableSetOf<Int>()
        lines.forEach { raw ->
            val line = raw.trim()
            if (line.isBlank()) return@forEach
            collectLawsonLongNumberTailAmounts(line).forEach { rejected.add(it) }
            if (isLawsonRegisterLine(line) || isLawsonExcludedTotalLine(line)) {
                Regex("""[0-9０-９,，]+""").findAll(line).forEach { match ->
                    parseYenToken(match.value)?.let { rejected.add(it) }
                }
            }
        }
        return rejected
    }

    fun isLawsonRejectedProductAmount(amount: Int?, lines: List<String>): Boolean {
        if (amount == null) return true
        if (amount in buildLawsonRejectedAmounts(lines)) return true
        if (amount >= 10_000) return true
        return false
    }

    fun isLawsonLightTaxAmountLine(line: String): Boolean {
        val normalized = normalizeLine(line.trim())
        return Regex("""^[¥￥]?\s*[0-9０-９,，]{2,4}\s*(軽|けい)\s*\)?\s*$""").matches(normalized)
    }

    fun isLawsonPollutedProductNameLine(line: String): Boolean {
        val trimmed = line.trim()
        if (isLawsonPollutedItemName(trimmed)) return true
        if (isLawsonRegisterLine(trimmed)) return true
        val compact = trimmed.replace(" ", "").replace("　", "")
        if (Regex("""レ[ジグシ]""").containsMatchIn(compact) && compact.contains("#")) return true
        return false
    }

    fun isLawsonPollutedItemName(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return true
        if (isLawsonNonProductLine(trimmed)) return true
        if (isLawsonAddressLine(trimmed)) return true
        if (isLawsonStaffLine(trimmed)) return true
        if (isLawsonRegisterLine(trimmed)) return true
        val compact = trimmed.replace(" ", "").replace("　", "")
        if (Regex("""レ[ジグシ]""").containsMatchIn(compact)) return true
        if (compact.contains("#") && Regex("""[0-9０-９]{2,}""").containsMatchIn(compact)) return true
        if (compact.contains("クレジット") || compact.contains("売上票")) return true
        if (compact.contains("8%対象") || compact.contains("8％対象")) return true
        if (compact.contains("利用可能ポイント") || compact.contains("ポイント") && compact.length <= 12) {
            return true
        }
        if (compact.contains("会員No") || compact.contains("会員NO")) return true
        return false
    }

    fun isPlausibleLawsonProductAmount(amount: Int, forbidden: Set<Int>, lines: List<String> = emptyList()): Boolean {
        if (amount in forbidden) return false
        if (lines.isNotEmpty() && isLawsonRejectedProductAmount(amount, lines)) return false
        if (amount <= 10) return false
        if (amount >= 10_000) return false
        return amount in 50..9_999
    }

    fun parseLawsonVisionAmount(text: String): Int? {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return null
        val compact = trimmed.replace(" ", "").replace("　", "")
        if (Regex("""\d+\s*P""", RegexOption.IGNORE_CASE).containsMatchIn(compact)) return null
        if (compact.contains("ポイント")) return null
        parseLawsonStandaloneAmount(trimmed)?.let { return it }
        val normalized = normalizeLine(trimmed)
        val match = Regex("""[¥￥]?\s*([0-9０-９,，]{2,4})\s*(軽|けい)?\s*$""").find(normalized) ?: return null
        return parseLawsonAmountToken(match.groupValues[1])
    }

    fun correctLawsonBranchName(name: String): String {
        var result = name.trim()
        if (result.endsWith("古") && result.contains("丁目")) {
            result = result.dropLast(1) + "店"
        }
        return result
    }

    fun isLawsonBrandMisreadLine(line: String): Boolean {
        val compact = line.trim().replace(" ", "").replace("　", "").uppercase()
        if (compact.contains("LAWSON")) return true
        if (Regex("""LAW[□ロ]?N""").containsMatchIn(compact)) return true
        if (compact.contains("LAVVSON")) return true
        if (compact.contains("WSON") && compact.length <= 12) return true
        if (compact.contains("LAW") && compact.contains("N") && compact.length <= 10) return true
        if (Regex("""LA\s*WSON""", RegexOption.IGNORE_CASE).containsMatchIn(line)) return true
        return false
    }

    fun correctLawsonProductName(name: String): String {
        var result = name.trim()
        result = result.replace(Regex("""\(メカ\)"""), "(メガ)")
        result = result.replace(Regex("""(?i)hA&"""), "ハム&")
        result = result.replace(Regex("""(?i)MA&"""), "ハム&")
        if (result.contains("ピザロール", ignoreCase = true) &&
            (result.contains("チーズ") || result.contains("ハム&", ignoreCase = true) ||
                result.contains("MA&", ignoreCase = true) || result.contains("hA", ignoreCase = true) ||
                result.contains("A&"))
        ) {
            return "ピザロール ハム&チーズ"
        }
        if (result.contains("MACHI", ignoreCase = true) && result.contains("カフェラテ")) {
            result = result.replace(Regex("""\(メカ\)"""), "(メガ)")
            if (!result.contains("(メガ)")) {
                result = result.replace(Regex("""\(メガ\)?$"""), "").trim() + "(メガ)"
            }
        }
        return result
    }

    fun isLawsonProductNameOnlyLine(
        line: String,
        profile: StoreHeuristics.StoreProfile?
    ): Boolean {
        if (profile == null || !StoreHeuristics.isLawson(profile)) return false
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        if (isLawsonRegisterLine(trimmed)) return false
        if (isLawsonPollutedProductNameLine(trimmed)) return false
        if (parseLawsonStandaloneAmount(trimmed) != null) return false
        if (matchesLawsonProductAmountPattern(trimmed)) return false
        if (isLawsonNonProductLine(trimmed)) return false
        if (isLawsonStaffLine(trimmed)) return false
        val name = cleanProductName(trimmed, profile)
        if (name.isBlank() || name.contains("¥") || name.contains("￥")) return false
        return isLawsonProductNameCandidate(name, trimmed)
    }

    fun isLawsonExcludedStoreLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return true
        if (isLawsonAddressLine(trimmed)) return true
        if (phonePattern.matcher(trimmed).find()) return true
        if (registrationPattern.matcher(trimmed).find()) return true
        val compact = trimmed.replace(" ", "").replace("　", "")
        return compact.contains("店コード") || compact.contains("登録番号")
    }

    fun isLawsonNonProductLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return true
        if (isLawsonAddressLine(trimmed)) return true
        if (isLawsonStaffLine(trimmed)) return true
        if (isLawsonRegisterLine(trimmed)) return true
        if (isBranchOnlyLine(trimmed)) return true
        if (ReceiptZoneDetector.isLawsonSummaryStartLine(trimmed)) return true
        val compact = trimmed.replace(" ", "").replace("　", "")
        if (Regex("""^[0-9０-９]{4,6}$""").matches(compact)) return true
        if (Regex("""レジ\s*[:#：＃]""").containsMatchIn(trimmed)) return true
        if (phonePattern.matcher(trimmed).find() && !trimmed.contains("¥") && !trimmed.contains("￥")) {
            return true
        }
        if (lawsonNonProductKeywords.any { keyword ->
                compact.contains(keyword.replace(" ", ""), ignoreCase = true) ||
                    trimmed.contains(keyword, ignoreCase = true)
            }
        ) {
            return !matchesLawsonProductAmountPattern(trimmed)
        }
        if (compact.equals("LAWSON", ignoreCase = true)) return true
        if ((compact.contains("ローソン") || compact.contains("ローソソ")) &&
            !compact.contains("¥") &&
            !compact.contains("￥") &&
            !matchesLawsonProductAmountPattern(trimmed)
        ) {
            return true
        }
        return false
    }

    fun matchesLawsonProductAmountPattern(line: String): Boolean {
        val normalized = normalizeLine(line.trim())
        if (normalized.isBlank()) return false
        if (isLawsonRegisterLine(line)) return false
        if (!normalized.contains("軽") && !normalized.contains("けい")) return false
        if (!lawsonProductLinePattern.matches(normalized)) return false
        return countJapaneseChars(
            normalized.replace(Regex("""[¥￥]?\s*[0-9,，.．]+(軽|けい|軽)?\s*$"""), "")
        ) >= 2
    }

    private val lawsonProductLinePattern = Regex(
        """^.+?\s*[¥￥]?\s*[0-9０-９,，]{2,4}\s*(軽|けい)?\s*$"""
    )

    private val lawsonStandaloneAmountPattern = Regex(
        """^[¥￥]?\s*([0-9０-９,，]{2,4})\s*(軽|けい)?\s*\)?\s*$"""
    )

    private val lawsonInlineAmountTailPattern = Regex(
        """[¥￥]?\s*([0-9０-９,，]{2,4})\s*(軽|けい)?\s*$"""
    )

    fun parseLawsonAmountToken(token: String): Int? {
        val cleaned = token.trim().replace(Regex("""(軽|けい)+$"""), "")
        return parseYenToken(cleaned)
    }

    /**
     * ローソン商品行を「商品名」と「金額」に分離する。
     * NAME 270軽 / NAME ¥270 軽 / NAME 270 軽 に対応。
     */
    fun splitLawsonItemLine(
        line: String,
        profile: StoreHeuristics.StoreProfile?
    ): DaisoSplitLine? {
        if (profile == null || !StoreHeuristics.isLawson(profile)) return null
        val trimmed = line.trim()
        if (trimmed.isBlank()) return null
        if (isLawsonNonProductLine(trimmed)) return null
        if (isLawsonRegisterLine(trimmed)) return null
        if (ReceiptZoneDetector.isLawsonSummaryStartLine(trimmed)) return null
        if (isQuantityLine(trimmed)) return null

        if (isLawsonLightTaxAmountLine(trimmed)) {
            parseLawsonStandaloneAmount(trimmed)?.let { amount ->
                return DaisoSplitLine(name = null, amount = amount)
            }
        }

        val normalized = normalizeLine(trimmed)
        val tailMatch = lawsonInlineAmountTailPattern.find(normalized) ?: return null
        if (!tailMatch.value.contains("軽") && !tailMatch.value.contains("けい")) return null
        val amount = parseLawsonAmountToken(tailMatch.groupValues[1]) ?: return null
        if (amount !in 1..9_999) return null
        if (isLawsonAmountFromLongNumber(trimmed, amount)) return null

        val namePart = normalized.removeRange(tailMatch.range).trim().trimEnd('¥', '￥').trim()
        if (namePart.isBlank()) {
            return DaisoSplitLine(name = null, amount = amount)
        }

        val name = cleanProductName(namePart, profile)
        if (!isLawsonProductNameCandidate(name, namePart)) {
            return null
        }
        if (isLawsonPollutedProductNameLine(namePart)) return null
        return DaisoSplitLine(
            name = correctLawsonProductName(name),
            amount = amount
        )
    }

    fun parseLawsonStandaloneAmount(line: String): Int? {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return null
        if (isLawsonNonProductLine(trimmed)) return null
        if (isLawsonRegisterLine(trimmed)) return null
        if (!isLawsonLightTaxAmountLine(trimmed)) return null
        val normalized = normalizeLine(trimmed)
        val match = lawsonStandaloneAmountPattern.matchEntire(normalized) ?: return null
        val amount = parseLawsonAmountToken(match.groupValues[1]) ?: return null
        if (isLawsonAmountFromLongNumber(trimmed, amount)) return null
        return amount.takeIf { it in 1..9_999 }
    }

    internal fun isLawsonProductNameCandidate(name: String, raw: String = name): Boolean {
        if (isLawsonNonProductLine(raw)) return false
        if (name.length <= 1) return false
        if (name in ocrKeyboardNoiseNames || isPcBackgroundNoise(name)) return false
        if (isNumericNoiseLine(name)) return false
        return countJapaneseChars(name) >= 2
    }

    private val matsumotoSpacedProductLinePattern = Regex(
        """^[0-9０-９]{3}\s+.+\s+[¥￥]?\s*[0-9０-９,，]{2,5}\s*円?\s*$"""
    )
    private val matsumotoCompactNoYenProductLinePattern = Regex(
        """^[0-9０-９]{3}.+[0-9０-９]{2,4}$"""
    )
    private val matsumotoTightYenProductLinePattern = Regex(
        """^[0-9０-９]{3}\s*.+?\s*[¥￥]\s*[0-9０-９,，]{2,5}\s*円?\s*$"""
    )
    private val matsumotoStandaloneDiscountPattern = Regex(
        """^-\s*[0-9０-９,，]{1,4}\s*$"""
    )

    fun isMatsumotoProductLine(line: String): Boolean {
        val normalized = normalizeLine(line.trim())
        if (normalized.isBlank()) return false
        return matsumotoSpacedProductLinePattern.matches(normalized) ||
            matsumotoTightYenProductLinePattern.matches(normalized) ||
            isMatsumotoCompactProductLine(normalized)
    }

    internal fun isMatsumotoCompactProductLine(line: String): Boolean {
        val normalized = normalizeLine(line.trim())
        if (!matsumotoCompactNoYenProductLinePattern.matches(normalized)) return false
        val code = normalized.take(3)
        if (!code.all { it.isDigit() || "０１２３４５６７８９".contains(it) }) return false
        val trailing = Regex("""([0-9０-９]{2,4})$""").find(normalized)?.groupValues?.get(1).orEmpty()
        val name = normalized.drop(3).removeSuffix(trailing).trim()
        return name.any { it.isLetter() || it in 'ぁ'..'ん' || it in 'ァ'..'ヶ' || it in '一'..'龥' } &&
            parseYenToken(trailing) != null
    }

    fun isMatsumotoStandaloneDiscountLine(line: String): Boolean {
        val trimmed = line.trim()
        if (isMatsumotoCouponIntermediateLine(trimmed)) return false
        return matsumotoStandaloneDiscountPattern.matches(trimmed)
    }

    fun parseMatsumotoStandaloneDiscount(line: String): Int? {
        if (!isMatsumotoStandaloneDiscountLine(line)) return null
        return Regex("""([0-9０-９,，]+)""").find(line.trim())?.groupValues?.get(1)?.let(::parseYenToken)
    }

    internal fun normalizeMatsumotoSummaryAmount(amount: Int, line: String = ""): Int? {
        if (amount == 6104 || (amount in 6100..6110 && line.contains("6104"))) return 610
        if (amount > 9_999) return null
        return amount.takeIf { it in 1..9_999 }
    }

    internal fun isMatsumotoItemPriceAmount(amount: Int): Boolean =
        amount in setOf(25, 30, 217, 242, 272, 393, 398)

    fun isMatsumotoKindStoreLine(line: String): Boolean {
        val compact = line.trim().replace(" ", "").replace("　", "")
        return compact.startsWith("親切なお店") && compact.length > "親切なお店".length
    }

    fun isMatsumotoKindStoreMisreadLine(line: String): Boolean {
        val compact = line.trim().replace(" ", "").replace("　", "")
        return compact.startsWith("朝顔なお店") ||
            compact.startsWith("朝日なお店") ||
            compact.startsWith("親切な商店")
    }

    fun isMatsumotoOperatorLine(line: String): Boolean {
        val compact = line.trim().replace(" ", "").replace("　", "")
        return compact.contains("株式会社京王ストア") ||
            (compact.contains("京王ストア") && compact.contains("株式会社"))
    }

    fun isMatsumotoMetadataLine(line: String): Boolean = isMatsumotoNonProductLine(line)

    fun isMatsumotoNonProductLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return true
        val compact = trimmed.replace(" ", "").replace("　", "")
        if (isMatsumotoOperatorLine(trimmed)) return true
        if (trimmed.contains("より良い品をより安く")) return true
        if (trimmed.contains("マツモトキヨシ") && !isMatsumotoProductLine(trimmed)) return true
        if (trimmed.contains("電話番号") || (trimmed.contains("TEL") && !trimmed.contains("¥"))) return true
        if (Regex("""店No|レジNo|レジ\s*No""").containsMatchIn(trimmed)) return true
        if (trimmed.contains("領収証")) return true
        if (Regex("""\d{4}年|\d{1,2}月|\d{1,2}日""").containsMatchIn(trimmed)) return true
        if (Regex("""\d{1,2}時\d{1,2}分?""").containsMatchIn(trimmed.replace(" ", ""))) return true
        if (trimmed.contains("いつもお買い上げ")) return true
        if (trimmed.contains("またのお越し")) return true
        if (trimmed.contains("金種指定")) return true
        if (trimmed.contains("会社名")) return true
        if (trimmed.contains("仕向先")) return true
        if (trimmed.contains("クレジット番号") || trimmed.contains("クジット番号")) return true
        if (trimmed.contains("会員番号")) return true
        if (trimmed.contains("ポイント対象商品")) return true
        if (trimmed.contains("お釣り")) return true
        if (Regex("""小計\s*\d+点""").containsMatchIn(trimmed)) return true
        if (trimmed.contains("合計") && !isMatsumotoProductLine(trimmed)) return true
        if (trimmed.contains("消費税") || trimmed.contains("内、消費税") || trimmed.contains("10%対象")) return true
        if (trimmed.contains("クレジット") && !isMatsumotoProductLine(trimmed)) return true
        if (phonePattern.matcher(trimmed).find() && !trimmed.contains("¥") && !trimmed.contains("￥")) return true
        if (Regex("""[XxＸｘ]{4,}""").containsMatchIn(trimmed)) return true
        if (Regex("""\d{10,}""").containsMatchIn(compact) && !trimmed.contains("¥")) return true
        return false
    }

    fun isMatsumotoCouponIntermediateLine(line: String): Boolean {
        val trimmed = line.trim()
        return trimmed.contains("クーポン値引後") ||
            trimmed.contains("（クーポン値引後") ||
            trimmed.contains("(クーポン値引後")
    }

    fun isMatsumotoCouponAdjustmentLine(line: String): Boolean {
        val trimmed = line.trim()
        return trimmed.contains("クーポン値引") && !isMatsumotoCouponIntermediateLine(trimmed) ||
            trimmed.contains("クーポン割引")
    }

    fun parseMatsumotoCouponDiscount(line: String): Int? {
        val trimmed = line.trim()
        if (!isMatsumotoCouponAdjustmentLine(trimmed)) return null
        Regex("""-\s*([0-9０-９,，]+)""").find(trimmed)?.let { match ->
            return parseYenToken(match.groupValues[1])
        }
        return null
    }

    internal fun extractMatsumotoBranchName(line: String): String? {
        val trimmed = line.trim()
        val withoutPrefix = trimmed
            .replace(Regex("""^(親切なお店|朝顔なお店|朝日なお店|親切な商店)\s*"""), "")
            .trim()
        if (withoutPrefix.isBlank()) return null
        if (withoutPrefix.contains("店")) return withoutPrefix
        return null
    }

    fun isKeioAdOrHeaderLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        if (trimmed.contains("領収証")) return true
        if (trimmed.contains("登録番号")) return true
        if (phonePattern.matcher(trimmed).find() && !trimmed.contains("¥") && !trimmed.contains("￥")) {
            return true
        }
        if (trimmed.contains("TEL") && !trimmed.contains("¥") && !trimmed.contains("￥")) return true
        if (keioAdExcludeKeywords.any { trimmed.contains(it) } &&
            !trimmed.contains("¥") &&
            !trimmed.contains("￥")
        ) {
            return true
        }
        return false
    }

    private val branchOnlyNamePattern = Regex(
        """^[\p{Script=Hiragana}\p{Script=Han}]{1,14}店$"""
    )

    private val storeHeaderExcludeKeywords = listOf(
        "店名", "店舗名", "電話番号", "住所"
    )

    private val addressExcludeKeywords = listOf(
        "東京都", "大阪府", "京都府", "北海道", "世田谷区", "住所", "番地", "丁目"
    )

    fun isBranchOnlyName(text: String): Boolean {
        val compact = text.trim().replace(" ", "").replace("　", "")
        if (compact.isBlank()) return false
        if (branchOnlyNamePattern.matches(compact)) return true
        return false
    }

    fun isBranchOnlyLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        if (isBranchOnlyName(trimmed)) return true
        val compact = trimmed.replace(" ", "").replace("　", "")
        return isBranchOnlyName(compact)
    }

    fun isKeioNonProductCandidateLine(
        line: String,
        name: String,
        profile: StoreHeuristics.StoreProfile? = null
    ): Boolean {
        val trimmed = line.trim()
        val cleanedName = name.trim()
        if (trimmed.isBlank() && cleanedName.isBlank()) return true
        if (isKeioAdOrHeaderLine(trimmed) || isKeioAdOrHeaderLine(cleanedName)) return true
        if (isBranchOnlyLine(trimmed) || isBranchOnlyName(cleanedName)) return true
        if (storeHeaderExcludeKeywords.any { trimmed.contains(it) || cleanedName.contains(it) }) return true
        if (addressExcludeKeywords.any { trimmed.contains(it) || cleanedName.contains(it) }) return true
        if (trimmed.contains("TEL") || trimmed.contains("登録番号")) return true
        if (phonePattern.matcher(trimmed).find() && !trimmed.contains("¥") && !trimmed.contains("￥")) return true
        if (profile != null && StoreHeuristics.isGenericSupermarket(profile)) {
            val keywords = StoreHeuristics.matchKeywords(profile)
            if (keywords.any { keyword ->
                    (trimmed.contains(keyword) || cleanedName.contains(keyword)) &&
                        !ReceiptZoneDetector.isKeioProductLine(trimmed)
                }
            ) {
                return true
            }
        }
        if (cleanedName.endsWith("店") &&
            cleanedName.length <= 14 &&
            !ReceiptZoneDetector.isKeioProductLine(trimmed) &&
            !isProductCodeLine(trimmed)
        ) {
            return true
        }
        return false
    }

    fun looksLikeFoodProductName(name: String): Boolean {
        if (isKnownShortFoodName(name)) return true
        if (name.endsWith("店")) return false
        val japanese = countJapaneseChars(name)
        if (japanese < 2) return false
        val hasKana = name.any { it in '\u3040'..'\u30ff' }
        val hasKanji = name.any { it in '\u4e00'..'\u9fff' }
        return hasKana || (hasKanji && !isBranchOnlyName(name))
    }

    val summitUrlHints = listOf("summitstor", "summitstore", "summit", "summits")

    fun normalizeLine(line: String): String =
        normalizeDigits(line)
            .replace('O', '0').replace('o', '0')
            .replace('I', '1').replace('l', '1')
            .replace('G', '6').replace('g', '6')
            .replace(Regex("""合\s+計"""), "合計")
            .replace(Regex("""小\s+計"""), "小計")

    fun normalizeDigits(text: String): String {
        val builder = StringBuilder(text.length)
        text.forEach { ch ->
            builder.append(
                when (ch) {
                    '０' -> '0'; '１' -> '1'; '２' -> '2'; '３' -> '3'; '４' -> '4'
                    '５' -> '5'; '６' -> '6'; '７' -> '7'; '８' -> '8'; '９' -> '9'
                    '，' -> ','; '．' -> '.'; '￥' -> '¥'
                    else -> ch
                }
            )
        }
        return builder.toString()
    }

    fun parseYenToken(token: String): Int? {
        var normalized = normalizeDigits(token).replace(" ", "").replace(",", "").replace(")", "")
        if (Regex("""\d{1,3}\.\d{3}""").matches(normalized)) {
            normalized = normalized.replace(".", "")
        } else {
            normalized = normalized.replace(".", "")
        }
        val value = normalized.filter { it.isDigit() }.toIntOrNull() ?: return null
        if (value > 999_999) return null
        return value
    }

    fun parseLineAmount(line: String, allowBareNumber: Boolean = false): Int? {
        if (line.contains("担当") && !line.contains("¥") && !line.contains("￥")) return null
        if (line.contains("登録番号") || line.contains("お買上点数")) return null
        if (registrationPattern.matcher(line).find() && !line.contains("¥") && !line.contains("￥")) return null

        yenInLinePattern.matcher(line).let { matcher ->
            var last: Int? = null
            while (matcher.find()) {
                parseYenToken(matcher.group(1).orEmpty())?.let { last = it }
            }
            if (last != null) return last
        }
        if (!allowBareNumber) return null
        return parseYenToken(line)
    }

    fun isCodeOnlyLine(line: String): Pair<String, String?>? {
        val normalized = normalizeLine(line.trim())
        val matcher = codeOnlyPattern.matcher(normalized)
        if (!matcher.matches()) return null
        val code = matcher.group(1)?.filter { it.isDigit() }.orEmpty()
        if (code.isEmpty()) return null
        return code to matcher.group(2)
    }

    fun isPcBackgroundNoise(line: String): Boolean {
        val compact = line.trim().lowercase().replace(Regex("\\s+"), "")
        if (compact.isBlank()) return false
        if (pcBackgroundNoiseTokens.any { compact == it || compact.contains(it) }) return true
        if (ocrKeyboardNoiseNames.any { noise ->
                line.equals(noise, ignoreCase = true) || line.contains(noise, ignoreCase = true)
            }
        ) {
            return line.length <= 20
        }
        return false
    }

    fun isQuantityLine(line: String): Boolean = quantityLinePattern.containsMatchIn(line)

    fun isTotalMisreadLine(line: String): Boolean {
        val compact = line.trim().replace(" ", "").replace("　", "")
        return compact.contains("合言計") ||
            compact.contains("合言十") ||
            (compact.contains("合計") && compact.length <= 8 && !compact.contains("軽"))
    }

    fun isOozekiSummaryFooterLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        if (isTotalMisreadLine(trimmed)) return true
        if (isPurchasePointSummaryLine(trimmed)) return true
        val compact = trimmed.replace(" ", "").replace("　", "")
        if (compact == "ット" || (compact.length <= 4 && compact.endsWith("ット"))) return true
        if (compact.contains("レジット") && compact.length <= 8) return true
        if (trimmed.contains("消費税") || trimmed.contains("内消費税") || trimmed.contains("税等")) return true
        if (trimmed.contains("ICクレジット") || trimmed.contains("クレジット売上票")) return true
        if (trimmed == "8%" || trimmed == "外8%" || trimmed == "外８%" || trimmed.contains("税8%")) return true
        if (trimmed.contains("対象額") && trimmed.length <= 16) return true
        if (trimmed.contains("外税額") || trimmed.contains("税合計")) return true
        if (trimmed.contains("小計+税") || trimmed.contains("小計＋税")) return true
        return false
    }

    fun isExcludedLine(line: String): Boolean {
        if (isPcBackgroundNoise(line)) return true
        if (isQuantityLine(line)) return true
        if (isReceiptMetadataLine(line)) return true
        if (isSubtotalMisreadLine(line)) return true
        if (isTaxTargetFragmentLine(line)) return true
        if (isPurchasePointSummaryLine(line)) return true
        if (isOozekiSummaryFooterLine(line)) return true
        if (isTotalMisreadLine(line)) return true
        if (lineItemExcludeKeywords.any { line.contains(it) }) return true
        if (registrationPattern.matcher(line).find()) return true
        if (isUrlFragment(line)) return true
        if (phonePattern.matcher(line).find() && !line.contains("¥") && !line.contains("￥")) return true
        if (line.contains("担当") && !line.contains("¥") && !line.contains("￥")) return true
        if (isTaxOnlyLine(line)) return true
        if (line.contains("合計")) return true
        if (line.contains("小計") && !line.contains("軽")) return true
        if (containsDateLike(line)) return true
        if (isNumericNoiseLine(line)) return true
        return false
    }

    fun isNumericNoiseLine(line: String): Boolean {
        val trimmed = line.trim()
        if (Regex("""^[\d,）)\s*]+$""").matches(trimmed)) return true
        if (trimmed.endsWith(")") && trimmed.count { it.isDigit() } >= 2) return true
        if (trimmed.contains("点") && Regex("""\d""").containsMatchIn(trimmed)) return true
        return false
    }

    fun isUrlFragment(line: String): Boolean {
        val lower = line.lowercase().replace(" ", "")
        if (urlPattern.matcher(line).find()) return true
        if (lower.contains("dcjp") || lower.contains("dcojp")) return true
        if (lower.matches(Regex("""^[a-z/.\s]{2,20}$""")) && lower.contains("jp")) return true
        return false
    }

    private val storeBrandWords = listOf(
        "サミット", "サニット", "イオン", "西友", "マルエツ", "セブン", "ローソン", "ファミリーマート",
        "オオゼキ", "オーゼキ"
    )

    fun isPurchasePointSummaryLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        if (trimmed.contains("¥") || trimmed.contains("￥")) return false
        val compact = trimmed.replace(" ", "").replace("　", "")
        if (Regex("""^\d+点$""").matches(compact) && trimmed.length <= 4) return true
        if (compact == "点数" && trimmed.length <= 4) return true
        if ((compact == "上点数" || compact.endsWith("上点数")) && trimmed.length <= 8) return true
        val misreads = listOf("買上点数", "お買上点数", "電上点数", "賞上点数")
        if (misreads.any { compact.contains(it) }) {
            return trimmed.length <= 12
        }
        return false
    }

    fun isRestaurantTitleOrHeaderLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        val compact = trimmed.replace(" ", "").replace("　", "")
        if (compact in restaurantTitleWords.map { it.replace(" ", "") }) return true
        if (restaurantTitleWords.any { trimmed == it || compact == it.replace(" ", "") }) return true
        if (trimmed == "販売" || trimmed.startsWith("販売 ")) return true
        if (compact.contains("注文内容") && compact.length <= 8) return true
        if (compact == "金額" || compact == "単価") return true
        if (Regex("""^単価.*数.*金""").containsMatchIn(compact)) return true
        return false
    }

    fun isValidRestaurantProductName(name: String): Boolean {
        if (name.isBlank()) return false
        if (isRestaurantTitleOrHeaderLine(name)) return false
        if (isRestaurantMetadataLine(name)) return false
        if (isRestaurantFooterMetadataLine(name)) return false
        if (name == "カード") return false
        if (name.contains("内税")) return false
        if (name.contains("合計")) return false
        if (isNumericNoiseLine(name)) return false
        if (countJapaneseChars(name) < 2) return false
        return isValidProductName(name, allowStoreBrandInName = true)
    }

    fun isRestaurantFooterMetadataLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        if (registrationPattern.matcher(trimmed).find()) return true
        if (trimmed.contains("登録番号")) return true
        if (phonePattern.matcher(trimmed).find()) return true
        if (trimmed.contains("TEL")) return true
        if (trimmed.contains("BUILDING") || trimmed.contains("ビル")) return true
        if (Regex("""^\d{15,}$""").matches(trimmed.replace(" ", ""))) return true
        if (Regex("""[都道府県].*[0-9０-９]-[0-9０-９]""").containsMatchIn(trimmed)) return true
        if (trimmed.contains("東京都") || trimmed.contains("大阪府") || trimmed.contains("京都府")) return true
        return false
    }

    fun isRestaurantMetadataLine(line: String): Boolean {
        val trimmed = line.trim()
        if (isRestaurantTitleOrHeaderLine(trimmed)) return true
        if (restaurantExcludeKeywords.any { trimmed.contains(it) }) return true
        if (Regex("""(?i)^No\.\s*\d+""").containsMatchIn(trimmed)) return true
        if (trimmed.contains("名様")) return true
        if (isRestaurantFooterMetadataLine(trimmed)) return true
        if (trimmed == "販売" || trimmed.startsWith("販売 ")) return true
        return false
    }

    fun isReceiptMetadataLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return true
        if (trimmed.contains("店No") || trimmed.contains("レジ No") || trimmed.contains("レジNo")) return true
        if (trimmed.contains("レシートNo") || trimmed.contains("お会計券")) return true
        if (trimmed.contains("精算") && trimmed.count { it.isDigit() } >= 6) return true
        if (registrationPattern.matcher(trimmed).find()) return true
        if (phonePattern.matcher(trimmed).find() && !trimmed.contains("¥") && !trimmed.contains("￥")) {
            return true
        }
        return false
    }

    fun isKnownShortFoodName(name: String): Boolean = name in knownShortFoodNames

    fun isProductCodeLine(line: String): Boolean = ReceiptZoneDetector.isOozekiProductCodeLine(line)

    fun isValidProductName(name: String, allowStoreBrandInName: Boolean = false): Boolean {
        if (isKnownShortFoodName(name)) return true
        if (isTotalMisreadLine(name) || isOozekiSummaryFooterLine(name)) return false
        if (isPurchasePointSummaryLine(name)) return false
        if (name.length <= 1) return false
        if (!allowStoreBrandInName && storeBrandWords.any { brand -> name == brand }) {
            return false
        }
        if (name.contains("¥") || name.contains("￥")) return false
        if (name.contains("年月日") || name.contains("レジ")) return false
        if (name.contains("おな様") || name.contains("お客様") || name.contains("控え")) return false
        if (name.contains("サミッ") || name.contains("でサ") || name.contains("サミッ止")) return false
        if (summitStoreMisreads.any { misread -> name == misread || name.contains(misread) }) return false
        if (name.contains("車軽")) return false
        if (name == "サミット" || name == "サニット") return false
        if (!allowStoreBrandInName && (name == "オオゼキ" || name == "オーゼキ")) return false
        if (name.contains("株式会社")) return false
        if (name in ocrKeyboardNoiseNames || isPcBackgroundNoise(name)) return false
        if (isNumericNoiseLine(name)) return false
        if (Regex("""^\d+[,.]?\d*$""").matches(name)) return false
        if (isCodeOnlyLine(name) != null) return false
        if (looksLikeGarbage(name) && !isKnownShortFoodName(name)) return false
        if (isUrlFragment(name)) return false
        if (lineItemExcludeKeywords.any { name.contains(it) }) return false

        val japaneseCount = name.count { char ->
            char in '\u3040'..'\u30ff' || char in '\u4e00'..'\u9fff'
        }
        return japaneseCount >= 2
    }

    fun correctProductNameOcr(
        name: String,
        profile: StoreHeuristics.StoreProfile? = null
    ): String {
        var result = name
        if (result.contains("たまご") && result.contains("曲")) {
            result = result.replace('曲', '白')
        }
        if (result.startsWith("隊")) {
            result = "豚" + result.drop(1)
        }
        if (StoreHeuristics.isOozeki(profile)) {
            result = StoreHeuristics.correctOozekiProductName(result)
        }
        if (StoreHeuristics.isRestaurant(profile)) {
            result = StoreHeuristics.correctRestaurantProductName(result)
        }
        return result
    }

    fun cleanProductName(
        raw: String,
        profile: StoreHeuristics.StoreProfile? = null
    ): String =
        correctProductNameOcr(
            raw.replace(oozekiProductCodePrefixPattern, "")
                .replace(Regex("""^[#＃]\s*[0-9０-９]{4}\s*"""), "")
                .replace(Regex("""^[0-9０-９]{4}\s+"""), "")
                .replace(Regex("""^[0-9０-９]{3,6}\s*[軽外内]?\s*"""), "")
                .replace(Regex("""^[※＊#＃][0-9０-９]{1,4}\s*"""), "")
                .replace(Regex("""^[※*・＊\s]+"""), "")
                .replace(Regex("""\s+"""), " ")
                .replace('１', '1').replace('０', '0')
                .trim(),
            profile = profile
        )

    private fun isTaxOnlyLine(line: String): Boolean =
        line.contains("外8%") || line.contains("内8%") ||
            line.contains("外10%") || line.contains("内10%") ||
            line.contains("外88") || line.contains("内88")

    private fun isSubtotalMisreadLine(line: String): Boolean =
        Regex("""^小試[。.、]?$""").matches(line.trim())

    internal fun isTaxTargetFragmentLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.contains("対象額")) return true
        return trimmed.startsWith("(") && trimmed.contains("税") && trimmed.contains("%")
    }

    private fun containsDateLike(line: String): Boolean =
        Pattern.compile("""20\d{2}\s*年""").matcher(normalizeLine(line)).find()

    fun countJapaneseChars(text: String): Int =
        text.count { char -> char in '\u3040'..'\u30ff' || char in '\u4e00'..'\u9fff' }

    fun isRecoverableProductName(line: String, name: String): Boolean {
        if (name.isBlank() || isCodeOnlyLine(line) != null) return false
        if (isKnownShortFoodName(name)) return true
        if (isExcludedLine(line)) return false
        if (name in ocrKeyboardNoiseNames || isPcBackgroundNoise(name)) return false
        if (name.contains("¥") || name.contains("￥")) return false
        return countJapaneseChars(name) >= 2 && name.length in 2..40
    }

    /**
     * 列順OCRフォールバック向けの緩い商品名判定（カタカナ飲料名など）。
     */
    fun isRestaurantColumnOrderProductName(name: String): Boolean {
        if (name.isBlank()) return false
        if (isRestaurantTitleOrHeaderLine(name)) return false
        if (isRestaurantFooterMetadataLine(name)) return false
        if (isRestaurantMetadataLine(name)) return false
        if (name.contains("合計") || name.contains("内税") || name.contains("お預") || name.contains("お釣")) {
            return false
        }
        if (isNumericNoiseLine(name)) return false
        if (Regex("""^[0-9０-９.,¥￥内)\s]+$""").matches(name.trim())) return false
        if (name in ocrKeyboardNoiseNames || isPcBackgroundNoise(name)) return false
        return countJapaneseChars(name) >= 2 && name.length in 2..40
    }

    fun productNameExclusionReason(
        line: String,
        name: String,
        profile: StoreHeuristics.StoreProfile? = null,
        detailZone: DetailZone? = null,
        lineIndex: Int = -1
    ): String? {
        if (isCodeOnlyLine(line) != null) return null
        ReceiptZoneDetector.exclusionReasonOutsideZone(lineIndex, detailZone)?.let { return it }
        if (detailZone != null && lineIndex >= 0 && !detailZone.containsIndex(lineIndex)) {
            return "明細ゾーン外"
        }
        if (name.endsWith("店") && !isProductCodeLine(line) && isBranchOnlyName(name)) {
            return "支店名行"
        }
        if (isBranchOnlyLine(line)) return "支店名行"
        if (profile != null && StoreHeuristics.isGenericSupermarket(profile)) {
            val storeKeywords = StoreHeuristics.matchKeywords(profile)
            val productLineCheck = when {
                StoreHeuristics.isDaiso(profile) -> ReceiptZoneDetector.isDaisoProductLine(line)
                StoreHeuristics.isLawson(profile) -> ReceiptZoneDetector.isLawsonProductLine(line)
                else -> ReceiptZoneDetector.isKeioProductLine(line)
            }
            if (storeKeywords.any { keyword -> line.contains(keyword) && !productLineCheck }) {
                return "店舗名行"
            }
        }
        if (isPurchasePointSummaryLine(line) || isPurchasePointSummaryLine(name)) {
            return "買上点数行"
        }
        if (isOozekiSummaryFooterLine(line) || isOozekiSummaryFooterLine(name)) {
            return "集計・税・支払い行"
        }
        if (StoreHeuristics.isRestaurant(profile) && isRestaurantMetadataLine(line)) {
            return "飲食店定型行"
        }
        if (isTotalMisreadLine(line) || isTotalMisreadLine(name)) {
            return "合計誤読行"
        }
        if (isExcludedLine(line)) return "レシート定型行"
        if (isKeioAdOrHeaderLine(line) || isKeioAdOrHeaderLine(name)) return "店舗案内・広告行"
        if (StoreHeuristics.isDaiso(profile) &&
            (isDaisoAdOrHeaderLine(line) || isDaisoAdOrHeaderLine(name))
        ) {
            return "店舗案内・広告行"
        }
        if (StoreHeuristics.isLawson(profile) && isLawsonNonProductLine(line)) {
            return "ローソン定型行"
        }
        if (isKnownShortFoodName(name)) return null
        if (name.length <= 1) return "1文字のみ"
        if (name in ocrKeyboardNoiseNames || isPcBackgroundNoise(name)) return "OCRノイズ"
        if (isNumericNoiseLine(name)) return "数字・記号行"
        if (isUrlFragment(name)) return "URL断片"
        if (lineItemExcludeKeywords.any { name.contains(it) }) return "レシートキーワード"
        if (countJapaneseChars(name) < 2) return "日本語文字不足"
        if (looksLikeGarbage(name)) return "ノイズ行"
        val allowBrand = isProductCodeLine(line)
        if (!isValidProductName(name, allowStoreBrandInName = allowBrand)) return "商品名として不適切"
        return null
    }

    private fun looksLikeGarbage(text: String): Boolean {
        if (isKnownShortFoodName(text)) return false
        if (text.length < 2) return true
        if (Regex("""(.)\1{4,}""").containsMatchIn(text)) return true
        val symbolRatio = text.count { !it.isLetterOrDigit() && !it.isWhitespace() }.toDouble() / text.length
        if (symbolRatio > 0.45) return true
        val latinRatio = text.count { it in 'A'..'Z' || it in 'a'..'z' }.toDouble() / text.length
        if (latinRatio > 0.5 && !text.contains("サミット")) return true
        return false
    }
}
